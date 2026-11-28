package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val LocalAppVisualTheme = staticCompositionLocalOf { AppVisualTheme.VOLT_EMERALD }

val BatteryGuruShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(34.dp)
)

@Composable
fun MyApplicationTheme(
    visualTheme: AppVisualTheme = AppVisualTheme.VOLT_EMERALD,
    content: @Composable () -> Unit,
) {
    val springSpec = spring<Color>(stiffness = Spring.StiffnessLow)
    val bg by animateColorAsState(visualTheme.background, springSpec, label = "bg")
    val surface by animateColorAsState(visualTheme.surface, springSpec, label = "surface")
    val surfaceElevated by animateColorAsState(visualTheme.surfaceElevated, springSpec, label = "elev")
    val primary by animateColorAsState(visualTheme.primaryAccent, springSpec, label = "prim")
    val secondary by animateColorAsState(visualTheme.secondaryAccent, springSpec, label = "sec")
    val outline by animateColorAsState(visualTheme.outline, springSpec, label = "outline")
    val textPri by animateColorAsState(visualTheme.textPrimary, springSpec, label = "txt1")
    val textSec by animateColorAsState(visualTheme.textSecondary, springSpec, label = "txt2")

    val colorScheme = if (visualTheme.isDark) {
        darkColorScheme(
            primary = primary,
            onPrimary = Color(0xFF001F0E),
            primaryContainer = surfaceElevated,
            onPrimaryContainer = primary,
            secondary = secondary,
            onSecondary = Color(0xFF001E2F),
            secondaryContainer = surfaceElevated,
            onSecondaryContainer = secondary,
            tertiary = visualTheme.warningAccent,
            error = visualTheme.dangerAccent,
            background = bg,
            onBackground = textPri,
            surface = surface,
            onSurface = textPri,
            surfaceVariant = surfaceElevated,
            onSurfaceVariant = textSec,
            outline = outline
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = Color.White,
            primaryContainer = surfaceElevated,
            onPrimaryContainer = primary,
            secondary = secondary,
            onSecondary = Color.White,
            secondaryContainer = surfaceElevated,
            onSecondaryContainer = secondary,
            tertiary = visualTheme.warningAccent,
            error = visualTheme.dangerAccent,
            background = bg,
            onBackground = textPri,
            surface = surface,
            onSurface = textPri,
            surfaceVariant = surfaceElevated,
            onSurfaceVariant = textSec,
            outline = outline
        )
    }

    CompositionLocalProvider(LocalAppVisualTheme provides visualTheme) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = BatteryGuruShapes,
            content = content
        )
    }
}
