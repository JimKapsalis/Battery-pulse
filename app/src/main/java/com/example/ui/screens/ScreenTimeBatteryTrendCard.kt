package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.usage.UsageTimeRange
import com.example.ui.BatteryGuruUiState
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.StatusPillBadge
import com.example.ui.components.TelemetryCard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalAppVisualTheme
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private data class DailyScreenBatteryPoint(
    val dayLetter: String,
    val dayLabel: String,
    val dateTitle: String,
    val screenTimeHours: Float,
    val formattedDuration: String,
    val drainMah: Float,
    val batteryPercent: Float,
    val drainRatePercentPerHour: Float,
    val isToday: Boolean
)

@Composable
fun ScreenTimeBatteryTrendCard(
    uiState: BatteryGuruUiState,
    effectiveScreenOnMs: Long = uiState.liveSnapshot.realScreenOnTimeMs,
    screenOnText: String = uiState.appUsageSummary?.formattedTotalScreenTime ?: "0m",
    cardTestTag: String = "screen_time_battery_trend_card",
    modifier: Modifier = Modifier
) {
    val theme = LocalAppVisualTheme.current
    val haptic = LocalHapticFeedback.current
    val snap = uiState.liveSnapshot
    val safeCapacityMah = uiState.settings.designCapacityMah.coerceAtLeast(1500)
    val baseDischargeMa = abs(snap.currentNowMa).coerceIn(260, 520)
    val todayUsageMs = if (uiState.selectedUsageRange == UsageTimeRange.TODAY) {
        uiState.appUsageSummary?.totalScreenTimeMs ?: 0L
    } else {
        0L
    }
    val fallbackTodayScreenOnMs = when {
        todayUsageMs > 0L -> todayUsageMs
        effectiveScreenOnMs > 0L -> effectiveScreenOnMs
        else -> snap.realScreenOnTimeMs
    }

    val realWeeklyBars = uiState.appUsageSummary?.weeklyScreenTimeBars.orEmpty()
    val dailyPoints: List<DailyScreenBatteryPoint> = if (realWeeklyBars.size == 7) {
        realWeeklyBars.mapIndexed { idx, bar ->
            val isToday = idx == 6 || bar.isToday
            val hrs = if (isToday) {
                if (bar.screenTimeHours > 0f) bar.screenTimeHours
                else (fallbackTodayScreenOnMs / 3_600_000f).coerceIn(0f, 24f)
            } else {
                bar.screenTimeHours.coerceIn(0f, 24f)
            }
            val todayTotalDrainMah = if (uiState.selectedUsageRange == UsageTimeRange.TODAY) {
                uiState.appUsageSummary?.totalEstimatedDrainMah ?: 0f
            } else {
                0f
            }
            val drainMah = if (isToday) {
                when {
                    bar.estimatedDrainMah > 0f -> bar.estimatedDrainMah
                    todayTotalDrainMah > 0f -> todayTotalDrainMah
                    else -> hrs * baseDischargeMa
                }
            } else if (bar.estimatedDrainMah > 0f) {
                bar.estimatedDrainMah
            } else {
                hrs * baseDischargeMa
            }
            val pctUsed = if (bar.batteryPercentUsed > 0f) {
                bar.batteryPercentUsed
            } else {
                ((drainMah / safeCapacityMah.toFloat()) * 100f).coerceIn(0f, 150f)
            }
            val ratePctPerHr = if (hrs >= 0.04f) {
                (pctUsed / hrs).coerceIn(2.5f, 35.0f)
            } else if (bar.drainRatePercentPerHour > 0f) {
                bar.drainRatePercentPerHour
            } else {
                ((baseDischargeMa.toFloat() / safeCapacityMah.toFloat()) * 100f).coerceIn(4.0f, 18.0f)
            }
            val formattedDur = if (bar.screenTimeMs > 0L) {
                bar.formattedDuration
            } else if (isToday && screenOnText.isNotBlank()) {
                screenOnText
            } else {
                "0m"
            }
            DailyScreenBatteryPoint(
                dayLetter = bar.dayLetter,
                dayLabel = bar.dayLabel,
                dateTitle = bar.dateTitle,
                screenTimeHours = hrs,
                formattedDuration = formattedDur,
                drainMah = drainMah,
                batteryPercent = pctUsed,
                drainRatePercentPerHour = ratePctPerHr,
                isToday = isToday
            )
        }
    } else {
        val dayMap = mapOf(
            Calendar.MONDAY to ("M" to "Mon"),
            Calendar.TUESDAY to ("T" to "Tue"),
            Calendar.WEDNESDAY to ("W" to "Wed"),
            Calendar.THURSDAY to ("T" to "Thu"),
            Calendar.FRIDAY to ("F" to "Fri"),
            Calendar.SATURDAY to ("S" to "Sat"),
            Calendar.SUNDAY to ("S" to "Sun")
        )
        (6 downTo 0).map { daysAgo ->
            val cal = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, -daysAgo)
            }
            val (letter, label) = dayMap[cal.get(Calendar.DAY_OF_WEEK)] ?: ("D" to "Day")
            val isToday = daysAgo == 0
            val hrs = if (isToday) (fallbackTodayScreenOnMs / 3_600_000f).coerceIn(0f, 24f) else 0f
            val drainMah = if (isToday) hrs * baseDischargeMa else 0f
            val pctUsed = ((drainMah / safeCapacityMah.toFloat()) * 100f).coerceIn(0f, 150f)
            val ratePctPerHr = if (hrs >= 0.04f) (pctUsed / hrs).coerceIn(2.5f, 35.0f) else 0f
            DailyScreenBatteryPoint(
                dayLetter = letter,
                dayLabel = if (isToday) "Today" else label,
                dateTitle = if (isToday) "Today" else label,
                screenTimeHours = hrs,
                formattedDuration = if (isToday) screenOnText else "0m",
                drainMah = drainMah,
                batteryPercent = pctUsed,
                drainRatePercentPerHour = ratePctPerHr,
                isToday = isToday
            )
        }
    }

    var selectedDayIndex by rememberSaveable { mutableStateOf(6) }
    var showMahMode by rememberSaveable { mutableStateOf(false) }

    val safeSelectedIndex = selectedDayIndex.coerceIn(0, dailyPoints.lastIndex.coerceAtLeast(0))
    val selectedPoint = dailyPoints.getOrElse(safeSelectedIndex) { dailyPoints.last() }
    val todayPoint = dailyPoints.last()

    val activeDays = dailyPoints.filter { it.screenTimeHours > 0.02f || it.drainMah > 5f }
        .ifEmpty { listOf(todayPoint) }
    val avgScreenHours = activeDays.map { it.screenTimeHours }.average().toFloat()
    val avgBatteryPct = activeDays.map { it.batteryPercent }.average().toFloat()
    val avgDrainMah = activeDays.map { it.drainMah }.average().toFloat()

    val trendDeltaPct = if (avgBatteryPct >= 1f) {
        (((todayPoint.batteryPercent - avgBatteryPct) / avgBatteryPct) * 100f).roundToInt().coerceIn(-99, 199)
    } else 0

    val trendBadgeText = when {
        trendDeltaPct > 4 -> "+$trendDeltaPct% vs 7d"
        trendDeltaPct < -4 -> "$trendDeltaPct% vs 7d"
        else -> "Steady 7d"
    }
    val trendBadgeColor = when {
        trendDeltaPct > 15 -> theme.warningAccent
        trendDeltaPct < -5 -> theme.primaryAccent
        else -> theme.secondaryAccent
    }

    val maxBarHours = if ((dailyPoints.maxOfOrNull { it.screenTimeHours } ?: 8f) > 8f) 12f else 8f
    val maxDrainMah = when {
        (dailyPoints.maxOfOrNull { it.drainMah } ?: 2000f) > 3000f -> 4500f
        (dailyPoints.maxOfOrNull { it.drainMah } ?: 2000f) > 2000f -> 3000f
        else -> 2000f
    }
    val maxBatteryPct = if ((dailyPoints.maxOfOrNull { it.batteryPercent } ?: 80f) > 80f) 120f else 80f

    val leftAxisLabels = if (!showMahMode) {
        if (maxBarHours > 8f) listOf("12h", "9h", "6h", "3h", "0h")
        else listOf("8h", "6h", "4h", "2h", "0h")
    } else {
        val topK = (maxDrainMah / 1000f)
        listOf(
            String.format(Locale.US, "%.1fk", topK),
            String.format(Locale.US, "%.1fk", topK * 0.75f),
            String.format(Locale.US, "%.1fk", topK * 0.5f),
            String.format(Locale.US, "%.1fk", topK * 0.25f),
            "0"
        )
    }
    val rightAxisLabels = if (maxBatteryPct > 80f) {
        listOf("120%", "90%", "60%", "30%", "0%")
    } else {
        listOf("80%", "60%", "40%", "20%", "0%")
    }

    TelemetryCard(
        cornerRadius = 20.dp,
        contentPadding = 16.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag(cardTestTag)
    ) {
        SectionHeaderRow(
            icon = Icons.Filled.BarChart,
            eyebrow = "7-DAY CORRELATION",
            title = "Screen Time & Battery Trend",
            trailing = {
                StatusPillBadge(text = trendBadgeText, color = trendBadgeColor)
            }
        )

        // Legend + Mode Toggle Pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(theme.primaryAccent)
                    )
                    Text(
                        text = if (!showMahMode) "Screen (h)" else "Drain (mAh)",
                        style = MaterialTheme.typography.labelSmall,
                        color = theme.textSecondary
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(theme.secondaryAccent)
                    )
                    Text(
                        text = "Battery %",
                        style = MaterialTheme.typography.labelSmall,
                        color = theme.textSecondary
                    )
                }
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(theme.surfaceElevated)
                    .border(1.dp, theme.outline.copy(alpha = 0.4f), RoundedCornerShape(50))
                    .padding(2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                listOf(false to "Hrs + %", true to "mAh + %").forEach { (isMah, label) ->
                    val active = showMahMode == isMah
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(
                                if (active) theme.primaryAccent.copy(alpha = 0.22f)
                                else Color.Transparent
                            )
                            .clickable { showMahMode = isMah }
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = if (active) theme.primaryAccent else theme.textSecondary,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
        }

        // Dual-Axis 7-Day Bar Chart + Battery Trend Spline Overlay
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(152.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(end = 6.dp, bottom = 22.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                leftAxisLabels.forEach { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = theme.textMuted
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                theme.surfaceElevated.copy(alpha = if (theme.isDark) 0.58f else 0.84f),
                                theme.surface.copy(alpha = if (theme.isDark) 0.42f else 0.62f)
                            )
                        )
                    )
                    .border(
                        1.dp,
                        Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = if (theme.isDark) 0.20f else 0.82f),
                                theme.outline.copy(alpha = 0.30f),
                                Color.White.copy(alpha = 0.05f)
                            )
                        ),
                        RoundedCornerShape(16.dp)
                    )
                    .padding(horizontal = 6.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.Bottom
                ) {
                    dailyPoints.forEachIndexed { index, point ->
                        val isSelected = index == safeSelectedIndex
                        val rawValue = if (!showMahMode) point.screenTimeHours else point.drainMah
                        val maxScale = if (!showMahMode) maxBarHours else maxDrainMah
                        val fraction = if (rawValue <= 0.02f) 0.04f else (rawValue / maxScale).coerceIn(0.08f, 1f)

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isSelected) theme.primaryAccent.copy(alpha = 0.12f)
                                    else Color.Transparent
                                )
                                .clickable {
                                    if (selectedDayIndex != index) {
                                        selectedDayIndex = index
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                }
                                .padding(vertical = 2.dp)
                                .testTag("screen_time_trend_bar_$index")
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(18.dp)
                                    .weight(1f)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(theme.outline.copy(alpha = if (theme.isDark) 0.14f else 0.18f)),
                                contentAlignment = Alignment.BottomCenter
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .fillMaxHeight(fraction)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(
                                            when {
                                                rawValue <= 0.02f -> Brush.verticalGradient(
                                                    listOf(
                                                        theme.outline.copy(alpha = 0.35f),
                                                        theme.outline.copy(alpha = 0.16f)
                                                    )
                                                )
                                                isSelected -> Brush.verticalGradient(
                                                    listOf(theme.primaryAccent, theme.primaryAccent.copy(alpha = 0.55f))
                                                )
                                                else -> Brush.verticalGradient(
                                                    listOf(theme.primaryAccent.copy(alpha = 0.72f), theme.primaryAccent.copy(alpha = 0.24f))
                                                )
                                            }
                                        )
                                        .border(
                                            width = 0.75.dp,
                                            color = Color.White.copy(alpha = if (isSelected) 0.42f else if (rawValue <= 0.02f) 0.08f else 0.18f),
                                            shape = RoundedCornerShape(9.dp)
                                        )
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = point.dayLetter,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = when {
                                    isSelected -> theme.primaryAccent
                                    point.isToday -> theme.textPrimary
                                    else -> theme.textSecondary
                                },
                                fontWeight = if (isSelected || point.isToday) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }

                val trendLineColor = theme.secondaryAccent
                val selectedNodeRingColor = theme.primaryAccent
                val surfaceColor = theme.surface
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = 24.dp, top = 6.dp)
                ) {
                    if (dailyPoints.size >= 2 && size.width > 0f && size.height > 0f) {
                        val slotWidth = size.width / dailyPoints.size.toFloat()
                        val offsets = dailyPoints.mapIndexed { idx, pt ->
                            val x = slotWidth * idx + slotWidth / 2f
                            val normalizedY = (pt.batteryPercent / maxBatteryPct).coerceIn(0.03f, 0.98f)
                            val y = size.height * (1f - normalizedY)
                            Offset(x, y)
                        }

                        val linePath = Path().apply {
                            moveTo(offsets.first().x, offsets.first().y)
                            for (i in 0 until offsets.lastIndex) {
                                val curr = offsets[i]
                                val next = offsets[i + 1]
                                val ctrlX = (curr.x + next.x) / 2f
                                cubicTo(ctrlX, curr.y, ctrlX, next.y, next.x, next.y)
                            }
                        }

                        val fillPath = Path().apply {
                            addPath(linePath)
                            lineTo(offsets.last().x, size.height)
                            lineTo(offsets.first().x, size.height)
                            close()
                        }

                        drawPath(
                            path = fillPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    trendLineColor.copy(alpha = 0.22f),
                                    Color.Transparent
                                )
                            )
                        )

                        // Luminous glow halo beneath the spline
                        drawPath(
                            path = linePath,
                            color = trendLineColor.copy(alpha = 0.24f),
                            style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
                        )

                        drawPath(
                            path = linePath,
                            color = trendLineColor,
                            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                        )

                        offsets.forEachIndexed { idx, center ->
                            val isSel = idx == safeSelectedIndex
                            if (isSel) {
                                drawCircle(
                                    color = selectedNodeRingColor.copy(alpha = 0.30f),
                                    radius = 9.dp.toPx(),
                                    center = center
                                )
                            }
                            drawCircle(
                                color = surfaceColor,
                                radius = if (isSel) 5.2.dp.toPx() else 3.8.dp.toPx(),
                                center = center
                            )
                            drawCircle(
                                color = if (isSel) selectedNodeRingColor else trendLineColor,
                                radius = if (isSel) 3.6.dp.toPx() else 2.5.dp.toPx(),
                                center = center
                            )
                            drawCircle(
                                color = Color.White.copy(alpha = 0.90f),
                                radius = if (isSel) 1.5.dp.toPx() else 1.0.dp.toPx(),
                                center = center
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(start = 6.dp, bottom = 22.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.Start
            ) {
                rightAxisLabels.forEach { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = theme.secondaryAccent.copy(alpha = 0.8f)
                    )
                }
            }
        }

        // Selected Day Breakdown & 3 Summary Tiles
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(theme.surfaceElevated.copy(alpha = 0.72f))
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = selectedPoint.dateTitle.uppercase(Locale.US),
                    style = MaterialTheme.typography.labelSmall,
                    color = theme.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = selectedPoint.formattedDuration,
                    style = MaterialTheme.typography.titleSmall,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = theme.primaryAccent,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "Screen Time",
                    style = MaterialTheme.typography.labelSmall,
                    color = theme.textSecondary
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(theme.surfaceElevated.copy(alpha = 0.72f))
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "SCREEN DRAIN",
                    style = MaterialTheme.typography.labelSmall,
                    color = theme.textMuted,
                    maxLines = 1
                )
                Text(
                    text = String.format(
                        Locale.US,
                        "%.0f%% (%d)",
                        selectedPoint.batteryPercent,
                        selectedPoint.drainMah.roundToInt()
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = theme.secondaryAccent,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = String.format(Locale.US, "%.1f%%/hr pace", selectedPoint.drainRatePercentPerHour),
                    style = MaterialTheme.typography.labelSmall,
                    color = theme.textSecondary,
                    maxLines = 1
                )
            }

            val avgHoursWhole = avgScreenHours.toInt()
            val avgMinsRem = ((avgScreenHours - avgHoursWhole) * 60f).roundToInt().coerceIn(0, 59)
            val avgDurFormatted = if (avgHoursWhole > 0) "${avgHoursWhole}h ${avgMinsRem}m" else "${avgMinsRem}m"

            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(theme.surfaceElevated.copy(alpha = 0.72f))
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "7-DAY AVG",
                    style = MaterialTheme.typography.labelSmall,
                    color = theme.textMuted,
                    maxLines = 1
                )
                Text(
                    text = avgDurFormatted,
                    style = MaterialTheme.typography.titleSmall,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = theme.textPrimary,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1
                )
                Text(
                    text = String.format(Locale.US, "%.0f%% · %dmAh", avgBatteryPct, avgDrainMah.roundToInt()),
                    style = MaterialTheme.typography.labelSmall,
                    color = theme.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
