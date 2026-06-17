package com.jayden.hrvmorning.ui.screens

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.jayden.hrvmorning.data.preferences.DarkMode
import com.jayden.hrvmorning.data.preferences.ObsidianFileFormat
import com.jayden.hrvmorning.data.preferences.UserPreferences
import com.jayden.hrvmorning.data.repository.HRVRepository
import com.jayden.hrvmorning.export.AgentDataExporter
import com.jayden.hrvmorning.export.ObsidianExporter
import com.jayden.hrvmorning.hrv.BaselineCalculator
import com.jayden.hrvmorning.notifications.MorningReminderManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed class SyncState {
    data object Idle : SyncState()
    data class InProgress(val current: Int, val total: Int) : SyncState()
    data class Success(val count: Int) : SyncState()
    data class Error(val message: String) : SyncState()
}

class SettingsViewModel(
    private val preferences: UserPreferences,
    private val reminderManager: MorningReminderManager,
    private val agentDataExporter: AgentDataExporter,
    private val obsidianExporter: ObsidianExporter,
    private val repository: HRVRepository
) : ViewModel() {

    private val _obsidianSyncState = MutableStateFlow<SyncState>(SyncState.Idle)
    val obsidianSyncState: StateFlow<SyncState> = _obsidianSyncState.asStateFlow()

    val polarDeviceId = preferences.polarDeviceId
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val measurementDuration = preferences.measurementDuration
        .stateIn(viewModelScope, SharingStarted.Eagerly, 120)

    val errorThreshold = preferences.errorThreshold
        .stateIn(viewModelScope, SharingStarted.Eagerly, 30)

    val ppiMin = preferences.ppiMin
        .stateIn(viewModelScope, SharingStarted.Eagerly, 300)

    val ppiMax = preferences.ppiMax
        .stateIn(viewModelScope, SharingStarted.Eagerly, 2000)

    val baselinePeriod = preferences.baselinePeriod
        .stateIn(viewModelScope, SharingStarted.Eagerly, 7)

    val amberThreshold = preferences.amberThreshold
        .stateIn(viewModelScope, SharingStarted.Eagerly, 1)

    val redThreshold = preferences.redThreshold
        .stateIn(viewModelScope, SharingStarted.Eagerly, 2)

    val sdThreshold = preferences.sdThreshold
        .stateIn(viewModelScope, SharingStarted.Eagerly, 1.0)

    val obsidianVaultUri = preferences.obsidianVaultUri
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val obsidianSubfolder = preferences.obsidianSubfolder
        .stateIn(viewModelScope, SharingStarted.Eagerly, "Health/HRV")

    val obsidianFileFormat = preferences.obsidianFileFormat
        .stateIn(viewModelScope, SharingStarted.Eagerly, ObsidianFileFormat.INDIVIDUAL_FILES)

    val reminderEnabled = preferences.reminderEnabled
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val reminderHour = preferences.reminderHour
        .stateIn(viewModelScope, SharingStarted.Eagerly, 6)

    val reminderMinute = preferences.reminderMinute
        .stateIn(viewModelScope, SharingStarted.Eagerly, 30)

    val darkMode = preferences.darkMode
        .stateIn(viewModelScope, SharingStarted.Eagerly, DarkMode.FOLLOW_SYSTEM)

    val healthConnectEnabled = preferences.healthConnectEnabled
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    val agentSyncEnabled = preferences.agentSyncEnabled
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val agentSyncFolderUri = preferences.agentSyncFolderUri
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun clearPolarDeviceId() {
        viewModelScope.launch {
            preferences.setPolarDeviceId(null)
        }
    }

    fun setMeasurementDuration(duration: Int) {
        viewModelScope.launch {
            preferences.setMeasurementDuration(duration)
        }
    }

    fun setErrorThreshold(threshold: Int) {
        viewModelScope.launch {
            preferences.setErrorThreshold(threshold)
        }
    }

    fun setBaselinePeriod(period: Int) {
        viewModelScope.launch {
            preferences.setBaselinePeriod(period)
        }
    }

    fun setAmberThreshold(days: Int) {
        viewModelScope.launch {
            val current = preferences.sdThreshold.stateIn(viewModelScope, SharingStarted.Eagerly, 1.0).value
            val redValue = redThreshold.value
            preferences.setReadinessThresholds(days, redValue, current)
        }
    }

    fun setRedThreshold(days: Int) {
        viewModelScope.launch {
            val current = preferences.sdThreshold.stateIn(viewModelScope, SharingStarted.Eagerly, 1.0).value
            val amberValue = amberThreshold.value
            preferences.setReadinessThresholds(amberValue, days, current)
        }
    }

    fun setSdThreshold(sd: Double) {
        viewModelScope.launch {
            val amberValue = amberThreshold.value
            val redValue = redThreshold.value
            preferences.setReadinessThresholds(amberValue, redValue, sd)
        }
    }

    fun setObsidianVaultUri(uri: String?) {
        viewModelScope.launch {
            preferences.setObsidianVaultUri(uri)
        }
    }

    fun setObsidianSubfolder(subfolder: String) {
        viewModelScope.launch {
            preferences.setObsidianSubfolder(subfolder)
        }
    }

    fun setObsidianFileFormat(format: ObsidianFileFormat) {
        viewModelScope.launch {
            preferences.setObsidianFileFormat(format)
        }
    }

    fun setReminderEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setReminderEnabled(enabled)
            if (enabled) {
                val hour = reminderHour.value
                val minute = reminderMinute.value
                reminderManager.scheduleReminder(hour, minute)
            } else {
                reminderManager.cancelReminder()
            }
        }
    }

    fun setReminderTime(hour: Int, minute: Int) {
        viewModelScope.launch {
            preferences.setReminderTime(hour, minute)
            if (reminderEnabled.value) {
                reminderManager.scheduleReminder(hour, minute)
            }
        }
    }

    fun setDarkMode(mode: DarkMode) {
        viewModelScope.launch {
            preferences.setDarkMode(mode)
        }
    }

    fun setHealthConnectEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setHealthConnectEnabled(enabled)
        }
    }

    fun setAgentSyncFolderUri(uri: String?) {
        viewModelScope.launch {
            preferences.setAgentSyncFolderUri(uri)
        }
    }

    fun setAgentSyncEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setAgentSyncEnabled(enabled)

            // If enabling and folder is configured, do initial sync
            if (enabled) {
                val folderUri = agentSyncFolderUri.value
                if (folderUri != null) {
                    performInitialAgentSync(folderUri)
                }
            }
        }
    }

    /**
     * Perform initial sync of all historical data when agent sync is enabled.
     */
    private suspend fun performInitialAgentSync(folderUri: String) {
        val allReadings = repository.getRecentReadings(365) // Last year
        val dualBaseline = BaselineCalculator.calculateDualBaseline(allReadings)

        agentDataExporter.syncAllReadings(
            readings = allReadings,
            vaultUri = folderUri,
            dualBaseline = dualBaseline
        )
    }

    /**
     * Manually trigger a sync (useful for testing or forcing refresh).
     */
    fun syncAgentDataNow() {
        viewModelScope.launch {
            val folderUri = agentSyncFolderUri.value ?: return@launch
            performInitialAgentSync(folderUri)
        }
    }

    /**
     * Sync all historical HRV readings to Obsidian.
     * Exports each reading using the configured Obsidian settings.
     */
    fun syncHistoricalDataToObsidian() {
        viewModelScope.launch {
            _obsidianSyncState.value = SyncState.Idle

            val vaultUri = obsidianVaultUri.value
            if (vaultUri == null) {
                _obsidianSyncState.value = SyncState.Error("Obsidian vault not configured")
                return@launch
            }

            try {
                // Get all readings (last 2 years)
                val allReadings = repository.getRecentReadings(730)
                    .sortedBy { it.timestamp }

                if (allReadings.isEmpty()) {
                    _obsidianSyncState.value = SyncState.Error("No readings to sync")
                    return@launch
                }

                _obsidianSyncState.value = SyncState.InProgress(0, allReadings.size)

                val subfolder = obsidianSubfolder.value
                val fileFormat = obsidianFileFormat.value
                val baselinePeriod = baselinePeriod.value

                var successCount = 0

                allReadings.forEachIndexed { index, reading ->
                    // Calculate baseline at the time of each reading
                    // (readings up to that point)
                    val readingsUpToNow = allReadings.filter { it.timestamp <= reading.timestamp }
                    val baseline = BaselineCalculator.calculateBaseline(readingsUpToNow, baselinePeriod)

                    val result = obsidianExporter.exportReading(
                        reading = reading,
                        vaultUri = vaultUri,
                        subfolder = subfolder,
                        fileFormat = fileFormat,
                        baseline = baseline
                    )

                    if (result.isSuccess) {
                        successCount++
                        // Update reading to mark as saved to Obsidian
                        repository.update(reading.copy(savedToObsidian = true))
                    }

                    _obsidianSyncState.value = SyncState.InProgress(index + 1, allReadings.size)
                }

                _obsidianSyncState.value = SyncState.Success(successCount)

            } catch (e: Exception) {
                _obsidianSyncState.value = SyncState.Error(e.message ?: "Sync failed")
            }
        }
    }

    /**
     * Reset the Obsidian sync state (e.g., after user dismisses success/error message).
     */
    fun resetObsidianSyncState() {
        _obsidianSyncState.value = SyncState.Idle
    }
}

class SettingsViewModelFactory(private val context: Context) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        val preferences = UserPreferences(context)
        val reminderManager = MorningReminderManager(context)
        val agentDataExporter = AgentDataExporter(context)
        val obsidianExporter = ObsidianExporter(context)
        val database = com.jayden.hrvmorning.data.db.HRVDatabase.getDatabase(context)
        val repository = HRVRepository(database.hrvReadingDao())
        return SettingsViewModel(preferences, reminderManager, agentDataExporter, obsidianExporter, repository) as T
    }
}
