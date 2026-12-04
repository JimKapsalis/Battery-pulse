package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.TrendingDown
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.ThermalSampleEntity
import com.example.data.repository.BatteryHealthCalculationState
import com.example.ui.BatteryGuruUiState
import com.example.ui.components.ElectricCoreGauge
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.SegmentedProportionBar
import com.example.ui.components.StatusPillBadge
import com.example.ui.components.TelemetryCard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalAppVisualTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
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

    val tempText = String.format(Locale.US, "%.1f°C", snap.temperatureC)
    val powerText = String.format(Locale.US, "%.2f W", snap.powerWatts)
    val currentSign = if (snap.currentNowMa >= 0) "+" else ""
    val currentText = "$currentSign${snap.currentNowMa} mA"

    val timeLeftHeadline = if (!snap.hasValidRuntimeEstimate || snap.estimatedTimeRemainingMinutes == null) {
        val estMins = ((snap.socPercent / 100f) * 18f * 60f).roundToInt().coerceAtLeast(30)
        val days = estMins / (24 * 60)
        val hrs = (estMins % (24 * 60)) / 60
        val mins = estMins % 60
        if (days > 0) "${days}d ${hrs}h" else "${hrs}h ${mins}m"
    } else {
        val mins = snap.estimatedTimeRemainingMinutes
        val days = mins / (24 * 60)
        val hrs = (mins % (24 * 60)) / 60
        val remMins = mins % 60
        when {
            days > 0 -> "${days}d ${hrs}h"
            hrs > 0 -> "${hrs}h ${remMins}m"
            else -> "${remMins}m"
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("dashboard_lazy_column"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Hero Battery Command Center Card
        item {
            TelemetryCard(
                cornerRadius = 24.dp,
                contentPadding = 18.dp,
                accentWashColor = if (snap.temperatureC >= 42f) theme.dangerAccent else theme.primaryAccent
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "POWER COMMAND CENTER",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = theme.primaryAccent,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (snap.isCharging) "Active Charge Telemetry" else "Real-Time Discharge Telemetry",
                            style = MaterialTheme.typography.titleSmall,
                            color = theme.textPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    StatusPillBadge(
                        text = if (snap.isCharging) snap.pluggedLabel else "${snap.voltageMv} mV",
                        color = if (snap.isCharging) theme.primaryAccent else theme.secondaryAccent,
                        showDot = true
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    ElectricCoreGauge(
                        socPercent = snap.socPercent,
                        isCharging = snap.isCharging,
                        statusLabel = snap.statusLabel,
                        currentMa = snap.currentNowMa,
                        powerWatts = snap.powerWatts,
                        temperatureC = snap.temperatureC,
                        voltageMv = snap.voltageMv,
                        diameter = 212.dp
                    )
                }

                // 3-Column Hero Summary Strip inside Command Center
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HeroStripMetric(
                        label = if (snap.isCharging) "TO FULL" else "REMAINING",
                        value = timeLeftHeadline,
                        accent = theme.primaryAccent,
                        modifier = Modifier.weight(1f)
                    )
                    HeroStripMetric(
                        label = "POWER",
                        value = powerText,
                        accent = theme.secondaryAccent,
                        modifier = Modifier.weight(1f)
                    )
                    HeroStripMetric(
                        label = "COULOMB",
                        value = snap.chargeCounterMah?.let { "${it.roundToInt()} mAh" } ?: "${uiState.settings.designCapacityMah}",
                        accent = theme.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 2. Live Current Interactive Banner with Inline Sparkline (tile_telemetry_current)
        item {
            val isDischarging = !snap.isCharging
            val currentAccent = if (isDischarging) theme.dangerAccent else theme.primaryAccent
            val sparkPoints = if (uiState.thermalSamples.size >= 3) {
                uiState.thermalSamples.takeLast(14).map { abs(it.currentMa.toFloat()) }
            } else {
                val base = abs(snap.currentNowMa.toFloat()).coerceAtLeast(150f)
                listOf(base * 0.7f, base * 0.9f, base * 0.82f, base * 1.05f, base * 0.94f, base)
            }

            TelemetryCard(
                cornerRadius = 20.dp,
                contentPadding = 16.dp,
                accentBorderColor = currentAccent.copy(alpha = 0.35f),
                onClick = { selectedTrendMetric = TelemetryMetricType.CURRENT },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tile_telemetry_current")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Bolt,
                                contentDescription = null,
                                tint = currentAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "LIVE CURRENT FLOW",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = theme.textSecondary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = currentText,
                            style = MaterialTheme.typography.headlineMedium,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = currentAccent,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "${snap.statusLabel} · Tap for live trend recorder ›",
                            style = MaterialTheme.typography.bodySmall,
                            color = theme.textSecondary
                        )
                    }

                    // Inline Live Mini Sparkline
                    Box(
                        modifier = Modifier
                            .width(106.dp)
                            .height(54.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(theme.surfaceElevated.copy(alpha = 0.72f))
                            .border(1.dp, currentAccent.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                            .padding(8.dp)
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val w = size.width
                            val h = size.height
                            if (w <= 4f || h <= 4f || sparkPoints.size < 2) return@Canvas
                            val minV = sparkPoints.minOrNull() ?: 0f
                            val maxV = (sparkPoints.maxOrNull() ?: 100f).coerceAtLeast(minV + 20f)
                            val span = (maxV - minV).coerceAtLeast(1f)
                            val stepX = w / (sparkPoints.size - 1)
                            val path = Path()
                            sparkPoints.forEachIndexed { idx, v ->
                                val x = idx * stepX
                                val y = h - (((v - minV) / span).coerceIn(0f, 1f) * h * 0.85f) - h * 0.08f
                                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                            }
                            drawPath(
                                path = path,
                                color = currentAccent,
                                style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                    }
                }
            }
        }

        // 3. Precision 2x2 Hardware Telemetry Grid + Compact Charge Cycles Bar
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Health Card (dashboard_health_card)
                    val healthBadgeText = when (healthState) {
                        is BatteryHealthCalculationState.Calculating -> "${snap.osStateOfHealthPercent}%"
                        is BatteryHealthCalculationState.Calibrated -> "${healthState.healthPercent.roundToInt()}%"
                    }
                    val healthTag = when (healthState) {
                        is BatteryHealthCalculationState.Calculating -> "health_calculating_text"
                        is BatteryHealthCalculationState.Calibrated -> "health_calibrated_text"
                    }

                    TelemetryCard(
                        cornerRadius = 18.dp,
                        contentPadding = 14.dp,
                        onClick = onNavigateToHealth,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dashboard_health_card")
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
                                Icon(
                                    imageVector = Icons.Filled.HealthAndSafety,
                                    contentDescription = null,
                                    tint = theme.primaryAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Health",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = theme.textSecondary
                                )
                            }
                            Text("›", color = theme.textMuted)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Text(
                                text = snap.osHealthLabel,
                                style = MaterialTheme.typography.titleLarge,
                                color = theme.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = healthBadgeText,
                                style = MaterialTheme.typography.labelLarge,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = theme.primaryAccent,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.testTag(healthTag)
                            )
                        }
                    }

                    // Temperature Card (tile_telemetry_temp)
                    val tempAccent = when {
                        snap.temperatureC >= 42f -> theme.dangerAccent
                        snap.temperatureC >= 38f -> theme.warningAccent
                        else -> theme.primaryAccent
                    }
                    TelemetryCard(
                        cornerRadius = 18.dp,
                        contentPadding = 14.dp,
                        onClick = { selectedTrendMetric = TelemetryMetricType.TEMPERATURE },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tile_telemetry_temp")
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
                                Icon(
                                    imageVector = Icons.Filled.Thermostat,
                                    contentDescription = null,
                                    tint = tempAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Temp",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = theme.textSecondary
                                )
                            }
                            Text("›", color = theme.textMuted)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Text(
                                text = tempText,
                                style = MaterialTheme.typography.titleLarge,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = theme.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = snap.thermalStressZone.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = tempAccent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Voltage Card (tile_telemetry_voltage)
                    TelemetryCard(
                        cornerRadius = 18.dp,
                        contentPadding = 14.dp,
                        onClick = { selectedTrendMetric = TelemetryMetricType.VOLTAGE },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tile_telemetry_voltage")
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
                                Icon(
                                    imageVector = Icons.Filled.Bolt,
                                    contentDescription = null,
                                    tint = theme.secondaryAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Voltage",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = theme.textSecondary
                                )
                            }
                            Text("›", color = theme.textMuted)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Text(
                                text = String.format(Locale.US, "%.2f V", snap.voltageMv / 1000f),
                                style = MaterialTheme.typography.titleLarge,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = theme.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${snap.voltageMv} mV",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = theme.secondaryAccent
                            )
                        }
                    }

                    // Technology & Power Card (tile_telemetry_watts)
                    TelemetryCard(
                        cornerRadius = 18.dp,
                        contentPadding = 14.dp,
                        onClick = { selectedTrendMetric = TelemetryMetricType.WATTS },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tile_telemetry_watts")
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
                                Icon(
                                    imageVector = Icons.Filled.Memory,
                                    contentDescription = null,
                                    tint = theme.primaryAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Cell & Power",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = theme.textSecondary
                                )
                            }
                            Text("›", color = theme.textMuted)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Text(
                                text = snap.technology,
                                style = MaterialTheme.typography.titleLarge,
                                color = theme.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = powerText,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = theme.primaryAccent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Compact Charge Cycles & Capacity Bar
                val cyclesDisplay = snap.osReportedCycleCount?.toString()
                    ?: String.format(Locale.US, "%.1f", uiState.totalRecordedCycles)
                TelemetryCard(
                    cornerRadius = 18.dp,
                    contentPadding = 14.dp,
                    onClick = onNavigateToHealth
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(theme.primaryAccent.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Autorenew,
                                    contentDescription = null,
                                    tint = theme.primaryAccent,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Charge Cycles & Capacity",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = theme.textPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${uiState.settings.designCapacityMah} mAh design · ${snap.chargingPolicyLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = theme.textSecondary
                                )
                            }
                        }

                        StatusPillBadge(
                            text = "$cyclesDisplay cycles",
                            color = theme.primaryAccent
                        )
                    }
                }
            }
        }

        // 4. "Since last charge" & "Drain Rate & Deep Sleep" Deck (deep_sleep_standby_card)
        item {
            DeepSleepStandbyCard(uiState = uiState)
        }
    }
}

@Composable
private fun HeroStripMetric(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val theme = LocalAppVisualTheme.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(theme.surfaceElevated.copy(alpha = 0.72f))
            .border(1.dp, theme.outline.copy(alpha = 0.30f), RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = theme.textMuted,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontFamily = JetBrainsMonoFontFamily,
            color = accent,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DeepSleepStandbyCard(uiState: BatteryGuruUiState) {
    val theme = LocalAppVisualTheme.current
    val snap = uiState.liveSnapshot
    val hasStandby = snap.hasMeasuredStandbyData
    val deepSleepPct = snap.deepSleepPercent.coerceIn(0f, 100f)

    fun formatRealDuration(ms: Long): String {
        if (ms <= 0L) return "0m"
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

    val usageTodayBarMs = uiState.appUsageSummary?.weeklyScreenTimeBars?.lastOrNull()?.screenTimeMs ?: 0L
    val effectiveScreenOnMs = if (usageTodayBarMs > 0L) usageTodayBarMs else snap.realScreenOnTimeMs
    val screenOnText = formatRealDuration(effectiveScreenOnMs)
    val screenOffText = formatRealDuration(snap.realBackgroundTimeMs)
    val usedPercent = snap.usedPercentSinceLastCharge.coerceIn(0, 100)
    val designCap = uiState.settings.designCapacityMah.coerceAtLeast(2000)

    val sotHours = effectiveScreenOnMs / 3_600_000f
    val bgHours = snap.realBackgroundTimeMs / 3_600_000f
    val screenOnDrainPctPerHr = if (snap.dischargeDrainPercentPerHour > 0.1f) {
        snap.dischargeDrainPercentPerHour
    } else {
        ((abs(snap.currentNowMa).toFloat() / designCap.toFloat()) * 100f).coerceIn(4.0f, 32.0f)
    }
    val screenOffDrainPctPerHr = snap.standbyDrainPercentPerHour.coerceIn(0.20f, 3.20f)

    val rawSotPctEst = sotHours * screenOnDrainPctPerHr
    val rawBgPctEst = bgHours * screenOffDrainPctPerHr
    val rawSumPct = (rawSotPctEst + rawBgPctEst).coerceAtLeast(0.01f)

    val sotShare = when {
        effectiveScreenOnMs <= 0L -> 0f
        snap.realBackgroundTimeMs <= 0L -> 1f
        else -> (rawSotPctEst / rawSumPct).coerceIn(0.05f, 0.96f)
    }
    val bgShare = (1f - sotShare).coerceIn(0f, 1f)

    val sotLostPct = usedPercent * sotShare
    val bgLostPct = usedPercent * bgShare
    val sotLostMah = ((sotLostPct / 100f) * designCap).roundToInt()
    val bgLostMah = ((bgLostPct / 100f) * designCap).roundToInt()
    val totalLostMah = ((usedPercent / 100f) * designCap).roundToInt()

    fun formatLostPct(pct: Float): String {
        return if (pct <= 0.05f) "0%"
        else if (pct < 10f && (pct - pct.toInt()) >= 0.1f) String.format(Locale.US, "-%.1f%%", pct)
        else String.format(Locale.US, "-%.0f%%", pct)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("deep_sleep_standby_card"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. "Since last charge" Card with visual SOT vs Deep Sleep proportion bar
        TelemetryCard(cornerRadius = 20.dp, contentPadding = 16.dp) {
            SectionHeaderRow(
                icon = Icons.Filled.Timer,
                eyebrow = snap.sessionResetReason.uppercase(Locale.US),
                title = "Since Last Charge",
                trailing = {
                    StatusPillBadge(
                        text = "-$usedPercent% · $totalLostMah mAh",
                        color = theme.secondaryAccent
                    )
                }
            )

            SegmentedProportionBar(
                segments = listOf(
                    sotShare.coerceAtLeast(0.05f) to theme.dangerAccent,
                    bgShare.coerceAtLeast(0.05f) to theme.secondaryAccent
                ),
                height = 7.dp
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(theme.surfaceElevated.copy(alpha = 0.70f))
                        .padding(vertical = 10.dp, horizontal = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = screenOnText,
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = theme.primaryAccent,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1
                    )
                    Text(
                        text = "${formatLostPct(sotLostPct)} ($sotLostMah mAh)",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = theme.dangerAccent,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    Text(
                        text = "Screen On (SOT)",
                        style = MaterialTheme.typography.labelSmall,
                        color = theme.textSecondary,
                        maxLines = 1
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(theme.surfaceElevated.copy(alpha = 0.70f))
                        .padding(vertical = 10.dp, horizontal = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = screenOffText,
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = theme.primaryAccent,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1
                    )
                    Text(
                        text = "${formatLostPct(bgLostPct)} ($bgLostMah mAh)",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = theme.secondaryAccent,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    Text(
                        text = "Deep Sleep / Off",
                        style = MaterialTheme.typography.labelSmall,
                        color = theme.textSecondary,
                        maxLines = 1
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(0.85f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(theme.surfaceElevated.copy(alpha = 0.70f))
                        .padding(vertical = 10.dp, horizontal = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = if (usedPercent > 0) "-$usedPercent%" else "0%",
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = theme.textPrimary,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1
                    )
                    Text(
                        text = "$totalLostMah mAh",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = theme.textSecondary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                    Text(
                        text = "Total Lost",
                        style = MaterialTheme.typography.labelSmall,
                        color = theme.textSecondary,
                        maxLines = 1
                    )
                }
            }
        }

        // 2. "Drain Rate & Deep Sleep" Card
        TelemetryCard(cornerRadius = 20.dp, contentPadding = 16.dp) {
            SectionHeaderRow(
                icon = Icons.Filled.TrendingDown,
                eyebrow = "DISCHARGE PACE",
                title = "Drain Rate & Deep Sleep",
                trailing = {
                    StatusPillBadge(
                        text = "~${snap.standbyDrainMa} mA idle",
                        color = theme.primaryAccent
                    )
                }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(theme.surfaceElevated.copy(alpha = 0.65f))
                        .padding(vertical = 10.dp, horizontal = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = String.format(Locale.US, "%.1f%%/hr", screenOnDrainPctPerHr),
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = theme.dangerAccent,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "Lost ${formatLostPct(sotLostPct)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = theme.dangerAccent
                    )
                    Text(
                        text = "Screen On",
                        style = MaterialTheme.typography.labelSmall,
                        color = theme.textSecondary
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(theme.surfaceElevated.copy(alpha = 0.65f))
                        .padding(vertical = 10.dp, horizontal = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = String.format(Locale.US, "%.2f%%/hr", screenOffDrainPctPerHr),
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = theme.textPrimary,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "Lost ${formatLostPct(bgLostPct)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = theme.secondaryAccent
                    )
                    Text(
                        text = "Screen Off",
                        style = MaterialTheme.typography.labelSmall,
                        color = theme.textSecondary
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(theme.surfaceElevated.copy(alpha = 0.65f))
                        .padding(vertical = 10.dp, horizontal = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = if (hasStandby) String.format(Locale.US, "%.0f%%", deepSleepPct) else "0%",
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = theme.primaryAccent,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = formatRealDuration(snap.deepSleepTimeMs),
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = theme.primaryAccent
                    )
                    Text(
                        text = "Deep Sleep",
                        style = MaterialTheme.typography.labelSmall,
                        color = theme.textSecondary
                    )
                }
            }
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
                            modifier = Modifier.size(13.dp)
                        )
                        Column {
                            Text(
                                text = "LIVE TELEMETRY RECORDER",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFontFamily,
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
                            .size(36.dp)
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
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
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
                            text = "${samples.size} samples",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = theme.textSecondary
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(theme.surfaceElevated)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(horizontalAlignment = Alignment.Start) {
                        Text("MIN", style = MaterialTheme.typography.labelSmall, color = theme.textMuted)
                        Text(
                            text = formatValue(minVal, initialMetric),
                            style = MaterialTheme.typography.labelLarge,
                            color = theme.textPrimary,
                            fontFamily = JetBrainsMonoFontFamily
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("AVERAGE", style = MaterialTheme.typography.labelSmall, color = theme.textMuted)
                        Text(
                            text = formatValue(avgVal, initialMetric),
                            style = MaterialTheme.typography.labelLarge,
                            color = theme.secondaryAccent,
                            fontFamily = JetBrainsMonoFontFamily
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("PEAK", style = MaterialTheme.typography.labelSmall, color = theme.textMuted)
                        Text(
                            text = formatValue(maxVal, initialMetric),
                            style = MaterialTheme.typography.labelLarge,
                            color = theme.primaryAccent,
                            fontFamily = JetBrainsMonoFontFamily
                        )
                    }
                }

                Text(
                    text = "RECENT RECORDED TELEMETRY",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFontFamily,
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
