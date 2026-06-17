package com.jayden.hrvmorning.export

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.jayden.hrvmorning.data.db.HRVReading
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class CSVExporter(private val context: Context) {

    suspend fun exportAllReadings(readings: List<HRVReading>): Result<String> {
        return try {
            val dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
            val today = Instant.now().atZone(ZoneId.systemDefault()).format(dateFormatter)
            val filename = "morning-hrv-export-$today.csv"

            val csvContent = generateCSVContent(readings)

            val outputPath = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                saveToDownloadsMediaStore(filename, csvContent)
            } else {
                saveToDownloadsLegacy(filename, csvContent)
            }

            Result.success(outputPath)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun generateCSVContent(readings: List<HRVReading>): String {
        val header = "Date,Time,RMSSD,lnRMSSD,SDNN,MeanRR,MeanHR,pNN50,Duration,ValidSamples,TotalSamples,QualityPct,Readiness,Notes"

        val rows = readings.sortedByDescending { it.timestamp }.map { reading ->
            val timestamp = Instant.ofEpochMilli(reading.timestamp)
                .atZone(ZoneId.systemDefault())

            val date = timestamp.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))
            val time = timestamp.format(DateTimeFormatter.ofPattern("HH:mm:ss"))

            // Escape notes field (replace quotes with double quotes, wrap in quotes)
            val escapedNotes = "\"${reading.notes.replace("\"", "\"\"")}\""

            listOf(
                date,
                time,
                reading.rmssd.toString(),
                reading.lnRmssd.toString(),
                reading.sdnn.toString(),
                reading.meanRR.toString(),
                reading.meanHR.toInt().toString(),
                reading.pnn50.toString(),
                reading.durationSeconds.toString(),
                reading.validSamples.toString(),
                reading.totalSamples.toString(),
                reading.qualityPercent.toString(),
                reading.readiness,
                escapedNotes
            ).joinToString(",")
        }

        return (listOf(header) + rows).joinToString("\n")
    }

    private fun saveToDownloadsMediaStore(filename: String, content: String): String {
        val contentValues = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, filename)
            put(MediaStore.Downloads.MIME_TYPE, "text/csv")
            put(MediaStore.Downloads.IS_PENDING, 1)
        }

        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)
            ?: throw Exception("Failed to create file in Downloads")

        resolver.openOutputStream(uri)?.use { outputStream ->
            outputStream.write(content.toByteArray())
        }

        contentValues.clear()
        contentValues.put(MediaStore.Downloads.IS_PENDING, 0)
        resolver.update(uri, contentValues, null, null)

        return "Downloads/$filename"
    }

    private fun saveToDownloadsLegacy(filename: String, content: String): String {
        val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val file = File(downloadsDir, filename)

        FileOutputStream(file).use { outputStream ->
            outputStream.write(content.toByteArray())
        }

        return file.absolutePath
    }
}
