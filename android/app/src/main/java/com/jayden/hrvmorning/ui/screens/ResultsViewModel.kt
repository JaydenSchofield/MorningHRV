package com.jayden.hrvmorning.ui.screens

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.jayden.hrvmorning.data.db.HRVDatabase
import com.jayden.hrvmorning.data.db.HRVReading
import com.jayden.hrvmorning.data.preferences.UserPreferences
import com.jayden.hrvmorning.data.repository.HRVRepository
import com.jayden.hrvmorning.export.ShareExporter
import com.jayden.hrvmorning.hrv.BaselineCalculator
import com.jayden.hrvmorning.hrv.BaselineStats
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ResultsViewModel(
    private val readingId: Long,
    private val repository: HRVRepository,
    private val preferences: UserPreferences,
    private val shareExporter: ShareExporter
) : ViewModel() {

    private val _reading = MutableStateFlow<HRVReading?>(null)
    val reading: StateFlow<HRVReading?> = _reading.asStateFlow()

    private val _baseline = MutableStateFlow<BaselineStats?>(null)
    val baseline: StateFlow<BaselineStats?> = _baseline.asStateFlow()

    init {
        loadReading()
    }

    private fun loadReading() {
        viewModelScope.launch {
            _reading.value = repository.getReadingById(readingId)

            // Load baseline for comparison
            val recentReadings = repository.getRecentReadings(30)
            val baselinePeriod = preferences.baselinePeriod.first()
            _baseline.value = BaselineCalculator.calculateBaseline(recentReadings, baselinePeriod)
        }
    }

    fun updateNotes(notes: String) {
        viewModelScope.launch {
            _reading.value?.let { current ->
                val updated = current.copy(notes = notes)
                repository.update(updated)
                _reading.value = updated
            }
        }
    }

    fun shareReading(context: Context) {
        _reading.value?.let { reading ->
            val intent = shareExporter.createShareChooser(reading)
            context.startActivity(intent)
        }
    }
}

class ResultsViewModelFactory(
    private val context: Context,
    private val readingId: Long
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        val database = HRVDatabase.getDatabase(context)
        val repository = HRVRepository(database.hrvReadingDao())
        val preferences = UserPreferences(context)
        val shareExporter = ShareExporter(context)

        return ResultsViewModel(readingId, repository, preferences, shareExporter) as T
    }
}
