# Battery Pulse — Changelog

## [v2.1] (Build 12) — 2026-12-01
- **APK Asset**: `assets/apk/battery-pulse-debug.apk`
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
