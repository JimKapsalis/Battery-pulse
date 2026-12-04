package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalAppVisualTheme
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecordCalibrationChargeDialog(
    designCapacityMah: Int,
    currentTempC: Float,
    onDismiss: () -> Unit,
    onConfirmRecord: (
        startSoc: Int,
        endSoc: Int,
        chargedMah: Float,
        peakTempC: Float,
        avgCurrentMa: Int,
        chargerType: String,
        durationMinutes: Int
    ) -> Unit
) {
    val theme = LocalAppVisualTheme.current
    var startSoc by remember { mutableIntStateOf(18) }
    var endSoc by remember { mutableIntStateOf(88) }
    val deltaSoc = (endSoc - startSoc).coerceAtLeast(1)

    var chargedMahText by remember(startSoc, endSoc, designCapacityMah) {
        val defaultMah = ((deltaSoc / 100f) * designCapacityMah * 0.955f).roundToInt()
        mutableStateOf(defaultMah.toString())
    }
    var peakTemp by remember { mutableFloatStateOf((currentTempC + 4.2f).coerceIn(28f, 44f)) }
    var chargerType by remember { mutableStateOf("AC Fast Charger") }

    val parsedMah = chargedMahText.toFloatOrNull() ?: ((deltaSoc / 100f) * designCapacityMah * 0.95f)
    val previewEstimatedCapacity = if (deltaSoc >= 15) {
        (parsedMah / deltaSoc.toFloat()) * 100f
    } else null
    val previewHealthPct = previewEstimatedCapacity?.let { (it / designCapacityMah.toFloat()) * 100f }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = theme.surface,
        titleContentColor = theme.textPrimary,
        textContentColor = theme.textSecondary,
        shape = RoundedCornerShape(24.dp),
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Calibrate Per-Charge Health",
                    style = MaterialTheme.typography.titleLarge,
                    color = theme.textPrimary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Log a completed charge cycle (≥15% ΔSoC) for coulomb capacity calibration",
                    style = MaterialTheme.typography.bodySmall,
                    color = theme.textSecondary
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "QUICK PRESETS",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = theme.secondaryAccent,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = startSoc == 15 && endSoc == 90,
                        onClick = {
                            startSoc = 15
                            endSoc = 90
                            val mah = ((75 / 100f) * designCapacityMah * 0.96f).roundToInt()
                            chargedMahText = mah.toString()
                            chargerType = "AC Fast Charger"
                        },
                        label = { Text("15% → 90% (96%)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = theme.primaryAccent.copy(alpha = 0.2f),
                            selectedLabelColor = theme.primaryAccent
                        )
                    )
                    FilterChip(
                        selected = startSoc == 10 && endSoc == 100,
                        onClick = {
                            startSoc = 10
                            endSoc = 100
                            val mah = ((90 / 100f) * designCapacityMah * 0.935f).roundToInt()
                            chargedMahText = mah.toString()
                            chargerType = "USB-PD SuperFast"
                        },
                        label = { Text("10% → 100% Full") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = theme.secondaryAccent.copy(alpha = 0.2f),
                            selectedLabelColor = theme.secondaryAccent
                        )
                    )
                }

                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Start: $startSoc%",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = theme.textPrimary
                        )
                        Text(
                            text = "End: $endSoc% (Δ +$deltaSoc%)",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = theme.primaryAccent,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Slider(
                        value = startSoc.toFloat(),
                        onValueChange = { startSoc = it.roundToInt().coerceAtMost(endSoc - 5) },
                        valueRange = 1f..85f,
                        colors = SliderDefaults.colors(
                            thumbColor = theme.secondaryAccent,
                            activeTrackColor = theme.secondaryAccent
                        )
                    )
                    Slider(
                        value = endSoc.toFloat(),
                        onValueChange = { endSoc = it.roundToInt().coerceAtLeast(startSoc + 5) },
                        valueRange = 20f..100f,
                        colors = SliderDefaults.colors(
                            thumbColor = theme.primaryAccent,
                            activeTrackColor = theme.primaryAccent
                        )
                    )
                }

                OutlinedTextField(
                    value = chargedMahText,
                    onValueChange = { input ->
                        if (input.all { it.isDigit() || it == '.' }) {
                            chargedMahText = input
                        }
                    },
                    label = { Text("Coulomb Input Charged (mAh)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = theme.primaryAccent,
                        unfocusedBorderColor = theme.outline,
                        focusedTextColor = theme.textPrimary,
                        unfocusedTextColor = theme.textPrimary
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("calibration_mah_input")
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(theme.surfaceElevated)
                        .border(1.dp, theme.outline.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                        .padding(12.dp)
                ) {
                    Text(
                        text = "PER-CHARGE CALCULATION PREVIEW",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = theme.secondaryAccent,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    if (previewEstimatedCapacity != null && previewHealthPct != null) {
                        Text(
                            text = String.format(
                                Locale.US,
                                "Est. Capacity: %d mAh  •  Health: %.1f%%",
                                previewEstimatedCapacity.roundToInt(),
                                previewHealthPct
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = theme.primaryAccent,
                            fontWeight = FontWeight.Bold
                        )
                    } else {
                        Text(
                            text = "Status: Calculating… (Requires ΔSoC ≥ 15%)",
                            style = MaterialTheme.typography.titleSmall,
                            color = theme.textSecondary
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val mah = chargedMahText.toFloatOrNull()
                        ?: ((deltaSoc / 100f) * designCapacityMah * 0.95f)
                    onConfirmRecord(
                        startSoc,
                        endSoc,
                        mah,
                        peakTemp,
                        2150,
                        chargerType,
                        (deltaSoc * 0.85f).roundToInt().coerceAtLeast(15)
                    )
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = theme.primaryAccent,
                    contentColor = if (theme.isDark) Color(0xFF001F0E) else Color.White
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("confirm_calibration_button")
            ) {
                Text("Save Charge & Calculate", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = theme.textSecondary)
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DesignCapacityDialog(
    currentDesignCapacityMah: Int,
    onDismiss: () -> Unit,
    onSaveCapacity: (Int) -> Unit
) {
    val theme = LocalAppVisualTheme.current
    var capacityInput by remember { mutableStateOf(currentDesignCapacityMah.toString()) }
    val presets = listOf(3700, 4000, 4500, 5000, 5500, 6000)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = theme.surface,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = "Factory Design Capacity",
                style = MaterialTheme.typography.titleLarge,
                color = theme.textPrimary,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Battery Pulse calculates Health % by comparing your per-charge estimated full capacity against your phone's rated design capacity (mAh).",
                    style = MaterialTheme.typography.bodySmall,
                    color = theme.textSecondary
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    presets.forEach { preset ->
                        FilterChip(
                            selected = capacityInput == preset.toString(),
                            onClick = { capacityInput = preset.toString() },
                            label = {
                                Text(
                                    text = "$preset mAh",
                                    fontFamily = JetBrainsMonoFontFamily
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = theme.secondaryAccent.copy(alpha = 0.22f),
                                selectedLabelColor = theme.secondaryAccent
                            )
                        )
                    }
                }

                OutlinedTextField(
                    value = capacityInput,
                    onValueChange = { str ->
                        if (str.all { it.isDigit() } && str.length <= 5) {
                            capacityInput = str
                        }
                    },
                    label = { Text("Rated Design Capacity (mAh)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = theme.primaryAccent,
                        unfocusedBorderColor = theme.outline,
                        focusedTextColor = theme.textPrimary,
                        unfocusedTextColor = theme.textPrimary
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("design_capacity_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val value = capacityInput.toIntOrNull()?.coerceIn(1000, 20000) ?: currentDesignCapacityMah
                    onSaveCapacity(value)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = theme.primaryAccent,
                    contentColor = if (theme.isDark) Color(0xFF001F0E) else Color.White
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("save_design_capacity_button")
            ) {
                Text("Update Capacity", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Cancel", color = theme.textSecondary)
            }
        }
    )
}
