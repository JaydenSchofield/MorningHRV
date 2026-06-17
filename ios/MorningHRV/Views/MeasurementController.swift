import Foundation
import Combine

enum MeasurementPhase: Equatable {
    case scanning
    case connecting
    case warmingUp        // connected, waiting for stable beat-to-beat data
    case measuring
    case processing
    case complete(HRVReading)
    case error(String)
}

/// Drives a single morning measurement end to end.
@MainActor
final class MeasurementController: ObservableObject {

    @Published var phase: MeasurementPhase = .scanning
    @Published var elapsedSeconds: Int = 0
    @Published var latestHR: Int = 0
    @Published var validSampleCount: Int = 0
    @Published var totalSampleCount: Int = 0
    @Published var recentRR: [Int] = []

    let hr = HeartRateManager()

    private let store: HRVStore
    private let settings: AppSettings
    private var cancellables = Set<AnyCancellable>()
    private var collected: [Int] = []
    private var totalReceived = 0
    private var timer: Timer?
    private var startedTimer = false

    var duration: Int { settings.measurementDuration }
    var qualityPercent: Int {
        totalSampleCount > 0 ? Int(Double(validSampleCount) / Double(totalSampleCount) * 100) : 0
    }

    init(store: HRVStore, settings: AppSettings) {
        self.store = store
        self.settings = settings

        hr.onRRInterval = { [weak self] rr in
            self?.handleRR(rr)
        }
        hr.$latestHR
            .receive(on: RunLoop.main)
            .sink { [weak self] in self?.latestHR = $0 }
            .store(in: &cancellables)
        hr.$state
            .receive(on: RunLoop.main)
            .sink { [weak self] in self?.handleState($0) }
            .store(in: &cancellables)
    }

    // MARK: - Lifecycle

    func begin() {
        if let idString = settings.savedStrapID, let id = UUID(uuidString: idString) {
            phase = .connecting
            hr.autoConnect(to: id, name: settings.savedStrapName ?? "Heart Rate Sensor")
        } else {
            phase = .scanning
            hr.startScanning()
        }
    }

    func connect(to strap: DiscoveredStrap) {
        settings.rememberStrap(id: strap.id, name: strap.name)
        phase = .connecting
        hr.connect(strap.id, name: strap.name)
    }

    func cancel() {
        timer?.invalidate()
        timer = nil
        hr.disconnect()
    }

    func retry() {
        reset()
        begin()
    }

    private func reset() {
        timer?.invalidate()
        timer = nil
        collected = []
        totalReceived = 0
        elapsedSeconds = 0
        validSampleCount = 0
        totalSampleCount = 0
        recentRR = []
        startedTimer = false
    }

    // MARK: - BLE handling

    private func handleState(_ state: StrapConnectionState) {
        switch state {
        case .poweredOff:
            phase = .error("Bluetooth is off. Turn it on in Control Centre and try again.")
        case .unauthorized:
            phase = .error("Bluetooth permission denied. Enable it for Morning HRV in Settings.")
        case .connected:
            if case .connecting = phase { phase = .warmingUp }
        case .error(let message):
            if !isFinished { phase = .error(message) }
        default:
            break
        }
    }

    private func handleRR(_ rr: Int) {
        guard !isFinished else { return }
        totalReceived += 1
        totalSampleCount = totalReceived

        // Start the measurement clock once the first valid beat arrives.
        if !startedTimer, ArtifactFilter.isValid(rr) {
            startMeasuring()
        }

        guard case .measuring = phase else { return }

        if ArtifactFilter.isValid(rr) {
            collected.append(rr)
            validSampleCount = collected.count
            recentRR = Array(collected.suffix(30))
        }
    }

    private func startMeasuring() {
        startedTimer = true
        phase = .measuring
        elapsedSeconds = 0
        // Reset counters so the warm-up beats don't skew quality.
        collected.removeAll()
        totalReceived = 0
        validSampleCount = 0
        totalSampleCount = 0

        timer = Timer.scheduledTimer(withTimeInterval: 1.0, repeats: true) { [weak self] _ in
            Task { @MainActor in self?.tick() }
        }
    }

    private func tick() {
        elapsedSeconds += 1
        if elapsedSeconds >= duration {
            finish()
        }
    }

    // MARK: - Completion

    private var isFinished: Bool {
        if case .processing = phase { return true }
        if case .complete = phase { return true }
        return false
    }

    private func finish() {
        timer?.invalidate()
        timer = nil
        phase = .processing
        hr.disconnect()

        let cleaned = ArtifactFilter.removeOutliers(collected)
        guard cleaned.count >= 30 else {
            phase = .error("Not enough clean beats (\(cleaned.count)). Make sure the strap is snug and try again.")
            return
        }

        guard let result = HRVCalculator.calculate(rrIntervals: cleaned, totalSamples: totalReceived) else {
            phase = .error("Could not calculate HRV. Please try again.")
            return
        }

        let history = store.recent(days: 30)
        let baseline = BaselineCalculator.calculateBaseline(history, periodDays: settings.baselinePeriod)
        let dual = BaselineCalculator.calculateDualBaseline(history)
        let consecutiveBelow = baseline.map {
            BaselineCalculator.calculateConsecutiveDaysBelowBaseline(history, baselineMean: $0.mean)
        } ?? 0

        let readiness = BaselineCalculator.assessReadiness(
            todayRmssd: result.rmssd,
            baseline: baseline,
            consecutiveDaysBelowBaseline: consecutiveBelow,
            sdThreshold: settings.sdThreshold,
            trend: dual?.trend
        )

        let now = Int64(Date().timeIntervalSince1970 * 1000)
        let reading = HRVReading(
            timestamp: now,
            date: HRVStore.dateString(for: Date()),
            rmssd: result.rmssd,
            lnRmssd: result.lnRmssd,
            sdnn: result.sdnn,
            meanRR: result.meanRR,
            meanHR: result.meanHR,
            pnn50: result.pnn50,
            durationSeconds: duration,
            totalSamples: result.totalSamples,
            validSamples: result.validSamples,
            qualityPercent: result.qualityPercent,
            readiness: readiness
        )

        store.insert(reading)
        phase = .complete(reading)
    }
}
