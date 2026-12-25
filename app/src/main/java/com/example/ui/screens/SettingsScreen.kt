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
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.SettingsApplications
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import com.example.BuildConfig
import com.example.data.repository.TelemetryBenchMode
import com.example.data.usage.AppUsageManager
import com.example.ui.BatteryGuruUiState
import com.example.ui.components.GlassModalSheetDialog
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.StatusPillBadge
import com.example.ui.components.SystemSettingsHelper
import com.example.ui.components.TelemetryCard
import com.example.ui.theme.AppVisualTheme
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalAppVisualTheme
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
    onToggleBackgroundAutoReset: (Boolean) -> Unit = {},
    onManualBackgroundReset: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val theme = LocalAppVisualTheme.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var showResetConfirmDialog by remember { mutableStateOf(false) }
    var showWhatsNewDialog by remember { mutableStateOf(false) }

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
        refreshPermissionsState()
    }

    if (showResetConfirmDialog) {
        GlassModalSheetDialog(
            onDismiss = { showResetConfirmDialog = false },
            modifier = Modifier.testTag("reset_calibration_confirm_dialog")
        ) {
            Text(
                text = "Reset Calibration Data?",
                style = MaterialTheme.typography.titleLarge,
                color = theme.textPrimary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "This will clear all logged charge sessions and reset battery health calculation back to \"Calculating…\".",
                style = MaterialTheme.typography.bodyMedium,
                color = theme.textSecondary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TextButton(
                    onClick = { showResetConfirmDialog = false },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancel", color = theme.textSecondary)
                }
                Button(
                    onClick = {
                        onResetCalibrations()
                        showResetConfirmDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = theme.dangerAccent,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("confirm_reset_calibrations_btn")
                ) {
                    Text("Reset All", fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (showWhatsNewDialog) {
        GlassModalSheetDialog(
            onDismiss = { showWhatsNewDialog = false },
            modifier = Modifier.testTag("whats_new_dialog")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "What's New in v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.titleLarge,
                        color = theme.textPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Build ${BuildConfig.VERSION_CODE} • Release Update",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = theme.primaryAccent
                    )
                }
                StatusPillBadge(text = "LATEST", color = theme.primaryAccent)
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "• Theme-synced Home Widget: Widget accents, light/dark polarity, and charging target pill now follow your active app theme.",
                    style = MaterialTheme.typography.bodySmall,
                    color = theme.textSecondary
                )
                Text(
                    text = "• Seamless update recovery: Background monitoring now resumes automatically after installing app updates (MY_PACKAGE_REPLACED).",
                    style = MaterialTheme.typography.bodySmall,
                    color = theme.textSecondary
                )
                Text(
                    text = "• Unified SOT & Sleep tab: SOT Lost, Standby Lost, Power Share Split, and Deep Sleep live together with consistent BatteryLossCalculator math.",
                    style = MaterialTheme.typography.bodySmall,
                    color = theme.textSecondary
                )
                Text(
                    text = "• Fixed SOT & Sleep accuracy: Persists screen state, syncs OS screen events across restarts, splits kernel deep sleep properly, and shows Measuring until real sleep data arrives.",
                    style = MaterialTheme.typography.bodySmall,
                    color = theme.textSecondary
                )
                Text(
                    text = "• Accurate Background App Usage: Captures background-only services (music, GPS, messaging), reads OS foreground-service totals, and shows background-only % drained.",
                    style = MaterialTheme.typography.bodySmall,
                    color = theme.textSecondary
                )
                Text(
                    text = "• Upgraded Liquid-Glass Circles & Charts: Specular inner discs, concentric orbital rings, luminous glow halos, glowing endpoint orbs, and frosted capsule bar rails across all screens.",
                    style = MaterialTheme.typography.bodySmall,
                    color = theme.textSecondary
                )
                Text(
                    text = "• In-app Version & Release Notes: Check your installed build and changelog anytime right from Settings.",
                    style = MaterialTheme.typography.bodySmall,
                    color = theme.textSecondary
                )
            }
            Button(
                onClick = { showWhatsNewDialog = false },
                colors = ButtonDefaults.buttonColors(
                    containerColor = theme.primaryAccent,
                    contentColor = if (theme.isDark) Color(0xFF001F0E) else Color.White
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("close_whats_new_btn")
            ) {
                Text("Got it", fontWeight = FontWeight.Bold)
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Battery Background Monitor, Eco Auto-Reset & Notifications Card
        item {
            TelemetryCard(cornerRadius = 20.dp, contentPadding = 16.dp) {
                SectionHeaderRow(
                    icon = Icons.Filled.BatteryChargingFull,
                    eyebrow = "ECO ENGINE & NOTIFICATIONS",
                    title = "Battery Background Monitor",
                    trailing = {
                        StatusPillBadge(
                            text = if (uiState.settings.isBackgroundAutoResetEnabled) "ECO ON" else "MANUAL",
                            color = theme.primaryAccent
                        )
                    }
                )

                // Battery Background Monitor Toggle
                SettingsSwitchRow(
                    title = "Battery Background Monitor",
                    subtitle = "24/7 zero-wakelock charge tracking & thermal protection",
                    checked = uiState.settings.isBackgroundServiceEnabled,
                    onCheckedChange = onToggleBackgroundMonitor,
                    trackColor = theme.primaryAccent,
                    testTag = "bg_service_switch"
                )

                HorizontalDivider(color = theme.outline.copy(alpha = 0.25f))

                // Background Auto-Reset (Eco Efficiency Mode) Toggle
                SettingsSwitchRow(
                    title = "Background Auto-Reset (Eco Mode)",
                    subtitle = "Auto-resets SOT & Sleep on unplug / full charge / midnight & trims RAM for 0% idle drain",
                    checked = uiState.settings.isBackgroundAutoResetEnabled,
                    onCheckedChange = onToggleBackgroundAutoReset,
                    trackColor = theme.primaryAccent,
                    testTag = "bg_auto_reset_switch"
                )

                HorizontalDivider(color = theme.outline.copy(alpha = 0.25f))

                // Persistent Status Bar Notification Toggle
                SettingsSwitchRow(
                    title = "Status Bar Live Notification",
                    subtitle = "Live mA, °C, and % readout in status bar",
                    checked = uiState.settings.isNotificationsEnabled,
                    onCheckedChange = onToggleNotifications,
                    trackColor = theme.secondaryAccent,
                    testTag = "notification_toggle_switch"
                )

                // Quick Manual Background Session & Memory Reset Button
                OutlinedButton(
                    onClick = onManualBackgroundReset,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_bg_reset_btn"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.RestartAlt,
                        contentDescription = null,
                        tint = theme.primaryAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Reset Background Session & Free RAM Now",
                        color = theme.primaryAccent,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Background Refresh Rate (1-3-5-10)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Foreground Telemetry Refresh (1-3-5-10s)",
                        style = MaterialTheme.typography.titleSmall,
                        color = theme.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    val intervals = listOf(1 to "1s", 3 to "3s", 5 to "5s", 10 to "10s")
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

                // Compact Missing System Permission Buttons (auto-hide when granted)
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
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.NotificationsActive,
                                    contentDescription = null,
                                    tint = theme.primaryAccent,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Notif", style = MaterialTheme.typography.labelSmall, color = theme.primaryAccent)
                            }
                        }

                        if (!hasBgPerm) {
                            OutlinedButton(
                                onClick = { SystemSettingsHelper.openBackgroundBatterySettings(context) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_bg_system_btn"),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.SettingsApplications,
                                    contentDescription = null,
                                    tint = theme.secondaryAccent,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("BG Perm", style = MaterialTheme.typography.labelSmall, color = theme.secondaryAccent)
                            }
                        }

                        if (!hasUsagePerm) {
                            OutlinedButton(
                                onClick = { AppUsageManager.openUsageAccessSettings(context) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_usage_system_btn"),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.SettingsApplications,
                                    contentDescription = null,
                                    tint = theme.warningAccent,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Usage", style = MaterialTheme.typography.labelSmall, color = theme.warningAccent)
                            }
                        }
                    }
                }
            }
        }

        // 2. Visual Themes Section
        item {
            TelemetryCard(cornerRadius = 20.dp, contentPadding = 16.dp) {
                SectionHeaderRow(
                    icon = Icons.Filled.Palette,
                    eyebrow = "THEMES & ACCENTS",
                    title = "App Appearance"
                )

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

        // 3. Hardware Calibration & Components Section
        item {
            TelemetryCard(cornerRadius = 20.dp, contentPadding = 16.dp) {
                SectionHeaderRow(
                    icon = Icons.Filled.Memory,
                    eyebrow = "HARDWARE & CALIBRATION",
                    title = "Battery Components",
                    trailing = {
                        Button(
                            onClick = onOpenDesignCapacityDialog,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = theme.surfaceElevated,
                                contentColor = theme.primaryAccent
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("settings_edit_capacity_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Tune,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${uiState.settings.designCapacityMah} mAh",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(theme.surfaceElevated)
                        .border(1.dp, theme.outline.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "ANDROID BATTERY & THERMAL HAL",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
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

                Button(
                    onClick = onOpenHardwareScannerWizard,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = theme.primaryAccent,
                        contentColor = if (theme.isDark) Color(0xFF001F0E) else Color.White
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
                        text = "Open Setup & Battery Profile",
                        fontWeight = FontWeight.Bold
                    )
                }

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

        // 4. Thermal Protection & Charge Limit Alerts
        item {
            TelemetryCard(cornerRadius = 20.dp, contentPadding = 16.dp) {
                SectionHeaderRow(
                    icon = Icons.Filled.Thermostat,
                    eyebrow = "PROTECTION ALERTS",
                    title = "Thermal & Charge Limits",
                    iconTint = theme.warningAccent,
                    trailing = {
                        StatusPillBadge(
                            text = String.format(Locale.US, "%.1f°C", uiState.liveSnapshot.temperatureC),
                            color = theme.primaryAccent
                        )
                    }
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "High Temperature Alert",
                        style = MaterialTheme.typography.titleSmall,
                        color = theme.textPrimary
                    )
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
                                label = {
                                    Text(
                                        text = "${temp.toInt()}°C",
                                        fontFamily = JetBrainsMonoFontFamily
                                    )
                                },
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

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Charge Target Alert",
                        style = MaterialTheme.typography.titleSmall,
                        color = theme.textPrimary
                    )
                    Text(
                        text = "Notifies you when battery reaches target to reduce high-voltage cell wear",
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
                                label = {
                                    Text(
                                        text = "$limit%",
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
                                    .testTag("charge_limit_$limit")
                            )
                        }
                    }
                }
            }
        }

        // 5. Diagnostics & Charger Bench Simulation
        item {
            val isSimulated = uiState.benchMode != TelemetryBenchMode.LIVE_HARDWARE
            TelemetryCard(
                cornerRadius = 20.dp,
                contentPadding = 16.dp,
                accentBorderColor = if (isSimulated) theme.warningAccent.copy(alpha = 0.45f) else null
            ) {
                SectionHeaderRow(
                    icon = Icons.Filled.Speed,
                    eyebrow = "DIAGNOSTICS BENCH",
                    title = "Sensor & Charger Source",
                    iconTint = if (isSimulated) theme.warningAccent else theme.secondaryAccent,
                    trailing = {
                        StatusPillBadge(
                            text = if (isSimulated) "SIMULATED" else "LIVE SENSOR",
                            color = if (isSimulated) theme.warningAccent else theme.primaryAccent,
                            showDot = true
                        )
                    }
                )

                Text(
                    text = "Switch between live Android BatteryManager sensors or simulated charger profiles to test gauges, curves, and thermal alerts.",
                    style = MaterialTheme.typography.bodySmall,
                    color = theme.textSecondary
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TelemetryBenchMode.entries.forEach { mode ->
                        val isSelected = uiState.benchMode == mode
                        FilterChip(
                            selected = isSelected,
                            onClick = { onSelectBenchMode(mode) },
                            label = {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = if (mode == TelemetryBenchMode.LIVE_HARDWARE) {
                                    theme.primaryAccent.copy(alpha = 0.22f)
                                } else {
                                    theme.warningAccent.copy(alpha = 0.22f)
                                },
                                selectedLabelColor = if (mode == TelemetryBenchMode.LIVE_HARDWARE) {
                                    theme.primaryAccent
                                } else {
                                    theme.warningAccent
                                },
                                containerColor = theme.surfaceElevated,
                                labelColor = theme.textSecondary
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("bench_mode_${mode.name}")
                        )
                    }
                }
            }
        }

        // 6. About & Release Notes Card
        item {
            TelemetryCard(
                cornerRadius = 20.dp,
                contentPadding = 16.dp,
                modifier = Modifier.testTag("settings_about_card")
            ) {
                SectionHeaderRow(
                    icon = Icons.Filled.Info,
                    eyebrow = "ABOUT BATTERY PULSE",
                    title = "Version ${BuildConfig.VERSION_NAME}",
                    iconTint = theme.secondaryAccent,
                    trailing = {
                        StatusPillBadge(
                            text = "BUILD ${BuildConfig.VERSION_CODE}",
                            color = theme.primaryAccent
                        )
                    }
                )
                Text(
                    text = "Package ${BuildConfig.APPLICATION_ID} • Zero-wakelock telemetry with persistent 60%–100% wear guard.",
                    style = MaterialTheme.typography.bodySmall,
                    color = theme.textSecondary
                )
                OutlinedButton(
                    onClick = { showWhatsNewDialog = true },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_whats_new_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = null,
                        tint = theme.secondaryAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "What's New in v${BuildConfig.VERSION_NAME}",
                        color = theme.secondaryAccent,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    trackColor: Color,
    testTag: String
) {
    val theme = LocalAppVisualTheme.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = theme.textPrimary,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = theme.textSecondary
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = if (theme.isDark) Color(0xFF001F0E) else Color.White,
                checkedTrackColor = trackColor,
                uncheckedThumbColor = theme.textSecondary,
                uncheckedTrackColor = theme.surfaceElevated
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}
