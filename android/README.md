# Morning HRV

An Android app for measuring and tracking Heart Rate Variability (HRV) using Polar heart rate devices. Designed for morning readiness assessments to optimize training decisions.

**Project Date:** March 2026 (Active Development)

## How It Works

1. **Connect**: Pairs with your Polar heart rate device via Bluetooth
2. **Measure**: Takes a morning HRV reading using PPG (photoplethysmography) data
3. **Calculate**: Computes HRV metrics including RMSSD and readiness scores
4. **Track**: Stores historical data locally and syncs to Health Connect
5. **Remind**: Sends daily morning notifications to take your measurement

Key features:
- Real-time HRV measurement with Polar BLE SDK
- Readiness score calculation based on HRV trends
- Historical data storage with Room database
- Export to Health Connect, CSV, Clipboard, and Obsidian
- Scheduled morning reminders via WorkManager
- Clean Material 3 UI with Jetpack Compose

## Installation

### Prerequisites
- Android Studio (latest stable version)
- Polar heart rate device (H10, Verity Sense, etc.)
- Android device with Bluetooth support

### Build & Run

```bash
# Clone the repository
git clone https://github.com/JaydenSchofield/MorningHRV.git

# Open in Android Studio
# File -> Open -> select the MorningHRV folder

# Build and run
# Run -> Run 'app'
```

## Tech Stack

- **Language**: Kotlin
- **UI**: Jetpack Compose with Material 3
- **Database**: Room
- **Background Work**: WorkManager
- **Health Integration**: Health Connect API
- **Heart Rate**: Polar BLE SDK
- **Async**: Kotlin Coroutines + RxJava 3
- **State**: DataStore for preferences

## Project Structure

```
app/src/main/java/com/jayden/hrvmorning/
├── MainActivity.kt           # Main entry point
├── hrv/
│   └── HRVCalculator.kt      # HRV metrics calculation
├── polar/
│   └── PolarManager.kt       # Polar device integration
├── data/
│   └── ...                   # Room database entities
├── export/
│   └── ...                   # Export implementations
└── ui/
    └── ...                   # Compose UI screens
```

## Permissions Required

- `BLUETOOTH_SCAN` / `BLUETOOTH_CONNECT` - Polar device communication
- `POST_NOTIFICATIONS` - Morning reminders
- `SCHEDULE_EXACT_ALARM` - Precise reminder timing
- Health Connect permissions for data sync

## License

MIT
