package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalAppVisualTheme

/**
 * Precision obsidian/glass telemetry surface container with subtle top directional highlight
 * and crisp hairline border. Keeps all screens visually unified and refined.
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
    val borderColor = accentBorderColor ?: theme.outline.copy(alpha = if (theme.isDark) 0.42f else 0.55f)

    val backgroundBrush = if (accentWashColor != null) {
        Brush.verticalGradient(
            colors = listOf(
                accentWashColor.copy(alpha = if (theme.isDark) 0.14f else 0.08f),
                theme.surface
            )
        )
    } else if (theme.isDark) {
        Brush.verticalGradient(
            colors = listOf(
                theme.surfaceElevated.copy(alpha = 0.52f),
                theme.surface
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                theme.surface,
                theme.surfaceElevated.copy(alpha = 0.25f)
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
            .border(1.dp, borderColor, shape)
            .then(clickableMod)
    ) {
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
 * Crisp precision section header with tinted icon container, eyebrow label, and optional trailing pill.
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
                    .background(iconTint.copy(alpha = 0.14f))
                    .border(1.dp, iconTint.copy(alpha = 0.28f), RoundedCornerShape(10.dp)),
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
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.38f), CircleShape)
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
            .background(theme.surfaceElevated),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        if (safeSegments.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .background(theme.outline.copy(alpha = 0.3f))
            )
        } else {
            safeSegments.forEach { (weight, color) ->
                val normalized = (weight / total).coerceAtLeast(0.04f)
                Box(
                    modifier = Modifier
                        .weight(normalized)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(color)
                )
            }
        }
    }
}
