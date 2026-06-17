import SwiftUI

/// Shown immediately after a measurement completes.
struct ResultsView: View {
    let reading: HRVReading
    let onDone: () -> Void

    @EnvironmentObject var store: HRVStore
    @EnvironmentObject var settings: AppSettings

    private var baseline: BaselineStats? {
        // Exclude the just-saved reading so the comparison is vs prior baseline.
        let prior = store.recent(days: 30).filter { $0.id != reading.id }
        return BaselineCalculator.calculateBaseline(prior, periodDays: settings.baselinePeriod)
    }
    private var comparison: Comparison? {
        BaselineCalculator.calculateComparison(todayRmssd: reading.rmssd, baseline: baseline)
    }

    var body: some View {
        ScrollView {
            VStack(spacing: 24) {
                ReadinessIndicator(readiness: reading.readiness)

                Text(reading.readiness.detail)
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
                    .multilineTextAlignment(.center)
                    .padding(.horizontal)

                Text(String(format: "%g", reading.rmssd))
                    .font(.system(size: 72, weight: .bold, design: .rounded))
                    .foregroundStyle(reading.readiness.color)
                + Text(" ms").font(.title3).foregroundStyle(.secondary)

                if let comparison {
                    Text("vs your \(settings.baselinePeriod)-day average: \(comparison.formatString())")
                        .font(.subheadline.weight(.medium))
                        .foregroundStyle(comparison.isAbove ? .readinessGreen : .secondary)
                }

                metricsGrid

                ShareLink(item: shareText) {
                    Label("Share / Copy RMSSD", systemImage: "square.and.arrow.up")
                        .frame(maxWidth: .infinity).padding(.vertical, 8)
                }
                .buttonStyle(.bordered)

                Button("Done", action: onDone)
                    .buttonStyle(.borderedProminent)
                    .controlSize(.large)
                    .frame(maxWidth: .infinity)
            }
            .padding()
        }
        .navigationTitle("Results")
        .navigationBarTitleDisplayMode(.inline)
        .navigationBarBackButtonHidden()
    }

    private var metricsGrid: some View {
        let cols = [GridItem(.flexible()), GridItem(.flexible())]
        return LazyVGrid(columns: cols, spacing: 12) {
            metric("Resting HR", "\(Int(reading.meanHR)) bpm")
            metric("ln(RMSSD)", String(format: "%g", reading.lnRmssd))
            metric("SDNN", "\(reading.sdnn) ms")
            metric("pNN50", "\(reading.pnn50)%")
            metric("Signal quality", "\(Int(reading.qualityPercent))%")
            metric("Clean beats", "\(reading.validSamples)")
        }
    }

    private func metric(_ title: String, _ value: String) -> some View {
        VStack(spacing: 4) {
            Text(value).font(.title3.weight(.semibold))
            Text(title).font(.caption).foregroundStyle(.secondary)
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 14)
        .background(cardBackground)
    }

    private var shareText: String {
        "Morning HRV \(reading.date): RMSSD \(reading.rmssd) ms, RHR \(Int(reading.meanHR)) bpm, readiness \(reading.readiness.shortLabel)."
    }
}
