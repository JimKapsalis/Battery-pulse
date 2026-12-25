# Battery Pulse v3.1 (Build 15) — Release Notes

**Release Date:** 2026-12-25  
**Package ID:** `com.aistudio.batteryguru.vltpwx`  
**Version:** `3.1` (`versionCode = 15`)  
**Min / Target SDK:** Android 7.0 – 17 (`API 24 – 36`)

---

## Highlights

- **Fixed Background App Usage Tracking**
  - Captures background-only apps (music players, GPS navigation, VPNs, messaging services) even when foreground screen time is under 5 seconds.
  - Uses Android 10+ `UsageStats.totalTimeForegroundServiceUsed` as a fallback on `TODAY` and `LAST_24_HOURS` when `UsageEvents` misses a service start before the query window.
  - Closes active foreground services on `DEVICE_SHUTDOWN`, removes artificial foreground-relative background caps, and applies realistic category-aware background current draw.
  - Fixes **SOT & Sleep** background rows so they display **background-only `%`** instead of total app `%`.

- **Fixed SOT & Sleep Tracking Accuracy**
  - Persists screen interactive state across process restarts and reconstructs exact OS `SCREEN_INTERACTIVE` / `SCREEN_NON_INTERACTIVE` durations via `UsageEvents` (when Usage Access is granted).
  - Splits kernel deep sleep cleanly inside screen-state transitions so sleep never leaks into SOT.
  - Prevents Midnight `UsageStats` totals from inflating `"Since Unplugged"` sessions and removes fabricated boot standby percentages.
  - Displays a clean **MEASURING** state instead of `100% Awake / WAKELOCKS` until real sleep data is recorded.

- **Upgraded Liquid-Glass Circles & Charts**
  - Enhanced `ElectricCoreGauge`, `HealthCalibrationDial`, `DeepSleepCoreDial`, `ThermalWaveformCanvas`, `PerChargeCapacityBarChart`, 7-Day Screen Time & Battery Trend, Dashboard live sparkline / Charging Curve / Oscilloscope, and 30-Day Health & Li-Ion Wear curves with frosted recessed glass wells, diagonal specular rims, concentric orbital rings, luminous dual-stroke glow halos, glowing endpoint orbs, and rounded capsule bar rails.

- **Theme-Synced Home Widget, Update Recovery & In-App Release Notes**
  - `BatteryPulseWidget` mirrors your selected app theme (dark/light polarity + accents) and live charge target badge.
  - `BootCompletedReceiver` handles `ACTION_MY_PACKAGE_REPLACED` so background monitoring resumes automatically after app updates.
  - Added **About Battery Pulse** card in Settings with an in-app **What's New in v3.1** glass sheet.

---

## Release Assets

| File | Description |
| :--- | :--- |
| `battery-pulse-debug.apk` | Signed installable APK for **v3.1 (Build 15)** |
| `SHA256SUMS.txt` | SHA-256 checksum for verifying APK integrity |
| `CHANGELOG.md` | Full version history synchronized with repo root |
| `RELEASE_NOTES_v3.1.md` | GitHub Release description body |

---

## Verify Integrity

```bash
sha256sum -c SHA256SUMS.txt
```
