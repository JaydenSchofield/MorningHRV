import Foundation

/// Trend direction for HRV over time.
/// Based on "smallest worthwhile change" (SWC) = 0.5 SD from HRV research.
enum TrendDirection {
    case improving       // HRV trending upward (good recovery)
    case declining       // HRV trending downward (accumulating fatigue)
    case stable          // Within normal variation
    case insufficientData

    var label: String {
        switch self {
        case .improving: return "Improving"
        case .declining: return "Declining"
        case .stable: return "Stable"
        case .insufficientData: return "Building baseline"
        }
    }
}

struct TrendInfo {
    let direction: TrendDirection
    let magnitude: Double          // SDs from long-term baseline (positive = above)
    let consecutiveReadings: Int
    let shortTermMean: Double       // 7-day mean
    let longTermMean: Double?       // 30-day mean (nil if insufficient data)
}

struct BaselineStats {
    let mean: Double
    let sd: Double
    let cv: Double
    let rollingAvg7d: Double
    let dataPointCount: Int
    let confidence: Double          // 0.0 to 1.0 — overall baseline reliability
    let coverageRatio: Double       // Ratio of period days with measurements
    let daysSinceLastReading: Int
    let maxGapDays: Int
    let weightedMean: Double         // Exponentially weighted (recent values weighted more)
}

struct DualBaselineResult {
    let shortTerm: BaselineStats
    let longTerm: BaselineStats?
    let trend: TrendInfo
}

struct Comparison {
    let difference: Double
    let percentChange: Double
    let isAbove: Bool

    func formatString() -> String {
        let sign = isAbove ? "+" : ""
        let arrow = isAbove ? "↑" : "↓"
        return "\(sign)\(difference) ms (\(arrow)\(abs(percentChange))%)"
    }
}

/// Rolling baseline, confidence weighting, trend detection and traffic-light readiness.
///
/// Scientific basis mirrors the Android implementation:
/// - Plews et al.: 3–5 recordings/week for a reliable baseline
/// - HRV4Training: 7-day short-term vs 30-day long-term baselines
/// - SWC = 0.5 SD threshold for a meaningful change
enum BaselineCalculator {

    private static let decayHalfLifeDays = 4.0
    private static let minReadingsForFullConfidence = 5
    private static let longTermPeriodDays = 30
    private static let minReadingsForLongTerm = 10
    private static let swcMultiplier = 0.5
    private static let minConsecutiveForTrend = 3

    private static let calendar = Calendar.current
    private static let dateFormatter: DateFormatter = {
        let f = DateFormatter()
        f.dateFormat = "yyyy-MM-dd"
        f.locale = Locale(identifier: "en_US_POSIX")
        return f
    }()

    // MARK: - Baseline

    static func calculateBaseline(_ readings: [HRVReading], periodDays: Int = 7) -> BaselineStats? {
        guard !readings.isEmpty else { return nil }
        let recent = readings.filter { $0.isWithinDays(periodDays) }
        guard !recent.isEmpty else { return nil }

        let values = recent.map { $0.rmssd }
        let mean = values.reduce(0, +) / Double(values.count)
        let sd = standardDeviation(values)
        let cv = mean > 0 ? (sd / mean) * 100.0 : 0.0

        let today = startOfToday()
        let sortedByDate = recent.sorted { $0.timestamp > $1.timestamp }

        let daysSinceLastReading = daysSinceLast(sortedByDate, today: today)
        let coverageRatio = coverage(recent, periodDays: periodDays, today: today)
        let maxGapDays = maxGap(recent)
        let weightedMean = exponentialWeightedMean(recent, today: today)

        let confidence = confidenceScore(
            dataPointCount: recent.count,
            coverageRatio: coverageRatio,
            daysSinceLastReading: daysSinceLastReading,
            maxGapDays: maxGapDays
        )

        return BaselineStats(
            mean: mean.rounded(to: 1),
            sd: sd.rounded(to: 1),
            cv: cv.rounded(to: 1),
            rollingAvg7d: mean.rounded(to: 1),
            dataPointCount: recent.count,
            confidence: confidence.rounded(to: 2),
            coverageRatio: coverageRatio.rounded(to: 2),
            daysSinceLastReading: daysSinceLastReading,
            maxGapDays: maxGapDays,
            weightedMean: weightedMean.rounded(to: 1)
        )
    }

    static func calculateDualBaseline(_ readings: [HRVReading]) -> DualBaselineResult? {
        guard let shortTerm = calculateBaseline(readings, periodDays: 7) else { return nil }
        var longTerm = calculateBaseline(readings, periodDays: longTermPeriodDays)
        if let lt = longTerm, lt.dataPointCount < minReadingsForLongTerm {
            longTerm = nil
        }
        let trend = detectTrend(readings, shortTerm: shortTerm, longTerm: longTerm)
        return DualBaselineResult(shortTerm: shortTerm, longTerm: longTerm, trend: trend)
    }

    // MARK: - Trend

    static func detectTrend(_ readings: [HRVReading], shortTerm: BaselineStats, longTerm: BaselineStats?) -> TrendInfo {
        let consecutive = consecutiveRecentReadings(readings)

        if consecutive < minConsecutiveForTrend {
            return TrendInfo(direction: .insufficientData, magnitude: 0,
                             consecutiveReadings: consecutive,
                             shortTermMean: shortTerm.mean, longTermMean: longTerm?.mean)
        }
        guard let longTerm else {
            return TrendInfo(direction: .insufficientData, magnitude: 0,
                             consecutiveReadings: consecutive,
                             shortTermMean: shortTerm.mean, longTermMean: nil)
        }

        let deviation = shortTerm.mean - longTerm.mean
        let magnitude = longTerm.sd > 0 ? deviation / longTerm.sd : 0.0

        let direction: TrendDirection
        if magnitude > swcMultiplier { direction = .improving }
        else if magnitude < -swcMultiplier { direction = .declining }
        else { direction = .stable }

        return TrendInfo(direction: direction, magnitude: magnitude.rounded(to: 2),
                         consecutiveReadings: consecutive,
                         shortTermMean: shortTerm.mean, longTermMean: longTerm.mean)
    }

    // MARK: - Readiness (traffic light)

    static func assessReadiness(
        todayRmssd: Double,
        baseline: BaselineStats?,
        consecutiveDaysBelowBaseline: Int,
        sdThreshold: Double = 1.0,
        trend: TrendInfo? = nil
    ) -> Readiness {
        guard let baseline, baseline.dataPointCount >= 3 else {
            return .green
        }

        let comparisonMean = baseline.confidence >= 0.5 ? baseline.weightedMean : baseline.mean

        let adjustedSdThreshold = adjustSdThreshold(
            base: sdThreshold,
            confidence: baseline.confidence,
            daysSinceLastReading: baseline.daysSinceLastReading
        )

        let isSignificantlyBelow = todayRmssd < (comparisonMean - adjustedSdThreshold * baseline.sd)

        var consecutiveThreshold: Int
        if baseline.confidence >= 0.7 { consecutiveThreshold = 2 }
        else if baseline.confidence >= 0.4 { consecutiveThreshold = 3 }
        else { consecutiveThreshold = 4 }

        var trendAdjustment = 0.0
        switch trend?.direction {
        case .declining:
            consecutiveThreshold = max(consecutiveThreshold - 1, 1)
            trendAdjustment = -0.2
        case .improving:
            consecutiveThreshold += 1
            trendAdjustment = 0.1
        default:
            break
        }

        let adjustedComparisonMean = comparisonMean + (baseline.sd * trendAdjustment)

        if consecutiveDaysBelowBaseline >= consecutiveThreshold ||
            (isSignificantlyBelow && baseline.confidence >= 0.4) {
            return .red
        }
        if todayRmssd < adjustedComparisonMean {
            return .amber
        }
        return .green
    }

    private static func adjustSdThreshold(base: Double, confidence: Double, daysSinceLastReading: Int) -> Double {
        let confidenceMultiplier = 1.0 + (1.0 - confidence) * 1.0
        let gapMultiplier: Double
        switch daysSinceLastReading {
        case 0, 1: gapMultiplier = 1.0
        case 2: gapMultiplier = 1.1
        case 3: gapMultiplier = 1.2
        default: gapMultiplier = 1.3
        }
        return base * confidenceMultiplier * gapMultiplier
    }

    static func calculateConsecutiveDaysBelowBaseline(_ readings: [HRVReading], baselineMean: Double) -> Int {
        guard !readings.isEmpty else { return 0 }
        let sorted = readings.sorted { $0.timestamp > $1.timestamp }

        var consecutiveDays = 0
        var previousDate: Date?

        for reading in sorted {
            guard let currentDate = parseDate(reading.date) else { continue }
            if reading.rmssd < baselineMean {
                if previousDate == nil {
                    consecutiveDays += 1
                    previousDate = currentDate
                } else {
                    let daysDiff = daysBetween(currentDate, previousDate!)
                    if daysDiff <= 1 {
                        consecutiveDays += 1
                        previousDate = currentDate
                    } else {
                        break
                    }
                }
            } else {
                break
            }
        }
        return consecutiveDays
    }

    static func calculateComparison(todayRmssd: Double, baseline: BaselineStats?) -> Comparison? {
        guard let baseline else { return nil }
        let difference = todayRmssd - baseline.mean
        let percentChange = baseline.mean > 0 ? (difference / baseline.mean) * 100.0 : 0.0
        return Comparison(
            difference: difference.rounded(to: 1),
            percentChange: percentChange.rounded(to: 1),
            isAbove: difference >= 0
        )
    }

    // MARK: - Helpers

    private static func consecutiveRecentReadings(_ readings: [HRVReading]) -> Int {
        guard !readings.isEmpty else { return 0 }
        let today = startOfToday()
        let sortedDates = readings.compactMap { parseDate($0.date) }.sorted(by: >)
        guard let firstDate = sortedDates.first else { return 0 }
        if daysBetween(firstDate, today) > 1 { return 0 }

        var count = 1
        var previous = firstDate
        for i in 1..<sortedDates.count {
            let gap = daysBetween(sortedDates[i], previous)
            if gap <= 1 {
                count += 1
                previous = sortedDates[i]
            } else {
                break
            }
        }
        return count
    }

    private static func daysSinceLast(_ sortedReadings: [HRVReading], today: Date) -> Int {
        guard let first = sortedReadings.first, let last = parseDate(first.date) else { return Int.max }
        return max(daysBetween(last, today), 0)
    }

    private static func coverage(_ readings: [HRVReading], periodDays: Int, today: Date) -> Double {
        guard !readings.isEmpty else { return 0.0 }
        let measurementDates = Set(readings.compactMap { parseDate($0.date) })
        var daysWithMeasurements = 0
        for offset in 0..<periodDays {
            if let day = calendar.date(byAdding: .day, value: -offset, to: today),
               measurementDates.contains(calendar.startOfDay(for: day)) {
                daysWithMeasurements += 1
            }
        }
        return Double(daysWithMeasurements) / Double(periodDays)
    }

    private static func maxGap(_ readings: [HRVReading]) -> Int {
        let dates = readings.compactMap { parseDate($0.date) }.sorted()
        guard dates.count >= 2 else { return 0 }
        var maxGap = 0
        for i in 1..<dates.count {
            maxGap = max(maxGap, daysBetween(dates[i - 1], dates[i]))
        }
        return maxGap
    }

    private static func exponentialWeightedMean(_ readings: [HRVReading], today: Date) -> Double {
        guard !readings.isEmpty else { return 0.0 }
        let decayFactor = log(2.0) / decayHalfLifeDays
        var weightedSum = 0.0
        var totalWeight = 0.0
        for reading in readings {
            let daysAgo: Double
            if let d = parseDate(reading.date) {
                daysAgo = max(Double(daysBetween(d, today)), 0.0)
            } else {
                daysAgo = 0.0
            }
            let weight = exp(-decayFactor * daysAgo)
            weightedSum += reading.rmssd * weight
            totalWeight += weight
        }
        if totalWeight > 0 { return weightedSum / totalWeight }
        return readings.map { $0.rmssd }.reduce(0, +) / Double(readings.count)
    }

    private static func confidenceScore(dataPointCount: Int, coverageRatio: Double,
                                        daysSinceLastReading: Int, maxGapDays: Int) -> Double {
        let countFactor = min(max(Double(dataPointCount) / Double(minReadingsForFullConfidence), 0.0), 1.0)
        let coverageFactor = coverageRatio
        let recencyFactor = min(max(exp(-log(2.0) * Double(daysSinceLastReading) / 2.0), 0.0), 1.0)
        let gapFactor: Double
        switch maxGapDays {
        case ...1: gapFactor = 1.0
        case 2: gapFactor = 0.9
        case 3: gapFactor = 0.75
        case 4: gapFactor = 0.6
        default: gapFactor = max(0.5 / Double(maxGapDays), 0.2)
        }
        let confidence = countFactor * 0.30 + coverageFactor * 0.30 + recencyFactor * 0.25 + gapFactor * 0.15
        return min(max(confidence, 0.0), 1.0)
    }

    private static func standardDeviation(_ values: [Double]) -> Double {
        guard values.count >= 2 else { return 0.0 }
        let mean = values.reduce(0, +) / Double(values.count)
        let variance = values.map { pow($0 - mean, 2) }.reduce(0, +) / Double(values.count)
        return variance.squareRoot()
    }

    private static func parseDate(_ string: String) -> Date? {
        dateFormatter.date(from: string).map { calendar.startOfDay(for: $0) }
    }

    private static func startOfToday() -> Date {
        calendar.startOfDay(for: Date())
    }

    private static func daysBetween(_ from: Date, _ to: Date) -> Int {
        calendar.dateComponents([.day], from: from, to: to).day ?? 0
    }
}
