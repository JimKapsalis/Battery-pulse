# Battery Pulse ⚡

**Battery Pulse** (`com.aistudio.batteryguru.vltpwx`) is a real-time Android battery telemetry, thermal diagnostics, and per-app power drain analyzer built with **Kotlin**, **Jetpack Compose**, **Room**, and **Material Design 3** for **Android 11 – 17 (API 30–36)**.

---

## 📱 App Screenshots

<p align="center">
  <img src="screenshots/screenshot-1.jpg" alt="Battery Hub & Live Telemetry" width="260" />
  <img src="screenshots/screenshot-2.jpg" alt="Power Drain Analyzer" width="260" />
  <img src="screenshots/screenshot-3.jpg" alt="Battery Health & Calibration" width="260" />
</p>

| Battery Hub & Live Telemetry | Power Drain Analyzer | Battery Health & Calibration |
| :---: | :---: | :---: |
| ![Battery Hub & Live Telemetry](screenshots/screenshot-1.jpg) | ![Power Drain Analyzer](screenshots/screenshot-2.jpg) | ![Battery Health & Calibration](screenshots/screenshot-3.jpg) |

---

## 📦 Pre-Built APK Downloads & Changelog (v1.3 • Build 4)

Direct APK binaries and changelogs included in the repository:
- [`assets/apk/battery-pulse-v1.3.apk`](assets/apk/battery-pulse-v1.3.apk) — **Latest v1.3 (Build 4) APK**
- [`assets/apk/battery-pulse-debug.apk`](assets/apk/battery-pulse-debug.apk)
- [`assets/apk/app-debug.apk`](assets/apk/app-debug.apk)
- [`assets/CHANGELOG.md`](assets/CHANGELOG.md) & [`assets/apk/CHANGELOG.md`](assets/apk/CHANGELOG.md) — **Full Release Notes & Changelog**

---

## ✨ Key Features

- **Battery Hub & Live Hardware Telemetry**
  - Glowing 360° State-of-Charge (`SoC %`) gauge with live runtime estimation, status indicator, and health score.
  - Real-time **Current (`mA`)**, **Voltage (`mV` / `V`)**, **Power (`W`)**, **Temperature (`°C`)**, and **Coulomb Counter (`mAh`)** read directly from Android `BatteryManager` hardware properties.
  - Live current & power spline trace chart and 6-bar equivalent cell voltage balance readout.
  - Lifecycle-aware adaptive polling (`Lifecycle.State.STARTED`) that automatically pauses when the app is backgrounded to ensure near-zero battery overhead.

- **Power Drain Analyzer (Per-App Battery Usage)**
  - Visual 4-bar power distribution summary (**Apps**, **Screen**, **Background**, **System**) alongside total `mAh` and `%` battery consumed.
  - Exact foreground screen-on time vs. background service duration calculated via Android `UsageEvents`.
  - Color-graded percentage pill bars and per-app hardware current inspector with one-tap shortcut to Android System Battery Settings.

- **Battery Health, Wear Rate & Calibration**
  - Glowing **Battery Condition** dial comparing estimated true full capacity (`mAh`) against factory design capacity (`mAh`).
  - **Wear Rate** trend graph, charge cycle estimation, and **Calibration Over Time** historical capacity spline chart persisted in Room SQLite.
  - **Android 16–17 Battery & Thermal HAL** telemetry support (`EXTRA_CHARGING_STATUS`, `PROPERTY_STATE_OF_HEALTH`, and `PowerManager` thermal headroom).

- **Deep Sleep, Alarms & Glance Home Widget**
  - Kernel CPU deep sleep (`SystemClock.elapsedRealtime() - SystemClock.uptimeMillis()`) vs. awake standby drain tracking with automatic session reset on unplug or full charge.
  - Custom high-temperature, charge-limit, and low-battery protection alerts.
  - Jetpack Glance Home Screen Widget for live desktop battery monitoring.

---

## 🗂️ Repository & Fastlane Structure (Orion Store / F-Droid Ready)

```text
├── app/                                  # Kotlin + Jetpack Compose Android application module
├── assets/
│   ├── apk/                              # Pre-built installable APK binaries
│   │   ├── battery-pulse-debug.apk
│   │   └── app-debug.apk
│   └── screenshots/                      # High-resolution app screenshots
├── fastlane/
│   └── metadata/android/en-US/           # Fastlane store listing metadata & phoneScreenshots
│       ├── title.txt
│       ├── short_description.txt
│       ├── full_description.txt
│       └── images/
│           ├── icon.jpg
│           └── phoneScreenshots/
│               ├── 1.jpg
│               ├── 2.jpg
│               └── 3.jpg
└── screenshots/                          # Top-level screenshots indexed by Orion Store & GitHub
    ├── screenshot-1.jpg
    ├── screenshot-2.jpg
    └── screenshot-3.jpg
```

---

## 🛠️ Building from Source

Requirements: **JDK 17+** and **Android SDK (API 35+)**.

```bash
gradle :app:assembleDebug
gradle :app:testDebugUnitTest
```

---

## 📄 License

Released under the [MIT License](LICENSE).
