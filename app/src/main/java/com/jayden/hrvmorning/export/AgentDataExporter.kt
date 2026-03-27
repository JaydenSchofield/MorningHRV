package com.jayden.hrvmorning.export

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.jayden.hrvmorning.data.db.HRVReading
import com.jayden.hrvmorning.data.db.Readiness
import com.jayden.hrvmorning.hrv.BaselineCalculator
import com.jayden.hrvmorning.hrv.DualBaselineResult
import com.jayden.hrvmorning.hrv.TrendDirection
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Exports HRV data in a token-efficient format for AI agent consumption.
 *
 * File format designed for:
 * - Minimal token usage when queried by LLM agents
 * - Quick summary at top (agent reads this first)
 * - Compact data rows for historical analysis
 * - Single append-only file that grows over time
 */
class AgentDataExporter(private val context: Context) {

    companion object {
        const val FILENAME = "hrv_data.md"
        const val SUBFOLDER = "HRV"
    }

    private val dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val timestampFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

    /**
     * Sync all readings to the agent data file.
     * Rewrites the entire file with current summary + all historical data.
     */
    suspend fun syncAllReadings(
        readings: List<HRVReading>,
        vaultUri: String,
        dualBaseline: DualBaselineResult?
    ): Result<Unit> {
        return try {
            val vaultDocFile = DocumentFile.fromTreeUri(context, Uri.parse(vaultUri))
                ?: return Result.failure(Exception("Cannot access vault folder"))

            val targetFolder = getOrCreateSubfolder(vaultDocFile, SUBFOLDER)
                ?: return Result.failure(Exception("Cannot create HRV subfolder"))

            val content = generateFileContent(readings, dualBaseline)

            // Find or create the file
            val existingFile = targetFolder.findFile(FILENAME)
            val targetFile = existingFile ?: targetFolder.createFile("text/markdown", FILENAME)
                ?: return Result.failure(Exception("Cannot create agent data file"))

            writeToFile(targetFile, content)

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Generate the complete file content with summary header and data rows.
     */
    private fun generateFileContent(
        readings: List<HRVReading>,
        dualBaseline: DualBaselineResult?
    ): String {
        val sortedReadings = readings.sortedByDescending { it.timestamp }
        val now = Instant.now().atZone(ZoneId.systemDefault())

        val summary = generateSummary(sortedReadings, dualBaseline, now)
        val dataRows = generateDataRows(sortedReadings, dualBaseline)

        return buildString {
            appendLine("# HRV Agent Data")
            appendLine("# Updated: ${now.format(timestampFormatter)}")
            appendLine("#")
            appendLine("# SUMMARY (read this for morning briefing):")
            append(summary)
            appendLine("#")
            appendLine("# DATA (date|rmssd|readiness|vs_baseline%|trend):")
            appendLine("# Readiness: G=green, A=amber, R=red")
            appendLine("# Trend: I=improving, D=declining, S=stable, U=unknown")
            appendLine(dataRows)
        }
    }

    /**
     * Generate the summary section - this is what the agent should read first.
     */
    private fun generateSummary(
        readings: List<HRVReading>,
        dualBaseline: DualBaselineResult?,
        now: java.time.ZonedDateTime
    ): String {
        if (readings.isEmpty()) {
            return "# No data yet\n"
        }

        val sb = StringBuilder()

        // Baseline stats
        val shortTerm = dualBaseline?.shortTerm
        val longTerm = dualBaseline?.longTerm
        val trend = dualBaseline?.trend

        if (shortTerm != null) {
            sb.append("# 7d: mean=${shortTerm.mean} sd=${shortTerm.sd}")
            if (longTerm != null) {
                sb.append(" | 30d: mean=${longTerm.mean} sd=${longTerm.sd}")
            }
            sb.appendLine()
        }

        // Trend info
        if (trend != null) {
            val trendChar = when (trend.direction) {
                TrendDirection.IMPROVING -> "IMPROVING"
                TrendDirection.DECLINING -> "DECLINING"
                TrendDirection.STABLE -> "STABLE"
                TrendDirection.INSUFFICIENT_DATA -> "UNKNOWN"
            }
            sb.appendLine("# trend: $trendChar (${trend.magnitude} SD) | consecutive: ${trend.consecutiveReadings} days")
        }

        // Most recent reading
        val latest = readings.firstOrNull()
        if (latest != null) {
            val comparison = shortTerm?.let {
                BaselineCalculator.calculateComparison(latest.rmssd, it)
            }
            val vsBaseline = comparison?.let {
                val sign = if (it.isAbove) "+" else ""
                "$sign${it.percentChange}%"
            } ?: "N/A"

            val readinessChar = when (Readiness.fromString(latest.readiness)) {
                Readiness.GREEN -> "GREEN"
                Readiness.AMBER -> "AMBER"
                Readiness.RED -> "RED"
            }
            sb.appendLine("# last: ${latest.date} $readinessChar ${latest.rmssd}ms ($vsBaseline)")
        }

        // Week distribution
        val weekAgo = now.toLocalDate().minusDays(7)
        val weekReadings = readings.filter { reading ->
            try {
                LocalDate.parse(reading.date, dateFormatter).isAfter(weekAgo.minusDays(1))
            } catch (e: Exception) {
                false
            }
        }

        val greenCount = weekReadings.count { Readiness.fromString(it.readiness) == Readiness.GREEN }
        val amberCount = weekReadings.count { Readiness.fromString(it.readiness) == Readiness.AMBER }
        val redCount = weekReadings.count { Readiness.fromString(it.readiness) == Readiness.RED }
        sb.appendLine("# week: G=$greenCount A=$amberCount R=$redCount")

        // Confidence note if relevant
        if (shortTerm != null && shortTerm.confidence < 0.7) {
            sb.appendLine("# note: baseline confidence ${(shortTerm.confidence * 100).toInt()}% (gaps in data)")
        }

        return sb.toString()
    }

    /**
     * Generate compact data rows for all readings.
     * Format: date|rmssd|readiness|vs_baseline%|trend
     */
    private fun generateDataRows(
        readings: List<HRVReading>,
        dualBaseline: DualBaselineResult?
    ): String {
        if (readings.isEmpty()) return ""

        val shortTerm = dualBaseline?.shortTerm
        val trend = dualBaseline?.trend

        return readings.joinToString("\n") { reading ->
            val readinessChar = when (Readiness.fromString(reading.readiness)) {
                Readiness.GREEN -> "G"
                Readiness.AMBER -> "A"
                Readiness.RED -> "R"
            }

            val comparison = shortTerm?.let {
                BaselineCalculator.calculateComparison(reading.rmssd, it)
            }
            val vsBaseline = comparison?.let {
                val sign = if (it.isAbove) "+" else ""
                "$sign${it.percentChange.toInt()}"
            } ?: "0"

            // Trend is same for all (current trend, not per-reading)
            val trendChar = when (trend?.direction) {
                TrendDirection.IMPROVING -> "I"
                TrendDirection.DECLINING -> "D"
                TrendDirection.STABLE -> "S"
                else -> "U"
            }

            "${reading.date}|${reading.rmssd}|$readinessChar|$vsBaseline|$trendChar"
        }
    }

    private fun getOrCreateSubfolder(parent: DocumentFile, path: String): DocumentFile? {
        val parts = path.split("/").filter { it.isNotEmpty() }
        var current = parent

        for (part in parts) {
            val existing = current.findFile(part)
            current = if (existing != null && existing.isDirectory) {
                existing
            } else {
                current.createDirectory(part) ?: return null
            }
        }

        return current
    }

    private fun writeToFile(file: DocumentFile, content: String) {
        context.contentResolver.openOutputStream(file.uri, "wt")?.use { outputStream ->
            outputStream.write(content.toByteArray())
        }
    }
}
