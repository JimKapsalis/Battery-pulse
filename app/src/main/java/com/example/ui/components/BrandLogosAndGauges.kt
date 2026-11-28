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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.ChargeSessionEntity
import com.example.data.local.ThermalSampleEntity
import com.example.data.repository.BatteryHealthCalculationState
import com.example.ui.theme.JetBrainsMonoFontFamily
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

        // Subtle ambient glow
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

        // Hexagon Path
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

        // Clean Lightning bolt in center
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
 * Centerpiece Refined Liquid Battery Gauge.
 * Clean, modern circular gauge with smooth liquid wave and crisp telemetry.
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
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "soc_sweep"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "liquid_wave_anim")
    val wavePhaseRad by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(if (isCharging) 2400 else 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "liquid_wave_phase"
    )

    val accentColor = when {
        temperatureC >= 41f -> theme.dangerAccent
        isCharging -> theme.primaryAccent
        socPercent <= 20 -> theme.warningAccent
        else -> theme.secondaryAccent
    }

    Box(
        modifier = modifier.size(240.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 10f || h <= 10f) return@Canvas
            val cx = w / 2f
            val cy = h / 2f
            val strokeWidth = 10.dp.toPx()
            val radius = (minOf(w, h) / 2f) - strokeWidth * 1.1f

            // Inner Liquid Circle Fill with gentle sloshing wave
            val liquidRadius = radius - strokeWidth * 0.6f
            val liquidClipPath = Path().apply {
                addOval(
                    Rect(
                        left = cx - liquidRadius,
                        top = cy - liquidRadius,
                        right = cx + liquidRadius,
                        bottom = cy + liquidRadius
                    )
                )
            }

            clipPath(liquidClipPath) {
                // Subtle dark backdrop inside the gauge
                drawCircle(
                    color = theme.surfaceElevated.copy(alpha = 0.55f),
                    radius = liquidRadius,
                    center = Offset(cx, cy)
                )

                val reservoirBottom = cy + liquidRadius
                val reservoirHeight = liquidRadius * 2f
                val fillFraction = (animatedSoc / 100f).coerceIn(0.04f, 0.96f)
                val baseWaterY = reservoirBottom - (reservoirHeight * fillFraction)
                val waveAmplitude = if (isCharging) 5.dp.toPx() else 3.dp.toPx()

                val wavePath = Path().apply {
                    val leftX = cx - liquidRadius
                    val rightX = cx + liquidRadius
                    moveTo(leftX, reservoirBottom)
                    var x = leftX
                    val step = 8f
                    while (x <= rightX) {
                        val normX = (x - leftX) / reservoirHeight
                        val y = baseWaterY + sin(normX * 2.0f * PI.toFloat() + wavePhaseRad) * waveAmplitude
                        lineTo(x, y)
                        x += step
                    }
                    lineTo(rightX, reservoirBottom)
                    close()
                }

                drawPath(
                    path = wavePath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.22f),
                            accentColor.copy(alpha = 0.08f),
                            Color.Transparent
                        ),
                        startY = baseWaterY - waveAmplitude,
                        endY = reservoirBottom
                    )
                )
            }

            // Track background arc (260° sweep, from 140° to 400°)
            val startAngle = 140f
            val totalSweep = 260f
            val arcTopLeft = Offset(cx - radius, cy - radius)
            val arcSize = Size(radius * 2f, radius * 2f)

            drawArc(
                color = theme.outline.copy(alpha = 0.35f),
                startAngle = startAngle,
                sweepAngle = totalSweep,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )

            // Active Progress Arc
            val activeSweep = (animatedSoc / 100f) * totalSweep
            if (activeSweep > 0.5f) {
                drawArc(
                    brush = Brush.horizontalGradient(
                        colors = listOf(theme.secondaryAccent, accentColor),
                        startX = arcTopLeft.x,
                        endX = arcTopLeft.x + arcSize.width
                    ),
                    startAngle = startAngle,
                    sweepAngle = activeSweep,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }
        }

        // Clean Center Typography
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Battery Level Display
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = "$socPercent",
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 52.sp,
                        lineHeight = 54.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = theme.textPrimary
                )
                Text(
                    text = "%",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = accentColor,
                    modifier = Modifier.padding(bottom = 6.dp, start = 2.dp)
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            // Clean Status Subtitle
            Text(
                text = if (isCharging) {
                    if (powerWatts > 0f) "Charging • ${String.format(Locale.US, "%.1fW", powerWatts)}" else "Charging"
                } else {
                    statusLabel
                },
                style = MaterialTheme.typography.labelMedium,
                color = if (isCharging) accentColor else theme.textSecondary
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Pill with mA and °C
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(theme.surfaceElevated.copy(alpha = 0.85f))
                    .border(1.dp, theme.outline.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                val sign = if (currentMa >= 0) "+" else ""
                Text(
                    text = "$sign$currentMa mA",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isCharging) accentColor else theme.textPrimary,
                    fontFamily = JetBrainsMonoFontFamily
                )
                Text(
                    text = "•",
                    style = MaterialTheme.typography.labelSmall,
                    color = theme.textMuted
                )
                Text(
                    text = String.format(Locale.US, "%.1f°C", temperatureC),
                    style = MaterialTheme.typography.labelSmall,
                    color = when {
                        temperatureC >= 40f -> theme.dangerAccent
                        temperatureC >= 35f -> theme.warningAccent
                        else -> theme.textSecondary
                    },
                    fontFamily = JetBrainsMonoFontFamily
                )
            }
        }
    }
}

/**
 * Health & Capacity Dial: Clean circular readout showing "Calculating…" or Calibrated Health %.
 */
@Composable
fun HealthCalibrationDial(
    healthState: BatteryHealthCalculationState,
    modifier: Modifier = Modifier
) {
    val theme = LocalAppVisualTheme.current

    Box(
        modifier = modifier.size(190.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val cy = h / 2f
            val stroke = 12.dp.toPx()
            val r = (minOf(w, h) / 2f) - stroke

            drawCircle(
                color = theme.outline.copy(alpha = 0.35f),
                radius = r,
                center = Offset(cx, cy),
                style = Stroke(width = stroke)
            )

            when (healthState) {
                is BatteryHealthCalculationState.Calculating -> {
                    val progressRatio = (healthState.activeSessionDeltaSoc.toFloat() /
                        healthState.minRequiredDeltaSoc.coerceAtLeast(1)).coerceIn(0f, 1f)

                    if (progressRatio > 0f) {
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
                }
                is BatteryHealthCalculationState.Calibrated -> {
                    val sweep = (healthState.healthPercent.coerceIn(0f, 100f) / 100f) * 360f
                    val arcColor = when {
                        healthState.healthPercent >= 90f -> theme.primaryAccent
                        healthState.healthPercent >= 80f -> theme.secondaryAccent
                        else -> theme.warningAccent
                    }
                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = listOf(theme.secondaryAccent, arcColor, theme.primaryAccent, theme.secondaryAccent),
                            center = Offset(cx, cy)
                        ),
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
            modifier = Modifier.padding(16.dp)
        ) {
            when (healthState) {
                is BatteryHealthCalculationState.Calculating -> {
                    Text(
                        text = "HEALTH STATUS",
                        style = MaterialTheme.typography.labelSmall,
                        color = theme.secondaryAccent
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Calculating…",
                        style = MaterialTheme.typography.headlineMedium,
                        color = theme.primaryAccent,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    val deltaText = if (healthState.activeSessionDeltaSoc > 0) {
                        "Charge +${healthState.activeSessionDeltaSoc}% / ${healthState.minRequiredDeltaSoc}%"
                    } else {
                        "Need ≥15% charge session"
                    }
                    Text(
                        text = deltaText,
                        style = MaterialTheme.typography.labelSmall,
                        color = theme.textSecondary
                    )
                }
                is BatteryHealthCalculationState.Calibrated -> {
                    Text(
                        text = "BATTERY HEALTH",
                        style = MaterialTheme.typography.labelSmall,
                        color = theme.primaryAccent
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = String.format(Locale.US, "%.1f%%", healthState.healthPercent),
                        style = MaterialTheme.typography.displayMedium,
                        color = theme.textPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${healthState.estimatedCapacityMah} / ${healthState.designCapacityMah} mAh",
                        style = MaterialTheme.typography.labelMedium,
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
 * Clean Per-Charge Capacity Bar Chart.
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
            .height(150.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(theme.surfaceElevated)
            .border(1.dp, theme.outline.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
            .padding(14.dp)
    ) {
        if (valid.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Capacity History: Calculating…",
                    style = MaterialTheme.typography.titleSmall,
                    color = theme.primaryAccent,
                    fontFamily = JetBrainsMonoFontFamily
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Charges ≥15% ΔSoC will plot your capacity here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = theme.textSecondary
                )
            }
        } else {
            Canvas(modifier = Modifier.fillMaxSize().padding(top = 20.dp)) {
                val w = size.width
                val h = size.height
                val maxCap = maxOf(designCapacityMah * 1.05f, valid.maxOf { it.estimatedFullCapacityMah ?: 0f })
                val minCap = designCapacityMah * 0.55f
                val range = (maxCap - minCap).coerceAtLeast(500f)

                val designNorm = ((designCapacityMah - minCap) / range).coerceIn(0f, 1f)
                val designY = h - (designNorm * h)
                drawLine(
                    color = theme.secondaryAccent.copy(alpha = 0.6f),
                    start = Offset(0f, designY),
                    end = Offset(w, designY),
                    strokeWidth = 1.2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                )

                val slotWidth = w / valid.size.coerceAtLeast(1)
                val barWidth = (slotWidth * 0.5f).coerceAtMost(28.dp.toPx())

                valid.forEachIndexed { index, session ->
                    val cap = session.estimatedFullCapacityMah ?: designCapacityMah.toFloat()
                    val norm = ((cap - minCap) / range).coerceIn(0.1f, 1f)
                    val barH = norm * h
                    val left = index * slotWidth + (slotWidth - barWidth) / 2f
                    val top = h - barH

                    val healthPct = (cap / designCapacityMah.toFloat()) * 100f
                    val barColor = if (healthPct >= 85f) theme.primaryAccent else theme.warningAccent

                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(left, top),
                        size = Size(barWidth, barH),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().align(Alignment.TopStart),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "ESTIMATED CAPACITY (mAh)",
                    style = MaterialTheme.typography.labelSmall,
                    color = theme.textSecondary
                )
                Text(
                    text = "DESIGN: $designCapacityMah mAh",
                    style = MaterialTheme.typography.labelSmall,
                    color = theme.secondaryAccent
                )
            }
        }
    }
}
