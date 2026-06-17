import SwiftUI

@main
struct MorningHRVApp: App {
    @StateObject private var store = HRVStore()
    @StateObject private var settings = AppSettings()

    var body: some Scene {
        WindowGroup {
            DashboardView()
                .environmentObject(store)
                .environmentObject(settings)
                .preferredColorScheme(settings.appearance.colorScheme)
                .tint(.brand)
        }
    }
}
