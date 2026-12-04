# Contributing to Battery Pulse

Thank you for your interest in contributing to **Battery Pulse**! Whether you are fixing a device-specific `BatteryManager` quirk, refining telemetry accuracy, or polishing the Jetpack Compose UI, your contributions are welcome.

## Project Architecture

- **Language & UI**: Kotlin, Jetpack Compose, Material Design 3, bundled `JetBrainsMono` & `SpaceGrotesk` fonts.
- **State & Architecture**: MVVM (`BatteryGuruViewModel` + `StateFlow`) with constructor/singleton repository injection (`BatteryRepository`).
- **Persistence**: Room SQLite (`BatteryHealthDatabase`) for calibration & health history; Jetpack DataStore Preferences for settings.
- **Telemetry**: `HardwareBatteryReader` (direct Android `BatteryManager` & Android 16–17 HAL properties), `BatteryChangedBroadcastReceiver`, and `AppUsageManager`.

## Power Efficiency Rules (Important)

Battery Pulse maintains **0.0% idle background CPU** and **< 65 MB RAM**. When submitting PRs, please adhere to these engineering principles:
1. **No background polling loops**: Rely on `ACTION_BATTERY_CHANGED` broadcasts when the UI is not visible (`Lifecycle.Event.ON_STOP`).
2. **No infinite 60fps canvas loops**: Use state-driven Compose animations (`animateFloatAsState`) instead of continuous background redraws.
3. **Preserve Family Link compatibility**: Never make `PACKAGE_USAGE_STATS` a hard launch blocker.
4. **Preserve `testTag` identifiers**: All primary interactive controls and cards use stable `snake_case` `Modifier.testTag(...)` keys verified by Robolectric tests.

## Building & Testing Locally

```bash
# Compile debug APK
gradle :app:assembleDebug

# Run all unit & Robolectric Compose UI tests
gradle :app:testDebugUnitTest
```

## Submitting a Pull Request

1. Fork the repository and create a descriptive feature branch (`feat/...` or `fix/...`).
2. Keep files modular and cohesive (prefer extracting complex cards/charts into dedicated composables).
3. Add or update Robolectric tests in `app/src/test/java/com/example/ExampleRobolectricTest.kt` for any new user-facing flows.
4. Ensure `gradle :app:assembleDebug` and `gradle :app:testDebugUnitTest` both pass cleanly before opening your PR.
