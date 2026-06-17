package com.jayden.hrvmorning.polar

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class PPICollector(
    private val errorThreshold: Int = 30,
    private val ppiMin: Int = 300,
    private val ppiMax: Int = 2000
) {
    private val _validSamples = mutableListOf<Int>()
    val validSamples: List<Int> get() = _validSamples.toList()

    private val _allSamples = mutableListOf<PPIData>()
    val allSamples: List<PPIData> get() = _allSamples.toList()

    private val _totalSampleCount = MutableStateFlow(0)
    val totalSampleCount: StateFlow<Int> = _totalSampleCount.asStateFlow()

    private val _validSampleCount = MutableStateFlow(0)
    val validSampleCount: StateFlow<Int> = _validSampleCount.asStateFlow()

    private val _latestHR = MutableStateFlow(0)
    val latestHR: StateFlow<Int> = _latestHR.asStateFlow()

    private val _latestPPI = MutableStateFlow<Int?>(null)
    val latestPPI: StateFlow<Int?> = _latestPPI.asStateFlow()

    private val _recentPPIValues = MutableStateFlow<List<Int>>(emptyList())
    val recentPPIValues: StateFlow<List<Int>> = _recentPPIValues.asStateFlow()

    private val _hasReceivedFirstSample = MutableStateFlow(false)
    val hasReceivedFirstSample: StateFlow<Boolean> = _hasReceivedFirstSample.asStateFlow()

    fun processSample(data: PPIData) {
        _allSamples.add(data)
        _totalSampleCount.value = _allSamples.size

        if (!_hasReceivedFirstSample.value) {
            _hasReceivedFirstSample.value = true
        }

        if (data.hr > 0) {
            _latestHR.value = data.hr
        }

        if (isValidSample(data)) {
            _validSamples.add(data.ppi)
            _validSampleCount.value = _validSamples.size
            _latestPPI.value = data.ppi

            // Keep last 100 PPI values for the chart
            val recent = _recentPPIValues.value.toMutableList()
            recent.add(data.ppi)
            if (recent.size > 100) {
                recent.removeAt(0)
            }
            _recentPPIValues.value = recent
        }
    }

    private fun isValidSample(data: PPIData): Boolean {
        // Discard samples with motion detected
        if (data.blockerBit) return false

        // Discard samples with high error estimate
        if (data.errorEstimate > errorThreshold) return false

        // Discard samples outside plausible range (HR 30-200 bpm)
        if (data.ppi < ppiMin || data.ppi > ppiMax) return false

        return true
    }

    fun getQualityPercent(): Double {
        if (_allSamples.isEmpty()) return 0.0
        return (_validSamples.size.toDouble() / _allSamples.size) * 100.0
    }

    fun reset() {
        _validSamples.clear()
        _allSamples.clear()
        _totalSampleCount.value = 0
        _validSampleCount.value = 0
        _latestHR.value = 0
        _latestPPI.value = null
        _recentPPIValues.value = emptyList()
        _hasReceivedFirstSample.value = false
    }

    fun hasEnoughSamples(): Boolean {
        // Minimum 30 valid samples for meaningful HRV calculation
        return _validSamples.size >= 30
    }
}
