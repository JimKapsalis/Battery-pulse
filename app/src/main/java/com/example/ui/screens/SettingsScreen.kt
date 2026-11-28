package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.SettingsApplications
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.repository.TelemetryBenchMode
import com.example.data.usage.AppUsageManager
import com.example.ui.BatteryGuruUiState
import com.example.ui.components.SystemSettingsHelper
import com.example.ui.theme.AppVisualTheme
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalAppVisualTheme
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun SettingsScreen(
    uiState: BatteryGuruUiState,
    onSelectTheme: (String) -> Unit,
    onUpdateRefreshInterval: (Int) -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onToggleBackgroundMonitor: (Boolean) -> Unit,
    onUpdateThermalThreshold: (Float) -> Unit,
    onUpdateChargeLimit: (Int) -> Unit,
    onSelectBenchMode: (TelemetryBenchMode) -> Unit,
    onOpenHardwareScannerWizard: () -> Unit,
    onOpenDesignCapacityDialog: () -> Unit,
    onResetCalibrations: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalAppVisualTheme.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var showResetConfirmDialog by remember { mutableStateOf(false) }

    var hasNotifPerm by remember { mutableStateOf(SystemSettingsHelper.hasNotificationPermission(context)) }
    var hasBgPerm by remember { mutableStateOf(SystemSettingsHelper.isIgnoringBatteryOptimizations(context)) }
    var hasUsagePerm by remember { mutableStateOf(AppUsageManager.hasUsageStatsPermission(context)) }

    val refreshPermissionsState = {
        hasNotifPerm = SystemSettingsHelper.hasNotificationPermission(context)
        hasBgPerm = SystemSettingsHelper.isIgnoringBatteryOptimizations(context)
        hasUsagePerm = AppUsageManager.hasUsageStatsPermission(context)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshPermissionsState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            refreshPermissionsState()
            delay(900L)
        }
    }

    if (showResetConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showResetConfirmDialog = false },
            containerColor = theme.surface,
            title = {
                Text(
                    text = "Reset Calibration Data?",
                    style = MaterialTheme.typography.titleLarge,
                    color = theme.textPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "This will clear all logged charge sessions and reset battery health calculation back to \"Calculating…\".",
                    style = MaterialTheme.typography.bodyMedium,
                    color = theme.textSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onResetCalibrations()
                        showResetConfirmDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = theme.dangerAccent,
                        contentColor = Color.White
                    )
                ) {
                    Text("Reset All")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirmDialog = false }) {
                    Text("Cancel", color = theme.textSecondary)
                }
            }
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Battery Background Monitor & Notifications Card (Primary Settings Section)
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = theme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, theme.outline.copy(alpha = 0.5f), RoundedCornerShape(22.dp))
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(theme.primaryAccent.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.BatteryChargingFull,
                                contentDescription = null,
                                tint = theme.primaryAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "BACKGROUND & NOTIFICATIONS",
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.secondaryAccent
                            )
                            Text(
                                text = "Battery Background Monitor",
                                style = MaterialTheme.typography.titleMedium,
                                color = theme.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Battery Background Monitor Toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Battery Background Monitor",
                                style = MaterialTheme.typography.titleSmall,
                                color = theme.textPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "24/7 zero-wakelock charge tracking & thermal protection",
                                style = MaterialTheme.typography.bodySmall,
                                color = theme.textSecondary
                            )
                        }
                        Switch(
                            checked = uiState.settings.isBackgroundServiceEnabled,
                            onCheckedChange = onToggleBackgroundMonitor,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color(0xFF001F0E),
                                checkedTrackColor = theme.primaryAccent,
                                uncheckedThumbColor = theme.textSecondary,
                                uncheckedTrackColor = theme.surfaceElevated
                            ),
                            modifier = Modifier.testTag("bg_service_switch")
                        )
                    }

                    // Persistent Status Bar Notification Toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Status Bar Live Notification",
                                style = MaterialTheme.typography.titleSmall,
                                color = theme.textPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Live mA, °C, and % readout in status bar",
                                style = MaterialTheme.typography.bodySmall,
                                color = theme.textSecondary
                            )
                        }
                        Switch(
                            checked = uiState.settings.isNotificationsEnabled,
                            onCheckedChange = onToggleNotifications,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color(0xFF001F0E),
                                checkedTrackColor = theme.secondaryAccent,
                                uncheckedThumbColor = theme.textSecondary,
                                uncheckedTrackColor = theme.surfaceElevated
                            ),
                            modifier = Modifier.testTag("notification_toggle_switch")
                        )
                    }

                    // Background Refresh Rate (1-3-5-10)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Background Refresh Interval (1-3-5-10s)",
                            style = MaterialTheme.typography.titleSmall,
                            color = theme.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "How frequently telemetry & notifications refresh",
                            style = MaterialTheme.typography.bodySmall,
                            color = theme.textSecondary
                        )

                        val intervals = listOf(
                            1 to "1s",
                            3 to "3s",
                            5 to "5s",
                            10 to "10s"
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            intervals.forEach { (seconds, label) ->
                                val isSelected = uiState.settings.refreshIntervalSeconds == seconds
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { onUpdateRefreshInterval(seconds) },
                                    label = {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                            fontFamily = JetBrainsMonoFontFamily
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = theme.primaryAccent.copy(alpha = 0.22f),
                                        selectedLabelColor = theme.primaryAccent,
                                        containerColor = theme.surfaceElevated,
                                        labelColor = theme.textSecondary
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("refresh_rate_$seconds")
                                )
                            }
                        }
                    }

                    // System Settings Buttons (automatically disappear once granted)
                    if (!hasNotifPerm || !hasBgPerm || !hasUsagePerm) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (!hasNotifPerm) {
                                OutlinedButton(
                                    onClick = { SystemSettingsHelper.openNotificationSettings(context) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("settings_notif_system_btn"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.NotificationsActive,
                                        contentDescription = null,
                                        tint = theme.primaryAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Notifications",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = theme.primaryAccent
                                    )
                                }
                            }

                            if (!hasBgPerm) {
                                OutlinedButton(
                                    onClick = { SystemSettingsHelper.openBackgroundBatterySettings(context) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("settings_bg_system_btn"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.SettingsApplications,
                                        contentDescription = null,
                                        tint = theme.secondaryAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Background Perms",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = theme.secondaryAccent
                                    )
                                }
                            }

                            if (!hasUsagePerm) {
                                OutlinedButton(
                                    onClick = { AppUsageManager.openUsageAccessSettings(context) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("settings_usage_system_btn"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.SettingsApplications,
                                        contentDescription = null,
                                        tint = theme.warningAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Usage Access",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = theme.warningAccent
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Visual Themes Section
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = theme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, theme.outline.copy(alpha = 0.5f), RoundedCornerShape(22.dp))
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(theme.primaryAccent.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Palette,
                                contentDescription = null,
                                tint = theme.primaryAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "THEMES & ACCENTS",
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.secondaryAccent
                            )
                            Text(
                                text = "App Appearance",
                                style = MaterialTheme.typography.titleMedium,
                                color = theme.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppVisualTheme.entries.forEach { candidate ->
                            val isSelected = candidate.id == uiState.settings.selectedThemeId
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(candidate.surfaceElevated)
                                    .border(
                                        width = if (isSelected) 2.dp else 1.dp,
                                        color = if (isSelected) candidate.primaryAccent else candidate.outline.copy(alpha = 0.4f),
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable { onSelectTheme(candidate.id) }
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                                    .testTag("theme_card_${candidate.id}"),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
                                        Box(
                                            modifier = Modifier
                                                .size(22.dp)
                                                .clip(CircleShape)
                                                .background(candidate.primaryAccent)
                                                .border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(22.dp)
                                                .clip(CircleShape)
                                                .background(candidate.secondaryAccent)
                                                .border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape)
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = candidate.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = candidate.textPrimary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = candidate.subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = candidate.textSecondary
                                        )
                                    }
                                }

                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = "Selected",
                                        tint = candidate.primaryAccent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Hardware Calibration & Components Section
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = theme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, theme.outline.copy(alpha = 0.5f), RoundedCornerShape(22.dp))
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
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
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(theme.primaryAccent.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Memory,
                                    contentDescription = null,
                                    tint = theme.primaryAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "HARDWARE & CALIBRATION",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = theme.primaryAccent
                                )
                                Text(
                                    text = "Battery Components & Capacity",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = theme.textPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Button(
                            onClick = onOpenDesignCapacityDialog,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = theme.surfaceElevated,
                                contentColor = theme.primaryAccent
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("settings_edit_capacity_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Tune,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("${uiState.settings.designCapacityMah} mAh")
                        }
                    }

                    // Android 16–17 Battery & Thermal HAL Status Summary
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(theme.surfaceElevated)
                            .border(1.dp, theme.outline.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Android 16–17 Battery & Thermal HAL",
                                style = MaterialTheme.typography.labelMedium,
                                color = theme.secondaryAccent,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${uiState.liveSnapshot.androidReleaseLabel} • ${uiState.liveSnapshot.chargingPolicyLabel} • ${uiState.liveSnapshot.osThermalStatusLabel}",
                                style = MaterialTheme.typography.bodySmall,
                                color = theme.textSecondary,
                                fontFamily = JetBrainsMonoFontFamily
                            )
                        }
                    }

                    // Open First Setup Calibrating & Battery Components Screen
                    Button(
                        onClick = onOpenHardwareScannerWizard,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = theme.primaryAccent,
                            contentColor = Color(0xFF001F0E)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("rescan_battery_components_btn"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Radar,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Open Calibrating & Battery Components",
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // Reset Calibration
                    OutlinedButton(
                        onClick = { showResetConfirmDialog = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = theme.dangerAccent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_reset_calibration_btn"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.RestartAlt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Reset All Calibration Data")
                    }
                }
            }
        }

        // 4. Thermal Protection & Charge Limit Alerts
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = theme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, theme.outline.copy(alpha = 0.5f), RoundedCornerShape(22.dp))
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(theme.warningAccent.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Thermostat,
                                contentDescription = null,
                                tint = theme.warningAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "PROTECTION ALERTS",
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.warningAccent
                            )
                            Text(
                                text = "Thermal & Charge Limits",
                                style = MaterialTheme.typography.titleMedium,
                                color = theme.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Overheat Alert Threshold
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "High Temperature Alert",
                                style = MaterialTheme.typography.titleSmall,
                                color = theme.textPrimary
                            )
                            Text(
                                text = "Current: ${String.format(Locale.US, "%.1f°C", uiState.liveSnapshot.temperatureC)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.primaryAccent
                            )
                        }

                        val tempThresholds = listOf(38f, 40f, 42f, 45f)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            tempThresholds.forEach { temp ->
                                val isSelected = uiState.settings.thermalAlertThresholdC == temp
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { onUpdateThermalThreshold(temp) },
                                    label = { Text("${temp.toInt()}°C") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = theme.warningAccent.copy(alpha = 0.22f),
                                        selectedLabelColor = theme.warningAccent,
                                        containerColor = theme.surfaceElevated,
                                        labelColor = theme.textSecondary
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("temp_threshold_${temp.toInt()}")
                                )
                            }
                        }
                    }

                    // Charge Limit Alert
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Charge Target Alert",
                            style = MaterialTheme.typography.titleSmall,
                            color = theme.textPrimary
                        )
                        Text(
                            text = "Notifies you when battery reaches target to prevent high-voltage wear",
                            style = MaterialTheme.typography.bodySmall,
                            color = theme.textSecondary
                        )

                        val chargeLimits = listOf(80, 85, 90, 100)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            chargeLimits.forEach { limit ->
                                val isSelected = uiState.settings.chargeLimitAlertPercent == limit
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { onUpdateChargeLimit(limit) },
                                    label = { Text("$limit%") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = theme.primaryAccent.copy(alpha = 0.22f),
                                        selectedLabelColor = theme.primaryAccent,
                                        containerColor = theme.surfaceElevated,
                                        labelColor = theme.textSecondary
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("charge_limit_$limit")
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
