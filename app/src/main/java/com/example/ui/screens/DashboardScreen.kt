package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ThermalSampleEntity
import com.example.data.repository.BatteryHealthCalculationState
import com.example.data.telemetry.BatteryLossCalculator
import com.example.ui.BatteryGuruUiState
import com.example.ui.components.ElectricCoreGauge
import com.example.ui.components.GlassModalSheetDialog
import com.example.ui.components.RollingTelemetryText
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
    onNavigateToDeepSleep: () -> Unit = {},
    onNavigateToSettings: () -> Unit,
    onHeroCollapsedChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val theme = LocalAppVisualTheme.current
    val snap = uiState.liveSnapshot
    val healthState = uiState.healthState
    var selectedTrendMetric by rememberSaveable { mutableStateOf<TelemetryMetricType?>(null) }

    val listState = rememberLazyListState()
    val isHeroCollapsed by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 260
        }
    }
    LaunchedEffect(isHeroCollapsed) {
        onHeroCollapsedChange(isHeroCollapsed)
    }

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

    fun formatCompactDurationMinutes(totalMinutes: Int): String {
        val safe = totalMinutes.coerceAtLeast(0)
        val days = safe / (24 * 60)
        val hrs = (safe % (24 * 60)) / 60
        val remMins = safe % 60
        return when {
            days > 0 -> "${days}d ${hrs}h"
            hrs > 0 -> "${hrs}h ${remMins}m"
            else -> "${remMins}m"
        }
    }

    val designCapMah = uiState.settings.designCapacityMah.coerceAtLeast(2000)
    val remainingMah = snap.chargeCounterMah?.takeIf { it > 100f }
        ?: (designCapMah * (snap.socPercent.coerceIn(0, 100) / 100f))

    // AccuBattery-style 3-mode runtime projections (Screen On / Combined / Standby OR To Limit / To Full / Speed)
    val screenOnRateMa = (if (!snap.isCharging && abs(snap.currentNowMa) >= 120) {
        abs(snap.currentNowMa).toFloat()
    } else {
        designCapMah * (snap.dischargeDrainPercentPerHour.coerceIn(7f, 22f) / 100f)
    }).coerceIn(180f, 2200f)
    val standbyRateMa = snap.standbyDrainMa.takeIf { it >= 12 }?.toFloat()
        ?: (designCapMah * (snap.standbyDrainPercentPerHour.coerceIn(0.35f, 2.2f) / 100f)).coerceIn(15f, 140f)
    val screenOnEstMins = ((remainingMah / screenOnRateMa) * 60f).roundToInt().coerceIn(5, 24 * 60)
    val standbyEstMins = ((remainingMah / standbyRateMa) * 60f).roundToInt().coerceIn(30, 14 * 24 * 60)

    val timeLeftHeadline = when {
        snap.isCharging && snap.socPercent >= 100 -> "Full"
        !snap.hasValidRuntimeEstimate || snap.estimatedTimeRemainingMinutes == null -> {
            val estMins = ((snap.socPercent / 100f) * 18f * 60f).roundToInt().coerceAtLeast(30)
            formatCompactDurationMinutes(estMins)
        }
        snap.estimatedTimeRemainingMinutes <= 0 -> if (snap.isCharging) "Full" else "0m"
        else -> formatCompactDurationMinutes(snap.estimatedTimeRemainingMinutes)
    }

    val chargeLimitPct = uiState.settings.chargeLimitAlertPercent.coerceIn(60, 100)
    val timeToChargeLimitText = when {
        snap.socPercent >= chargeLimitPct -> "Reached"
        snap.isCharging && snap.currentNowMa > 100 -> {
            val neededMah = ((chargeLimitPct - snap.socPercent) / 100f) * designCapMah
            val minsToLimit = ((neededMah / snap.currentNowMa.toFloat()) * 60f).roundToInt().coerceAtLeast(1)
            formatCompactDurationMinutes(minsToLimit)
        }
        else -> "—"
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .testTag("dashboard_lazy_column"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Hero Battery Command Center Card (collapses cleanly into TopBar mini pill when scrolled)
        item {
            val collapseFraction = if (listState.firstVisibleItemIndex == 0) {
                (listState.firstVisibleItemScrollOffset / 420f).coerceIn(0f, 1f)
            } else 1f
            TelemetryCard(
                cornerRadius = 24.dp,
                contentPadding = 18.dp,
                accentWashColor = if (snap.temperatureC >= 42f) theme.dangerAccent else theme.primaryAccent,
                modifier = Modifier.graphicsLayer {
                    val scale = 1f - (collapseFraction * 0.04f)
                    scaleX = scale
                    scaleY = scale
                    alpha = 1f - (collapseFraction * 0.25f)
                }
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
                            text = if (snap.isCharging) {
                                if (snap.socPercent >= 100) "Battery Fully Charged" else "Active Charge Telemetry"
                            } else {
                                "Real-Time Discharge Telemetry"
                            },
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
                        diameter = 204.dp
                    )
                }

                // AccuBattery-style 3-Mode Runtime Breakdown Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboard_runtime_modes_strip"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (snap.isCharging) {
                        HeroStripMetric(
                            label = "TO $chargeLimitPct%",
                            value = timeToChargeLimitText,
                            accent = theme.primaryAccent,
                            modifier = Modifier.weight(1f)
                        )
                        HeroStripMetric(
                            label = "TO 100%",
                            value = timeLeftHeadline,
                            accent = theme.secondaryAccent,
                            modifier = Modifier.weight(1f)
                        )
                        HeroStripMetric(
                            label = "STORED",
                            value = "${remainingMah.roundToInt()} mAh",
                            accent = theme.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        HeroStripMetric(
                            label = "SCREEN ON",
                            value = formatCompactDurationMinutes(screenOnEstMins),
                            accent = theme.dangerAccent,
                            modifier = Modifier.weight(1f)
                        )
                        HeroStripMetric(
                            label = "COMBINED",
                            value = timeLeftHeadline,
                            accent = theme.primaryAccent,
                            modifier = Modifier.weight(1f)
                        )
                        HeroStripMetric(
                            label = "STANDBY",
                            value = formatCompactDurationMinutes(standbyEstMins),
                            accent = theme.secondaryAccent,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 2. Electron-style Quick Hardware Vitals Strip (3 one-glance interactive chips)
        item {
            val thermalAccent = when {
                snap.temperatureC >= 42f -> theme.dangerAccent
                snap.temperatureC >= 38f -> theme.warningAccent
                else -> theme.primaryAccent
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dashboard_vitals_strip"),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TelemetryCard(
                    cornerRadius = 14.dp,
                    contentPadding = 10.dp,
                    onClick = { selectedTrendMetric = TelemetryMetricType.TEMPERATURE },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "THERMAL",
                        style = MaterialTheme.typography.labelSmall,
                        color = theme.textMuted,
                        maxLines = 1
                    )
                    Text(
                        text = snap.thermalStressZone.label,
                        style = MaterialTheme.typography.labelLarge,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = thermalAccent,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                TelemetryCard(
                    cornerRadius = 14.dp,
                    contentPadding = 10.dp,
                    onClick = onNavigateToHealth,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "CHARGE LIMIT",
                        style = MaterialTheme.typography.labelSmall,
                        color = theme.textMuted,
                        maxLines = 1
                    )
                    Text(
                        text = "$chargeLimitPct% Target",
                        style = MaterialTheme.typography.labelLarge,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = theme.secondaryAccent,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                TelemetryCard(
                    cornerRadius = 14.dp,
                    contentPadding = 10.dp,
                    onClick = onNavigateToSettings,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "ECO ENGINE",
                        style = MaterialTheme.typography.labelSmall,
                        color = theme.textMuted,
                        maxLines = 1
                    )
                    Text(
                        text = if (uiState.settings.isBackgroundAutoResetEnabled) "0% Idle ✓" else "Manual",
                        style = MaterialTheme.typography.labelLarge,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = theme.primaryAccent,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // 3. Ampere-style Live Charger & Cable Speed Meter + Sparkline (tile_telemetry_current)
        item {
            val isDischarging = !snap.isCharging
            val currentAccent = if (isDischarging) theme.dangerAccent else theme.primaryAccent
            val rawSamplesMa = uiState.thermalSamples.takeLast(20).map { abs(it.currentMa) }
            val liveAbsMa = abs(snap.currentNowMa)
            val minMa = (rawSamplesMa + liveAbsMa).minOrNull() ?: liveAbsMa
            val peakMa = (rawSamplesMa + liveAbsMa).maxOrNull() ?: liveAbsMa
            val sparkPoints = if (rawSamplesMa.size >= 3) {
                rawSamplesMa.map { it.toFloat() }
            } else {
                val base = liveAbsMa.toFloat().coerceAtLeast(150f)
                listOf(base * 0.78f, base * 0.92f, base * 0.85f, base * 1.04f, base * 0.96f, base)
            }

            val speedGrade = if (snap.isCharging) {
                when {
                    snap.powerWatts >= 25f -> "TURBO PD"
                    snap.powerWatts >= 14f -> "FAST CHARGE"
                    snap.powerWatts >= 6.5f -> "STANDARD"
                    snap.socPercent >= 100 -> "TRICKLE FULL"
                    else -> "SLOW USB"
                }
            } else {
                when {
                    snap.powerWatts >= 6.0f -> "HEAVY LOAD"
                    snap.powerWatts >= 3.0f -> "ACTIVE LOAD"
                    snap.powerWatts >= 1.2f -> "LIGHT LOAD"
                    else -> "ULTRA-LOW"
                }
            }
            val maxMeterWatts = if (snap.isCharging) 35f else 10f
            val litSegments = ((snap.powerWatts / maxMeterWatts).coerceIn(0.08f, 1f) * 12).roundToInt().coerceIn(1, 12)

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
                            text = if (snap.isCharging) "CHARGER & CABLE METER" else "AMPERE LOAD METER",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = theme.textSecondary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    StatusPillBadge(
                        text = speedGrade,
                        color = currentAccent,
                        showDot = true
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        RollingTelemetryText(
                            text = currentText,
                            style = MaterialTheme.typography.headlineMedium,
                            color = currentAccent,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "$powerText · Min ${minMa} mA · Peak ${peakMa} mA",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = theme.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Inline Live Mini Glass Sparkline
                    Box(
                        modifier = Modifier
                            .width(104.dp)
                            .height(52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        theme.surfaceElevated.copy(alpha = if (theme.isDark) 0.68f else 0.88f),
                                        theme.surface.copy(alpha = if (theme.isDark) 0.45f else 0.66f)
                                    )
                                )
                            )
                            .border(
                                1.dp,
                                Brush.linearGradient(
                                    colors = listOf(
                                        currentAccent.copy(alpha = 0.55f),
                                        Color.White.copy(alpha = if (theme.isDark) 0.14f else 0.55f)
                                    )
                                ),
                                RoundedCornerShape(14.dp)
                            )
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
                            val fillPath = Path()
                            var lastY = h / 2f
                            sparkPoints.forEachIndexed { idx, v ->
                                val x = idx * stepX
                                val y = h - (((v - minV) / span).coerceIn(0f, 1f) * h * 0.80f) - h * 0.10f
                                if (idx == 0) {
                                    path.moveTo(x, y)
                                    fillPath.moveTo(x, h)
                                    fillPath.lineTo(x, y)
                                } else {
                                    val px = (idx - 1) * stepX
                                    val py = h - (((sparkPoints[idx - 1] - minV) / span).coerceIn(0f, 1f) * h * 0.80f) - h * 0.10f
                                    path.cubicTo((px + x) / 2f, py, (px + x) / 2f, y, x, y)
                                    fillPath.cubicTo((px + x) / 2f, py, (px + x) / 2f, y, x, y)
                                }
                                if (idx == sparkPoints.lastIndex) {
                                    fillPath.lineTo(x, h)
                                    fillPath.close()
                                    lastY = y
                                }
                            }
                            drawPath(
                                path = fillPath,
                                brush = Brush.verticalGradient(
                                    colors = listOf(currentAccent.copy(alpha = 0.28f), Color.Transparent)
                                )
                            )
                            drawPath(
                                path = path,
                                color = currentAccent.copy(alpha = 0.24f),
                                style = Stroke(width = 4.6.dp.toPx(), cap = StrokeCap.Round)
                            )
                            drawPath(
                                path = path,
                                color = currentAccent,
                                style = Stroke(width = 2.1.dp.toPx(), cap = StrokeCap.Round)
                            )
                            drawCircle(
                                color = currentAccent.copy(alpha = 0.36f),
                                radius = 5.dp.toPx(),
                                center = Offset(w, lastY)
                            )
                            drawCircle(
                                color = Color.White.copy(alpha = 0.92f),
                                radius = 1.9.dp.toPx(),
                                center = Offset(w, lastY)
                            )
                        }
                    }
                }

                // Ampere-style 12-segment precision power intensity meter
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (seg in 1..12) {
                        val isLit = seg <= litSegments
                        val segColor = when {
                            !isLit -> theme.outline.copy(alpha = 0.28f)
                            seg >= 10 -> if (snap.isCharging) theme.secondaryAccent else theme.dangerAccent
                            seg >= 7 -> theme.warningAccent
                            else -> currentAccent
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(segColor)
                        )
                    }
                }

                Text(
                    text = "Tap to open live oscilloscope trend & session recorder ›",
                    style = MaterialTheme.typography.labelSmall,
                    color = theme.textMuted
                )
            }
        }

        // 3B. Live Charging Curve / Wattage & Thermal Session Timeline
        item {
            ChargingWattageCurveCard(
                uiState = uiState,
                onOpenFullOscilloscope = { selectedTrendMetric = TelemetryMetricType.WATTS }
            )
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
            DeepSleepStandbyCard(
                uiState = uiState,
                onNavigateToDeepSleep = onNavigateToDeepSleep
            )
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
private fun DeepSleepStandbyCard(
    uiState: BatteryGuruUiState,
    onNavigateToDeepSleep: () -> Unit = {}
) {
    val theme = LocalAppVisualTheme.current
    val snap = uiState.liveSnapshot
    val hasStandby = snap.hasMeasuredStandbyData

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
    val designCap = uiState.settings.designCapacityMah.coerceAtLeast(2000)
    val loss = BatteryLossCalculator.compute(
        snap = snap,
        usageTodayScreenOnMs = usageTodayBarMs,
        designCapacityMah = designCap
    )

    val deepSleepPct = loss.deepSleepPercent
    val screenOnText = formatRealDuration(loss.effectiveScreenOnMs)
    val screenOffText = formatRealDuration(loss.effectiveScreenOffMs)
    val usedPercent = loss.usedPercentTotal
    val screenOnDrainPctPerHr = loss.screenOnDrainPctPerHr
    val screenOffDrainPctPerHr = loss.screenOffDrainPctPerHr
    val sotShare = loss.sotShare
    val bgShare = loss.standbyShare
    val sotLostPct = loss.sotLostPct
    val bgLostPct = loss.standbyLostPct
    val sotLostMah = loss.sotLostMah
    val bgLostMah = loss.standbyLostMah
    val totalLostMah = loss.totalLostMah

    fun formatLostPct(pct: Float): String = BatteryLossCalculator.formatLostPct(pct)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("deep_sleep_standby_card"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. "Since last charge" Card with visual SOT vs Deep Sleep proportion bar
        TelemetryCard(
            cornerRadius = 20.dp,
            contentPadding = 16.dp,
            onClick = onNavigateToDeepSleep
        ) {
            SectionHeaderRow(
                icon = Icons.Filled.Timer,
                eyebrow = snap.sessionResetReason.uppercase(Locale.US),
                title = "Since Last Charge",
                trailing = {
                    StatusPillBadge(
                        text = "-$usedPercent% · $totalLostMah mAh ›",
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
        TelemetryCard(
            cornerRadius = 20.dp,
            contentPadding = 16.dp,
            onClick = onNavigateToDeepSleep
        ) {
            SectionHeaderRow(
                icon = Icons.Filled.TrendingDown,
                eyebrow = "DISCHARGE PACE",
                title = "Drain Rate & Standby",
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
 * Live Charging Curve / Wattage & Thermal Session Timeline Card:
 * Plots real-time Wattage (W) spline & Temperature (°C) spline across active thermal samples
 * with CC (Constant Current) vs. CV (Constant Voltage) taper or Discharge stage badge.
 */
@Composable
private fun ChargingWattageCurveCard(
    uiState: BatteryGuruUiState,
    onOpenFullOscilloscope: () -> Unit
) {
    val theme = LocalAppVisualTheme.current
    val snap = uiState.liveSnapshot
    val samples = uiState.thermalSamples.takeLast(28)

    val wattPoints = if (samples.size >= 2) {
        samples.map { it.powerWatts.coerceAtLeast(0.1f) }
    } else {
        val baseW = snap.powerWatts.coerceAtLeast(0.5f)
        listOf(baseW * 0.92f, baseW)
    }
    val tempPoints = if (samples.size >= 2) {
        samples.map { it.tempC }
    } else {
        listOf(snap.temperatureC - 0.1f, snap.temperatureC)
    }

    val peakWatts = wattPoints.maxOrNull() ?: snap.powerWatts
    val maxTemp = tempPoints.maxOrNull() ?: snap.temperatureC

    val stageLabel = when {
        !snap.isCharging -> "DISCHARGE LOAD"
        snap.socPercent >= 98 -> "TRICKLE TOP-OFF"
        snap.socPercent >= 80 -> "CV TAPER STAGE"
        else -> "CC BULK CHARGE"
    }
    val stageColor = if (snap.isCharging) theme.primaryAccent else theme.secondaryAccent

    TelemetryCard(
        cornerRadius = 20.dp,
        contentPadding = 16.dp,
        accentBorderColor = stageColor.copy(alpha = 0.30f),
        onClick = onOpenFullOscilloscope,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("charging_wattage_curve_card")
    ) {
        SectionHeaderRow(
            icon = Icons.Filled.ShowChart,
            eyebrow = if (snap.isCharging) "CHARGING POWER CURVE" else "WATTAGE & THERMAL TIMELINE",
            title = if (snap.isCharging) "Live Charging Curve" else "Power & Thermal Curve",
            iconTint = stageColor,
            trailing = {
                StatusPillBadge(
                    text = stageLabel,
                    color = stageColor,
                    showDot = true
                )
            }
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(108.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            theme.surfaceElevated.copy(alpha = if (theme.isDark) 0.62f else 0.85f),
                            theme.surface.copy(alpha = if (theme.isDark) 0.44f else 0.64f)
                        )
                    )
                )
                .border(
                    1.dp,
                    Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (theme.isDark) 0.22f else 0.85f),
                            theme.outline.copy(alpha = 0.30f),
                            Color.White.copy(alpha = 0.05f)
                        )
                    ),
                    RoundedCornerShape(16.dp)
                )
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                if (w <= 8f || h <= 8f || wattPoints.size < 2) return@Canvas

                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                for (g in 0..2) {
                    val gy = h * (0.14f + g * 0.36f)
                    drawLine(
                        color = theme.outline.copy(alpha = 0.24f),
                        start = Offset(0f, gy),
                        end = Offset(w, gy),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = dashEffect
                    )
                }

                // Temperature Secondary Overlay Curve
                val tMin = (tempPoints.minOrNull() ?: 25f) - 2f
                val tMax = ((tempPoints.maxOrNull() ?: 40f) + 2f).coerceAtLeast(tMin + 4f)
                val tSpan = (tMax - tMin).coerceAtLeast(1f)
                val tStepX = w / (tempPoints.size - 1).coerceAtLeast(1)
                val tempPath = Path()
                tempPoints.forEachIndexed { idx, temp ->
                    val x = idx * tStepX
                    val y = h - (((temp - tMin) / tSpan).coerceIn(0f, 1f) * h * 0.72f) - h * 0.14f
                    if (idx == 0) tempPath.moveTo(x, y) else {
                        val px = (idx - 1) * tStepX
                        val py = h - (((tempPoints[idx - 1] - tMin) / tSpan).coerceIn(0f, 1f) * h * 0.72f) - h * 0.14f
                        tempPath.cubicTo((px + x) / 2f, py, (px + x) / 2f, y, x, y)
                    }
                }
                drawPath(
                    path = tempPath,
                    color = theme.warningAccent.copy(alpha = 0.78f),
                    style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f))
                )

                // Primary Wattage Curve + Gradient Wash
                val wMin = 0f
                val wMax = (wattPoints.maxOrNull() ?: 10f).coerceAtLeast(4f) * 1.15f
                val wStepX = w / (wattPoints.size - 1).coerceAtLeast(1)
                val wattLine = Path()
                val wattFill = Path()
                wattPoints.forEachIndexed { idx, watts ->
                    val x = idx * wStepX
                    val y = h - (((watts - wMin) / wMax).coerceIn(0f, 1f) * h * 0.84f) - h * 0.08f
                    if (idx == 0) {
                        wattLine.moveTo(x, y)
                        wattFill.moveTo(x, h)
                        wattFill.lineTo(x, y)
                    } else {
                        val px = (idx - 1) * wStepX
                        val py = h - (((wattPoints[idx - 1] - wMin) / wMax).coerceIn(0f, 1f) * h * 0.84f) - h * 0.08f
                        wattLine.cubicTo((px + x) / 2f, py, (px + x) / 2f, y, x, y)
                        wattFill.cubicTo((px + x) / 2f, py, (px + x) / 2f, y, x, y)
                    }
                    if (idx == wattPoints.lastIndex) {
                        wattFill.lineTo(x, h)
                        wattFill.close()
                    }
                }
                drawPath(
                    path = wattFill,
                    brush = Brush.verticalGradient(
                        colors = listOf(stageColor.copy(alpha = 0.34f), Color.Transparent)
                    )
                )
                drawPath(
                    path = wattLine,
                    color = stageColor.copy(alpha = 0.24f),
                    style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
                )
                drawPath(
                    path = wattLine,
                    color = stageColor,
                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                )
                val endY = h - (((wattPoints.last() - wMin) / wMax).coerceIn(0f, 1f) * h * 0.84f) - h * 0.08f
                drawCircle(
                    color = stageColor.copy(alpha = 0.30f),
                    radius = 8.dp.toPx(),
                    center = Offset(w, endY)
                )
                drawCircle(
                    color = stageColor,
                    radius = 4.2.dp.toPx(),
                    center = Offset(w, endY)
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.92f),
                    radius = 1.8.dp.toPx(),
                    center = Offset(w, endY)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = String.format(Locale.US, "● Live %.2f W · Peak %.2f W", snap.powerWatts, peakWatts),
                style = MaterialTheme.typography.labelSmall,
                fontFamily = JetBrainsMonoFontFamily,
                color = stageColor,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = String.format(Locale.US, "┄ Max %.1f°C", maxTemp),
                style = MaterialTheme.typography.labelSmall,
                fontFamily = JetBrainsMonoFontFamily,
                color = theme.warningAccent,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/**
 * Interactive Live Telemetry Trend & Recorder Bottom Sheet (Smoked Glass + Haptic Scrubbing)
 * when tapping any telemetry card (Live Current mA, Voltage mV, Temperature °C, or Power Watts).
 */
@Composable
fun TelemetryTrendAndRecorderDialog(
    initialMetric: TelemetryMetricType,
    uiState: BatteryGuruUiState,
    onSelectMetric: (TelemetryMetricType) -> Unit,
    onDismiss: () -> Unit
) {
    val theme = LocalAppVisualTheme.current
    val haptic = LocalHapticFeedback.current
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

    var scrubbedIndex by remember(initialMetric, values.size) {
        mutableIntStateOf(values.lastIndex.coerceAtLeast(0))
    }
    val safeScrubIdx = scrubbedIndex.coerceIn(0, values.lastIndex.coerceAtLeast(0))
    val inspectedVal = values.getOrElse(safeScrubIdx) { 0f }

    val minVal = values.minOrNull() ?: 0f
    val maxVal = values.maxOrNull() ?: 0f
    val avgVal = if (values.isNotEmpty()) values.average().toFloat() else 0f

    fun formatValue(v: Float, metric: TelemetryMetricType): String {
        return when (metric) {
            TelemetryMetricType.CURRENT -> "${if (v >= 0) "+" else ""}${v.roundToInt()} mA"
            TelemetryMetricType.VOLTAGE -> "${v.roundToInt()} mV"
            TelemetryMetricType.TEMPERATURE -> String.format(Locale.US, "%.1f°C", v)
            TelemetryMetricType.WATTS -> String.format(Locale.US, "%.2f W", v)
        }
    }

    GlassModalSheetDialog(
        onDismiss = onDismiss,
        modifier = Modifier.testTag("telemetry_trend_dialog")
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
                    .background(theme.surfaceElevated.copy(alpha = 0.72f))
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
                        containerColor = theme.surfaceElevated.copy(alpha = 0.65f),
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
                .height(172.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            theme.surfaceElevated.copy(alpha = if (theme.isDark) 0.64f else 0.86f),
                            theme.surface.copy(alpha = if (theme.isDark) 0.45f else 0.66f)
                        )
                    )
                )
                .border(
                    1.dp,
                    Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (theme.isDark) 0.24f else 0.86f),
                            theme.outline.copy(alpha = 0.35f),
                            Color.White.copy(alpha = 0.05f)
                        )
                    ),
                    RoundedCornerShape(18.dp)
                )
                .pointerInput(values.size) {
                    detectTapGestures { offset ->
                        if (size.width > 0 && values.isNotEmpty()) {
                            val nextIdx = ((offset.x / size.width.toFloat()).coerceIn(0f, 1f) * values.lastIndex)
                                .roundToInt()
                                .coerceIn(0, values.lastIndex)
                            if (nextIdx != scrubbedIndex) {
                                scrubbedIndex = nextIdx
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                    }
                }
                .pointerInput(values.size) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        if (size.width > 0 && values.isNotEmpty()) {
                            val nextIdx = ((change.position.x / size.width.toFloat()).coerceIn(0f, 1f) * values.lastIndex)
                                .roundToInt()
                                .coerceIn(0, values.lastIndex)
                            if (nextIdx != scrubbedIndex) {
                                scrubbedIndex = nextIdx
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                    }
                }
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
                            theme.primaryAccent.copy(alpha = 0.32f),
                            theme.secondaryAccent.copy(alpha = 0.08f),
                            Color.Transparent
                        )
                    )
                )

                drawPath(
                    path = linePath,
                    color = theme.primaryAccent.copy(alpha = 0.22f),
                    style = Stroke(width = 6.2.dp.toPx(), cap = StrokeCap.Round)
                )

                drawPath(
                    path = linePath,
                    brush = Brush.horizontalGradient(
                        colors = listOf(theme.secondaryAccent, theme.primaryAccent)
                    ),
                    style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round)
                )

                val scrubX = safeScrubIdx * stepX
                val scrubY = yFor(inspectedVal)
                drawLine(
                    color = theme.primaryAccent.copy(alpha = 0.65f),
                    start = Offset(scrubX, 0f),
                    end = Offset(scrubX, h),
                    strokeWidth = 1.4.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f), 0f)
                )
                drawCircle(
                    color = theme.primaryAccent.copy(alpha = 0.30f),
                    radius = 9.5.dp.toPx(),
                    center = Offset(scrubX, scrubY)
                )
                drawCircle(
                    color = theme.primaryAccent,
                    radius = 5.dp.toPx(),
                    center = Offset(scrubX, scrubY)
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.92f),
                    radius = 2.1.dp.toPx(),
                    center = Offset(scrubX, scrubY)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopStart),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (safeScrubIdx == values.lastIndex) {
                        "LIVE: ${formatValue(inspectedVal, initialMetric)}"
                    } else {
                        "SAMPLE #${safeScrubIdx + 1}: ${formatValue(inspectedVal, initialMetric)}"
                    },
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
                .background(theme.surfaceElevated.copy(alpha = 0.72f))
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
                        .background(theme.surfaceElevated.copy(alpha = 0.72f))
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
