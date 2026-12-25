package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.local.ChargeSessionEntity
import com.example.data.local.ThermalSampleEntity
import com.example.data.repository.BatteryHealthCalculationState
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalAppVisualTheme
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Neon Eco Battery brand crest logo using the custom neon battery & leaf icon.
 */
@Composable
fun BatteryGuruCrestLogo(
    modifier: Modifier = Modifier,
    size: Dp = 38.dp,
    isAnimated: Boolean = true
) {
    Image(
        painter = painterResource(id = R.drawable.neon_eco_battery_logo),
        contentDescription = "Battery Pulse Logo",
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.24f))
    )
}

/**
 * Liquid-Glass Precision Battery Hub Gauge:
 * - Outer precision 48-tick calibrated bezel
 * - Translucent smoked-glass inner instrument disc with dual-sine fluid wave fill
 * - Foreground-only charging micro-particles & rolling odometer SoC counter (0.0% idle drain)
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
    modifier: Modifier = Modifier,
    diameter: Dp = 216.dp,
    showInnerFlowPill: Boolean = diameter >= 190.dp
) {
    val theme = LocalAppVisualTheme.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isRobolectric = remember { isRobolectricEnvironment() }

    val animatedSoc by animateFloatAsState(
        targetValue = socPercent.coerceIn(0, 100).toFloat(),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "soc_sweep"
    )

    var wavePhase by remember { mutableFloatStateOf(0.8f) }
    var particleTime by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(lifecycleOwner, isCharging, isRobolectric) {
        if (isRobolectric) return@LaunchedEffect
        val speedStep = if (isCharging) 0.14f else 0.065f
        while (true) {
            if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                wavePhase = (wavePhase + speedStep) % (2f * PI.toFloat())
                if (isCharging) {
                    particleTime = (particleTime + 0.024f) % 1000f
                }
            }
            delay(33L) // ~30fps liquid wave while active, 0% when paused/stopped
        }
    }

    val ringColor = when {
        temperatureC >= 42f -> theme.dangerAccent
        socPercent <= 15 && !isCharging -> theme.warningAccent
        else -> theme.primaryAccent
    }
    val secondaryRingColor = if (isCharging) theme.secondaryAccent else ringColor
    val scale = (diameter.value / 216f).coerceIn(0.55f, 1.25f)
    val percentFontSp = (36f * scale).sp
    val statusFontSp = (10f * scale).coerceAtLeast(8.5f).sp
    val pillFontSp = (10f * scale).coerceAtLeast(9f).sp

    Box(
        modifier = modifier.size(diameter),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 10f || h <= 10f) return@Canvas
            val cx = w / 2f
            val cy = h / 2f
            val strokeWidth = (10.5.dp * scale).toPx()
            val outerTickRadius = (minOf(w, h) / 2f) - (2.5.dp * scale).toPx()
            val majorTickLen = (5.dp * scale).toPx()
            val minorTickLen = (2.6.dp * scale).toPx()
            val radius = outerTickRadius - majorTickLen - (4.5.dp * scale).toPx() - (strokeWidth * 0.55f)
            val arcTopLeft = Offset(cx - radius, cy - radius)
            val arcSize = Size(radius * 2f, radius * 2f)
            val innerDiscRadius = (radius - strokeWidth * 0.68f).coerceAtLeast(4f)

            // Ambient radial halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ringColor.copy(alpha = 0.04f),
                        ringColor.copy(alpha = 0.16f),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = outerTickRadius
                ),
                radius = outerTickRadius,
                center = Offset(cx, cy)
            )

            // Precision 48-tick calibrated dial bezel
            val totalTicks = 48
            val activeTicks = ((animatedSoc / 100f) * totalTicks).roundToInt()
            for (i in 0 until totalTicks) {
                val angleRad = ((i * (360f / totalTicks)) - 90f) * (PI / 180.0)
                val isMajor = i % 12 == 0
                val tickLen = if (isMajor) majorTickLen else minorTickLen
                val startR = outerTickRadius - tickLen
                val sx = cx + (cos(angleRad) * startR).toFloat()
                val sy = cy + (sin(angleRad) * startR).toFloat()
                val ex = cx + (cos(angleRad) * outerTickRadius).toFloat()
                val ey = cy + (sin(angleRad) * outerTickRadius).toFloat()
                val isActiveTick = i <= activeTicks && animatedSoc > 0f
                drawLine(
                    color = if (isActiveTick) {
                        ringColor.copy(alpha = if (isMajor) 0.95f else 0.58f)
                    } else {
                        theme.outline.copy(alpha = if (isMajor) 0.65f else 0.30f)
                    },
                    start = Offset(sx, sy),
                    end = Offset(ex, ey),
                    strokeWidth = if (isMajor) (1.8.dp * scale).toPx() else (1.1.dp * scale).toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Inner translucent smoked-glass instrument disc
            drawCircle(
                color = theme.surface.copy(alpha = if (theme.isDark) 0.62f else 0.78f),
                radius = innerDiscRadius,
                center = Offset(cx, cy)
            )

            // Dual-Sine Liquid Battery Level Wave + Charging Electron Bubbles
            val discClipPath = Path().apply {
                addOval(
                    Rect(
                        left = cx - innerDiscRadius,
                        top = cy - innerDiscRadius,
                        right = cx + innerDiscRadius,
                        bottom = cy + innerDiscRadius
                    )
                )
            }
            val fillFrac = (animatedSoc / 100f).coerceIn(0.03f, 0.98f)
            val discTop = cy - innerDiscRadius
            val discBottom = cy + innerDiscRadius
            val surfaceY = discBottom - (fillFrac * innerDiscRadius * 2f)
            val flowStrength = ((abs(currentMa) / 2500f).coerceIn(0.25f, 1.0f))
            val waveAmp = (4.5.dp * scale).toPx() * (if (isCharging) 1.25f else 0.7f) * flowStrength

            clipPath(discClipPath) {
                // Back secondary translucent wave
                val backWave = Path().apply {
                    moveTo(cx - innerDiscRadius, discBottom)
                    val steps = 28
                    for (s in 0..steps) {
                        val t = s.toFloat() / steps
                        val x = (cx - innerDiscRadius) + (t * innerDiscRadius * 2f)
                        val y = surfaceY + sin((t * 2.2f * PI.toFloat()) + wavePhase + 1.9f) * (waveAmp * 0.85f)
                        lineTo(x, y)
                    }
                    lineTo(cx + innerDiscRadius, discBottom)
                    close()
                }
                drawPath(
                    path = backWave,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            secondaryRingColor.copy(alpha = 0.16f),
                            ringColor.copy(alpha = 0.08f)
                        ),
                        startY = surfaceY,
                        endY = discBottom
                    )
                )

                // Front primary liquid wave
                val frontWave = Path().apply {
                    moveTo(cx - innerDiscRadius, discBottom)
                    val steps = 28
                    for (s in 0..steps) {
                        val t = s.toFloat() / steps
                        val x = (cx - innerDiscRadius) + (t * innerDiscRadius * 2f)
                        val y = surfaceY + sin((t * 2.6f * PI.toFloat()) - wavePhase) * waveAmp
                        lineTo(x, y)
                    }
                    lineTo(cx + innerDiscRadius, discBottom)
                    close()
                }
                drawPath(
                    path = frontWave,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            ringColor.copy(alpha = 0.30f),
                            ringColor.copy(alpha = 0.14f)
                        ),
                        startY = surfaceY,
                        endY = discBottom
                    )
                )

                // Electron rising energy micro-particles while actively charging in foreground
                if (isCharging && !isRobolectric) {
                    val particleOffsets = listOf(0.18f, 0.34f, 0.50f, 0.67f, 0.82f)
                    particleOffsets.forEachIndexed { idx, xRatio ->
                        val progress = ((particleTime * (0.65f + idx * 0.11f) + idx * 0.23f) % 1f)
                        val px = (cx - innerDiscRadius * 0.72f) +
                            (xRatio * innerDiscRadius * 1.44f) +
                            sin(progress * 6f + idx) * (3.dp * scale).toPx()
                        val py = discBottom - (progress * (discBottom - surfaceY).coerceAtLeast(16f))
                        if (py >= surfaceY + 4f) {
                            drawCircle(
                                color = Color.White.copy(alpha = (1f - progress) * 0.42f),
                                radius = (2.1.dp * scale).toPx(),
                                center = Offset(px, py)
                            )
                        }
                    }
                }
            }

            // Crisp specular rim on inner glass disc + upper-left liquid glass crescent highlight
            drawCircle(
                color = Color.White.copy(alpha = if (theme.isDark) 0.14f else 0.65f),
                radius = innerDiscRadius,
                center = Offset(cx, cy),
                style = Stroke(width = 1.2.dp.toPx())
            )
            drawArc(
                color = Color.White.copy(alpha = if (theme.isDark) 0.22f else 0.72f),
                startAngle = -148f,
                sweepAngle = 72f,
                useCenter = false,
                topLeft = Offset(cx - innerDiscRadius * 0.90f, cy - innerDiscRadius * 0.90f),
                size = Size(innerDiscRadius * 1.80f, innerDiscRadius * 1.80f),
                style = Stroke(width = (1.8.dp * scale).toPx(), cap = StrokeCap.Round)
            )
            // Subtle concentric orbital glass ring inside the track
            drawCircle(
                color = ringColor.copy(alpha = 0.14f),
                radius = radius - strokeWidth * 0.88f,
                center = Offset(cx, cy),
                style = Stroke(width = 0.9.dp.toPx())
            )

            // 360° Recessed glass track ring
            drawCircle(
                color = theme.outline.copy(alpha = if (theme.isDark) 0.28f else 0.34f),
                radius = radius,
                center = Offset(cx, cy),
                style = Stroke(width = strokeWidth)
            )
            drawCircle(
                color = Color.White.copy(alpha = if (theme.isDark) 0.06f else 0.38f),
                radius = radius + strokeWidth * 0.5f,
                center = Offset(cx, cy),
                style = Stroke(width = 0.8.dp.toPx())
            )

            val sweepAngle = (animatedSoc / 100f) * 360f
            if (sweepAngle > 0.5f) {
                // Soft outer neon bloom arc
                drawArc(
                    color = ringColor.copy(alpha = 0.24f),
                    startAngle = -90f,
                    sweepAngle = sweepAngle,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth * 1.65f, cap = StrokeCap.Round)
                )

                // Core high-brightness progress arc
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(ringColor, secondaryRingColor, ringColor),
                        center = Offset(cx, cy)
                    ),
                    startAngle = -90f,
                    sweepAngle = sweepAngle,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )

                // Specular highlight gloss running inside the active arc
                drawArc(
                    color = Color.White.copy(alpha = 0.24f),
                    startAngle = -90f,
                    sweepAngle = sweepAngle,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth * 0.26f, cap = StrokeCap.Round)
                )

                // Glowing endpoint glass orb
                val tipRad = (sweepAngle - 90f) * (PI / 180.0)
                val tipX = cx + (cos(tipRad) * radius).toFloat()
                val tipY = cy + (sin(tipRad) * radius).toFloat()
                drawCircle(
                    color = ringColor.copy(alpha = 0.38f),
                    radius = strokeWidth * 0.92f,
                    center = Offset(tipX, tipY)
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.92f),
                    radius = strokeWidth * 0.30f,
                    center = Offset(tipX, tipY)
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = (24.dp * scale))
        ) {
            RollingTelemetryText(
                text = "$socPercent%",
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = percentFontSp,
                    lineHeight = (percentFontSp.value * 1.08f).sp,
                    fontWeight = FontWeight.ExtraBold
                ),
                fontFamily = JetBrainsMonoFontFamily,
                color = ringColor,
                maxLines = 1,
                softWrap = false
            )

            Spacer(modifier = Modifier.height((2.dp * scale)))

            Text(
                text = if (isCharging) {
                    if (socPercent >= 100) "FULL" else "CHARGING"
                } else {
                    statusLabel.uppercase(Locale.US)
                },
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = statusFontSp,
                    lineHeight = (statusFontSp.value * 1.2f).sp
                ),
                fontFamily = JetBrainsMonoFontFamily,
                color = theme.textSecondary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false
            )

            if (showInnerFlowPill) {
                Spacer(modifier = Modifier.height((6.dp * scale)))

                val sign = if (currentMa >= 0) "+" else ""
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(theme.surfaceElevated.copy(alpha = 0.72f))
                        .border(1.dp, ringColor.copy(alpha = 0.40f), CircleShape)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    RollingTelemetryText(
                        text = "$sign${currentMa}mA · ${String.format(Locale.US, "%.1fW", powerWatts)}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = pillFontSp,
                            lineHeight = (pillFontSp.value * 1.2f).sp
                        ),
                        fontFamily = JetBrainsMonoFontFamily,
                        color = theme.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

/**
 * Precision Health & Capacity Dial with calibrated tick bezel.
 */
@Composable
fun HealthCalibrationDial(
    healthState: BatteryHealthCalculationState,
    modifier: Modifier = Modifier
) {
    val theme = LocalAppVisualTheme.current

    Box(
        modifier = modifier.size(148.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val cy = h / 2f
            val stroke = 9.dp.toPx()
            val outerR = (minOf(w, h) / 2f) - 2.5.dp.toPx()
            val r = outerR - 5.dp.toPx() - 4.dp.toPx() - (stroke * 0.55f)

            val ratio = when (healthState) {
                is BatteryHealthCalculationState.Calculating ->
                    (healthState.activeSessionDeltaSoc.toFloat() /
                        healthState.minRequiredDeltaSoc.coerceAtLeast(1)).coerceIn(0.18f, 1f)
                is BatteryHealthCalculationState.Calibrated ->
                    (healthState.healthPercent.coerceIn(0f, 100f) / 100f)
            }
            val arcColor = when (healthState) {
                is BatteryHealthCalculationState.Calculating -> theme.secondaryAccent
                is BatteryHealthCalculationState.Calibrated -> when {
                    healthState.healthPercent >= 85f -> theme.primaryAccent
                    healthState.healthPercent >= 75f -> theme.secondaryAccent
                    else -> theme.warningAccent
                }
            }

            // Ambient halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        arcColor.copy(alpha = 0.03f),
                        arcColor.copy(alpha = 0.15f),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = outerR
                ),
                radius = outerR,
                center = Offset(cx, cy)
            )

            // Outer 36 precision ticks
            val ticks = 36
            val litTicks = (ratio * ticks).roundToInt()
            for (i in 0 until ticks) {
                val angleRad = ((i * (360f / ticks)) - 90f) * (PI / 180.0)
                val len = if (i % 9 == 0) 4.5.dp.toPx() else 2.2.dp.toPx()
                val sx = cx + (cos(angleRad) * (outerR - len)).toFloat()
                val sy = cy + (sin(angleRad) * (outerR - len)).toFloat()
                val ex = cx + (cos(angleRad) * outerR).toFloat()
                val ey = cy + (sin(angleRad) * outerR).toFloat()
                drawLine(
                    color = if (i <= litTicks) arcColor.copy(alpha = 0.72f) else theme.outline.copy(alpha = 0.28f),
                    start = Offset(sx, sy),
                    end = Offset(ex, ey),
                    strokeWidth = 1.3.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Inner frosted glass instrument disc with radial sheen
            val innerDiscR = (r - stroke * 0.65f).coerceAtLeast(4f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        theme.surfaceElevated.copy(alpha = if (theme.isDark) 0.88f else 0.96f),
                        theme.background.copy(alpha = if (theme.isDark) 0.78f else 0.88f)
                    ),
                    center = Offset(cx - innerDiscR * 0.22f, cy - innerDiscR * 0.28f),
                    radius = innerDiscR * 1.35f
                ),
                radius = innerDiscR,
                center = Offset(cx, cy)
            )
            drawCircle(
                color = Color.White.copy(alpha = if (theme.isDark) 0.14f else 0.68f),
                radius = innerDiscR,
                center = Offset(cx, cy),
                style = Stroke(width = 1.dp.toPx())
            )
            drawArc(
                color = Color.White.copy(alpha = if (theme.isDark) 0.24f else 0.75f),
                startAngle = -148f,
                sweepAngle = 70f,
                useCenter = false,
                topLeft = Offset(cx - innerDiscR * 0.88f, cy - innerDiscR * 0.88f),
                size = Size(innerDiscR * 1.76f, innerDiscR * 1.76f),
                style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
            )

            // Recessed track + faint concentric glass rim
            drawCircle(
                color = theme.outline.copy(alpha = 0.28f),
                radius = r,
                center = Offset(cx, cy),
                style = Stroke(width = stroke)
            )
            drawCircle(
                color = Color.White.copy(alpha = if (theme.isDark) 0.06f else 0.35f),
                radius = r + stroke * 0.5f,
                center = Offset(cx, cy),
                style = Stroke(width = 0.8.dp.toPx())
            )

            val sweep = ratio * 360f
            drawArc(
                color = arcColor.copy(alpha = 0.25f),
                startAngle = -90f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = Offset(cx - r, cy - r),
                size = Size(r * 2, r * 2),
                style = Stroke(width = stroke * 1.65f, cap = StrokeCap.Round)
            )
            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(arcColor, theme.secondaryAccent, arcColor),
                    center = Offset(cx, cy)
                ),
                startAngle = -90f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = Offset(cx - r, cy - r),
                size = Size(r * 2, r * 2),
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            drawArc(
                color = Color.White.copy(alpha = 0.25f),
                startAngle = -90f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = Offset(cx - r, cy - r),
                size = Size(r * 2, r * 2),
                style = Stroke(width = stroke * 0.25f, cap = StrokeCap.Round)
            )

            val tipRad = (sweep - 90f) * (PI / 180.0)
            val tipX = cx + (cos(tipRad) * r).toFloat()
            val tipY = cy + (sin(tipRad) * r).toFloat()
            drawCircle(
                color = arcColor.copy(alpha = 0.40f),
                radius = stroke * 0.88f,
                center = Offset(tipX, tipY)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.92f),
                radius = stroke * 0.28f,
                center = Offset(tipX, tipY)
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 20.dp)
        ) {
            when (healthState) {
                is BatteryHealthCalculationState.Calculating -> {
                    Text(
                        text = "Good",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = theme.textPrimary,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = "CALIBRATING",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        fontFamily = JetBrainsMonoFontFamily,
                        color = theme.secondaryAccent,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                is BatteryHealthCalculationState.Calibrated -> {
                    val shortWord = when {
                        healthState.healthPercent >= 85f -> "Optimal"
                        healthState.healthPercent >= 75f -> "Fair"
                        else -> "Aged"
                    }
                    Text(
                        text = String.format(Locale.US, "%.0f%%", healthState.healthPercent),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = 26.sp,
                            lineHeight = 30.sp
                        ),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        color = theme.primaryAccent,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = shortWord.uppercase(Locale.US),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                        fontFamily = JetBrainsMonoFontFamily,
                        color = theme.textSecondary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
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
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        theme.surfaceElevated.copy(alpha = if (theme.isDark) 0.64f else 0.86f),
                        theme.surface.copy(alpha = if (theme.isDark) 0.48f else 0.68f)
                    )
                )
            )
            .border(
                1.dp,
                Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (theme.isDark) 0.22f else 0.85f),
                        theme.outline.copy(alpha = 0.35f),
                        Color.White.copy(alpha = 0.05f)
                    )
                ),
                RoundedCornerShape(18.dp)
            )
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
                        lineAccent.copy(alpha = 0.32f),
                        theme.secondaryAccent.copy(alpha = 0.08f),
                        Color.Transparent
                    )
                )
            )

            // Outer luminous halo stroke
            drawPath(
                path = linePath,
                color = lineAccent.copy(alpha = 0.24f),
                style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
            )

            drawPath(
                path = linePath,
                brush = Brush.horizontalGradient(
                    colors = listOf(theme.secondaryAccent, lineAccent)
                ),
                style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
            )

            val lastY = yForTemp(points.last())
            drawCircle(
                color = lineAccent.copy(alpha = 0.28f),
                radius = 9.dp.toPx(),
                center = Offset(w, lastY)
            )
            drawCircle(
                color = lineAccent,
                radius = 4.6.dp.toPx(),
                center = Offset(w, lastY)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.92f),
                radius = 2.dp.toPx(),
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
                fontFamily = JetBrainsMonoFontFamily,
                color = theme.textSecondary
            )
            Text(
                text = "ALERT: ${thresholdTempC.roundToInt()}°C",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = JetBrainsMonoFontFamily,
                color = theme.dangerAccent
            )
        }
    }
}

/**
 * Calibration Over Time Spline Area Chart.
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
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        theme.surfaceElevated.copy(alpha = if (theme.isDark) 0.62f else 0.85f),
                        theme.surface.copy(alpha = if (theme.isDark) 0.45f else 0.66f)
                    )
                )
            )
            .border(
                1.dp,
                Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (theme.isDark) 0.22f else 0.85f),
                        theme.outline.copy(alpha = 0.35f),
                        Color.White.copy(alpha = 0.05f)
                    )
                ),
                RoundedCornerShape(18.dp)
            )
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
                StatusPillBadge(
                    text = if (points.isNotEmpty()) {
                        "${points.last().roundToInt()} mAh"
                    } else {
                        "Design: $designCapacityMah mAh"
                    },
                    color = theme.secondaryAccent
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (points.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GlassShimmerPill(
                            label = "Calibrating Capacity…",
                            accentColor = theme.secondaryAccent
                        )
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
                                theme.secondaryAccent.copy(alpha = 0.34f),
                                theme.primaryAccent.copy(alpha = 0.08f),
                                Color.Transparent
                            )
                        )
                    )

                    drawPath(
                        path = linePath,
                        color = theme.secondaryAccent.copy(alpha = 0.24f),
                        style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
                    )

                    drawPath(
                        path = linePath,
                        brush = Brush.horizontalGradient(
                            colors = listOf(theme.primaryAccent, theme.secondaryAccent)
                        ),
                        style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                    )

                    plotPoints.forEachIndexed { idx, cap ->
                        val x = idx * stepX
                        val y = yFor(cap)
                        val isLatest = idx == plotPoints.lastIndex
                        if (isLatest) {
                            drawCircle(
                                color = theme.secondaryAccent.copy(alpha = 0.30f),
                                radius = 8.5.dp.toPx(),
                                center = Offset(x, y)
                            )
                        }
                        drawCircle(
                            color = theme.secondaryAccent,
                            radius = if (isLatest) 4.8.dp.toPx() else 3.8.dp.toPx(),
                            center = Offset(x, y)
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = 0.92f),
                            radius = if (isLatest) 2.1.dp.toPx() else 1.5.dp.toPx(),
                            center = Offset(x, y)
                        )
                    }
                }
            }
        }
    }
}
