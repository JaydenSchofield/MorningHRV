import Foundation

/// A single morning HRV measurement, stored locally.
struct HRVReading: Codable, Identifiable, Equatable, Hashable {
    var id: UUID = UUID()
    /// Epoch milliseconds, matching the Android schema for easy portability.
    var timestamp: Int64
    /// "yyyy-MM-dd" local date string.
    var date: String
    var rmssd: Double
    var lnRmssd: Double
    var sdnn: Double
    var meanRR: Double
    var meanHR: Double
    var pnn50: Double
    var durationSeconds: Int
    var totalSamples: Int
    var validSamples: Int
    var qualityPercent: Double
    var readiness: Readiness
    var notes: String = ""

    func isWithinDays(_ days: Int) -> Bool {
        let now = Int64(Date().timeIntervalSince1970 * 1000)
        let daysInMillis = Int64(days) * 24 * 60 * 60 * 1000
        return (now - timestamp) <= daysInMillis
    }

    var localDate: Date {
        Date(timeIntervalSince1970: Double(timestamp) / 1000.0)
    }
}

/// Traffic-light training readiness.
enum Readiness: String, Codable, CaseIterable {
    case green = "GREEN"
    case amber = "AMBER"
    case red = "RED"

    var headline: String {
        switch self {
        case .green: return "Train as planned"
        case .amber: return "Proceed with awareness"
        case .red: return "Back off — easy or rest"
        }
    }

    var detail: String {
        switch self {
        case .green: return "Your nervous system looks recovered. Green light for your planned session."
        case .amber: return "Slightly below your norm. Train, but keep an eye on how you feel and dial back if needed."
        case .red: return "Recovery is suppressed. Swap for easy aerobic work or rest — pushing today carries more risk than reward."
        }
    }

    var shortLabel: String {
        switch self {
        case .green: return "Green"
        case .amber: return "Amber"
        case .red: return "Red"
        }
    }
}
