package com.jayden.hrvmorning.ui.screens

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.jayden.hrvmorning.data.db.HRVDatabase
import com.jayden.hrvmorning.data.db.HRVReading
import com.jayden.hrvmorning.data.preferences.UserPreferences
import com.jayden.hrvmorning.data.repository.HRVRepository
import com.jayden.hrvmorning.hrv.BaselineCalculator
import com.jayden.hrvmorning.hrv.BaselineStats
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class DashboardViewModel(
    private val repository: HRVRepository,
    private val preferences: UserPreferences
) : ViewModel() {

    private val _todayReading = MutableStateFlow<HRVReading?>(null)
    val todayReading: StateFlow<HRVReading?> = _todayReading.asStateFlow()

    private val _recentReadings = MutableStateFlow<List<HRVReading>>(emptyList())
    val recentReadings: StateFlow<List<HRVReading>> = _recentReadings.asStateFlow()

    private val _baseline = MutableStateFlow<BaselineStats?>(null)
    val baseline: StateFlow<BaselineStats?> = _baseline.asStateFlow()

    private val _obsidianConfigured = MutableStateFlow(false)
    val obsidianConfigured: StateFlow<Boolean> = _obsidianConfigured.asStateFlow()

    init {
        loadData()
    }

    private fun loadData() {
        viewModelScope.launch {
            // Load today's reading
            _todayReading.value = repository.getTodayReading()

            // Load recent readings
            val recent = repository.getRecentReadings(30)
            _recentReadings.value = recent

            // Calculate baseline
            val baselinePeriod = preferences.baselinePeriod.first()
            _baseline.value = BaselineCalculator.calculateBaseline(recent, baselinePeriod)

            // Check Obsidian configuration
            _obsidianConfigured.value = preferences.obsidianVaultUri.first() != null
        }
    }

    fun refresh() {
        loadData()
    }
}

class DashboardViewModelFactory(private val context: Context) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        val database = HRVDatabase.getDatabase(context)
        val repository = HRVRepository(database.hrvReadingDao())
        val preferences = UserPreferences(context)
        return DashboardViewModel(repository, preferences) as T
    }
}
