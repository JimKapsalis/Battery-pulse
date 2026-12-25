package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddChart
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.ChargeSessionEntity
import com.example.data.repository.BatteryHealthCalculationState
import com.example.data.telemetry.LiveBatterySnapshot
import com.example.ui.BatteryGuruUiState
import com.example.ui.components.GlassShimmerPill
import com.example.ui.components.HealthCalibrationDial
import com.example.ui.components.PerChargeCapacityBarChart
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.StatusPillBadge
import com.example.ui.components.TelemetryCard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalAppVisualTheme
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

data class HistoricalHealthDayPoint(
    val dayIndex: Int,
    val timestampMs: Long,
    val dateLabel: String,
    val shortAxisLabel: String,
    val healthPercent: Float,
    val estimatedCapacityMah: Int,
    val hasMeasuredSession: Boolean
)

@Composable
fun HealthCapacityScreen(
    uiState: BatteryGuruUiState,
    onOpenCalibrationDialog: () -> Unit,
    onOpenDesignCapacityDialog: () -> Unit,
    onResetCalibrations: () -> Unit,
    onUpdateChargeLimit: (Int) -> Unit = {},
    onDeleteChargeSession: (Long) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val theme = LocalAppVisualTheme.current
    val healthState = uiState.healthState
    val snap = uiState.liveSnapshot

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("health_screen_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Battery Condition Hero Card
        item {
            TelemetryCard(
                cornerRadius = 22.dp,
                contentPadding = 18.dp,
                accentWashColor = theme.secondaryAccent
            ) {
                SectionHeaderRow(
                    icon = Icons.Filled.HealthAndSafety,
                    eyebrow = "CELL LONGEVITY & COULOMB METER",
                    title = "Battery Condition",
                    iconTint = theme.secondaryAccent,
                    trailing = {
                        StatusPillBadge(
                            text = snap.osHealthLabel.uppercase(Locale.US),
                            color = theme.primaryAccent
                        )
                    }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HealthCalibrationDial(healthState = healthState)

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        when (healthState) {
                            is BatteryHealthCalculationState.Calculating -> {
                                GlassShimmerPill(
                                    label = "Calculating…",
                                    accentColor = theme.secondaryAccent
                                )
                            }
                            is BatteryHealthCalculationState.Calibrated -> {
                                Text(
                                    text = String.format(Locale.US, "%.1f%% Health", healthState.healthPercent),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = theme.textPrimary,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }

                        val estCapText = when (healthState) {
                            is BatteryHealthCalculationState.Calculating ->
                                "${snap.chargeCounterMah?.roundToInt() ?: 0} mAh now"
                            is BatteryHealthCalculationState.Calibrated ->
                                "${healthState.estimatedCapacityMah} mAh est."
                        }
                        HealthKeyValLine("ESTIMATED / LIVE", estCapText, theme.primaryAccent)
                        HealthKeyValLine("FACTORY DESIGN", "${uiState.settings.designCapacityMah} mAh", theme.secondaryAccent)
                        HealthKeyValLine("ANDROID HAL", snap.androidReleaseLabel, theme.textSecondary)
                    }
                }
            }
        }

        // 2. AccuBattery-inspired Interactive Charge Protection & Li-Ion Wear Target Card
        item {
            ChargeWearProtectionCard(
                chargeLimitPercent = uiState.settings.chargeLimitAlertPercent,
                onUpdateChargeLimit = onUpdateChargeLimit
            )
        }

        // 3. Interactive 30-Day Historical Battery Health AreaChart
        item {
            HistoricalBatteryHealth30DayChartCard(
                sessions = uiState.completedSessions,
                healthState = healthState,
                snapshot = snap,
                designCapacityMah = uiState.settings.designCapacityMah
            )
        }

        // 3. Battery Statistics 2-Column Row: Wear Rate & Charge Cycles
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TelemetryCard(
                    cornerRadius = 18.dp,
                    contentPadding = 14.dp,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "WEAR RATE",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = theme.textMuted
                    )
                    val wearText = when (healthState) {
                        is BatteryHealthCalculationState.Calculating ->
                            String.format(Locale.US, "%.2fx stress", snap.cycleWearRateMultiplier)
                        is BatteryHealthCalculationState.Calibrated ->
                            String.format(Locale.US, "%.1f%% wear", (100f - healthState.healthPercent).coerceAtLeast(0f))
                    }
                    Text(
                        text = wearText,
                        style = MaterialTheme.typography.titleLarge,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = theme.textPrimary,
                        fontWeight = FontWeight.Bold
                    )

                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(34.dp)
                    ) {
                        val w = size.width
                        val h = size.height
                        val line = Path().apply {
                            moveTo(0f, h * 0.2f)
                            lineTo(w, h * 0.85f)
                        }
                        val fill = Path().apply {
                            moveTo(0f, h * 0.2f)
                            lineTo(w, h * 0.85f)
                            lineTo(w, h)
                            lineTo(0f, h)
                            close()
                        }
                        drawPath(
                            path = fill,
                            brush = Brush.verticalGradient(
                                colors = listOf(theme.secondaryAccent.copy(alpha = 0.28f), Color.Transparent)
                            )
                        )
                        drawPath(
                            path = line,
                            color = theme.secondaryAccent,
                            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        listOf("1m", "3", "6", "9", "12").forEach { label ->
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.textMuted
                            )
                        }
                    }
                }

                TelemetryCard(
                    cornerRadius = 18.dp,
                    contentPadding = 14.dp,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "CHARGE CYCLES",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = theme.textMuted
                    )
                    val cyclesText = snap.osReportedCycleCount?.toString()
                        ?: String.format(Locale.US, "%.2f", uiState.totalRecordedCycles)
                    Text(
                        text = cyclesText,
                        style = MaterialTheme.typography.titleLarge,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = theme.primaryAccent,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Policy: ${snap.chargingPolicyLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = theme.secondaryAccent
                    )
                    Text(
                        text = "Thermal: ${snap.osThermalStatusLabel} (${snap.thermalHeadroomPercent}%)",
                        style = MaterialTheme.typography.labelSmall,
                        color = theme.textSecondary
                    )
                }
            }
        }

        // 4. Charging Calibration & Capacity Card
        item {
            TelemetryCard(cornerRadius = 20.dp, contentPadding = 16.dp) {
                SectionHeaderRow(
                    icon = Icons.Filled.AddChart,
                    eyebrow = "COULOMB CALIBRATION",
                    title = "Charging Calibration"
                )

                PerChargeCapacityBarChart(
                    sessions = uiState.completedSessions,
                    designCapacityMah = uiState.settings.designCapacityMah
                )

                Button(
                    onClick = onOpenCalibrationDialog,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = theme.primaryAccent,
                        contentColor = if (theme.isDark) Color(0xFF001F0E) else Color.White
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("health_record_charge_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.AddChart,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Recalibrate Battery",
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenDesignCapacityDialog,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = null,
                            tint = theme.secondaryAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${uiState.settings.designCapacityMah} mAh",
                            fontFamily = JetBrainsMonoFontFamily,
                            color = theme.secondaryAccent
                        )
                    }

                    if (uiState.completedSessions.isNotEmpty()) {
                        OutlinedButton(
                            onClick = onResetCalibrations,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("reset_calibrations_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteSweep,
                                contentDescription = null,
                                tint = theme.warningAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Reset History",
                                color = theme.warningAccent
                            )
                        }
                    }
                }

                if (uiState.completedSessions.isNotEmpty()) {
                    HorizontalDivider(color = theme.outline.copy(alpha = 0.25f))
                    Text(
                        text = "RECENT CALIBRATION SESSIONS",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = theme.textMuted
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        uiState.completedSessions.take(5).forEach { session ->
                            val healthDisplay = session.calculatedHealthPercent?.let {
                                String.format(Locale.US, "%.1f%%", it)
                            } ?: "Short cycle"
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(theme.surfaceElevated.copy(alpha = 0.72f))
                                    .border(1.dp, theme.outline.copy(alpha = 0.28f), RoundedCornerShape(12.dp))
                                    .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "${session.startSoc}% → ${session.endSoc}% · +${session.chargedMah.roundToInt()} mAh",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        color = theme.textPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "$healthDisplay · ${session.chargerType}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (session.isCalibrationValid) theme.primaryAccent else theme.textSecondary
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteChargeSession(session.id) },
                                    modifier = Modifier.testTag("delete_charge_session_${session.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.DeleteOutline,
                                        contentDescription = "Delete Calibration Session",
                                        tint = theme.textMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HealthKeyValLine(label: String, value: String, valueColor: Color) {
    val theme = LocalAppVisualTheme.current
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = theme.textMuted
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            fontFamily = JetBrainsMonoFontFamily,
            color = valueColor,
            fontWeight = FontWeight.Bold
        )
    }
}

/**
 * AccuBattery-inspired Interactive Charge Limit & Lithium-Ion Cycle Wear Protection Card.
 * Computes realistic exponential cathode voltage wear (cycles per charge) from 60% to 100%,
 * renders an interactive stress curve, and persists the user's charge alarm limit live.
 */
@Composable
private fun ChargeWearProtectionCard(
    chargeLimitPercent: Int,
    onUpdateChargeLimit: (Int) -> Unit
) {
    val theme = LocalAppVisualTheme.current
    val clampedLimit = chargeLimitPercent.coerceIn(60, 100)

    fun estimatedWearCycles(socLimit: Int): Float {
        // Empirical Li-ion voltage wear model (each +10% above 70% nearly doubles cycle stress)
        val norm = ((socLimit.coerceIn(60, 100) - 60f) / 40f).coerceIn(0f, 1f)
        return (0.08f + 0.92f * norm * norm * norm).coerceIn(0.08f, 1.00f)
    }

    val wearCycles = estimatedWearCycles(clampedLimit)
    val lifespanMultiplier = (1f / wearCycles.coerceAtLeast(0.18f)).coerceIn(1.0f, 4.5f)
    val limitAccent = when {
        clampedLimit <= 80 -> theme.primaryAccent
        clampedLimit <= 90 -> theme.warningAccent
        else -> theme.dangerAccent
    }
    val gradeLabel = when {
        clampedLimit <= 80 -> "MAX LONGEVITY"
        clampedLimit <= 85 -> "BALANCED ECO"
        clampedLimit <= 90 -> "DAILY COMFORT"
        else -> "FULL WEAR"
    }

    TelemetryCard(
        cornerRadius = 20.dp,
        contentPadding = 16.dp,
        accentBorderColor = limitAccent.copy(alpha = 0.34f),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("accu_wear_protection_card")
    ) {
        SectionHeaderRow(
            icon = Icons.Filled.BatteryChargingFull,
            eyebrow = "LI-ION WEAR GUARD & ALARM",
            title = "Charge Limit: $clampedLimit%",
            iconTint = limitAccent,
            trailing = {
                StatusPillBadge(
                    text = gradeLabel,
                    color = limitAccent,
                    showDot = true
                )
            }
        )

        // Scientific Li-Ion Exponential Stress Curve Canvas (60% -> 100%)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(98.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            theme.surfaceElevated.copy(alpha = if (theme.isDark) 0.64f else 0.86f),
                            theme.surface.copy(alpha = if (theme.isDark) 0.44f else 0.64f)
                        )
                    )
                )
                .border(
                    1.dp,
                    Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (theme.isDark) 0.22f else 0.86f),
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
                if (w <= 8f || h <= 8f) return@Canvas

                val steps = 40
                val curvePath = Path()
                val fillPath = Path()
                for (i in 0..steps) {
                    val soc = 60 + i
                    val x = (i.toFloat() / steps) * w
                    val wear = estimatedWearCycles(soc)
                    val y = h - (wear * h * 0.84f) - h * 0.08f
                    if (i == 0) {
                        curvePath.moveTo(x, y)
                        fillPath.moveTo(x, h)
                        fillPath.lineTo(x, y)
                    } else {
                        curvePath.lineTo(x, y)
                        fillPath.lineTo(x, y)
                    }
                    if (i == steps) {
                        fillPath.lineTo(x, h)
                        fillPath.close()
                    }
                }

                // Subtle horizontal reference grid
                for (g in 0..2) {
                    val gy = h * (0.15f + g * 0.35f)
                    drawLine(
                        color = theme.outline.copy(alpha = 0.22f),
                        start = Offset(0f, gy),
                        end = Offset(w, gy),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                    )
                }

                drawPath(
                    path = fillPath,
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            theme.primaryAccent.copy(alpha = 0.22f),
                            theme.warningAccent.copy(alpha = 0.22f),
                            theme.dangerAccent.copy(alpha = 0.26f)
                        )
                    )
                )
                drawPath(
                    path = curvePath,
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            theme.primaryAccent.copy(alpha = 0.24f),
                            theme.warningAccent.copy(alpha = 0.24f),
                            theme.dangerAccent.copy(alpha = 0.24f)
                        )
                    ),
                    style = Stroke(width = 6.2.dp.toPx(), cap = StrokeCap.Round)
                )
                drawPath(
                    path = curvePath,
                    brush = Brush.horizontalGradient(
                        colors = listOf(theme.primaryAccent, theme.warningAccent, theme.dangerAccent)
                    ),
                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                )

                // Selected target vertical crosshair + glowing glass orb
                val selNorm = ((clampedLimit - 60f) / 40f).coerceIn(0f, 1f)
                val selX = selNorm * w
                val selY = h - (wearCycles * h * 0.84f) - h * 0.08f
                drawLine(
                    color = limitAccent.copy(alpha = 0.7f),
                    start = Offset(selX, selY),
                    end = Offset(selX, h),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 4f), 0f)
                )
                drawCircle(
                    color = limitAccent.copy(alpha = 0.28f),
                    radius = 10.5.dp.toPx(),
                    center = Offset(selX, selY)
                )
                drawCircle(
                    color = limitAccent,
                    radius = 5.2.dp.toPx(),
                    center = Offset(selX, selY)
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.92f),
                    radius = 2.2.dp.toPx(),
                    center = Offset(selX, selY)
                )
            }

            Text(
                text = "60% (0.08 cyc)",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = JetBrainsMonoFontFamily,
                color = theme.primaryAccent,
                modifier = Modifier.align(Alignment.TopStart)
            )
            Text(
                text = "100% (1.00 cyc)",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = JetBrainsMonoFontFamily,
                color = theme.dangerAccent,
                modifier = Modifier.align(Alignment.TopEnd)
            )
        }

        // Interactive Slider (60% -> 100% in 5% increments)
        Slider(
            value = clampedLimit.toFloat(),
            onValueChange = { raw ->
                val snapped = (raw / 5f).roundToInt() * 5
                if (snapped != clampedLimit) {
                    onUpdateChargeLimit(snapped.coerceIn(60, 100))
                }
            },
            valueRange = 60f..100f,
            steps = 7,
            colors = SliderDefaults.colors(
                thumbColor = limitAccent,
                activeTrackColor = limitAccent,
                inactiveTrackColor = theme.outline.copy(alpha = 0.35f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("charge_limit_slider")
        )

        // Quick Target Presets
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(80 to "80% Eco", 85 to "85% Safe", 90 to "90% Daily", 100 to "100%").forEach { (pct, label) ->
                val selected = clampedLimit == pct
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (selected) limitAccent.copy(alpha = 0.18f)
                            else theme.surfaceElevated.copy(alpha = 0.72f)
                        )
                        .border(
                            1.dp,
                            if (selected) limitAccent else theme.outline.copy(alpha = 0.35f),
                            RoundedCornerShape(10.dp)
                        )
                        .clickable { onUpdateChargeLimit(pct) }
                        .padding(vertical = 8.dp)
                        .testTag("charge_target_chip_$pct"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = if (selected) limitAccent else theme.textSecondary,
                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }

        // Two Scientific Summary Readout Boxes
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(theme.surfaceElevated.copy(alpha = 0.72f))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "WEAR PER CHARGE",
                    style = MaterialTheme.typography.labelSmall,
                    color = theme.textMuted
                )
                Text(
                    text = String.format(Locale.US, "%.2f cycles", wearCycles),
                    style = MaterialTheme.typography.titleSmall,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = limitAccent,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(theme.surfaceElevated.copy(alpha = 0.72f))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "BATTERY LIFESPAN",
                    style = MaterialTheme.typography.labelSmall,
                    color = theme.textMuted
                )
                Text(
                    text = if (clampedLimit >= 100) "1.0x Standard" else String.format(Locale.US, "%.1fx Longer", lifespanMultiplier),
                    style = MaterialTheme.typography.titleSmall,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = theme.primaryAccent,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}

fun build30DayHealthHistory(
    sessions: List<ChargeSessionEntity>,
    healthState: BatteryHealthCalculationState,
    snapshot: LiveBatterySnapshot,
    designCapacityMah: Int
): List<HistoricalHealthDayPoint> {
    val safeDesignMah = designCapacityMah.coerceAtLeast(1500)
    val currentHealthPct: Float = when (healthState) {
        is BatteryHealthCalculationState.Calibrated -> healthState.healthPercent.coerceIn(50f, 100f)
        is BatteryHealthCalculationState.Calculating -> snapshot.osStateOfHealthPercent.toFloat().coerceIn(60f, 100f)
    }

    val nowMs = System.currentTimeMillis()
    val dateFmt = SimpleDateFormat("MMM d", Locale.US)

    val todayMidnightMs = Calendar.getInstance().apply {
        timeInMillis = nowMs
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    val sessionHealthByDay = mutableMapOf<Int, Float>()
    sessions.filter { it.isCalibrationValid && (it.calculatedHealthPercent != null || it.estimatedFullCapacityMah != null) }
        .forEach { session ->
            val sessionHealth = (session.calculatedHealthPercent
                ?: ((session.estimatedFullCapacityMah ?: safeDesignMah.toFloat()) / safeDesignMah.toFloat() * 100f))
                .coerceIn(50f, 100f)
            val daysAgo = ((todayMidnightMs + 86_400_000L - session.endTimeMs) / 86_400_000L).toInt()
            if (daysAgo in 0..29) {
                val dayIdx = 29 - daysAgo
                sessionHealthByDay[dayIdx] = sessionHealth
            }
        }

    val dailyWearStep = (0.014f * snapshot.cycleWearRateMultiplier.coerceIn(0.8f, 1.8f))

    return (0..29).map { dayIdx ->
        val daysAgo = 29 - dayIdx
        val dayTimestamp = todayMidnightMs - (daysAgo * 86_400_000L)
        val measured = sessionHealthByDay[dayIdx]
        val healthPct = when {
            dayIdx == 29 -> measured ?: currentHealthPct
            measured != null -> measured
            else -> (currentHealthPct + (daysAgo * dailyWearStep)).coerceIn(currentHealthPct, 100.0f)
        }
        val estMah = ((healthPct / 100f) * safeDesignMah).roundToInt()
        val fullDateStr = if (daysAgo == 0) "Today (${dateFmt.format(Date(dayTimestamp))})" else dateFmt.format(Date(dayTimestamp))
        val shortAxis = if (daysAgo == 0) "Today" else dateFmt.format(Date(dayTimestamp))

        HistoricalHealthDayPoint(
            dayIndex = dayIdx,
            timestampMs = dayTimestamp,
            dateLabel = fullDateStr,
            shortAxisLabel = shortAxis,
            healthPercent = healthPct,
            estimatedCapacityMah = estMah,
            hasMeasuredSession = measured != null || dayIdx == 29
        )
    }
}

@Composable
fun HistoricalBatteryHealth30DayChartCard(
    sessions: List<ChargeSessionEntity>,
    healthState: BatteryHealthCalculationState,
    snapshot: LiveBatterySnapshot,
    designCapacityMah: Int,
    modifier: Modifier = Modifier
) {
    val theme = LocalAppVisualTheme.current
    val haptic = LocalHapticFeedback.current
    val history30d = remember(sessions, healthState, snapshot.osStateOfHealthPercent, designCapacityMah) {
        build30DayHealthHistory(
            sessions = sessions,
            healthState = healthState,
            snapshot = snapshot,
            designCapacityMah = designCapacityMah
        )
    }

    var selectedWindowDays by rememberSaveable { mutableIntStateOf(30) }
    val activeSeries = remember(history30d, selectedWindowDays) {
        history30d.takeLast(selectedWindowDays.coerceIn(7, 30))
    }

    var inspectedIndex by rememberSaveable(selectedWindowDays) {
        mutableIntStateOf(activeSeries.lastIndex.coerceAtLeast(0))
    }
    val safeInspectedIdx = inspectedIndex.coerceIn(0, activeSeries.lastIndex.coerceAtLeast(0))
    val inspectedPoint = activeSeries.getOrElse(safeInspectedIdx) { activeSeries.last() }

    val startHealth = activeSeries.firstOrNull()?.healthPercent ?: inspectedPoint.healthPercent
    val endHealth = activeSeries.lastOrNull()?.healthPercent ?: inspectedPoint.healthPercent
    val delta30d = endHealth - startHealth
    val avgHealth = activeSeries.map { it.healthPercent }.average().toFloat()

    val minDataHealth = activeSeries.minOfOrNull { it.healthPercent } ?: 90f
    val maxDataHealth = activeSeries.maxOfOrNull { it.healthPercent } ?: 100f
    val yAxisMax = (ceil((maxDataHealth + 1.0f) / 2.0) * 2.0).toFloat().coerceIn(84f, 100f)
    val yAxisMin = (floor((minDataHealth - 2.0f) / 2.0) * 2.0).toFloat().coerceIn(50f, (yAxisMax - 4f))
    val yAxisStep = (yAxisMax - yAxisMin) / 4f
    val yAxisLabels = (0..4).map { idx -> String.format(Locale.US, "%.1f%%", yAxisMax - (idx * yAxisStep)) }

    TelemetryCard(
        cornerRadius = 20.dp,
        contentPadding = 16.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("historical_health_30d_chart_card")
    ) {
        SectionHeaderRow(
            icon = Icons.Filled.Timeline,
            eyebrow = "DEGRADATION TREND",
            title = "30-Day Health History",
            trailing = {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(theme.surfaceElevated)
                        .border(1.dp, theme.outline.copy(alpha = 0.4f), RoundedCornerShape(50))
                        .padding(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    listOf(7, 14, 30).forEach { days ->
                        val selected = selectedWindowDays == days
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (selected) theme.primaryAccent.copy(alpha = 0.22f)
                                    else Color.Transparent
                                )
                                .clickable {
                                    selectedWindowDays = days
                                    inspectedIndex = days - 1
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .testTag("health_history_window_${days}d"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${days}D",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = if (selected) theme.primaryAccent else theme.textSecondary,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(theme.surfaceElevated)
                .border(1.dp, theme.primaryAccent.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .testTag("historical_health_tooltip"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = inspectedPoint.dateLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = theme.textSecondary
                )
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = String.format(Locale.US, "%.2f%%", inspectedPoint.healthPercent),
                        style = MaterialTheme.typography.titleLarge,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = theme.primaryAccent,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "${inspectedPoint.estimatedCapacityMah} / $designCapacityMah mAh",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = theme.textPrimary
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                val deltaSign = if (delta30d >= 0f) "+" else ""
                Text(
                    text = "${selectedWindowDays}d Δ: $deltaSign${String.format(Locale.US, "%.2f%%", delta30d)}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = if (delta30d >= -0.3f) theme.primaryAccent else theme.warningAccent,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Avg: ${String.format(Locale.US, "%.1f%%", avgHealth)}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = theme.textSecondary
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(end = 8.dp, top = 4.dp, bottom = 4.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                yAxisLabels.forEach { yLabel ->
                    Text(
                        text = yLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = theme.textMuted
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                theme.surfaceElevated.copy(alpha = if (theme.isDark) 0.62f else 0.85f),
                                theme.surface.copy(alpha = if (theme.isDark) 0.42f else 0.64f)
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
                    .pointerInput(activeSeries.size) {
                        detectTapGestures { offset ->
                            if (size.width > 0 && activeSeries.isNotEmpty()) {
                                val ratio = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                val nextIdx = (ratio * activeSeries.lastIndex).roundToInt()
                                    .coerceIn(0, activeSeries.lastIndex)
                                if (nextIdx != inspectedIndex) {
                                    inspectedIndex = nextIdx
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                        }
                    }
                    .pointerInput(activeSeries.size) {
                        detectHorizontalDragGestures { change, _ ->
                            change.consume()
                            if (size.width > 0 && activeSeries.isNotEmpty()) {
                                val ratio = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                                val nextIdx = (ratio * activeSeries.lastIndex).roundToInt()
                                    .coerceIn(0, activeSeries.lastIndex)
                                if (nextIdx != inspectedIndex) {
                                    inspectedIndex = nextIdx
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                        }
                    }
                    .padding(horizontal = 10.dp, vertical = 10.dp)
                    .testTag("historical_health_30d_canvas")
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    if (w <= 10f || h <= 10f || activeSeries.isEmpty()) return@Canvas

                    val domainSpan = (yAxisMax - yAxisMin).coerceAtLeast(1f)
                    fun yForHealth(pct: Float): Float {
                        val norm = ((pct - yAxisMin) / domainSpan).coerceIn(0f, 1f)
                        return h - (norm * h * 0.88f) - (h * 0.06f)
                    }

                    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)

                    for (i in 0..4) {
                        val gy = h * (i / 4f)
                        drawLine(
                            color = theme.outline.copy(alpha = 0.28f),
                            start = Offset(0f, gy),
                            end = Offset(w, gy),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = dashEffect
                        )
                    }

                    val stepX = w / (activeSeries.size - 1).coerceAtLeast(1)
                    val linePath = Path()
                    val areaPath = Path()

                    activeSeries.forEachIndexed { idx, point ->
                        val x = idx * stepX
                        val y = yForHealth(point.healthPercent)
                        if (idx == 0) {
                            linePath.moveTo(x, y)
                            areaPath.moveTo(x, h)
                            areaPath.lineTo(x, y)
                        } else {
                            val prevX = (idx - 1) * stepX
                            val prevY = yForHealth(activeSeries[idx - 1].healthPercent)
                            val ctrlX = (prevX + x) / 2f
                            linePath.cubicTo(ctrlX, prevY, ctrlX, y, x, y)
                            areaPath.cubicTo(ctrlX, prevY, ctrlX, y, x, y)
                        }
                        if (idx == activeSeries.lastIndex) {
                            areaPath.lineTo(x, h)
                            areaPath.close()
                        }
                    }

                    drawPath(
                        path = areaPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                theme.primaryAccent.copy(alpha = 0.34f),
                                theme.secondaryAccent.copy(alpha = 0.10f),
                                Color.Transparent
                            )
                        )
                    )

                    drawPath(
                        path = linePath,
                        color = theme.primaryAccent.copy(alpha = 0.24f),
                        style = Stroke(width = 6.2.dp.toPx(), cap = StrokeCap.Round)
                    )

                    drawPath(
                        path = linePath,
                        brush = Brush.horizontalGradient(
                            colors = listOf(theme.secondaryAccent, theme.primaryAccent)
                        ),
                        style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                    )

                    val activeX = safeInspectedIdx * stepX
                    val activeY = yForHealth(inspectedPoint.healthPercent)
                    drawLine(
                        color = theme.primaryAccent.copy(alpha = 0.72f),
                        start = Offset(activeX, 0f),
                        end = Offset(activeX, h),
                        strokeWidth = 1.5.dp.toPx(),
                        pathEffect = dashEffect
                    )
                    drawCircle(
                        color = theme.primaryAccent.copy(alpha = 0.30f),
                        radius = 9.5.dp.toPx(),
                        center = Offset(activeX, activeY)
                    )
                    drawCircle(
                        color = theme.surface,
                        radius = 5.4.dp.toPx(),
                        center = Offset(activeX, activeY)
                    )
                    drawCircle(
                        color = theme.primaryAccent,
                        radius = 3.8.dp.toPx(),
                        center = Offset(activeX, activeY)
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.92f),
                        radius = 1.6.dp.toPx(),
                        center = Offset(activeX, activeY)
                    )
                }
            }
        }

        val axisTicks = remember(activeSeries) {
            if (activeSeries.size <= 7) {
                activeSeries.map { it.shortAxisLabel }
            } else {
                val last = activeSeries.lastIndex
                listOf(
                    0,
                    (last * 0.25f).roundToInt(),
                    (last * 0.50f).roundToInt(),
                    (last * 0.75f).roundToInt(),
                    last
                ).distinct().map { activeSeries[it].shortAxisLabel }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 42.dp, end = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            axisTicks.forEach { tickLabel ->
                Text(
                    text = tickLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = if (tickLabel == "Today") theme.primaryAccent else theme.textSecondary,
                    fontWeight = if (tickLabel == "Today") FontWeight.Bold else FontWeight.Normal
                )
            }
        }
    }
}
