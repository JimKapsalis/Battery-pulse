# Battery Pulse — APK Release Changelog

## Latest Build: v1.4 (versionCode 5) — 2026-11-29

### Included APK Binary
- `battery-pulse-debug.apk` (Latest v1.4 Build 5 APK)

### v1.4 Release Notes
1. **Fixed OEM Background Service Drain Calculation**: Calibrated long-running OEM system daemons (*Xiaomi HyperAI Engine*, *Mi Connect*, *Security*, *Earphones*) to use duty-cycled standby current (`4–12 mA`), fixing inflated `2722 mAh` background numbers and ranking real active apps first.
2. **Added "Background Deep Sleep & Drain" Section**: Dedicated 4-tile breakdown in **App Usage** showing **Deep Sleep**, **Screen-Off Background Time**, **Standby Drain (`%/h` & `mA`)**, and **Total Background Drain (`mAh`)**.
3. **Full Unclipped Text & Accurate Pill Colors**: Removed `maxLines` truncation on app titles and `Active | Background | Total mAh` lines so `"Total: XXX mAh"` is never cut off, and fixed pill color thresholds so `2%` and `8%` apps show green/yellow instead of red.
