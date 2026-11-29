# Battery Pulse — Changelog

All notable updates, builds, and APK releases for **Battery Pulse** (`com.aistudio.batteryguru.vltpwx`).

---

## [v1.7] (Build 8) — 2026-11-29

### 📦 APK Asset Included
- [`assets/apk/battery-pulse-debug.apk`](apk/battery-pulse-debug.apk) — **Latest v1.7 (Build 8) APK**

### ✨ What's New & Fixed
- **Interactive Recharts-Style 30-Day Historical Battery Health Percentage Visualization (`HealthCapacityScreen.kt` & `DashboardScreen.kt`)**:
  - Added `HistoricalBatteryHealth30DayChartCard` plotting historical battery health percentage (`SoH %`) across the last 30 calendar days (`[Today - 29d .. Today]`), anchored to calibrated `ChargeSessionEntity` records in Room and hardware State-of-Health telemetry.
  - Features a Recharts-style responsive `AreaChart` with smooth monotone cubic spline curve, vertical gradient area fill, dashed `CartesianGrid`, dynamic zoomed `YAxis` percentage domain, `XAxis` date ticks, `7D / 14D / 30D` window selector, and touch/drag crosshair scrubbing with a live floating **Tooltip** (`Date`, `Health %`, `Estimated Capacity mAh`, `30d Δ`, and `Avg %`).

---

## [v1.6] (Build 7) — 2026-11-29

### ✨ What's New & Fixed
- **100% Real 7-Day Screen Time Bar Chart & Single-Foreground-Owner `UsageEvents` Tracking**:
  - Queried real daily screen-on durations across the last 7 calendar days from `UsageStatsManager` and fixed `UsageEvents` foreground activity transitions.
  - Initialized deep sleep directly from the Linux kernel sleep timer (`SystemClock.elapsedRealtime() - SystemClock.uptimeMillis()`).
