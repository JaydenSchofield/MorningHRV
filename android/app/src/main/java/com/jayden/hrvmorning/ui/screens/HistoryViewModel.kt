package com.jayden.hrvmorning.ui.screens

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.jayden.hrvmorning.data.db.HRVDatabase
import com.jayden.hrvmorning.data.db.HRVReading
import com.jayden.hrvmorning.data.preferences.UserPreferences
import com.jayden.hrvmorning.data.repository.HRVRepository
import com.jayden.hrvmorning.export.CSVExporter
import com.jayden.hrvmorning.hrv.BaselineCalculator
import com.jayden.hrvmorning.hrv.BaselineStats
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class HistoryViewModel(
    private val repository: HRVRepository,
    private val preferences: UserPreferences,
    private val csvExporter: CSVExporter
) : ViewModel() {

    private val _allReadings = MutableStateFlow<List<HRVReading>>(emptyList())
    val allReadings: StateFlow<List<HRVReading>> = _allReadings.asStateFlow()

    private val _baseline = MutableStateFlow<BaselineStats?>(null)
    val baseline: StateFlow<BaselineStats?> = _baseline.asStateFlow()

    init {
        loadReadings()
    }

    private fun loadReadings() {
        viewModelScope.launch {
            repository.allReadings.collect { readings ->
                _allReadings.value = readings

                // Calculate baseline
                val baselinePeriod = preferences.baselinePeriod.first()
                _baseline.value = BaselineCalculator.calculateBaseline(readings, baselinePeriod)
            }
        }
    }

    fun exportCsv(onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val readings = repository.getAllReadingsSync()

            if (readings.isEmpty()) {
                onResult(false, "No readings to export")
                return@launch
            }

            val result = csvExporter.exportAllReadings(readings)

            result.fold(
                onSuccess = { path ->
                    onResult(true, "CSV exported to $path")
                },
                onFailure = { error ->
                    onResult(false, "Export failed: ${error.message}")
                }
            )
        }
    }
}

class HistoryViewModelFactory(private val context: Context) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        val database = HRVDatabase.getDatabase(context)
        val repository = HRVRepository(database.hrvReadingDao())
        val preferences = UserPreferences(context)
        val csvExporter = CSVExporter(context)

        return HistoryViewModel(repository, preferences, csvExporter) as T
    }
}
