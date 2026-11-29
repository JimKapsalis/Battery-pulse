package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.ChargeSessionEntity
import com.example.data.local.ThermalSampleEntity
import com.example.data.repository.BatteryHealthCalculationState
import com.example.ui.theme.LocalAppVisualTheme
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Modern hexagonal Battery Pulse brand crest logo.
 */
@Composable
fun BatteryGuruCrestLogo(
    modifier: Modifier = Modifier,
    size: Dp = 38.dp,
    isAnimated: Boolean = true
) {
    val theme = LocalAppVisualTheme.current
    val infiniteTransition = rememberInfiniteTransition(label = "crest_pulse")
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "crest_glow"
    )

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        if (w <= 4f || h <= 4f) return@Canvas
        val cx = w / 2f
        val cy = h / 2f
        val radius = (minOf(w, h) / 2f) * 0.88f

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    theme.primaryAccent.copy(alpha = if (isAnimated) glowAlpha * 0.25f else 0.15f),
                    Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = radius * 1.25f
            ),
            radius = radius * 1.25f,
            center = Offset(cx, cy)
        )

        val hexPath = Path().apply {
            for (i in 0 until 6) {
                val angleRad = (60.0 * i - 90.0) * (PI / 180.0)
                val px = cx + (radius * cos(angleRad)).toFloat()
                val py = cy + (radius * sin(angleRad)).toFloat()
                if (i == 0) moveTo(px, py) else lineTo(px, py)
            }
            close()
        }

        drawPath(
            path = hexPath,
            color = theme.surface
        )

        drawPath(
            path = hexPath,
            brush = Brush.linearGradient(
                colors = listOf(theme.primaryAccent, theme.secondaryAccent),
                start = Offset(0f, 0f),
                end = Offset(w, h)
            ),
            style = Stroke(width = w * 0.07f, join = StrokeJoin.Round)
        )

        val boltPath = Path().apply {
            moveTo(cx + radius * 0.08f, cy - radius * 0.50f)
            lineTo(cx - radius * 0.28f, cy + radius * 0.04f)
            lineTo(cx + radius * 0.02f, cy + radius * 0.04f)
            lineTo(cx - radius * 0.10f, cy + radius * 0.50f)
            lineTo(cx + radius * 0.30f, cy - radius * 0.06f)
            lineTo(cx + radius * 0.0f, cy - radius * 0.06f)
            close()
        }

        drawPath(
            path = boltPath,
            brush = Brush.verticalGradient(
                colors = listOf(theme.primaryAccent, theme.secondaryAccent)
            )
        )
    }
}

/**
 * Glowing Neon Circular Battery Hub Gauge (matching screenshot-1.jpg):
 * - Outer soft neon green/cyan radial halo
 * - Crisp 360° dark track ring + glowing neon progress arc
 * - Center: Large bold "74%", "REMAINING" subtitle, and "⚡ Charging" pill badge
 */
@Composable
fun ElectricCoreGauge(
    socPercent: Int,
    isCharging: Boolean,
    statusLabel: String,
    currentMa: Int,
    powerWatts: Float,
    temperatureC: Float,
    voltageMv: Int,
    modifier: Modifier = Modifier
) {
    val theme = LocalAppVisualTheme.current
    val animatedSoc by animateFloatAsState(
        targetValue = socPercent.coerceIn(0, 100).toFloat(),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "soc_sweep"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "neon_halo_anim")
    val glowPulse by infiniteTransition.animateFloat(
        initialValue = 0.75f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_pulse"
    )

    val ringColor = when {
        temperatureC >= 42f -> theme.dangerAccent
        socPercent <= 15 && !isCharging -> theme.warningAccent
        else -> theme.primaryAccent
    }

    Box(
        modifier = modifier.size(220.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 10f || h <= 10f) return@Canvas
            val cx = w / 2f
            val cy = h / 2f
            val strokeWidth = 12.dp.toPx()
            val radius = (minOf(w, h) / 2f) - strokeWidth * 1.6f
            val arcTopLeft = Offset(cx - radius, cy - radius)
            val arcSize = Size(radius * 2f, radius * 2f)

            // Ambient radial neon halo around ring
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ringColor.copy(alpha = 0.04f),
                        ringColor.copy(alpha = 0.16f * glowPulse),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = radius + strokeWidth * 1.8f
                ),
                radius = radius + strokeWidth * 1.8f,
                center = Offset(cx, cy)
            )

            // Inner dark obsidian disc
            drawCircle(
                color = theme.background.copy(alpha = 0.65f),
                radius = radius - strokeWidth * 0.5f,
                center = Offset(cx, cy)
            )

            // Full 360° background track ring
            drawCircle(
                color = theme.outline.copy(alpha = 0.35f),
                radius = radius,
                center = Offset(cx, cy),
                style = Stroke(width = strokeWidth)
            )

            val sweepAngle = (animatedSoc / 100f) * 360f
            if (sweepAngle > 0.5f) {
                // Soft outer neon bloom arc
                drawArc(
                    color = ringColor.copy(alpha = 0.28f * glowPulse),
                    startAngle = -90f,
                    sweepAngle = sweepAngle,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth * 1.9f, cap = StrokeCap.Round)
                )

                // Core high-brightness neon arc
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            ringColor.copy(alpha = 0.85f),
                            ringColor,
                            Color(0xFF69F0AE),
                            ringColor
                        ),
                        center = Offset(cx, cy)
                    ),
                    startAngle = -90f,
                    sweepAngle = sweepAngle,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "$socPercent%",
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = 48.sp,
                    lineHeight = 52.sp,
                    fontWeight = FontWeight.ExtraBold
                ),
                color = theme.textPrimary
            )

            Text(
                text = "REMAINING",
                style = MaterialTheme.typography.labelMedium.copy(
                    letterSpacing = 1.2.sp
                ),
                color = theme.textSecondary
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Glowing status pill inside the ring ("⚡ Charging" / "⚡ Discharging")
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(ringColor.copy(alpha = 0.14f))
                    .border(1.dp, ringColor.copy(alpha = 0.55f), RoundedCornerShape(50))
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Bolt,
                    contentDescription = null,
                    tint = ringColor,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = if (isCharging) "Charging" else statusLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = ringColor,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/**
 * Health & Capacity Dial matching screenshot-3.jpg ("Good" / Health Ring).
 */
@Composable
fun HealthCalibrationDial(
    healthState: BatteryHealthCalculationState,
    modifier: Modifier = Modifier
) {
    val theme = LocalAppVisualTheme.current

    Box(
        modifier = modifier.size(165.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val cy = h / 2f
            val stroke = 11.dp.toPx()
            val r = (minOf(w, h) / 2f) - stroke * 1.3f

            // Ambient cyan/emerald glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        theme.secondaryAccent.copy(alpha = 0.16f),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = r + stroke * 1.5f
                ),
                radius = r + stroke * 1.5f,
                center = Offset(cx, cy)
            )

            drawCircle(
                color = theme.outline.copy(alpha = 0.35f),
                radius = r,
                center = Offset(cx, cy),
                style = Stroke(width = stroke)
            )

            when (healthState) {
                is BatteryHealthCalculationState.Calculating -> {
                    val progressRatio = (healthState.activeSessionDeltaSoc.toFloat() /
                        healthState.minRequiredDeltaSoc.coerceAtLeast(1)).coerceIn(0.18f, 1f)

                    drawArc(
                        color = theme.secondaryAccent.copy(alpha = 0.25f),
                        startAngle = -90f,
                        sweepAngle = progressRatio * 360f,
                        useCenter = false,
                        topLeft = Offset(cx - r, cy - r),
                        size = Size(r * 2, r * 2),
                        style = Stroke(width = stroke * 1.7f, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = theme.secondaryAccent,
                        startAngle = -90f,
                        sweepAngle = progressRatio * 360f,
                        useCenter = false,
                        topLeft = Offset(cx - r, cy - r),
                        size = Size(r * 2, r * 2),
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                }
                is BatteryHealthCalculationState.Calibrated -> {
                    val sweep = (healthState.healthPercent.coerceIn(0f, 100f) / 100f) * 360f
                    val arcColor = when {
                        healthState.healthPercent >= 85f -> theme.secondaryAccent
                        healthState.healthPercent >= 75f -> theme.primaryAccent
                        else -> theme.warningAccent
                    }
                    drawArc(
                        color = arcColor.copy(alpha = 0.25f),
                        startAngle = -90f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = Offset(cx - r, cy - r),
                        size = Size(r * 2, r * 2),
                        style = Stroke(width = stroke * 1.7f, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = arcColor,
                        startAngle = -90f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = Offset(cx - r, cy - r),
                        size = Size(r * 2, r * 2),
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                }
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(14.dp)
        ) {
            when (healthState) {
                is BatteryHealthCalculationState.Calculating -> {
                    Text(
                        text = "Good",
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = theme.textPrimary
                    )
                    Text(
                        text = "Calculating…",
                        style = MaterialTheme.typography.labelMedium,
                        color = theme.secondaryAccent
                    )
                }
                is BatteryHealthCalculationState.Calibrated -> {
                    val shortWord = when {
                        healthState.healthPercent >= 85f -> "Good"
                        healthState.healthPercent >= 75f -> "Fair"
                        else -> "Aged"
                    }
                    Text(
                        text = shortWord,
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = theme.textPrimary
                    )
                    Text(
                        text = String.format(Locale.US, "%.1f%%", healthState.healthPercent),
                        style = MaterialTheme.typography.labelLarge,
                        color = theme.secondaryAccent
                    )
                }
            }
        }
    }
}

/**
 * Real-time Thermal Waveform chart.
 */
@Composable
fun ThermalWaveformCanvas(
    samples: List<ThermalSampleEntity>,
    currentTempC: Float,
    thresholdTempC: Float,
    modifier: Modifier = Modifier
) {
    val theme = LocalAppVisualTheme.current
    val points = if (samples.size >= 2) {
        samples.map { it.tempC }
    } else {
        List(8) { currentTempC }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(160.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(theme.surfaceElevated)
            .border(1.dp, theme.outline.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
            .padding(14.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val minTemp = (minOf(points.minOrNull() ?: 20f, 20f) - 3f).coerceAtLeast(10f)
            val maxTemp = (maxOf(points.maxOrNull() ?: 42f, thresholdTempC + 3f)).coerceAtMost(60f)
            val tempRange = (maxTemp - minTemp).coerceAtLeast(5f)

            fun yForTemp(t: Float): Float {
                val norm = ((t - minTemp) / tempRange).coerceIn(0f, 1f)
                return h - (norm * h * 0.86f) - h * 0.07f
            }

            for (i in 0..2) {
                val gy = h * (i / 2f)
                drawLine(
                    color = theme.outline.copy(alpha = 0.2f),
                    start = Offset(0f, gy),
                    end = Offset(w, gy),
                    strokeWidth = 1.dp.toPx()
                )
            }

            val thresholdY = yForTemp(thresholdTempC)
            drawLine(
                color = theme.dangerAccent.copy(alpha = 0.7f),
                start = Offset(0f, thresholdY),
                end = Offset(w, thresholdY),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
            )

            val linePath = Path()
            val fillPath = Path()
            val stepX = w / (points.size - 1).coerceAtLeast(1)

            points.forEachIndexed { idx, temp ->
                val x = idx * stepX
                val y = yForTemp(temp)
                if (idx == 0) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, h)
                    fillPath.lineTo(x, y)
                } else {
                    val prevX = (idx - 1) * stepX
                    val prevY = yForTemp(points[idx - 1])
                    val ctrlX = (prevX + x) / 2f
                    linePath.cubicTo(ctrlX, prevY, ctrlX, y, x, y)
                    fillPath.cubicTo(ctrlX, prevY, ctrlX, y, x, y)
                }
                if (idx == points.lastIndex) {
                    fillPath.lineTo(x, h)
                    fillPath.close()
                }
            }

            val lineAccent = when {
                currentTempC >= thresholdTempC -> theme.dangerAccent
                currentTempC >= 35f -> theme.warningAccent
                else -> theme.primaryAccent
            }

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        lineAccent.copy(alpha = 0.25f),
                        Color.Transparent
                    )
                )
            )

            drawPath(
                path = linePath,
                brush = Brush.horizontalGradient(
                    colors = listOf(theme.secondaryAccent, lineAccent)
                ),
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
            )

            val lastY = yForTemp(points.last())
            drawCircle(
                color = lineAccent,
                radius = 4.dp.toPx(),
                center = Offset(w, lastY)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopStart),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "THERMAL TRACE",
                style = MaterialTheme.typography.labelSmall,
                color = theme.textSecondary
            )
            Text(
                text = "ALERT: ${thresholdTempC.roundToInt()}°C",
                style = MaterialTheme.typography.labelSmall,
                color = theme.dangerAccent
            )
        }
    }
}

/**
 * Calibration Over Time Spline Area Chart (matching screenshot-3.jpg).
 */
@Composable
fun PerChargeCapacityBarChart(
    sessions: List<ChargeSessionEntity>,
    designCapacityMah: Int,
    modifier: Modifier = Modifier
) {
    val theme = LocalAppVisualTheme.current
    val valid = sessions.filter { it.isCalibrationValid && it.estimatedFullCapacityMah != null }
        .take(8)
        .reversed()

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(175.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(theme.surfaceElevated)
            .border(1.dp, theme.outline.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
            .padding(14.dp)
    ) {
        val points = if (valid.isNotEmpty()) {
            valid.map { it.estimatedFullCapacityMah ?: designCapacityMah.toFloat() }
        } else {
            emptyList()
        }

        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Calibration Over Time",
                    style = MaterialTheme.typography.titleSmall,
                    color = theme.textPrimary,
                    fontWeight = FontWeight.Bold
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(theme.secondaryAccent.copy(alpha = 0.16f))
                        .border(1.dp, theme.secondaryAccent.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    val badgeText = if (points.isNotEmpty()) {
                        "Current: ${points.last().roundToInt()} mAh"
                    } else {
                        "Design: $designCapacityMah mAh • Calculating…"
                    }
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = theme.secondaryAccent,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (points.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Calculating…",
                            style = MaterialTheme.typography.titleMedium,
                            color = theme.secondaryAccent,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Charge ≥15% ΔSoC or tap 'Recalibrate Battery' below to plot real capacity.",
                            style = MaterialTheme.typography.bodySmall,
                            color = theme.textSecondary
                        )
                    }
                }
            } else {
                val plotPoints = if (points.size == 1) listOf(points.first(), points.first()) else points
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val maxCap = maxOf(designCapacityMah * 1.05f, plotPoints.maxOrNull() ?: designCapacityMah.toFloat())
                    val minCap = minOf(designCapacityMah * 0.75f, (plotPoints.minOrNull() ?: designCapacityMah.toFloat()) * 0.95f)
                    val range = (maxCap - minCap).coerceAtLeast(300f)

                    fun yFor(cap: Float): Float {
                        val norm = ((cap - minCap) / range).coerceIn(0f, 1f)
                        return h - (norm * h * 0.82f) - h * 0.08f
                    }

                    for (i in 0..3) {
                        val gy = h * (i / 3f)
                        drawLine(
                            color = theme.outline.copy(alpha = 0.25f),
                            start = Offset(0f, gy),
                            end = Offset(w, gy),
                            strokeWidth = 1.dp.toPx()
                        )
                    }

                    val linePath = Path()
                    val fillPath = Path()
                    val stepX = w / (plotPoints.size - 1).coerceAtLeast(1)

                    plotPoints.forEachIndexed { idx, cap ->
                        val x = idx * stepX
                        val y = yFor(cap)
                        if (idx == 0) {
                            linePath.moveTo(x, y)
                            fillPath.moveTo(x, h)
                            fillPath.lineTo(x, y)
                        } else {
                            val prevX = (idx - 1) * stepX
                            val prevY = yFor(plotPoints[idx - 1])
                            val ctrlX = (prevX + x) / 2f
                            linePath.cubicTo(ctrlX, prevY, ctrlX, y, x, y)
                            fillPath.cubicTo(ctrlX, prevY, ctrlX, y, x, y)
                        }
                        if (idx == plotPoints.lastIndex) {
                            fillPath.lineTo(x, h)
                            fillPath.close()
                        }
                    }

                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                theme.secondaryAccent.copy(alpha = 0.28f),
                                Color.Transparent
                            )
                        )
                    )

                    drawPath(
                        path = linePath,
                        color = theme.secondaryAccent,
                        style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                    )

                    plotPoints.forEachIndexed { idx, cap ->
                        val x = idx * stepX
                        val y = yFor(cap)
                        drawCircle(
                            color = theme.secondaryAccent,
                            radius = 4.dp.toPx(),
                            center = Offset(x, y)
                        )
                    }
                }
            }
        }
    }
}
