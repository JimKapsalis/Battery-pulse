# Battery Pulse — Changelog

All notable updates, builds, and APK releases for **Battery Pulse** (`com.aistudio.batteryguru.vltpwx`).

---

## [v1.4] (Build 5) — 2026-11-29

### 📦 APK Asset Included
- [`assets/apk/battery-pulse-debug.apk`](apk/battery-pulse-debug.apk) — **Latest v1.4 (Build 5) APK**

### ✨ What's New & Fixed
- **Fixed OEM Background Daemon Drain Calculation (`AppUsageManager.kt`)**:
  - Calibrated background service current draw for long-running OEM system daemons (such as *Xiaomi HyperAI Engine*, *Mi Connect*, *Security*, and *Earphones*) to use realistic standby duty-cycled current (`4–12 mA`) instead of active foreground current, eliminating inflated `2722 mAh` numbers and prioritizing real active screen-on apps (*Brave*, *TikTok*, etc.).
- **Added Dedicated "Background Deep Sleep & Drain" Section (`AppUsageScreen.kt`)**:
  - Displays a 4-tile telemetry breakdown right inside the App Usage Analyzer: **DEEP SLEEP** (`duration` + `%`), **SCREEN-OFF BG** (`duration` + `awake %`), **STANDBY DRAIN** (`%/h` + `~mA`), and **BACKGROUND DRAIN** (`total mAh` + `duration`), plus a visual Deep Sleep vs. Awake Standby progress bar.
- **Full Unclipped App Row Text & Accurate Percentage Pill Colors**:
  - App titles and `Active | Background | Total mAh` telemetry lines now span full width without cutting off `"Total: ..."` or `"Engi..."`.
  - Percentage pill bars now color-grade strictly by share percentage (`>= 20%` Red, `13–19%` Orange, `7–12%` Yellow, `< 7%` Green) so low-drain apps (`2%`, `8%`) are never shown in red.

---

## [v1.3] (Build 4) — 2026-11-29

### ✨ What's New & Fixed
- **Floating Split Capsule Bottom Navigation Bar (`FloatingCapsuleBottomBar`)**:
  - Redesigned bottom navigation with a floating left capsule pill containing an expanding active pill badge and a detached circular **Settings** button on the right.
- **Dedicated Real-Time `ACTION_BATTERY_CHANGED` BroadcastReceiver (`BatteryChangedBroadcastReceiver`)**:
  - Added and registered `BatteryChangedBroadcastReceiver` to stream real-time voltage, temperature, and charging status.
- **High-Tech Glassmorphic UI Across All 3 Screens**:
  - Upgraded **Battery Hub**, **Power Drain Analyzer**, and **Battery Health** screens.
