package com.jayden.hrvmorning.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.jayden.hrvmorning.MainActivity
import com.jayden.hrvmorning.R
import com.jayden.hrvmorning.data.db.HRVDatabase
import com.jayden.hrvmorning.data.repository.HRVRepository

class MorningReminderWorker(
    private val context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    companion object {
        const val CHANNEL_ID = "morning_reminder_channel"
        const val NOTIFICATION_ID = 1002
        const val WORK_NAME = "morning_hrv_reminder"
    }

    override suspend fun doWork(): Result {
        // Check if we already have a reading for today
        val database = HRVDatabase.getDatabase(context)
        val repository = HRVRepository(database.hrvReadingDao())
        val todayReading = repository.getTodayReading()

        if (todayReading != null) {
            // Already measured today, no reminder needed
            return Result.success()
        }

        // Show reminder notification
        showReminderNotification()

        return Result.success()
    }

    private fun showReminderNotification() {
        createNotificationChannel()

        // Check notification permission
        if (ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            putExtra("start_measurement", true)
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_heart)
            .setContentTitle("Morning HRV")
            .setContentText("Time for your morning HRV measurement")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Morning Reminders",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Daily reminder to take your morning HRV measurement"
        }

        val notificationManager = context.getSystemService(NotificationManager::class.java)
        notificationManager.createNotificationChannel(channel)
    }
}
