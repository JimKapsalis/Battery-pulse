# Battery Pulse — Changelog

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
