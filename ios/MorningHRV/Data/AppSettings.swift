import Foundation
import Combine

/// User-configurable settings, persisted in UserDefaults.
@MainActor
final class AppSettings: ObservableObject {

    @Published var measurementDuration: Int {
        didSet { defaults.set(measurementDuration, forKey: Keys.measurementDuration) }
    }
    @Published var baselinePeriod: Int {
        didSet { defaults.set(baselinePeriod, forKey: Keys.baselinePeriod) }
    }
    @Published var sdThreshold: Double {
        didSet { defaults.set(sdThreshold, forKey: Keys.sdThreshold) }
    }
    /// Identifier + name of the last connected strap, for auto-reconnect.
    @Published var savedStrapID: String? {
        didSet { defaults.set(savedStrapID, forKey: Keys.savedStrapID) }
    }
    @Published var savedStrapName: String? {
        didSet { defaults.set(savedStrapName, forKey: Keys.savedStrapName) }
    }
    @Published var appearance: Appearance {
        didSet { defaults.set(appearance.rawValue, forKey: Keys.appearance) }
    }

    private let defaults = UserDefaults.standard

    init() {
        let d = UserDefaults.standard
        measurementDuration = d.object(forKey: Keys.measurementDuration) as? Int ?? 120
        baselinePeriod = d.object(forKey: Keys.baselinePeriod) as? Int ?? 7
        sdThreshold = d.object(forKey: Keys.sdThreshold) as? Double ?? 1.0
        savedStrapID = d.string(forKey: Keys.savedStrapID)
        savedStrapName = d.string(forKey: Keys.savedStrapName)
        appearance = Appearance(rawValue: d.string(forKey: Keys.appearance) ?? "") ?? .system
    }

    func rememberStrap(id: UUID, name: String) {
        savedStrapID = id.uuidString
        savedStrapName = name
    }

    func forgetStrap() {
        savedStrapID = nil
        savedStrapName = nil
    }

    private enum Keys {
        static let measurementDuration = "measurementDuration"
        static let baselinePeriod = "baselinePeriod"
        static let sdThreshold = "sdThreshold"
        static let savedStrapID = "savedStrapID"
        static let savedStrapName = "savedStrapName"
        static let appearance = "appearance"
    }
}

enum Appearance: String, CaseIterable, Identifiable {
    case system, light, dark
    var id: String { rawValue }
    var label: String {
        switch self {
        case .system: return "System"
        case .light: return "Light"
        case .dark: return "Dark"
        }
    }
}
