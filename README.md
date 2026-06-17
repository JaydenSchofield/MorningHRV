# Morning HRV

Morning Heart Rate Variability (HRV) tracking for the everyday elite athlete. Take a short
reading each morning and get a clean **traffic-light** call — green to train, amber to stay
aware, red to back off — based on your personal baseline and trend.

This repo contains two native apps that share the same HRV science and readiness logic:

| Platform | Folder | Stack | Strap support |
|----------|--------|-------|---------------|
| **iPhone** | [`ios/`](ios/) | SwiftUI, Swift Charts, CoreBluetooth | Any BLE strap (standard Heart Rate Service) |
| **Android** | [`android/`](android/) | Kotlin, Jetpack Compose, Room | Polar BLE SDK |

## Shared concepts

Both apps implement the same core:

- **HRV metrics** — RMSSD, ln(RMSSD), SDNN, pNN50, resting HR from beat-to-beat intervals.
- **Confidence-weighted rolling baseline** — handles missed days without false alarms
  (Plews et al. / HRV4Training-style approach).
- **Dual baseline + trend** — 7-day vs 30-day with smallest-worthwhile-change detection.
- **Traffic-light readiness** — Green / Amber / Red training guidance.

## Differences

The **iOS** app is intentionally simpler and more universal:

- Connects to **any** Bluetooth heart-rate strap via the standard HR service (not Polar-only).
- **No Obsidian / agent / Health export sync** — data stays on device.
- Focused on the essentials: measure, traffic light, trend.

The **Android** app additionally includes Obsidian export, Health Connect sync, CSV export,
and scheduled morning reminders.

## Getting started

- iPhone: see [`ios/README.md`](ios/README.md) — open `ios/MorningHRV.xcodeproj` in Xcode 16+.
- Android: see [`android/README.md`](android/README.md) — open the `android/` folder in Android Studio.

## License

MIT
