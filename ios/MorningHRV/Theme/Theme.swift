import SwiftUI

extension Color {
    static let readinessGreen = Color(red: 0.18, green: 0.72, blue: 0.42)
    static let readinessAmber = Color(red: 0.98, green: 0.71, blue: 0.15)
    static let readinessRed = Color(red: 0.90, green: 0.30, blue: 0.27)

    static let brand = Color(red: 0.20, green: 0.45, blue: 0.95)
}

extension Readiness {
    var color: Color {
        switch self {
        case .green: return .readinessGreen
        case .amber: return .readinessAmber
        case .red: return .readinessRed
        }
    }
}

extension Appearance {
    var colorScheme: ColorScheme? {
        switch self {
        case .system: return nil
        case .light: return .light
        case .dark: return .dark
        }
    }
}
