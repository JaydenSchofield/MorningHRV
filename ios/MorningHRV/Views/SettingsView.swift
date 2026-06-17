import SwiftUI

struct SettingsView: View {
    @EnvironmentObject var settings: AppSettings
    @EnvironmentObject var store: HRVStore
    @State private var showDeleteConfirm = false

    private let durations = [60, 90, 120, 180, 300]
    private let baselinePeriods = [7, 14, 30]

    var body: some View {
        Form {
            Section("Heart-rate strap") {
                if let name = settings.savedStrapName {
                    HStack {
                        Label(name, systemImage: "heart.circle.fill")
                        Spacer()
                        Button("Forget") { settings.forgetStrap() }
                            .foregroundStyle(.red)
                    }
                } else {
                    Text("No strap paired yet. You'll pick one when you start a measurement.")
                        .foregroundStyle(.secondary)
                }
                Text("Works with any Bluetooth strap that broadcasts RR/beat-to-beat data — Polar, Garmin, Wahoo, Coospo and others.")
                    .font(.caption).foregroundStyle(.secondary)
            }

            Section("Measurement") {
                Picker("Duration", selection: $settings.measurementDuration) {
                    ForEach(durations, id: \.self) { secs in
                        Text(durationLabel(secs)).tag(secs)
                    }
                }
            }

            Section {
                Picker("Baseline window", selection: $settings.baselinePeriod) {
                    ForEach(baselinePeriods, id: \.self) { days in
                        Text("\(days) days").tag(days)
                    }
                }
                VStack(alignment: .leading) {
                    HStack {
                        Text("Sensitivity")
                        Spacer()
                        Text(String(format: "%.1f SD", settings.sdThreshold))
                            .foregroundStyle(.secondary)
                    }
                    Slider(value: $settings.sdThreshold, in: 0.5...2.0, step: 0.1)
                }
            } header: {
                Text("Readiness")
            } footer: {
                Text("A smaller SD threshold makes the red light trigger more easily; larger is more forgiving.")
            }

            Section("Appearance") {
                Picker("Theme", selection: $settings.appearance) {
                    ForEach(Appearance.allCases) { a in
                        Text(a.label).tag(a)
                    }
                }
                .pickerStyle(.segmented)
            }

            Section("Data") {
                Button(role: .destructive) {
                    showDeleteConfirm = true
                } label: {
                    Label("Delete all readings", systemImage: "trash")
                }
            }

            Section {
                LabeledContent("Readings stored", value: "\(store.readings.count)")
                LabeledContent("Version", value: "1.0")
            }
        }
        .navigationTitle("Settings")
        .navigationBarTitleDisplayMode(.inline)
        .confirmationDialog("Delete all readings? This can't be undone.",
                            isPresented: $showDeleteConfirm, titleVisibility: .visible) {
            Button("Delete everything", role: .destructive) { store.deleteAll() }
            Button("Cancel", role: .cancel) {}
        }
    }

    private func durationLabel(_ seconds: Int) -> String {
        seconds % 60 == 0 ? "\(seconds / 60) min" : "\(seconds) sec"
    }
}
