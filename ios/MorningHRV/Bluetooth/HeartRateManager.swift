import Foundation
import CoreBluetooth

/// A discovered heart-rate peripheral.
struct DiscoveredStrap: Identifiable, Equatable {
    let id: UUID            // CBPeripheral.identifier
    let name: String
    let rssi: Int
}

enum StrapConnectionState: Equatable {
    case poweredOff
    case unauthorized
    case idle
    case scanning
    case connecting(String)
    case connected(String)   // streaming RR data
    case error(String)
}

/// Connects to *any* standard Bluetooth LE heart-rate strap (chest straps such as
/// Polar H10, Garmin HRM, Wahoo Tickr, Coospo, Magene, etc.) via the standard
/// Heart Rate Service (0x180D) and streams RR intervals + instantaneous HR.
///
/// RR intervals from the Heart Rate Measurement characteristic (0x2A37) are true
/// beat-to-beat intervals — exactly what we need for time-domain HRV.
final class HeartRateManager: NSObject, ObservableObject {

    static let heartRateService = CBUUID(string: "180D")
    static let heartRateMeasurement = CBUUID(string: "2A37")
    static let bodySensorLocation = CBUUID(string: "2A38")

    @Published private(set) var state: StrapConnectionState = .idle
    @Published private(set) var discovered: [DiscoveredStrap] = []
    @Published private(set) var latestHR: Int = 0
    @Published private(set) var connectedName: String?
    /// Whether the connected strap is actually delivering RR intervals.
    @Published private(set) var isReceivingRR: Bool = false

    /// Callback for each valid RR interval (ms) received while streaming.
    var onRRInterval: ((Int) -> Void)?

    private var central: CBCentralManager!
    private var peripheral: CBPeripheral?
    private var autoConnectID: UUID?

    override init() {
        super.init()
        central = CBCentralManager(delegate: self, queue: .main)
    }

    // MARK: - Public control

    func startScanning() {
        discovered = []
        guard central.state == .poweredOn else { return }
        state = .scanning
        central.scanForPeripherals(withServices: [Self.heartRateService], options: nil)
    }

    func stopScanning() {
        if central.state == .poweredOn {
            central.stopScan()
        }
    }

    func connect(_ id: UUID, name: String) {
        stopScanning()
        guard let p = central.retrievePeripherals(withIdentifiers: [id]).first
            ?? discoveredPeripheral(for: id) else {
            state = .error("Device no longer available")
            return
        }
        peripheral = p
        p.delegate = self
        state = .connecting(name)
        connectedName = name
        central.connect(p, options: nil)
    }

    /// Try to silently reconnect to a previously paired strap.
    func autoConnect(to id: UUID, name: String) {
        autoConnectID = id
        connectedName = name
        if central.state == .poweredOn {
            connect(id, name: name)
        }
    }

    func disconnect() {
        isReceivingRR = false
        if let p = peripheral {
            central.cancelPeripheralConnection(p)
        }
        peripheral = nil
        if central.state == .poweredOn {
            state = .idle
        }
    }

    // MARK: - Helpers

    private var peripheralCache: [UUID: CBPeripheral] = [:]
    private func discoveredPeripheral(for id: UUID) -> CBPeripheral? { peripheralCache[id] }
}

// MARK: - CBCentralManagerDelegate

extension HeartRateManager: CBCentralManagerDelegate {
    func centralManagerDidUpdateState(_ central: CBCentralManager) {
        switch central.state {
        case .poweredOn:
            state = .idle
            if let id = autoConnectID, let name = connectedName {
                connect(id, name: name)
            }
        case .poweredOff:
            state = .poweredOff
        case .unauthorized:
            state = .unauthorized
        default:
            state = .idle
        }
    }

    func centralManager(_ central: CBCentralManager, didDiscover peripheral: CBPeripheral,
                        advertisementData: [String: Any], rssi RSSI: NSNumber) {
        peripheralCache[peripheral.identifier] = peripheral
        let name = peripheral.name
            ?? (advertisementData[CBAdvertisementDataLocalNameKey] as? String)
            ?? "Heart Rate Sensor"
        let strap = DiscoveredStrap(id: peripheral.identifier, name: name, rssi: RSSI.intValue)
        if let idx = discovered.firstIndex(where: { $0.id == strap.id }) {
            discovered[idx] = strap
        } else {
            discovered.append(strap)
            discovered.sort { $0.rssi > $1.rssi }
        }
    }

    func centralManager(_ central: CBCentralManager, didConnect peripheral: CBPeripheral) {
        peripheral.discoverServices([Self.heartRateService])
    }

    func centralManager(_ central: CBCentralManager, didFailToConnect peripheral: CBPeripheral, error: Error?) {
        state = .error(error?.localizedDescription ?? "Failed to connect")
    }

    func centralManager(_ central: CBCentralManager, didDisconnectPeripheral peripheral: CBPeripheral, error: Error?) {
        isReceivingRR = false
        if case .connecting = state {
            state = .error(error?.localizedDescription ?? "Disconnected before streaming")
        } else if case .connected = state {
            state = .idle
        }
    }
}

// MARK: - CBPeripheralDelegate

extension HeartRateManager: CBPeripheralDelegate {
    func peripheral(_ peripheral: CBPeripheral, didDiscoverServices error: Error?) {
        guard let services = peripheral.services else { return }
        for service in services where service.uuid == Self.heartRateService {
            peripheral.discoverCharacteristics([Self.heartRateMeasurement], for: service)
        }
    }

    func peripheral(_ peripheral: CBPeripheral, didDiscoverCharacteristicsFor service: CBService, error: Error?) {
        guard let characteristics = service.characteristics else { return }
        for c in characteristics where c.uuid == Self.heartRateMeasurement {
            peripheral.setNotifyValue(true, for: c)
            state = .connected(connectedName ?? "Heart Rate Sensor")
        }
    }

    func peripheral(_ peripheral: CBPeripheral, didUpdateValueFor characteristic: CBCharacteristic, error: Error?) {
        guard characteristic.uuid == Self.heartRateMeasurement,
              let data = characteristic.value else { return }
        parseHeartRateMeasurement(data)
    }

    /// Parses the standard Heart Rate Measurement characteristic (Bluetooth SIG spec).
    private func parseHeartRateMeasurement(_ data: Data) {
        let bytes = [UInt8](data)
        guard !bytes.isEmpty else { return }

        let flags = bytes[0]
        let hrIs16Bit = (flags & 0x01) != 0
        let rrPresent = (flags & 0x10) != 0

        var index = 1

        // Heart rate value
        if hrIs16Bit {
            guard bytes.count >= index + 2 else { return }
            let hr = Int(bytes[index]) | (Int(bytes[index + 1]) << 8)
            latestHR = hr
            index += 2
        } else {
            guard bytes.count >= index + 1 else { return }
            latestHR = Int(bytes[index])
            index += 1
        }

        // Energy Expended field (skip if present)
        if (flags & 0x08) != 0 {
            index += 2
        }

        // RR intervals — units of 1/1024 second.
        if rrPresent {
            while index + 1 < bytes.count {
                let raw = Int(bytes[index]) | (Int(bytes[index + 1]) << 8)
                index += 2
                let rrMs = Int((Double(raw) / 1024.0) * 1000.0)
                if !isReceivingRR { isReceivingRR = true }
                onRRInterval?(rrMs)
            }
        }
    }
}
