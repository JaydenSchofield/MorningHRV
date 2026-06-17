import Foundation
import Combine

/// Local persistence for HRV readings, backed by a JSON file in Application Support.
/// Kept deliberately simple — no external database dependency.
@MainActor
final class HRVStore: ObservableObject {

    @Published private(set) var readings: [HRVReading] = []

    private let fileURL: URL

    init() {
        let dir = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask)[0]
        try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
        fileURL = dir.appendingPathComponent("hrv_readings.json")
        load()
    }

    /// Most recent reading taken today (local date), if any.
    var todayReading: HRVReading? {
        let today = Self.dateString(for: Date())
        return readings.first { $0.date == today }
    }

    /// Readings sorted newest-first.
    var sorted: [HRVReading] {
        readings.sorted { $0.timestamp > $1.timestamp }
    }

    func recent(days: Int) -> [HRVReading] {
        sorted.filter { $0.isWithinDays(days) }
    }

    @discardableResult
    func insert(_ reading: HRVReading) -> HRVReading {
        readings.append(reading)
        save()
        return reading
    }

    func delete(_ reading: HRVReading) {
        readings.removeAll { $0.id == reading.id }
        save()
    }

    func deleteAll() {
        readings = []
        save()
    }

    // MARK: - Persistence

    private func load() {
        guard let data = try? Data(contentsOf: fileURL) else { return }
        if let decoded = try? JSONDecoder().decode([HRVReading].self, from: data) {
            readings = decoded
        }
    }

    private func save() {
        if let data = try? JSONEncoder().encode(readings) {
            try? data.write(to: fileURL, options: .atomic)
        }
    }

    // MARK: - Helpers

    static func dateString(for date: Date) -> String {
        formatter.string(from: date)
    }

    private static let formatter: DateFormatter = {
        let f = DateFormatter()
        f.dateFormat = "yyyy-MM-dd"
        f.locale = Locale(identifier: "en_US_POSIX")
        return f
    }()
}
