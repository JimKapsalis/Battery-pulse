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
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.SettingsApplications
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.telemetry.ThermalZone
import com.example.ui.BatteryGuruUiState
import com.example.ui.components.SystemSettingsHelper
import com.example.ui.components.ThermalWaveformCanvas
import com.example.ui.theme.LocalAppVisualTheme
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun ThermalProtectionScreen(
    uiState: BatteryGuruUiState,
    onUpdateThermalThreshold: (Float) -> Unit,
    onUpdateChargeLimit: (Int) -> Unit,
    onToggleBackgroundMonitor: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalAppVisualTheme.current
    val context = LocalContext.current
    val snap = uiState.liveSnapshot
    val tempF = (snap.temperatureC * 9f / 5f) + 32f

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("thermal_screen_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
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
                                text = "REAL-TIME CELL TEMPERATURE",
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.secondaryAccent
                            )
                            Text(
                                text = String.format(Locale.US, "%.1f°C  (%.1f°F)", snap.temperatureC, tempF),
                                style = MaterialTheme.typography.displaySmall,
                                color = theme.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        val zoneColor = when (snap.thermalStressZone) {
                            ThermalZone.COOL, ThermalZone.OPTIMAL -> theme.primaryAccent
                            ThermalZone.ELEVATED -> theme.warningAccent
                            ThermalZone.CRITICAL -> theme.dangerAccent
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(zoneColor.copy(alpha = 0.16f))
                                .border(1.dp, zoneColor.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = snap.thermalStressZone.label.uppercase(Locale.US),
                                style = MaterialTheme.typography.labelLarge,
                                color = zoneColor
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = snap.thermalStressZone.optimalAdvice,
                        style = MaterialTheme.typography.bodySmall,
                        color = theme.textSecondary
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(theme.surfaceElevated)
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("MIN TEMP", style = MaterialTheme.typography.labelSmall, color = theme.textMuted)
                            Text(
                                text = String.format(Locale.US, "%.1f°C", uiState.minRecordedTempC),
                                style = MaterialTheme.typography.titleMedium,
                                color = theme.secondaryAccent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("AVG TEMP", style = MaterialTheme.typography.labelSmall, color = theme.textMuted)
                            Text(
                                text = String.format(Locale.US, "%.1f°C", uiState.avgRecordedTempC),
                                style = MaterialTheme.typography.titleMedium,
                                color = theme.primaryAccent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("PEAK TEMP", style = MaterialTheme.typography.labelSmall, color = theme.textMuted)
                            Text(
                                text = String.format(Locale.US, "%.1f°C", uiState.peakRecordedTempC),
                                style = MaterialTheme.typography.titleMedium,
                                color = if (uiState.peakRecordedTempC >= 40f) theme.dangerAccent else theme.warningAccent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        item {
            ThermalWaveformCanvas(
                samples = uiState.thermalSamples,
                currentTempC = snap.temperatureC,
                thresholdTempC = uiState.settings.thermalAlertThresholdC
            )
        }

        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = theme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, theme.outline, RoundedCornerShape(22.dp))
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Thermostat,
                            contentDescription = null,
                            tint = theme.warningAccent
                        )
                        Text(
                            text = "THERMAL & CHARGE LIMIT PROTECTION",
                            style = MaterialTheme.typography.labelLarge,
                            color = theme.textPrimary
                        )
                    }

                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Overheat Alert Threshold",
                                style = MaterialTheme.typography.bodyMedium,
                                color = theme.textSecondary
                            )
                            Text(
                                text = "${uiState.settings.thermalAlertThresholdC.roundToInt()}°C",
                                style = MaterialTheme.typography.labelLarge,
                                color = theme.dangerAccent
                            )
                        }
                        Slider(
                            value = uiState.settings.thermalAlertThresholdC,
                            onValueChange = onUpdateThermalThreshold,
                            valueRange = 35f..48f,
                            steps = 12,
                            colors = SliderDefaults.colors(
                                thumbColor = theme.dangerAccent,
                                activeTrackColor = theme.dangerAccent
                            ),
                            modifier = Modifier.testTag("thermal_threshold_slider")
                        )
                    }

                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Optimal Charge Stop Target",
                                style = MaterialTheme.typography.bodyMedium,
                                color = theme.textSecondary
                            )
                            Text(
                                text = "${uiState.settings.chargeLimitAlertPercent}%",
                                style = MaterialTheme.typography.labelLarge,
                                color = theme.primaryAccent
                            )
                        }
                        Slider(
                            value = uiState.settings.chargeLimitAlertPercent.toFloat(),
                            onValueChange = { onUpdateChargeLimit(it.roundToInt()) },
                            valueRange = 75f..100f,
                            steps = 4,
                            colors = SliderDefaults.colors(
                                thumbColor = theme.primaryAccent,
                                activeTrackColor = theme.primaryAccent
                            ),
                            modifier = Modifier.testTag("charge_limit_slider")
                        )
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = theme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, theme.outline, RoundedCornerShape(22.dp))
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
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
                                imageVector = Icons.Filled.Eco,
                                contentDescription = null,
                                tint = theme.primaryAccent
                            )
                            Text(
                                text = "ECO-BACKGROUND & PERMISSIONS",
                                style = MaterialTheme.typography.labelLarge,
                                color = theme.primaryAccent
                            )
                        }

                        Switch(
                            checked = uiState.settings.isBackgroundServiceEnabled,
                            onCheckedChange = onToggleBackgroundMonitor,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color(0xFF001F0E),
                                checkedTrackColor = theme.primaryAccent
                            )
                        )
                    }

                    Text(
                        text = "• 0 CPU WakeLocks Held: Allows your processor to enter deep Doze sleep immediately when the screen turns off.\n• Event-Driven Kernel Broadcasts: Listens passively to OS ACTION_BATTERY_CHANGED events on battery.",
                        style = MaterialTheme.typography.bodySmall,
                        color = theme.textSecondary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { SystemSettingsHelper.openNotificationSettings(context) },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.NotificationsActive,
                                contentDescription = null,
                                tint = theme.primaryAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Notification Settings", style = MaterialTheme.typography.labelSmall, color = theme.primaryAccent)
                        }

                        OutlinedButton(
                            onClick = { SystemSettingsHelper.openBackgroundBatterySettings(context) },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SettingsApplications,
                                contentDescription = null,
                                tint = theme.secondaryAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Background Settings", style = MaterialTheme.typography.labelSmall, color = theme.secondaryAccent)
                        }
                    }
                }
            }
        }
    }
}
