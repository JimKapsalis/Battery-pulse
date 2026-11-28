package com.example.ui.screens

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
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.repository.BatteryHealthCalculationState
import com.example.ui.BatteryGuruUiState
import com.example.ui.components.HealthCalibrationDial
import com.example.ui.components.PerChargeCapacityBarChart
import com.example.ui.theme.LocalAppVisualTheme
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

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("health_screen_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(containerColor = theme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, theme.outline, RoundedCornerShape(26.dp))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    HealthCalibrationDial(healthState = healthState)

                    Spacer(modifier = Modifier.height(16.dp))

                    when (healthState) {
                        is BatteryHealthCalculationState.Calculating -> {
                            Text(
                                text = "Status: Calculating…",
                                style = MaterialTheme.typography.titleLarge,
                                color = theme.primaryAccent,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Battery Pulse never guesses your battery health with fake numbers. It measures real coulomb charge input (mAh) across each charge cycle (≥15% ΔSoC) and compares the extrapolated 100% capacity against your design capacity.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = theme.textSecondary
                            )
                        }

                        is BatteryHealthCalculationState.Calibrated -> {
                            val degradationMah = (healthState.designCapacityMah - healthState.estimatedCapacityMah)
                                .coerceAtLeast(0)
                            Text(
                                text = healthState.healthConditionLabel,
                                style = MaterialTheme.typography.titleLarge,
                                color = theme.primaryAccent,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Estimated Full Capacity: ${healthState.estimatedCapacityMah} mAh  •  Design: ${healthState.designCapacityMah} mAh (Wear: -$degradationMah mAh)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = theme.textSecondary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onOpenCalibrationDialog,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = theme.primaryAccent,
                                contentColor = Color(0xFF001F0E)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("health_record_charge_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AddChart,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Calibrate Charge", fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = onOpenDesignCapacityDialog,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Tune,
                                contentDescription = null,
                                tint = theme.secondaryAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Design mAh", color = theme.secondaryAccent)
                        }
                    }
                }
            }
        }

        item {
            PerChargeCapacityBarChart(
                sessions = uiState.completedSessions,
                designCapacityMah = uiState.settings.designCapacityMah
            )
        }

        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = theme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, theme.outline, RoundedCornerShape(20.dp))
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Info,
                            contentDescription = null,
                            tint = theme.secondaryAccent,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "HOW PER-CHARGE CALCULATION WORKS",
                            style = MaterialTheme.typography.labelLarge,
                            color = theme.secondaryAccent
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(theme.surfaceElevated)
                            .padding(12.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "1. Est. Full Capacity (mAh) = (Charged mAh / ΔSoC %) × 100",
                                style = MaterialTheme.typography.labelMedium,
                                color = theme.primaryAccent
                            )
                            Text(
                                text = "2. Charge Health (%) = (Est. Full Capacity / Design Capacity) × 100",
                                style = MaterialTheme.typography.labelMedium,
                                color = theme.secondaryAccent
                            )
                        }
                    }

                    val counterText = uiState.liveSnapshot.chargeCounterMah?.let {
                        "${it.roundToInt()} mAh reported by kernel"
                    } ?: "Integrated via mA × Δt"

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Hardware Coulomb Counter:",
                            style = MaterialTheme.typography.bodySmall,
                            color = theme.textMuted
                        )
                        Text(
                            text = counterText,
                            style = MaterialTheme.typography.labelMedium,
                            color = theme.textPrimary
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Android 16–17 Charging Policy HAL:",
                            style = MaterialTheme.typography.bodySmall,
                            color = theme.textMuted
                        )
                        Text(
                            text = uiState.liveSnapshot.chargingPolicyLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = theme.secondaryAccent
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "OS Thermal Status & Headroom:",
                            style = MaterialTheme.typography.bodySmall,
                            color = theme.textMuted
                        )
                        val headroomText = uiState.liveSnapshot.thermalHeadroomPercent?.let { " ($it% headroom)" } ?: ""
                        Text(
                            text = "${uiState.liveSnapshot.osThermalStatusLabel}$headroomText",
                            style = MaterialTheme.typography.labelMedium,
                            color = theme.primaryAccent
                        )
                    }

                    if (uiState.completedSessions.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        OutlinedButton(
                            onClick = onResetCalibrations,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("reset_calibrations_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteSweep,
                                contentDescription = null,
                                tint = theme.warningAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Clear Sessions & Reset to 'Calculating…'",
                                color = theme.warningAccent
                            )
                        }
                    }
                }
            }
        }
    }
}
