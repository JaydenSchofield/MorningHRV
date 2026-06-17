package com.jayden.hrvmorning.hrv

import com.jayden.hrvmorning.polar.PPIData

data class FilterSettings(
    val errorThreshold: Int = 30,
    val ppiMin: Int = 300,
    val ppiMax: Int = 2000
)

object ArtifactFilter {

    fun isValidSample(
        data: PPIData,
        settings: FilterSettings = FilterSettings()
    ): Boolean {
        // Discard samples with motion detected (blocker bit)
        if (data.blockerBit) return false

        // Discard samples with high error estimate
        if (data.errorEstimate > settings.errorThreshold) return false

        // Discard samples outside plausible range
        // 300ms = 200 bpm, 2000ms = 30 bpm
        if (data.ppi < settings.ppiMin || data.ppi > settings.ppiMax) return false

        // Note: We intentionally do NOT check skinContactStatus
        // as it is unreliable on the Verity Sense

        return true
    }

    fun filterSamples(
        samples: List<PPIData>,
        settings: FilterSettings = FilterSettings()
    ): List<Int> {
        return samples
            .filter { isValidSample(it, settings) }
            .map { it.ppi }
    }

    fun calculateQuality(
        totalSamples: Int,
        validSamples: Int
    ): Double {
        if (totalSamples == 0) return 0.0
        return (validSamples.toDouble() / totalSamples) * 100.0
    }

    fun removeOutliers(
        ppiValues: List<Int>,
        sdMultiplier: Double = 3.0
    ): List<Int> {
        if (ppiValues.size < 3) return ppiValues

        val mean = ppiValues.average()
        val sd = calculateStandardDeviation(ppiValues)

        val lowerBound = mean - (sdMultiplier * sd)
        val upperBound = mean + (sdMultiplier * sd)

        return ppiValues.filter { it >= lowerBound && it <= upperBound }
    }

    private fun calculateStandardDeviation(values: List<Int>): Double {
        if (values.isEmpty()) return 0.0
        val mean = values.average()
        val variance = values.map { (it - mean) * (it - mean) }.average()
        return kotlin.math.sqrt(variance)
    }
}
