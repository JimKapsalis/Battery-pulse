# Battery Pulse — Changelog

## [v1.8] (Build 9) — 2026-11-29
- **APK Asset**: `assets/apk/battery-pulse-debug.apk`
- Restyled **App Usage** screen to match the **Dashboard UI** design system and added a dedicated **Deep Sleep & Background Drain** telemetry section.
- Gated the calibration wizard so users cannot proceed without required background and usage permissions.

## [v1.7] (Build 8) — 2026-11-29
- **APK Asset**: `assets/apk/battery-pulse-debug.apk`
- Added interactive Recharts-style **30-Day Historical Battery Health Percentage** visualization (`HistoricalBatteryHealth30DayChartCard`) on the **Health** and **Dashboard** screens with smooth monotone spline `AreaChart`, dashed `CartesianGrid`, `7D / 14D / 30D` window selector, and touch/drag Tooltip scrubbing.
