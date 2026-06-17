package com.jayden.hrvmorning.export

import android.content.Context
import android.content.Intent
import com.jayden.hrvmorning.data.db.HRVReading
import com.jayden.hrvmorning.data.db.Readiness
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class ShareExporter(private val context: Context) {

    fun shareReading(reading: HRVReading): Intent {
        val text = formatReadingForShare(reading)

        return Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            putExtra(Intent.EXTRA_SUBJECT, "Morning HRV — ${reading.date}")
        }
    }

    private fun formatReadingForShare(reading: HRVReading): String {
        val timestamp = Instant.ofEpochMilli(reading.timestamp)
            .atZone(ZoneId.systemDefault())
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

        return """
            |Morning HRV — $displayDate
            |RMSSD: ${reading.rmssd} ms | ln(RMSSD): ${reading.lnRmssd}
            |HR: ${reading.meanHR.toInt()} bpm | SDNN: ${reading.sdnn} ms | pNN50: ${reading.pnn50}%
            |Readiness: $readinessEmoji $readinessText
        """.trimMargin()
    }

    fun createShareChooser(reading: HRVReading): Intent {
        val shareIntent = shareReading(reading)
        return Intent.createChooser(shareIntent, "Share HRV Results")
    }
}
