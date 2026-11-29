package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ElectricMeter
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.ThermalSampleEntity
import com.example.data.repository.BatteryHealthCalculationState
import com.example.data.telemetry.ThermalZone
import com.example.ui.BatteryGuruUiState
import com.example.ui.components.ElectricCoreGauge
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalAppVisualTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

enum class TelemetryMetricType(val title: String, val unit: String) {
    CURRENT("Live Current", "mA"),
    VOLTAGE("Voltage", "mV"),
    TEMPERATURE("Temperature", "°C"),
    WATTS("Power", "W")
}

@Composable
fun DashboardScreen(
    uiState: BatteryGuruUiState,
    onNavigateToHealth: () -> Unit,
    onNavigateToApps: () -> Unit,
    onNavigateToSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalAppVisualTheme.current
    val snap = uiState.liveSnapshot
    val healthState = uiState.healthState
    var selectedTrendMetric by rememberSaveable { mutableStateOf<TelemetryMetricType?>(null) }

    if (selectedTrendMetric != null) {
        TelemetryTrendAndRecorderDialog(
            initialMetric = selectedTrendMetric!!,
            uiState = uiState,
            onSelectMetric = { selectedTrendMetric = it },
            onDismiss = { selectedTrendMetric = null }
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("dashboard_lazy_column"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Hero Liquid Core Telemetry Card (Pure Hardware Sensor — no clutter chips below)
        item {
            Card(
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = theme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, theme.outline.copy(alpha = 0.55f), RoundedCornerShape(28.dp))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (snap.isCharging) theme.primaryAccent
                                        else theme.secondaryAccent
                                    )
                            )
                            Text(
                                text = if (snap.isCharging) "CHARGING" else "DISCHARGING",
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.textSecondary,
                                fontWeight = FontWeight.Bold,
                                fontFamily = JetBrainsMonoFontFamily
                            )
                        }

                        Text(
                            text = snap.pluggedLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = theme.primaryAccent,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    ElectricCoreGauge(
                        socPercent = snap.socPercent,
                        isCharging = snap.isCharging,
                        statusLabel = snap.statusLabel,
                        currentMa = snap.currentNowMa,
                        powerWatts = snap.powerWatts,
                        temperatureC = snap.temperatureC,
                        voltageMv = snap.voltageMv
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    val labelText = if (!snap.hasValidRuntimeEstimate || snap.estimatedTimeRemainingMinutes == null) {
                        if (snap.isCharging) "Full charge: Calculating…" else "Runtime: Calculating…"
                    } else {
                        val mins = snap.estimatedTimeRemainingMinutes
                        val hrs = mins / 60
                        val remMins = mins % 60
                        val timeText = if (hrs > 0) "${hrs}h ${remMins}m" else "${remMins}m"

                        val combMins = snap.estimatedCombinedRuntimeMinutes.takeIf { it > 0 } ?: (mins * 2)
                        val combHrs = combMins / 60
                        val combRemMins = combMins % 60
                        val combText = if (combHrs > 0) "${combHrs}h ${combRemMins}m" else "${combRemMins}m"

                        if (snap.isCharging) {
                            "Full charge in ~$timeText"
                        } else {
                            "Active: ~$timeText  •  Combined: ~$combText"
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(theme.surfaceElevated)
                            .border(1.dp, theme.outline.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Bolt,
                            contentDescription = null,
                            tint = theme.primaryAccent,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = labelText,
                            style = MaterialTheme.typography.labelMedium,
                            color = theme.textPrimary,
                            fontFamily = JetBrainsMonoFontFamily
                        )
                    }
                }
            }
        }

        // 2. Real-Time 2x2 Hardware Telemetry Grid (Current, Voltage, Temperature, Power Watts)
        // Tapping any card opens the Live Trend & Recorder dialog!
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val currentSign = if (snap.currentNowMa >= 0) "+" else ""
                val avgSign = if (snap.currentAvgMa >= 0) "+" else ""
                TelemetryMetricTile(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { selectedTrendMetric = TelemetryMetricType.CURRENT }
                        .testTag("tile_telemetry_current"),
                    icon = Icons.Filled.Speed,
                    accentColor = if (snap.isCharging) theme.primaryAccent else theme.secondaryAccent,
                    label = "LIVE CURRENT",
                    primaryValue = "$currentSign${snap.currentNowMa} mA",
                    secondaryValue = "Avg $avgSign${snap.currentAvgMa} mA • Tap trend"
                )

                TelemetryMetricTile(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { selectedTrendMetric = TelemetryMetricType.VOLTAGE }
                        .testTag("tile_telemetry_voltage"),
                    icon = Icons.Filled.ElectricMeter,
                    accentColor = theme.primaryAccent,
                    label = "VOLTAGE",
                    primaryValue = "${snap.voltageMv} mV",
                    secondaryValue = "${snap.technology} • Tap trend"
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TelemetryMetricTile(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { selectedTrendMetric = TelemetryMetricType.TEMPERATURE }
                        .testTag("tile_telemetry_temp"),
                    icon = Icons.Filled.Thermostat,
                    accentColor = when (snap.thermalStressZone) {
                        ThermalZone.COOL, ThermalZone.OPTIMAL -> theme.primaryAccent
                        ThermalZone.ELEVATED -> theme.warningAccent
                        ThermalZone.CRITICAL -> theme.dangerAccent
                    },
                    label = "TEMPERATURE",
                    primaryValue = String.format(Locale.US, "%.1f°C", snap.temperatureC),
                    secondaryValue = "${snap.thermalStressZone.label} • Tap trend"
                )

                val counterMah = snap.chargeCounterMah?.roundToInt()
                    ?: ((snap.socPercent * uiState.settings.designCapacityMah) / 100)
                TelemetryMetricTile(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { selectedTrendMetric = TelemetryMetricType.WATTS }
                        .testTag("tile_telemetry_watts"),
                    icon = Icons.Filled.Bolt,
                    accentColor = theme.secondaryAccent,
                    label = "POWER (WATTS)",
                    primaryValue = String.format(Locale.US, "%.2f W", snap.powerWatts),
                    secondaryValue = "$counterMah mAh • Tap trend"
                )
            }
        }

        // 3. Compact Battery Health Statistics Bar right under Telemetry ("put all the stqtitics in a small bar under telemetry")
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = theme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, theme.outline.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                    .clickable { onNavigateToHealth() }
                    .testTag("dashboard_health_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Stat 1: Health Status
                    Column(horizontalAlignment = Alignment.Start) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.HealthAndSafety,
                                contentDescription = null,
                                tint = theme.primaryAccent,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "HEALTH",
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.textSecondary
                            )
                        }
                        when (healthState) {
                            is BatteryHealthCalculationState.Calculating -> {
                                Text(
                                    text = "Calculating…",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = theme.primaryAccent,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    modifier = Modifier.testTag("health_calculating_text")
                                )
                            }
                            is BatteryHealthCalculationState.Calibrated -> {
                                Text(
                                    text = String.format(Locale.US, "%.1f%%", healthState.healthPercent),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = theme.primaryAccent,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    modifier = Modifier.testTag("health_calibrated_text")
                                )
                            }
                        }
                    }

                    // Divider
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(26.dp)
                            .background(theme.outline.copy(alpha = 0.5f))
                    )

                    // Stat 2: Capacity (Est / Design)
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "CAPACITY",
                            style = MaterialTheme.typography.labelSmall,
                            color = theme.textSecondary
                        )
                        val capText = when (healthState) {
                            is BatteryHealthCalculationState.Calculating -> "— / ${uiState.settings.designCapacityMah}"
                            is BatteryHealthCalculationState.Calibrated -> "${healthState.estimatedCapacityMah} / ${healthState.designCapacityMah}"
                        }
                        Text(
                            text = "$capText mAh",
                            style = MaterialTheme.typography.labelLarge,
                            color = theme.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = JetBrainsMonoFontFamily
                        )
                    }

                    // Divider
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(26.dp)
                            .background(theme.outline.copy(alpha = 0.5f))
                    )

                    // Stat 3: Charge Cycles & Sessions
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "CYCLES",
                            style = MaterialTheme.typography.labelSmall,
                            color = theme.textSecondary
                        )
                        Text(
                            text = String.format(Locale.US, "%.2f Cyc", uiState.totalRecordedCycles),
                            style = MaterialTheme.typography.labelLarge,
                            color = theme.secondaryAccent,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = JetBrainsMonoFontFamily
                        )
                    }
                }
            }
        }

        // 4. Deep Sleep & Standby Section ("make a section deep sleep stanby and make sure thy work in backround")
        item {
            DeepSleepStandbyCard(uiState = uiState)
        }
    }
}

@Composable
private fun DeepSleepStandbyCard(uiState: BatteryGuruUiState) {
    val theme = LocalAppVisualTheme.current
    val snap = uiState.liveSnapshot
    val hasStandby = snap.hasMeasuredStandbyData
    val deepSleepPct = snap.deepSleepPercent.coerceIn(0f, 100f)

    fun formatRealDuration(ms: Long): String {
        if (ms <= 0L) return "Calculating…"
        val totalSecs = ms / 1000L
        if (totalSecs < 60L) return "${totalSecs}s"
        val totalMins = totalSecs / 60L
        val hrs = totalMins / 60L
        val mins = totalMins % 60L
        return when {
            hrs > 0L && mins > 0L -> "${hrs}h ${mins}m"
            hrs > 0L -> "${hrs}h"
            else -> "${mins}m"
        }
    }

    val totalSessionTimeMs = (snap.realScreenOnTimeMs + snap.realBackgroundTimeMs).coerceAtLeast(1L)
    val screenRatio = if (snap.realScreenOnTimeMs + snap.realBackgroundTimeMs > 0L) {
        (snap.realScreenOnTimeMs.toFloat() / totalSessionTimeMs.toFloat()).coerceIn(0.05f, 0.95f)
    } else 0.5f
    val bgRatio = (1f - screenRatio).coerceIn(0.05f, 0.95f)

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = theme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, theme.outline.copy(alpha = 0.5f), RoundedCornerShape(22.dp))
            .testTag("deep_sleep_standby_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(theme.secondaryAccent.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Bedtime,
                            contentDescription = "Deep Sleep & Standby",
                            tint = theme.secondaryAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "DEEP SLEEP & STANDBY",
                            style = MaterialTheme.typography.labelSmall,
                            color = theme.secondaryAccent,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Auto-Reset: ${snap.sessionResetReason}",
                            style = MaterialTheme.typography.bodySmall,
                            color = theme.textSecondary
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(theme.surfaceElevated)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(theme.primaryAccent)
                    )
                    Text(
                        text = if (hasStandby && snap.standbyDrainMa > 0) {
                            String.format(Locale.US, "~%d mA • %.2f%%/h", snap.standbyDrainMa, snap.standbyDrainPercentPerHour)
                        } else {
                            "Standby: Calculating…"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = theme.primaryAccent,
                        fontFamily = JetBrainsMonoFontFamily
                    )
                }
            }

            // Dual-segment Real Screen Time vs Background/Standby Progress Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(CircleShape)
                    .background(theme.surfaceElevated)
            ) {
                Box(
                    modifier = Modifier
                        .weight(screenRatio)
                        .fillMaxHeight()
                        .background(theme.secondaryAccent)
                )
                Box(
                    modifier = Modifier
                        .weight(bgRatio)
                        .fillMaxHeight()
                        .background(theme.primaryAccent)
                )
            }

            // 3-Column Real Telemetry Row: Real Screen Time • Background Time • Deep Sleep
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(theme.surfaceElevated)
                    .border(1.dp, theme.outline.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "SCREEN TIME",
                        style = MaterialTheme.typography.labelSmall,
                        color = theme.textSecondary,
                        maxLines = 1
                    )
                    Text(
                        text = formatRealDuration(snap.realScreenOnTimeMs),
                        style = MaterialTheme.typography.labelMedium,
                        color = theme.secondaryAccent,
                        fontWeight = FontWeight.Bold,
                        fontFamily = JetBrainsMonoFontFamily,
                        maxLines = 1
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "BACKGROUND",
                        style = MaterialTheme.typography.labelSmall,
                        color = theme.textSecondary,
                        maxLines = 1
                    )
                    Text(
                        text = if (snap.realBackgroundTimeMs > 0L) {
                            formatRealDuration(snap.realBackgroundTimeMs)
                        } else {
                            "Calculating…"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = theme.primaryAccent,
                        fontWeight = FontWeight.Bold,
                        fontFamily = JetBrainsMonoFontFamily,
                        maxLines = 1
                    )
                }

                Column(
                    modifier = Modifier.weight(1.1f),
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = "DEEP SLEEP",
                        style = MaterialTheme.typography.labelSmall,
                        color = theme.textSecondary,
                        maxLines = 1
                    )
                    Text(
                        text = if (hasStandby) {
                            "${String.format(Locale.US, "%.1f%%", deepSleepPct)} (${formatRealDuration(snap.deepSleepTimeMs)})"
                        } else {
                            "Calculating…"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = theme.primaryAccent,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = JetBrainsMonoFontFamily,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun TelemetryMetricTile(
    icon: ImageVector,
    accentColor: Color,
    label: String,
    primaryValue: String,
    secondaryValue: String,
    modifier: Modifier = Modifier
) {
    val theme = LocalAppVisualTheme.current
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = theme.surface),
        modifier = modifier.border(1.dp, theme.outline.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(accentColor.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = accentColor,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = theme.textSecondary
                    )
                }
                Icon(
                    imageVector = Icons.Filled.Timeline,
                    contentDescription = "Trend",
                    tint = accentColor.copy(alpha = 0.75f),
                    modifier = Modifier.size(15.dp)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = primaryValue,
                style = MaterialTheme.typography.headlineSmall,
                color = theme.textPrimary,
                fontWeight = FontWeight.Bold,
                fontFamily = JetBrainsMonoFontFamily
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = secondaryValue,
                style = MaterialTheme.typography.bodySmall,
                color = theme.textSecondary
            )
        }
    }
}

/**
 * Interactive Live Telemetry Trend & Recorder Dialog when tapping any telemetry card
 * (Live Current mA, Voltage mV, Temperature °C, or Power Watts).
 */
@Composable
fun TelemetryTrendAndRecorderDialog(
    initialMetric: TelemetryMetricType,
    uiState: BatteryGuruUiState,
    onSelectMetric: (TelemetryMetricType) -> Unit,
    onDismiss: () -> Unit
) {
    val theme = LocalAppVisualTheme.current
    val snap = uiState.liveSnapshot
    val samples = uiState.thermalSamples

    val values: List<Float> = when (initialMetric) {
        TelemetryMetricType.CURRENT -> {
            if (samples.size >= 2) samples.map { it.currentMa.toFloat() }
            else List(6) { snap.currentNowMa.toFloat() }
        }
        TelemetryMetricType.VOLTAGE -> {
            if (samples.size >= 2) samples.map { it.voltageMv.toFloat() }
            else List(6) { snap.voltageMv.toFloat() }
        }
        TelemetryMetricType.TEMPERATURE -> {
            if (samples.size >= 2) samples.map { it.tempC }
            else List(6) { snap.temperatureC }
        }
        TelemetryMetricType.WATTS -> {
            if (samples.size >= 2) samples.map { it.powerWatts }
            else List(6) { snap.powerWatts }
        }
    }

    val minVal = values.minOrNull() ?: 0f
    val maxVal = values.maxOrNull() ?: 0f
    val avgVal = if (values.isNotEmpty()) values.average().toFloat() else 0f
    val liveVal = values.lastOrNull() ?: 0f

    fun formatValue(v: Float, metric: TelemetryMetricType): String {
        return when (metric) {
            TelemetryMetricType.CURRENT -> "${if (v >= 0) "+" else ""}${v.roundToInt()} mA"
            TelemetryMetricType.VOLTAGE -> "${v.roundToInt()} mV"
            TelemetryMetricType.TEMPERATURE -> String.format(Locale.US, "%.1f°C", v)
            TelemetryMetricType.WATTS -> String.format(Locale.US, "%.2f W", v)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .clip(RoundedCornerShape(26.dp))
                .border(1.dp, theme.outline.copy(alpha = 0.7f), RoundedCornerShape(26.dp))
                .testTag("telemetry_trend_dialog"),
            color = theme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.FiberManualRecord,
                            contentDescription = "Recording",
                            tint = theme.primaryAccent,
                            modifier = Modifier.size(14.dp)
                        )
                        Column {
                            Text(
                                text = "LIVE TELEMETRY RECORDER",
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.secondaryAccent,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${initialMetric.title} Trend",
                                style = MaterialTheme.typography.titleLarge,
                                color = theme.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(theme.surfaceElevated)
                            .testTag("close_trend_dialog_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close",
                            tint = theme.textPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Metric Selector Chips (Current / Voltage / Temp / Watts)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TelemetryMetricType.entries.forEach { metric ->
                        val selected = metric == initialMetric
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectMetric(metric) },
                            label = {
                                Text(
                                    text = metric.unit,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    fontFamily = JetBrainsMonoFontFamily
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = theme.primaryAccent.copy(alpha = 0.22f),
                                selectedLabelColor = theme.primaryAccent,
                                containerColor = theme.surfaceElevated,
                                labelColor = theme.textSecondary
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Live Waveform Trend Graph
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(165.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(theme.surfaceElevated)
                        .border(1.dp, theme.outline.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                        .padding(14.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height
                        if (w <= 10f || h <= 10f || values.isEmpty()) return@Canvas

                        val padRange = ((maxVal - minVal).coerceAtLeast(1f)) * 0.2f
                        val low = minVal - padRange
                        val high = maxVal + padRange
                        val span = (high - low).coerceAtLeast(1f)

                        fun yFor(v: Float): Float {
                            val norm = ((v - low) / span).coerceIn(0f, 1f)
                            return h - (norm * h * 0.82f) - (h * 0.09f)
                        }

                        for (i in 0..2) {
                            val gy = h * (i / 2f)
                            drawLine(
                                color = theme.outline.copy(alpha = 0.25f),
                                start = Offset(0f, gy),
                                end = Offset(w, gy),
                                strokeWidth = 1.dp.toPx()
                            )
                        }

                        val linePath = Path()
                        val fillPath = Path()
                        val stepX = w / (values.size - 1).coerceAtLeast(1)

                        values.forEachIndexed { idx, v ->
                            val x = idx * stepX
                            val y = yFor(v)
                            if (idx == 0) {
                                linePath.moveTo(x, y)
                                fillPath.moveTo(x, h)
                                fillPath.lineTo(x, y)
                            } else {
                                val prevX = (idx - 1) * stepX
                                val prevY = yFor(values[idx - 1])
                                val ctrlX = (prevX + x) / 2f
                                linePath.cubicTo(ctrlX, prevY, ctrlX, y, x, y)
                                fillPath.cubicTo(ctrlX, prevY, ctrlX, y, x, y)
                            }
                            if (idx == values.lastIndex) {
                                fillPath.lineTo(x, h)
                                fillPath.close()
                            }
                        }

                        drawPath(
                            path = fillPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    theme.primaryAccent.copy(alpha = 0.28f),
                                    Color.Transparent
                                )
                            )
                        )

                        drawPath(
                            path = linePath,
                            brush = Brush.horizontalGradient(
                                colors = listOf(theme.secondaryAccent, theme.primaryAccent)
                            ),
                            style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round)
                        )

                        val lastY = yFor(values.last())
                        drawCircle(
                            color = theme.primaryAccent,
                            radius = 4.5.dp.toPx(),
                            center = Offset(w, lastY)
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopStart),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "LIVE: ${formatValue(liveVal, initialMetric)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = theme.primaryAccent,
                            fontWeight = FontWeight.Bold,
                            fontFamily = JetBrainsMonoFontFamily
                        )
                        Text(
                            text = "${samples.size} samples recorded",
                            style = MaterialTheme.typography.labelSmall,
                            color = theme.textSecondary
                        )
                    }
                }

                // Min / Avg / Max Statistics Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(theme.surfaceElevated)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(horizontalAlignment = Alignment.Start) {
                        Text("MIN", style = MaterialTheme.typography.labelSmall, color = theme.textSecondary)
                        Text(
                            text = formatValue(minVal, initialMetric),
                            style = MaterialTheme.typography.labelLarge,
                            color = theme.textPrimary,
                            fontFamily = JetBrainsMonoFontFamily
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("AVERAGE", style = MaterialTheme.typography.labelSmall, color = theme.textSecondary)
                        Text(
                            text = formatValue(avgVal, initialMetric),
                            style = MaterialTheme.typography.labelLarge,
                            color = theme.secondaryAccent,
                            fontFamily = JetBrainsMonoFontFamily
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("PEAK", style = MaterialTheme.typography.labelSmall, color = theme.textSecondary)
                        Text(
                            text = formatValue(maxVal, initialMetric),
                            style = MaterialTheme.typography.labelLarge,
                            color = theme.primaryAccent,
                            fontFamily = JetBrainsMonoFontFamily
                        )
                    }
                }

                // Recent Recorded Telemetry Log Rows
                Text(
                    text = "RECENT RECORDED TELEMETRY",
                    style = MaterialTheme.typography.labelSmall,
                    color = theme.secondaryAccent,
                    fontWeight = FontWeight.Bold
                )

                val recentSlice: List<ThermalSampleEntity> = samples.takeLast(4).reversed()
                val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.US)

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    recentSlice.forEach { sample ->
                        val sign = if (sample.currentMa >= 0) "+" else ""
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(theme.surfaceElevated)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = timeFmt.format(Date(sample.timestampMs)),
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.textSecondary,
                                fontFamily = JetBrainsMonoFontFamily
                            )
                            Text(
                                text = "$sign${sample.currentMa} mA • ${sample.voltageMv} mV • ${
                                    String.format(Locale.US, "%.1f°C", sample.tempC)
                                } • ${String.format(Locale.US, "%.2fW", sample.powerWatts)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.textPrimary,
                                fontFamily = JetBrainsMonoFontFamily
                            )
                        }
                    }
                }
            }
        }
    }
}
