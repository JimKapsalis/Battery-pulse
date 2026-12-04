# Battery Pulse — Changelog

## [v2.2] (Build 13) — 2026-12-04
- **APK Asset**: `assets/apk/battery-pulse-debug.apk`
- **Complete Precision Hardware-Instrument UI Rework**: Redesigned all 5 screens (**Dashboard**, **App Usage**, **Deep Sleep**, **Health**, **Settings**), dialogs, top telemetry header, and floating navigation capsule using a unified `PrecisionSurfaceKit` (`TelemetryCard`, `SectionHeaderRow`, `StatusPillBadge`, `SegmentedProportionBar`), calibrated tick-bezel circular gauges (`ElectricCoreGauge`, `HealthCalibrationDial`, `DeepSleepCoreDial`), refined obsidian & light palettes, and `JetBrainsMono` numerical readouts.
- **Smaller Permission Bar & Expanded "About Your Battery" Showcase**: Shrunk the first-launch Setup permission controls into an ultra-compact 2×2 interactive strip so the main viewport prominently showcases **"About Your Battery"** (live gauge, real-time current/wattage/voltage/temperature, battery health score, design capacity & coulomb counter, thermal headroom, charge cycles, and Android HAL status). Also reduced the optional App Usage permission prompt to a slim single-row bar so SOT/Standby analytics and the 7-day trend stay above the fold.
- **Modularized Charts & Edge-to-Edge Polish**: Extracted the 7-day Screen Time & Battery Trend card into its own module, added `navigationBarsPadding()` to the floating capsule bar with `48dp` accessible touch targets, and unified all calibration dialogs under the active theme.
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
