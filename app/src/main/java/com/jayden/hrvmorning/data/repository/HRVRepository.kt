package com.jayden.hrvmorning.data.repository

import com.jayden.hrvmorning.data.db.HRVReading
import com.jayden.hrvmorning.data.db.HRVReadingDao
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class HRVRepository(private val dao: HRVReadingDao) {

    val allReadings: Flow<List<HRVReading>> = dao.getAllReadings()

    suspend fun getAllReadingsSync(): List<HRVReading> = dao.getAllReadingsSync()

    suspend fun getReadingForDate(date: String): HRVReading? = dao.getReadingForDate(date)

    suspend fun getAllReadingsForDate(date: String): List<HRVReading> = dao.getAllReadingsForDate(date)

    suspend fun getRecentReadings(count: Int): List<HRVReading> = dao.getRecentReadings(count)

    suspend fun getReadingsSince(since: Long): List<HRVReading> = dao.getReadingsSince(since)

    suspend fun getTodayReading(): HRVReading? {
        val today = LocalDate.now()
        val startOfDay = today.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val endOfDay = today.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        return dao.getTodayReading(startOfDay, endOfDay)
    }

    suspend fun getReadingsForPeriod(days: Int): List<HRVReading> {
        val since = System.currentTimeMillis() - (days * 24 * 60 * 60 * 1000L)
        return dao.getReadingsSince(since)
    }

    suspend fun getReadingCount(): Int = dao.getReadingCount()

    suspend fun getReadingById(id: Long): HRVReading? = dao.getReadingById(id)

    suspend fun insert(reading: HRVReading): Long = dao.insert(reading)

    suspend fun update(reading: HRVReading) = dao.update(reading)

    suspend fun deleteById(id: Long) = dao.deleteById(id)

    suspend fun deleteAll() = dao.deleteAll()

    suspend fun getConsecutiveDaysBelowBaseline(baseline: Double): Int {
        val readings = getRecentReadings(30)
        if (readings.isEmpty()) return 0

        var consecutiveDays = 0
        val dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
        var previousDate: LocalDate? = null

        for (reading in readings) {
            val readingDate = LocalDate.parse(reading.date, dateFormatter)

            if (reading.rmssd < baseline) {
                if (previousDate == null || previousDate.minusDays(1) == readingDate) {
                    consecutiveDays++
                    previousDate = readingDate
                } else {
                    break
                }
            } else {
                break
            }
        }

        return consecutiveDays
    }

    companion object {
        fun formatDate(timestamp: Long): String {
            val date = java.time.Instant.ofEpochMilli(timestamp)
                .atZone(ZoneId.systemDefault())
                .toLocalDate()
            return date.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))
        }

        fun formatTime(timestamp: Long): String {
            val time = java.time.Instant.ofEpochMilli(timestamp)
                .atZone(ZoneId.systemDefault())
                .toLocalTime()
            return time.format(DateTimeFormatter.ofPattern("HH:mm"))
        }
    }
}
