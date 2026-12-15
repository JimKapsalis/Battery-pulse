package com.example.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.glance.appwidget.updateAll
import com.example.MainActivity
import com.example.R
import com.example.data.repository.BatteryHealthCalculationState
import com.example.data.repository.BatteryRepository
import com.example.data.telemetry.LiveBatterySnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

class BatteryMonitorService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var repository: BatteryRepository
    private var notificationManager: NotificationManager? = null

    private var isScreenInteractive: Boolean = true
    private var adaptiveTickerJob: Job? = null
    private var lastAlertTimeMs: Long = 0L
    private var lastPostedNotificationSignature: String = ""
    private var lastNotificationPostTimeMs: Long = 0L
    private var lastWidgetSocPercent: Int = -1
    private var lastWidgetIsCharging: Boolean = false
    private var lastWidgetUpdateTimeMs: Long = 0L

    private val batteryBroadcastReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            try {
                when (intent?.action) {
                    Intent.ACTION_BATTERY_CHANGED -> {
                        com.example.data.telemetry.BatteryChangedBroadcastReceiver.parseIntent(intent)
                        val snapshot = repository.refreshLiveTelemetry(
                            overrideIntent = intent,
                            isScreenInteractive = isScreenInteractive
                        )
                        updateNotificationAndCheckAlerts(snapshot)
                    }
                    Intent.ACTION_POWER_CONNECTED,
                    Intent.ACTION_POWER_DISCONNECTED -> {
                        val snapshot = repository.refreshLiveTelemetry(isScreenInteractive = isScreenInteractive)
                        updateNotificationAndCheckAlerts(snapshot, forceNotification = true)
                        restartAdaptiveTickerIfNeeded(snapshot.isCharging)
                    }
                    Intent.ACTION_SCREEN_ON -> {
                        isScreenInteractive = true
                        repository.onScreenStateChanged(true)
                        val snapshot = repository.liveSnapshot.value
                        updateNotificationAndCheckAlerts(snapshot, forceNotification = true)
                        restartAdaptiveTickerIfNeeded(snapshot.isCharging)
                    }
                    Intent.ACTION_SCREEN_OFF -> {
                        isScreenInteractive = false
                        repository.onScreenStateChanged(false)
                        val isCharging = repository.liveSnapshot.value.isCharging
                        restartAdaptiveTickerIfNeeded(isCharging)
                    }
                }
            } catch (_: Throwable) {
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        repository = BatteryRepository.getInstance(applicationContext)
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        createNotificationChannels()

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
        }
        try {
            ContextCompat.registerReceiver(
                this,
                batteryBroadcastReceiver,
                filter,
                ContextCompat.RECEIVER_EXPORTED
            )
        } catch (_: Throwable) {
        }

        repository.setBackgroundServiceRunning(true)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_MONITOR) {
            repository.setBackgroundServiceRunning(false)
            try {
                notificationManager?.cancel(NOTIFICATION_ID_TELEMETRY)
            } catch (_: Throwable) {
            }
            stopSelf()
            return START_NOT_STICKY
        }

        val initialSnapshot = repository.refreshLiveTelemetry(isScreenInteractive = isScreenInteractive)
        postTelemetryNotificationIfPermitted(initialSnapshot, force = true)
        updateGlanceWidgetIfNeeded(initialSnapshot, force = true)
        restartAdaptiveTickerIfNeeded(initialSnapshot.isCharging)
        return START_STICKY
    }

    private fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun updateGlanceWidgetIfNeeded(
        snapshot: LiveBatterySnapshot,
        force: Boolean = false
    ) {
        val now = System.currentTimeMillis()
        val socOrChargeChanged = snapshot.socPercent != lastWidgetSocPercent ||
            snapshot.isCharging != lastWidgetIsCharging
        if (!force && !socOrChargeChanged && (now - lastWidgetUpdateTimeMs) < 300_000L) {
            return
        }
        lastWidgetSocPercent = snapshot.socPercent
        lastWidgetIsCharging = snapshot.isCharging
        lastWidgetUpdateTimeMs = now
        serviceScope.launch {
            try {
                com.example.widget.BatteryPulseWidget().updateAll(this@BatteryMonitorService)
            } catch (_: Throwable) {
            }
        }
    }

    private fun postTelemetryNotificationIfPermitted(
        snapshot: LiveBatterySnapshot,
        force: Boolean = false
    ) {
        if (!hasNotificationPermission()) return
        // Do not waste CPU/Binder rebuilding status bar notifications when screen is off
        if (!isScreenInteractive && !force) return
        val settings = repository.cachedUserSettings
        if (!settings.isNotificationsEnabled) {
            lastPostedNotificationSignature = ""
            try {
                notificationManager?.cancel(NOTIFICATION_ID_TELEMETRY)
            } catch (_: Throwable) {
            }
            return
        }

        val now = System.currentTimeMillis()
        // When app is in the background, throttle status bar notification updates to at most once every 15s
        // unless SoC or charging state changed.
        val inForeground = repository.isAppInForeground.value
        val minNotifIntervalMs = if (inForeground) 3_000L else 15_000L
        val coarseCurrentBucket = if (inForeground) snapshot.currentNowMa / 25 else snapshot.currentNowMa / 80
        val signature = "${snapshot.socPercent}_${coarseCurrentBucket}_${(snapshot.temperatureC * 2).toInt()}_${snapshot.isCharging}"
        val socOrChargePrefix = "${snapshot.socPercent}_${snapshot.isCharging}"
        val prevSocOrChargePrefix = lastPostedNotificationSignature.split('_').let {
            if (it.size >= 4) "${it[0]}_${it[3]}" else ""
        }
        val criticalStateChanged = socOrChargePrefix != prevSocOrChargePrefix

        if (!force && !criticalStateChanged) {
            if (signature == lastPostedNotificationSignature || (now - lastNotificationPostTimeMs) < minNotifIntervalMs) {
                return
            }
        }
        lastPostedNotificationSignature = signature
        lastNotificationPostTimeMs = now

        serviceScope.launch {
            try {
                val notification = buildTelemetryNotification(snapshot)
                notificationManager?.notify(NOTIFICATION_ID_TELEMETRY, notification)
            } catch (_: Throwable) {
            }
        }
    }

    private fun restartAdaptiveTickerIfNeeded(isCharging: Boolean) {
        adaptiveTickerJob?.cancel()
        adaptiveTickerJob = null
        // Zero-CPU Background Architecture:
        // When discharging on battery, do NOT run a background polling loop in BatteryMonitorService!
        // BatteryGuruViewModel polls while the app UI is open in the foreground, and OS kernel broadcasts
        // (ACTION_BATTERY_CHANGED / ACTION_POWER_CONNECTED / ACTION_SCREEN_ON) push updates in the background with 0.0% CPU.
        if (!isCharging) {
            return
        }
        adaptiveTickerJob = serviceScope.launch {
            while (isActive) {
                val refreshSec = repository.cachedUserSettings.refreshIntervalSeconds.coerceIn(1, 60)
                // While charging in background, sample every 30s to integrate charge calibration with near-zero CPU
                val intervalMs = if (repository.isAppInForeground.value && isScreenInteractive) {
                    maxOf(refreshSec * 1000L, 10_000L)
                } else {
                    30_000L
                }
                delay(intervalMs)
                if (!repository.liveSnapshot.value.isCharging) {
                    break
                }
                val snapshot = repository.refreshLiveTelemetry(isScreenInteractive = isScreenInteractive)
                updateNotificationAndCheckAlerts(snapshot)
            }
        }
    }

    private fun updateNotificationAndCheckAlerts(
        snapshot: LiveBatterySnapshot,
        forceNotification: Boolean = false
    ) {
        try {
            postTelemetryNotificationIfPermitted(snapshot, force = forceNotification)
            updateGlanceWidgetIfNeeded(snapshot, force = forceNotification)

            val settings = repository.cachedUserSettings
            val now = System.currentTimeMillis()
            if (now - lastAlertTimeMs > 180_000L) {
                if (snapshot.temperatureC >= settings.thermalAlertThresholdC) {
                    lastAlertTimeMs = now
                    postProtectionAlert(
                        title = "High Battery Temp (${String.format(Locale.US, "%.1f°C", snapshot.temperatureC)})",
                        body = "Thermal threshold (${settings.thermalAlertThresholdC.roundToInt()}°C) exceeded. Unplug charger or cool device to prevent Li-ion wear."
                    )
                } else if (snapshot.isCharging && snapshot.socPercent >= settings.chargeLimitAlertPercent) {
                    lastAlertTimeMs = now
                    postProtectionAlert(
                        title = "Charge Target Reached (${snapshot.socPercent}%)",
                        body = "Unplugging near ${settings.chargeLimitAlertPercent}% minimizes high-voltage cathode stress and extends cycle life."
                    )
                }
            }
        } catch (_: Throwable) {
        }
    }

    private fun buildTelemetryNotification(snapshot: LiveBatterySnapshot): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val currentSign = if (snapshot.currentNowMa >= 0) "+" else ""
        val healthText = when (val hState = repository.batteryHealthState.value) {
            is BatteryHealthCalculationState.Calculating -> "Health: Calculating…"
            is BatteryHealthCalculationState.Calibrated -> String.format(
                Locale.US,
                "Health: %.1f%% (%d mAh)",
                hState.healthPercent,
                hState.estimatedCapacityMah
            )
        }

        val title = "${snapshot.socPercent}% • $currentSign${snapshot.currentNowMa} mA • ${
            String.format(Locale.US, "%.1f°C", snapshot.temperatureC)
        }"
        val subtitle = "${snapshot.statusLabel} (${
            String.format(Locale.US, "%.1f W", snapshot.powerWatts)
        }) • $healthText"

        return NotificationCompat.Builder(this, CHANNEL_ID_TELEMETRY)
            .setSmallIcon(R.drawable.ic_stat_battery_pulse)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setSubText("Battery Pulse • 0 WakeLocks")
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(pendingIntent)
            .build()
    }

    private fun postProtectionAlert(title: String, body: String) {
        if (!hasNotificationPermission()) return
        try {
            val alertNotification = NotificationCompat.Builder(this, CHANNEL_ID_ALERTS)
                .setSmallIcon(R.drawable.ic_stat_battery_pulse)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .build()
            notificationManager?.notify(NOTIFICATION_ID_ALERT, alertNotification)
        } catch (_: Throwable) {
        }
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                val telemetryChannel = NotificationChannel(
                    CHANNEL_ID_TELEMETRY,
                    getString(R.string.service_notification_channel_name),
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = getString(R.string.service_notification_channel_desc)
                    setShowBadge(false)
                }

                val alertsChannel = NotificationChannel(
                    CHANNEL_ID_ALERTS,
                    "Battery Thermal & Charge Protection Alerts",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Alerts when battery temperature or charge limit thresholds are reached"
                }

                notificationManager?.createNotificationChannel(telemetryChannel)
                notificationManager?.createNotificationChannel(alertsChannel)
            } catch (_: Throwable) {
            }
        }
    }

    override fun onDestroy() {
        repository.setBackgroundServiceRunning(false)
        adaptiveTickerJob?.cancel()
        serviceScope.cancel()
        try {
            notificationManager?.cancel(NOTIFICATION_ID_TELEMETRY)
        } catch (_: Throwable) {
        }
        try {
            unregisterReceiver(batteryBroadcastReceiver)
        } catch (_: Throwable) {
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val CHANNEL_ID_TELEMETRY = "battery_pulse_telemetry_channel"
        const val CHANNEL_ID_ALERTS = "battery_pulse_alerts_channel"
        const val NOTIFICATION_ID_TELEMETRY = 1001
        const val NOTIFICATION_ID_ALERT = 1002
        const val ACTION_STOP_MONITOR = "com.example.service.ACTION_STOP_MONITOR"

        fun startService(context: Context) {
            val intent = Intent(context, BatteryMonitorService::class.java)
            try {
                // Use standard startService only; never call startForegroundService which can trigger
                // fatal RemoteServiceException / ForegroundServiceStartNotAllowedException on Android 14-16.
                context.startService(intent)
            } catch (_: Throwable) {
            }
        }

        fun stopService(context: Context) {
            val intent = Intent(context, BatteryMonitorService::class.java).apply {
                action = ACTION_STOP_MONITOR
            }
            try {
                context.stopService(intent)
            } catch (_: Throwable) {
            }
        }
    }
}
