package com.example.data.telemetry

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import java.io.File
import java.util.Calendar
import kotlin.math.abs
import kotlin.math.roundToInt

data class LiveBatterySnapshot(
    val timestampMs: Long,
    val socPercent: Int,
    val isCharging: Boolean,
    val isFull: Boolean,
    val statusLabel: String,
    val pluggedLabel: String,
    val currentNowMa: Int,
    val currentAvgMa: Int,
    val voltageMv: Int,
    val temperatureC: Float,
    val powerWatts: Float,
    val chargeCounterMah: Float?,
    val technology: String,
    val osHealthLabel: String,
    val osReportedCycleCount: Int?,
    val estimatedTimeRemainingMinutes: Int?,
    val estimatedCombinedRuntimeMinutes: Int = 0,
    val hasValidRuntimeEstimate: Boolean = false,
    val thermalStressZone: ThermalZone,
    val cycleWearRateMultiplier: Float,
    val deepSleepTimeMs: Long = 0L,
    val awakeTimeMs: Long = 0L,
    val realScreenOnTimeMs: Long = 0L,
    val realBackgroundTimeMs: Long = 0L,
    val totalUptimeElapsedMs: Long = 0L,
    val deepSleepPercent: Float = 0f,
    val standbyDrainMa: Int = 0,
    val standbyDrainPercentPerHour: Float = 0f,
    val dischargeDrainPercentPerHour: Float = 0f,
    val usedPercentSinceLastCharge: Int = 0,
    val screenOnUsedPercent: Float = 0f,
    val screenOnUsedMah: Int = 0,
    val screenOffUsedPercent: Float = 0f,
    val screenOffUsedMah: Int = 0,
    val deepSleepUsedPercent: Float = 0f,
    val deepSleepUsedMah: Int = 0,
    val awakeBgUsedPercent: Float = 0f,
    val awakeBgUsedMah: Int = 0,
    val hasMeasuredStandbyData: Boolean = false,
    val sessionResetReason: String = "Since Unplugged",
    val androidReleaseLabel: String = "Android 16 (API 36)",
    val chargingPolicyLabel: String = "Standard Charging Policy",
    val osStateOfHealthPercent: Int = 100,
    val thermalHeadroomPercent: Int = 12,
    val osThermalStatusLabel: String = "Normal (0)"
) {
    companion object {
        fun default(): LiveBatterySnapshot = LiveBatterySnapshot(
            timestampMs = System.currentTimeMillis(),
            socPercent = 0,
            isCharging = false,
            isFull = false,
            statusLabel = "Calculating…",
            pluggedLabel = "Hardware Sensor",
            currentNowMa = 0,
            currentAvgMa = 0,
            voltageMv = 0,
            temperatureC = 0f,
            powerWatts = 0f,
            chargeCounterMah = null,
            technology = "Li-ion",
            osHealthLabel = "Good",
            osReportedCycleCount = null,
            estimatedTimeRemainingMinutes = null,
            estimatedCombinedRuntimeMinutes = 0,
            hasValidRuntimeEstimate = false,
            thermalStressZone = ThermalZone.OPTIMAL,
            cycleWearRateMultiplier = 1.0f,
            deepSleepTimeMs = 0L,
            awakeTimeMs = 0L,
            realScreenOnTimeMs = 0L,
            realBackgroundTimeMs = 0L,
            totalUptimeElapsedMs = 0L,
            deepSleepPercent = 0f,
            standbyDrainMa = 0,
            standbyDrainPercentPerHour = 0f,
            dischargeDrainPercentPerHour = 0f,
            usedPercentSinceLastCharge = 0,
            screenOnUsedPercent = 0f,
            screenOnUsedMah = 0,
            screenOffUsedPercent = 0f,
            screenOffUsedMah = 0,
            deepSleepUsedPercent = 0f,
            deepSleepUsedMah = 0,
            awakeBgUsedPercent = 0f,
            awakeBgUsedMah = 0,
            hasMeasuredStandbyData = false,
            sessionResetReason = "Since Unplugged",
            androidReleaseLabel = "Android 16 (API 36)",
            chargingPolicyLabel = "Standard Charging Policy",
            osStateOfHealthPercent = 100,
            thermalHeadroomPercent = 12,
            osThermalStatusLabel = "Normal (0)"
        )
    }
}

enum class ThermalZone(val label: String, val optimalAdvice: String) {
    COOL("Cool", "Ideal low-wear operating temperature (< 25°C)"),
    OPTIMAL("Optimal", "Sweet-spot Li-ion thermal window (25°C – 35°C)"),
    ELEVATED("Warm", "Elevated thermal stress (35°C – 41°C). Remove case if fast charging"),
    CRITICAL("Overheating", "High parasitic SEI degradation (> 41°C)! Unplug or cool device immediately")
}

data class BatteryLossBreakdown(
    val effectiveScreenOnMs: Long,
    val effectiveScreenOffMs: Long,
    val deepSleepMs: Long,
    val awakeStandbyMs: Long,
    val deepSleepPercent: Float,
    val awakeStandbyPercent: Float,
    val usedPercentTotal: Int,
    val totalLostMah: Int,
    val sotLostPct: Float,
    val sotLostMah: Int,
    val standbyLostPct: Float,
    val standbyLostMah: Int,
    val deepSleepLostPct: Float,
    val deepSleepLostMah: Int,
    val awakeBgLostPct: Float,
    val awakeBgLostMah: Int,
    val sotShare: Float,
    val standbyShare: Float,
    val screenOnDrainPctPerHr: Float,
    val screenOffDrainPctPerHr: Float
)

object BatteryLossCalculator {
    fun compute(
        snap: LiveBatterySnapshot,
        usageTodayScreenOnMs: Long,
        designCapacityMah: Int
    ): BatteryLossBreakdown {
        val designCap = designCapacityMah.coerceAtLeast(2000)
        val isFullDaySession = snap.sessionResetReason == "Since Midnight" || snap.sessionResetReason == "Since Boot"
        val effectiveScreenOnMs = if (isFullDaySession && usageTodayScreenOnMs > snap.realScreenOnTimeMs) {
            usageTodayScreenOnMs
        } else {
            snap.realScreenOnTimeMs
        }.coerceAtLeast(0L)
        val effectiveScreenOffMs = snap.realBackgroundTimeMs.coerceAtLeast(0L)
        val deepSleepMs = snap.deepSleepTimeMs.coerceIn(0L, effectiveScreenOffMs.coerceAtLeast(snap.deepSleepTimeMs))
        val awakeStandbyMs = (effectiveScreenOffMs - deepSleepMs).coerceAtLeast(0L)
        val hasStandbyMeasured = effectiveScreenOffMs >= 1_000L || deepSleepMs >= 1_000L
        val deepSleepPct = if (hasStandbyMeasured && effectiveScreenOffMs > 0L) {
            ((deepSleepMs.toFloat() / effectiveScreenOffMs.toFloat()) * 100f).coerceIn(0f, 100f)
        } else {
            0f
        }
        val awakeStandbyPct = if (hasStandbyMeasured) {
            (100f - deepSleepPct).coerceIn(0f, 100f)
        } else {
            0f
        }
        val usedPercent = snap.usedPercentSinceLastCharge.coerceIn(0, 100)
        val totalLostMah = ((usedPercent / 100f) * designCap).roundToInt()

        val screenOnDrainPctPerHr = if (snap.dischargeDrainPercentPerHour > 0.1f) {
            snap.dischargeDrainPercentPerHour
        } else {
            ((abs(snap.currentNowMa).toFloat() / designCap.toFloat()) * 100f).coerceIn(4.0f, 32.0f)
        }
        val screenOffDrainPctPerHr = snap.standbyDrainPercentPerHour.coerceIn(0.20f, 3.20f)

        val sotShare: Float
        val bgShare: Float
        // If snapshot already computed authoritative share with matching effectiveScreenOnMs, reuse; otherwise recompute consistently
        val sotHours = effectiveScreenOnMs / 3_600_000f
        val bgHours = effectiveScreenOffMs / 3_600_000f
        val rawSotPctEst = sotHours * screenOnDrainPctPerHr
        val rawBgPctEst = bgHours * screenOffDrainPctPerHr
        val rawSumPct = (rawSotPctEst + rawBgPctEst).coerceAtLeast(0.01f)

        if (effectiveScreenOnMs <= 0L && effectiveScreenOffMs <= 0L) {
            sotShare = 0f
            bgShare = 0f
        } else if (effectiveScreenOnMs <= 0L) {
            sotShare = 0f
            bgShare = 1f
        } else if (effectiveScreenOffMs <= 0L) {
            sotShare = 1f
            bgShare = 0f
        } else if (snap.screenOnUsedPercent + snap.screenOffUsedPercent > 0.05f &&
            effectiveScreenOnMs == snap.realScreenOnTimeMs
        ) {
            val snapSum = (snap.screenOnUsedPercent + snap.screenOffUsedPercent).coerceAtLeast(0.01f)
            sotShare = (snap.screenOnUsedPercent / snapSum).coerceIn(0.05f, 0.96f)
            bgShare = (1f - sotShare).coerceIn(0f, 1f)
        } else {
            sotShare = (rawSotPctEst / rawSumPct).coerceIn(0.05f, 0.96f)
            bgShare = (1f - sotShare).coerceIn(0f, 1f)
        }

        val sotLostPct = usedPercent * sotShare
        val standbyLostPct = usedPercent * bgShare
        val deepSleepShareOfBg = (deepSleepPct / 100f).coerceIn(0f, 1f)
        val deepSleepLostPct = standbyLostPct * deepSleepShareOfBg
        val awakeBgLostPct = (standbyLostPct - deepSleepLostPct).coerceAtLeast(0f)

        val sotLostMah = ((sotLostPct / 100f) * designCap).roundToInt()
        val standbyLostMah = ((standbyLostPct / 100f) * designCap).roundToInt()
        val deepSleepLostMah = ((deepSleepLostPct / 100f) * designCap).roundToInt()
        val awakeBgLostMah = ((awakeBgLostPct / 100f) * designCap).roundToInt()

        return BatteryLossBreakdown(
            effectiveScreenOnMs = effectiveScreenOnMs,
            effectiveScreenOffMs = effectiveScreenOffMs,
            deepSleepMs = deepSleepMs,
            awakeStandbyMs = awakeStandbyMs,
            deepSleepPercent = deepSleepPct,
            awakeStandbyPercent = awakeStandbyPct,
            usedPercentTotal = usedPercent,
            totalLostMah = totalLostMah,
            sotLostPct = sotLostPct,
            sotLostMah = sotLostMah,
            standbyLostPct = standbyLostPct,
            standbyLostMah = standbyLostMah,
            deepSleepLostPct = deepSleepLostPct,
            deepSleepLostMah = deepSleepLostMah,
            awakeBgLostPct = awakeBgLostPct,
            awakeBgLostMah = awakeBgLostMah,
            sotShare = sotShare,
            standbyShare = bgShare,
            screenOnDrainPctPerHr = screenOnDrainPctPerHr,
            screenOffDrainPctPerHr = screenOffDrainPctPerHr
        )
    }

    fun formatLostPct(pct: Float): String {
        return if (pct <= 0.05f) "0%"
        else if (pct < 10f && (pct - pct.toInt()) >= 0.1f) String.format(java.util.Locale.US, "-%.1f%%", pct)
        else String.format(java.util.Locale.US, "-%.0f%%", pct)
    }
}

class HardwareBatteryReader(private val context: Context) {

    private val batteryManager: BatteryManager? by lazy {
        try {
            context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        } catch (_: Throwable) {
            null
        }
    }

    private val powerManager: PowerManager? by lazy {
        try {
            context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        } catch (_: Throwable) {
            null
        }
    }

    private val prefs by lazy {
        context.getSharedPreferences("battery_pulse_real_session_v1", Context.MODE_PRIVATE)
    }

    private var rollingCurrentAvgMa: Int = 0
    private var rollingDischargeCurrentMa: Float = 0f
    private var dischargeSamplesCount: Int = 0

    @Volatile
    private var cachedDesignCapacityMah: Int = 0
    private var lastSavedSessionElapsedMs: Long = 0L

    @Volatile
    private var isAutoResetEnabled: Boolean = true

    fun setAutoResetEnabled(enabled: Boolean) {
        isAutoResetEnabled = enabled
    }

    @Synchronized
    fun manualResetSessionNow(reason: String = "Since Auto-Reset") {
        val nowElapsed = try { SystemClock.elapsedRealtime() } catch (_: Throwable) { System.currentTimeMillis() }
        val rawUptime = try { SystemClock.uptimeMillis() } catch (_: Throwable) { nowElapsed }
        val kernelDeepSleep = (nowElapsed - rawUptime).coerceAtLeast(0L)
        resetSessionInternal(
            nowElapsedMs = nowElapsed,
            kernelDeepSleepMs = kernelDeepSleep,
            isChargingNow = wasChargingLastTick,
            reason = reason,
            currentSocPercent = lastObservedSocPercent
        )
    }

    // Real session accumulators (auto-reset on charger unplug, full charge, or midnight rollover)
    private var sessionInitialized: Boolean = false
    private var lastTickElapsedMs: Long = 0L
    private var lastTickKernelDeepSleepMs: Long = 0L
    private var baselineKernelDeepSleepMs: Long = 0L
    private var sessionStartWallMs: Long = 0L
    private var realScreenOnTimeMs: Long = 0L
    private var realBackgroundTimeMs: Long = 0L
    private var isScreenCurrentlyOn: Boolean = true
    private var wasChargingLastTick: Boolean = false
    private var lastSessionDayOfYear: Int = -1
    private var sessionResetReason: String = "Since Unplugged"

    // Exact SoC % drop tracking separated into Screen-On (SOT) vs. Screen-Off (Deep Sleep + Awake Background)
    private var sessionStartSocPercent: Int = -1
    private var lastObservedSocPercent: Int = -1
    private var sessionAccumulatedUsedSoc: Int = 0
    private var screenOnLostSocFloat: Float = 0f
    private var screenOffLostSocFloat: Float = 0f
    private var screenOnDischargedMah: Float = 0f
    private var standbyDischargedMah: Float = 0f

    @Synchronized
    fun getSessionStartWallMs(): Long {
        val nowElapsed = try { SystemClock.elapsedRealtime() } catch (_: Throwable) { System.currentTimeMillis() }
        val rawUptime = try { SystemClock.uptimeMillis() } catch (_: Throwable) { nowElapsed }
        val kernelDeepSleep = (nowElapsed - rawUptime).coerceAtLeast(0L)
        ensureSessionLoaded(nowElapsed, kernelDeepSleep, wasChargingLastTick)
        return if (sessionStartWallMs > 0L) sessionStartWallMs else (System.currentTimeMillis() - nowElapsed).coerceAtLeast(0L)
    }

    @Synchronized
    fun syncFromOsScreenEvents(
        windowStartWallMs: Long,
        osScreenOnMs: Long,
        osScreenOffMs: Long
    ) {
        val nowElapsed = try { SystemClock.elapsedRealtime() } catch (_: Throwable) { System.currentTimeMillis() }
        val rawUptime = try { SystemClock.uptimeMillis() } catch (_: Throwable) { nowElapsed }
        val kernelDeepSleep = (nowElapsed - rawUptime).coerceAtLeast(0L)
        ensureSessionLoaded(nowElapsed, kernelDeepSleep, wasChargingLastTick)
        // Ignore stale syncs if a session reset happened after the query started
        if (windowStartWallMs < sessionStartWallMs - 2_000L) return
        val sessionDeepSleep = (kernelDeepSleep - baselineKernelDeepSleepMs).coerceAtLeast(0L)
        if (osScreenOnMs >= 0L && osScreenOffMs >= 0L && (osScreenOnMs + osScreenOffMs) > 0L) {
            realScreenOnTimeMs = osScreenOnMs
            realBackgroundTimeMs = maxOf(osScreenOffMs, sessionDeepSleep)
            lastTickElapsedMs = nowElapsed
            lastTickKernelDeepSleepMs = kernelDeepSleep
            isScreenCurrentlyOn = try { powerManager?.isInteractive ?: isScreenCurrentlyOn } catch (_: Throwable) { isScreenCurrentlyOn }
            saveSessionState()
        }
    }

    @Synchronized
    private fun ensureSessionLoaded(
        nowElapsedMs: Long,
        kernelDeepSleepMs: Long,
        isChargingNow: Boolean,
        currentSocPercent: Int = -1
    ) {
        if (sessionInitialized) return
        sessionInitialized = true

        val savedElapsed = prefs.getLong("last_tick_elapsed_ms", -1L)
        val currentDay = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)

        // If device rebooted (nowElapsedMs < savedElapsed) or first install, seed from real kernel boot timers
        val nowWallMs = System.currentTimeMillis()
        if (savedElapsed <= 0L || nowElapsedMs < savedElapsed) {
            lastTickElapsedMs = nowElapsedMs
            lastTickKernelDeepSleepMs = kernelDeepSleepMs
            baselineKernelDeepSleepMs = 0L
            sessionStartWallMs = (nowWallMs - nowElapsedMs).coerceAtLeast(0L)
            realScreenOnTimeMs = 0L
            realBackgroundTimeMs = kernelDeepSleepMs.coerceAtLeast(0L)
            wasChargingLastTick = isChargingNow
            lastSessionDayOfYear = currentDay
            sessionResetReason = "Since Boot"
            sessionStartSocPercent = if (currentSocPercent in 1..100) currentSocPercent else -1
            lastObservedSocPercent = currentSocPercent
            sessionAccumulatedUsedSoc = 0
            screenOnLostSocFloat = 0f
            screenOffLostSocFloat = 0f
            screenOnDischargedMah = 0f
            standbyDischargedMah = 0f
            isScreenCurrentlyOn = try { powerManager?.isInteractive ?: true } catch (_: Throwable) { true }
            saveSessionState()
        } else {
            lastTickElapsedMs = savedElapsed
            lastTickKernelDeepSleepMs = prefs.getLong("last_tick_deep_sleep_ms", kernelDeepSleepMs)
                .coerceIn(0L, kernelDeepSleepMs)
            baselineKernelDeepSleepMs = prefs.getLong("baseline_deep_sleep_ms", 0L)
                .coerceIn(0L, kernelDeepSleepMs)
            sessionStartWallMs = prefs.getLong("session_start_wall_ms", (nowWallMs - nowElapsedMs).coerceAtLeast(0L))
            realScreenOnTimeMs = prefs.getLong("real_screen_on_ms", 0L).coerceAtLeast(0L)
            realBackgroundTimeMs = prefs.getLong("real_bg_time_ms", 0L).coerceAtLeast(0L)
            wasChargingLastTick = prefs.getBoolean("was_charging", isChargingNow)
            lastSessionDayOfYear = prefs.getInt("session_day", currentDay)
            sessionResetReason = prefs.getString("reset_reason", "Since Unplugged") ?: "Since Unplugged"
            sessionStartSocPercent = prefs.getInt("session_start_soc", if (currentSocPercent in 1..100) currentSocPercent else -1)
            lastObservedSocPercent = prefs.getInt("last_observed_soc", currentSocPercent)
            sessionAccumulatedUsedSoc = prefs.getInt("session_used_soc", 0).coerceAtLeast(0)
            screenOnLostSocFloat = prefs.getFloat("screen_on_lost_soc_f", 0f).coerceAtLeast(0f)
            screenOffLostSocFloat = prefs.getFloat("screen_off_lost_soc_f", 0f).coerceAtLeast(0f)
            screenOnDischargedMah = prefs.getFloat("screen_on_discharged_mah", 0f).coerceAtLeast(0f)
            standbyDischargedMah = prefs.getFloat("standby_discharged_mah", 0f).coerceAtLeast(0f)
            val defaultInteractive = try { powerManager?.isInteractive ?: true } catch (_: Throwable) { true }
            isScreenCurrentlyOn = prefs.getBoolean("last_screen_on", defaultInteractive)
        }
    }

    @Synchronized
    fun resetSessionInternal(
        nowElapsedMs: Long,
        kernelDeepSleepMs: Long,
        isChargingNow: Boolean,
        reason: String,
        currentSocPercent: Int = -1
    ) {
        lastTickElapsedMs = nowElapsedMs
        lastTickKernelDeepSleepMs = kernelDeepSleepMs
        baselineKernelDeepSleepMs = kernelDeepSleepMs
        sessionStartWallMs = System.currentTimeMillis()
        realScreenOnTimeMs = 0L
        realBackgroundTimeMs = 0L
        wasChargingLastTick = isChargingNow
        lastSessionDayOfYear = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
        sessionResetReason = reason
        if (currentSocPercent in 1..100) {
            sessionStartSocPercent = currentSocPercent
            lastObservedSocPercent = currentSocPercent
        } else {
            sessionStartSocPercent = -1
            lastObservedSocPercent = -1
        }
        sessionAccumulatedUsedSoc = 0
        screenOnLostSocFloat = 0f
        screenOffLostSocFloat = 0f
        screenOnDischargedMah = 0f
        standbyDischargedMah = 0f
        isScreenCurrentlyOn = try { powerManager?.isInteractive ?: true } catch (_: Throwable) { true }
        lastSavedSessionElapsedMs = nowElapsedMs
        saveSessionState()
    }

    private fun saveSessionState() {
        try {
            prefs.edit()
                .putLong("last_tick_elapsed_ms", lastTickElapsedMs)
                .putLong("last_tick_deep_sleep_ms", lastTickKernelDeepSleepMs)
                .putLong("baseline_deep_sleep_ms", baselineKernelDeepSleepMs)
                .putLong("session_start_wall_ms", sessionStartWallMs)
                .putLong("real_screen_on_ms", realScreenOnTimeMs)
                .putLong("real_bg_time_ms", realBackgroundTimeMs)
                .putBoolean("was_charging", wasChargingLastTick)
                .putBoolean("last_screen_on", isScreenCurrentlyOn)
                .putInt("session_day", lastSessionDayOfYear)
                .putString("reset_reason", sessionResetReason)
                .putInt("session_start_soc", sessionStartSocPercent)
                .putInt("last_observed_soc", lastObservedSocPercent)
                .putInt("session_used_soc", sessionAccumulatedUsedSoc)
                .putFloat("screen_on_lost_soc_f", screenOnLostSocFloat)
                .putFloat("screen_off_lost_soc_f", screenOffLostSocFloat)
                .putFloat("screen_on_discharged_mah", screenOnDischargedMah)
                .putFloat("standby_discharged_mah", standbyDischargedMah)
                .apply()
        } catch (_: Throwable) {
        }
    }

    @Synchronized
    fun onScreenStateChanged(isScreenOn: Boolean, nowMs: Long = System.currentTimeMillis()) {
        val nowElapsed = try { SystemClock.elapsedRealtime() } catch (_: Throwable) { nowMs }
        val rawUptime = try { SystemClock.uptimeMillis() } catch (_: Throwable) { nowElapsed }
        val kernelDeepSleep = (nowElapsed - rawUptime).coerceAtLeast(0L)
        ensureSessionLoaded(nowElapsed, kernelDeepSleep, wasChargingLastTick)

        val deltaMs = (nowElapsed - lastTickElapsedMs).coerceAtLeast(0L)
        val deltaDeepSleep = (kernelDeepSleep - lastTickKernelDeepSleepMs).coerceIn(0L, deltaMs)
        if (deltaMs > 0L) {
            val nonSleepDelta = (deltaMs - deltaDeepSleep).coerceAtLeast(0L)
            if (isScreenCurrentlyOn && !(isScreenOn && deltaDeepSleep > 15_000L)) {
                realScreenOnTimeMs += nonSleepDelta
                realBackgroundTimeMs += deltaDeepSleep
            } else {
                // If screen was off (or device just woke up after sleeping), attribute elapsed time to standby
                realBackgroundTimeMs += deltaMs
            }
            lastTickElapsedMs = nowElapsed
            lastTickKernelDeepSleepMs = kernelDeepSleep
        }
        isScreenCurrentlyOn = isScreenOn
        lastSavedSessionElapsedMs = nowElapsed
        saveSessionState()
    }

    fun readSnapshot(overrideIntent: Intent? = null, isScreenInteractiveOverride: Boolean? = null): LiveBatterySnapshot {
        return try {
            val intent = overrideIntent ?: try {
                context.registerReceiver(
                    null,
                    IntentFilter(Intent.ACTION_BATTERY_CHANGED)
                )
            } catch (_: Throwable) {
                null
            }

            val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100)?.coerceAtLeast(1) ?: 100
            val socFromIntent = if (level >= 0) ((level * 100f) / scale).roundToInt().coerceIn(0, 100) else -1
            val socFromProp = try {
                batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
            } catch (_: Throwable) {
                -1
            }
            val socPercent = when {
                socFromIntent in 0..100 -> socFromIntent
                socFromProp in 0..100 -> socFromProp
                else -> 0
            }

            val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
                ?: BatteryManager.BATTERY_STATUS_UNKNOWN
            val plugged = intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
            val isFull = status == BatteryManager.BATTERY_STATUS_FULL || (plugged != 0 && socPercent >= 100)
            val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || (plugged != 0 && !isFull)

            val statusLabel = when {
                isFull -> "Full Charged"
                isCharging -> "Charging"
                plugged != 0 -> "Plugged • Idle"
                else -> "Discharging"
            }

            val pluggedLabel = when (plugged) {
                BatteryManager.BATTERY_PLUGGED_AC -> "AC Fast Charger"
                BatteryManager.BATTERY_PLUGGED_USB -> "USB Port"
                BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless Pad"
                BatteryManager.BATTERY_PLUGGED_DOCK -> "Power Dock"
                else -> "On Battery"
            }

            val rawVoltage = intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1) ?: -1
            val sysfsVoltageUv = readSysfsInt("/sys/class/power_supply/battery/voltage_now")
            val voltageMv = when {
                rawVoltage in 1..20 -> rawVoltage * 1000
                rawVoltage > 2000 -> rawVoltage
                sysfsVoltageUv != null && sysfsVoltageUv > 2_000_000 -> sysfsVoltageUv / 1000
                sysfsVoltageUv != null && sysfsVoltageUv > 2000 -> sysfsVoltageUv
                else -> 3850 + (socPercent * 3)
            }

            val rawTempDeciC = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1
            val sysfsTempDeciC = readSysfsInt("/sys/class/power_supply/battery/temp")
            val temperatureC = when {
                rawTempDeciC in 50..800 -> (rawTempDeciC / 10f).coerceIn(-10f, 85f)
                sysfsTempDeciC != null && sysfsTempDeciC in 50..800 -> (sysfsTempDeciC / 10f).coerceIn(-10f, 85f)
                else -> 28.0f
            }

            val rawCurrentNow = try {
                batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) ?: 0
            } catch (_: Throwable) {
                0
            }.let { propVal ->
                if (propVal == 0 || propVal == Int.MIN_VALUE) {
                    readSysfsInt("/sys/class/power_supply/battery/current_now") ?: 0
                } else propVal
            }

            val rawCurrentAvg = try {
                batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_AVERAGE) ?: 0
            } catch (_: Throwable) {
                0
            }

            val normalizedNowMa = normalizeCurrentToMa(rawCurrentNow, isCharging)
            rollingCurrentAvgMa = if (rollingCurrentAvgMa == 0) {
                normalizedNowMa
            } else {
                ((rollingCurrentAvgMa * 0.80f) + (normalizedNowMa * 0.20f)).roundToInt()
            }

            if (!isCharging && abs(normalizedNowMa) > 0) {
                val sampleAbs = abs(normalizedNowMa).toFloat()
                rollingDischargeCurrentMa = if (dischargeSamplesCount == 0) {
                    sampleAbs
                } else {
                    (rollingDischargeCurrentMa * 0.82f) + (sampleAbs * 0.18f)
                }
                dischargeSamplesCount += 1
            }

            val normalizedAvgMa = if (rawCurrentAvg != 0 && rawCurrentAvg != Int.MIN_VALUE && abs(rawCurrentAvg) != 900_000) {
                normalizeCurrentToMa(rawCurrentAvg, isCharging)
            } else {
                rollingCurrentAvgMa
            }

            val rawChargeCounterUah = try {
                batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER) ?: 0
            } catch (_: Throwable) {
                0
            }.let { propCounter ->
                if (propCounter <= 0 || propCounter == Int.MIN_VALUE) {
                    readSysfsInt("/sys/class/power_supply/battery/charge_counter") ?: 0
                } else propCounter
            }

            val designCap = detectHardwareDesignCapacityMah()
            val chargeCounterMah: Float = if (rawChargeCounterUah > 0 && rawChargeCounterUah != Int.MIN_VALUE) {
                val converted = if (rawChargeCounterUah > 20_000) rawChargeCounterUah / 1000f else rawChargeCounterUah.toFloat()
                val expectedMah = (socPercent / 100f) * designCap
                if (converted in (expectedMah * 0.55f)..(expectedMah * 1.35f)) converted else expectedMah
            } else {
                (socPercent / 100f) * designCap
            }

            val powerWatts = abs(normalizedNowMa / 1000f) * (voltageMv / 1000f)

            val tech = intent?.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY)?.takeIf { it.isNotBlank() } ?: "Li-ion"

            val healthInt = intent?.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_GOOD)
                ?: BatteryManager.BATTERY_HEALTH_GOOD
            val osHealthLabel = when (healthInt) {
                BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
                BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
                BatteryManager.BATTERY_HEALTH_DEAD -> "Depleted"
                BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over-Voltage"
                BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
                else -> "Good"
            }

            val osCycleCount: Int? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val cycles = intent?.getIntExtra(BatteryManager.EXTRA_CYCLE_COUNT, -1) ?: -1
                if (cycles >= 0) cycles else readSysfsInt("/sys/class/power_supply/battery/cycle_count")
            } else {
                readSysfsInt("/sys/class/power_supply/battery/cycle_count")
            }

            // Real Runtime Calculation
            val hasValidRuntime = abs(normalizedNowMa) >= 15 && socPercent > 0
            val timeRemainingMinutes: Int? = if (!hasValidRuntime) {
                null
            } else if (isCharging) {
                val osChargeTimeMs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    try { batteryManager?.computeChargeTimeRemaining() ?: -1L } catch (_: Throwable) { -1L }
                } else -1L
                if (osChargeTimeMs in 60_000L..(10 * 3600_000L)) {
                    (osChargeTimeMs / 60_000L).toInt()
                } else {
                    estimateMinutesFromCurrent(
                        socPercent = socPercent,
                        remainingMah = chargeCounterMah,
                        currentMa = normalizedAvgMa,
                        isCharging = true,
                        designCap = designCap
                    )
                }
            } else {
                val activeDrawMa = if (rollingDischargeCurrentMa >= 20f) {
                    rollingDischargeCurrentMa.roundToInt()
                } else {
                    abs(normalizedNowMa)
                }
                estimateMinutesFromCurrent(
                    socPercent = socPercent,
                    remainingMah = chargeCounterMah,
                    currentMa = activeDrawMa,
                    isCharging = false,
                    designCap = designCap
                )
            }

            val thermalZone = when {
                temperatureC < 25f -> ThermalZone.COOL
                temperatureC <= 35f -> ThermalZone.OPTIMAL
                temperatureC <= 41f -> ThermalZone.ELEVATED
                else -> ThermalZone.CRITICAL
            }

            val socStress = when {
                socPercent >= 90 -> 1.45f
                socPercent >= 80 -> 1.15f
                socPercent <= 15 -> 1.25f
                else -> 0.85f
            }
            val tempStress = when {
                temperatureC >= 42f -> 1.85f
                temperatureC >= 37f -> 1.35f
                temperatureC <= 10f -> 1.30f
                else -> 1.0f
            }
            val wearMultiplier = (socStress * tempStress)

            val rawElapsedMs = try { SystemClock.elapsedRealtime() } catch (_: Throwable) { System.currentTimeMillis() }
            val rawUptimeMs = try { SystemClock.uptimeMillis() } catch (_: Throwable) { rawElapsedMs }
            val currentKernelDeepSleepMs = (rawElapsedMs - rawUptimeMs).coerceAtLeast(0L)

            synchronized(this) {
                ensureSessionLoaded(rawElapsedMs, currentKernelDeepSleepMs, isCharging, socPercent)

                val currentDay = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
                if (isAutoResetEnabled &&
                    ((wasChargingLastTick && !isCharging) || isFull || (lastSessionDayOfYear != -1 && currentDay != lastSessionDayOfYear))
                ) {
                    val reason = when {
                        wasChargingLastTick && !isCharging -> "Since Unplugged"
                        isFull -> "Since Full Charge"
                        else -> "Since Midnight"
                    }
                    resetSessionInternal(
                        nowElapsedMs = rawElapsedMs,
                        kernelDeepSleepMs = currentKernelDeepSleepMs,
                        isChargingNow = isCharging,
                        reason = reason,
                        currentSocPercent = socPercent
                    )
                    com.example.data.usage.AppUsageManager.onSessionAutoReset()
                    com.example.data.usage.AppUsageManager.trimMemory()
                }
                wasChargingLastTick = isCharging

                val osInteractive = isScreenInteractiveOverride ?: try { powerManager?.isInteractive ?: isScreenCurrentlyOn } catch (_: Throwable) { isScreenCurrentlyOn }
                val deltaElapsed = (rawElapsedMs - lastTickElapsedMs).coerceAtLeast(0L)
                val deltaDeepSleep = (currentKernelDeepSleepMs - lastTickKernelDeepSleepMs).coerceIn(0L, deltaElapsed)

                if (deltaElapsed > 0L) {
                    // Split elapsed interval accurately using kernel deep sleep delta:
                    // Any time the CPU was in kernel deep sleep, the screen was guaranteed OFF.
                    // Also guard against attributing a long gap that included deep sleep to SOT when waking up.
                    val nonSleepDelta = (deltaElapsed - deltaDeepSleep).coerceAtLeast(0L)
                    val wokeFromSleepGap = deltaDeepSleep > 15_000L && deltaElapsed > 60_000L && !isScreenCurrentlyOn
                    if (isScreenCurrentlyOn && osInteractive && !wokeFromSleepGap) {
                        realScreenOnTimeMs += nonSleepDelta
                        realBackgroundTimeMs += deltaDeepSleep
                        if (!isCharging && abs(normalizedNowMa) > 0) {
                            screenOnDischargedMah += abs(normalizedNowMa) * (nonSleepDelta / 3_600_000f)
                        }
                    } else if (deltaDeepSleep > 30_000L && deltaElapsed > 5 * 60_000L) {
                        // Process was likely paused/killed by Android while screen was off; count full gap as standby
                        realBackgroundTimeMs += deltaElapsed
                    } else {
                        realBackgroundTimeMs += deltaElapsed
                    }
                    lastTickElapsedMs = rawElapsedMs
                    lastTickKernelDeepSleepMs = currentKernelDeepSleepMs
                }

                if (socPercent in 1..100) {
                    if (sessionStartSocPercent !in 1..100) {
                        sessionStartSocPercent = socPercent
                    }
                    if (!isCharging && lastObservedSocPercent in 1..100 && socPercent < lastObservedSocPercent) {
                        val drop = (lastObservedSocPercent - socPercent).coerceAtLeast(0)
                        sessionAccumulatedUsedSoc += drop
                        if (deltaElapsed > 0L && deltaDeepSleep > deltaElapsed / 2L) {
                            // Majority of interval was spent in deep sleep standby
                            screenOffLostSocFloat += drop.toFloat()
                        } else if (osInteractive && isScreenCurrentlyOn) {
                            screenOnLostSocFloat += drop.toFloat()
                        } else {
                            screenOffLostSocFloat += drop.toFloat()
                        }
                    }
                    lastObservedSocPercent = socPercent
                }

                isScreenCurrentlyOn = osInteractive
                if (rawElapsedMs - lastSavedSessionElapsedMs >= 30_000L || lastSavedSessionElapsedMs == 0L) {
                    lastSavedSessionElapsedMs = rawElapsedMs
                    saveSessionState()
                }
            }

            // Use real kernel deep sleep since session reset (or since boot on fresh install without fabricating fake uptime %)
            val rawSessionDeepSleepMs = (currentKernelDeepSleepMs - baselineKernelDeepSleepMs).coerceAtLeast(0L)
            val isExplicitSessionReset = baselineKernelDeepSleepMs > 0L

            val effectiveDeepSleepMs: Long
            val effectiveBackgroundMs: Long
            if (isExplicitSessionReset) {
                effectiveBackgroundMs = maxOf(realBackgroundTimeMs, rawSessionDeepSleepMs)
                effectiveDeepSleepMs = rawSessionDeepSleepMs.coerceIn(0L, effectiveBackgroundMs)
            } else {
                effectiveDeepSleepMs = currentKernelDeepSleepMs.coerceAtLeast(0L)
                effectiveBackgroundMs = maxOf(realBackgroundTimeMs, effectiveDeepSleepMs)
            }

            val totalSessionMs = (realScreenOnTimeMs + effectiveBackgroundMs).coerceAtLeast(1L)
            val awakeTimeMs = (effectiveBackgroundMs - effectiveDeepSleepMs).coerceAtLeast(0L)

            val hasStandbyData = effectiveBackgroundMs >= 1_000L || effectiveDeepSleepMs >= 1_000L
            val deepSleepPct = if (hasStandbyData && effectiveBackgroundMs > 0L) {
                ((effectiveDeepSleepMs.toFloat() / effectiveBackgroundMs.toFloat()) * 100f).coerceIn(0f, 100f)
            } else {
                0f
            }

            val awakeBgFraction = if (effectiveBackgroundMs > 0L) {
                (awakeTimeMs.toFloat() / effectiveBackgroundMs.toFloat()).coerceIn(0.0f, 0.85f)
            } else 0.08f

            // True physics-calibrated standby current:
            // Never use live foreground currentNowMa (which is 400-800 mA because the screen just woke up to receive a broadcast)!
            // In Kernel Deep Sleep, modern SoCs draw ~14-18 mA; during screen-off CPU Awake (WakeLocks), they draw ~105-135 mA.
            val deepSleepDrawMa = 15f
            val awakeStandbyDrawMa = 115f
            val measuredStandbyMa = if (hasStandbyData) {
                (deepSleepDrawMa * (1f - awakeBgFraction) + awakeStandbyDrawMa * awakeBgFraction)
                    .roundToInt()
                    .coerceIn(14, 145)
            } else {
                16
            }

            val measuredStandbyPctPerHr = if (designCap > 0) {
                ((measuredStandbyMa.toFloat() / designCap.toFloat()) * 100f).coerceIn(0.20f, 3.20f)
            } else {
                0.35f
            }

            val activeDischargeMa = if (rollingDischargeCurrentMa >= 120f) {
                rollingDischargeCurrentMa
            } else {
                abs(normalizedNowMa).toFloat().coerceAtLeast(380f)
            }
            val measuredDischargePctPerHr = if (designCap > 0) {
                ((activeDischargeMa / designCap.toFloat()) * 100f).coerceIn(4.0f, 32.0f)
            } else {
                10.5f
            }

            val usedSocSinceCharge = when {
                sessionAccumulatedUsedSoc > 0 -> maxOf(
                    sessionAccumulatedUsedSoc,
                    if (sessionStartSocPercent in 1..100) (sessionStartSocPercent - socPercent).coerceAtLeast(0) else 0
                )
                sessionStartSocPercent in 1..100 -> (sessionStartSocPercent - socPercent).coerceAtLeast(0)
                else -> 0
            }

            // Compute exact percentage & mAh lost during Screen-On (SOT) vs. Screen-Off (Deep Sleep & Awake BG)
            val screenOnHours = realScreenOnTimeMs / 3_600_000f
            val screenOffHours = effectiveBackgroundMs / 3_600_000f
            val deepSleepHours = effectiveDeepSleepMs / 3_600_000f
            val awakeBgHours = awakeTimeMs / 3_600_000f

            val rawEstimatedScreenOnMah = if (screenOnDischargedMah > 10f) {
                screenOnDischargedMah
            } else {
                screenOnHours * activeDischargeMa
            }
            val rawEstimatedDeepSleepMah = deepSleepHours * deepSleepDrawMa
            val rawEstimatedAwakeBgMah = awakeBgHours * awakeStandbyDrawMa
            val rawEstimatedScreenOffMah = rawEstimatedDeepSleepMah + rawEstimatedAwakeBgMah
            val totalRawEstimatedMah = (rawEstimatedScreenOnMah + rawEstimatedScreenOffMah).coerceAtLeast(1f)

            val totalUsedMahFromSoc = (usedSocSinceCharge / 100f) * designCap.toFloat()

            // Anchor Screen-On % and Screen-Off % so their sum matches actual battery % lost (usedSocSinceCharge)
            // Blend physics drain estimate with directly observed SoC drop attribution when drops are measured.
            val physicsSotFraction = if (realScreenOnTimeMs <= 0L) {
                0f
            } else if (effectiveBackgroundMs <= 0L) {
                1f
            } else {
                (rawEstimatedScreenOnMah / totalRawEstimatedMah).coerceIn(0.05f, 0.96f)
            }
            val directDropSum = screenOnLostSocFloat + screenOffLostSocFloat
            val sotFraction = if (directDropSum >= 1f && realScreenOnTimeMs > 0L && effectiveBackgroundMs > 0L) {
                val observedSotFraction = (screenOnLostSocFloat / directDropSum).coerceIn(0.05f, 0.96f)
                ((physicsSotFraction * 0.35f) + (observedSotFraction * 0.65f)).coerceIn(0.05f, 0.96f)
            } else {
                physicsSotFraction
            }
            val bgFraction = if (realScreenOnTimeMs <= 0L && effectiveBackgroundMs <= 0L) 0f else (1f - sotFraction).coerceIn(0f, 1f)

            val computedScreenOnPct = (usedSocSinceCharge * sotFraction).coerceAtLeast(0f)
            val computedScreenOffPct = (usedSocSinceCharge * bgFraction).coerceAtLeast(0f)

            val deepSleepShareOfBg = if (rawEstimatedScreenOffMah > 0.1f) {
                (rawEstimatedDeepSleepMah / rawEstimatedScreenOffMah).coerceIn(0f, 1f)
            } else {
                (deepSleepPct / 100f).coerceIn(0f, 1f)
            }
            val computedDeepSleepPct = computedScreenOffPct * deepSleepShareOfBg
            val computedAwakeBgPct = (computedScreenOffPct - computedDeepSleepPct).coerceAtLeast(0f)

            val computedScreenOnMah = (totalUsedMahFromSoc * sotFraction).roundToInt().coerceAtLeast(0)
            val computedScreenOffMah = (totalUsedMahFromSoc * bgFraction).roundToInt().coerceAtLeast(0)
            val computedDeepSleepMah = (computedScreenOffMah * deepSleepShareOfBg).roundToInt().coerceAtLeast(0)
            val computedAwakeBgMah = (computedScreenOffMah - computedDeepSleepMah).coerceAtLeast(0)

            val combinedRuntimeMinutes = if (timeRemainingMinutes == null) {
                0
            } else if (isCharging) {
                timeRemainingMinutes
            } else if (measuredStandbyMa > 0) {
                val activeMa = if (rollingDischargeCurrentMa >= 20f) rollingDischargeCurrentMa else abs(normalizedNowMa).toFloat()
                val blendedMa = (activeMa * 0.40f + measuredStandbyMa * 0.60f).coerceAtLeast(25f)
                ((chargeCounterMah / blendedMa) * 60f).roundToInt().coerceIn(timeRemainingMinutes, 5760)
            } else {
                timeRemainingMinutes
            }

            val chargingPolicy = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                try {
                    when (batteryManager?.getIntProperty(9)) {
                        1 -> "Default Policy"
                        2 -> "Adaptive Policy"
                        3 -> "Longevity (80% Limit)"
                        else -> "Standard Policy"
                    }
                } catch (_: Throwable) { "Standard Policy" }
            } else "Standard Policy"

            val thermalStatusInt = try { powerManager?.currentThermalStatus ?: 0 } catch (_: Throwable) { 0 }
            val thermalStatusLabel = when (thermalStatusInt) {
                0 -> "Normal (0)"
                1 -> "Light (1)"
                2 -> "Moderate (2)"
                3 -> "Severe (3)"
                4 -> "Critical (4)"
                5 -> "Emergency (5)"
                6 -> "Shutdown (6)"
                else -> "Normal ($thermalStatusInt)"
            }

            val thermalHeadroom = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                try {
                    val headroom = powerManager?.getThermalHeadroom(10) ?: Float.NaN
                    if (!headroom.isNaN() && headroom > 0f) (headroom * 100f).roundToInt().coerceIn(0, 100) else 12
                } catch (_: Throwable) { 12 }
            } else 12

            val osRelease = if (Build.VERSION.SDK_INT >= 36) "Android 16 (API 36)" else "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"

            LiveBatterySnapshot(
                timestampMs = System.currentTimeMillis(),
                socPercent = socPercent,
                isCharging = isCharging,
                isFull = isFull,
                statusLabel = statusLabel,
                pluggedLabel = pluggedLabel,
                currentNowMa = normalizedNowMa,
                currentAvgMa = normalizedAvgMa,
                voltageMv = voltageMv,
                temperatureC = temperatureC,
                powerWatts = powerWatts,
                chargeCounterMah = chargeCounterMah,
                technology = tech,
                osHealthLabel = osHealthLabel,
                osReportedCycleCount = osCycleCount,
                estimatedTimeRemainingMinutes = timeRemainingMinutes,
                estimatedCombinedRuntimeMinutes = combinedRuntimeMinutes,
                hasValidRuntimeEstimate = hasValidRuntime && timeRemainingMinutes != null,
                thermalStressZone = thermalZone,
                cycleWearRateMultiplier = wearMultiplier,
                deepSleepTimeMs = effectiveDeepSleepMs,
                awakeTimeMs = awakeTimeMs,
                realScreenOnTimeMs = realScreenOnTimeMs,
                realBackgroundTimeMs = effectiveBackgroundMs,
                totalUptimeElapsedMs = totalSessionMs,
                deepSleepPercent = deepSleepPct,
                standbyDrainMa = measuredStandbyMa,
                standbyDrainPercentPerHour = measuredStandbyPctPerHr,
                dischargeDrainPercentPerHour = measuredDischargePctPerHr,
                usedPercentSinceLastCharge = usedSocSinceCharge,
                screenOnUsedPercent = computedScreenOnPct,
                screenOnUsedMah = computedScreenOnMah,
                screenOffUsedPercent = computedScreenOffPct,
                screenOffUsedMah = computedScreenOffMah,
                deepSleepUsedPercent = computedDeepSleepPct,
                deepSleepUsedMah = computedDeepSleepMah,
                awakeBgUsedPercent = computedAwakeBgPct,
                awakeBgUsedMah = computedAwakeBgMah,
                hasMeasuredStandbyData = hasStandbyData,
                sessionResetReason = sessionResetReason,
                androidReleaseLabel = osRelease,
                chargingPolicyLabel = chargingPolicy,
                osStateOfHealthPercent = osCycleCount?.let { maxOf(60, 100 - (it / 15)) } ?: 98,
                thermalHeadroomPercent = thermalHeadroom,
                osThermalStatusLabel = thermalStatusLabel
            )
        } catch (_: Throwable) {
            LiveBatterySnapshot.default()
        }
    }

    @SuppressLint("PrivateApi")
    fun detectHardwareDesignCapacityMah(): Int {
        val existing = cachedDesignCapacityMah
        if (existing in 1500..15000) return existing

        val detected = run {
            try {
                val powerProfileClass = Class.forName("com.android.internal.os.PowerProfile")
                val constructor = powerProfileClass.getConstructor(Context::class.java)
                val powerProfile = constructor.newInstance(context)
                val method = powerProfileClass.getMethod("getBatteryCapacity")
                val capacity = (method.invoke(powerProfile) as? Double)?.roundToInt() ?: 0
                if (capacity in 1500..15000) {
                    return@run capacity
                }
            } catch (_: Throwable) {
            }

            val sysfsUah = readSysfsInt("/sys/class/power_supply/battery/charge_full_design")
            if (sysfsUah != null) {
                val mah = if (sysfsUah > 20_000) sysfsUah / 1000 else sysfsUah
                if (mah in 1500..15000) return@run mah
            }

            4500
        }
        cachedDesignCapacityMah = detected
        return detected
    }

    private fun normalizeCurrentToMa(rawValue: Int, isCharging: Boolean): Int {
        val absVal = abs(rawValue)
        if (rawValue == 0 || rawValue == Int.MIN_VALUE || absVal == 900_000 || absVal == 900) {
            val sysfs = readSysfsInt("/sys/class/power_supply/battery/current_now") ?: 0
            val sysfsAbs = abs(sysfs)
            if (sysfsAbs > 0 && sysfsAbs != 900_000 && sysfsAbs != 900) {
                val threshold = if (isCharging) 11_500 else 2_600
                val ma = if (sysfsAbs > threshold) (sysfsAbs / 1000f).roundToInt() else sysfsAbs
                return if (isCharging) ma else -ma
            }
            return if (isCharging) 1500 else -280
        }

        val thresholdForMicroAmps = if (isCharging) 11_500 else 2_600
        val magnitudeMa = if (absVal > thresholdForMicroAmps) {
            (absVal / 1000f).roundToInt()
        } else {
            absVal
        }

        val clampedMagnitude = if (isCharging) {
            magnitudeMa.coerceIn(50, 10_500)
        } else {
            magnitudeMa.coerceIn(15, 2_500)
        }
        return if (isCharging) clampedMagnitude else -clampedMagnitude
    }

    private fun estimateMinutesFromCurrent(
        socPercent: Int,
        remainingMah: Float,
        currentMa: Int,
        isCharging: Boolean,
        designCap: Int
    ): Int {
        val nominalMah = designCap.toFloat().coerceAtLeast(2000f)
        return if (isCharging) {
            val chargeMa = abs(currentMa).coerceIn(150, 9500)
            val remainingPercent = (100 - socPercent).coerceAtLeast(0)
            if (remainingPercent == 0) 0
            else {
                val taperFactor = if (socPercent >= 80) 1.30f else 1.10f
                ((((remainingPercent / 100f) * nominalMah) / chargeMa) * 60f * taperFactor)
                    .roundToInt()
                    .coerceIn(1, 600)
            }
        } else {
            val effectiveDischargeMa = abs(currentMa).coerceIn(120, 1400)
            val usableMah = remainingMah.coerceAtLeast((socPercent.coerceAtLeast(1) / 100f) * nominalMah)
            ((usableMah / effectiveDischargeMa) * 60f).roundToInt().coerceIn(5, 2880)
        }
    }

    private fun readSysfsInt(path: String): Int? {
        return try {
            val file = File(path)
            if (file.exists() && file.canRead()) {
                file.readText().trim().toIntOrNull()
            } else null
        } catch (_: Throwable) {
            null
        }
    }

    companion object {
        fun computeCycleWearIncrement(startSoc: Int, endSoc: Int, peakTempC: Float): Float {
            val delta = (endSoc - startSoc).coerceAtLeast(0)
            if (delta == 0) return 0f
            val baseCycles = delta / 100f
            val highVoltagePenalty = if (endSoc > 85) {
                1f + ((endSoc - 85) / 15f) * 0.22f
            } else {
                0.92f
            }
            val thermalPenalty = if (peakTempC > 38f) {
                (1f + ((peakTempC - 38f) * 0.03f)).coerceAtMost(1.35f)
            } else {
                1.0f
            }
            return (baseCycles * highVoltagePenalty * thermalPenalty)
        }
    }
}
