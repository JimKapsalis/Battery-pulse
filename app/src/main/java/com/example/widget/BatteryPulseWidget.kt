package com.example.widget

import android.content.Context
import android.content.Intent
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
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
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
import java.util.Locale

class BatteryPulseWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val reader = HardwareBatteryReader(context)
        val snap = reader.readSnapshot()

        val primaryGreen = Color(0xFF00E676)
        val secondaryCyan = Color(0xFF00E5FF)
        val warningAmber = Color(0xFFFFB300)
        val dangerCoral = Color(0xFFFF5252)
        val bgDark = Color(0xFF090E0C)
        val surfaceDark = Color(0xFF131D18)
        val surfaceBorder = Color(0xFF1F3028)
        val textPrimary = Color(0xFFE8F5E9)
        val textSecondary = Color(0xFF8BA698)

        val thermalColor = when (snap.thermalStressZone) {
            ThermalZone.COOL, ThermalZone.OPTIMAL -> primaryGreen
            ThermalZone.ELEVATED -> warningAmber
            ThermalZone.CRITICAL -> dangerCoral
        }

        val currentSign = if (snap.currentNowMa >= 0) "+" else ""

        provideContent {
            GlanceTheme {
                Box(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .background(ColorProvider(bgDark))
                        .cornerRadius(22.dp)
                        .padding(12.dp)
                        .clickable(actionStartActivity<com.aistudio.batteryguru.vltpwx.MainActivity>())
                ) {
                    Column(
                        modifier = GlanceModifier.fillMaxSize(),
                        verticalAlignment = Alignment.Top,
                        horizontalAlignment = Alignment.Start
                    ) {
                        // 1. Header Row: Branding & Charging Status Pill
                        Row(
                            modifier = GlanceModifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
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
                                            if (snap.isCharging) primaryGreen.copy(alpha = 0.22f)
                                            else surfaceDark
                                        )
                                    )
                                    .cornerRadius(8.dp)
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = if (snap.isCharging) "CHARGING" else "DISCHARGING",
                                    style = TextStyle(
                                        color = ColorProvider(
                                            if (snap.isCharging) primaryGreen else textSecondary
                                        ),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                        }

                        Spacer(modifier = GlanceModifier.height(6.dp))

                        // 2. Battery Percentage & Real-Time Flow Row
                        Row(
                            modifier = GlanceModifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${snap.socPercent}%",
                                style = TextStyle(
                                    color = ColorProvider(textPrimary),
                                    fontSize = 32.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            )

                            Spacer(modifier = GlanceModifier.width(8.dp))

                            Column {
                                Text(
                                    text = "$currentSign${snap.currentNowMa} mA",
                                    style = TextStyle(
                                        color = ColorProvider(
                                            if (snap.isCharging) primaryGreen else secondaryCyan
                                        ),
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

                        Spacer(modifier = GlanceModifier.defaultWeight())

                        // 3. Thermal Status Strip & Refresh Action
                        Row(
                            modifier = GlanceModifier
                                .fillMaxWidth()
                                .background(ColorProvider(surfaceDark))
                                .cornerRadius(10.dp)
                                .padding(horizontal = 8.dp, vertical = 6.dp),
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
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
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
