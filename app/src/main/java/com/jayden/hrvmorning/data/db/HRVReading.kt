package com.jayden.hrvmorning.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "hrv_readings")
data class HRVReading(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val timestamp: Long,
    val date: String,
    val rmssd: Double,
    val lnRmssd: Double,
    val sdnn: Double,
    val meanRR: Double,
    val meanHR: Double,
    val pnn50: Double,
    val durationSeconds: Int,
    val totalSamples: Int,
    val validSamples: Int,
    val qualityPercent: Double,
    val readiness: String,
    val savedToObsidian: Boolean = false,
    val notes: String = ""
) {
    fun isWithinDays(days: Int): Boolean {
        val now = System.currentTimeMillis()
        val daysInMillis = days * 24 * 60 * 60 * 1000L
        return (now - timestamp) <= daysInMillis
    }
}

enum class Readiness {
    GREEN, AMBER, RED;

    companion object {
        fun fromString(value: String): Readiness {
            return entries.find { it.name == value } ?: GREEN
        }
    }
}
