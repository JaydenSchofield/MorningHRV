package com.jayden.hrvmorning.di

import android.content.Context
import com.jayden.hrvmorning.data.db.HRVDatabase
import com.jayden.hrvmorning.data.db.HRVReadingDao
import com.jayden.hrvmorning.data.preferences.UserPreferences
import com.jayden.hrvmorning.data.repository.HRVRepository
import com.jayden.hrvmorning.export.CSVExporter
import com.jayden.hrvmorning.export.ClipboardExporter
import com.jayden.hrvmorning.export.HealthConnectExporter
import com.jayden.hrvmorning.export.ObsidianExporter
import com.jayden.hrvmorning.export.ShareExporter
import com.jayden.hrvmorning.notifications.MorningReminderManager
import com.jayden.hrvmorning.polar.PolarManager

/**
 * Simple manual dependency injection module.
 * Can be replaced with Hilt/Dagger if needed.
 */
object AppModule {

    private var database: HRVDatabase? = null
    fun provideDatabase(context: Context): HRVDatabase {
        return database ?: HRVDatabase.getDatabase(context).also { database = it }
    }

    fun provideHRVReadingDao(context: Context): HRVReadingDao {
        return provideDatabase(context).hrvReadingDao()
    }

    fun provideHRVRepository(context: Context): HRVRepository {
        return HRVRepository(provideHRVReadingDao(context))
    }

    fun provideUserPreferences(context: Context): UserPreferences {
        return UserPreferences(context)
    }

    fun providePolarManager(context: Context): PolarManager {
        return PolarManager.getInstance(context)
    }

    fun provideObsidianExporter(context: Context): ObsidianExporter {
        return ObsidianExporter(context)
    }

    fun provideCSVExporter(context: Context): CSVExporter {
        return CSVExporter(context)
    }

    fun provideHealthConnectExporter(context: Context): HealthConnectExporter {
        return HealthConnectExporter(context)
    }

    fun provideClipboardExporter(context: Context): ClipboardExporter {
        return ClipboardExporter(context)
    }

    fun provideShareExporter(context: Context): ShareExporter {
        return ShareExporter(context)
    }

    fun provideMorningReminderManager(context: Context): MorningReminderManager {
        return MorningReminderManager(context)
    }

    fun cleanup() {
        database = null
    }
}
