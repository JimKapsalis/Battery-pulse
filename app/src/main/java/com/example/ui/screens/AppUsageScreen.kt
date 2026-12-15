package com.example.ui.screens

import android.graphics.drawable.Drawable
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SettingsApplications
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.telemetry.BatteryLossCalculator
import com.example.data.usage.AppBatteryUsageItem
import com.example.data.usage.AppDrainFilter
import com.example.data.usage.AppUsageManager
import com.example.data.usage.UsageTimeRange
import com.example.ui.BatteryGuruUiState
import com.example.ui.components.GlassModalSheetDialog
import com.example.ui.components.StatusPillBadge
import com.example.ui.components.TelemetryCard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalAppVisualTheme
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun AppUsageScreen(
    uiState: BatteryGuruUiState,
    onSelectRange: (UsageTimeRange) -> Unit,
    onRefresh: () -> Unit,
    onNavigateToDeepSleep: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val theme = LocalAppVisualTheme.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val usageSummary = uiState.appUsageSummary
    val isCalculatingUsage = !uiState.hasUsageStatsPermission || usageSummary == null || usageSummary.isCalculating

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedDrainFilter by rememberSaveable { mutableStateOf(AppDrainFilter.ALL_APPS) }
    var selectedAppForInspection by remember { mutableStateOf<AppBatteryUsageItem?>(null) }

    LaunchedEffect(uiState.hasUsageStatsPermission) {
        onRefresh()
        while (!uiState.hasUsageStatsPermission) {
            delay(800L)
            if (AppUsageManager.hasUsageStatsPermission(context)) {
                onRefresh()
                break
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                onRefresh()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val filteredItems = remember(usageSummary, searchQuery, selectedDrainFilter) {
        val baseItems = usageSummary?.items ?: emptyList()
        val byCategory = when (selectedDrainFilter) {
            AppDrainFilter.ALL_APPS -> baseItems
            AppDrainFilter.USER_APPS -> baseItems.filter { !it.isSystemApp }
            AppDrainFilter.BACKGROUND_DRAIN -> baseItems.filter {
                it.isHighBackgroundDrainer || it.backgroundServiceTimeMs >= 60_000L
            }
            AppDrainFilter.SYSTEM_APPS -> baseItems.filter { it.isSystemApp }
        }
        if (searchQuery.isBlank()) {
            byCategory
        } else {
            byCategory.filter {
                it.appLabel.contains(searchQuery, ignoreCase = true) ||
                    it.packageName.contains(searchQuery, ignoreCase = true) ||
                    it.categoryLabel.contains(searchQuery, ignoreCase = true) ||
                    it.drainCauseLabel.contains(searchQuery, ignoreCase = true)
            }
        }
    }

    val inspectedApp = selectedAppForInspection
    if (inspectedApp != null) {
        AppDrainInspectorDialog(
            item = inspectedApp,
            onDismiss = { selectedAppForInspection = null },
            onOpenSystemAppDetails = {
                AppUsageManager.openAppDetails(context, inspectedApp.packageName)
            }
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("app_usage_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Compact, Slim Usage Access Permission Bar (keeps battery analytics visible above the fold)
        if (!uiState.hasUsageStatsPermission) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(theme.warningAccent.copy(alpha = 0.12f))
                        .border(1.dp, theme.warningAccent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("usage_permission_banner"),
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
                                .size(32.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(theme.warningAccent.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LockOpen,
                                contentDescription = null,
                                tint = theme.warningAccent,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Usage Access Optional",
                                style = MaterialTheme.typography.labelLarge,
                                color = theme.textPrimary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                            Text(
                                text = "Enable for per-app drain (skip on Family Link)",
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Button(
                        onClick = { AppUsageManager.openUsageAccessSettings(context) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = theme.warningAccent,
                            contentColor = Color(0xFF1F1400)
                        ),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("grant_usage_permission_btn")
                    ) {
                        Text(
                            text = "Enable",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }

        // 2. Precision Time Range Segmented Bar + Refresh Button
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(theme.surface)
                        .border(1.dp, theme.outline.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    UsageTimeRange.entries.forEach { range ->
                        val isSelected = uiState.selectedUsageRange == range
                        val shortTitle = when (range) {
                            UsageTimeRange.TODAY -> "Today"
                            UsageTimeRange.LAST_24_HOURS -> "24h"
                            UsageTimeRange.LAST_7_DAYS -> "7 Days"
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isSelected) theme.primaryAccent.copy(alpha = 0.18f)
                                    else Color.Transparent
                                )
                                .clickable { onSelectRange(range) }
                                .padding(vertical = 8.dp)
                                .testTag("usage_filter_${range.name}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = shortTitle,
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = if (isSelected) theme.primaryAccent else theme.textSecondary,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(theme.surface)
                        .border(1.dp, theme.outline.copy(alpha = 0.35f), RoundedCornerShape(13.dp))
                        .testTag("refresh_app_usage_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Refresh App Drain",
                        tint = theme.textPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // 3. Slim SOT & Standby Summary Link Card (full breakdown moved to SOT & Sleep tab)
        item {
            val snap = uiState.liveSnapshot
            val designCap = uiState.settings.designCapacityMah.coerceAtLeast(2000)
            val usageTodayBarMs = usageSummary?.weeklyScreenTimeBars?.lastOrNull()?.screenTimeMs ?: 0L
            val loss = BatteryLossCalculator.compute(
                snap = snap,
                usageTodayScreenOnMs = usageTodayBarMs,
                designCapacityMah = designCap
            )
            val sotText = BatteryLossCalculator.formatLostPct(loss.sotLostPct)
            val standbyText = BatteryLossCalculator.formatLostPct(loss.standbyLostPct)

            TelemetryCard(
                cornerRadius = 18.dp,
                contentPadding = 14.dp,
                accentWashColor = theme.secondaryAccent,
                onClick = onNavigateToDeepSleep,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("app_usage_sot_standby_link_card")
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
                                .background(theme.secondaryAccent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Bedtime,
                                contentDescription = null,
                                tint = theme.secondaryAccent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "SOT $sotText · Standby $standbyText",
                                style = MaterialTheme.typography.titleSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = theme.textPrimary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Deep sleep ${String.format(Locale.US, "%.0f%%", loss.deepSleepPercent)} · View full split in SOT & Sleep ›",
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.secondaryAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    StatusPillBadge(
                        text = "SOT & Sleep ›",
                        color = theme.primaryAccent
                    )
                }
            }
        }

        // 4. 7-Day Screen Time & Battery Drain Trend Card
        item {
            ScreenTimeBatteryTrendCard(
                uiState = uiState,
                effectiveScreenOnMs = maxOf(
                    uiState.liveSnapshot.realScreenOnTimeMs,
                    usageSummary?.totalScreenTimeMs ?: 0L
                ),
                screenOnText = if (isCalculatingUsage) "0m" else (usageSummary?.formattedTotalScreenTime ?: "0m"),
                cardTestTag = "app_usage_screen_time_battery_trend_card"
            )
        }

        // 5. Drain Category Filter Chips
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AppDrainFilter.entries.forEach { filter ->
                    val isSelected = selectedDrainFilter == filter
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedDrainFilter = filter },
                        label = {
                            Text(
                                text = filter.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = theme.primaryAccent.copy(alpha = 0.20f),
                            selectedLabelColor = theme.primaryAccent,
                            containerColor = theme.surface,
                            labelColor = theme.textSecondary
                        ),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.testTag("drain_type_filter_${filter.name}")
                    )
                }
            }
        }

        // 6. Search Bar
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("app_search_field"),
                placeholder = {
                    Text(
                        "Search installed apps or drain cause…",
                        style = MaterialTheme.typography.bodySmall,
                        color = theme.textMuted
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = theme.textSecondary
                    )
                },
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = theme.primaryAccent,
                    unfocusedBorderColor = theme.outline.copy(alpha = 0.4f),
                    focusedContainerColor = theme.surface,
                    unfocusedContainerColor = theme.surface,
                    focusedTextColor = theme.textPrimary,
                    unfocusedTextColor = theme.textPrimary
                ),
                singleLine = true
            )
        }

        // 7. Section Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "App Power Breakdown",
                    style = MaterialTheme.typography.titleMedium,
                    color = theme.textPrimary,
                    fontWeight = FontWeight.Bold
                )
                StatusPillBadge(
                    text = if (isCalculatingUsage) "LIVE" else "${filteredItems.size} APPS",
                    color = theme.primaryAccent
                )
            }
        }

        // 8. Per-App Battery Drain List
        if (uiState.isLoadingUsage) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        color = theme.primaryAccent,
                        modifier = Modifier.size(34.dp)
                    )
                }
            }
        } else if (filteredItems.isEmpty()) {
            item {
                TelemetryCard(cornerRadius = 18.dp, contentPadding = 22.dp) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (!uiState.hasUsageStatsPermission) "Per-App Telemetry Paused" else "Calculating…",
                            style = MaterialTheme.typography.titleSmall,
                            color = theme.primaryAccent,
                            fontWeight = FontWeight.Bold,
                            fontFamily = JetBrainsMonoFontFamily
                        )
                        Text(
                            text = if (!uiState.hasUsageStatsPermission) {
                                "Hardware SOT & Deep Sleep tracking work without Usage Access. Tap Enable above anytime for per-app breakdowns."
                            } else if (searchQuery.isNotBlank() || selectedDrainFilter != AppDrainFilter.ALL_APPS) {
                                "No applications match the active filter."
                            } else {
                                "Measuring real screen-on and background activity from Android UsageStats…"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = theme.textSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(filteredItems, key = { it.packageName }) { appItem ->
                AppBatteryUsageRow(
                    item = appItem,
                    onClick = { selectedAppForInspection = appItem }
                )
            }
        }
    }
}

@Composable
private fun AppBatteryUsageRow(
    item: AppBatteryUsageItem,
    onClick: () -> Unit
) {
    val theme = LocalAppVisualTheme.current
    val drainBarFraction = (item.usagePercentage / 100f).coerceIn(0.04f, 1f)
    val accent = if (item.isHighBackgroundDrainer) theme.warningAccent else theme.primaryAccent

    TelemetryCard(
        cornerRadius = 16.dp,
        contentPadding = 13.dp,
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("app_usage_row_${item.packageName}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                AppIconBox(packageName = item.packageName, drawable = item.icon)

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = item.appLabel,
                        style = MaterialTheme.typography.titleSmall,
                        color = theme.textPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    // Inline proportional share bar
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(theme.surfaceElevated)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(drainBarFraction)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(accent)
                        )
                    }
                    if (item.backgroundDrainMah >= 1f) {
                        Text(
                            text = "BG: ${String.format(Locale.US, "%.1f mAh", item.backgroundDrainMah)} (${item.formattedBackgroundTime})",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = theme.textSecondary,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = String.format(Locale.US, "%.1f%%", item.usagePercentage),
                    style = MaterialTheme.typography.titleSmall,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = accent,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = String.format(Locale.US, "%.1f mAh · %s", item.estimatedDrainMah, item.formattedTime),
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = theme.textSecondary
                )
            }
        }
    }
}

@Composable
private fun AppDrainInspectorDialog(
    item: AppBatteryUsageItem,
    onDismiss: () -> Unit,
    onOpenSystemAppDetails: () -> Unit
) {
    val theme = LocalAppVisualTheme.current

    GlassModalSheetDialog(
        onDismiss = onDismiss,
        modifier = Modifier.testTag("app_drain_inspector_dialog")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                AppIconBox(packageName = item.packageName, drawable = item.icon)
                Column {
                    Text(
                        text = item.appLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = theme.textPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = item.packageName,
                        style = MaterialTheme.typography.labelSmall,
                        color = theme.textMuted,
                        fontFamily = JetBrainsMonoFontFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(theme.surfaceElevated.copy(alpha = 0.72f))
                    .testTag("close_app_inspector_btn")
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
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(theme.surfaceElevated.copy(alpha = 0.72f))
                .border(
                    1.dp,
                    if (item.isHighBackgroundDrainer) theme.warningAccent.copy(alpha = 0.6f)
                    else theme.primaryAccent.copy(alpha = 0.5f),
                    RoundedCornerShape(14.dp)
                )
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (item.isHighBackgroundDrainer) Icons.Filled.WarningAmber else Icons.Filled.Bolt,
                contentDescription = null,
                tint = if (item.isHighBackgroundDrainer) theme.warningAccent else theme.primaryAccent,
                modifier = Modifier.size(20.dp)
            )
            Column {
                Text(
                    text = "DRAIN CAUSE: ${item.drainCauseLabel.uppercase(Locale.US)}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = if (item.isHighBackgroundDrainer) theme.warningAccent else theme.primaryAccent,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (item.isHighBackgroundDrainer) {
                        "Ran background services for ${item.formattedBackgroundTime} (${item.backgroundDrainMah.roundToInt()} mAh). Restricting background usage reduces standby drain."
                    } else {
                        "Consumed ${String.format(Locale.US, "%.1f", item.estimatedDrainMah)} mAh (${String.format(Locale.US, "%.1f%%", item.batteryPercentConsumed)} of capacity) at ~${item.avgCurrentMa} mA (${String.format(Locale.US, "%.2f W", item.avgPowerWatts)})."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = theme.textSecondary
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            InspectorStatBox(
                label = "SCREEN-ON DRAIN",
                value = "${String.format(Locale.US, "%.1f", item.foregroundDrainMah)} mAh",
                sub = "${item.formattedTime} active",
                accent = theme.primaryAccent,
                modifier = Modifier.weight(1f)
            )
            InspectorStatBox(
                label = "BACKGROUND DRAIN",
                value = "${String.format(Locale.US, "%.1f", item.backgroundDrainMah)} mAh",
                sub = "${item.formattedBackgroundTime} service",
                accent = theme.warningAccent,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            InspectorStatBox(
                label = "AVG CURRENT & POWER",
                value = "${item.avgCurrentMa} mA",
                sub = "${String.format(Locale.US, "%.2f W", item.avgPowerWatts)} avg load",
                accent = theme.secondaryAccent,
                modifier = Modifier.weight(1f)
            )
            InspectorStatBox(
                label = "WAKEUPS / LAUNCHES",
                value = "${item.launchCount}×",
                sub = item.categoryLabel,
                accent = theme.textPrimary,
                modifier = Modifier.weight(1f)
            )
        }

        HorizontalDivider(color = theme.outline.copy(alpha = 0.4f))

        Button(
            onClick = {
                onOpenSystemAppDetails()
                onDismiss()
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = theme.primaryAccent,
                contentColor = if (theme.isDark) Color(0xFF001F0E) else Color.White
            ),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("open_app_system_settings_btn")
        ) {
            Icon(
                imageVector = Icons.Filled.SettingsApplications,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Restrict Background / App Info in Android",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun InspectorStatBox(
    label: String,
    value: String,
    sub: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val theme = LocalAppVisualTheme.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(theme.surfaceElevated)
            .border(1.dp, theme.outline.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
            .padding(10.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = theme.textMuted
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = accent,
            fontWeight = FontWeight.Bold,
            fontFamily = JetBrainsMonoFontFamily
        )
        Text(
            text = sub,
            style = MaterialTheme.typography.bodySmall,
            color = theme.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun AppIconBox(packageName: String, drawable: Drawable?) {
    val theme = LocalAppVisualTheme.current
    val context = LocalContext.current
    val bitmap = remember(packageName, drawable) {
        AppUsageManager.getOrLoadCompactIconBitmap(context, packageName, drawable)?.asImageBitmap()
    }

    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(theme.surfaceElevated)
            .border(1.dp, theme.outline.copy(alpha = 0.35f), RoundedCornerShape(11.dp)),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                modifier = Modifier.size(30.dp)
            )
        } else {
            Icon(
                imageVector = Icons.Filled.Smartphone,
                contentDescription = null,
                tint = theme.primaryAccent,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
