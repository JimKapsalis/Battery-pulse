package com.example.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.TrendingDown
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
import com.example.data.telemetry.BatteryLossCalculator
import com.example.data.usage.AppBatteryUsageItem
import com.example.data.usage.AppUsageManager
import com.example.ui.BatteryGuruUiState
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.SegmentedProportionBar
import com.example.ui.components.StatusPillBadge
import com.example.ui.components.TelemetryCard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalAppVisualTheme
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Unified Active SOT, Kernel Standby, Deep Sleep Efficiency,
 * SOT vs. Standby % Lost Breakdown, WakeLock Duty Cycle, and Background App Drain Analyzer.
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

    val totalBgDrainMah = usageSummary?.items?.sumOf { it.backgroundDrainMah.toDouble() }?.toFloat() ?: 0f
    val usageTodayBarMs = usageSummary?.weeklyScreenTimeBars?.lastOrNull()?.screenTimeMs ?: 0L
    val designCap = uiState.settings.designCapacityMah.coerceAtLeast(2000)

    val loss = BatteryLossCalculator.compute(
        snap = snap,
        usageTodayScreenOnMs = usageTodayBarMs,
        designCapacityMah = designCap
    )
    val deepSleepPct = loss.deepSleepPercent
    val awakeStandbyPct = loss.awakeStandbyPercent
    val awakeStandbyMs = loss.awakeStandbyMs
    val effectiveScreenOnMs = loss.effectiveScreenOnMs
    val usedPercent = loss.usedPercentTotal
    val screenOffDrainPctPerHr = loss.screenOffDrainPctPerHr
    val sotLostPct = loss.sotLostPct
    val bgLostPct = loss.standbyLostPct
    val deepSleepLostPct = loss.deepSleepLostPct
    val awakeBgLostPct = loss.awakeBgLostPct
    val sotLostMah = loss.sotLostMah
    val bgLostMah = loss.standbyLostMah
    val deepSleepLostMah = loss.deepSleepLostMah
    val awakeBgLostMah = loss.awakeBgLostMah

    fun formatLostPct(pct: Float): String = BatteryLossCalculator.formatLostPct(pct)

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
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Hero SOT, Standby & Deep Sleep Efficiency Card
        item {
            TelemetryCard(
                cornerRadius = 22.dp,
                contentPadding = 16.dp,
                accentWashColor = if (deepSleepPct >= 80f) theme.primaryAccent else theme.secondaryAccent
            ) {
                SectionHeaderRow(
                    icon = Icons.Filled.Bedtime,
                    eyebrow = "ACTIVE SOT & KERNEL STANDBY ENGINE",
                    title = "SOT, Standby & Deep Sleep",
                    trailing = {
                        IconButton(
                            onClick = onRefresh,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(theme.surfaceElevated)
                                .border(1.dp, theme.outline.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                                .testTag("refresh_deep_sleep_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Refresh SOT and Standby Telemetry",
                                tint = theme.textPrimary,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                )

                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    DeepSleepCoreDial(
                        deepSleepPercent = deepSleepPct,
                        deepSleepDurationText = "${formatDur(loss.deepSleepMs)} · ${formatLostPct(bgLostPct)} lost"
                    )
                }

                val standbyRateHeadline = "${String.format(Locale.US, "%.2f%%/hr", screenOffDrainPctPerHr)} · ~${snap.standbyDrainMa.coerceIn(14, 145)} mA"
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(theme.surfaceElevated.copy(alpha = 0.72f))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "STANDBY RATE",
                            style = MaterialTheme.typography.labelSmall,
                            color = theme.textMuted
                        )
                        Text(
                            text = standbyRateHeadline,
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = theme.primaryAccent,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    StatusPillBadge(
                        text = "Lost ${formatLostPct(bgLostPct)} ($bgLostMah mAh)",
                        color = theme.secondaryAccent
                    )
                }
            }
        }

        // 2. Consolidated SOT Lost & Standby Lost Dual Cards + Power Share Split
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("deep_sleep_sot_standby_card"),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TelemetryCard(
                        cornerRadius = 18.dp,
                        contentPadding = 14.dp,
                        accentWashColor = theme.dangerAccent,
                        onClick = onNavigateToApps,
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Bolt,
                                contentDescription = null,
                                tint = theme.dangerAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "SOT Lost",
                                style = MaterialTheme.typography.labelLarge,
                                color = theme.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "${formatLostPct(sotLostPct)} · $sotLostMah mAh",
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = theme.dangerAccent,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${formatDur(effectiveScreenOnMs)} · ${String.format(Locale.US, "%.1f%%/hr", loss.screenOnDrainPctPerHr)} ›",
                            style = MaterialTheme.typography.labelSmall,
                            color = theme.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    TelemetryCard(
                        cornerRadius = 18.dp,
                        contentPadding = 14.dp,
                        accentWashColor = theme.secondaryAccent,
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Timer,
                                contentDescription = null,
                                tint = theme.secondaryAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Standby Lost",
                                style = MaterialTheme.typography.labelLarge,
                                color = theme.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "${formatLostPct(bgLostPct)} · $bgLostMah mAh",
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = theme.secondaryAccent,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${formatDur(loss.effectiveScreenOffMs)} · ${String.format(Locale.US, "%.2f%%/hr", screenOffDrainPctPerHr)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = theme.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                TelemetryCard(cornerRadius = 20.dp, contentPadding = 16.dp) {
                    SectionHeaderRow(
                        icon = Icons.Filled.Bolt,
                        eyebrow = snap.sessionResetReason.uppercase(Locale.US),
                        title = "Power Share Split",
                        trailing = {
                            StatusPillBadge(text = "-$usedPercent% · ${loss.totalLostMah} mAh", color = theme.primaryAccent)
                        }
                    )

                    SegmentedProportionBar(
                        segments = listOf(
                            sotLostPct.coerceAtLeast(0.15f) to theme.dangerAccent,
                            deepSleepLostPct.coerceAtLeast(0.08f) to theme.primaryAccent,
                            awakeBgLostPct.coerceAtLeast(0.05f) to theme.secondaryAccent
                        ),
                        height = 8.dp
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(13.dp))
                                .background(theme.surfaceElevated.copy(alpha = 0.72f))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "SCREEN ON",
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.textMuted
                            )
                            Text(
                                text = formatLostPct(sotLostPct),
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = theme.dangerAccent,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "$sotLostMah mAh · ${formatDur(effectiveScreenOnMs)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(13.dp))
                                .background(theme.surfaceElevated.copy(alpha = 0.72f))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "DEEP SLEEP",
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.textMuted
                            )
                            Text(
                                text = formatLostPct(deepSleepLostPct),
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = theme.primaryAccent,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "$deepSleepLostMah mAh · ${formatDur(loss.deepSleepMs)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(13.dp))
                                .background(theme.surfaceElevated.copy(alpha = 0.72f))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "AWAKE BG",
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.textMuted
                            )
                            Text(
                                text = formatLostPct(awakeBgLostPct),
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = theme.secondaryAccent,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "$awakeBgLostMah mAh · ${formatDur(awakeStandbyMs)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // 3. 2x2 Deep Sleep Hardware Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TelemetryCard(
                        cornerRadius = 18.dp,
                        contentPadding = 14.dp,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("deep_sleep_tile_duration")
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
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "Lost ${formatLostPct(deepSleepLostPct)} ($deepSleepLostMah mAh)",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = theme.primaryAccent
                        )
                    }

                    TelemetryCard(
                        cornerRadius = 18.dp,
                        contentPadding = 14.dp,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("deep_sleep_tile_awake")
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
                                fontWeight = FontWeight.Bold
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

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TelemetryCard(
                        cornerRadius = 18.dp,
                        contentPadding = 14.dp,
                        modifier = Modifier.weight(1f)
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
                            text = "Standby: ${formatLostPct(bgLostPct)} ($bgLostMah mAh)",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = theme.textSecondary
                        )
                    }

                    TelemetryCard(
                        cornerRadius = 18.dp,
                        contentPadding = 14.dp,
                        onClick = onNavigateToApps,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("deep_sleep_tile_bg_drain")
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
                                fontWeight = FontWeight.Bold
                            )
                        }
                        val appBgPct = ((totalBgDrainMah / designCap.toFloat()) * 100f).coerceAtLeast(0f)
                        Text(
                            text = "Apps: ${formatLostPct(appBgPct)} cap ›",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = theme.warningAccent
                        )
                    }
                }
            }
        }

        // 4. Sleep vs. Awake Duty Cycle Card
        item {
            TelemetryCard(cornerRadius = 18.dp, contentPadding = 16.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Sleep vs. Awake Duty Cycle",
                        style = MaterialTheme.typography.titleSmall,
                        color = theme.textPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    StatusPillBadge(
                        text = if (deepSleepPct >= 80f) "OPTIMAL" else "WAKELOCKS",
                        color = if (deepSleepPct >= 80f) theme.primaryAccent else theme.warningAccent
                    )
                }

                SegmentedProportionBar(
                    segments = listOf(
                        deepSleepPct.coerceAtLeast(4f) to theme.primaryAccent,
                        awakeStandbyPct.coerceAtLeast(4f) to theme.warningAccent
                    ),
                    height = 9.dp
                )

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

        // 5. Background App Activity Header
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
                    fontWeight = FontWeight.Bold
                )
                StatusPillBadge(
                    text = "${backgroundDrainerApps.size} APPS",
                    color = theme.secondaryAccent
                )
            }
        }

        if (backgroundDrainerApps.isEmpty()) {
            item {
                TelemetryCard(cornerRadius = 16.dp, contentPadding = 18.dp) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (!uiState.hasUsageStatsPermission) "Optional Usage Access" else "Clean Deep Sleep",
                            style = MaterialTheme.typography.titleSmall,
                            color = theme.textPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (!uiState.hasUsageStatsPermission) {
                                "Hardware Deep Sleep & standby drain are active. Enable Usage Access to list per-app wakeups."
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
                    onClick = { AppUsageManager.openAppDetails(context, appItem.packageName) }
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
        modifier = modifier.size(182.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 10f || h <= 10f) return@Canvas
            val cx = w / 2f
            val cy = h / 2f
            val strokeWidth = 12.dp.toPx()
            val outerR = (minOf(w, h) / 2f) - 3.dp.toPx()
            val radius = outerR - strokeWidth * 1.4f
            val arcTopLeft = Offset(cx - radius, cy - radius)
            val arcSize = Size(radius * 2f, radius * 2f)

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ringColor.copy(alpha = 0.04f),
                        ringColor.copy(alpha = 0.14f),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = outerR
                ),
                radius = outerR,
                center = Offset(cx, cy)
            )

            // 36 precision tick marks
            val ticks = 36
            val activeTicks = ((deepSleepPercent / 100f) * ticks).roundToInt()
            for (i in 0 until ticks) {
                val rad = ((i * (360f / ticks)) - 90f) * (PI / 180.0)
                val len = if (i % 9 == 0) 5.dp.toPx() else 2.5.dp.toPx()
                val sx = cx + (cos(rad) * (outerR - len)).toFloat()
                val sy = cy + (sin(rad) * (outerR - len)).toFloat()
                val ex = cx + (cos(rad) * outerR).toFloat()
                val ey = cy + (sin(rad) * outerR).toFloat()
                drawLine(
                    color = if (i <= activeTicks) ringColor.copy(alpha = 0.72f) else theme.outline.copy(alpha = 0.28f),
                    start = Offset(sx, sy),
                    end = Offset(ex, ey),
                    strokeWidth = 1.4.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            drawCircle(
                color = theme.outline.copy(alpha = 0.25f),
                radius = radius,
                center = Offset(cx, cy),
                style = Stroke(width = strokeWidth)
            )

            val sweepAngle = (deepSleepPercent.coerceIn(2f, 100f) / 100f) * 360f
            drawArc(
                color = ringColor.copy(alpha = 0.24f),
                startAngle = -90f,
                sweepAngle = sweepAngle,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth * 1.65f, cap = StrokeCap.Round)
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
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 24.dp)
        ) {
            Text(
                text = String.format(Locale.US, "%.0f%%", deepSleepPercent),
                style = MaterialTheme.typography.displayMedium.copy(
                    fontSize = 32.sp,
                    lineHeight = 36.sp,
                    fontWeight = FontWeight.ExtraBold
                ),
                fontFamily = JetBrainsMonoFontFamily,
                color = ringColor,
                maxLines = 1,
                softWrap = false
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "DEEP SLEEP",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = JetBrainsMonoFontFamily,
                color = theme.textMuted,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Text(
                text = deepSleepDurationText,
                style = MaterialTheme.typography.labelSmall,
                color = theme.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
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
    TelemetryCard(
        cornerRadius = 15.dp,
        contentPadding = 13.dp,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = item.appLabel,
                    style = MaterialTheme.typography.titleSmall,
                    color = theme.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "BG: ${item.formattedBackgroundTime} · Active: ${item.formattedTime}",
                    style = MaterialTheme.typography.labelSmall,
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
                    style = MaterialTheme.typography.labelLarge,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = if (item.isHighBackgroundDrainer) theme.warningAccent else theme.primaryAccent,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "App Info ›",
                    style = MaterialTheme.typography.labelSmall,
                    color = theme.textMuted
                )
            }
        }
    }
}
