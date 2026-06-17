package com.jayden.hrvmorning.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "user_preferences")

class UserPreferences(private val context: Context) {

    // Polar Device
    private val polarDeviceIdKey = stringPreferencesKey("polar_device_id")

    // Measurement Settings
    private val measurementDurationKey = intPreferencesKey("measurement_duration")
    private val errorThresholdKey = intPreferencesKey("error_threshold")
    private val ppiMinKey = intPreferencesKey("ppi_min")
    private val ppiMaxKey = intPreferencesKey("ppi_max")

    // Baseline Settings
    private val baselinePeriodKey = intPreferencesKey("baseline_period")
    private val amberThresholdKey = intPreferencesKey("amber_threshold")
    private val redThresholdKey = intPreferencesKey("red_threshold")
    private val sdThresholdKey = stringPreferencesKey("sd_threshold")

    // Obsidian Settings
    private val obsidianVaultUriKey = stringPreferencesKey("obsidian_vault_uri")
    private val obsidianSubfolderKey = stringPreferencesKey("obsidian_subfolder")
    private val obsidianFileFormatKey = stringPreferencesKey("obsidian_file_format")

    // Agent Sync Settings (for AI agent like Openclaw)
    private val agentSyncEnabledKey = booleanPreferencesKey("agent_sync_enabled")
    private val agentSyncFolderUriKey = stringPreferencesKey("agent_sync_folder_uri")

    // Morning Reminder
    private val reminderEnabledKey = booleanPreferencesKey("reminder_enabled")
    private val reminderHourKey = intPreferencesKey("reminder_hour")
    private val reminderMinuteKey = intPreferencesKey("reminder_minute")

    // Appearance
    private val darkModeKey = stringPreferencesKey("dark_mode")

    // Health Connect
    private val healthConnectEnabledKey = booleanPreferencesKey("health_connect_enabled")

    // Polar Device
    val polarDeviceId: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[polarDeviceIdKey]
    }

    suspend fun setPolarDeviceId(deviceId: String?) {
        context.dataStore.edit { prefs ->
            if (deviceId != null) {
                prefs[polarDeviceIdKey] = deviceId
            } else {
                prefs.remove(polarDeviceIdKey)
            }
        }
    }

    // Measurement Duration (in seconds)
    val measurementDuration: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[measurementDurationKey] ?: DEFAULT_MEASUREMENT_DURATION
    }

    suspend fun setMeasurementDuration(duration: Int) {
        context.dataStore.edit { prefs ->
            prefs[measurementDurationKey] = duration
        }
    }

    // Error Threshold
    val errorThreshold: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[errorThresholdKey] ?: DEFAULT_ERROR_THRESHOLD
    }

    suspend fun setErrorThreshold(threshold: Int) {
        context.dataStore.edit { prefs ->
            prefs[errorThresholdKey] = threshold
        }
    }

    // PPI Range
    val ppiMin: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[ppiMinKey] ?: DEFAULT_PPI_MIN
    }

    val ppiMax: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[ppiMaxKey] ?: DEFAULT_PPI_MAX
    }

    suspend fun setPpiRange(min: Int, max: Int) {
        context.dataStore.edit { prefs ->
            prefs[ppiMinKey] = min
            prefs[ppiMaxKey] = max
        }
    }

    // Baseline Period
    val baselinePeriod: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[baselinePeriodKey] ?: DEFAULT_BASELINE_PERIOD
    }

    suspend fun setBaselinePeriod(days: Int) {
        context.dataStore.edit { prefs ->
            prefs[baselinePeriodKey] = days
        }
    }

    // Readiness Thresholds
    val amberThreshold: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[amberThresholdKey] ?: DEFAULT_AMBER_THRESHOLD
    }

    val redThreshold: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[redThresholdKey] ?: DEFAULT_RED_THRESHOLD
    }

    val sdThreshold: Flow<Double> = context.dataStore.data.map { prefs ->
        prefs[sdThresholdKey]?.toDoubleOrNull() ?: DEFAULT_SD_THRESHOLD
    }

    suspend fun setReadinessThresholds(amber: Int, red: Int, sd: Double) {
        context.dataStore.edit { prefs ->
            prefs[amberThresholdKey] = amber
            prefs[redThresholdKey] = red
            prefs[sdThresholdKey] = sd.toString()
        }
    }

    // Obsidian Settings
    val obsidianVaultUri: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[obsidianVaultUriKey]
    }

    val obsidianSubfolder: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[obsidianSubfolderKey] ?: DEFAULT_OBSIDIAN_SUBFOLDER
    }

    val obsidianFileFormat: Flow<ObsidianFileFormat> = context.dataStore.data.map { prefs ->
        ObsidianFileFormat.fromString(prefs[obsidianFileFormatKey])
    }

    suspend fun setObsidianVaultUri(uri: String?) {
        context.dataStore.edit { prefs ->
            if (uri != null) {
                prefs[obsidianVaultUriKey] = uri
            } else {
                prefs.remove(obsidianVaultUriKey)
            }
        }
    }

    suspend fun setObsidianSubfolder(subfolder: String) {
        context.dataStore.edit { prefs ->
            prefs[obsidianSubfolderKey] = subfolder
        }
    }

    suspend fun setObsidianFileFormat(format: ObsidianFileFormat) {
        context.dataStore.edit { prefs ->
            prefs[obsidianFileFormatKey] = format.name
        }
    }

    // Agent Sync Settings
    val agentSyncEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[agentSyncEnabledKey] ?: false
    }

    val agentSyncFolderUri: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[agentSyncFolderUriKey]
    }

    suspend fun setAgentSyncEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[agentSyncEnabledKey] = enabled
        }
    }

    suspend fun setAgentSyncFolderUri(uri: String?) {
        context.dataStore.edit { prefs ->
            if (uri != null) {
                prefs[agentSyncFolderUriKey] = uri
            } else {
                prefs.remove(agentSyncFolderUriKey)
            }
        }
    }

    // Morning Reminder
    val reminderEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[reminderEnabledKey] ?: false
    }

    val reminderHour: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[reminderHourKey] ?: DEFAULT_REMINDER_HOUR
    }

    val reminderMinute: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[reminderMinuteKey] ?: DEFAULT_REMINDER_MINUTE
    }

    suspend fun setReminderEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[reminderEnabledKey] = enabled
        }
    }

    suspend fun setReminderTime(hour: Int, minute: Int) {
        context.dataStore.edit { prefs ->
            prefs[reminderHourKey] = hour
            prefs[reminderMinuteKey] = minute
        }
    }

    // Dark Mode
    val darkMode: Flow<DarkMode> = context.dataStore.data.map { prefs ->
        DarkMode.fromString(prefs[darkModeKey])
    }

    suspend fun setDarkMode(mode: DarkMode) {
        context.dataStore.edit { prefs ->
            prefs[darkModeKey] = mode.name
        }
    }

    // Health Connect
    val healthConnectEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[healthConnectEnabledKey] ?: true
    }

    suspend fun setHealthConnectEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[healthConnectEnabledKey] = enabled
        }
    }

    companion object {
        const val DEFAULT_MEASUREMENT_DURATION = 120 // 2 minutes
        const val DEFAULT_ERROR_THRESHOLD = 30
        const val DEFAULT_PPI_MIN = 300
        const val DEFAULT_PPI_MAX = 2000
        const val DEFAULT_BASELINE_PERIOD = 7
        const val DEFAULT_AMBER_THRESHOLD = 1
        const val DEFAULT_RED_THRESHOLD = 2
        const val DEFAULT_SD_THRESHOLD = 1.0
        const val DEFAULT_OBSIDIAN_SUBFOLDER = "Health/HRV"
        const val DEFAULT_REMINDER_HOUR = 6
        const val DEFAULT_REMINDER_MINUTE = 30
    }
}

enum class ObsidianFileFormat {
    INDIVIDUAL_FILES,
    DAILY_NOTE_APPEND;

    companion object {
        fun fromString(value: String?): ObsidianFileFormat {
            return entries.find { it.name == value } ?: INDIVIDUAL_FILES
        }
    }
}

enum class DarkMode {
    FOLLOW_SYSTEM,
    ALWAYS_DARK,
    ALWAYS_LIGHT;

    companion object {
        fun fromString(value: String?): DarkMode {
            return entries.find { it.name == value } ?: FOLLOW_SYSTEM
        }
    }
}
