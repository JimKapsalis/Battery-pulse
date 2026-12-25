package com.example.data.repository

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.glance.appwidget.updateAll
import com.example.data.local.BatteryDao
import com.example.data.local.BatteryDatabase
import com.example.data.local.ChargeSessionEntity
import com.example.data.local.ThermalSampleEntity
import com.example.data.telemetry.HardwareBatteryReader
import com.example.data.telemetry.LiveBatterySnapshot
import com.example.data.telemetry.ThermalZone
import com.example.data.usage.AppUsageManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

private val Context.batteryDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "battery_pulse_prefs"
)

enum class TelemetryBenchMode(
    val label: String,
    val isCharging: Boolean,
    val baseCurrentMa: Int,
    val baseVoltageMv: Int,
    val targetTempC: Float,
    val pluggedLabel: String
) {
    LIVE_HARDWARE("Hardware Sensor", false, 0, 0, 0f, "Hardware"),
    SUPER_CHARGE_65W("65W GaN Turbo", true, 4850, 4320, 37.8f, "AC 65W GaN Turbo"),
    FAST_PD_27W("27W USB-PD Fast", true, 2650, 4180, 33.4f, "USB-PD Fast Charger"),
    WIRELESS_15W("15W Qi Magnetic", true, 1480, 4090, 39.2f, "Wireless Qi Pad"),
    HEAVY_DISCHARGE("Heavy Load Drain", false, -1420, 3760, 41.6f, "On Battery (High Load)")
}

sealed interface BatteryHealthCalculationState {
    data class Calculating(
        val designCapacityMah: Int,
        val activeSessionStartSoc: Int?,
        val activeSessionCurrentSoc: Int?,
        val activeSessionDeltaSoc: Int,
        val activeSessionChargedMah: Float,
        val minRequiredDeltaSoc: Int = MIN_CALIBRATION_DELTA_SOC
    ) : BatteryHealthCalculationState

    data class Calibrated(
        val healthPercent: Float,
        val estimatedCapacityMah: Int,
        val designCapacityMah: Int,
        val latestSessionHealthPercent: Float,
        val latestSessionCapacityMah: Int,
        val calibratedSessionsCount: Int,
        val healthConditionLabel: String,
        val activeSessionDeltaSoc: Int?,
        val activeSessionChargedMah: Float?
    ) : BatteryHealthCalculationState

    companion object {
        const val MIN_CALIBRATION_DELTA_SOC = 15
    }
}

data class UserBatterySettings(
    val designCapacityMah: Int,
    val thermalAlertThresholdC: Float,
    val chargeLimitAlertPercent: Int,
    val isBackgroundServiceEnabled: Boolean,
    val hasCompletedFirstLaunchCalibration: Boolean = false,
    val selectedThemeId: String = "volt_emerald",
    val refreshIntervalSeconds: Int = 3,
    val isNotificationsEnabled: Boolean = true,
    val isBackgroundAutoResetEnabled: Boolean = true
)

class BatteryRepository private constructor(
    private val appContext: Context,
    private val dao: BatteryDao,
    private val hardwareReader: HardwareBatteryReader
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var autoDetectedDesignMah: Int = 4500

    private val _benchMode = MutableStateFlow(TelemetryBenchMode.LIVE_HARDWARE)
    val benchMode: StateFlow<TelemetryBenchMode> = _benchMode.asStateFlow()

    private var benchSimulatedSoc: Float = 42f
    private var benchCurrentTempC: Float = 29.5f

    private val _liveSnapshot = MutableStateFlow(LiveBatterySnapshot.default())
    val liveSnapshot: StateFlow<LiveBatterySnapshot> = _liveSnapshot.asStateFlow()

    private val _isBackgroundServiceRunning = MutableStateFlow(false)
    val isBackgroundServiceRunning: StateFlow<Boolean> = _isBackgroundServiceRunning.asStateFlow()

    private val _isAppInForeground = MutableStateFlow(false)
    val isAppInForeground: StateFlow<Boolean> = _isAppInForeground.asStateFlow()

    @Volatile
    var cachedUserSettings: UserBatterySettings = UserBatterySettings(
        designCapacityMah = 4500,
        thermalAlertThresholdC = 40.0f,
        chargeLimitAlertPercent = 85,
        isBackgroundServiceEnabled = true,
        hasCompletedFirstLaunchCalibration = false,
        selectedThemeId = "volt_emerald",
        refreshIntervalSeconds = 3,
        isNotificationsEnabled = true,
        isBackgroundAutoResetEnabled = true
    )
        private set

    private var lastSampleTimestampMs: Long = 0L
    private var lastPruneTimestampMs: Long = 0L
    private var lastAppUsageSampleMs: Long = 0L
    private var lastScreenEventSyncMs: Long = 0L
    private var lastChargeTickTimestampMs: Long = 0L
    private var lastChargeDbUpdateMs: Long = 0L
    private var lastChargeRecordedSoc: Int = -1
    private var lastKnownChargeCounterMah: Float? = null
    @Volatile
    private var hasActiveChargeSessionInMemory: Boolean = false
    @Volatile
    private var initializedChargeSessionCheck: Boolean = false

    val completedChargeSessions: Flow<List<ChargeSessionEntity>> =
        dao.getCompletedChargeSessions().catch { emit(emptyList()) }

    val validCalibrationSessions: Flow<List<ChargeSessionEntity>> =
        dao.getValidCalibrationSessions().catch { emit(emptyList()) }

    val activeChargeSession: Flow<ChargeSessionEntity?> =
        dao.getActiveChargeSessionFlow().catch { emit(null) }

    val recentThermalSamples: Flow<List<ThermalSampleEntity>> =
        dao.getRecentThermalSamples(60).catch { emit(emptyList()) }

    private val fastBootPrefs = appContext.getSharedPreferences(
        "battery_pulse_fast_boot_prefs",
        Context.MODE_PRIVATE
    )

    fun getInitialUserSettingsSync(): UserBatterySettings {
        val doneSync = fastBootPrefs.getBoolean("first_launch_calibrating_v3_done", false)
        val themeSync = fastBootPrefs.getString("selected_theme_id", "volt_emerald") ?: "volt_emerald"
        val capSync = fastBootPrefs.getInt("design_capacity_mah", autoDetectedDesignMah)
        val thermalSync = fastBootPrefs.getFloat("thermal_alert_c", 40.0f).coerceIn(33f, 50f)
        val chargeLimitSync = fastBootPrefs.getInt("charge_limit_percent", 85).coerceIn(60, 100)
        val refreshSync = fastBootPrefs.getInt("refresh_interval_seconds", 3).let {
            if (it in listOf(1, 3, 5, 10)) it else 3
        }
        val bgSync = fastBootPrefs.getBoolean("bg_service_enabled", true)
        val notifSync = fastBootPrefs.getBoolean("notifications_enabled", true)
        val autoResetSync = fastBootPrefs.getBoolean("bg_auto_reset_enabled", true)
        hardwareReader.setAutoResetEnabled(autoResetSync)
        return UserBatterySettings(
            designCapacityMah = capSync,
            thermalAlertThresholdC = thermalSync,
            chargeLimitAlertPercent = chargeLimitSync,
            isBackgroundServiceEnabled = bgSync,
            hasCompletedFirstLaunchCalibration = doneSync,
            selectedThemeId = themeSync,
            refreshIntervalSeconds = refreshSync,
            isNotificationsEnabled = notifSync,
            isBackgroundAutoResetEnabled = autoResetSync
        ).also { cachedUserSettings = it }
    }

    val userSettings: Flow<UserBatterySettings> = appContext.batteryDataStore.data
        .catch { emit(emptyPreferences()) }
        .map { prefs ->
            val firstLaunchDone = (prefs[KEY_FIRST_LAUNCH_DONE] ?: false) ||
                fastBootPrefs.getBoolean("first_launch_calibrating_v3_done", false)
            val themeId = prefs[KEY_SELECTED_THEME_ID]
                ?: fastBootPrefs.getString("selected_theme_id", "volt_emerald")
                ?: "volt_emerald"
            val designMah = prefs[KEY_DESIGN_CAPACITY_MAH]
                ?: fastBootPrefs.getInt("design_capacity_mah", autoDetectedDesignMah)
            val thermalAlertC = (prefs[KEY_THERMAL_ALERT_C]
                ?: fastBootPrefs.getFloat("thermal_alert_c", 40.0f)).coerceIn(33f, 50f)
            val chargeLimitPct = (prefs[KEY_CHARGE_LIMIT_PERCENT]
                ?: fastBootPrefs.getInt("charge_limit_percent", 85)).coerceIn(60, 100)
            val refreshSec = (prefs[KEY_REFRESH_INTERVAL_SECONDS]
                ?: fastBootPrefs.getInt("refresh_interval_seconds", 3)).let {
                if (it in listOf(1, 3, 5, 10)) it else 3
            }
            val bgEnabled = prefs[KEY_BG_SERVICE_ENABLED]
                ?: fastBootPrefs.getBoolean("bg_service_enabled", true)
            val notifEnabled = prefs[KEY_NOTIFICATIONS_ENABLED]
                ?: fastBootPrefs.getBoolean("notifications_enabled", true)
            val autoResetEnabled = prefs[KEY_BG_AUTO_RESET_ENABLED]
                ?: fastBootPrefs.getBoolean("bg_auto_reset_enabled", true)
            hardwareReader.setAutoResetEnabled(autoResetEnabled)

            if (firstLaunchDone && !fastBootPrefs.getBoolean("first_launch_calibrating_v3_done", false)) {
                fastBootPrefs.edit().putBoolean("first_launch_calibrating_v3_done", true).apply()
            }

            UserBatterySettings(
                designCapacityMah = designMah,
                thermalAlertThresholdC = thermalAlertC,
                chargeLimitAlertPercent = chargeLimitPct,
                isBackgroundServiceEnabled = bgEnabled,
                hasCompletedFirstLaunchCalibration = firstLaunchDone,
                selectedThemeId = themeId,
                refreshIntervalSeconds = refreshSec,
                isNotificationsEnabled = notifEnabled,
                isBackgroundAutoResetEnabled = autoResetEnabled
            ).also { latest ->
                cachedUserSettings = latest
            }
        }

    val batteryHealthState: StateFlow<BatteryHealthCalculationState> = combine(
        validCalibrationSessions,
        activeChargeSession,
        userSettings
    ) { validSessions, activeSession, settings ->
        val designMah = settings.designCapacityMah.coerceAtLeast(1000)

        if (validSessions.isEmpty()) {
            BatteryHealthCalculationState.Calculating(
                designCapacityMah = designMah,
                activeSessionStartSoc = activeSession?.startSoc,
                activeSessionCurrentSoc = activeSession?.endSoc,
                activeSessionDeltaSoc = activeSession?.deltaSoc ?: 0,
                activeSessionChargedMah = activeSession?.chargedMah ?: 0f,
                minRequiredDeltaSoc = BatteryHealthCalculationState.MIN_CALIBRATION_DELTA_SOC
            )
        } else {
            val recentSlice = validSessions.take(15)
            var weightedCapacitySum = 0f
            var weightTotal = 0f

            recentSlice.forEachIndexed { index, session ->
                val estCap = session.estimatedFullCapacityMah ?: return@forEachIndexed
                val recencyWeight = 1.0f / (1f + index * 0.12f)
                val depthWeight = (session.deltaSoc.coerceIn(15, 100) / 50f)
                val w = recencyWeight * depthWeight
                weightedCapacitySum += estCap * w
                weightTotal += w
            }

            val avgEstimatedCapacityMah = if (weightTotal > 0f) {
                (weightedCapacitySum / weightTotal).roundToInt()
            } else {
                (recentSlice.first().estimatedFullCapacityMah ?: designMah.toFloat()).roundToInt()
            }

            val healthPct = ((avgEstimatedCapacityMah.toFloat() / designMah.toFloat()) * 100f)
                .coerceIn(40f, 108f)

            val latestSession = recentSlice.first()
            val latestEstMah = (latestSession.estimatedFullCapacityMah ?: avgEstimatedCapacityMah.toFloat()).roundToInt()
            val latestHealthPct = ((latestEstMah.toFloat() / designMah.toFloat()) * 100f).coerceIn(40f, 108f)

            val label = when {
                healthPct >= 92f -> "Peak Factory Condition"
                healthPct >= 85f -> "Healthy Cell Integrity"
                healthPct >= 78f -> "Moderate Cycle Aging"
                else -> "Service / Cell Wear"
            }

            BatteryHealthCalculationState.Calibrated(
                healthPercent = healthPct,
                estimatedCapacityMah = avgEstimatedCapacityMah,
                designCapacityMah = designMah,
                latestSessionHealthPercent = latestHealthPct,
                latestSessionCapacityMah = latestEstMah,
                calibratedSessionsCount = validSessions.size,
                healthConditionLabel = label,
                activeSessionDeltaSoc = activeSession?.deltaSoc,
                activeSessionChargedMah = activeSession?.chargedMah
            )
        }
    }.stateIn(
        scope = scope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = BatteryHealthCalculationState.Calculating(
            designCapacityMah = 4500,
            activeSessionStartSoc = null,
            activeSessionCurrentSoc = null,
            activeSessionDeltaSoc = 0,
            activeSessionChargedMah = 0f
        )
    )

    init {
        cachedUserSettings = getInitialUserSettingsSync()
        scope.launch {
            try {
                autoDetectedDesignMah = hardwareReader.detectHardwareDesignCapacityMah()
                cachedUserSettings = getInitialUserSettingsSync()
                val initial = hardwareReader.readSnapshot()
                benchSimulatedSoc = initial.socPercent.toFloat()
                benchCurrentTempC = initial.temperatureC
                _liveSnapshot.value = initial

                recordThermalSampleIfNeeded(initial, force = true)
                updateChargeSessionState(initial)
            } catch (_: Throwable) {
            }
        }
    }

    fun onScreenStateChanged(isScreenOn: Boolean) {
        hardwareReader.onScreenStateChanged(isScreenOn)
        refreshLiveTelemetry(isScreenInteractive = isScreenOn)
    }

    fun setBenchMode(mode: TelemetryBenchMode) {
        val prev = _benchMode.value
        _benchMode.value = mode
        if (prev == TelemetryBenchMode.LIVE_HARDWARE && mode != TelemetryBenchMode.LIVE_HARDWARE) {
            val hw = _liveSnapshot.value
            benchSimulatedSoc = hw.socPercent.coerceIn(15, 82).toFloat()
            benchCurrentTempC = hw.temperatureC
        }
        refreshLiveTelemetry()
    }

    fun setBackgroundServiceRunning(running: Boolean) {
        _isBackgroundServiceRunning.value = running
    }

    fun setAppInForeground(inForeground: Boolean) {
        _isAppInForeground.value = inForeground
        if (!inForeground) {
            AppUsageManager.trimMemory()
        }
    }

    fun refreshLiveTelemetry(
        overrideIntent: Intent? = null,
        isScreenInteractive: Boolean = true
    ): LiveBatterySnapshot {
        val hwSnapshot = hardwareReader.readSnapshot(overrideIntent, isScreenInteractiveOverride = isScreenInteractive)
        val mode = _benchMode.value
        val snapshot = if (mode == TelemetryBenchMode.LIVE_HARDWARE) {
            hwSnapshot
        } else {
            applyBenchModeOverlay(hwSnapshot, mode)
        }
        _liveSnapshot.value = snapshot
        val now = snapshot.timestampMs
        val inForeground = _isAppInForeground.value
        val forceBench = mode != TelemetryBenchMode.LIVE_HARDWARE
        val thermalIntervalMs = if (inForeground) 15_000L else 300_000L
        val needThermalSample = forceBench || (now - lastSampleTimestampMs >= thermalIntervalMs)
        val needAppUsageSample = inForeground && isScreenInteractive && (now - lastAppUsageSampleMs >= 10_000L)
        val needScreenEventSync = inForeground && isScreenInteractive && (now - lastScreenEventSyncMs >= 15_000L)
        val needChargeCheck = !initializedChargeSessionCheck ||
            snapshot.isCharging ||
            hasActiveChargeSessionInMemory

        if (needThermalSample || needAppUsageSample || needScreenEventSync || needChargeCheck) {
            scope.launch {
                try {
                    if (needScreenEventSync) {
                        lastScreenEventSyncMs = now
                        val startWall = hardwareReader.getSessionStartWallMs()
                        val durations = AppUsageManager.querySessionScreenDurations(appContext, startWall, now)
                        if (durations != null) {
                            hardwareReader.syncFromOsScreenEvents(
                                windowStartWallMs = startWall,
                                osScreenOnMs = durations.first,
                                osScreenOffMs = durations.second
                            )
                            val updatedHw = hardwareReader.readSnapshot(isScreenInteractiveOverride = isScreenInteractive)
                            _liveSnapshot.value = if (_benchMode.value == TelemetryBenchMode.LIVE_HARDWARE) {
                                updatedHw
                            } else {
                                applyBenchModeOverlay(updatedHw, _benchMode.value)
                            }
                        }
                    }
                    if (needAppUsageSample) {
                        lastAppUsageSampleMs = now
                        AppUsageManager.recordLiveHardwareSample(appContext, snapshot)
                    }
                    if (needThermalSample) {
                        recordThermalSampleIfNeeded(
                            snapshot = snapshot,
                            force = forceBench,
                            isScreenInteractive = isScreenInteractive
                        )
                    }
                    if (needChargeCheck) {
                        updateChargeSessionState(snapshot)
                    }
                } catch (_: Throwable) {
                }
            }
        }
        return snapshot
    }

    private fun applyBenchModeOverlay(
        base: LiveBatterySnapshot,
        mode: TelemetryBenchMode
    ): LiveBatterySnapshot {
        val jitterMa = Random.nextInt(-45, 48)
        val currentNow = mode.baseCurrentMa + jitterMa
        val currentAvg = mode.baseCurrentMa + (jitterMa / 2)
        val voltageMv = mode.baseVoltageMv + Random.nextInt(-18, 19)

        benchCurrentTempC += (mode.targetTempC - benchCurrentTempC) * 0.28f +
            (Random.nextFloat() - 0.5f) * 0.25f

        if (mode.isCharging) {
            benchSimulatedSoc = (benchSimulatedSoc + 1.4f).coerceAtMost(100f)
        } else {
            benchSimulatedSoc = (benchSimulatedSoc - 0.5f).coerceAtLeast(5f)
        }

        val socInt = benchSimulatedSoc.roundToInt().coerceIn(1, 100)
        val watts = abs(currentNow / 1000f) * (voltageMv / 1000f)
        val zone = when {
            benchCurrentTempC < 25f -> ThermalZone.COOL
            benchCurrentTempC <= 35f -> ThermalZone.OPTIMAL
            benchCurrentTempC <= 41f -> ThermalZone.ELEVATED
            else -> ThermalZone.CRITICAL
        }

        val socStress = when {
            socInt >= 90 -> 1.45f
            socInt >= 80 -> 1.15f
            socInt <= 15 -> 1.25f
            else -> 0.85f
        }
        val tempStress = when {
            benchCurrentTempC >= 42f -> 1.85f
            benchCurrentTempC >= 37f -> 1.35f
            else -> 1.0f
        }

        val remMins = if (mode.isCharging) {
            (((100 - socInt) / 100f * 4500f) / abs(currentNow).coerceAtLeast(100) * 60f)
                .roundToInt().coerceAtLeast(1)
        } else {
            ((socInt / 100f * 4500f) / abs(currentNow).coerceAtLeast(100) * 60f)
                .roundToInt().coerceAtLeast(5)
        }

        return base.copy(
            timestampMs = System.currentTimeMillis(),
            socPercent = socInt,
            isCharging = mode.isCharging,
            isFull = mode.isCharging && socInt >= 100,
            statusLabel = if (mode.isCharging) "Charging (${mode.label})" else "Discharging (${mode.label})",
            pluggedLabel = mode.pluggedLabel,
            currentNowMa = currentNow,
            currentAvgMa = currentAvg,
            voltageMv = voltageMv,
            temperatureC = benchCurrentTempC,
            powerWatts = watts,
            estimatedTimeRemainingMinutes = remMins,
            thermalStressZone = zone,
            cycleWearRateMultiplier = socStress * tempStress
        )
    }

    private suspend fun recordThermalSampleIfNeeded(
        snapshot: LiveBatterySnapshot,
        force: Boolean,
        isScreenInteractive: Boolean = true
    ) {
        val now = snapshot.timestampMs
        val inForeground = _isAppInForeground.value
        val minIntervalMs = if (inForeground && isScreenInteractive) 15_000L else 300_000L
        if (force || now - lastSampleTimestampMs >= minIntervalMs) {
            lastSampleTimestampMs = now
            dao.insertThermalSample(
                ThermalSampleEntity(
                    timestampMs = now,
                    tempC = snapshot.temperatureC,
                    currentMa = snapshot.currentNowMa,
                    voltageMv = snapshot.voltageMv,
                    socPercent = snapshot.socPercent,
                    isCharging = snapshot.isCharging,
                    powerWatts = snapshot.powerWatts
                )
            )
            if (now - lastPruneTimestampMs >= 3_600_000L || lastPruneTimestampMs == 0L) {
                lastPruneTimestampMs = now
                dao.pruneOldThermalSamples(now - 24 * 3600 * 1000L)
            }
        }
    }

    private suspend fun updateChargeSessionState(snapshot: LiveBatterySnapshot) {
        val now = snapshot.timestampMs
        val isBench = _benchMode.value != TelemetryBenchMode.LIVE_HARDWARE

        // Fast-path skip when discharging and no active session exists
        if (!snapshot.isCharging && initializedChargeSessionCheck && !hasActiveChargeSessionInMemory) {
            return
        }
        // Throttle live charging DB updates to once every 15s unless SoC changed or in bench simulation
        if (snapshot.isCharging &&
            initializedChargeSessionCheck &&
            hasActiveChargeSessionInMemory &&
            !isBench &&
            snapshot.socPercent == lastChargeRecordedSoc &&
            (now - lastChargeDbUpdateMs) < 15_000L
        ) {
            return
        }

        val active = dao.getActiveChargeSessionOnce()
        initializedChargeSessionCheck = true
        hasActiveChargeSessionInMemory = active != null

        if (snapshot.isCharging) {
            lastChargeDbUpdateMs = now
            lastChargeRecordedSoc = snapshot.socPercent
            if (active == null) {
                lastChargeTickTimestampMs = now
                lastKnownChargeCounterMah = snapshot.chargeCounterMah
                val newSession = ChargeSessionEntity(
                    startTimeMs = now,
                    endTimeMs = now,
                    startSoc = snapshot.socPercent,
                    endSoc = snapshot.socPercent,
                    deltaSoc = 0,
                    chargedMah = 0f,
                    estimatedFullCapacityMah = null,
                    calculatedHealthPercent = null,
                    peakTempC = snapshot.temperatureC,
                    avgTempC = snapshot.temperatureC,
                    avgCurrentMa = abs(snapshot.currentNowMa),
                    peakPowerWatts = snapshot.powerWatts,
                    cycleIncrement = 0f,
                    chargerType = snapshot.pluggedLabel,
                    isCalibrationValid = false,
                    isInProgress = true
                )
                dao.insertChargeSession(newSession)
                hasActiveChargeSessionInMemory = true
            } else {
                val elapsedHours = ((now - lastChargeTickTimestampMs).coerceIn(0L, 300_000L)) / 3_600_000f
                lastChargeTickTimestampMs = now

                val counterDelta = if (snapshot.chargeCounterMah != null && lastKnownChargeCounterMah != null) {
                    (snapshot.chargeCounterMah - lastKnownChargeCounterMah!!).coerceAtLeast(0f)
                } else null
                lastKnownChargeCounterMah = snapshot.chargeCounterMah

                val currentIntegratedDelta = abs(snapshot.currentNowMa) * elapsedHours
                val stepMah = when {
                    counterDelta != null && counterDelta in 0.1f..500f -> counterDelta
                    else -> currentIntegratedDelta
                }

                val newEndSoc = snapshot.socPercent.coerceAtLeast(active.startSoc)
                val newDeltaSoc = (newEndSoc - active.startSoc).coerceAtLeast(0)
                val settings = cachedUserSettings

                val minExpectedMahForDelta = (newDeltaSoc / 100f) * settings.designCapacityMah * 0.945f
                val updatedChargedMah = (active.chargedMah + stepMah).coerceAtLeast(
                    if (newDeltaSoc > active.deltaSoc) minExpectedMahForDelta else active.chargedMah
                )

                val peakTemp = maxOf(active.peakTempC, snapshot.temperatureC)
                val avgTemp = (active.avgTempC * 0.8f) + (snapshot.temperatureC * 0.2f)
                val avgCurrent = ((active.avgCurrentMa * 0.8f) + (abs(snapshot.currentNowMa) * 0.2f)).roundToInt()
                val peakPower = maxOf(active.peakPowerWatts, snapshot.powerWatts)

                val isValid = newDeltaSoc >= BatteryHealthCalculationState.MIN_CALIBRATION_DELTA_SOC
                val estFullMah = if (isValid && newDeltaSoc > 0) {
                    ((updatedChargedMah / newDeltaSoc.toFloat()) * 100f)
                        .coerceIn(settings.designCapacityMah * 0.45f, settings.designCapacityMah * 1.08f)
                } else null
                val calcHealth = estFullMah?.let { (it / settings.designCapacityMah.toFloat()) * 100f }
                val cycleWear = HardwareBatteryReader.computeCycleWearIncrement(
                    startSoc = active.startSoc,
                    endSoc = newEndSoc,
                    peakTempC = peakTemp
                )

                val shouldFinalize = newEndSoc >= 100 || (isBench && newDeltaSoc >= 16)

                dao.updateChargeSession(
                    active.copy(
                        endTimeMs = now,
                        endSoc = newEndSoc,
                        deltaSoc = newDeltaSoc,
                        chargedMah = updatedChargedMah,
                        estimatedFullCapacityMah = estFullMah,
                        calculatedHealthPercent = calcHealth,
                        peakTempC = peakTemp,
                        avgTempC = avgTemp,
                        avgCurrentMa = avgCurrent,
                        peakPowerWatts = peakPower,
                        cycleIncrement = cycleWear,
                        chargerType = snapshot.pluggedLabel,
                        isCalibrationValid = isValid,
                        isInProgress = !shouldFinalize
                    )
                )
                hasActiveChargeSessionInMemory = !shouldFinalize
            }
        } else if (active != null) {
            if (active.deltaSoc >= 1 || active.chargedMah >= 25f) {
                val settings = cachedUserSettings
                val isValid = active.deltaSoc >= BatteryHealthCalculationState.MIN_CALIBRATION_DELTA_SOC
                val estFullMah = if (isValid && active.deltaSoc > 0) {
                    ((active.chargedMah / active.deltaSoc.toFloat()) * 100f)
                        .coerceIn(settings.designCapacityMah * 0.45f, settings.designCapacityMah * 1.08f)
                } else null
                val calcHealth = estFullMah?.let { (it / settings.designCapacityMah.toFloat()) * 100f }

                dao.updateChargeSession(
                    active.copy(
                        endTimeMs = now,
                        estimatedFullCapacityMah = estFullMah,
                        calculatedHealthPercent = calcHealth,
                        isCalibrationValid = isValid,
                        isInProgress = false
                    )
                )
            } else {
                dao.deleteChargeSessionById(active.id)
            }
            hasActiveChargeSessionInMemory = false
            lastKnownChargeCounterMah = null
        }
    }

    suspend fun recordCalibratedChargeSession(
        startSoc: Int,
        endSoc: Int,
        chargedMah: Float,
        peakTempC: Float,
        avgCurrentMa: Int,
        chargerType: String,
        durationMinutes: Int
    ) {
        val safeStart = startSoc.coerceIn(0, 99)
        val safeEnd = endSoc.coerceIn(safeStart + 1, 100)
        val deltaSoc = safeEnd - safeStart
        val settings = userSettings.first()
        val isValid = deltaSoc >= BatteryHealthCalculationState.MIN_CALIBRATION_DELTA_SOC

        val estFullMah = if (isValid) {
            ((chargedMah / deltaSoc.toFloat()) * 100f)
                .coerceIn(settings.designCapacityMah * 0.45f, settings.designCapacityMah * 1.08f)
        } else null

        val healthPct = estFullMah?.let { (it / settings.designCapacityMah.toFloat()) * 100f }
        val cycleWear = HardwareBatteryReader.computeCycleWearIncrement(safeStart, safeEnd, peakTempC)
        val now = System.currentTimeMillis()
        val startMs = now - (durationMinutes.coerceAtLeast(5) * 60_000L)
        val watts = (avgCurrentMa / 1000f) * 4.15f

        dao.insertChargeSession(
            ChargeSessionEntity(
                startTimeMs = startMs,
                endTimeMs = now,
                startSoc = safeStart,
                endSoc = safeEnd,
                deltaSoc = deltaSoc,
                chargedMah = chargedMah,
                estimatedFullCapacityMah = estFullMah,
                calculatedHealthPercent = healthPct,
                peakTempC = peakTempC,
                avgTempC = (peakTempC - 2.1f).coerceAtLeast(20f),
                avgCurrentMa = avgCurrentMa,
                peakPowerWatts = watts,
                cycleIncrement = cycleWear,
                chargerType = chargerType,
                isCalibrationValid = isValid,
                isInProgress = false
            )
        )
    }

    suspend fun deleteChargeSession(id: Long) {
        dao.deleteChargeSessionById(id)
    }

    suspend fun resetAllCalibrationData() {
        dao.clearAllChargeSessions()
    }

    suspend fun updateDesignCapacityMah(newCapacityMah: Int) {
        val clamped = newCapacityMah.coerceIn(1000, 20000)
        cachedUserSettings = cachedUserSettings.copy(designCapacityMah = clamped)
        fastBootPrefs.edit().putInt("design_capacity_mah", clamped).apply()
        appContext.batteryDataStore.edit { prefs ->
            prefs[KEY_DESIGN_CAPACITY_MAH] = clamped
        }
    }

    suspend fun updateThermalAlertThreshold(thresholdC: Float) {
        val clamped = thresholdC.coerceIn(33f, 50f)
        cachedUserSettings = cachedUserSettings.copy(thermalAlertThresholdC = clamped)
        fastBootPrefs.edit().putFloat("thermal_alert_c", clamped).apply()
        appContext.batteryDataStore.edit { prefs ->
            prefs[KEY_THERMAL_ALERT_C] = clamped
        }
    }

    suspend fun updateChargeLimitAlert(limitPercent: Int) {
        val clamped = limitPercent.coerceIn(60, 100)
        cachedUserSettings = cachedUserSettings.copy(chargeLimitAlertPercent = clamped)
        fastBootPrefs.edit().putInt("charge_limit_percent", clamped).apply()
        appContext.batteryDataStore.edit { prefs ->
            prefs[KEY_CHARGE_LIMIT_PERCENT] = clamped
        }
    }

    suspend fun setBackgroundMonitorEnabled(enabled: Boolean) {
        cachedUserSettings = cachedUserSettings.copy(isBackgroundServiceEnabled = enabled)
        fastBootPrefs.edit().putBoolean("bg_service_enabled", enabled).apply()
        appContext.batteryDataStore.edit { prefs ->
            prefs[KEY_BG_SERVICE_ENABLED] = enabled
        }
    }

    suspend fun setFirstLaunchCalibrationCompleted(completed: Boolean) {
        cachedUserSettings = cachedUserSettings.copy(hasCompletedFirstLaunchCalibration = completed)
        fastBootPrefs.edit().putBoolean("first_launch_calibrating_v3_done", completed).apply()
        appContext.batteryDataStore.edit { prefs ->
            prefs[KEY_FIRST_LAUNCH_DONE] = completed
        }
    }

    suspend fun setSelectedThemeId(themeId: String) {
        cachedUserSettings = cachedUserSettings.copy(selectedThemeId = themeId)
        fastBootPrefs.edit().putString("selected_theme_id", themeId).apply()
        appContext.batteryDataStore.edit { prefs ->
            prefs[KEY_SELECTED_THEME_ID] = themeId
        }
        updateHomeWidgetAsync()
    }

    suspend fun setRefreshIntervalSeconds(seconds: Int) {
        val clamped = seconds.coerceIn(1, 60)
        cachedUserSettings = cachedUserSettings.copy(refreshIntervalSeconds = clamped)
        fastBootPrefs.edit().putInt("refresh_interval_seconds", clamped).apply()
        appContext.batteryDataStore.edit { prefs ->
            prefs[KEY_REFRESH_INTERVAL_SECONDS] = clamped
        }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        cachedUserSettings = cachedUserSettings.copy(isNotificationsEnabled = enabled)
        fastBootPrefs.edit().putBoolean("notifications_enabled", enabled).apply()
        appContext.batteryDataStore.edit { prefs ->
            prefs[KEY_NOTIFICATIONS_ENABLED] = enabled
        }
    }

    suspend fun setBackgroundAutoResetEnabled(enabled: Boolean) {
        cachedUserSettings = cachedUserSettings.copy(isBackgroundAutoResetEnabled = enabled)
        hardwareReader.setAutoResetEnabled(enabled)
        fastBootPrefs.edit().putBoolean("bg_auto_reset_enabled", enabled).apply()
        appContext.batteryDataStore.edit { prefs ->
            prefs[KEY_BG_AUTO_RESET_ENABLED] = enabled
        }
        if (enabled) {
            AppUsageManager.trimMemory()
        }
    }

    fun triggerManualBackgroundSessionReset() {
        lastScreenEventSyncMs = 0L
        hardwareReader.manualResetSessionNow("Since Auto-Reset")
        AppUsageManager.onSessionAutoReset()
        AppUsageManager.trimMemory()
        refreshLiveTelemetry(isScreenInteractive = true)
        updateHomeWidgetAsync()
    }

    fun updateHomeWidgetAsync() {
        if (Build.FINGERPRINT.contains("robolectric", ignoreCase = true)) return
        scope.launch {
            try {
                com.example.widget.BatteryPulseWidget().updateAll(appContext)
            } catch (_: Throwable) {
            }
        }
    }

    companion object {
        private val KEY_DESIGN_CAPACITY_MAH = intPreferencesKey("design_capacity_mah")
        private val KEY_THERMAL_ALERT_C = floatPreferencesKey("thermal_alert_c")
        private val KEY_CHARGE_LIMIT_PERCENT = intPreferencesKey("charge_limit_percent")
        private val KEY_BG_SERVICE_ENABLED = booleanPreferencesKey("bg_service_enabled")
        private val KEY_FIRST_LAUNCH_DONE = booleanPreferencesKey("first_launch_calibrating_v3_done")
        private val KEY_SELECTED_THEME_ID = stringPreferencesKey("selected_theme_id")
        private val KEY_REFRESH_INTERVAL_SECONDS = intPreferencesKey("refresh_interval_seconds")
        private val KEY_NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        private val KEY_BG_AUTO_RESET_ENABLED = booleanPreferencesKey("bg_auto_reset_enabled")

        @Volatile
        private var INSTANCE: BatteryRepository? = null

        fun getInstance(context: Context): BatteryRepository {
            return INSTANCE ?: synchronized(this) {
                val appCtx = context.applicationContext
                val db = BatteryDatabase.getInstance(appCtx)
                val reader = HardwareBatteryReader(appCtx)
                BatteryRepository(appCtx, db.batteryDao(), reader).also { INSTANCE = it }
            }
        }
    }
}
