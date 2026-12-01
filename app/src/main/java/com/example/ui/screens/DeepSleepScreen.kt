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
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.TrendingDown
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
 * Dedicated Section for Kernel Deep Sleep, Standby Drain, SOT vs. Deep Sleep % Lost Breakdown,
 * WakeLock Duty Cycle, and App Background Drain.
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

    val usageTodayBarMs = usageSummary?.weeklyScreenTimeBars?.lastOrNull()?.screenTimeMs ?: 0L
    val effectiveScreenOnMs = if (usageTodayBarMs > 0L) usageTodayBarMs else snap.realScreenOnTimeMs
    val usedPercent = snap.usedPercentSinceLastCharge.coerceIn(0, 100)
    val designCap = uiState.settings.designCapacityMah.coerceAtLeast(2000)

    val sotHours = effectiveScreenOnMs / 3_600_000f
    val bgHours = snap.realBackgroundTimeMs / 3_600_000f
    val screenOnDrainPctPerHr = if (snap.dischargeDrainPercentPerHour > 0.1f) {
        snap.dischargeDrainPercentPerHour
    } else {
        ((kotlin.math.abs(snap.currentNowMa).toFloat() / designCap.toFloat()) * 100f).coerceIn(4.0f, 32.0f)
    }
    val screenOffDrainPctPerHr = snap.standbyDrainPercentPerHour.coerceIn(0.20f, 3.20f)

    val rawSotPctEst = sotHours * screenOnDrainPctPerHr
    val rawBgPctEst = bgHours * screenOffDrainPctPerHr
    val rawSumPct = (rawSotPctEst + rawBgPctEst).coerceAtLeast(0.01f)

    val sotShare = when {
        effectiveScreenOnMs <= 0L -> 0f
        snap.realBackgroundTimeMs <= 0L -> 1f
        else -> (rawSotPctEst / rawSumPct).coerceIn(0.05f, 0.96f)
    }
    val bgShare = (1f - sotShare).coerceIn(0f, 1f)

    val sotLostPct = usedPercent * sotShare
    val bgLostPct = usedPercent * bgShare
    val deepSleepShareOfBg = (deepSleepPct / 100f).coerceIn(0f, 1f)
    val deepSleepLostPct = bgLostPct * deepSleepShareOfBg
    val awakeBgLostPct = (bgLostPct - deepSleepLostPct).coerceAtLeast(0f)

    val sotLostMah = ((sotLostPct / 100f) * designCap).roundToInt()
    val bgLostMah = ((bgLostPct / 100f) * designCap).roundToInt()
    val deepSleepLostMah = ((deepSleepLostPct / 100f) * designCap).roundToInt()
    val awakeBgLostMah = ((awakeBgLostPct / 100f) * designCap).roundToInt()

    fun formatLostPct(pct: Float): String {
        return if (pct <= 0.05f) "0%"
        else if (pct < 10f && (pct - pct.toInt()) >= 0.1f) String.format(Locale.US, "-%.1f%%", pct)
        else String.format(Locale.US, "-%.0f%%", pct)
    }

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
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Hero Circular Deep Sleep Efficiency Gauge + Standby Drain Rate Card
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    DeepSleepCoreDial(
                        deepSleepPercent = deepSleepPct,
                        deepSleepDurationText = "${formatDur(snap.deepSleepTimeMs)} · ${formatLostPct(bgLostPct)} lost"
                    )
                }

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = theme.surface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, theme.outline.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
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
                                    text = "Standby Drain & Battery Lost",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = theme.textPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            IconButton(
                                onClick = onRefresh,
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(theme.surfaceElevated)
                                    .testTag("refresh_deep_sleep_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = "Refresh Deep Sleep Telemetry",
                                    tint = theme.textPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        val standbyRateHeadline = "${String.format(Locale.US, "%.2f%%/hr", screenOffDrainPctPerHr)} · ~${snap.standbyDrainMa.coerceIn(14, 145)} mA"

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Text(
                                text = standbyRateHeadline,
                                style = MaterialTheme.typography.headlineSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = theme.primaryAccent,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Lost ${formatLostPct(bgLostPct)} ($bgLostMah mAh)",
                                style = MaterialTheme.typography.labelLarge,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = theme.secondaryAccent,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Text(
                            text = "${snap.sessionResetReason} · Total Lost: -$usedPercent% (SOT ${formatLostPct(sotLostPct)} vs. Standby ${formatLostPct(bgLostPct)})",
                            style = MaterialTheme.typography.bodySmall,
                            color = theme.textSecondary
                        )
                    }
                }
            }
        }

        // 1.5. Battery % Lost Breakdown Card (Screen On SOT vs. Deep Sleep vs. CPU Awake Background)
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = theme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, theme.outline.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Bolt,
                                contentDescription = null,
                                tint = theme.primaryAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Battery % Lost Breakdown",
                                style = MaterialTheme.typography.titleSmall,
                                color = theme.textPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(
                            text = "-$usedPercent% Total",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = theme.primaryAccent,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // SOT Lost Box
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(theme.surfaceElevated)
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "SCREEN ON (SOT)",
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.textSecondary
                            )
                            Text(
                                text = formatLostPct(sotLostPct),
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = Color(0xFFEF5350),
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "$sotLostMah mAh · ${formatDur(effectiveScreenOnMs)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = theme.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Deep Sleep Lost Box
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(theme.surfaceElevated)
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "DEEP SLEEP",
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.textSecondary
                            )
                            Text(
                                text = formatLostPct(deepSleepLostPct),
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = theme.primaryAccent,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "$deepSleepLostMah mAh · ${formatDur(snap.deepSleepTimeMs)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = theme.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Awake BG Lost Box
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(theme.surfaceElevated)
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "AWAKE BG",
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.textSecondary
                            )
                            Text(
                                text = formatLostPct(awakeBgLostPct),
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = theme.secondaryAccent,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "$awakeBgLostMah mAh · ${formatDur(awakeStandbyMs)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = theme.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // 2. 2x2 Grid: Deep Sleep Time | CPU Awake | Screen-Off Time | App Background Drain
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = theme.surface),
                        modifier = Modifier
                            .weight(1f)
                            .border(1.dp, theme.outline.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
                            .testTag("deep_sleep_tile_duration")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Bedtime,
                                    contentDescription = null,
                                    tint = theme.primaryAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Deep Sleep",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = theme.textSecondary
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Text(
                                    text = formatDur(snap.deepSleepTimeMs),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = theme.textPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = String.format(Locale.US, "%.0f%%", deepSleepPct),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = theme.primaryAccent,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text(
                                text = "Lost ${formatLostPct(deepSleepLostPct)} ($deepSleepLostMah mAh)",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = theme.primaryAccent
                            )
                        }
                    }

                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = theme.surface),
                        modifier = Modifier
                            .weight(1f)
                            .border(1.dp, theme.outline.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
                            .testTag("deep_sleep_tile_awake")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Memory,
                                    contentDescription = null,
                                    tint = theme.secondaryAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "CPU Awake",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = theme.textSecondary
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Text(
                                    text = formatDur(awakeStandbyMs),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = theme.textPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = String.format(Locale.US, "%.0f%%", awakeStandbyPct),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = theme.secondaryAccent,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text(
                                text = "Lost ${formatLostPct(awakeBgLostPct)} ($awakeBgLostMah mAh)",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = theme.secondaryAccent
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = theme.surface),
                        modifier = Modifier
                            .weight(1f)
                            .border(1.dp, theme.outline.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Timer,
                                    contentDescription = null,
                                    tint = theme.primaryAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Screen-Off Time",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = theme.textSecondary
                                )
                            }
                            Text(
                                text = formatDur(snap.realBackgroundTimeMs),
                                style = MaterialTheme.typography.titleLarge,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = theme.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Total Standby: ${formatLostPct(bgLostPct)} ($bgLostMah mAh)",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = theme.textSecondary
                            )
                        }
                    }

                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = theme.surface),
                        modifier = Modifier
                            .weight(1f)
                            .border(1.dp, theme.outline.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
                            .clickable { onNavigateToApps() }
                            .testTag("deep_sleep_tile_bg_drain")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.TrendingDown,
                                    contentDescription = null,
                                    tint = theme.warningAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "App BG Drain",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = theme.textSecondary
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Text(
                                    text = if (isCalculatingUsage) "0 mAh" else "${totalBgDrainMah.roundToInt()} mAh",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = theme.textPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = usageSummary?.formattedTotalBackgroundTime ?: "0m",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = theme.warningAccent,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            val appBgPct = ((totalBgDrainMah / designCap.toFloat()) * 100f).coerceAtLeast(0f)
                            Text(
                                text = "Apps: ${formatLostPct(appBgPct)} of capacity",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = theme.warningAccent
                            )
                        }
                    }
                }
            }
        }

        // 3. CPU Deep Sleep vs. WakeLock Standby Ratio Card (fixed text wrapping)
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = theme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, theme.outline.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Sleep vs. Awake Ratio",
                            style = MaterialTheme.typography.titleSmall,
                            color = theme.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (deepSleepPct >= 80f) "Optimal Standby" else "Active WakeLocks",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (deepSleepPct >= 80f) theme.primaryAccent else theme.warningAccent,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }

                    val sleepWeight = (deepSleepPct / 100f).coerceIn(0.08f, 0.92f)
                    val awakeWeight = (1f - sleepWeight).coerceIn(0.08f, 0.92f)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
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
                                text = "Deep Sleep (${String.format(Locale.US, "%.0f%%", deepSleepPct)} · ${formatLostPct(deepSleepLostPct)})",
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
                                text = "Awake (${String.format(Locale.US, "%.0f%%", awakeStandbyPct)} · ${formatLostPct(awakeBgLostPct)})",
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.textSecondary
                            )
                        }
                    }
                }
            }
        }

        // 4. Top Background Draining Apps List Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Background App Activity",
                    style = MaterialTheme.typography.titleSmall,
                    color = theme.textPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${backgroundDrainerApps.size} apps",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = theme.textSecondary
                )
            }
        }

        if (backgroundDrainerApps.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = theme.surface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, theme.outline.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (!uiState.hasUsageStatsPermission) {
                                "Usage Access Required"
                            } else {
                                "No Heavy Background Drain"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = theme.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (!uiState.hasUsageStatsPermission) {
                                "Grant Usage Access to inspect per-app background service times."
                            } else {
                                "Installed apps are currently respecting standby sleep."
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
    modifier: Modifier = Modifier
) {
    val theme = LocalAppVisualTheme.current
    val ringColor = when {
        deepSleepPercent >= 80f -> theme.primaryAccent
        deepSleepPercent >= 55f -> theme.secondaryAccent
        else -> theme.warningAccent
    }

    Box(
        modifier = modifier.size(196.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 10f || h <= 10f) return@Canvas
            val cx = w / 2f
            val cy = h / 2f
            val strokeWidth = 13.dp.toPx()
            val radius = (minOf(w, h) / 2f) - strokeWidth * 1.5f
            val arcTopLeft = Offset(cx - radius, cy - radius)
            val arcSize = Size(radius * 2f, radius * 2f)

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ringColor.copy(alpha = 0.04f),
                        ringColor.copy(alpha = 0.12f),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = radius + strokeWidth * 1.4f
                ),
                radius = radius + strokeWidth * 1.4f,
                center = Offset(cx, cy)
            )

            drawCircle(
                color = theme.outline.copy(alpha = 0.25f),
                radius = radius,
                center = Offset(cx, cy),
                style = Stroke(width = strokeWidth)
            )

            val sweepAngle = (deepSleepPercent.coerceIn(2f, 100f) / 100f) * 360f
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
                style = MaterialTheme.typography.displayMedium.copy(
                    fontSize = 36.sp,
                    lineHeight = 40.sp,
                    fontWeight = FontWeight.Bold
                ),
                fontFamily = JetBrainsMonoFontFamily,
                color = theme.textPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = deepSleepDurationText,
                style = MaterialTheme.typography.labelMedium,
                color = theme.textSecondary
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
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = theme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, theme.outline.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = item.appLabel,
                    style = MaterialTheme.typography.bodyLarge,
                    color = theme.textPrimary,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "BG: ${item.formattedBackgroundTime} · Active: ${item.formattedTime}",
                    style = MaterialTheme.typography.bodySmall,
                    color = theme.textSecondary
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = String.format(Locale.US, "%.1f mAh · -%.1f%%", item.backgroundDrainMah, item.batteryPercentConsumed),
                    style = MaterialTheme.typography.bodyMedium,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = if (item.isHighBackgroundDrainer) theme.warningAccent else theme.primaryAccent,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "App Info",
                    style = MaterialTheme.typography.labelSmall,
                    color = theme.textSecondary
                )
            }
        }
    }
}
