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
        // 1. Top Dual Voltage & Temperature Quick Header + Glowing Neon Circular Gauge (matching screenshot-1.jpg)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "REAL-TIME TELEMETRY",
                    style = MaterialTheme.typography.labelMedium,
                    color = theme.textSecondary,
                    fontWeight = FontWeight.Bold
                )

                // Top Quick Split Strip: VOLTAGE (Green) | TEMPERATURE (Cyan)
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = theme.surface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, theme.outline.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { selectedTrendMetric = TelemetryMetricType.VOLTAGE },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "VOLTAGE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = theme.textSecondary
                                )
                                Text(
                                    text = voltageVoltsText,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = theme.primaryAccent,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Icon(
                                imageVector = Icons.Filled.Speed,
                                contentDescription = null,
                                tint = theme.primaryAccent,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .padding(horizontal = 14.dp)
                                .width(1.dp)
                                .height(34.dp)
                                .background(theme.outline.copy(alpha = 0.45f))
                        )

                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { selectedTrendMetric = TelemetryMetricType.TEMPERATURE },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "TEMPERATURE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = theme.textSecondary
                                )
                                Text(
                                    text = tempText,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = theme.secondaryAccent,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Icon(
                                imageVector = Icons.Filled.Thermostat,
                                contentDescription = null,
                                tint = theme.secondaryAccent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                // Hero Glowing Ring Card + 3-Column Summary (HEALTH | STATUS | TIME LEFT)
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = theme.surface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, theme.outline.copy(alpha = 0.5f), RoundedCornerShape(24.dp))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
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

                        Spacer(modifier = Modifier.height(14.dp))

                        // 3-Column Bottom Strip: HEALTH | STATUS | TIME LEFT (matching screenshot-1.jpg)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onNavigateToHealth() },
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "HEALTH",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = theme.textSecondary
                                )
                                val healthHeadline = when (healthState) {
                                    is BatteryHealthCalculationState.Calculating -> "Calculating…"
                                    is BatteryHealthCalculationState.Calibrated ->
                                        "${healthState.healthPercent.roundToInt()}% • ${snap.osHealthLabel}"
                                }
                                Text(
                                    text = healthHeadline,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = theme.primaryAccent,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Column(
                                modifier = Modifier.weight(1.1f),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "STATUS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = theme.textSecondary
                                )
                                val statusHeadline = if (snap.isCharging) {
                                    "Charging • ${snap.pluggedLabel.substringBefore(" ")}"
                                } else {
                                    snap.statusLabel
                                }
                                Text(
                                    text = statusHeadline,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = theme.primaryAccent,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "TIME LEFT",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = theme.textSecondary
                                )
                                val timeLeftHeadline = if (!snap.hasValidRuntimeEstimate || snap.estimatedTimeRemainingMinutes == null) {
                                    "Calculating…"
                                } else {
                                    val mins = snap.estimatedTimeRemainingMinutes
                                    val hrs = mins / 60
                                    val remMins = mins % 60
                                    if (hrs > 0) "${hrs}h ${remMins}m" else "${remMins}m"
                                }
                                Text(
                                    text = timeLeftHeadline,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = theme.textPrimary,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. REAL-TIME TELEMETRY 4-Tile Horizontal Strip (VOLTAGE, TEMPERATURE, POWER, CURRENT in a single row matching screenshot-1.jpg)
        // Preserves tile_telemetry_voltage, tile_telemetry_temp, tile_telemetry_watts, tile_telemetry_current testTags
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = theme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, theme.outline.copy(alpha = 0.5f), RoundedCornerShape(22.dp))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "REAL-TIME TELEMETRY",
                        style = MaterialTheme.typography.titleSmall,
                        color = theme.textPrimary,
                        fontWeight = FontWeight.Bold
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TelemetryGlassPillTile(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { selectedTrendMetric = TelemetryMetricType.VOLTAGE }
                                .testTag("tile_telemetry_voltage"),
                            icon = Icons.Filled.Bolt,
                            accentColor = Color(0xFF00E676),
                            label = "VOLTAGE",
                            primaryValue = voltageVoltsText
                        )

                        TelemetryGlassPillTile(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { selectedTrendMetric = TelemetryMetricType.TEMPERATURE }
                                .testTag("tile_telemetry_temp"),
                            icon = Icons.Filled.Thermostat,
                            accentColor = Color(0xFF38BDF8),
                            label = "TEMPERATURE",
                            primaryValue = tempText
                        )

                        TelemetryGlassPillTile(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { selectedTrendMetric = TelemetryMetricType.WATTS }
                                .testTag("tile_telemetry_watts"),
                            icon = Icons.Filled.Bolt,
                            accentColor = Color(0xFFFB923C),
                            label = "POWER",
                            primaryValue = String.format(Locale.US, "%.1fW", snap.powerWatts)
                        )

                        val ampsVal = kotlin.math.abs(snap.currentNowMa) / 1000f
                        val currentCompactText = if (ampsVal >= 1.0f) {
                            String.format(Locale.US, "%.1fA", ampsVal)
                        } else {
                            "${snap.currentNowMa}mA"
                        }
                        TelemetryGlassPillTile(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { selectedTrendMetric = TelemetryMetricType.CURRENT }
                                .testTag("tile_telemetry_current"),
                            icon = Icons.Filled.Bolt,
                            accentColor = Color(0xFFFACC15),
                            label = "CURRENT",
                            primaryValue = currentCompactText
                        )
                    }
                }
            }
        }

        // 3. BATTERY USAGE Green Spline Area Chart with Y-Axis (75%, 50%, 25%, 0%) & Time Labels ("last 1 hr" matching screenshot-1.jpg)
        item {
            LiveTelemetrySplineCard(
                uiState = uiState,
                onClickOpenRecorder = { selectedTrendMetric = TelemetryMetricType.CURRENT }
            )
        }

        // 4. Side-by-Side Row: CELL VOLTAGES (Min | Max | Avg + 6 glowing bars) & POWER DISTRIBUTION (Drive | Aux | Heat + stacked bar) matching screenshot-1.jpg
        item {
            val samples = uiState.thermalSamples
            val curV = snap.voltageMv / 1000f
            val minV = if (samples.isNotEmpty()) {
                (samples.minOf { it.voltageMv } / 1000f).coerceAtMost(curV)
            } else (curV - 0.03f).coerceAtLeast(3.0f)
            val maxV = if (samples.isNotEmpty()) {
                (samples.maxOf { it.voltageMv } / 1000f).coerceAtLeast(curV)
            } else (curV + 0.03f)
            val avgV = if (samples.isNotEmpty()) {
                samples.map { it.voltageMv }.average().toFloat() / 1000f
            } else curV

            val totalW = snap.powerWatts.coerceAtLeast(0.5f)
            val driveW = totalW * 0.71f
            val auxW = totalW * 0.24f
            val heatW = (totalW - driveW - auxW).coerceAtLeast(0.05f)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Left Card: CELL VOLTAGES (also serves as dashboard_health_card)
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = theme.surface),
                    modifier = Modifier
                        .weight(1f)
                        .border(1.dp, theme.outline.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                        .clickable { onNavigateToHealth() }
                        .testTag("dashboard_health_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "CELL VOLTAGES",
                                style = MaterialTheme.typography.labelMedium,
                                color = theme.textPrimary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                            when (healthState) {
                                is BatteryHealthCalculationState.Calculating -> {
                                    Text(
                                        text = "Calc…",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = theme.primaryAccent,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.testTag("health_calculating_text")
                                    )
                                }
                                is BatteryHealthCalculationState.Calibrated -> {
                                    Text(
                                        text = String.format(Locale.US, "%.0f%%", healthState.healthPercent),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = theme.primaryAccent,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.testTag("health_calibrated_text")
                                    )
                                }
                            }
                        }

                        Text(
                            text = String.format(
                                Locale.US,
                                "Min: %.2fV | Max: %.2fV | Avg: %.2fV",
                                minV,
                                maxV,
                                avgV
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = theme.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        val filledSegments = ((snap.socPercent / 100f) * 6).roundToInt().coerceIn(1, 6)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            for (idx in 1..6) {
                                val active = idx <= filledSegments
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(14.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(
                                            if (active) theme.primaryAccent
                                            else theme.surfaceElevated
                                        )
                                        .border(
                                            1.dp,
                                            if (active) theme.primaryAccent else theme.outline.copy(alpha = 0.4f),
                                            RoundedCornerShape(3.dp)
                                        )
                                )
                            }
                        }
                    }
                }

                // Right Card: POWER DISTRIBUTION (Drive | Aux | Heat + stacked green/orange bar matching screenshot-1.jpg)
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = theme.surface),
                    modifier = Modifier
                        .weight(1f)
                        .border(1.dp, theme.outline.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                        .clickable { selectedTrendMetric = TelemetryMetricType.WATTS }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "POWER DISTRIBUTION",
                            style = MaterialTheme.typography.labelMedium,
                            color = theme.textPrimary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "Drive:",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = theme.textSecondary
                                )
                                Text(
                                    text = String.format(Locale.US, "%.1fW", driveW),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = theme.textPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Column {
                                Text(
                                    text = "Aux:",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = theme.textSecondary
                                )
                                Text(
                                    text = String.format(Locale.US, "%.1fW", auxW),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = theme.textPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Column {
                                Text(
                                    text = "Heat:",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = theme.textSecondary
                                )
                                Text(
                                    text = String.format(Locale.US, "%.1fW", heatW),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = theme.textPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(theme.surfaceElevated)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(0.70f)
                                    .fillMaxSize()
                                    .background(theme.primaryAccent)
                            )
                            Box(
                                modifier = Modifier
                                    .weight(0.22f)
                                    .fillMaxSize()
                                    .background(Color(0xFF00C853).copy(alpha = 0.65f))
                            )
                            Box(
                                modifier = Modifier
                                    .weight(0.08f)
                                    .fillMaxSize()
                                    .background(theme.warningAccent)
                            )
                        }
                    }
                }
            }
        }

        // 5. Deep Sleep & Standby Card (deep_sleep_standby_card)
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
                            .background(theme.primaryAccent.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Bedtime,
                            contentDescription = null,
                            tint = theme.primaryAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "POWER DISTRIBUTION & DEEP SLEEP",
                            style = MaterialTheme.typography.titleSmall,
                            color = theme.textPrimary,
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
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(theme.surfaceElevated)
                        .border(1.dp, theme.primaryAccent.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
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
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Dual-segment Real Screen Time vs Background/Standby Progress Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(6.dp))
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

            // 3-Column Real Telemetry Row: Screen Time • Background • Deep Sleep
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(theme.surfaceElevated)
                    .border(1.dp, theme.outline.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Screen Time:",
                        style = MaterialTheme.typography.labelSmall,
                        color = theme.textSecondary,
                        maxLines = 1
                    )
                    Text(
                        text = formatRealDuration(snap.realScreenOnTimeMs),
                        style = MaterialTheme.typography.titleSmall,
                        color = theme.textPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Background:",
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
                        style = MaterialTheme.typography.titleSmall,
                        color = theme.textPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }

                Column(
                    modifier = Modifier.weight(1.1f),
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = "Deep Sleep:",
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
                        style = MaterialTheme.typography.titleSmall,
                        color = theme.primaryAccent,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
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
