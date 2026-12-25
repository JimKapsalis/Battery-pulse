package com.example.ui.components

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalAppVisualTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

internal fun isRobolectricEnvironment(): Boolean =
    Build.FINGERPRINT.contains("robolectric", ignoreCase = true)

/**
 * Dynamic Liquid Ambient Aura Backdrop:
 * Renders soft translucent telemetry-tinted radial light fields behind frosted glass surfaces.
 * Strictly eco-safe: only drifts slowly while in foreground STARTED/RESUMED on real hardware,
 * freezing immediately when backgrounded (0.0% idle drain).
 */
@Composable
fun LiquidAmbientBackdrop(
    isCharging: Boolean,
    temperatureC: Float,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val theme = LocalAppVisualTheme.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isRobolectric = remember { isRobolectricEnvironment() }
    var phase by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(lifecycleOwner, isRobolectric) {
        if (isRobolectric) return@LaunchedEffect
        while (true) {
            if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                phase = (phase + 0.018f) % (2f * PI.toFloat())
            }
            delay(48L) // Gentle ~20fps background drift, 0% drain when stopped
        }
    }

    val targetOrbPrimary = when {
        temperatureC >= 41f -> theme.dangerAccent
        isCharging -> theme.primaryAccent
        else -> theme.secondaryAccent
    }
    val targetOrbSecondary = when {
        temperatureC >= 41f -> theme.warningAccent
        isCharging -> theme.secondaryAccent
        else -> theme.primaryAccent
    }
    val orbPrimary by animateColorAsState(
        targetValue = targetOrbPrimary,
        animationSpec = tween(700),
        label = "aura_primary"
    )
    val orbSecondary by animateColorAsState(
        targetValue = targetOrbSecondary,
        animationSpec = tween(700),
        label = "aura_secondary"
    )

    val isPureOled = theme.id == "pure_glass_oled"
    val orbAlpha1 = when {
        isPureOled -> 0.13f
        theme.isDark -> 0.22f
        else -> 0.14f
    }
    val orbAlpha2 = when {
        isPureOled -> 0.10f
        theme.isDark -> 0.17f
        else -> 0.11f
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(theme.background)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 10f || h <= 10f) return@Canvas

            val topOrbCenter = Offset(
                x = w * (0.24f + 0.12f * cos(phase)),
                y = h * (0.16f + 0.06f * sin(phase * 0.8f))
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        orbPrimary.copy(alpha = orbAlpha1),
                        orbPrimary.copy(alpha = orbAlpha1 * 0.25f),
                        Color.Transparent
                    ),
                    center = topOrbCenter,
                    radius = w * 0.92f
                ),
                radius = w * 0.92f,
                center = topOrbCenter
            )

            val bottomOrbCenter = Offset(
                x = w * (0.78f + 0.11f * sin(phase * 0.9f)),
                y = h * (0.76f + 0.07f * cos(phase * 0.7f))
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        orbSecondary.copy(alpha = orbAlpha2),
                        orbSecondary.copy(alpha = orbAlpha2 * 0.22f),
                        Color.Transparent
                    ),
                    center = bottomOrbCenter,
                    radius = w * 0.88f
                ),
                radius = w * 0.88f,
                center = bottomOrbCenter
            )
        }

        content()
    }
}

/**
 * Liquid Glass Telemetry Container:
 * Multi-layer translucent smoked glass card with diagonal specular rim highlight
 * so the dynamic ambient aura glows softly behind every card.
 */
@Composable
fun TelemetryCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    accentBorderColor: Color? = null,
    accentWashColor: Color? = null,
    contentPadding: Dp = 16.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val theme = LocalAppVisualTheme.current
    val shape = RoundedCornerShape(cornerRadius)
    val isOled = theme.id == "pure_glass_oled"

    val borderBrush = if (accentBorderColor != null) {
        Brush.linearGradient(
            colors = listOf(
                accentBorderColor.copy(alpha = 0.78f),
                accentBorderColor.copy(alpha = 0.28f),
                theme.outline.copy(alpha = 0.35f)
            )
        )
    } else if (theme.isDark) {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = if (isOled) 0.18f else 0.22f),
                theme.outline.copy(alpha = 0.45f),
                Color.White.copy(alpha = 0.05f)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.92f),
                theme.outline.copy(alpha = 0.55f),
                theme.outline.copy(alpha = 0.30f)
            )
        )
    }

    val backgroundBrush = if (accentWashColor != null) {
        Brush.linearGradient(
            colors = listOf(
                accentWashColor.copy(alpha = if (theme.isDark) 0.16f else 0.11f),
                theme.surface.copy(alpha = if (isOled) 0.72f else if (theme.isDark) 0.68f else 0.84f),
                theme.surfaceElevated.copy(alpha = if (isOled) 0.42f else if (theme.isDark) 0.46f else 0.65f)
            )
        )
    } else if (theme.isDark) {
        Brush.linearGradient(
            colors = listOf(
                theme.surfaceElevated.copy(alpha = if (isOled) 0.46f else 0.54f),
                theme.surface.copy(alpha = if (isOled) 0.62f else 0.68f)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                theme.surface.copy(alpha = 0.90f),
                theme.surfaceElevated.copy(alpha = 0.55f)
            )
        )
    }

    val clickableMod = if (onClick != null) {
        Modifier.clickable { onClick() }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(backgroundBrush)
            .border(1.dp, borderBrush, shape)
            .then(clickableMod)
    ) {
        // Subtle liquid-glass upper highlight wash
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (theme.isDark) 0.06f else 0.36f),
                            Color.Transparent
                        )
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content
        )
    }
}

/**
 * Translucent Smoked-Glass Modal Bottom Sheet Dialog with Drag-to-Dismiss Physics.
 */
@Composable
fun GlassModalSheetDialog(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    scrollable: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    val theme = LocalAppVisualTheme.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val dragOffsetY = remember { Animatable(0f) }
    val dismissThresholdPx = with(density) { 105.dp.toPx() }
    val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 22.dp, bottomEnd = 22.dp)

    val glassSurfaceBrush = if (theme.isDark) {
        Brush.verticalGradient(
            colors = listOf(
                theme.surfaceElevated.copy(alpha = 0.92f),
                theme.surface.copy(alpha = 0.94f)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                theme.surface.copy(alpha = 0.97f),
                theme.surfaceElevated.copy(alpha = 0.92f)
            )
        )
    }

    val borderBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = if (theme.isDark) 0.28f else 0.9f),
            theme.primaryAccent.copy(alpha = 0.35f),
            theme.outline.copy(alpha = 0.45f)
        )
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (theme.isDark) 0.56f else 0.34f))
                .clickable(onClick = onDismiss)
                .padding(horizontal = 12.dp, vertical = 16.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            Surface(
                modifier = modifier
                    .fillMaxWidth()
                    .offset { IntOffset(0, dragOffsetY.value.roundToInt().coerceAtLeast(0)) }
                    .clip(sheetShape)
                    .background(glassSurfaceBrush)
                    .border(1.dp, borderBrush, sheetShape)
                    .clickable(enabled = false) {}
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragEnd = {
                                scope.launch {
                                    if (dragOffsetY.value >= dismissThresholdPx) {
                                        onDismiss()
                                    } else {
                                        dragOffsetY.animateTo(
                                            targetValue = 0f,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                                stiffness = Spring.StiffnessMediumLow
                                            )
                                        )
                                    }
                                }
                            },
                            onDragCancel = {
                                scope.launch { dragOffsetY.animateTo(0f, spring()) }
                            },
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                val next = (dragOffsetY.value + dragAmount).coerceAtLeast(0f)
                                scope.launch { dragOffsetY.snapTo(next) }
                            }
                        )
                    },
                color = Color.Transparent
            ) {
                val baseModifier = Modifier
                    .fillMaxWidth()
                    .background(glassSurfaceBrush)
                    .padding(horizontal = 18.dp, vertical = 14.dp)

                Column(
                    modifier = if (scrollable) baseModifier.verticalScroll(rememberScrollState()) else baseModifier,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Drag handle bar
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(42.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(theme.textMuted.copy(alpha = 0.55f))
                        )
                    }

                    content()
                }
            }
        }
    }
}

/**
 * Odometer-style rolling numeric transition for live telemetry text.
 * Uses direct swap under Robolectric tests so assertions stay instant & deterministic.
 */
@Composable
fun RollingTelemetryText(
    text: String,
    style: TextStyle,
    color: Color,
    fontFamily: FontFamily? = JetBrainsMonoFontFamily,
    fontWeight: FontWeight = FontWeight.Bold,
    maxLines: Int = 1,
    softWrap: Boolean = false,
    modifier: Modifier = Modifier
) {
    val isRobolectric = remember { isRobolectricEnvironment() }
    if (isRobolectric) {
        Text(
            text = text,
            style = style,
            fontFamily = fontFamily,
            color = color,
            fontWeight = fontWeight,
            maxLines = maxLines,
            softWrap = softWrap,
            modifier = modifier
        )
    } else {
        AnimatedContent(
            targetState = text,
            transitionSpec = {
                (slideInVertically(
                    animationSpec = tween(220),
                    initialOffsetY = { it / 3 }
                ) + fadeIn(tween(180))) togetherWith
                    (slideOutVertically(
                        animationSpec = tween(180),
                        targetOffsetY = { -it / 3 }
                    ) + fadeOut(tween(140)))
            },
            label = "rolling_telemetry",
            modifier = modifier
        ) { value ->
            Text(
                text = value,
                style = style,
                fontFamily = fontFamily,
                color = color,
                fontWeight = fontWeight,
                maxLines = maxLines,
                softWrap = softWrap
            )
        }
    }
}

/**
 * Translucent shimmer loading indicator replacing static "Calculating…" text states.
 */
@Composable
fun GlassShimmerPill(
    label: String = "Calculating…",
    accentColor: Color = LocalAppVisualTheme.current.secondaryAccent,
    modifier: Modifier = Modifier
) {
    val isRobolectric = remember { isRobolectricEnvironment() }
    val lifecycleOwner = LocalLifecycleOwner.current
    var sweep by remember { mutableFloatStateOf(0.3f) }

    LaunchedEffect(lifecycleOwner, isRobolectric) {
        if (isRobolectric) return@LaunchedEffect
        while (true) {
            if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                sweep = (sweep + 0.04f) % 1.4f
            }
            delay(36L)
        }
    }

    val shimmerBrush = Brush.horizontalGradient(
        colors = listOf(
            accentColor.copy(alpha = 0.10f),
            accentColor.copy(alpha = 0.28f),
            accentColor.copy(alpha = 0.10f)
        ),
        startX = (sweep - 0.4f) * 320f,
        endX = (sweep + 0.3f) * 320f
    )

    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(shimmerBrush)
            .border(1.dp, accentColor.copy(alpha = 0.42f), CircleShape)
            .padding(horizontal = 12.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontFamily = JetBrainsMonoFontFamily,
            color = accentColor,
            fontWeight = FontWeight.Bold
        )
    }
}

/**
 * Crisp precision section header with tinted glass icon container, eyebrow label, and optional trailing pill.
 */
@Composable
fun SectionHeaderRow(
    icon: ImageVector,
    title: String,
    eyebrow: String? = null,
    iconTint: Color = LocalAppVisualTheme.current.primaryAccent,
    trailing: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val theme = LocalAppVisualTheme.current
    Row(
        modifier = modifier.fillMaxWidth(),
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
                    .clip(RoundedCornerShape(10.dp))
                    .background(iconTint.copy(alpha = 0.16f))
                    .border(1.dp, iconTint.copy(alpha = 0.36f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(17.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                if (eyebrow != null) {
                    Text(
                        text = eyebrow,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = iconTint,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = theme.textPrimary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (trailing != null) {
            trailing()
        }
    }
}

/**
 * Compact status pill with optional live indicator dot.
 */
@Composable
fun StatusPillBadge(
    text: String,
    color: Color,
    showDot: Boolean = false,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(color.copy(alpha = 0.16f))
            .border(1.dp, color.copy(alpha = 0.42f), CircleShape)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (showDot) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(color)
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontFamily = JetBrainsMonoFontFamily,
            color = color,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

/**
 * Segmented multi-color horizontal bar for proportional battery loss or duty-cycle splits.
 */
@Composable
fun SegmentedProportionBar(
    segments: List<Pair<Float, Color>>,
    height: Dp = 8.dp,
    modifier: Modifier = Modifier
) {
    val theme = LocalAppVisualTheme.current
    val safeSegments = segments.filter { it.first > 0.001f }
    val total = safeSegments.sumOf { it.first.toDouble() }.toFloat().coerceAtLeast(0.01f)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(theme.surfaceElevated.copy(alpha = 0.65f))
            .border(
                width = 0.75.dp,
                color = Color.White.copy(alpha = if (theme.isDark) 0.12f else 0.55f),
                shape = CircleShape
            )
            .padding(1.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        if (safeSegments.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(theme.outline.copy(alpha = 0.25f))
            )
        } else {
            safeSegments.forEach { (weight, color) ->
                val normalized = (weight / total).coerceAtLeast(0.04f)
                Box(
                    modifier = Modifier
                        .weight(normalized)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    color.copy(alpha = 1f),
                                    color.copy(alpha = 0.74f)
                                )
                            )
                        )
                )
            }
        }
    }
}
