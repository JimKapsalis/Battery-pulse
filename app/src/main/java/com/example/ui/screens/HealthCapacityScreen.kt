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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddChart
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.repository.BatteryHealthCalculationState
import com.example.ui.BatteryGuruUiState
import com.example.ui.components.HealthCalibrationDial
import com.example.ui.components.PerChargeCapacityBarChart
import com.example.ui.theme.LocalAppVisualTheme
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun HealthCapacityScreen(
    uiState: BatteryGuruUiState,
    onOpenCalibrationDialog: () -> Unit,
    onOpenDesignCapacityDialog: () -> Unit,
    onResetCalibrations: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalAppVisualTheme.current
    val healthState = uiState.healthState
    val snap = uiState.liveSnapshot

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("health_screen_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Battery Condition Hero Card (matching screenshot-3.jpg)
        item {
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
                        .padding(20.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Battery Condition",
                            style = MaterialTheme.typography.titleMedium,
                            color = theme.textPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = snap.osHealthLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = theme.secondaryAccent,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        HealthCalibrationDial(healthState = healthState)
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = "Battery Health",
                        style = MaterialTheme.typography.bodySmall,
                        color = theme.textSecondary
                    )

                    when (healthState) {
                        is BatteryHealthCalculationState.Calculating -> {
                            Text(
                                text = "Calculating…",
                                style = MaterialTheme.typography.headlineMedium,
                                color = theme.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            val counterMah = snap.chargeCounterMah?.roundToInt() ?: 0
                            Text(
                                text = "Current Coulomb Charge: $counterMah mAh / ${uiState.settings.designCapacityMah} mAh (Original)",
                                style = MaterialTheme.typography.bodySmall,
                                color = theme.textSecondary
                            )
                        }
                        is BatteryHealthCalculationState.Calibrated -> {
                            Text(
                                text = String.format(Locale.US, "%.1f%%", healthState.healthPercent),
                                style = MaterialTheme.typography.headlineMedium,
                                color = theme.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Estimated Capacity: ${healthState.estimatedCapacityMah} mAh / ${healthState.designCapacityMah} mAh (Original)",
                                style = MaterialTheme.typography.bodySmall,
                                color = theme.textSecondary
                            )
                        }
                    }
                }
            }
        }

        // 2. Battery Statistics 2-Column Row: Wear Rate & Charge Cycles (matching screenshot-3.jpg)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Battery Statistics",
                    style = MaterialTheme.typography.titleMedium,
                    color = theme.textPrimary,
                    fontWeight = FontWeight.Bold
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Left Card: Wear Rate & Mini Downward Trend Curve
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = theme.surface),
                        modifier = Modifier
                            .weight(1f)
                            .border(1.dp, theme.outline.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Wear Rate:",
                                style = MaterialTheme.typography.bodySmall,
                                color = theme.textSecondary
                            )
                            val wearText = when (healthState) {
                                is BatteryHealthCalculationState.Calculating ->
                                    String.format(Locale.US, "%.2fx stress", snap.cycleWearRateMultiplier)
                                is BatteryHealthCalculationState.Calibrated -> {
                                    val wearPct = (100f - healthState.healthPercent).coerceAtLeast(0f)
                                    String.format(Locale.US, "%.1f%%", wearPct)
                                }
                            }
                            Text(
                                text = wearText,
                                style = MaterialTheme.typography.headlineSmall,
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
                                        colors = listOf(
                                            theme.secondaryAccent.copy(alpha = 0.28f),
                                            Color.Transparent
                                        )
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
                    }

                    // Right Card: Charge Cycles & HAL Info
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = theme.surface),
                        modifier = Modifier
                            .weight(1f)
                            .border(1.dp, theme.outline.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Charge Cycles:",
                                style = MaterialTheme.typography.bodySmall,
                                color = theme.textSecondary
                            )
                            val cyclesText = snap.osReportedCycleCount?.toString()
                                ?: String.format(Locale.US, "%.2f", uiState.totalRecordedCycles)
                            Text(
                                text = cyclesText,
                                style = MaterialTheme.typography.headlineSmall,
                                color = theme.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Policy: ${snap.chargingPolicyLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.secondaryAccent
                            )
                            Text(
                                text = "Thermal: ${snap.osThermalStatusLabel} (${snap.thermalHeadroomPercent}%)",
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.primaryAccent
                            )
                        }
                    }
                }
            }
        }

        // 3. Charging Calibration Section (matching screenshot-3.jpg)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Charging Calibration",
                    style = MaterialTheme.typography.titleMedium,
                    color = theme.textPrimary,
                    fontWeight = FontWeight.Bold
                )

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
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        PerChargeCapacityBarChart(
                            sessions = uiState.completedSessions,
                            designCapacityMah = uiState.settings.designCapacityMah
                        )

                        OutlinedButton(
                            onClick = onOpenCalibrationDialog,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("health_record_charge_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AddChart,
                                contentDescription = null,
                                tint = theme.secondaryAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Recalibrate Battery",
                                color = theme.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onOpenDesignCapacityDialog,
                                shape = RoundedCornerShape(50),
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
                                    text = "Design: ${uiState.settings.designCapacityMah} mAh",
                                    color = theme.secondaryAccent
                                )
                            }

                            if (uiState.completedSessions.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = onResetCalibrations,
                                    shape = RoundedCornerShape(50),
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
                    }
                }
            }
        }
    }
}
