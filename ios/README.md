# Morning HRV — iOS

A native iPhone app for morning Heart Rate Variability (HRV) readiness, built with SwiftUI.
Designed for the everyday elite athlete: open it, take a 2-minute reading, and get a clean
traffic-light call on whether to train hard, ease off, or rest.

## Highlights

- **Works with any heart-rate strap.** Connects over the standard Bluetooth LE Heart Rate
  Service (0x180D) and reads beat-to-beat (RR) intervals — so Polar, Garmin, Wahoo, Coospo,
  Magene and other RR-broadcasting straps all work. No vendor SDK, no lock-in.
- **Traffic-light readiness.** Green / Amber / Red call based on your personal rolling baseline,
  confidence-weighted so sparse data doesn't trigger false alarms.
- **Trend analysis.** 7-day vs 30-day baselines with smallest-worthwhile-change detection
  (Improving / Stable / Declining), plus a 30-day RMSSD trend chart with a baseline band.
- **Simple, groggy-morning-friendly UI.** One big number, one clear instruction.
- **Private by default.** All data stays on device (JSON in app storage). No Obsidian sync,
  no cloud, no account.

## Requirements

- Xcode 16 or newer (the project uses Xcode 16 synchronized file groups, `objectVersion = 77`).
- iOS 17.0+ device. **Bluetooth LE requires a real iPhone** — the Simulator has no Bluetooth radio.

## Build & Run

1. `open ios/MorningHRV.xcodeproj` in Xcode.
2. Select your iPhone as the run destination and set your signing team
   (Signing & Capabilities → Team) — the bundle id is `com.jayden.morninghrv`.
3. Run. On first measurement, iOS will ask for Bluetooth permission, then you pick your strap.

## How a measurement works

1. **Connect** — scan and tap your strap (remembered for next time).
2. **Warm up** — lie still; the clock starts on the first stable beat.
3. **Measure** — default 2 minutes of RR collection with live HR + variability and a signal-quality readout.
4. **Result** — RMSSD, resting HR, ln(RMSSD), SDNN, pNN50, and your traffic-light readiness vs baseline.

## Architecture

```
ios/MorningHRV/
├── MorningHRVApp.swift          App entry point
├── Models/HRVReading.swift      Reading model + Readiness enum
├── HRV/
│   ├── HRVCalculator.swift      RMSSD, SDNN, pNN50, ln(RMSSD)
│   ├── ArtifactFilter.swift     RR range + outlier rejection
│   └── BaselineCalculator.swift Rolling baseline, confidence, trend, readiness
├── Bluetooth/HeartRateManager.swift   CoreBluetooth standard HR service
├── Data/
│   ├── HRVStore.swift           Local JSON persistence
│   └── AppSettings.swift        UserDefaults-backed settings
├── Views/                       SwiftUI screens + components
└── Assets.xcassets              App icon + accent color
```

The HRV math and traffic-light/trend logic are faithful Swift ports of the Android app's
`HRVCalculator` and `BaselineCalculator`, so both platforms produce the same readiness calls.

## Notes

- Optical arm/wrist straps must be in a mode that broadcasts RR intervals; most chest straps do
  this by default. The measurement screen shows live signal quality so you can tell if the
  contact is good.
- An app icon image isn't bundled (placeholder asset only) — drop a 1024×1024 PNG into
  `Assets.xcassets/AppIcon.appiconset` before shipping.
