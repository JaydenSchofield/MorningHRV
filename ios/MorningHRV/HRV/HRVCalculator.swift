import Foundation

struct HRVResult {
    let rmssd: Double
    let lnRmssd: Double
    let sdnn: Double
    let meanRR: Double
    let meanHR: Double
    let pnn50: Double
    let totalSamples: Int
    let validSamples: Int
    let qualityPercent: Double
}

/// Computes time-domain HRV metrics from a series of beat-to-beat intervals (ms).
enum HRVCalculator {

    static func calculate(rrIntervals: [Int], totalSamples: Int) -> HRVResult? {
        guard rrIntervals.count >= 2 else { return nil }

        let validSamples = rrIntervals.count
        let doubles = rrIntervals.map { Double($0) }

        // Mean RR interval
        let meanRR = doubles.reduce(0, +) / Double(validSamples)

        // Mean HR (bpm)
        let meanHR = meanRR > 0 ? 60000.0 / meanRR : 0.0

        // RMSSD: root mean square of successive differences
        var successiveDiffs: [Double] = []
        successiveDiffs.reserveCapacity(validSamples - 1)
        for i in 1..<validSamples {
            successiveDiffs.append(doubles[i] - doubles[i - 1])
        }
        let rmssd = successiveDiffs.isEmpty
            ? 0.0
            : (successiveDiffs.map { $0 * $0 }.reduce(0, +) / Double(successiveDiffs.count)).squareRoot()

        // ln(RMSSD)
        let lnRmssd = rmssd > 0 ? log(rmssd) : 0.0

        // SDNN
        let sdnn = standardDeviation(doubles)

        // pNN50
        let pnn50: Double
        if successiveDiffs.isEmpty {
            pnn50 = 0.0
        } else {
            let countAbove50 = successiveDiffs.filter { abs($0) > 50.0 }.count
            pnn50 = (Double(countAbove50) / Double(successiveDiffs.count)) * 100.0
        }

        let qualityPercent = totalSamples > 0
            ? (Double(validSamples) / Double(totalSamples)) * 100.0
            : 0.0

        return HRVResult(
            rmssd: rmssd.rounded(to: 1),
            lnRmssd: lnRmssd.rounded(to: 2),
            sdnn: sdnn.rounded(to: 1),
            meanRR: meanRR.rounded(to: 1),
            meanHR: meanHR.rounded(to: 0),
            pnn50: pnn50.rounded(to: 1),
            totalSamples: totalSamples,
            validSamples: validSamples,
            qualityPercent: qualityPercent.rounded(to: 1)
        )
    }

    private static func standardDeviation(_ values: [Double]) -> Double {
        guard !values.isEmpty else { return 0.0 }
        let mean = values.reduce(0, +) / Double(values.count)
        let variance = values.map { pow($0 - mean, 2) }.reduce(0, +) / Double(values.count)
        return variance.squareRoot()
    }
}

extension Double {
    func rounded(to decimals: Int) -> Double {
        let factor = pow(10.0, Double(decimals))
        return (self * factor).rounded() / factor
    }
}
