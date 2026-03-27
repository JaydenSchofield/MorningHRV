package com.jayden.hrvmorning.export

import android.content.Context
import android.os.Build
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import com.jayden.hrvmorning.data.db.HRVReading
import java.time.Instant
import java.time.ZoneOffset

class HealthConnectExporter(private val context: Context) {

    companion object {
        val REQUIRED_PERMISSIONS = setOf(
            HealthPermission.getWritePermission(HeartRateVariabilityRmssdRecord::class),
            HealthPermission.getWritePermission(RestingHeartRateRecord::class)
        )
    }

    private val healthConnectClient: HealthConnectClient? by lazy {
        if (isHealthConnectAvailable()) {
            HealthConnectClient.getOrCreate(context)
        } else {
            null
        }
    }

    fun isHealthConnectAvailable(): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE ||
                HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_AVAILABLE
    }

    suspend fun hasPermissions(): Boolean {
        val client = healthConnectClient ?: return false
        val granted = client.permissionController.getGrantedPermissions()
        return REQUIRED_PERMISSIONS.all { it in granted }
    }

    suspend fun exportReading(reading: HRVReading): Result<Unit> {
        val client = healthConnectClient
            ?: return Result.failure(Exception("Health Connect not available"))

        return try {
            val timestamp = Instant.ofEpochMilli(reading.timestamp)

            // Write HRV RMSSD record
            val hrvRecord = HeartRateVariabilityRmssdRecord(
                time = timestamp,
                zoneOffset = ZoneOffset.systemDefault().rules.getOffset(timestamp),
                heartRateVariabilityMillis = reading.rmssd
            )

            // Write Resting Heart Rate record
            val restingHrRecord = RestingHeartRateRecord(
                time = timestamp,
                zoneOffset = ZoneOffset.systemDefault().rules.getOffset(timestamp),
                beatsPerMinute = reading.meanHR.toLong()
            )

            client.insertRecords(listOf(hrvRecord, restingHrRecord))

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
