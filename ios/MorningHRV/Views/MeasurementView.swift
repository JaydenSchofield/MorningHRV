import SwiftUI
import Charts

struct MeasurementView: View {
    @EnvironmentObject var store: HRVStore
    @EnvironmentObject var settings: AppSettings

    var body: some View {
        // Build the controller with the live store/settings dependencies.
        MeasurementContainer(store: store, settings: settings)
    }
}

private struct MeasurementContainer: View {
    @StateObject private var controller: MeasurementController
    @Environment(\.dismiss) private var dismiss
    @State private var completed: HRVReading?

    init(store: HRVStore, settings: AppSettings) {
        _controller = StateObject(wrappedValue: MeasurementController(store: store, settings: settings))
    }

    var body: some View {
        NavigationStack {
            Group {
                switch controller.phase {
                case .scanning:
                    ScanningView(controller: controller)
                case .connecting:
                    StatusView(systemImage: "antenna.radiowaves.left.and.right",
                               title: "Connecting…",
                               subtitle: "Pairing with your heart-rate strap.")
                case .warmingUp:
                    WarmUpView()
                case .measuring:
                    MeasuringView(controller: controller)
                case .processing:
                    StatusView(systemImage: "waveform.path.ecg",
                               title: "Crunching the numbers…",
                               subtitle: "Calculating your HRV and readiness.")
                case .complete(let reading):
                    Color.clear.onAppear { completed = reading }
                case .error(let message):
                    ErrorView(message: message,
                              onRetry: { controller.retry() },
                              onClose: { close() })
                }
            }
            .navigationTitle("Measurement")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarLeading) {
                    Button("Cancel") { close() }
                }
            }
            .navigationDestination(item: $completed) { reading in
                ResultsView(reading: reading, onDone: { close() })
            }
        }
        .onAppear { controller.begin() }
        .interactiveDismissDisabled()
    }

    private func close() {
        controller.cancel()
        dismiss()
    }
}

// MARK: - Phases

private struct ScanningView: View {
    @ObservedObject var controller: MeasurementController

    var body: some View {
        VStack(spacing: 20) {
            HStack(spacing: 12) {
                ProgressView()
                Text("Searching for heart-rate straps…").font(.headline)
            }
            .padding(.top, 40)

            if controller.hr.discovered.isEmpty {
                Text("Make sure your strap is on and awake. Any Bluetooth heart-rate strap that broadcasts RR data will work (Polar, Garmin, Wahoo, Coospo, and more).")
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
                    .multilineTextAlignment(.center)
                    .padding()
            } else {
                List(controller.hr.discovered) { strap in
                    Button {
                        controller.connect(to: strap)
                    } label: {
                        HStack {
                            Image(systemName: "heart.circle.fill").foregroundStyle(.brand)
                            VStack(alignment: .leading) {
                                Text(strap.name).font(.body.weight(.medium))
                                Text("Signal \(strap.rssi) dBm").font(.caption).foregroundStyle(.secondary)
                            }
                            Spacer()
                            Image(systemName: "chevron.right").foregroundStyle(.tertiary)
                        }
                    }
                    .tint(.primary)
                }
                .listStyle(.plain)
            }
            Spacer()
        }
        .padding()
    }
}

private struct WarmUpView: View {
    @State private var pulse = false
    var body: some View {
        VStack(spacing: 20) {
            Image(systemName: "heart.fill")
                .font(.system(size: 72))
                .foregroundStyle(.readinessRed)
                .scaleEffect(pulse ? 1.12 : 0.9)
                .animation(.easeInOut(duration: 0.8).repeatForever(autoreverses: true), value: pulse)
            Text("Getting a clean signal…")
                .font(.title3.weight(.semibold))
            Text("Lie still and breathe normally. Measurement starts automatically on the first stable beat.")
                .font(.subheadline)
                .foregroundStyle(.secondary)
                .multilineTextAlignment(.center)
                .padding(.horizontal)
        }
        .padding()
        .onAppear { pulse = true }
    }
}

private struct MeasuringView: View {
    @ObservedObject var controller: MeasurementController

    private var remaining: Int { max(controller.duration - controller.elapsedSeconds, 0) }
    private var progress: Double {
        controller.duration > 0 ? Double(controller.elapsedSeconds) / Double(controller.duration) : 0
    }

    var body: some View {
        VStack(spacing: 24) {
            VStack(spacing: 4) {
                Text(format(controller.elapsedSeconds))
                    .font(.system(size: 56, weight: .bold, design: .rounded))
                    .foregroundStyle(.brand)
                Text("\(format(remaining)) remaining")
                    .font(.subheadline).foregroundStyle(.secondary)
            }

            ProgressView(value: progress)
                .tint(.brand)

            HStack(spacing: 8) {
                Image(systemName: "heart.fill").foregroundStyle(.readinessRed)
                Text(controller.latestHR > 0 ? "\(controller.latestHR)" : "—")
                    .font(.system(size: 40, weight: .bold, design: .rounded))
                Text("bpm").foregroundStyle(.secondary)
            }

            // Live beat-to-beat variability
            VStack(alignment: .leading, spacing: 8) {
                Text("Beat-to-beat variability").font(.caption).foregroundStyle(.secondary)
                Chart(Array(controller.recentRR.enumerated()), id: \.offset) { idx, rr in
                    LineMark(x: .value("Beat", idx), y: .value("RR", rr))
                        .interpolationMethod(.catmullRom)
                        .foregroundStyle(.brand)
                }
                .chartXAxis(.hidden)
                .frame(height: 80)
            }
            .padding()
            .background(cardBackground)

            HStack {
                stat(title: "Signal quality", value: "\(controller.qualityPercent)%",
                     tint: controller.qualityPercent >= 90 ? .readinessGreen
                          : controller.qualityPercent >= 70 ? .readinessAmber : .readinessRed)
                Spacer()
                stat(title: "Clean beats", value: "\(controller.validSampleCount)", tint: .primary)
            }
            .padding(.horizontal, 4)

            Spacer()
        }
        .padding()
    }

    private func stat(title: String, value: String, tint: Color) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(title).font(.caption).foregroundStyle(.secondary)
            Text(value).font(.title3.weight(.semibold)).foregroundStyle(tint)
        }
    }

    private func format(_ seconds: Int) -> String {
        String(format: "%d:%02d", seconds / 60, seconds % 60)
    }
}

private struct StatusView: View {
    let systemImage: String
    let title: String
    let subtitle: String
    var body: some View {
        VStack(spacing: 16) {
            ProgressView().controlSize(.large)
            Image(systemName: systemImage).font(.system(size: 32)).foregroundStyle(.brand)
            Text(title).font(.title3.weight(.semibold))
            Text(subtitle).font(.subheadline).foregroundStyle(.secondary)
                .multilineTextAlignment(.center)
        }
        .padding()
    }
}

private struct ErrorView: View {
    let message: String
    let onRetry: () -> Void
    let onClose: () -> Void
    var body: some View {
        VStack(spacing: 18) {
            Image(systemName: "exclamationmark.triangle.fill")
                .font(.system(size: 40)).foregroundStyle(.readinessAmber)
            Text("Something went wrong").font(.title3.weight(.semibold))
            Text(message).font(.subheadline).foregroundStyle(.secondary)
                .multilineTextAlignment(.center).padding(.horizontal)
            HStack {
                Button("Close", action: onClose).buttonStyle(.bordered)
                Button("Try Again", action: onRetry).buttonStyle(.borderedProminent)
            }
        }
        .padding()
    }
}
