package com.example.data.telemetry

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlin.math.roundToInt

/**
 * Real-time battery telemetry payload parsed directly from [Intent.ACTION_BATTERY_CHANGED].
 */
data class BatteryBroadcastTelemetry(
    val timestampMs: Long,
    val levelPercent: Int,
    val voltageMv: Int,
    val voltageVolts: Float,
    val temperatureC: Float,
    val status: Int,
    val statusLabel: String,
    val isCharging: Boolean,
    val isFull: Boolean,
    val plugged: Int,
    val pluggedLabel: String,
    val health: Int,
    val healthLabel: String,
    val technology: String
)

/**
 * Dedicated [BroadcastReceiver] that listens for [Intent.ACTION_BATTERY_CHANGED]
 * (and power connection changes) to fetch real-time hardware data including
 * voltage (mV / V), temperature (°C), state of charge (%), health, and charging status.
 */
class BatteryChangedBroadcastReceiver(
    private val onBatteryIntentReceived: (Intent, BatteryBroadcastTelemetry) -> Unit
) : BroadcastReceiver() {

    override fun onReceive(context: Context?, intent: Intent?) {
        if (intent == null) return
        val action = intent.action
        if (
            action == Intent.ACTION_BATTERY_CHANGED ||
            action == Intent.ACTION_POWER_CONNECTED ||
            action == Intent.ACTION_POWER_DISCONNECTED
        ) {
            val telemetry = parseIntent(intent)
            onBatteryIntentReceived(intent, telemetry)
        }
    }

    companion object {
        fun createIntentFilter(): IntentFilter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
        }

        /**
         * Registers a [BatteryChangedBroadcastReceiver] safely across Android 11–17 (API 30–36)
         * and immediately emits the sticky [Intent.ACTION_BATTERY_CHANGED] broadcast if available.
         */
        fun register(
            context: Context,
            onBatteryIntentReceived: (Intent, BatteryBroadcastTelemetry) -> Unit
        ): BatteryChangedBroadcastReceiver {
            val receiver = BatteryChangedBroadcastReceiver(onBatteryIntentReceived)
            val filter = createIntentFilter()
            val stickyIntent = try {
                ContextCompat.registerReceiver(
                    context,
                    receiver,
                    filter,
                    ContextCompat.RECEIVER_EXPORTED
                )
            } catch (_: Throwable) {
                try {
                    context.registerReceiver(receiver, filter)
                } catch (_: Throwable) {
                    null
                }
            }
            if (stickyIntent != null) {
                try {
                    onBatteryIntentReceived(stickyIntent, parseIntent(stickyIntent))
                } catch (_: Throwable) {
                }
            }
            return receiver
        }

        fun unregister(context: Context, receiver: BroadcastReceiver?) {
            if (receiver == null) return
            try {
                context.unregisterReceiver(receiver)
            } catch (_: Throwable) {
            }
        }

        /**
         * Reactive Kotlin [Flow] that emits [BatteryBroadcastTelemetry] and the raw [Intent]
         * every time the Android OS broadcasts [Intent.ACTION_BATTERY_CHANGED].
         */
        fun observeBatteryChanges(context: Context): Flow<Pair<Intent, BatteryBroadcastTelemetry>> =
            callbackFlow {
                val receiver = register(context) { intent, telemetry ->
                    trySend(intent to telemetry)
                }
                awaitClose {
                    unregister(context, receiver)
                }
            }

        /**
         * Extracts real-time voltage, temperature, level, health, and charging status
         * from an [Intent.ACTION_BATTERY_CHANGED] intent.
         */
        fun parseIntent(intent: Intent): BatteryBroadcastTelemetry {
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
            val levelPercent = if (level >= 0) {
                ((level * 100f) / scale).roundToInt().coerceIn(0, 100)
            } else {
                0
            }

            val rawVoltage = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0)
            val voltageMv = when {
                rawVoltage in 1..20 -> rawVoltage * 1000
                rawVoltage > 20 -> rawVoltage
                else -> 0
            }
            val voltageVolts = voltageMv / 1000f

            val rawTempTenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0)
            val temperatureC = if (rawTempTenths > 0) rawTempTenths / 10f else 0f

            val status = intent.getIntExtra(
                BatteryManager.EXTRA_STATUS,
                BatteryManager.BATTERY_STATUS_UNKNOWN
            )
            val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
            val isFull = status == BatteryManager.BATTERY_STATUS_FULL || (levelPercent >= 100 && plugged != 0)
            val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || isFull || plugged != 0

            val statusLabel = when (status) {
                BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
                BatteryManager.BATTERY_STATUS_FULL -> "Fully Charged"
                BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Not Charging"
                BatteryManager.BATTERY_STATUS_DISCHARGING -> "Discharging"
                else -> if (isCharging) "Charging" else "Discharging"
            }

            val pluggedLabel = when (plugged) {
                BatteryManager.BATTERY_PLUGGED_AC -> "AC Wall Charger"
                BatteryManager.BATTERY_PLUGGED_USB -> "USB Port"
                BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless Qi Pad"
                BatteryManager.BATTERY_PLUGGED_DOCK -> "Dock Power"
                else -> "On Battery"
            }

            val health = intent.getIntExtra(
                BatteryManager.EXTRA_HEALTH,
                BatteryManager.BATTERY_HEALTH_GOOD
            )
            val healthLabel = when (health) {
                BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
                BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
                BatteryManager.BATTERY_HEALTH_DEAD -> "Dead"
                BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over Voltage"
                BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
                else -> "Good"
            }

            val technology = intent.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY)
                ?.takeIf { it.isNotBlank() } ?: "Li-ion"

            return BatteryBroadcastTelemetry(
                timestampMs = System.currentTimeMillis(),
                levelPercent = levelPercent,
                voltageMv = voltageMv,
                voltageVolts = voltageVolts,
                temperatureC = temperatureC,
                status = status,
                statusLabel = statusLabel,
                isCharging = isCharging,
                isFull = isFull,
                plugged = plugged,
                pluggedLabel = pluggedLabel,
                health = health,
                healthLabel = healthLabel,
                technology = technology
            )
        }
    }
}
