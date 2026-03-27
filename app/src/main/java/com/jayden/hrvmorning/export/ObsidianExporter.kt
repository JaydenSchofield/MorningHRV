package com.jayden.hrvmorning.export

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.jayden.hrvmorning.data.db.HRVReading
import com.jayden.hrvmorning.data.db.Readiness
import com.jayden.hrvmorning.data.preferences.ObsidianFileFormat
import com.jayden.hrvmorning.hrv.BaselineCalculator
import com.jayden.hrvmorning.hrv.BaselineStats
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class ObsidianExporter(private val context: Context) {

    suspend fun exportReading(
        reading: HRVReading,
        vaultUri: String,
        subfolder: String,
        fileFormat: ObsidianFileFormat,
        baseline: BaselineStats?
    ): Result<Unit> {
        return try {
            val vaultDocFile = DocumentFile.fromTreeUri(context, Uri.parse(vaultUri))
                ?: return Result.failure(Exception("Cannot access vault folder"))

            val content = generateMarkdownContent(reading, baseline)

            when (fileFormat) {
                ObsidianFileFormat.INDIVIDUAL_FILES -> {
                    writeIndividualFile(vaultDocFile, subfolder, reading, content)
                }
                ObsidianFileFormat.DAILY_NOTE_APPEND -> {
                    appendToDailyNote(vaultDocFile, reading, content)
                }
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun writeIndividualFile(
        vaultDocFile: DocumentFile,
        subfolder: String,
        reading: HRVReading,
        content: String
    ) {
        // Navigate to or create subfolder
        val targetFolder = getOrCreateSubfolder(vaultDocFile, subfolder)
            ?: throw Exception("Cannot create subfolder")

        val filename = "HRV-${reading.date}.md"

        // Check if file exists
        val existingFile = targetFolder.findFile(filename)

        if (existingFile != null) {
            // Append to existing file
            val existingContent = readFileContent(existingFile)
            val newContent = existingContent + "\n\n---\n\n" + content
            writeToFile(existingFile, newContent)
        } else {
            // Create new file
            val newFile = targetFolder.createFile("text/markdown", filename)
                ?: throw Exception("Cannot create file")
            writeToFile(newFile, content)
        }
    }

    private fun appendToDailyNote(
        vaultDocFile: DocumentFile,
        reading: HRVReading,
        content: String
    ) {
        // Daily notes are typically in "Daily Notes" folder
        val dailyNotesFolder = vaultDocFile.findFile("Daily Notes")
            ?: vaultDocFile.createDirectory("Daily Notes")
            ?: throw Exception("Cannot access Daily Notes folder")

        val filename = "${reading.date}.md"
        val existingFile = dailyNotesFolder.findFile(filename)

        val hrvSection = "\n\n## Morning HRV\n\n$content"

        if (existingFile != null) {
            val existingContent = readFileContent(existingFile)
            val newContent = existingContent + hrvSection
            writeToFile(existingFile, newContent)
        } else {
            // Create new daily note
            val newFile = dailyNotesFolder.createFile("text/markdown", filename)
                ?: throw Exception("Cannot create daily note")
            writeToFile(newFile, hrvSection)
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

    private fun readFileContent(file: DocumentFile): String {
        return context.contentResolver.openInputStream(file.uri)?.use { inputStream ->
            inputStream.bufferedReader().readText()
        } ?: ""
    }

    private fun writeToFile(file: DocumentFile, content: String) {
        context.contentResolver.openOutputStream(file.uri, "wt")?.use { outputStream ->
            outputStream.write(content.toByteArray())
        }
    }

    private fun generateMarkdownContent(reading: HRVReading, baseline: BaselineStats?): String {
        val timestamp = Instant.ofEpochMilli(reading.timestamp)
            .atZone(ZoneId.systemDefault())

        val date = timestamp.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))
        val time = timestamp.format(DateTimeFormatter.ofPattern("HH:mm"))
        val displayDate = timestamp.format(DateTimeFormatter.ofPattern("d MMM yyyy"))

        val readiness = Readiness.fromString(reading.readiness)
        val readinessEmoji = when (readiness) {
            Readiness.GREEN -> "🟢"
            Readiness.AMBER -> "🟡"
            Readiness.RED -> "🔴"
        }
        val readinessText = when (readiness) {
            Readiness.GREEN -> "Train as planned"
            Readiness.AMBER -> "Proceed with awareness"
            Readiness.RED -> "Back off, swap for easy/rest"
        }

        val comparison = baseline?.let {
            BaselineCalculator.calculateComparison(reading.rmssd, it)
        }

        val comparisonText = comparison?.formatString() ?: "N/A"
        val cvText = baseline?.cv?.let { "${it}%" } ?: "N/A"

        val notesSection = if (reading.notes.isNotEmpty()) {
            """
            |
            |### Notes
            |> ${reading.notes}
            """.trimMargin()
        } else {
            ""
        }

        return """
            |---
            |date: $date
            |time: "$time"
            |type: hrv
            |rmssd: ${reading.rmssd}
            |ln_rmssd: ${reading.lnRmssd}
            |sdnn: ${reading.sdnn}
            |mean_rr: ${reading.meanRR}
            |mean_hr: ${reading.meanHR.toInt()}
            |pnn50: ${reading.pnn50}
            |readiness: ${reading.readiness.lowercase()}
            |measurement_duration: ${reading.durationSeconds}
            |valid_samples: ${reading.validSamples}
            |total_samples: ${reading.totalSamples}
            |quality_pct: ${reading.qualityPercent}
            |tags:
            |  - hrv
            |  - health
            |  - morning-readiness
            |---
            |
            |# Morning HRV — $displayDate
            |
            |## Readiness: $readinessEmoji $readinessText
            |
            || Metric | Value |
            ||--------|-------|
            || **RMSSD** | **${reading.rmssd} ms** |
            || ln(RMSSD) | ${reading.lnRmssd} |
            || SDNN | ${reading.sdnn} ms |
            || Mean HR | ${reading.meanHR.toInt()} bpm |
            || Mean RR | ${reading.meanRR} ms |
            || pNN50 | ${reading.pnn50}% |
            |
            |**vs 7-day average:** $comparisonText
            |**7-day CV:** $cvText
            |
            |**Signal quality:** ${reading.validSamples}/${reading.totalSamples} samples (${reading.qualityPercent}%)
            |**Duration:** ${reading.durationSeconds / 60} minutes
            |$notesSection
            |
            |---
            |*Measured with Polar Verity Sense via Morning HRV app*
        """.trimMargin()
    }
}
