package com.jayden.hrvmorning.hrv

import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sqrt

data class HRVResult(
    val rmssd: Double,
    val lnRmssd: Double,
    val sdnn: Double,
    val meanRR: Double,
    val meanHR: Double,
    val pnn50: Double,
    val totalSamples: Int,
    val validSamples: Int,
    val qualityPercent: Double
)

object HRVCalculator {

    fun calculate(
        ppiSamples: List<Int>,
        totalSamples: Int
    ): HRVResult? {
        if (ppiSamples.size < 2) return null

        val validSamples = ppiSamples.size

        // Mean RR interval
        val meanRR = ppiSamples.average()

        // Mean HR (beats per minute)
        val meanHR = if (meanRR > 0) 60000.0 / meanRR else 0.0

        // RMSSD: Root Mean Square of Successive Differences
        val successiveDiffs = ppiSamples.zipWithNext { a, b -> (b - a).toDouble() }
        val rmssd = if (successiveDiffs.isNotEmpty()) {
            sqrt(successiveDiffs.map { it * it }.average())
        } else {
            0.0
        }

        // ln(RMSSD): Natural log for normalization
        val lnRmssd = if (rmssd > 0) ln(rmssd) else 0.0

        // SDNN: Standard Deviation of NN intervals
        val sdnn = calculateStandardDeviation(ppiSamples.map { it.toDouble() })

        // pNN50: Percentage of successive differences > 50ms
        val pnn50 = if (successiveDiffs.isNotEmpty()) {
            val countAbove50 = successiveDiffs.count { abs(it) > 50.0 }
            (countAbove50.toDouble() / successiveDiffs.size) * 100.0
        } else {
            0.0
        }

        // Quality percentage
        val qualityPercent = if (totalSamples > 0) {
            (validSamples.toDouble() / totalSamples) * 100.0
        } else {
            0.0
        }

        return HRVResult(
            rmssd = roundToDecimals(rmssd, 1),
            lnRmssd = roundToDecimals(lnRmssd, 2),
            sdnn = roundToDecimals(sdnn, 1),
            meanRR = roundToDecimals(meanRR, 1),
            meanHR = roundToDecimals(meanHR, 0),
            pnn50 = roundToDecimals(pnn50, 1),
            totalSamples = totalSamples,
            validSamples = validSamples,
            qualityPercent = roundToDecimals(qualityPercent, 1)
        )
    }

    private fun calculateStandardDeviation(values: List<Double>): Double {
        if (values.isEmpty()) return 0.0
        val mean = values.average()
        val variance = values.map { (it - mean).pow(2) }.average()
        return sqrt(variance)
    }

    private fun roundToDecimals(value: Double, decimals: Int): Double {
        val factor = 10.0.pow(decimals)
        return kotlin.math.round(value * factor) / factor
    }
}
