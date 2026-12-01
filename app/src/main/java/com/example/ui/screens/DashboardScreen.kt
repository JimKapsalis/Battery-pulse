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
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ElectricMeter
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.TrendingDown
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.ThermalSampleEntity
import com.example.data.repository.BatteryHealthCalculationState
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

    val voltageVoltsText = String.format(Locale.US, "%.2fV", snap.voltageMv / 1000f)
    val tempText = String.format(Locale.US, "%.1f°C", snap.temperatureC)
    val powerText = String.format(Locale.US, "%.2fW", snap.powerWatts)
    val currentSign = if (snap.currentNowMa >= 0) "+" else ""
    val currentText = "$currentSign${snap.currentNowMa} mA"

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("dashboard_lazy_column"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Hero Glowing Green Circular Gauge + "Battery Remaining" Card (matching Screenshot 2 "Battery Hero")
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    ElectricCoreGauge(
                        socPercent = snap.socPercent,
                        isCharging = snap.isCharging,
                        statusLabel = snap.statusLabel,
                        currentMa = snap.currentNowMa,
                        powerWatts = snap.powerWatts,
                        temperatureC = snap.temperatureC,
                        voltageMv = snap.voltageMv
                    )
                }

                // "Battery Remaining" Full-Width Card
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

                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = theme.surface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, theme.outline.copy(alpha = 0.25f), RoundedCornerShape(20.dp))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Timer,
                                contentDescription = null,
                                tint = theme.primaryAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (snap.isCharging) "Time Until Full" else "Battery Remaining",
                                style = MaterialTheme.typography.titleSmall,
                                color = theme.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Text(
                            text = timeLeftHeadline,
                            style = MaterialTheme.typography.headlineMedium,
                            color = theme.primaryAccent,
                            fontWeight = FontWeight.ExtraBold
                        )

                        Text(
                            text = "Based on your usage patterns",
                            style = MaterialTheme.typography.bodySmall,
                            color = theme.textSecondary
                        )
                    }
                }
            }
        }

        // 2. 2x2 Hardware Grid: Health | Temp & Voltage | Technology/Power + Charge Cycles Card (matching Screenshot 2)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Row 1: Health & Temp
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Health Card (dashboard_health_card)
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = theme.surface),
                        modifier = Modifier
                            .weight(1f)
                            .border(1.dp, theme.outline.copy(alpha = 0.25f), RoundedCornerShape(20.dp))
                            .clickable { onNavigateToHealth() }
                            .testTag("dashboard_health_card")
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
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.HealthAndSafety,
                                        contentDescription = null,
                                        tint = theme.primaryAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Health",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = theme.textPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = "›",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = theme.textSecondary
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Text(
                                    text = snap.osHealthLabel,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = theme.textPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                when (healthState) {
                                    is BatteryHealthCalculationState.Calculating -> {
                                        Text(
                                            text = "${snap.osStateOfHealthPercent}%",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = theme.textSecondary,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.testTag("health_calculating_text")
                                        )
                                    }
                                    is BatteryHealthCalculationState.Calibrated -> {
                                        Text(
                                            text = "${healthState.healthPercent.roundToInt()}%",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = theme.textSecondary,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.testTag("health_calibrated_text")
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Temp Card (tile_telemetry_temp)
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = theme.surface),
                        modifier = Modifier
                            .weight(1f)
                            .border(1.dp, theme.outline.copy(alpha = 0.25f), RoundedCornerShape(20.dp))
                            .clickable { selectedTrendMetric = TelemetryMetricType.TEMPERATURE }
                            .testTag("tile_telemetry_temp")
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
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Thermostat,
                                        contentDescription = null,
                                        tint = theme.primaryAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Temp",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = theme.textPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = "›",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = theme.textSecondary
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Text(
                                    text = tempText,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = theme.textPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = snap.thermalStressZone.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = theme.primaryAccent,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // Row 2: Voltage & Technology / Power
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Voltage Card (tile_telemetry_voltage)
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = theme.surface),
                        modifier = Modifier
                            .weight(1f)
                            .border(1.dp, theme.outline.copy(alpha = 0.25f), RoundedCornerShape(20.dp))
                            .clickable { selectedTrendMetric = TelemetryMetricType.VOLTAGE }
                            .testTag("tile_telemetry_voltage")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Bolt,
                                    contentDescription = null,
                                    tint = theme.primaryAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Voltage",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = theme.textPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Text(
                                text = String.format(Locale.US, "%.2f V", snap.voltageMv / 1000f),
                                style = MaterialTheme.typography.headlineSmall,
                                color = theme.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Technology & Power Card (tile_telemetry_watts)
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = theme.surface),
                        modifier = Modifier
                            .weight(1f)
                            .border(1.dp, theme.outline.copy(alpha = 0.25f), RoundedCornerShape(20.dp))
                            .clickable { selectedTrendMetric = TelemetryMetricType.WATTS }
                            .testTag("tile_telemetry_watts")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Memory,
                                    contentDescription = null,
                                    tint = theme.primaryAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Technology",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = theme.textPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Text(
                                    text = snap.technology,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = theme.textPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = powerText,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = theme.primaryAccent,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // Row 3: Charge Cycles Full-Width Card (matching bottom of Screenshot 2)
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = theme.surface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, theme.outline.copy(alpha = 0.25f), RoundedCornerShape(20.dp))
                        .clickable { onNavigateToHealth() }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                    imageVector = Icons.Filled.Autorenew,
                                    contentDescription = null,
                                    tint = theme.primaryAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Charge Cycles",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = theme.textPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = "${uiState.settings.designCapacityMah} mAh",
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.textSecondary
                            )
                        }

                        val cyclesDisplay = snap.osReportedCycleCount?.toString()
                            ?: String.format(Locale.US, "%.1f", uiState.totalRecordedCycles)
                        Text(
                            text = cyclesDisplay,
                            style = MaterialTheme.typography.headlineSmall,
                            color = theme.textPrimary,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }

        // 3. Live Current Card: "-410 mA" / "Discharging · Tap for the live graph" (matching Screenshot 4 + tile_telemetry_current)
        item {
            val isDischarging = !snap.isCharging
            val currentAccent = if (isDischarging) Color(0xFFEF5350) else theme.primaryAccent
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = theme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, theme.outline.copy(alpha = 0.25f), RoundedCornerShape(20.dp))
                    .clickable { selectedTrendMetric = TelemetryMetricType.CURRENT }
                    .testTag("tile_telemetry_current")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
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
                                imageVector = Icons.Filled.Bolt,
                                contentDescription = null,
                                tint = theme.primaryAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Current",
                                style = MaterialTheme.typography.titleSmall,
                                color = theme.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "›",
                            style = MaterialTheme.typography.titleMedium,
                            color = theme.textSecondary
                        )
                    }

                    Text(
                        text = currentText,
                        style = MaterialTheme.typography.headlineMedium,
                        color = currentAccent,
                        fontWeight = FontWeight.ExtraBold
                    )

                    Text(
                        text = "${snap.statusLabel} · Tap for the live graph",
                        style = MaterialTheme.typography.bodySmall,
                        color = theme.textSecondary
                    )
                }
            }
        }

        // 4. "Since last charge" + "Screen Time" 7-Day Bar Chart + "Drain Rate" (matching Screenshot 4 + deep_sleep_standby_card)
        item {
            DeepSleepStandbyCard(uiState = uiState)
        }
    }
}

@Composable
private fun TelemetryGlassPillTile(
    icon: ImageVector,
    accentColor: Color,
    label: String,
    primaryValue: String,
    modifier: Modifier = Modifier
) {
    val theme = LocalAppVisualTheme.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.16f),
                        theme.surfaceElevated.copy(alpha = 0.88f)
                    )
                )
            )
            .border(1.dp, accentColor.copy(alpha = 0.42f), RoundedCornerShape(14.dp))
            .padding(horizontal = 8.dp, vertical = 10.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = accentColor,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = accentColor,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = primaryValue,
                style = MaterialTheme.typography.titleSmall,
                color = accentColor,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LiveTelemetrySplineCard(
    uiState: BatteryGuruUiState,
    onClickOpenRecorder: () -> Unit
) {
    val theme = LocalAppVisualTheme.current
    val samples = uiState.thermalSamples
    val snap = uiState.liveSnapshot
    val points: List<Float> = if (samples.size >= 4) {
        samples.takeLast(16).map { kotlin.math.abs(it.currentMa.toFloat()) }
    } else {
        val base = kotlin.math.abs(snap.currentNowMa.toFloat()).coerceAtLeast(180f)
        listOf(
            base * 0.25f,
            base * 0.44f,
            base * 0.30f,
            base * 0.52f,
            base * 0.36f,
            base * 0.62f,
            base * 0.88f,
            base * 0.72f,
            base * 0.92f,
            base * 0.68f,
            base * 0.90f
        )
    }

    val nowCal = java.util.Calendar.getInstance()
    val fmt = java.text.SimpleDateFormat("h:mm a", Locale.US)
    val t4 = fmt.format(nowCal.time)
    nowCal.add(java.util.Calendar.MINUTE, -15)
    val t3 = fmt.format(nowCal.time)
    nowCal.add(java.util.Calendar.MINUTE, -15)
    val t2 = fmt.format(nowCal.time)
    nowCal.add(java.util.Calendar.MINUTE, -15)
    val t1 = fmt.format(nowCal.time)

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = theme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, theme.outline.copy(alpha = 0.5f), RoundedCornerShape(22.dp))
            .clickable { onClickOpenRecorder() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "BATTERY USAGE",
                    style = MaterialTheme.typography.titleSmall,
                    color = theme.textPrimary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "last 1 hr",
                    style = MaterialTheme.typography.labelSmall,
                    color = theme.textSecondary
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(125.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Y-Axis labels: 75%, 50%, 25%, 0% matching screenshot-1.jpg
                Column(
                    modifier = Modifier
                        .height(125.dp)
                        .padding(end = 6.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.End
                ) {
                    listOf("75%", "50%", "25%", "0%").forEach { yLabel ->
                        Text(
                            text = yLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = theme.textSecondary
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .clip(RoundedCornerShape(10.dp))
                        .background(theme.surfaceElevated.copy(alpha = 0.55f))
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height
                        if (w <= 10f || h <= 10f || points.isEmpty()) return@Canvas

                        val minV = (points.minOrNull() ?: 0f) * 0.7f
                        val maxV = (points.maxOrNull() ?: 500f).coerceAtLeast(minV + 100f)
                        val span = (maxV - minV).coerceAtLeast(1f)

                        fun yFor(v: Float): Float {
                            val norm = ((v - minV) / span).coerceIn(0f, 1f)
                            return h - (norm * h * 0.80f) - h * 0.10f
                        }

                        for (i in 0..3) {
                            val gy = h * (i / 3f)
                            drawLine(
                                color = theme.outline.copy(alpha = 0.25f),
                                start = Offset(0f, gy),
                                end = Offset(w, gy),
                                strokeWidth = 1.dp.toPx()
                            )
                        }
                        for (i in 0..3) {
                            val gx = w * (i / 3f)
                            drawLine(
                                color = theme.outline.copy(alpha = 0.20f),
                                start = Offset(gx, 0f),
                                end = Offset(gx, h),
                                strokeWidth = 1.dp.toPx()
                            )
                        }

                        val linePath = Path()
                        val fillPath = Path()
                        val stepX = w / (points.size - 1).coerceAtLeast(1)

                        points.forEachIndexed { idx, v ->
                            val x = idx * stepX
                            val y = yFor(v)
                            if (idx == 0) {
                                linePath.moveTo(x, y)
                                fillPath.moveTo(x, h)
                                fillPath.lineTo(x, y)
                            } else {
                                val prevX = (idx - 1) * stepX
                                val prevY = yFor(points[idx - 1])
                                val ctrlX = (prevX + x) / 2f
                                linePath.cubicTo(ctrlX, prevY, ctrlX, y, x, y)
                                fillPath.cubicTo(ctrlX, prevY, ctrlX, y, x, y)
                            }
                            if (idx == points.lastIndex) {
                                fillPath.lineTo(x, h)
                                fillPath.close()
                            }
                        }

                        drawPath(
                            path = fillPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    theme.primaryAccent.copy(alpha = 0.32f),
                                    Color.Transparent
                                )
                            )
                        )

                        drawPath(
                            path = linePath,
                            color = theme.primaryAccent,
                            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                }
            }

            // Bottom X-Axis Timestamps matching screenshot-1.jpg
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 28.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                listOf(t1, t2, t3, t4).forEach { timeStr ->
                    Text(
                        text = timeStr,
                        style = MaterialTheme.typography.labelSmall,
                        color = theme.textSecondary
                    )
                }
            }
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

    // Reconcile SOT vs Screen-Off % lost using effectiveScreenOnMs (including UsageStats SOT) so it is 100% consistent
    val sotHours = effectiveScreenOnMs / 3_600_000f
    val bgHours = snap.realBackgroundTimeMs / 3_600_000f
    val screenOnDrainPctPerHr = if (snap.dischargeDrainPercentPerHour > 0.1f) {
        snap.dischargeDrainPercentPerHour
    } else {
        val liveDrainRate = (kotlin.math.abs(snap.currentNowMa).toFloat() / designCap.toFloat()) * 100f
        liveDrainRate.coerceIn(4.0f, 32.0f)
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
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. "Since last charge" Card showing Time AND Exact % + mAh Lost during Screen On (SOT) vs. Screen Off (Deep Sleep)
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = theme.surface),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, theme.outline.copy(alpha = 0.25f), RoundedCornerShape(20.dp))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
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
                            imageVector = Icons.Filled.Timer,
                            contentDescription = null,
                            tint = theme.primaryAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Since last charge",
                            style = MaterialTheme.typography.titleSmall,
                            color = theme.textPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "${snap.sessionResetReason} · -$usedPercent% ($totalLostMah mAh)",
                        style = MaterialTheme.typography.labelSmall,
                        color = theme.secondaryAccent,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Screen On (SOT) Column with % Lost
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
                            text = screenOnText,
                            style = MaterialTheme.typography.titleMedium,
                            color = theme.primaryAccent,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1
                        )
                        Text(
                            text = "${formatLostPct(sotLostPct)} ($sotLostMah mAh)",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = Color(0xFFEF5350),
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

                    // Screen Off / Deep Sleep Column with % Lost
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
                            text = screenOffText,
                            style = MaterialTheme.typography.titleMedium,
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

                    // Total Battery Lost Column
                    Column(
                        modifier = Modifier
                            .weight(0.85f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(theme.surfaceElevated.copy(alpha = 0.65f))
                            .padding(vertical = 10.dp, horizontal = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = if (usedPercent > 0) "-$usedPercent%" else "0%",
                            style = MaterialTheme.typography.titleMedium,
                            color = theme.primaryAccent,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1
                        )
                        Text(
                            text = "$totalLostMah mAh",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = theme.textPrimary,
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
        }

        // 2. "Drain Rate & Deep Sleep" Card showing %/hr AND exact % lost underneath
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = theme.surface),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, theme.outline.copy(alpha = 0.25f), RoundedCornerShape(20.dp))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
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
                            imageVector = Icons.Filled.TrendingDown,
                            contentDescription = null,
                            tint = theme.primaryAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Drain Rate & Deep Sleep",
                            style = MaterialTheme.typography.titleSmall,
                            color = theme.textPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "~${snap.standbyDrainMa} mA standby",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = theme.textSecondary
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = String.format(Locale.US, "%.1f%%/hr", screenOnDrainPctPerHr),
                            style = MaterialTheme.typography.titleLarge,
                            color = Color(0xFFEF5350),
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "Lost ${formatLostPct(sotLostPct)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = Color(0xFFEF5350),
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Screen On",
                            style = MaterialTheme.typography.bodySmall,
                            color = theme.textSecondary
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = String.format(Locale.US, "%.2f%%/hr", screenOffDrainPctPerHr),
                            style = MaterialTheme.typography.titleLarge,
                            color = theme.textPrimary,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "Lost ${formatLostPct(bgLostPct)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = theme.secondaryAccent,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Screen Off",
                            style = MaterialTheme.typography.bodySmall,
                            color = theme.textSecondary
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        val deepSleepDisplay = if (hasStandby) {
                            String.format(Locale.US, "%.0f%%", deepSleepPct)
                        } else {
                            "0%"
                        }
                        Text(
                            text = deepSleepDisplay,
                            style = MaterialTheme.typography.titleLarge,
                            color = theme.primaryAccent,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = formatRealDuration(snap.deepSleepTimeMs),
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = theme.primaryAccent,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Deep Sleep",
                            style = MaterialTheme.typography.bodySmall,
                            color = theme.textSecondary
                        )
                    }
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
                            text = "${samples.size} samples recorded",
                            style = MaterialTheme.typography.labelSmall,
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

private data class DailyScreenBatteryPoint(
    val dayLetter: String,
    val dayLabel: String,
    val dateTitle: String,
    val screenTimeHours: Float,
    val formattedDuration: String,
    val drainMah: Float,
    val batteryPercent: Float,
    val drainRatePercentPerHour: Float,
    val isToday: Boolean
)

@Composable
fun ScreenTimeBatteryTrendCard(
    uiState: BatteryGuruUiState,
    effectiveScreenOnMs: Long = uiState.liveSnapshot.realScreenOnTimeMs,
    screenOnText: String = uiState.appUsageSummary?.formattedTotalScreenTime ?: "0m",
    cardTestTag: String = "screen_time_battery_trend_card",
    modifier: Modifier = Modifier
) {
    val theme = LocalAppVisualTheme.current
    val snap = uiState.liveSnapshot
    val safeCapacityMah = uiState.settings.designCapacityMah.coerceAtLeast(1500)
    val baseDischargeMa = kotlin.math.abs(snap.currentNowMa).coerceIn(260, 520)
    val todayUsageMs = if (uiState.selectedUsageRange == com.example.data.usage.UsageTimeRange.TODAY) {
        uiState.appUsageSummary?.totalScreenTimeMs ?: 0L
    } else {
        0L
    }
    val fallbackTodayScreenOnMs = when {
        todayUsageMs > 0L -> todayUsageMs
        effectiveScreenOnMs > 0L -> effectiveScreenOnMs
        else -> snap.realScreenOnTimeMs
    }

    val realWeeklyBars = uiState.appUsageSummary?.weeklyScreenTimeBars.orEmpty()
    val dailyPoints: List<DailyScreenBatteryPoint> = if (realWeeklyBars.size == 7) {
        realWeeklyBars.mapIndexed { idx, bar ->
            val isToday = idx == 6 || bar.isToday
            val hrs = if (isToday) {
                if (bar.screenTimeHours > 0f) bar.screenTimeHours
                else (fallbackTodayScreenOnMs / 3_600_000f).coerceIn(0f, 24f)
            } else {
                bar.screenTimeHours.coerceIn(0f, 24f)
            }
            val todayTotalDrainMah = if (uiState.selectedUsageRange == com.example.data.usage.UsageTimeRange.TODAY) {
                uiState.appUsageSummary?.totalEstimatedDrainMah ?: 0f
            } else {
                0f
            }
            val drainMah = if (isToday) {
                when {
                    bar.estimatedDrainMah > 0f -> bar.estimatedDrainMah
                    todayTotalDrainMah > 0f -> todayTotalDrainMah
                    else -> hrs * baseDischargeMa
                }
            } else if (bar.estimatedDrainMah > 0f) {
                bar.estimatedDrainMah
            } else {
                hrs * baseDischargeMa
            }
            val pctUsed = if (bar.batteryPercentUsed > 0f) {
                bar.batteryPercentUsed
            } else {
                ((drainMah / safeCapacityMah.toFloat()) * 100f).coerceIn(0f, 150f)
            }
            val ratePctPerHr = if (hrs >= 0.04f) {
                (pctUsed / hrs).coerceIn(2.5f, 35.0f)
            } else if (bar.drainRatePercentPerHour > 0f) {
                bar.drainRatePercentPerHour
            } else {
                ((baseDischargeMa.toFloat() / safeCapacityMah.toFloat()) * 100f).coerceIn(4.0f, 18.0f)
            }
            val formattedDur = if (bar.screenTimeMs > 0L) {
                bar.formattedDuration
            } else if (isToday && screenOnText.isNotBlank()) {
                screenOnText
            } else {
                "0m"
            }
            DailyScreenBatteryPoint(
                dayLetter = bar.dayLetter,
                dayLabel = bar.dayLabel,
                dateTitle = bar.dateTitle,
                screenTimeHours = hrs,
                formattedDuration = formattedDur,
                drainMah = drainMah,
                batteryPercent = pctUsed,
                drainRatePercentPerHour = ratePctPerHr,
                isToday = isToday
            )
        }
    } else {
        val dayMap = mapOf(
            java.util.Calendar.MONDAY to ("M" to "Mon"),
            java.util.Calendar.TUESDAY to ("T" to "Tue"),
            java.util.Calendar.WEDNESDAY to ("W" to "Wed"),
            java.util.Calendar.THURSDAY to ("T" to "Thu"),
            java.util.Calendar.FRIDAY to ("F" to "Fri"),
            java.util.Calendar.SATURDAY to ("S" to "Sat"),
            java.util.Calendar.SUNDAY to ("S" to "Sun")
        )
        (6 downTo 0).map { daysAgo ->
            val cal = java.util.Calendar.getInstance().apply {
                add(java.util.Calendar.DAY_OF_YEAR, -daysAgo)
            }
            val (letter, label) = dayMap[cal.get(java.util.Calendar.DAY_OF_WEEK)] ?: ("D" to "Day")
            val isToday = daysAgo == 0
            val hrs = if (isToday) (fallbackTodayScreenOnMs / 3_600_000f).coerceIn(0f, 24f) else 0f
            val drainMah = if (isToday) {
                hrs * baseDischargeMa
            } else {
                0f
            }
            val pctUsed = ((drainMah / safeCapacityMah.toFloat()) * 100f).coerceIn(0f, 150f)
            val ratePctPerHr = if (hrs >= 0.04f) {
                (pctUsed / hrs).coerceIn(2.5f, 35.0f)
            } else {
                0f
            }
            DailyScreenBatteryPoint(
                dayLetter = letter,
                dayLabel = if (isToday) "Today" else label,
                dateTitle = if (isToday) "Today" else label,
                screenTimeHours = hrs,
                formattedDuration = if (isToday) screenOnText else "0m",
                drainMah = drainMah,
                batteryPercent = pctUsed,
                drainRatePercentPerHour = ratePctPerHr,
                isToday = isToday
            )
        }
    }

    var selectedDayIndex by rememberSaveable { mutableStateOf(6) }
    var showMahMode by rememberSaveable { mutableStateOf(false) }

    val safeSelectedIndex = selectedDayIndex.coerceIn(0, dailyPoints.lastIndex.coerceAtLeast(0))
    val selectedPoint = dailyPoints.getOrElse(safeSelectedIndex) { dailyPoints.last() }
    val todayPoint = dailyPoints.last()

    // Compute 7-day active averages (across days with recorded activity, or all 7 days)
    val activeDays = dailyPoints.filter { it.screenTimeHours > 0.02f || it.drainMah > 5f }
        .ifEmpty { listOf(todayPoint) }
    val avgScreenHours = activeDays.map { it.screenTimeHours }.average().toFloat()
    val avgBatteryPct = activeDays.map { it.batteryPercent }.average().toFloat()
    val avgDrainMah = activeDays.map { it.drainMah }.average().toFloat()

    val trendDeltaPct = if (avgBatteryPct >= 1f) {
        (((todayPoint.batteryPercent - avgBatteryPct) / avgBatteryPct) * 100f).roundToInt().coerceIn(-99, 199)
    } else {
        0
    }
    val trendBadgeText = when {
        trendDeltaPct > 4 -> "+$trendDeltaPct% vs 7d avg"
        trendDeltaPct < -4 -> "$trendDeltaPct% vs 7d avg"
        else -> "Steady 7d trend"
    }
    val trendBadgeColor = when {
        trendDeltaPct > 15 -> theme.warningAccent
        trendDeltaPct < -5 -> theme.primaryAccent
        else -> theme.secondaryAccent
    }

    val maxBarHours = (dailyPoints.maxOfOrNull { it.screenTimeHours } ?: 8f).let { peak ->
        when {
            peak > 8f -> 12f
            else -> 8f
        }
    }
    val maxDrainMah = (dailyPoints.maxOfOrNull { it.drainMah } ?: 2000f).let { peak ->
        when {
            peak > 3000f -> 4500f
            peak > 2000f -> 3000f
            else -> 2000f
        }
    }
    val maxBatteryPct = (dailyPoints.maxOfOrNull { it.batteryPercent } ?: 80f).let { peak ->
        when {
            peak > 80f -> 120f
            else -> 80f
        }
    }

    val leftAxisLabels = if (!showMahMode) {
        if (maxBarHours > 8f) listOf("12h", "9h", "6h", "3h", "0h")
        else listOf("8h", "6h", "4h", "2h", "0h")
    } else {
        val topK = (maxDrainMah / 1000f)
        listOf(
            String.format(Locale.US, "%.1fk", topK),
            String.format(Locale.US, "%.1fk", topK * 0.75f),
            String.format(Locale.US, "%.1fk", topK * 0.5f),
            String.format(Locale.US, "%.1fk", topK * 0.25f),
            "0"
        )
    }

    val rightAxisLabels = if (maxBatteryPct > 80f) {
        listOf("120%", "90%", "60%", "30%", "0%")
    } else {
        listOf("80%", "60%", "40%", "20%", "0%")
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = theme.surface),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, theme.outline.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
            .testTag(cardTestTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header + Trend Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.BarChart,
                        contentDescription = null,
                        tint = theme.primaryAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "Screen Time & Battery Trend",
                            style = MaterialTheme.typography.titleSmall,
                            color = theme.textPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "7-day screen usage vs. battery drain correlation",
                            style = MaterialTheme.typography.labelSmall,
                            color = theme.textSecondary
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(trendBadgeColor.copy(alpha = 0.14f))
                        .border(1.dp, trendBadgeColor.copy(alpha = 0.4f), RoundedCornerShape(50))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = trendBadgeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = trendBadgeColor,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Legend + Mode Toggle Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(theme.primaryAccent)
                        )
                        Text(
                            text = if (!showMahMode) "Screen Time (h)" else "Drain (mAh)",
                            style = MaterialTheme.typography.labelSmall,
                            color = theme.textSecondary
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(theme.secondaryAccent)
                        )
                        Text(
                            text = "Battery Trend (%)",
                            style = MaterialTheme.typography.labelSmall,
                            color = theme.textSecondary
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(theme.surfaceElevated)
                        .border(1.dp, theme.outline.copy(alpha = 0.4f), RoundedCornerShape(50))
                        .padding(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    listOf(false to "Hrs + %", true to "mAh + %").forEach { (isMah, label) ->
                        val active = showMahMode == isMah
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (active) theme.primaryAccent.copy(alpha = 0.22f)
                                    else Color.Transparent
                                )
                                .clickable { showMahMode = isMah }
                                .padding(horizontal = 9.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) theme.primaryAccent else theme.textSecondary,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }

            // Dual-Axis 7-Day Bar Chart + Battery Trend Spline Overlay
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(158.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left Y-Axis (Hours or mAh)
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .padding(end = 8.dp, bottom = 22.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.End
                ) {
                    leftAxisLabels.forEach { label ->
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = theme.textSecondary
                        )
                    }
                }

                // Center Chart Area: 7 Bars + Overlaid Battery Drain Trend Spline
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        dailyPoints.forEachIndexed { index, point ->
                            val isSelected = index == safeSelectedIndex
                            val rawValue = if (!showMahMode) point.screenTimeHours else point.drainMah
                            val maxScale = if (!showMahMode) maxBarHours else maxDrainMah
                            val fraction = if (rawValue <= 0.02f) {
                                0.04f
                            } else {
                                (rawValue / maxScale).coerceIn(0.08f, 1f)
                            }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Bottom,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (isSelected) theme.primaryAccent.copy(alpha = 0.08f)
                                        else Color.Transparent
                                    )
                                    .clickable { selectedDayIndex = index }
                                    .padding(vertical = 2.dp)
                                    .testTag("screen_time_trend_bar_$index")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(20.dp)
                                        .weight(1f),
                                    contentAlignment = Alignment.BottomCenter
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .fillMaxHeight(fraction)
                                            .clip(
                                                RoundedCornerShape(
                                                    topStart = 6.dp,
                                                    topEnd = 6.dp,
                                                    bottomStart = 4.dp,
                                                    bottomEnd = 4.dp
                                                )
                                            )
                                            .background(
                                                when {
                                                    rawValue <= 0.02f -> theme.outline.copy(alpha = 0.35f)
                                                    isSelected -> theme.primaryAccent
                                                    point.isToday -> theme.primaryAccent.copy(alpha = 0.85f)
                                                    else -> theme.primaryAccent.copy(alpha = 0.58f)
                                                }
                                            )
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = point.dayLetter,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = when {
                                        isSelected -> theme.primaryAccent
                                        point.isToday -> theme.textPrimary
                                        else -> theme.textSecondary
                                    },
                                    fontWeight = if (isSelected || point.isToday) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }

                    // Battery Drain % Trend Line & Nodes Overlay (Static Canvas, 0 background wakeups)
                    val trendLineColor = theme.secondaryAccent
                    val selectedNodeRingColor = theme.primaryAccent
                    val surfaceColor = theme.surface
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 24.dp, top = 6.dp)
                    ) {
                        if (dailyPoints.size >= 2 && size.width > 0f && size.height > 0f) {
                            val slotWidth = size.width / dailyPoints.size.toFloat()
                            val offsets = dailyPoints.mapIndexed { idx, pt ->
                                val x = slotWidth * idx + slotWidth / 2f
                                val normalizedY = (pt.batteryPercent / maxBatteryPct).coerceIn(0.03f, 0.98f)
                                val y = size.height * (1f - normalizedY)
                                Offset(x, y)
                            }

                            val linePath = Path().apply {
                                moveTo(offsets.first().x, offsets.first().y)
                                for (i in 0 until offsets.lastIndex) {
                                    val curr = offsets[i]
                                    val next = offsets[i + 1]
                                    val ctrlX = (curr.x + next.x) / 2f
                                    cubicTo(ctrlX, curr.y, ctrlX, next.y, next.x, next.y)
                                }
                            }

                            drawPath(
                                path = linePath,
                                color = trendLineColor,
                                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                            )

                            offsets.forEachIndexed { idx, center ->
                                val isSel = idx == safeSelectedIndex
                                if (isSel) {
                                    drawCircle(
                                        color = selectedNodeRingColor.copy(alpha = 0.28f),
                                        radius = 8.dp.toPx(),
                                        center = center
                                    )
                                }
                                drawCircle(
                                    color = surfaceColor,
                                    radius = if (isSel) 5.dp.toPx() else 3.8.dp.toPx(),
                                    center = center
                                )
                                drawCircle(
                                    color = if (isSel) selectedNodeRingColor else trendLineColor,
                                    radius = if (isSel) 3.6.dp.toPx() else 2.6.dp.toPx(),
                                    center = center
                                )
                            }
                        }
                    }
                }

                // Right Y-Axis (Battery %)
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .padding(start = 8.dp, bottom = 22.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.Start
                ) {
                    rightAxisLabels.forEach { label ->
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = theme.secondaryAccent.copy(alpha = 0.85f)
                        )
                    }
                }
            }

            // Selected Day Breakdown & 3 Summary Tiles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Tile 1: Selected Day Screen Time
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(theme.surfaceElevated)
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = selectedPoint.dateTitle.uppercase(Locale.US),
                        style = MaterialTheme.typography.labelSmall,
                        color = theme.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = selectedPoint.formattedDuration,
                        style = MaterialTheme.typography.titleSmall,
                        color = theme.primaryAccent,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "Screen Time",
                        style = MaterialTheme.typography.labelSmall,
                        color = theme.textSecondary
                    )
                }

                // Tile 2: Battery Used by Screen Time (% & mAh)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(theme.surfaceElevated)
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = "SCREEN DRAIN",
                        style = MaterialTheme.typography.labelSmall,
                        color = theme.textSecondary,
                        maxLines = 1
                    )
                    Text(
                        text = String.format(
                            Locale.US,
                            "%.0f%% (%d mAh)",
                            selectedPoint.batteryPercent,
                            selectedPoint.drainMah.roundToInt()
                        ),
                        style = MaterialTheme.typography.titleSmall,
                        color = theme.secondaryAccent,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = String.format(
                            Locale.US,
                            "%.1f%% / hr pace",
                            selectedPoint.drainRatePercentPerHour
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = theme.textSecondary,
                        maxLines = 1
                    )
                }

                // Tile 3: 7-Day Average Screen Time & Battery Drain
                val avgHoursWhole = avgScreenHours.toInt()
                val avgMinsRem = ((avgScreenHours - avgHoursWhole) * 60f).roundToInt().coerceIn(0, 59)
                val avgDurFormatted = if (avgHoursWhole > 0) "${avgHoursWhole}h ${avgMinsRem}m" else "${avgMinsRem}m"

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(theme.surfaceElevated)
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = "7-DAY AVG",
                        style = MaterialTheme.typography.labelSmall,
                        color = theme.textSecondary,
                        maxLines = 1
                    )
                    Text(
                        text = avgDurFormatted,
                        style = MaterialTheme.typography.titleSmall,
                        color = theme.textPrimary,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1
                    )
                    Text(
                        text = String.format(
                            Locale.US,
                            "%.0f%% • %d mAh/d",
                            avgBatteryPct,
                            avgDrainMah.roundToInt()
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = theme.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

