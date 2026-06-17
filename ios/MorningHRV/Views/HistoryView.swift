import SwiftUI

struct HistoryView: View {
    @EnvironmentObject var store: HRVStore
    @EnvironmentObject var settings: AppSettings

    private var readings: [HRVReading] { store.sorted }
    private var baseline: BaselineStats? {
        BaselineCalculator.calculateBaseline(store.recent(days: 30), periodDays: settings.baselinePeriod)
    }

    var body: some View {
        List {
            if readings.count >= 3 {
                Section {
                    TrendChart(readings: store.recent(days: 30), baseline: baseline, height: 180)
                        .padding(.vertical, 8)
                } header: {
                    Text("Last 30 days")
                }
            }

            if readings.isEmpty {
                ContentUnavailableView("No readings yet",
                                       systemImage: "calendar",
                                       description: Text("Your morning measurements will appear here."))
            } else {
                Section("History") {
                    ForEach(readings) { reading in
                        row(reading)
                    }
                    .onDelete(perform: delete)
                }
            }
        }
        .navigationTitle("History")
        .toolbar {
            if !readings.isEmpty {
                EditButton()
            }
        }
    }

    private func row(_ reading: HRVReading) -> some View {
        HStack {
            Circle().fill(reading.readiness.color).frame(width: 12, height: 12)
            VStack(alignment: .leading, spacing: 2) {
                Text(reading.date).font(.body.weight(.medium))
                Text("RHR \(Int(reading.meanHR)) bpm · quality \(Int(reading.qualityPercent))%")
                    .font(.caption).foregroundStyle(.secondary)
            }
            Spacer()
            VStack(alignment: .trailing, spacing: 2) {
                Text("\(String(format: "%g", reading.rmssd)) ms")
                    .font(.body.weight(.semibold))
                Text(reading.readiness.shortLabel)
                    .font(.caption).foregroundStyle(reading.readiness.color)
            }
        }
    }

    private func delete(at offsets: IndexSet) {
        for index in offsets {
            store.delete(readings[index])
        }
    }
}
