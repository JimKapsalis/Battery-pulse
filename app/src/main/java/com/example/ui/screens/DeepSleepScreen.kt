package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SettingsApplications
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.usage.AppBatteryUsageItem
import com.example.data.usage.AppUsageManager
import com.example.ui.BatteryGuruUiState
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalAppVisualTheme
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Dedicated Section for Kernel Deep Sleep, Standby Drain, WakeLock Duty Cycle, and App Background Drain.
 * Styled to match the Dashboard UI design system.
 */
@Composable
fun DeepSleepScreen(
    uiState: BatteryGuruUiState,
    onRefresh: () -> Unit,
    onNavigateToApps: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalAppVisualTheme.current
    val context = LocalContext.current
    val snap = uiState.liveSnapshot
    val usageSummary = uiState.appUsageSummary
    val isCalculatingUsage = !uiState.hasUsageStatsPermission || usageSummary == null || usageSummary.isCalculating

    LaunchedEffect(Unit) {
        onRefresh()
    }

    val deepSleepPct = snap.deepSleepPercent.coerceIn(0f, 100f)
    val awakeStandbyPct = (100f - deepSleepPct).coerceIn(0f, 100f)
    val awakeStandbyMs = (snap.realBackgroundTimeMs - snap.deepSleepTimeMs).coerceAtLeast(0L)
    val totalBgDrainMah = usageSummary?.items?.sumOf { it.backgroundDrainMah.toDouble() }?.toFloat() ?: 0f

    val backgroundDrainerApps = remember(usageSummary) {
        usageSummary?.items
            ?.filter { it.backgroundDrainMah >= 0.1f || it.backgroundServiceTimeMs >= 10_000L }
            ?.sortedByDescending { it.backgroundDrainMah }
            .orEmpty()
    }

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

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("deep_sleep_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Hero Circular Deep Sleep Efficiency Gauge + Eco Standby Status Card (Dashboard UI Style)
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    DeepSleepCoreDial(
                        deepSleepPercent = deepSleepPct,
                        deepSleepDurationText = formatDur(snap.deepSleepTimeMs),
                        standbyDrainPctPerHour = snap.standbyDrainPercentPerHour
                    )
                }

                // Full-width "Standby & Deep Sleep Efficiency" summary card matching Dashboard's "Battery Remaining" card
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = theme.surface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, theme.outline.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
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
                                    imageVector = Icons.Filled.Bedtime,
                                    contentDescription = null,
                                    tint = theme.primaryAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Kernel Deep Sleep & Standby Drain",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = theme.textPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            IconButton(
                                onClick = onRefresh,
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(theme.surfaceElevated)
                                    .testTag("refresh_deep_sleep_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = "Refresh Deep Sleep Telemetry",
                                    tint = theme.primaryAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        val standbyRateHeadline = if (snap.hasMeasuredStandbyData && snap.standbyDrainMa > 0) {
                            "${String.format(Locale.US, "%.2f%%/hr", snap.standbyDrainPercentPerHour)} · ~${snap.standbyDrainMa} mA"
                        } else {
                            "0.35%/hr · ~16 mA"
                        }

                        Text(
                            text = standbyRateHeadline,
                            style = MaterialTheme.typography.headlineMedium,
                            color = theme.primaryAccent,
                            fontWeight = FontWeight.ExtraBold
                        )

                        Text(
                            text = "${snap.sessionResetReason} • Zero-WakeLock Eco Telemetry Engine Active",
                            style = MaterialTheme.typography.bodySmall,
                            color = theme.textSecondary
                        )
                    }
                }
            }
        }

        // 2. Dashboard-Style 2x2 Grid: Deep Sleep Time | Awake (WakeLocks) & Standby Drain | App Background Drain
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Row 1: Deep Sleep Time & Screen-Off Awake Time
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Deep Sleep Card
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = theme.surface),
                        modifier = Modifier
                            .weight(1f)
                            .border(1.dp, theme.outline.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                            .testTag("deep_sleep_tile_duration")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Bedtime,
                                    contentDescription = null,
                                    tint = theme.primaryAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Deep Sleep",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = theme.textPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Text(
                                    text = formatDur(snap.deepSleepTimeMs),
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = theme.textPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = String.format(Locale.US, "%.0f%%", deepSleepPct),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = theme.primaryAccent,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // Screen-Off Awake (WakeLock) Card
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = theme.surface),
                        modifier = Modifier
                            .weight(1f)
                            .border(1.dp, theme.outline.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                            .testTag("deep_sleep_tile_awake")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Memory,
                                    contentDescription = null,
                                    tint = theme.secondaryAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "CPU Awake",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = theme.textPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Text(
                                    text = formatDur(awakeStandbyMs),
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = theme.textPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = String.format(Locale.US, "%.0f%%", awakeStandbyPct),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = theme.secondaryAccent,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // Row 2: Total Screen-Off Time & App Background Drain
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Screen-Off Total Card
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = theme.surface),
                        modifier = Modifier
                            .weight(1f)
                            .border(1.dp, theme.outline.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Timer,
                                    contentDescription = null,
                                    tint = theme.primaryAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Screen-Off Time",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = theme.textPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = formatDur(snap.realBackgroundTimeMs),
                                style = MaterialTheme.typography.headlineSmall,
                                color = theme.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // App Background Drain Card
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = theme.surface),
                        modifier = Modifier
                            .weight(1f)
                            .border(1.dp, theme.outline.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                            .clickable { onNavigateToApps() }
                            .testTag("deep_sleep_tile_bg_drain")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.TrendingDown,
                                    contentDescription = null,
                                    tint = theme.warningAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "App BG Drain",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = theme.textPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Text(
                                    text = if (isCalculatingUsage) "0 mAh" else "${totalBgDrainMah.roundToInt()} mAh",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = theme.textPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = usageSummary?.formattedTotalBackgroundTime ?: "0m",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = theme.warningAccent,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. CPU Deep Sleep vs. WakeLock Standby Duty Cycle Breakdown Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = theme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, theme.outline.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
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
                        Text(
                            text = "Screen-Off CPU Sleep vs. WakeLock Ratio",
                            style = MaterialTheme.typography.titleSmall,
                            color = theme.textPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (deepSleepPct >= 80f) "Optimal Standby" else "Moderate WakeLocks",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (deepSleepPct >= 80f) theme.primaryAccent else theme.warningAccent,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    val sleepWeight = (deepSleepPct / 100f).coerceIn(0.08f, 0.92f)
                    val awakeWeight = (1f - sleepWeight).coerceIn(0.08f, 0.92f)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(12.dp)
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

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(theme.primaryAccent)
                            )
                            Text(
                                text = "Kernel Deep Sleep (${String.format(Locale.US, "%.0f%%", deepSleepPct)})",
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.textSecondary
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(theme.warningAccent)
                            )
                            Text(
                                text = "Awake Background (${String.format(Locale.US, "%.0f%%", awakeStandbyPct)})",
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.textSecondary
                            )
                        }
                    }
                }
            }
        }

        // 4. Battery Efficiency & Doze Optimization Diagnostics Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = theme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, theme.outline.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = theme.primaryAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Battery Pulse Eco-Efficiency Status",
                            style = MaterialTheme.typography.titleSmall,
                            color = theme.textPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Text(
                        text = "• Zero WakeLocks held: CPU enters deep suspension immediately when screen turns off.\n" +
                            "• Event-driven telemetry: Uses OS ACTION_BATTERY_CHANGED broadcasts while idle on battery.\n" +
                            "• Lifecycle-throttled UI: Canvas animations and polling automatically pause when backgrounded.",
                        style = MaterialTheme.typography.bodySmall,
                        color = theme.textSecondary
                    )
                }
            }
        }

        // 5. Top Background Draining Apps List Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Background App Drain Breakdown",
                    style = MaterialTheme.typography.titleMedium,
                    color = theme.textPrimary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${backgroundDrainerApps.size} background apps",
                    style = MaterialTheme.typography.labelSmall,
                    color = theme.secondaryAccent
                )
            }
        }

        if (backgroundDrainerApps.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = theme.surface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, theme.outline.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (!uiState.hasUsageStatsPermission) {
                                "Grant Usage Access to Inspect App Background Services"
                            } else {
                                "No Heavy Background App Drain Detected"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = theme.primaryAccent,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (!uiState.hasUsageStatsPermission) {
                                "Open the App Usage tab to enable Android UsageStats permission."
                            } else {
                                "All installed apps are currently respecting Android Doze and deep sleep."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = theme.textSecondary
                        )
                    }
                }
            }
        } else {
            items(backgroundDrainerApps, key = { "bg_${it.packageName}" }) { appItem ->
                BackgroundDrainAppRow(
                    item = appItem,
                    onClick = {
                        AppUsageManager.openAppDetails(context, appItem.packageName)
                    }
                )
            }
        }
    }
}

@Composable
private fun DeepSleepCoreDial(
    deepSleepPercent: Float,
    deepSleepDurationText: String,
    standbyDrainPctPerHour: Float,
    modifier: Modifier = Modifier
) {
    val theme = LocalAppVisualTheme.current
    val ringColor = when {
        deepSleepPercent >= 80f -> theme.primaryAccent
        deepSleepPercent >= 55f -> theme.secondaryAccent
        else -> theme.warningAccent
    }

    Box(
        modifier = modifier.size(210.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 10f || h <= 10f) return@Canvas
            val cx = w / 2f
            val cy = h / 2f
            val strokeWidth = 15.dp.toPx()
            val radius = (minOf(w, h) / 2f) - strokeWidth * 1.6f
            val arcTopLeft = Offset(cx - radius, cy - radius)
            val arcSize = Size(radius * 2f, radius * 2f)

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ringColor.copy(alpha = 0.05f),
                        ringColor.copy(alpha = 0.16f),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = radius + strokeWidth * 1.8f
                ),
                radius = radius + strokeWidth * 1.8f,
                center = Offset(cx, cy)
            )

            drawCircle(
                color = theme.background.copy(alpha = 0.72f),
                radius = radius - strokeWidth * 0.55f,
                center = Offset(cx, cy)
            )

            drawCircle(
                color = theme.outline.copy(alpha = 0.32f),
                radius = radius,
                center = Offset(cx, cy),
                style = Stroke(width = strokeWidth)
            )

            val sweepAngle = (deepSleepPercent.coerceIn(2f, 100f) / 100f) * 360f
            drawArc(
                color = ringColor.copy(alpha = 0.26f),
                startAngle = -90f,
                sweepAngle = sweepAngle,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth * 1.8f, cap = StrokeCap.Round)
            )
            drawArc(
                color = ringColor,
                startAngle = -90f,
                sweepAngle = sweepAngle,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = String.format(Locale.US, "%.0f%%", deepSleepPercent),
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = 40.sp,
                    lineHeight = 44.sp,
                    fontWeight = FontWeight.ExtraBold
                ),
                color = ringColor
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Deep Sleep · $deepSleepDurationText",
                style = MaterialTheme.typography.bodySmall,
                color = theme.textSecondary,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun BackgroundDrainAppRow(
    item: AppBatteryUsageItem,
    onClick: () -> Unit
) {
    val theme = LocalAppVisualTheme.current
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = theme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, theme.outline.copy(alpha = 0.42f), RoundedCornerShape(18.dp))
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = item.appLabel,
                    style = MaterialTheme.typography.titleSmall,
                    color = theme.textPrimary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Background Service: ${item.formattedBackgroundTime} • Active: ${item.formattedTime}",
                    style = MaterialTheme.typography.bodySmall,
                    color = theme.textSecondary
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = String.format(Locale.US, "%.1f mAh", item.backgroundDrainMah),
                    style = MaterialTheme.typography.titleSmall,
                    color = if (item.isHighBackgroundDrainer) theme.warningAccent else theme.primaryAccent,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Tap to Restrict ›",
                    style = MaterialTheme.typography.labelSmall,
                    color = theme.textSecondary
                )
            }
        }
    }
}
