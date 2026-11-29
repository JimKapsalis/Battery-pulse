# Battery Pulse

Real-time battery telemetry, thermal diagnostics, and app power drain analysis application built with Kotlin, Jetpack Compose, and Material Design 3 for Android 11 – 17.

## Screenshots

<p align="center">
  <img src="screenshots/screenshot-1.jpg" alt="Dashboard & Live Telemetry" width="260" />
  <img src="screenshots/screenshot-2.jpg" alt="App Usage Power Drain Analyzer" width="260" />
  <img src="screenshots/screenshot-3.jpg" alt="Battery Health & Calibration" width="260" />
</p>

| Dashboard & Live Telemetry | App Usage Drain Analyzer | Battery Health & Calibration |
| :---: | :---: | :---: |
| ![Dashboard & Live Telemetry](screenshots/screenshot-1.jpg) | ![App Usage Drain Analyzer](screenshots/screenshot-2.jpg) | ![Battery Health & Calibration](screenshots/screenshot-3.jpg) |

## APK Files in Repository

- [`assets/apk/battery-pulse-debug.apk`](assets/apk/battery-pulse-debug.apk)
- [`assets/apk/app-debug.apk`](assets/apk/app-debug.apk)

## Features

- **Real-Time Hardware Telemetry**: Live Current (`mA`), Voltage (`mV`), Power (`W`), Temperature (`°C`), and Coulomb Counter (`mAh`).
- **Android 16–17 Battery & Thermal HAL**: Charging Policy HAL, State of Health HAL, and OS Thermal Status & Headroom.
- **App Usage Power Drain Analyzer**: Real screen-on time and background service drain attribution across installed apps.
- **Deep Sleep & Standby Tracking**: Kernel CPU suspend deep sleep tracking with automatic session reset on unplug or full charge.
- **Home Screen Widget**: Jetpack Glance widget showing real-time battery percentage and thermal status.
- **Material 3 Visual Themes**: Multiple dark and high-contrast visual themes.

## License

MIT License
