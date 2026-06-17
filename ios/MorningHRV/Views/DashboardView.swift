import SwiftUI

struct DashboardView: View {
    @EnvironmentObject var store: HRVStore
    @EnvironmentObject var settings: AppSettings
    @State private var showMeasurement = false

    private var recent: [HRVReading] { store.recent(days: 30) }
    private var baseline: BaselineStats? {
        BaselineCalculator.calculateBaseline(recent, periodDays: settings.baselinePeriod)
    }
    private var dual: DualBaselineResult? { BaselineCalculator.calculateDualBaseline(recent) }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 24) {
                    if let today = store.todayReading {
                        TodayCard(reading: today, baseline: baseline, trend: dual?.trend)
                    } else {
                        EmptyTodayCard()
                    }

                    if store.recent(days: 30).count >= 3 {
                        trendSection
                    }

                    startButton
                }
                .padding()
            }
            .navigationTitle("Morning HRV")
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    NavigationLink {
                        HistoryView()
                    } label: { Image(systemName: "calendar") }
                }
                ToolbarItem(placement: .topBarTrailing) {
                    NavigationLink {
                        SettingsView()
                    } label: { Image(systemName: "gearshape") }
                }
            }
            .fullScreenCover(isPresented: $showMeasurement) {
                MeasurementView()
            }
        }
    }

    private var trendSection: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack {
                Text("Trend").font(.headline)
                Spacer()
                if let trend = dual?.trend {
                    TrendBadge(trend: trend)
                }
            }
            TrendChart(readings: store.recent(days: settings.baselinePeriod == 7 ? 14 : 30),
                       baseline: baseline)
            if let baseline {
                HStack {
                    statPill(title: "\(settings.baselinePeriod)-day avg", value: "\(baseline.rollingAvg7d) ms")
                    Spacer()
                    statPill(title: "Variability (CV)", value: "\(baseline.cv)%")
                }
            }
        }
        .padding()
        .background(cardBackground)
    }

    private var startButton: some View {
        Button {
            showMeasurement = true
        } label: {
            Label(store.todayReading == nil ? "Start Morning Measurement" : "New Measurement",
                  systemImage: "play.fill")
                .font(.headline)
                .frame(maxWidth: .infinity)
                .padding(.vertical, 8)
        }
        .buttonStyle(.borderedProminent)
        .controlSize(.large)
    }

    private func statPill(title: String, value: String) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(title).font(.caption).foregroundStyle(.secondary)
            Text(value).font(.title3.weight(.semibold))
        }
    }
}

// MARK: - Today

private struct TodayCard: View {
    let reading: HRVReading
    let baseline: BaselineStats?
    let trend: TrendInfo?

    private var comparison: Comparison? {
        BaselineCalculator.calculateComparison(todayRmssd: reading.rmssd, baseline: baseline)
    }

    var body: some View {
        VStack(spacing: 20) {
            ReadinessIndicator(readiness: reading.readiness)

            Text(reading.readiness.detail)
                .font(.subheadline)
                .foregroundStyle(.secondary)
                .multilineTextAlignment(.center)
                .padding(.horizontal)

            VStack(spacing: 0) {
                Text(String(format: "%g", reading.rmssd))
                    .font(.system(size: 72, weight: .bold, design: .rounded))
                    .foregroundStyle(reading.readiness.color)
                Text("RMSSD (ms)")
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
            }

            HStack(spacing: 20) {
                metric(icon: "heart.fill", tint: .readinessRed,
                       value: "\(Int(reading.meanHR))", label: "Resting HR")
                metric(icon: "waveform.path.ecg", tint: .brand,
                       value: String(format: "%g", reading.lnRmssd), label: "ln(RMSSD)")
            }

            if let comparison {
                Text("Today vs \(baseline?.dataPointCount ?? 0)-reading avg: \(comparison.formatString())")
                    .font(.subheadline.weight(.medium))
                    .foregroundStyle(comparison.isAbove ? .readinessGreen : .secondary)
            }
        }
        .padding()
        .frame(maxWidth: .infinity)
        .background(cardBackground)
    }

    private func metric(icon: String, tint: Color, value: String, label: String) -> some View {
        VStack(spacing: 4) {
            HStack(spacing: 6) {
                Image(systemName: icon).foregroundStyle(tint)
                Text(value).font(.title3.weight(.semibold))
            }
            Text(label).font(.caption).foregroundStyle(.secondary)
        }
    }
}

private struct EmptyTodayCard: View {
    var body: some View {
        VStack(spacing: 14) {
            Image(systemName: "sun.max.fill")
                .font(.system(size: 44))
                .foregroundStyle(.readinessAmber)
            Text("No reading yet today")
                .font(.title3.weight(.semibold))
            Text("Take your morning HRV measurement to see today's training readiness.")
                .font(.subheadline)
                .foregroundStyle(.secondary)
                .multilineTextAlignment(.center)
        }
        .padding(28)
        .frame(maxWidth: .infinity)
        .background(cardBackground)
    }
}

struct TrendBadge: View {
    let trend: TrendInfo
    private var icon: String {
        switch trend.direction {
        case .improving: return "arrow.up.right"
        case .declining: return "arrow.down.right"
        case .stable: return "arrow.right"
        case .insufficientData: return "hourglass"
        }
    }
    private var color: Color {
        switch trend.direction {
        case .improving: return .readinessGreen
        case .declining: return .readinessRed
        case .stable: return .secondary
        case .insufficientData: return .secondary
        }
    }
    var body: some View {
        Label(trend.direction.label, systemImage: icon)
            .font(.caption.weight(.semibold))
            .foregroundStyle(color)
            .padding(.horizontal, 10).padding(.vertical, 5)
            .background(Capsule().fill(color.opacity(0.12)))
    }
}

var cardBackground: some View {
    RoundedRectangle(cornerRadius: 20, style: .continuous)
        .fill(Color(.secondarySystemGroupedBackground))
}

#Preview {
    DashboardView()
        .environmentObject(HRVStore())
        .environmentObject(AppSettings())
}
