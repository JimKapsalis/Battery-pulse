# Battery Pulse — Changelog

All notable updates, builds, and APK releases for **Battery Pulse** (`com.aistudio.batteryguru.vltpwx`).

---

## [v1.3] (Build 4) — 2026-11-29

### 📦 APK Assets Included
- [`assets/apk/battery-pulse-v1.3.apk`](assets/apk/battery-pulse-v1.3.apk)
- [`assets/apk/battery-pulse-debug.apk`](assets/apk/battery-pulse-debug.apk)
- [`assets/apk/app-debug.apk`](assets/apk/app-debug.apk)
- [`assets/CHANGELOG.md`](assets/CHANGELOG.md)
- [`assets/apk/CHANGELOG.md`](assets/apk/CHANGELOG.md)

### ✨ What's New & Fixed
- **Floating Split Capsule Bottom Navigation Bar (`FloatingCapsuleBottomBar`)**:
  - Redesigned bottom navigation with a floating left capsule pill containing an expanding active pill badge (icon + label for the active tab, compact icons for inactive tabs) and a detached circular **Settings** button on the right.
- **Dedicated Real-Time `ACTION_BATTERY_CHANGED` BroadcastReceiver (`BatteryChangedBroadcastReceiver`)**:
  - Added and registered `BatteryChangedBroadcastReceiver` in `MainActivity` and `BatteryMonitorService` to stream real-time `Intent.ACTION_BATTERY_CHANGED`, `ACTION_POWER_CONNECTED`, and `ACTION_POWER_DISCONNECTED` hardware events (voltage `mV`/`V`, temperature `°C`, battery percentage, health, and charging status) directly to the UI with zero polling lag.
- **High-Tech Glassmorphic UI Across All 3 Screens**:
  - **Battery Hub (`DashboardScreen`)**: Top dual Voltage & Temperature header, glowing 360° circular ring with `HEALTH | STATUS | TIME LEFT`, 4-tile single-row `REAL-TIME TELEMETRY` strip (`VOLTAGE`, `TEMPERATURE`, `POWER`, `CURRENT`), `BATTERY USAGE (last 1 hr)` green spline chart with `75%/50%/25%/0%` Y-axis & timestamps, and side-by-side `CELL VOLTAGES` (`Min | Max | Avg` + 6 glowing bars) and `POWER DISTRIBUTION` (`Drive | Aux | Heat` + stacked bar).
  - **Power Drain Analyzer (`AppUsageScreen`)**: `Overall Battery Usage` card with 4 lavender vertical bars (`Apps`, `System`, `Network`, `Hardware`), `Total Drain (mAh)`, `Estimated Remaining`, and `App Power Usage Breakdown` cards with `Active | Background | Total mAh` telemetry and color-graded percentage pill bars.
  - **Battery Health & Calibration (`HealthCapacityScreen`)**: `Battery Condition` card with glowing cyan ring, `Battery Statistics` 2-column row (`Wear Rate` trend curve + `Charge Cycles`), and `Charging Calibration` card with `Calibration Over Time` spline chart and `Recalibrate Battery` pill button.
- **Unclipped Typography & Launcher Reliability**:
  - Switched button, tab, and chip typography to clean geometric `SpaceGroteskFontFamily` without fixed heights so labels never wrap awkwardly or clip.
  - Streamlined `AndroidManifest.xml` primary launcher activity (`com.example.MainActivity`) so the app launches reliably across all Android launchers and emulators.

---

## [v1.2] (Build 3) — 2026-11-28

### ✨ What's New
- Added Android 16–17 Battery & Thermal HAL diagnostics (`chargingPolicyLabel`, `osStateOfHealthPercent`, `thermalHeadroomPercent`, `osThermalStatusLabel`).
- Added Orion Store & Fastlane store metadata (`fastlane/metadata/android/en-US/`) and top-level `screenshots/` (`screenshot-1.jpg`..`screenshot-3.jpg`).
- Enforced mandatory Background Permission step on the first-launch calibrating screen.

---

## [v1.1] (Build 2) — 2026-11-27

### ✨ What's New
- Added real foreground screen-on time vs. background service time tracking via Android `UsageEvents`.
- Added kernel CPU deep sleep vs. awake standby drain tracking with automatic session reset on unplug or full charge.
- Added Jetpack Glance Home Screen Widget (`BatteryPulseWidget`).
