package com.example.widget

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.example.R
import com.example.data.telemetry.HardwareBatteryReader
import com.example.data.telemetry.ThermalZone
import com.example.ui.theme.AppVisualTheme
import java.util.Locale

class BatteryPulseWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val reader = HardwareBatteryReader(context)
        val snap = reader.readSnapshot()
        val prefs = context.getSharedPreferences("battery_pulse_fast_boot_prefs", Context.MODE_PRIVATE)
        val theme = AppVisualTheme.fromId(prefs.getString("selected_theme_id", "volt_emerald") ?: "volt_emerald")
        val chargeLimitPct = prefs.getInt("charge_limit_percent", 85).coerceIn(60, 100)

        val primaryAccent = theme.primaryAccent
        val secondaryAccent = theme.secondaryAccent
        val warningAmber = theme.warningAccent
        val dangerCoral = theme.dangerAccent

        // Theme-synced Translucent Glass Widget Palette
        val glassBackdrop = theme.background.copy(alpha = if (theme.isDark) 0.88f else 0.94f)
        val glassSurface = theme.surfaceElevated.copy(alpha = if (theme.isDark) 0.62f else 0.82f)
        val glassRim = if (theme.isDark) Color(0x38FFFFFF) else theme.outline.copy(alpha = 0.72f)
        val textPrimary = theme.textPrimary
        val textSecondary = theme.textSecondary

        val thermalColor = when (snap.thermalStressZone) {
            ThermalZone.COOL, ThermalZone.OPTIMAL -> primaryAccent
            ThermalZone.ELEVATED -> warningAmber
            ThermalZone.CRITICAL -> dangerCoral
        }
        val stateAccent = when {
            snap.temperatureC >= 41f -> dangerCoral
            snap.isCharging -> primaryAccent
            else -> secondaryAccent
        }

        val currentSign = if (snap.currentNowMa >= 0) "+" else ""
        val statusBadgeText = when {
            snap.isCharging && snap.socPercent >= chargeLimitPct -> "LIMIT $chargeLimitPct%"
            snap.isCharging -> "CHARGING • $chargeLimitPct%"
            else -> "DISCHARGING"
        }

        provideContent {
            GlanceTheme {
                Box(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .background(ColorProvider(glassRim))
                        .cornerRadius(24.dp)
                        .padding(1.dp)
                        .clickable(actionStartActivity<com.example.MainActivity>())
                ) {
                    Box(
                        modifier = GlanceModifier
                            .fillMaxSize()
                            .background(ColorProvider(glassBackdrop))
                            .cornerRadius(23.dp)
                            .padding(12.dp)
                    ) {
                        Column(
                            modifier = GlanceModifier.fillMaxSize(),
                            verticalAlignment = Alignment.Top,
                            horizontalAlignment = Alignment.Start
                        ) {
                            // 1. Header Row: Neon Eco Battery Icon + Brand + Status Glass Pill
                            Row(
                                modifier = GlanceModifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Image(
                                    provider = ImageProvider(R.drawable.neon_eco_battery_logo),
                                    contentDescription = "Battery Pulse",
                                    modifier = GlanceModifier
                                        .size(20.dp)
                                        .cornerRadius(6.dp)
                                )

                                Spacer(modifier = GlanceModifier.width(6.dp))

                                Text(
                                    text = "BATTERY PULSE",
                                    style = TextStyle(
                                        color = ColorProvider(textSecondary),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                )

                                Spacer(modifier = GlanceModifier.defaultWeight())

                                Box(
                                    modifier = GlanceModifier
                                        .background(
                                            ColorProvider(
                                                if (snap.isCharging) primaryAccent.copy(alpha = 0.24f)
                                                else glassSurface
                                            )
                                        )
                                        .cornerRadius(9.dp)
                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = statusBadgeText,
                                        style = TextStyle(
                                            color = ColorProvider(
                                                if (snap.isCharging) primaryAccent else textSecondary
                                            ),
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                }
                            }

                            Spacer(modifier = GlanceModifier.height(6.dp))

                            // 2. Live SoC % & Real-Time Current / Power Flow Row
                            Row(
                                modifier = GlanceModifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${snap.socPercent}%",
                                    style = TextStyle(
                                        color = ColorProvider(textPrimary),
                                        fontSize = 31.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                )

                                Spacer(modifier = GlanceModifier.width(10.dp))

                                Column {
                                    Text(
                                        text = "$currentSign${snap.currentNowMa} mA",
                                        style = TextStyle(
                                            color = ColorProvider(stateAccent),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                    Text(
                                        text = String.format(Locale.US, "%.2f W • %d mV", snap.powerWatts, snap.voltageMv),
                                        style = TextStyle(
                                            color = ColorProvider(textSecondary),
                                            fontSize = 11.sp
                                        )
                                    )
                                }
                            }

                            Spacer(modifier = GlanceModifier.height(6.dp))

                            // 3. Glass Liquid SoC Fill Progress Bar (10 Glance segments)
                            val litWidgetSegments = ((snap.socPercent.coerceIn(0, 100) + 5) / 10).coerceIn(1, 10)
                            Row(
                                modifier = GlanceModifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                            ) {
                                for (seg in 1..10) {
                                    Box(
                                        modifier = GlanceModifier
                                            .defaultWeight()
                                            .fillMaxHeight()
                                            .background(
                                                ColorProvider(
                                                    if (seg <= litWidgetSegments) stateAccent else glassSurface
                                                )
                                            )
                                            .cornerRadius(3.dp)
                                    ) {}
                                    if (seg < 10) {
                                        Spacer(modifier = GlanceModifier.width(2.dp))
                                    }
                                }
                            }

                            Spacer(modifier = GlanceModifier.defaultWeight())

                            // 4. Translucent Thermal Glass Strip & Refresh Action
                            Row(
                                modifier = GlanceModifier
                                    .fillMaxWidth()
                                    .background(ColorProvider(glassSurface))
                                    .cornerRadius(11.dp)
                                    .padding(horizontal = 9.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "TEMP: ",
                                    style = TextStyle(
                                        color = ColorProvider(textSecondary),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                )

                                Text(
                                    text = String.format(Locale.US, "%.1f°C", snap.temperatureC),
                                    style = TextStyle(
                                        color = ColorProvider(thermalColor),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                )

                                Text(
                                    text = " • ${snap.thermalStressZone.label}",
                                    style = TextStyle(
                                        color = ColorProvider(thermalColor),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                )

                                Spacer(modifier = GlanceModifier.defaultWeight())

                                Box(
                                    modifier = GlanceModifier
                                        .clickable(actionRunCallback<RefreshWidgetActionCallback>())
                                        .padding(horizontal = 5.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "⟳",
                                        style = TextStyle(
                                            color = ColorProvider(textPrimary),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

class RefreshWidgetActionCallback : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        BatteryPulseWidget().update(context, glanceId)
    }
}

class BatteryPulseWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = BatteryPulseWidget()
}
