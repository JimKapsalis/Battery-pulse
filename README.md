<p align="center">
  <img src="fastlane/metadata/android/en-US/images/icon.jpg" alt="Battery Pulse Neon Eco Logo" width="124" style="border-radius: 26px;" />
</p>

<h1 align="center">Battery Pulse</h1>

<p align="center">
  <strong>Precision Android Hardware Battery Telemetry, Thermal Diagnostics, Deep Sleep Analyzer &amp; Per-App Power Monitor</strong>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Release-v3.1%20(Build%2015)-00E676?style=for-the-badge&logo=android&logoColor=001F0E" alt="Release v3.1" />
  <img src="https://img.shields.io/badge/Android-7.0%E2%80%9317%20(API%2024%E2%80%9336)-26C6DA?style=for-the-badge" alt="Android API 24-36" />
  <img src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose%20%2B%20M3-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin Compose" />
  <img src="https://img.shields.io/badge/Idle%20CPU-0.0%25%20Zero--Wakelock-00E676?style=for-the-badge" alt="Zero Idle Drain" />
  <img src="https://img.shields.io/badge/License-MIT-F59E0B?style=for-the-badge" alt="MIT License" />
</p>

<p align="center">
  <a href="assets/apk/battery-pulse-debug.apk"><strong>Download Latest APK (v3.1 • Build 15)</strong></a>
  &nbsp;•&nbsp;
  <a href="CHANGELOG.md"><strong>Full Changelog</strong></a>
  &nbsp;•&nbsp;
  <a href="CONTRIBUTING.md"><strong>Contributing</strong></a>
  &nbsp;•&nbsp;
  <a href="#-building--testing-from-source"><strong>Build from Source</strong></a>
</p>

---

## Why Battery Pulse?

Most battery monitors either waste battery polling in the background or display vague estimates. **Battery Pulse** (`com.aistudio.batteryguru.vltpwx`) is engineered as a **precision hardware instrument** with **0.0% idle background CPU overhead**, reading real hardware counters directly from Android's `BatteryManager`, `PowerManager`, kernel `SystemClock`, and Android 16–17 Battery/Thermal HALs.

---

## Screenshots

<p align="center">
  <img src="screenshots/screenshot-1.jpg" alt="Power Drain & Deep Sleep Telemetry" width="265" />
  &nbsp;&nbsp;
  <img src="screenshots/screenshot-2.jpg" alt="App Power Usage Breakdown" width="265" />
  &nbsp;&nbsp;
  <img src="screenshots/screenshot-3.jpg" alt="Per-App Battery Drain Inspector" width="265" />
</p>

| Power Drain &amp; Deep Sleep Telemetry | App Power Usage Breakdown | Per-App Battery Drain Inspector |
| :---: | :---: | :---: |
| Live SoC, `mA`/`mV`/`W`/`°C`, SOT vs. Deep Sleep `%` &amp; `mAh` lost | 7-day trend, foreground vs. standby split, proportional app drain bars | Per-app foreground/background time, `mAh`, `%` drain &amp; quick system actions |

---

## Direct APK Download & Release Assets (v3.1 • Build 15)

Pre-built APK and synchronized changelogs are tracked directly in the repository for GitHub Releases, Orion Store, and F-Droid compatibility:

| Asset | Path | Description |
| :--- | :--- | :--- |
| **Installable APK** | [`assets/apk/battery-pulse-debug.apk`](assets/apk/battery-pulse-debug.apk) | Latest **v3.1 (Build 15)** signed debug build |
| **Checksums** | [`assets/apk/SHA256SUMS.txt`](assets/apk/SHA256SUMS.txt) | SHA-256 integrity hash for `battery-pulse-debug.apk` |
| **Release Notes** | [`assets/apk/RELEASE_NOTES_v3.1.md`](assets/apk/RELEASE_NOTES_v3.1.md) | Ready-to-publish GitHub Release description for v3.1 |
| **Root Changelog** | [`CHANGELOG.md`](CHANGELOG.md) | Complete version history &amp; feature breakdown |
| **Release Asset Changelog** | [`assets/CHANGELOG.md`](assets/CHANGELOG.md) &amp; [`assets/apk/CHANGELOG.md`](assets/apk/CHANGELOG.md) | Synchronized changelog bundled alongside APK assets |
| **Fastlane Changelog** | [`fastlane/metadata/android/en-US/changelogs/15.txt`](fastlane/metadata/android/en-US/changelogs/15.txt) | Store listing release notes for Build 15 |

---

## Feature Matrix

### 1. Liquid Glass Command Center Dashboard
- **Fluid 360° Electric Core Gauge**: 48-tick orbital dial with dual-sine liquid fill wave, upper-left specular crescent rim, concentric frosted rings, luminous endpoint orb, foreground charging electron micro-particles, odometer-style rolling telemetry counters, collapsing hero animation with a docked Top Bar mini-SoC ring, and a dynamic state-tinted `LiquidAmbientBackdrop`.
- **Live Charging Curve & Real-Time Telemetry Grid**: Smoked-glass recessed charts with dual-stroke luminous glow halos plotting Wattage (`W`) and Temperature (`°C`) curves (`CC Bulk` / `CV Taper` / `Discharge Load`), mini Ampere sparkline, and tiles opening drag-to-dismiss **Glass Bottom Sheets** with haptic oscilloscope scrubbing.
- **Exact SOT vs. Standby `%` & `mAh` Lost**: Proportional segmented bar + breakdown showing percentage (`-%`) and capacity (`mAh`) consumed during **Screen On (SOT)**, **Kernel Deep Sleep**, and **Awake Background**.

### 2. Compact Setup & "About Your Battery" Showcase
- **Ultra-Compact Permission Strip**: Permissions occupy a minimal 2×2 interactive strip at the top so the first-launch screen immediately highlights **"About Your Battery"**—complete with your live gauge, real-time `mA`/`W`/`V`/`°C`, design capacity, coulomb counter, thermal headroom, charge cycles, and Android HAL policy.
- **Family Link Compatible**: Usage Access is **optional** during setup so devices managed by Google Family Link or restricted profiles can launch and monitor hardware telemetry with zero blockers.
- **Eco Background Auto-Reset**: Built-in toggle in Setup and Settings automatically resets SOT & Sleep counters on unplug, full charge, and midnight while trimming memory caches.

### 3. Per-App Power Drain Analyzer & 7-Day Trend
- **Slim Optional Permission Bar**: Compact single-row prompt when Usage Access is not granted, keeping the **SOT & Sleep** summary link and the **Interactive 7-Day Screen Time & Battery Trend** frosted-glass chart (with capsule bar rails and glowing spline nodes) immediately visible.
- **Accurate Foreground vs. Background Tracking**: Built on `UsageEvents` with launcher exclusion, multi-activity session merging, and per-app proportional drain bars + detailed **App Drain Inspector** glass sheet.

### 4. SOT & Sleep Efficiency Engine
- **36-Tick Liquid Glass Deep Sleep Dial**: Measures true kernel CPU sleep (`elapsedRealtime - uptimeMillis`) vs. wake-lock awake time, with persistent screen state tracking and OS `UsageEvents` session recovery so overnight sleep stays accurate even after app restarts.
- **Consolidated SOT Lost & Standby Lost**: Unifies Screen-On loss, Standby loss, Power Share Split, and Deep Sleep efficiency on one tab, displaying a clean `MEASURING` state until real screen-off data is recorded.

### 5. Battery Health, Wear Rate & 30-Day History
- **Health Calibration Dial & 30-Day Interactive Area Chart**: Frosted glass `7D / 14D / 30D` chart with haptic touch-scrubbing, luminous glow spline, and exponential Li-Ion Wear Guard curve (`60%–100%` charge target) stored in Room SQLite.
- **Android 16–17 Battery & Thermal HAL**: Reads `EXTRA_CHARGING_STATUS`, `PROPERTY_STATE_OF_HEALTH`, charging policy, and `PowerManager` thermal headroom when supported by the device.

### 6. Six Visual Themes, In-App Release Notes & Theme-Synced Home Widget
- **6 Precision Themes**: *Obsidian Pulse*, *Cyber Plasma*, *Solar Amber*, *Deep Ocean*, *Pure Glass OLED* (`#000000` AMOLED black), and *Daylight Lab* (high-contrast light mode).
- **Theme-Synced Jetpack Glance Home Widget**: Automatically mirrors your selected app theme (dark/light polarity + accents) with the Neon Eco Battery icon, 10-segment SoC bar, live `mA` / `W` / `mV`, and active charge target badge.
- **In-App Version & Release Notes**: Check your installed build and read **What's New** directly from Settings.

---

## Zero-Wakelock Engineering Architecture

Battery Pulse is built to monitor your battery without draining it:

| Layer | Implementation | Power / Memory Design |
| :--- | :--- | :--- |
| **UI & Styling** | Jetpack Compose, Material 3, `PrecisionSurfaceKit`, `JetBrainsMono` + `SpaceGrotesk` | No infinite 60fps background animations; hardware-accelerated static ticks & smooth state transitions |
| **Telemetry Engine** | `HardwareBatteryReader` + `BatteryChangedBroadcastReceiver` | Event-driven OS broadcasts in background; adaptive foreground polling pauses automatically on `Lifecycle.Event.ON_STOP` |
| **Persistence** | Room SQLite (`BatteryHealthDatabase`) + Jetpack DataStore Preferences | Batched writes only on meaningful state transitions; zero background polling writes |
| **App Icons** | On-demand 72×72px LRU cache in `AppUsageManager` | Automatically cleared on `onTrimMemory()` / background transitions (`< 65 MB` RSS) |
| **Adaptive Layout** | `BoxWithConstraints` + `FloatingCapsuleBottomBar` / `NavigationRail` | Full edge-to-edge inset handling across phones, foldables, and tablets |

---

## Building & Testing from Source

### Prerequisites
- **JDK 17+**
- **Android SDK (Compile SDK 36, Min SDK 24)**

### Build Debug APK
```bash
gradle :app:assembleDebug
```

### Run Local JVM & Robolectric UI Test Suite
Battery Pulse includes a comprehensive Robolectric + Jetpack Compose UI test suite verifying first-launch onboarding, live telemetry cards, trend recorder dialogs, App Usage filters, Deep Sleep tiles, Health 30-day chart, Theme Picker, and Background Auto-Reset controls:

```bash
gradle :app:testDebugUnitTest
```

---

## Repository & Fastlane Structure (Orion Store / F-Droid Ready)

```text
├── .github/
│   └── ISSUE_TEMPLATE/                   # Bug report & feature request templates
├── app/                                  # Kotlin + Jetpack Compose Android application
│   ├── src/main/java/com/example/
│   │   ├── data/                         # HardwareBatteryReader, Room DB, DataStore, AppUsageManager
│   │   ├── service/                      # Event-driven BatteryMonitorService
│   │   ├── ui/
│   │   │   ├── components/               # PrecisionSurfaceKit, Gauges, Setup Wizard, Dialogs
│   │   │   ├── screens/                  # Dashboard, AppUsage, DeepSleep, Health, Settings, 7-Day Trend
│   │   │   └── theme/                    # 6 curated themes + bundled JetBrainsMono & SpaceGrotesk
│   │   └── widget/                       # Jetpack Glance Home Screen Widget
│   └── src/test/                         # Robolectric + Compose UI verification tests
├── assets/
│   ├── apk/                              # Pre-built installable APK & synchronized CHANGELOG.md
│   └── screenshots/                      # High-resolution store screenshots
├── fastlane/
│   └── metadata/android/en-US/           # Fastlane metadata, changelogs & phoneScreenshots
├── screenshots/                          # Top-level screenshots indexed by GitHub & Orion Store
├── CHANGELOG.md                          # Complete release history
├── CONTRIBUTING.md                       # Open-source contribution guidelines
└── LICENSE                               # MIT License
```

---

## Contributing & License

Contributions, bug reports, and device HAL compatibility feedback are welcome! Please read [CONTRIBUTING.md](CONTRIBUTING.md) before opening a pull request.

Released under the [MIT License](LICENSE).
