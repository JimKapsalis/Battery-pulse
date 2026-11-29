# Battery Pulse — APK Release Changelog

## Latest Build: v1.3 (versionCode 4) — 2026-11-29

### Included APK Binaries
- `battery-pulse-v1.3.apk` (Versioned v1.3 Build 4 APK)
- `battery-pulse-debug.apk` (Latest main APK)
- `app-debug.apk` (Standard Gradle debug APK)

### v1.3 Release Notes
1. **Floating Split Capsule Bottom Navigation Bar**: Rounded floating pill on the left with expanding active badge (icon + label) and detached circular **Settings** button on the right.
2. **Real-Time `ACTION_BATTERY_CHANGED` BroadcastReceiver (`BatteryChangedBroadcastReceiver`)**: Listens for `ACTION_BATTERY_CHANGED`, `ACTION_POWER_CONNECTED`, and `ACTION_POWER_DISCONNECTED` to immediately fetch real-time voltage (`mV`/`V`), temperature (`°C`), charging status, level (`%`), and health.
3. **Complete Glassmorphic UI Upgrade**:
   - **Battery Hub (`DashboardScreen`)**: Dual Voltage/Temp header, glowing 360° SoC gauge, 4-in-a-row `REAL-TIME TELEMETRY` strip, `BATTERY USAGE (last 1 hr)` spline chart with Y-axis & timestamps, and side-by-side `CELL VOLTAGES` + `POWER DISTRIBUTION` cards.
   - **Power Drain Analyzer (`AppUsageScreen`)**: 4-column lavender `Apps / System / Network / Hardware` distribution chart, `Total Drain (mAh)`, `Estimated Remaining`, and per-app `Active | Background | Total mAh` cards with red/orange/yellow percentage pill bars.
   - **Battery Health (`HealthCapacityScreen`)**: Glowing cyan `Battery Condition` ring, `Wear Rate` & `Charge Cycles` statistics, and `Calibration Over Time` spline chart.
4. **Full Unclipped Typography & Reliable App Launch**: Removed fixed button heights, updated label typography to `SpaceGroteskFontFamily`, and cleaned up `AndroidManifest.xml` launcher activity registration.
