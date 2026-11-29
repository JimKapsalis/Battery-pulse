package com.example.ui.screens

import android.graphics.Bitmap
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
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SettingsApplications
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.usage.AppBatteryUsageItem
import com.example.data.usage.AppDrainFilter
import com.example.data.usage.AppUsageManager
import com.example.data.usage.UsageTimeRange
import com.example.ui.BatteryGuruUiState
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

    // Automatically refresh usage stats when opening this screen or returning from Android Usage Access Settings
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
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Permission Banner if Usage Stats is not enabled
        if (!uiState.hasUsageStatsPermission) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = theme.surfaceElevated),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.5.dp, theme.warningAccent.copy(alpha = 0.75f), RoundedCornerShape(20.dp))
                        .testTag("usage_permission_banner")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(theme.warningAccent.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.LockOpen,
                                    contentDescription = null,
                                    tint = theme.warningAccent,
                                    modifier = Modifier.size(22.dp)
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Enable Usage Access for Exact App Drain",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = theme.textPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Allow Battery Pulse to inspect Android UsageEvents so you can see every installed app's screen-on & background service battery drain.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = theme.textSecondary
                                )
                            }
                        }

                        Button(
                            onClick = { AppUsageManager.openUsageAccessSettings(context) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = theme.primaryAccent,
                                contentColor = Color(0xFF001F0E)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("grant_usage_permission_btn")
                        ) {
                            Text(
                                text = "Grant Usage Access in Android Settings",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }

        // 2. Top Info Banner matching Screenshot 3 ("Shows battery drain (mAh) and usage time while each app was in the foreground.")
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = theme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, theme.outline.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, theme.textSecondary, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "i",
                            style = MaterialTheme.typography.labelMedium,
                            color = theme.textSecondary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "Shows battery drain (mAh) and usage time while each app was in the foreground.",
                        style = MaterialTheme.typography.bodySmall,
                        color = theme.textSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(theme.surfaceElevated)
                            .testTag("refresh_app_usage_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Refresh App Drain",
                            tint = theme.primaryAccent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // 3. Segmented Time Range Pill Selector (matching Screenshot 3: ✓ 24h | 7 days | Today)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(50))
                    .background(theme.surface)
                    .border(1.dp, theme.outline.copy(alpha = 0.55f), RoundedCornerShape(50))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                UsageTimeRange.entries.forEach { range ->
                    val isSelected = uiState.selectedUsageRange == range
                    val shortTitle = when (range) {
                        UsageTimeRange.TODAY -> "Today"
                        UsageTimeRange.LAST_24_HOURS -> "24h"
                        UsageTimeRange.LAST_7_DAYS -> "7 days"
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(50))
                            .background(
                                if (isSelected) theme.primaryAccent.copy(alpha = 0.22f)
                                else Color.Transparent
                            )
                            .clickable { onSelectRange(range) }
                            .padding(vertical = 10.dp)
                            .testTag("usage_filter_${range.name}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isSelected) "✓  $shortTitle" else shortTitle,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isSelected) theme.primaryAccent else theme.textPrimary,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
        }

        // 2.5. Dedicated "Background Deep Sleep & Background Drain" Section
        item {
            val snap = uiState.liveSnapshot
            val deepSleepPct = snap.deepSleepPercent.coerceIn(0f, 100f)
            val awakeStandbyPct = (100f - deepSleepPct).coerceIn(0f, 100f)
            val totalBgDrainMah = usageSummary?.items?.sumOf { it.backgroundDrainMah.toDouble() }?.toFloat() ?: 0f

            fun formatDur(ms: Long): String {
                if (ms <= 0L) return "0m"
                val secs = ms / 1000L
                if (secs < 60L) return "${secs}s"
                val mins = secs / 60L
                val hrs = mins / 60L
                val remM = mins % 60L
                return when {
                    hrs > 0L && remM > 0L -> "${hrs}h ${remM}m"
                    hrs > 0L -> "${hrs}h"
                    else -> "${remM}m"
                }
            }

            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = theme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, theme.outline.copy(alpha = 0.65f), RoundedCornerShape(22.dp))
                    .testTag("app_usage_deep_sleep_bg_drain_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Background Deep Sleep & Drain",
                                style = MaterialTheme.typography.titleMedium,
                                color = theme.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${snap.sessionResetReason} • Screen-off CPU & standby telemetry",
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.secondaryAccent
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(theme.primaryAccent.copy(alpha = 0.16f))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = String.format(Locale.US, "%.0f%% Deep Sleep", deepSleepPct),
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.primaryAccent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // 4-Metric Grid: Deep Sleep Time | Background Time | Standby Drain Rate | App Background Drain
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(theme.surfaceElevated)
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "DEEP SLEEP",
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.textSecondary
                            )
                            Text(
                                text = "${formatDur(snap.deepSleepTimeMs)} (${String.format(Locale.US, "%.0f%%", deepSleepPct)})",
                                style = MaterialTheme.typography.titleSmall,
                                color = theme.primaryAccent,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(theme.surfaceElevated)
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "SCREEN-OFF BG",
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.textSecondary
                            )
                            Text(
                                text = "${formatDur(snap.realBackgroundTimeMs)} (${String.format(Locale.US, "%.0f%%", awakeStandbyPct)} awake)",
                                style = MaterialTheme.typography.titleSmall,
                                color = theme.secondaryAccent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val standbyRateText = if (snap.hasMeasuredStandbyData && snap.standbyDrainMa > 0) {
                            "${String.format(Locale.US, "%.2f%%/h", snap.standbyDrainPercentPerHour)} (~${snap.standbyDrainMa} mA)"
                        } else {
                            "Calculating…"
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(theme.surfaceElevated)
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "STANDBY DRAIN",
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.textSecondary
                            )
                            Text(
                                text = standbyRateText,
                                style = MaterialTheme.typography.titleSmall,
                                color = theme.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(theme.surfaceElevated)
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "BACKGROUND DRAIN",
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.textSecondary
                            )
                            Text(
                                text = if (isCalculatingUsage) "Calculating…" else "${totalBgDrainMah.roundToInt()} mAh (${usageSummary?.formattedTotalBackgroundTime ?: "0m"})",
                                style = MaterialTheme.typography.titleSmall,
                                color = theme.warningAccent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Dual Deep Sleep vs Awake Standby Bar
                    val sleepWeight = (deepSleepPct / 100f).coerceIn(0.08f, 0.92f)
                    val awakeWeight = (1f - sleepWeight).coerceIn(0.08f, 0.92f)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape)
                            .background(theme.surfaceElevated)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(sleepWeight)
                                .fillMaxHeight()
                                .background(theme.primaryAccent)
                        )
                        Box(
                            modifier = Modifier
                                .weight(awakeWeight)
                                .fillMaxHeight()
                                .background(theme.warningAccent)
                        )
                    }
                }
            }
        }


        // 4. Drain Category Filter Chips (All Drainers / Installed Apps / Background Drain / System)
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
                            selectedContainerColor = theme.secondaryAccent.copy(alpha = 0.22f),
                            selectedLabelColor = theme.secondaryAccent,
                            containerColor = theme.surface,
                            labelColor = theme.textSecondary
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("drain_type_filter_${filter.name}")
                    )
                }
            }
        }

        // 5. Search Bar
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("app_search_field"),
                placeholder = {
                    Text(
                        "Search apps or drain cause (e.g. Background, Gaming)…",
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
                shape = RoundedCornerShape(14.dp),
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

        // 6. Section Title: App Power Usage Breakdown (matching screenshot-2.jpg)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "App Power Usage Breakdown",
                    style = MaterialTheme.typography.titleMedium,
                    color = theme.textPrimary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (isCalculatingUsage) "Calculating…" else "${filteredItems.size} apps",
                    style = MaterialTheme.typography.labelSmall,
                    color = theme.secondaryAccent
                )
            }
        }

        // 7. Per-App Battery Drain List
        if (uiState.isLoadingUsage) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        color = theme.primaryAccent,
                        modifier = Modifier.size(36.dp)
                    )
                }
            }
        } else if (filteredItems.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = theme.surface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, theme.outline.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Calculating…",
                            style = MaterialTheme.typography.titleMedium,
                            color = theme.primaryAccent,
                            fontWeight = FontWeight.Bold,
                            fontFamily = JetBrainsMonoFontFamily
                        )
                        Text(
                            text = if (!uiState.hasUsageStatsPermission) {
                                "Grant Usage Access above so Battery Pulse can measure real screen-on & background battery drain for your installed apps."
                            } else if (searchQuery.isNotBlank() || selectedDrainFilter != AppDrainFilter.ALL_APPS) {
                                "No applications match the active filter yet."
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
private fun DrainDistributionColumnBar(
    label: String,
    fraction: Float,
    barColor: Color
) {
    val theme = LocalAppVisualTheme.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Bottom,
        modifier = Modifier.fillMaxHeight()
    ) {
        Box(
            modifier = Modifier
                .width(26.dp)
                .weight(1f),
            contentAlignment = Alignment.BottomCenter
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(fraction.coerceIn(0.14f, 1f))
                    .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(barColor, barColor.copy(alpha = 0.72f))
                        )
                    )
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = theme.textSecondary,
            maxLines = 1
        )
    }
}

@Composable
private fun AppBatteryUsageRow(
    item: AppBatteryUsageItem,
    onClick: () -> Unit
) {
    val theme = LocalAppVisualTheme.current

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = theme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = theme.outline.copy(alpha = 0.35f),
                shape = RoundedCornerShape(18.dp)
            )
            .clickable { onClick() }
            .testTag("app_usage_row_${item.packageName}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.weight(1f)
            ) {
                AppIconBox(drawable = item.icon)

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = item.appLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = theme.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (item.backgroundDrainMah >= 1f) {
                        Text(
                            text = "Background: ${String.format(Locale.US, "%.1f mAh", item.backgroundDrainMah)} (${item.formattedBackgroundTime})",
                            style = MaterialTheme.typography.labelSmall,
                            color = theme.textSecondary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Right Side matching Screenshot 3:
            // Top line: "421.3 mAh · 28.4%" in bright green
            // Bottom line: "2h 34m" in muted gray
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = String.format(
                        Locale.US,
                        "%.1f mAh · %.1f%%",
                        item.estimatedDrainMah,
                        item.usagePercentage
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    color = theme.primaryAccent,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = item.formattedTime,
                    style = MaterialTheme.typography.bodySmall,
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

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .clip(RoundedCornerShape(24.dp))
                .border(1.dp, theme.outline, RoundedCornerShape(24.dp))
                .testTag("app_drain_inspector_dialog"),
            color = theme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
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
                        AppIconBox(drawable = item.icon)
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
                                fontFamily = JetBrainsMonoFontFamily
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(theme.surfaceElevated)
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

                // Drain Diagnosis Banner
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(theme.surfaceElevated)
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
                            color = if (item.isHighBackgroundDrainer) theme.warningAccent else theme.primaryAccent,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (item.isHighBackgroundDrainer) {
                                "This app ran background services for ${item.formattedBackgroundTime} (${item.backgroundDrainMah.roundToInt()} mAh). Restricting its background battery usage can reduce standby drain."
                            } else {
                                "Consumed ${String.format(Locale.US, "%.1f", item.estimatedDrainMah)} mAh (${String.format(Locale.US, "%.1f%%", item.batteryPercentConsumed)} of battery capacity) at ~${item.avgCurrentMa} mA (${String.format(Locale.US, "%.2f W", item.avgPowerWatts)})."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = theme.textSecondary
                        )
                    }
                }

                // 2x2 Metrics Grid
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
                        contentColor = Color(0xFF001F0E)
                    ),
                    shape = RoundedCornerShape(12.dp),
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
                        text = "Restrict Background / Force Stop in Android",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                }
            }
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
private fun AppIconBox(drawable: Drawable?) {
    val theme = LocalAppVisualTheme.current
    val bitmap = remember(drawable) { drawable?.toBitmapOrNull() }

    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(theme.surfaceElevated),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                modifier = Modifier.size(34.dp)
            )
        } else {
            Icon(
                imageVector = Icons.Filled.Smartphone,
                contentDescription = null,
                tint = theme.primaryAccent,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

private fun Drawable.toBitmapOrNull(): ImageBitmap? {
    return try {
        val w = intrinsicWidth.coerceAtLeast(48)
        val h = intrinsicHeight.coerceAtLeast(48)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bmp)
        setBounds(0, 0, canvas.width, canvas.height)
        draw(canvas)
        bmp.asImageBitmap()
    } catch (_: Throwable) {
        null
    }
}
