package com.jayden.hrvmorning.ui.screens

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.jayden.hrvmorning.data.db.HRVDatabase
import com.jayden.hrvmorning.data.db.HRVReading
import com.jayden.hrvmorning.data.db.Readiness
import com.jayden.hrvmorning.data.preferences.UserPreferences
import com.jayden.hrvmorning.data.repository.HRVRepository
import com.jayden.hrvmorning.export.AgentDataExporter
import com.jayden.hrvmorning.export.HealthConnectExporter
import com.jayden.hrvmorning.export.ObsidianExporter
import com.jayden.hrvmorning.hrv.BaselineCalculator
import com.jayden.hrvmorning.hrv.HRVCalculator
import com.jayden.hrvmorning.polar.ConnectionState
import com.jayden.hrvmorning.polar.PPICollector
import com.jayden.hrvmorning.polar.PolarManager
import com.polar.sdk.api.model.PolarDeviceInfo
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

sealed class MeasurementUiState {
    data object RequestingPermissions : MeasurementUiState()
    data object Scanning : MeasurementUiState()
    data object Connecting : MeasurementUiState()
    data object WarmingUp : MeasurementUiState()
    data object Measuring : MeasurementUiState()
    data object Processing : MeasurementUiState()
    data class Complete(val readingId: Long) : MeasurementUiState()
    data class Error(val message: String) : MeasurementUiState()
}

class MeasurementViewModel(
    private val context: Context,
    private val repository: HRVRepository,
    private val preferences: UserPreferences,
    private val polarManager: PolarManager,
    private val obsidianExporter: ObsidianExporter,
    private val healthConnectExporter: HealthConnectExporter,
    private val agentDataExporter: AgentDataExporter
) : ViewModel() {

    private val _uiState = MutableStateFlow<MeasurementUiState>(MeasurementUiState.RequestingPermissions)
    val uiState: StateFlow<MeasurementUiState> = _uiState.asStateFlow()

    val connectionState: StateFlow<ConnectionState> = polarManager.connectionState

    private val _savedDeviceId = MutableStateFlow<String?>(null)
    val savedDeviceId: StateFlow<String?> = _savedDeviceId.asStateFlow()

    private val _discoveredDevices = MutableStateFlow<List<PolarDeviceInfo>>(emptyList())
    val discoveredDevices: StateFlow<List<PolarDeviceInfo>> = _discoveredDevices.asStateFlow()

    private val _elapsedSeconds = MutableStateFlow(0)
    val elapsedSeconds: StateFlow<Int> = _elapsedSeconds.asStateFlow()

    private val _measurementDuration = MutableStateFlow(120)
    val measurementDuration: StateFlow<Int> = _measurementDuration.asStateFlow()

    private val _validSampleCount = MutableStateFlow(0)
    val validSampleCount: StateFlow<Int> = _validSampleCount.asStateFlow()

    private val _totalSampleCount = MutableStateFlow(0)
    val totalSampleCount: StateFlow<Int> = _totalSampleCount.asStateFlow()

    private val _latestHR = MutableStateFlow(0)
    val latestHR: StateFlow<Int> = _latestHR.asStateFlow()

    private val _recentPPIValues = MutableStateFlow<List<Int>>(emptyList())
    val recentPPIValues: StateFlow<List<Int>> = _recentPPIValues.asStateFlow()

    private var ppiCollector: PPICollector? = null
    private var measurementJob: Job? = null
    private var timerJob: Job? = null
    private var ppiStreamingJob: Job? = null
    private var isStreamingStarted = false

    init {
        loadPreferences()
        observeConnectionState()
    }

    private fun loadPreferences() {
        viewModelScope.launch {
            _savedDeviceId.value = preferences.polarDeviceId.first()
            _measurementDuration.value = preferences.measurementDuration.first()

            val errorThreshold = preferences.errorThreshold.first()
            val ppiMin = preferences.ppiMin.first()
            val ppiMax = preferences.ppiMax.first()

            ppiCollector = PPICollector(errorThreshold, ppiMin, ppiMax)
        }
    }

    private fun observeConnectionState() {
        viewModelScope.launch {
            polarManager.connectionState.collect { state ->
                when (state) {
                    is ConnectionState.Ready -> {
                        if (!isStreamingStarted) {
                            isStreamingStarted = true
                            startPpiStreaming(state.deviceId)
                        }
                    }
                    is ConnectionState.Error -> {
                        isStreamingStarted = false
                        _uiState.value = MeasurementUiState.Error(state.message)
                    }
                    is ConnectionState.BluetoothOff -> {
                        isStreamingStarted = false
                        _uiState.value = MeasurementUiState.Error("Bluetooth is disabled")
                    }
                    is ConnectionState.Disconnected -> {
                        isStreamingStarted = false
                    }
                    else -> { /* Handle in UI */ }
                }
            }
        }
    }

    fun startConnection() {
        viewModelScope.launch {
            // Clean up any previous connection first
            polarManager.disconnectFromDevice()
            delay(500) // Give time for cleanup

            val savedId = preferences.polarDeviceId.first()

            if (savedId != null) {
                _uiState.value = MeasurementUiState.Connecting
                polarManager.connectToDevice(savedId)
            } else {
                _uiState.value = MeasurementUiState.Scanning
                startScanning()
            }
        }
    }

    private fun startScanning() {
        viewModelScope.launch {
            _discoveredDevices.value = emptyList()

            polarManager.searchForDevices().collect { device ->
                val current = _discoveredDevices.value.toMutableList()
                if (!current.any { it.deviceId == device.deviceId }) {
                    current.add(device)
                    _discoveredDevices.value = current
                }
            }
        }
    }

    fun connectToDevice(deviceId: String) {
        viewModelScope.launch {
            _uiState.value = MeasurementUiState.Connecting
            polarManager.connectToDevice(deviceId)

            // Save device ID for future auto-connect
            preferences.setPolarDeviceId(deviceId)
        }
    }

    private var streamRetryCount = 0
    private val maxRetries = 3

    private fun startPpiStreaming(deviceId: String) {
        _uiState.value = MeasurementUiState.WarmingUp
        ppiCollector?.reset()
        streamRetryCount = 0

        ppiStreamingJob = viewModelScope.launch {
            startPpiStreamingWithRetry(deviceId)
        }
    }

    private suspend fun startPpiStreamingWithRetry(deviceId: String) {
        try {
            // Stop any existing stream and wait
            polarManager.stopPpiStreaming()
            delay(1500)

            polarManager.startPpiStreaming(deviceId).collect { ppiData ->
                val collector = ppiCollector ?: return@collect

                collector.processSample(ppiData)

                _totalSampleCount.value = collector.totalSampleCount.value
                _validSampleCount.value = collector.validSampleCount.value
                _latestHR.value = collector.latestHR.value
                _recentPPIValues.value = collector.recentPPIValues.value

                // Check if we've received first valid sample to start measurement
                if (_uiState.value == MeasurementUiState.WarmingUp &&
                    collector.hasReceivedFirstSample.value) {
                    startMeasurementTimer()
                }
            }
        } catch (e: Exception) {
            val errorMsg = e.message ?: ""

            // If it's the "already in state" error, retry after disconnect/reconnect
            if (errorMsg.contains("ALREADY_IN_STATE", ignoreCase = true) && streamRetryCount < maxRetries) {
                streamRetryCount++
                Log.d("MeasurementViewModel", "Retry attempt $streamRetryCount - reconnecting...")

                // Reset flag so observer can trigger streaming again
                isStreamingStarted = false

                // Full disconnect and reconnect cycle
                polarManager.disconnectFromDevice()
                delay(2000)
                polarManager.connectToDevice(deviceId)
                // The connection state observer will trigger startPpiStreaming again when Ready
            } else {
                _uiState.value = MeasurementUiState.Error(
                    if (errorMsg.contains("ALREADY_IN_STATE", ignoreCase = true)) {
                        "Device stuck in streaming state. Remove sensor for 10 seconds, then try again."
                    } else {
                        e.message ?: "Streaming failed"
                    }
                )
            }
        }
    }

    private fun startMeasurementTimer() {
        _uiState.value = MeasurementUiState.Measuring
        _elapsedSeconds.value = 0

        timerJob = viewModelScope.launch {
            val duration = _measurementDuration.value

            while (_elapsedSeconds.value < duration) {
                delay(1000)
                _elapsedSeconds.value++
            }

            completeMeasurement()
        }
    }

    private fun completeMeasurement() {
        _uiState.value = MeasurementUiState.Processing

        ppiStreamingJob?.cancel()
        polarManager.stopPpiStreaming()
        polarManager.disconnectFromDevice()

        viewModelScope.launch {
            try {
                val collector = ppiCollector ?: throw Exception("No samples collected")
                val validSamples = collector.validSamples

                if (validSamples.size < 30) {
                    _uiState.value = MeasurementUiState.Error("Not enough valid samples (${validSamples.size}). Try again with better contact.")
                    return@launch
                }

                val hrvResult = HRVCalculator.calculate(validSamples, collector.allSamples.size)
                    ?: throw Exception("Failed to calculate HRV")

                // Get baseline for readiness calculation
                val recentReadings = repository.getRecentReadings(30)
                val baselinePeriod = preferences.baselinePeriod.first()
                val baseline = BaselineCalculator.calculateBaseline(recentReadings, baselinePeriod)

                val sdThreshold = preferences.sdThreshold.first()
                val consecutiveDaysBelow = if (baseline != null) {
                    BaselineCalculator.calculateConsecutiveDaysBelowBaseline(recentReadings, baseline.mean)
                } else 0

                val readiness = BaselineCalculator.assessReadiness(
                    hrvResult.rmssd,
                    baseline,
                    consecutiveDaysBelow,
                    sdThreshold
                )

                val timestamp = System.currentTimeMillis()
                val reading = HRVReading(
                    timestamp = timestamp,
                    date = HRVRepository.formatDate(timestamp),
                    rmssd = hrvResult.rmssd,
                    lnRmssd = hrvResult.lnRmssd,
                    sdnn = hrvResult.sdnn,
                    meanRR = hrvResult.meanRR,
                    meanHR = hrvResult.meanHR,
                    pnn50 = hrvResult.pnn50,
                    durationSeconds = _measurementDuration.value,
                    totalSamples = hrvResult.totalSamples,
                    validSamples = hrvResult.validSamples,
                    qualityPercent = hrvResult.qualityPercent,
                    readiness = readiness.name
                )

                val readingId = repository.insert(reading)

                // Export to Obsidian
                var savedToObsidian = false
                val vaultUri = preferences.obsidianVaultUri.first()
                if (vaultUri != null) {
                    val subfolder = preferences.obsidianSubfolder.first()
                    val fileFormat = preferences.obsidianFileFormat.first()

                    val result = obsidianExporter.exportReading(
                        reading = reading,
                        vaultUri = vaultUri,
                        subfolder = subfolder,
                        fileFormat = fileFormat,
                        baseline = baseline
                    )

                    savedToObsidian = result.isSuccess
                }

                // Update reading with Obsidian status
                if (savedToObsidian) {
                    repository.update(reading.copy(id = readingId, savedToObsidian = true))
                }

                // Export to Health Connect
                val healthConnectEnabled = preferences.healthConnectEnabled.first()
                if (healthConnectEnabled && healthConnectExporter.isHealthConnectAvailable()) {
                    val updatedReading = reading.copy(id = readingId, savedToObsidian = savedToObsidian)
                    healthConnectExporter.exportReading(updatedReading)
                }

                // Sync to Agent Data file (for AI agent consumption)
                val agentSyncEnabled = preferences.agentSyncEnabled.first()
                val agentSyncFolderUri = preferences.agentSyncFolderUri.first()
                if (agentSyncEnabled && agentSyncFolderUri != null) {
                    // Get all readings for full sync
                    val allReadings = repository.getRecentReadings(365) // Last year
                    val dualBaseline = BaselineCalculator.calculateDualBaseline(allReadings)

                    agentDataExporter.syncAllReadings(
                        readings = allReadings,
                        vaultUri = agentSyncFolderUri,
                        dualBaseline = dualBaseline
                    )
                }

                _uiState.value = MeasurementUiState.Complete(readingId)

            } catch (e: Exception) {
                _uiState.value = MeasurementUiState.Error(e.message ?: "Processing failed")
            }
        }
    }

    fun cancel() {
        measurementJob?.cancel()
        timerJob?.cancel()
        ppiStreamingJob?.cancel()
        isStreamingStarted = false
        streamRetryCount = 0
        polarManager.stopPpiStreaming()
        polarManager.disconnectFromDevice()
    }

    fun cleanup() {
        cancel()
    }

    override fun onCleared() {
        super.onCleared()
        cleanup()
    }
}

class MeasurementViewModelFactory(private val context: Context) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        val database = HRVDatabase.getDatabase(context)
        val repository = HRVRepository(database.hrvReadingDao())
        val preferences = UserPreferences(context)
        val polarManager = PolarManager.getInstance(context)
        val obsidianExporter = ObsidianExporter(context)
        val healthConnectExporter = HealthConnectExporter(context)
        val agentDataExporter = AgentDataExporter(context)

        return MeasurementViewModel(
            context,
            repository,
            preferences,
            polarManager,
            obsidianExporter,
            healthConnectExporter,
            agentDataExporter
        ) as T
    }
}
