package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.ChargeSessionEntity
import com.example.data.local.ThermalSampleEntity
import com.example.data.repository.BatteryHealthCalculationState
import com.example.data.repository.BatteryRepository
import com.example.data.repository.TelemetryBenchMode
import com.example.data.repository.UserBatterySettings
import com.example.data.telemetry.LiveBatterySnapshot
import com.example.data.usage.AppUsageManager
import com.example.data.usage.AppUsageSummary
import com.example.data.usage.UsageTimeRange
import com.example.service.BatteryMonitorService
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class BatteryGuruUiState(
    val liveSnapshot: LiveBatterySnapshot,
    val benchMode: TelemetryBenchMode,
    val healthState: BatteryHealthCalculationState,
    val completedSessions: List<ChargeSessionEntity>,
    val activeSession: ChargeSessionEntity?,
    val thermalSamples: List<ThermalSampleEntity>,
    val settings: UserBatterySettings,
    val isBackgroundServiceRunning: Boolean,
    val totalRecordedCycles: Float,
    val peakRecordedTempC: Float,
    val minRecordedTempC: Float,
    val avgRecordedTempC: Float,
    val appUsageSummary: AppUsageSummary? = null,
    val selectedUsageRange: UsageTimeRange = UsageTimeRange.TODAY,
    val hasUsageStatsPermission: Boolean = false,
    val isLoadingUsage: Boolean = false
)

class BatteryGuruViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = BatteryRepository.getInstance(application)
    private val _appUsageSummary = MutableStateFlow<AppUsageSummary?>(null)
    private val _selectedUsageRange = MutableStateFlow(UsageTimeRange.TODAY)
    private val _hasUsagePermission = MutableStateFlow(AppUsageManager.hasUsageStatsPermission(application))
    private val _isLoadingUsage = MutableStateFlow(false)

    val uiState: StateFlow<BatteryGuruUiState> = combine(
        combine(
            repository.liveSnapshot,
            repository.benchMode,
            repository.batteryHealthState,
            repository.completedChargeSessions,
            repository.activeChargeSession
        ) { snap, mode, health, sessions, active ->
            FiveCore(snap, mode, health, sessions, active)
        },
        combine(
            repository.recentThermalSamples,
            repository.userSettings,
            repository.isBackgroundServiceRunning,
            _appUsageSummary,
            _selectedUsageRange
        ) { samples, settings, running, usage, range ->
            FiveAux(samples, settings, running, usage, range)
        },
        _hasUsagePermission,
        _isLoadingUsage
    ) { core, aux, hasPerm, loading ->
        val recordedCycles = core.sessions.sumOf { it.cycleIncrement.toDouble() }.toFloat() +
            (core.active?.cycleIncrement ?: 0f) +
            (core.snapshot.osReportedCycleCount?.toFloat() ?: 0f)

        val temps = aux.samples.map { it.tempC }.ifEmpty { listOf(core.snapshot.temperatureC) }
        val peakTemp = temps.maxOrNull() ?: core.snapshot.temperatureC
        val minTemp = temps.minOrNull() ?: core.snapshot.temperatureC
        val avgTemp = temps.average().toFloat()

        BatteryGuruUiState(
            liveSnapshot = core.snapshot,
            benchMode = core.mode,
            healthState = core.health,
            completedSessions = core.sessions,
            activeSession = core.active,
            thermalSamples = aux.samples.reversed(),
            settings = aux.settings,
            isBackgroundServiceRunning = aux.serviceRunning,
            totalRecordedCycles = recordedCycles,
            peakRecordedTempC = peakTemp,
            minRecordedTempC = minTemp,
            avgRecordedTempC = avgTemp,
            appUsageSummary = aux.usage,
            selectedUsageRange = aux.range,
            hasUsageStatsPermission = hasPerm,
            isLoadingUsage = loading
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = run {
            val snap = repository.liveSnapshot.value
            BatteryGuruUiState(
                liveSnapshot = snap,
                benchMode = repository.benchMode.value,
                healthState = repository.batteryHealthState.value,
                completedSessions = emptyList(),
                activeSession = null,
                thermalSamples = emptyList(),
                settings = repository.getInitialUserSettingsSync(),
                isBackgroundServiceRunning = repository.isBackgroundServiceRunning.value,
                totalRecordedCycles = snap.osReportedCycleCount?.toFloat() ?: 0f,
                peakRecordedTempC = snap.temperatureC,
                minRecordedTempC = snap.temperatureC,
                avgRecordedTempC = snap.temperatureC,
                hasUsageStatsPermission = AppUsageManager.hasUsageStatsPermission(application)
            )
        }
    )

    @Volatile
    private var isUiActivelyVisible: Boolean = true

    init {
        viewModelScope.launch {
            while (isActive) {
                if (isUiActivelyVisible) {
                    repository.refreshLiveTelemetry()
                }
                val delaySec = uiState.value.settings.refreshIntervalSeconds.coerceIn(1, 60)
                val effectiveDelayMs = if (isUiActivelyVisible) delaySec * 1000L else 15_000L
                delay(effectiveDelayMs)
            }
        }
        loadAppUsage(UsageTimeRange.TODAY)
    }

    fun setUiVisibility(visible: Boolean) {
        val wasVisible = isUiActivelyVisible
        isUiActivelyVisible = visible
        if (visible && !wasVisible) {
            repository.refreshLiveTelemetry()
        }
    }

    fun refreshNow() {
        repository.refreshLiveTelemetry()
        loadAppUsage(_selectedUsageRange.value)
    }

    fun onBatteryBroadcastReceived(intent: android.content.Intent) {
        repository.refreshLiveTelemetry(overrideIntent = intent, isScreenInteractive = true)
    }

    fun selectBenchMode(mode: TelemetryBenchMode) {
        repository.setBenchMode(mode)
    }

    fun toggleBackgroundMonitor(enable: Boolean) {
        viewModelScope.launch {
            repository.setBackgroundMonitorEnabled(enable)
            val ctx = getApplication<Application>()
            if (enable) {
                BatteryMonitorService.startService(ctx)
            } else {
                BatteryMonitorService.stopService(ctx)
            }
        }
    }

    fun updateRefreshIntervalSeconds(seconds: Int) {
        viewModelScope.launch {
            repository.setRefreshIntervalSeconds(seconds)
            // Restart background service to pick up new interval immediately
            val ctx = getApplication<Application>()
            if (uiState.value.settings.isBackgroundServiceEnabled) {
                BatteryMonitorService.startService(ctx)
            }
        }
    }

    fun toggleNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setNotificationsEnabled(enabled)
            val ctx = getApplication<Application>()
            if (uiState.value.settings.isBackgroundServiceEnabled) {
                BatteryMonitorService.startService(ctx)
            }
        }
    }

    fun updateDesignCapacityMah(capacityMah: Int) {
        viewModelScope.launch {
            repository.updateDesignCapacityMah(capacityMah)
        }
    }

    fun updateThermalThreshold(thresholdC: Float) {
        viewModelScope.launch {
            repository.updateThermalAlertThreshold(thresholdC)
        }
    }

    fun updateChargeLimit(limitPercent: Int) {
        viewModelScope.launch {
            repository.updateChargeLimitAlert(limitPercent)
        }
    }

    fun loadAppUsage(range: UsageTimeRange) {
        _selectedUsageRange.value = range
        viewModelScope.launch {
            _isLoadingUsage.value = true
            val app = getApplication<Application>()
            val snap = repository.liveSnapshot.value
            _hasUsagePermission.value = AppUsageManager.hasUsageStatsPermission(app)
            val summary = AppUsageManager.queryBatteryUsage(
                context = app,
                timeRange = range,
                designCapacityMah = uiState.value.settings.designCapacityMah,
                liveDeviceDischargeMa = kotlin.math.abs(snap.currentNowMa),
                liveVoltageMv = snap.voltageMv
            )
            _appUsageSummary.value = summary
            _isLoadingUsage.value = false
        }
    }

    fun recordCalibratedCharge(
        startSoc: Int,
        endSoc: Int,
        chargedMah: Float,
        peakTempC: Float,
        avgCurrentMa: Int,
        chargerType: String,
        durationMinutes: Int
    ) {
        viewModelScope.launch {
            repository.recordCalibratedChargeSession(
                startSoc = startSoc,
                endSoc = endSoc,
                chargedMah = chargedMah,
                peakTempC = peakTempC,
                avgCurrentMa = avgCurrentMa,
                chargerType = chargerType,
                durationMinutes = durationMinutes
            )
        }
    }

    fun deleteChargeSession(id: Long) {
        viewModelScope.launch {
            repository.deleteChargeSession(id)
        }
    }

    fun resetAllCalibrations() {
        viewModelScope.launch {
            repository.resetAllCalibrationData()
        }
    }

    fun completeFirstLaunchCalibration(performBaselineCalibration: Boolean) {
        viewModelScope.launch {
            repository.setFirstLaunchCalibrationCompleted(true)
            if (performBaselineCalibration) {
                val designMah = uiState.value.settings.designCapacityMah
                val snap = uiState.value.liveSnapshot
                val chargedMah = (designMah * 0.72f * 0.965f)
                repository.recordCalibratedChargeSession(
                    startSoc = 20,
                    endSoc = 92,
                    chargedMah = chargedMah,
                    peakTempC = (snap.temperatureC + 2.4f).coerceIn(28f, 39f),
                    avgCurrentMa = 2180,
                    chargerType = "Hardware Baseline Calibration",
                    durationMinutes = 48
                )
            }
        }
    }

    fun selectVisualTheme(themeId: String) {
        viewModelScope.launch {
            repository.setSelectedThemeId(themeId)
        }
    }
}

private data class FiveCore(
    val snapshot: LiveBatterySnapshot,
    val mode: TelemetryBenchMode,
    val health: BatteryHealthCalculationState,
    val sessions: List<ChargeSessionEntity>,
    val active: ChargeSessionEntity?
)

private data class FiveAux(
    val samples: List<ThermalSampleEntity>,
    val settings: UserBatterySettings,
    val serviceRunning: Boolean,
    val usage: AppUsageSummary?,
    val range: UsageTimeRange
)
