package com.jayden.hrvmorning.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface HRVReadingDao {

    @Query("SELECT * FROM hrv_readings ORDER BY timestamp DESC")
    fun getAllReadings(): Flow<List<HRVReading>>

    @Query("SELECT * FROM hrv_readings ORDER BY timestamp DESC")
    suspend fun getAllReadingsSync(): List<HRVReading>

    @Query("SELECT * FROM hrv_readings WHERE date = :date ORDER BY timestamp DESC LIMIT 1")
    suspend fun getReadingForDate(date: String): HRVReading?

    @Query("SELECT * FROM hrv_readings WHERE date = :date ORDER BY timestamp DESC")
    suspend fun getAllReadingsForDate(date: String): List<HRVReading>

    @Query("SELECT * FROM hrv_readings ORDER BY timestamp DESC LIMIT :count")
    suspend fun getRecentReadings(count: Int): List<HRVReading>

    @Query("SELECT * FROM hrv_readings WHERE timestamp > :since ORDER BY timestamp ASC")
    suspend fun getReadingsSince(since: Long): List<HRVReading>

    @Query("SELECT * FROM hrv_readings WHERE timestamp >= :startOfDay AND timestamp < :endOfDay ORDER BY timestamp DESC LIMIT 1")
    suspend fun getTodayReading(startOfDay: Long, endOfDay: Long): HRVReading?

    @Query("SELECT COUNT(*) FROM hrv_readings")
    suspend fun getReadingCount(): Int

    @Query("SELECT * FROM hrv_readings WHERE id = :id")
    suspend fun getReadingById(id: Long): HRVReading?

    @Insert
    suspend fun insert(reading: HRVReading): Long

    @Update
    suspend fun update(reading: HRVReading)

    @Query("DELETE FROM hrv_readings WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM hrv_readings")
    suspend fun deleteAll()
}
