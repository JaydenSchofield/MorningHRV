import Foundation

struct FilterSettings {
    var rrMin: Int = 300   // 300 ms = 200 bpm
    var rrMax: Int = 2000  // 2000 ms = 30 bpm
}

/// Filters implausible beat-to-beat intervals before HRV calculation.
///
/// Standard BLE heart-rate straps report RR intervals directly (no error/blocker
/// flags like Polar's PPG stream), so artifact rejection here is range-based plus
/// an outlier pass.
enum ArtifactFilter {

    static func isValid(_ rr: Int, settings: FilterSettings = FilterSettings()) -> Bool {
        rr >= settings.rrMin && rr <= settings.rrMax
    }

    /// Removes RR intervals more than `sdMultiplier` SDs from the mean.
    static func removeOutliers(_ rrValues: [Int], sdMultiplier: Double = 3.0) -> [Int] {
        guard rrValues.count >= 3 else { return rrValues }
        let doubles = rrValues.map { Double($0) }
        let mean = doubles.reduce(0, +) / Double(doubles.count)
        let variance = doubles.map { pow($0 - mean, 2) }.reduce(0, +) / Double(doubles.count)
        let sd = variance.squareRoot()
        let lower = mean - sdMultiplier * sd
        let upper = mean + sdMultiplier * sd
        return rrValues.filter { Double($0) >= lower && Double($0) <= upper }
    }

    static func calculateQuality(totalSamples: Int, validSamples: Int) -> Double {
        guard totalSamples > 0 else { return 0.0 }
        return (Double(validSamples) / Double(totalSamples)) * 100.0
    }
}
