package com.jayden.hrvmorning.notifications

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit

class MorningReminderManager(private val context: Context) {

    private val workManager = WorkManager.getInstance(context)

    fun scheduleReminder(hour: Int, minute: Int) {
        val targetTime = LocalTime.of(hour, minute)
        val now = LocalDateTime.now()
        var nextOccurrence = now.toLocalDate().atTime(targetTime)

        // If the time has already passed today, schedule for tomorrow
        if (now.isAfter(nextOccurrence)) {
            nextOccurrence = nextOccurrence.plusDays(1)
        }

        val initialDelay = Duration.between(now, nextOccurrence)

        val workRequest = PeriodicWorkRequestBuilder<MorningReminderWorker>(
            24, TimeUnit.HOURS
        )
            .setInitialDelay(initialDelay.toMinutes(), TimeUnit.MINUTES)
            .build()

        workManager.enqueueUniquePeriodicWork(
            MorningReminderWorker.WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            workRequest
        )
    }

    fun cancelReminder() {
        workManager.cancelUniqueWork(MorningReminderWorker.WORK_NAME)
    }
}
