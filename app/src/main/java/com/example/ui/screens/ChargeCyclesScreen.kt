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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.ChargeSessionEntity
import com.example.ui.BatteryGuruUiState
import com.example.ui.theme.LocalAppVisualTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun ChargeCyclesScreen(
    uiState: BatteryGuruUiState,
    onOpenCalibrationDialog: () -> Unit,
    onDeleteSession: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalAppVisualTheme.current

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("cycles_screen_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = theme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, theme.outline, RoundedCornerShape(24.dp))
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "CUMULATIVE CHARGE CYCLES",
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.secondaryAccent
                            )
                            Text(
                                text = String.format(Locale.US, "%.2f Cycles", uiState.totalRecordedCycles),
                                style = MaterialTheme.typography.displaySmall,
                                color = theme.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Button(
                            onClick = onOpenCalibrationDialog,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = theme.primaryAccent,
                                contentColor = Color(0xFF001F0E)
                            ),
                            modifier = Modifier.testTag("cycles_add_charge_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Log Charge", fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "Battery Pulse tracks fractional Li-ion cycle wear on every charge. Charging from 20% to 80% incurs significantly less cathode voltage wear than charging to 100%.",
                        style = MaterialTheme.typography.bodySmall,
                        color = theme.textSecondary
                    )
                }
            }
        }

        uiState.activeSession?.let { active ->
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = theme.surfaceElevated),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.5.dp, theme.primaryAccent, RoundedCornerShape(20.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.BatteryChargingFull,
                                contentDescription = null,
                                tint = theme.primaryAccent
                            )
                            Text(
                                text = "ACTIVE CHARGE SESSION IN PROGRESS",
                                style = MaterialTheme.typography.labelMedium,
                                color = theme.primaryAccent
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "${active.startSoc}% → ${active.endSoc}% (Δ +${active.deltaSoc}%)  •  +${active.chargedMah.roundToInt()} mAh",
                            style = MaterialTheme.typography.titleMedium,
                            color = theme.textPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        val activeHealthStr = if (active.isCalibrationValid && active.estimatedFullCapacityMah != null) {
                            val estMah = active.estimatedFullCapacityMah.roundToInt()
                            val pct = (estMah.toFloat() / uiState.settings.designCapacityMah) * 100f
                            String.format(Locale.US, "Live Session Health: %.1f%% (%d mAh)", pct, estMah)
                        } else {
                            "Session Health: Calculating… (Need ≥15% ΔSoC, currently +${active.deltaSoc}%)"
                        }
                        Text(
                            text = activeHealthStr,
                            style = MaterialTheme.typography.labelMedium,
                            color = theme.secondaryAccent
                        )
                    }
                }
            }
        }

        if (uiState.completedSessions.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = theme.surface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, theme.outline, RoundedCornerShape(20.dp))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(theme.secondaryAccent.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Autorenew,
                                contentDescription = null,
                                tint = theme.secondaryAccent,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "No Completed Charge Sessions Yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = theme.textPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Battery Health is currently 'Calculating…'. Plug in your charger or tap 'Log Charge' above to record a calibration session and calculate per-charge mAh health.",
                            style = MaterialTheme.typography.bodySmall,
                            color = theme.textSecondary
                        )
                    }
                }
            }
        } else {
            item {
                Text(
                    text = "RECORDED CHARGE SESSIONS (${uiState.completedSessions.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = theme.textMuted
                )
            }

            items(uiState.completedSessions, key = { it.id }) { session ->
                ChargeSessionHistoryItem(
                    session = session,
                    designCapacityMah = uiState.settings.designCapacityMah,
                    onDelete = { onDeleteSession(session.id) }
                )
            }
        }
    }
}

@Composable
private fun ChargeSessionHistoryItem(
    session: ChargeSessionEntity,
    designCapacityMah: Int,
    onDelete: () -> Unit
) {
    val theme = LocalAppVisualTheme.current
    val dateFormat = SimpleDateFormat("MMM d, HH:mm", Locale.US)
    val dateLabel = dateFormat.format(Date(session.endTimeMs))

    val estMah = session.estimatedFullCapacityMah?.roundToInt()
    val dynamicHealthPct = estMah?.let {
        ((it.toFloat() / designCapacityMah.toFloat()) * 100f).coerceIn(40f, 108f)
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = theme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, theme.outline.copy(alpha = 0.75f), RoundedCornerShape(18.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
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
                            .clip(RoundedCornerShape(10.dp))
                            .background(theme.primaryAccent.copy(alpha = 0.16f))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "${session.startSoc}% → ${session.endSoc}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = theme.primaryAccent
                        )
                    }
                    Column {
                        Text(
                            text = "${session.chargerType}  •  Δ +${session.deltaSoc}%",
                            style = MaterialTheme.typography.titleSmall,
                            color = theme.textPrimary
                        )
                        Text(
                            text = dateLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = theme.textMuted
                        )
                    }
                }

                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Delete Charge Session",
                        tint = theme.textMuted
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(theme.surfaceElevated)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("CHARGED INPUT", style = MaterialTheme.typography.labelSmall, color = theme.textMuted)
                    Text(
                        text = "+${session.chargedMah.roundToInt()} mAh",
                        style = MaterialTheme.typography.labelLarge,
                        color = theme.secondaryAccent
                    )
                }

                Column {
                    Text("CALC. HEALTH", style = MaterialTheme.typography.labelSmall, color = theme.textMuted)
                    if (dynamicHealthPct != null && estMah != null) {
                        Text(
                            text = String.format(Locale.US, "%.1f%% (%d mAh)", dynamicHealthPct, estMah),
                            style = MaterialTheme.typography.labelLarge,
                            color = theme.primaryAccent
                        )
                    } else {
                        Text(
                            text = "Calculating (<15% Δ)",
                            style = MaterialTheme.typography.labelMedium,
                            color = theme.warningAccent
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text("CYCLE / TEMP", style = MaterialTheme.typography.labelSmall, color = theme.textMuted)
                    Text(
                        text = String.format(
                            Locale.US,
                            "+%.2f cyc • %.1f°C",
                            session.cycleIncrement,
                            session.peakTempC
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = theme.textSecondary
                    )
                }
            }
        }
    }
}
