# Battery Pulse — Changelog

## [v3.1] (Build 15) — 2026-12-25
- **APK Asset**: `assets/apk/battery-pulse-debug.apk`
- **Fixed SOT & Sleep Accuracy**: Persists screen state across process restarts, reconstructs exact OS `SCREEN_INTERACTIVE` / `SCREEN_NON_INTERACTIVE` durations from `UsageEvents` (when Usage Access is enabled), properly splits kernel deep sleep inside screen-state transitions so sleep never leaks into SOT, prevents Midnight UsageStats from skewing unplugged sessions, removes fabricated boot standby percentages, and displays a clean `MEASURING` state instead of `100% Awake / WAKELOCKS` before sleep data is recorded.
- **Fixed Background App Usage Tracking**: Shows background-only apps (music, GPS, messaging, VPNs), supplements Android 10+ `totalTimeForegroundServiceUsed` for `TODAY` / `LAST_24_HOURS` when `UsageEvents` misses a start event, closes foreground services on `DEVICE_SHUTDOWN`, removes artificial foreground-based background caps, uses realistic category-aware background `mA` draw, and fixes `SOT & Sleep` rows to show background-only `%` instead of total app `%`.
- **Upgraded Liquid-Glass Circles & Charts**: Enhanced `ElectricCoreGauge`, `HealthCalibrationDial`, `DeepSleepCoreDial`, `ThermalWaveformCanvas`, `PerChargeCapacityBarChart`, 7-day Screen Time & Battery Trend, Dashboard live sparkline / Charging Curve / Oscilloscope, and 30-day Health & Li-Ion Wear curves with frosted recessed glass wells, diagonal specular rims, concentric orbital rings, luminous dual-stroke glow halos, glowing endpoint orbs, and capsule bar rails.
- **Theme-Synced Home Screen Widget**: `BatteryPulseWidget` now mirrors your selected app theme (including light *Daylight Lab* polarity and *Pure Glass OLED* dark glass) and displays your active charge target badge (e.g., `CHARGING • 85%` / `LIMIT 85%`) directly on the home screen.
- **Seamless Post-Update Recovery**: Fixed `BootCompletedReceiver` to handle `ACTION_MY_PACKAGE_REPLACED` so background monitoring automatically resumes after installing an APK update.
- **In-App Version & Release Notes**: Added an **About Battery Pulse** card in Settings powered by `BuildConfig.VERSION_NAME` / `VERSION_CODE` with a translucent **What's New in v3.1** glass sheet.
- **Release Polish & Docs Sync**: Updated remaining **Deep Sleep** copy to **SOT & Sleep** across Settings, App Usage, Dashboard, Fastlane, and `README.md` (including fixing theme count from 5 to 6 and bumping badges/links to v3.1 Build 15).

## [v3.0] (Build 14) — 2026-12-15
- **APK Asset**: `assets/apk/battery-pulse-debug.apk`
- **Liquid Glass Surface System & Pure Glass OLED Theme**: Added a dynamic `LiquidAmbientBackdrop` aura tinted live by battery state (charging vs. discharging vs. thermal load), multi-layer smoked-glass `TelemetryCard` surfaces with diagonal specular rim highlights, frosted translucent Top Bar and Spring-Morphing Bottom Capsule, plus a 6th **Pure Glass OLED** (`#000000` AMOLED true black) visual theme.
- **Fluid Liquid Wave Gauge, Charging Particles & Rolling Counters**: Upgraded `ElectricCoreGauge` with an animated dual-sine liquid fill wave inside the orbital ring, foreground-only rising electron micro-particles while charging, odometer-style `RollingTelemetryText` counters, and animated `GlassShimmerPill` loading badges—all lifecycle-gated to foreground visibility (`0.0%` background idle drain).
- **Collapsing Cockpit & Drag-to-Dismiss Glass Bottom Sheets**: Scrolling the Dashboard smoothly collapses the hero card and docks a compact mini-SoC ring pill into the frosted Top Bar; all modal dialogs (**Live Telemetry Recorder**, **App Drain Inspector**, **Theme Picker**, **Coulomb Calibration**, and **Design Capacity**) now render as translucent `GlassModalSheetDialog` sheets with spring drag-to-dismiss gestures.
- **Consolidated "SOT & Sleep" Tab & Unified Loss Engine**: Renamed the 3rd navigation tab to **SOT & Sleep** and moved the full **SOT Lost**, **Standby Lost**, and **Power Share Split** breakdowns directly alongside **Deep Sleep** efficiency, powered by a unified `BatteryLossCalculator` across Dashboard, App Usage, and SOT & Sleep.
- **Full End-to-End Reliability & Wired Controls**: Fixed first-boot SoC baseline accuracy, `60%–100%` charge limit persistence, clean telemetry notification cancellation when paused/stopped, lifecycle-gated permission checks (`0.0%` idle drain), wired the Settings **Diagnostics Bench** charger simulator and per-session Health calibration delete, and synced Glance home widget refreshes.
- **Live Charging Curve Timeline & Haptic Chart Scrubbing**: Added a new **Live Charging Curve / Power & Thermal Timeline** card on the Dashboard plotting Wattage (`W`) and Temperature (`°C`) splines alongside `CC Bulk` / `CV Taper` / `Discharge Load` stage badges, haptic tick feedback when scrubbing 30-day Health, 7-day Screen Time, or Live Oscilloscope charts, and a **Glassmorphic Glance Home Widget**.

## [v2.2] (Build 13) — 2026-12-04
- **APK Asset**: `assets/apk/battery-pulse-debug.apk`
- **Complete Precision Hardware-Instrument UI Rework**: Redesigned all 5 screens (**Dashboard**, **App Usage**, **Deep Sleep**, **Health**, **Settings**), dialogs, top telemetry header, and floating navigation capsule using a unified `PrecisionSurfaceKit`, proportionally scaled calibrated circular gauges (`ElectricCoreGauge`, `HealthCalibrationDial`, `DeepSleepCoreDial`), refined obsidian & light palettes, and `JetBrainsMono` numerical readouts.
- **Ampere-Style Charger & Cable Speed Meter + AccuBattery 3-Mode Runtime Strip**: Added live **Min / Live / Peak `mA`**, charger speed grading (`TURBO PD` / `FAST CHARGE` / `STANDARD` / `SLOW USB`), 12-segment precision power meter bar, **Screen-On / Combined / Standby** (or **To Limit / To 100% / Stored**) runtime estimator, and one-glance Electron-style vitals chips on the Dashboard.
- **AccuBattery-Style Interactive Li-Ion Wear Guard & Charge Limit Slider**: Added an interactive `60%–100%` charge target slider and scientific exponential Lithium-Ion cycle-wear curve on the **Health** tab showing live wear per charge (`0.21 cycles` at `80%` vs `1.00 cycle` at `100%`) and lifespan multiplier, synced directly to the background charge-limit alarm.
- **Smaller Permission Bar & Expanded "About Your Battery" Showcase**: Shrunk the first-launch Setup permission controls into an ultra-compact 2×2 interactive strip so **"About Your Battery"** (scaled gauge, 2×2 Current/Power/Voltage/Temp grid, health score, capacity, thermal headroom, cycles, and Android HAL specs) takes center stage. Also added a visual **Power Share Split Bar** (SOT vs. Deep Sleep vs. Awake Standby) and slim optional Usage Access banner on the App Usage screen.
- **Flagship GitHub Presentation**: Upgraded `README.md` with hero branding, badges, feature/architecture matrices, added `CONTRIBUTING.md`, GitHub issue templates, and expanded Robolectric UI test coverage across all screens.

## [v2.1] (Build 12) — 2026-12-01
- **APK Asset**: `assets/apk/battery-pulse-debug.apk`
- **Background Auto-Reset & Eco Efficiency Mode (Setup & Settings)**: Added a dedicated **Step 4: Background Auto-Reset & Eco Mode** toggle in the first-launch Setup screen (and in Settings alongside an instant `"Reset Background Session & Free RAM Now"` button) that automatically resets SOT & Deep Sleep counters on unplug, full charge, and midnight while trimming background memory caches for `0.0%` idle battery drain.
- **Family Link Compatible Setup (Optional Usage Access)**: Made **Step 2 (Usage Access)** optional during first-launch setup so users on Family Link or restricted profiles can launch and use Battery Pulse with only **Step 1 (Unrestricted Background Battery)** required.
- **Exact Battery `%` & `mAh` Lost in SOT vs. Deep Sleep Background**: Added real-time percentage (`-%`) and capacity (`mAh`) lost breakdowns across **Screen On (SOT)**, **Kernel Deep Sleep**, and **CPU Awake Background** on the Dashboard ("Since last charge" & "Drain Rate & Deep Sleep"), the Deep Sleep tab ("Battery % Lost Breakdown" card + 2×2 grid tiles), and the App Usage overview cards.
- **True Standby Drain Calibration**: Eliminated transient foreground wake-up current spikes from standby drain averaging, accurately calculating kernel deep-sleep (`~15 mA` / `~0.33%/hr`) vs. awake-standby drain rates.
- **New Neon Eco Battery Icon**: Updated the Android adaptive launcher icon, all `mipmap-*` densities, Fastlane store icon, and in-app brand crest logo with the new 3D Neon Eco Battery & Leaf artwork.

## [v2.0] (Build 11) — 2026-11-30
- **APK Asset**: `assets/apk/battery-pulse-debug.apk`
- **Zero Background CPU (`0.0%`) & Low RAM (`< 65 MB`)**: Stopped background 1–3s polling loops, background `UsageStatsManager` IPC queries, continuous Room SQLite disk writes, and frequent Jetpack Glance widget rebuilds whenever Battery Pulse is in the background (relying purely on event-driven OS battery broadcasts), and replaced eager full-resolution icon loading for all installed apps with an on-demand 72×72px LRU icon cache that clears on `ON_STOP` / `onTrimMemory`.
- **Interactive 7-Day Screen Time & Battery Trend**: Added a dual-metric 7-day bar and trend spline chart correlating daily screen-on time (`Hours` / `mAh`) with battery percentage consumed (`%`) and drain pace (`%/hr`).
- **Accurate Foreground & Background Usage Engine**: Fixed multi-activity foreground transitions inside the same app, excluded Home Screen Launcher packages from user screen time, filtered out multi-day `UsageStats` rollup buckets, and preserved kernel boot deep sleep telemetry after unplugging.
- **Unified Dashboard UI & Clean Layout**: Restyled the first-launch Setup Wizard and Deep Sleep section to match the unified Dashboard card and circular gauge design, and removed the 30-day Historical Battery Health Trend chart from the main Dashboard (keeping it dedicated to the Health tab).

## [v1.9] (Build 10) — 2026-11-30
- **APK Asset**: `assets/apk/battery-pulse-debug.apk`
- Added a dedicated **Deep Sleep & Background Drain** navigation section (`DeepSleepScreen.kt`) with a 360° Deep Sleep efficiency dial, CPU Sleep vs. WakeLock duty cycle breakdown, standby drain rate (`%/hr` & `mA`), and per-app background service drain list.
- Polished the **App Usage** and **Dashboard** UI for a cleaner, unified look and replaced all repository/store screenshots with real screenshots captured directly from the app.
- Optimized battery efficiency: removed continuous 60fps infinite canvas animations, paused telemetry polling when backgrounded, and throttled `UsageStatsManager` IPC queries.

## [v1.8] (Build 9) — 2026-11-29
- **APK Asset**: `assets/apk/battery-pulse-debug.apk`
- Restyled **App Usage** screen to match the **Dashboard UI** design system and added a dedicated **Deep Sleep & Background Drain** telemetry section.
- Gated the calibration wizard so users cannot proceed without required background and usage permissions.

## [v1.7] (Build 8) — 2026-11-29
- **APK Asset**: `assets/apk/battery-pulse-debug.apk`
- Added interactive Recharts-style **30-Day Historical Battery Health Percentage** visualization (`HistoricalBatteryHealth30DayChartCard`) on the **Health** screen with smooth monotone spline `AreaChart`, dashed `CartesianGrid`, `7D / 14D / 30D` window selector, and touch/drag Tooltip scrubbing.
