import SwiftUI
import Charts

/// RMSSD trend line over recent readings, with the rolling baseline band.
struct TrendChart: View {
    let readings: [HRVReading]      // expected newest-first or any order
    let baseline: BaselineStats?
    var height: CGFloat = 160

    private var points: [HRVReading] {
        readings.sorted { $0.timestamp < $1.timestamp }
    }

    var body: some View {
        Chart {
            if let baseline {
                // Baseline band: mean ± 1 SD
                RectangleMark(
                    yStart: .value("Low", baseline.mean - baseline.sd),
                    yEnd: .value("High", baseline.mean + baseline.sd)
                )
                .foregroundStyle(.gray.opacity(0.12))

                RuleMark(y: .value("Baseline", baseline.mean))
                    .lineStyle(StrokeStyle(lineWidth: 1, dash: [4, 4]))
                    .foregroundStyle(.gray.opacity(0.6))
            }

            ForEach(points) { reading in
                LineMark(
                    x: .value("Date", reading.localDate),
                    y: .value("RMSSD", reading.rmssd)
                )
                .interpolationMethod(.catmullRom)
                .foregroundStyle(Color.brand)

                PointMark(
                    x: .value("Date", reading.localDate),
                    y: .value("RMSSD", reading.rmssd)
                )
                .foregroundStyle(reading.readiness.color)
                .symbolSize(60)
            }
        }
        .chartXAxis {
            AxisMarks(values: .stride(by: .day)) { _ in
                AxisGridLine()
                AxisValueLabel(format: .dateTime.day().month(.abbreviated))
            }
        }
        .chartYAxis {
            AxisMarks { AxisGridLine(); AxisValueLabel() }
        }
        .frame(height: height)
    }
}
