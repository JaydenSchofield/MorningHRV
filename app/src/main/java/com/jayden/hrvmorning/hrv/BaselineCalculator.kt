package com.jayden.hrvmorning.hrv

import com.jayden.hrvmorning.data.db.HRVReading
import com.jayden.hrvmorning.data.db.Readiness
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * BaselineStats with confidence metrics for handling missed measurements.
 *
 * Scientific basis:
 * - Research by Plews et al. suggests 3-5 recordings per week for reliable baseline
 * - Elite HRV uses 10-day rolling baseline with continuous adjustment
 * - WHOOP uses 30-day baseline with dynamic confidence weighting
 *
 * Confidence is calculated based on:
 * 1. Data coverage: How many of the expected days have measurements
 * 2. Recency: Recent measurements weighted more heavily (exponential decay)
 * 3. Consistency: Fewer gaps = higher confidence
 *
 * References:
 * - https://pmc.ncbi.nlm.nih.gov/articles/PMC5624990/
 * - https://help.elitehrv.com/article/74-how-the-hrv-baseline-works
 */
/**
 * Trend direction for HRV over time.
 * Based on "smallest worthwhile change" (SWC) = 0.5 SD from PMC research.
 */
enum class TrendDirection {
    IMPROVING,      // HRV trending upward (good recovery)
    DECLINING,      // HRV trending downward (accumulating fatigue)
    STABLE,         // Within normal variation
    INSUFFICIENT_DATA  // Not enough consecutive readings to assess
}

/**
 * Information about HRV trend over time.
 */
data class TrendInfo(
    val direction: TrendDirection,
    val magnitude: Double,           // How many SDs from long-term baseline (positive = above)
    val consecutiveReadings: Int,    // Number of consecutive readings used for trend
    val shortTermMean: Double,       // 7-day mean
    val longTermMean: Double?        // 30-day mean (null if insufficient data)
)

/**
 * Result of dual baseline calculation (7-day short-term + 30-day long-term).
 */
data class DualBaselineResult(
    val shortTerm: BaselineStats,        // 7-day baseline
    val longTerm: BaselineStats?,        // 30-day baseline (null if insufficient data)
    val trend: TrendInfo                 // Trend analysis
)

data class BaselineStats(
    val mean: Double,
    val sd: Double,
    val cv: Double,
    val rollingAvg7d: Double,
    val dataPointCount: Int,
    // New confidence metrics
    val confidence: Double,           // 0.0 to 1.0 - overall baseline reliability
    val coverageRatio: Double,        // Ratio of days with measurements (e.g., 5/7 = 0.71)
    val daysSinceLastReading: Int,    // Days since most recent measurement
    val maxGapDays: Int,              // Largest gap between consecutive readings
    val weightedMean: Double          // Exponentially weighted mean (recent values weighted more)
)

object BaselineCalculator {

    private val dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    /**
     * Exponential decay half-life in days.
     * Research suggests recent HRV values are more indicative of current state.
     * A half-life of 4 days means readings from 4 days ago have half the weight.
     */
    private const val DECAY_HALF_LIFE_DAYS = 4.0

    /**
     * Minimum readings required for a reliable baseline.
     * Based on Plews et al. research: 3-5 readings per week minimum.
     */
    private const val MIN_READINGS_FOR_FULL_CONFIDENCE = 5

    /**
     * Long-term baseline period in days.
     * Based on HRV4Training approach: 30-day baseline for "normal values".
     */
    private const val LONG_TERM_PERIOD_DAYS = 30

    /**
     * Minimum readings required for long-term baseline.
     * Need at least ~50% coverage for reliability.
     */
    private const val MIN_READINGS_FOR_LONG_TERM = 10

    /**
     * Smallest worthwhile change (SWC) multiplier.
     * Based on PMC research: 0.5 SD is the threshold for meaningful change.
     */
    private const val SWC_MULTIPLIER = 0.5

    /**
     * Minimum consecutive readings required to assess trend.
     * Gaps break trend detection (conservative approach).
     */
    private const val MIN_CONSECUTIVE_FOR_TREND = 3

    /**
     * Calculate baseline statistics with confidence metrics.
     *
     * Uses exponentially weighted moving average (EWMA) to give more weight
     * to recent measurements, which is scientifically supported for HRV
     * monitoring in athletic contexts.
     */
    fun calculateBaseline(readings: List<HRVReading>, periodDays: Int = 7): BaselineStats? {
        if (readings.isEmpty()) return null

        val recent = readings.filter { it.isWithinDays(periodDays) }
        if (recent.isEmpty()) return null

        val values = recent.map { it.rmssd }
        val mean = values.average()
        val sd = calculateStandardDeviation(values)
        val cv = if (mean > 0) (sd / mean) * 100.0 else 0.0

        // Calculate confidence metrics
        val today = LocalDate.now()
        val sortedByDate = recent.sortedByDescending { it.timestamp }

        // Days since last reading
        val daysSinceLastReading = calculateDaysSinceLastReading(sortedByDate, today)

        // Coverage ratio: how many of the period days have measurements
        val coverageRatio = calculateCoverageRatio(recent, periodDays, today)

        // Maximum gap between consecutive readings
        val maxGapDays = calculateMaxGapDays(recent)

        // Exponentially weighted mean (recent measurements weighted more)
        val weightedMean = calculateWeightedMean(recent, today)

        // Overall confidence score (0.0 to 1.0)
        val confidence = calculateConfidence(
            dataPointCount = recent.size,
            periodDays = periodDays,
            coverageRatio = coverageRatio,
            daysSinceLastReading = daysSinceLastReading,
            maxGapDays = maxGapDays
        )

        return BaselineStats(
            mean = roundToDecimals(mean, 1),
            sd = roundToDecimals(sd, 1),
            cv = roundToDecimals(cv, 1),
            rollingAvg7d = roundToDecimals(mean, 1),
            dataPointCount = recent.size,
            confidence = roundToDecimals(confidence, 2),
            coverageRatio = roundToDecimals(coverageRatio, 2),
            daysSinceLastReading = daysSinceLastReading,
            maxGapDays = maxGapDays,
            weightedMean = roundToDecimals(weightedMean, 1)
        )
    }

    /**
     * Calculate dual baseline: 7-day short-term + 30-day long-term.
     *
     * Scientific basis (HRV4Training approach):
     * - Short-term (7-day): Reflects current physiological state
     * - Long-term (30-day): Establishes "normal values" for the individual
     * - Comparing short to long allows trend detection
     *
     * @param readings All available HRV readings
     * @return DualBaselineResult with both baselines and trend info, or null if insufficient data
     */
    fun calculateDualBaseline(readings: List<HRVReading>): DualBaselineResult? {
        // Calculate short-term (7-day) baseline
        val shortTerm = calculateBaseline(readings, periodDays = 7) ?: return null

        // Calculate long-term (30-day) baseline
        val longTerm = calculateBaseline(readings, periodDays = LONG_TERM_PERIOD_DAYS)?.let { stats ->
            // Only use long-term if we have enough data
            if (stats.dataPointCount >= MIN_READINGS_FOR_LONG_TERM) stats else null
        }

        // Detect trend
        val trend = detectTrend(readings, shortTerm, longTerm)

        return DualBaselineResult(
            shortTerm = shortTerm,
            longTerm = longTerm,
            trend = trend
        )
    }

    /**
     * Detect HRV trend based on short-term vs long-term comparison.
     *
     * Uses "smallest worthwhile change" (SWC) = 0.5 SD based on PMC research.
     * A trend is only detected if:
     * 1. We have enough consecutive readings (no gaps breaking the sequence)
     * 2. The deviation from long-term baseline exceeds the SWC threshold
     *
     * @param readings All HRV readings (used to check consecutive days)
     * @param shortTerm Short-term (7-day) baseline stats
     * @param longTerm Long-term (30-day) baseline stats (optional)
     * @return TrendInfo with direction, magnitude, and context
     */
    fun detectTrend(
        readings: List<HRVReading>,
        shortTerm: BaselineStats,
        longTerm: BaselineStats?
    ): TrendInfo {
        // Count consecutive recent readings (gaps break the count)
        val consecutiveReadings = countConsecutiveRecentReadings(readings)

        // If we don't have enough consecutive readings, can't assess trend
        if (consecutiveReadings < MIN_CONSECUTIVE_FOR_TREND) {
            return TrendInfo(
                direction = TrendDirection.INSUFFICIENT_DATA,
                magnitude = 0.0,
                consecutiveReadings = consecutiveReadings,
                shortTermMean = shortTerm.mean,
                longTermMean = longTerm?.mean
            )
        }

        // If no long-term baseline, can't compare trends
        if (longTerm == null) {
            return TrendInfo(
                direction = TrendDirection.INSUFFICIENT_DATA,
                magnitude = 0.0,
                consecutiveReadings = consecutiveReadings,
                shortTermMean = shortTerm.mean,
                longTermMean = null
            )
        }

        // Calculate how many SDs the short-term mean is from long-term mean
        val deviation = shortTerm.mean - longTerm.mean
        val magnitude = if (longTerm.sd > 0) deviation / longTerm.sd else 0.0

        // Determine trend direction using SWC threshold
        val direction = when {
            magnitude > SWC_MULTIPLIER -> TrendDirection.IMPROVING
            magnitude < -SWC_MULTIPLIER -> TrendDirection.DECLINING
            else -> TrendDirection.STABLE
        }

        return TrendInfo(
            direction = direction,
            magnitude = roundToDecimals(magnitude, 2),
            consecutiveReadings = consecutiveReadings,
            shortTermMean = shortTerm.mean,
            longTermMean = longTerm.mean
        )
    }

    /**
     * Count consecutive recent readings (starting from today, going backwards).
     * A gap of more than 1 day breaks the consecutive count.
     *
     * This is important for trend detection because:
     * - Gaps mean we don't know the HRV state on missed days
     * - Only truly consecutive readings can reliably indicate a trend
     */
    private fun countConsecutiveRecentReadings(readings: List<HRVReading>): Int {
        if (readings.isEmpty()) return 0

        val today = LocalDate.now()

        // Sort by date descending (most recent first)
        val sortedDates = readings.mapNotNull { reading ->
            try {
                LocalDate.parse(reading.date, dateFormatter)
            } catch (e: Exception) {
                null
            }
        }.sortedDescending()

        if (sortedDates.isEmpty()) return 0

        // Check if most recent reading is from today or yesterday
        val firstDate = sortedDates.first()
        val daysSinceFirst = ChronoUnit.DAYS.between(firstDate, today).toInt()
        if (daysSinceFirst > 1) return 0  // Too old to start a consecutive streak

        var consecutiveCount = 1
        var previousDate = firstDate

        for (i in 1 until sortedDates.size) {
            val currentDate = sortedDates[i]
            val gap = ChronoUnit.DAYS.between(currentDate, previousDate).toInt()

            if (gap <= 1) {
                consecutiveCount++
                previousDate = currentDate
            } else {
                break  // Gap detected, stop counting
            }
        }

        return consecutiveCount
    }

    /**
     * Calculate days since the most recent reading.
     */
    private fun calculateDaysSinceLastReading(
        sortedReadings: List<HRVReading>,
        today: LocalDate
    ): Int {
        if (sortedReadings.isEmpty()) return Int.MAX_VALUE

        return try {
            val lastDate = LocalDate.parse(sortedReadings.first().date, dateFormatter)
            ChronoUnit.DAYS.between(lastDate, today).toInt().coerceAtLeast(0)
        } catch (e: Exception) {
            0
        }
    }

    /**
     * Calculate what ratio of the baseline period has measurements.
     * For example, 5 measurements in 7 days = 0.71 coverage.
     */
    private fun calculateCoverageRatio(
        readings: List<HRVReading>,
        periodDays: Int,
        today: LocalDate
    ): Double {
        if (readings.isEmpty()) return 0.0

        // Get unique measurement dates
        val measurementDates = readings.mapNotNull { reading ->
            try {
                LocalDate.parse(reading.date, dateFormatter)
            } catch (e: Exception) {
                null
            }
        }.toSet()

        // Count how many days in the period have measurements
        val startDate = today.minusDays(periodDays.toLong() - 1)
        var daysWithMeasurements = 0

        var currentDate = startDate
        while (!currentDate.isAfter(today)) {
            if (measurementDates.contains(currentDate)) {
                daysWithMeasurements++
            }
            currentDate = currentDate.plusDays(1)
        }

        return daysWithMeasurements.toDouble() / periodDays
    }

    /**
     * Calculate the maximum gap (in days) between consecutive readings.
     * Larger gaps indicate less reliable baseline.
     */
    private fun calculateMaxGapDays(readings: List<HRVReading>): Int {
        if (readings.size < 2) return 0

        val dates = readings.mapNotNull { reading ->
            try {
                LocalDate.parse(reading.date, dateFormatter)
            } catch (e: Exception) {
                null
            }
        }.sorted()

        if (dates.size < 2) return 0

        var maxGap = 0
        for (i in 1 until dates.size) {
            val gap = ChronoUnit.DAYS.between(dates[i - 1], dates[i]).toInt()
            maxGap = maxOf(maxGap, gap)
        }

        return maxGap
    }

    /**
     * Calculate exponentially weighted mean.
     *
     * More recent readings are weighted more heavily using exponential decay.
     * This is based on the EWMA approach used in financial analysis and
     * adapted for HRV monitoring.
     *
     * Weight formula: w = exp(-ln(2) * daysAgo / halfLife)
     * With halfLife = 4 days:
     * - Today's reading: weight = 1.0
     * - 4 days ago: weight = 0.5
     * - 8 days ago: weight = 0.25
     */
    private fun calculateWeightedMean(
        readings: List<HRVReading>,
        today: LocalDate
    ): Double {
        if (readings.isEmpty()) return 0.0

        val decayFactor = ln(2.0) / DECAY_HALF_LIFE_DAYS

        var weightedSum = 0.0
        var totalWeight = 0.0

        for (reading in readings) {
            val daysAgo = try {
                val readingDate = LocalDate.parse(reading.date, dateFormatter)
                ChronoUnit.DAYS.between(readingDate, today).toDouble().coerceAtLeast(0.0)
            } catch (e: Exception) {
                0.0
            }

            // Exponential decay weight
            val weight = exp(-decayFactor * daysAgo)

            weightedSum += reading.rmssd * weight
            totalWeight += weight
        }

        return if (totalWeight > 0) weightedSum / totalWeight else readings.map { it.rmssd }.average()
    }

    /**
     * Calculate overall baseline confidence score (0.0 to 1.0).
     *
     * Factors considered:
     * 1. Data point count: More readings = higher confidence (up to MIN_READINGS_FOR_FULL_CONFIDENCE)
     * 2. Coverage ratio: Higher coverage = higher confidence
     * 3. Recency: More recent last reading = higher confidence
     * 4. Consistency: Smaller max gap = higher confidence
     *
     * Scientific basis:
     * - Plews et al. suggest 3-5 readings per week for reliable baseline
     * - Elite HRV notes confidence increases with consistent daily measurements
     */
    private fun calculateConfidence(
        dataPointCount: Int,
        periodDays: Int,
        coverageRatio: Double,
        daysSinceLastReading: Int,
        maxGapDays: Int
    ): Double {
        // Factor 1: Data point coverage (0.0 to 1.0)
        // Full confidence at MIN_READINGS_FOR_FULL_CONFIDENCE readings
        val countFactor = (dataPointCount.toDouble() / MIN_READINGS_FOR_FULL_CONFIDENCE).coerceIn(0.0, 1.0)

        // Factor 2: Coverage ratio (already 0.0 to 1.0)
        val coverageFactor = coverageRatio

        // Factor 3: Recency decay
        // Confidence decreases as time since last reading increases
        // Full confidence if measured today, decays with half-life of 2 days
        val recencyFactor = exp(-ln(2.0) * daysSinceLastReading / 2.0).coerceIn(0.0, 1.0)

        // Factor 4: Gap penalty
        // Penalize large gaps between measurements
        // No penalty for gaps <=1 day, decreasing confidence for larger gaps
        val gapFactor = when {
            maxGapDays <= 1 -> 1.0
            maxGapDays == 2 -> 0.9
            maxGapDays == 3 -> 0.75
            maxGapDays == 4 -> 0.6
            else -> (0.5 / maxGapDays).coerceAtLeast(0.2)
        }

        // Weighted combination of factors
        // Weights chosen based on relative importance in HRV research:
        // - Count and coverage are most important for statistical validity
        // - Recency matters for reflecting current physiological state
        // - Gap penalty ensures consistency
        val confidence = (
            countFactor * 0.30 +
            coverageFactor * 0.30 +
            recencyFactor * 0.25 +
            gapFactor * 0.15
        )

        return confidence.coerceIn(0.0, 1.0)
    }

    /**
     * Assess training readiness based on today's HRV and baseline.
     *
     * Enhanced to account for baseline confidence and trend direction:
     * - When confidence is low, be more conservative (favor GREEN/AMBER over RED)
     * - Use weighted mean for comparison when available (more recent-biased)
     * - Adjust thresholds based on measurement gaps
     * - Declining trend adds urgency to AMBER/RED assessment
     *
     * Scientific basis:
     * - Elite HRV and HRV4Training use similar conservative approaches
     * - False RED alerts are worse than missing a true RED (user loses trust)
     * - With sparse data, we have less certainty about the baseline
     * - Trend direction provides context for borderline cases
     */
    fun assessReadiness(
        todayRmssd: Double,
        baseline: BaselineStats?,
        consecutiveDaysBelowBaseline: Int,
        sdThreshold: Double = 1.0,
        trend: TrendInfo? = null
    ): Readiness {
        if (baseline == null || baseline.dataPointCount < 3) {
            // Not enough data for baseline comparison
            return Readiness.GREEN
        }

        // Use weighted mean if available and confidence is reasonable
        // The weighted mean is more responsive to recent changes
        val comparisonMean = if (baseline.confidence >= 0.5) {
            baseline.weightedMean
        } else {
            baseline.mean
        }

        // Adjust SD threshold based on confidence
        // Low confidence = require larger deviation to trigger RED
        // This prevents false alarms from unreliable baselines
        val adjustedSdThreshold = adjustSdThresholdForConfidence(
            baseSdThreshold = sdThreshold,
            confidence = baseline.confidence,
            daysSinceLastReading = baseline.daysSinceLastReading
        )

        val isSignificantlyBelow = todayRmssd < (comparisonMean - adjustedSdThreshold * baseline.sd)

        // Adjust consecutive days requirement based on confidence
        // With low confidence baseline, require more consecutive days to confirm pattern
        var adjustedConsecutiveDaysThreshold = when {
            baseline.confidence >= 0.7 -> 2  // High confidence: standard threshold
            baseline.confidence >= 0.4 -> 3  // Medium confidence: require 3 days
            else -> 4                         // Low confidence: require 4 days
        }

        // Factor in trend direction:
        // - Declining trend makes us more cautious (lower thresholds)
        // - Improving trend provides some buffer for borderline cases
        val trendAdjustment = when (trend?.direction) {
            TrendDirection.DECLINING -> {
                // Declining trend adds urgency - reduce consecutive days threshold by 1
                adjustedConsecutiveDaysThreshold = (adjustedConsecutiveDaysThreshold - 1).coerceAtLeast(1)
                -0.2  // Shift comparison slightly more conservative
            }
            TrendDirection.IMPROVING -> {
                // Improving trend provides buffer - increase threshold by 1
                adjustedConsecutiveDaysThreshold += 1
                0.1   // Slight buffer for borderline cases
            }
            else -> 0.0
        }

        // Apply trend adjustment to comparison (subtle effect)
        val adjustedComparisonMean = comparisonMean + (baseline.sd * trendAdjustment)

        return when {
            // RED: Only if we're confident in the assessment
            consecutiveDaysBelowBaseline >= adjustedConsecutiveDaysThreshold ||
                (isSignificantlyBelow && baseline.confidence >= 0.4) -> Readiness.RED

            // AMBER: Today's HRV is below adjusted baseline mean
            todayRmssd < adjustedComparisonMean -> Readiness.AMBER

            // GREEN: At or above baseline
            else -> Readiness.GREEN
        }
    }

    /**
     * Adjust SD threshold based on baseline confidence.
     *
     * When we have low confidence in the baseline, we require a larger
     * deviation to trigger RED status. This prevents false alarms.
     *
     * The adjustment is based on:
     * 1. Overall confidence score
     * 2. Days since last measurement (recent gaps reduce certainty)
     */
    private fun adjustSdThresholdForConfidence(
        baseSdThreshold: Double,
        confidence: Double,
        daysSinceLastReading: Int
    ): Double {
        // Base adjustment: lower confidence = higher threshold
        // At 100% confidence: use base threshold
        // At 50% confidence: use 1.5x threshold
        // At 25% confidence: use 2x threshold
        val confidenceMultiplier = 1.0 + (1.0 - confidence) * 1.0

        // Additional penalty for recent gaps
        // If we haven't measured in a while, our baseline may be stale
        val gapMultiplier = when (daysSinceLastReading) {
            0, 1 -> 1.0      // Measured today or yesterday: no adjustment
            2 -> 1.1         // 2 days: small adjustment
            3 -> 1.2         // 3 days: moderate adjustment
            else -> 1.3      // 4+ days: significant adjustment
        }

        return baseSdThreshold * confidenceMultiplier * gapMultiplier
    }

    /**
     * Calculate consecutive days below baseline, properly handling gaps.
     *
     * A "consecutive day below baseline" means:
     * 1. The measurement was below the baseline mean
     * 2. There was no gap greater than 1 day from the previous measurement
     *
     * Gaps break the consecutive count because:
     * - We don't know what HRV would have been on missed days
     * - The missed days could have been recovery days
     * - Only actual measured consecutive lows indicate a pattern
     */
    fun calculateConsecutiveDaysBelowBaseline(
        readings: List<HRVReading>,
        baselineMean: Double
    ): Int {
        if (readings.isEmpty()) return 0

        // Sort by date descending (most recent first)
        val sorted = readings.sortedByDescending { it.timestamp }

        var consecutiveDays = 0
        var previousDate: LocalDate? = null

        for (reading in sorted) {
            val currentDate = try {
                LocalDate.parse(reading.date, dateFormatter)
            } catch (e: Exception) {
                continue
            }

            if (reading.rmssd < baselineMean) {
                if (previousDate == null) {
                    // First reading below baseline
                    consecutiveDays++
                    previousDate = currentDate
                } else {
                    // Check if this is truly consecutive (gap of 1 day or same day)
                    val daysDiff = ChronoUnit.DAYS.between(currentDate, previousDate).toInt()

                    if (daysDiff <= 1) {
                        // Consecutive or same day
                        consecutiveDays++
                        previousDate = currentDate
                    } else {
                        // Gap detected - break the consecutive count
                        break
                    }
                }
            } else {
                // Reading above baseline - break the streak
                break
            }
        }

        return consecutiveDays
    }

    fun calculateComparison(
        todayRmssd: Double,
        baseline: BaselineStats?
    ): Comparison? {
        if (baseline == null) return null

        val difference = todayRmssd - baseline.mean
        val percentChange = if (baseline.mean > 0) {
            (difference / baseline.mean) * 100.0
        } else {
            0.0
        }

        return Comparison(
            difference = roundToDecimals(difference, 1),
            percentChange = roundToDecimals(percentChange, 1),
            isAbove = difference >= 0
        )
    }

    private fun calculateStandardDeviation(values: List<Double>): Double {
        if (values.size < 2) return 0.0
        val mean = values.average()
        val variance = values.map { (it - mean).pow(2) }.average()
        return sqrt(variance)
    }

    private fun roundToDecimals(value: Double, decimals: Int): Double {
        val factor = 10.0.pow(decimals)
        return kotlin.math.round(value * factor) / factor
    }
}

data class Comparison(
    val difference: Double,
    val percentChange: Double,
    val isAbove: Boolean
) {
    fun formatString(): String {
        val sign = if (isAbove) "+" else ""
        val arrow = if (isAbove) "↑" else "↓"
        return "${sign}${difference} ms (${arrow}${kotlin.math.abs(percentChange)}%)"
    }
}
