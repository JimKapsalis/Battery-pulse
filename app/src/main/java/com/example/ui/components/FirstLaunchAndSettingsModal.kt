package com.example.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.SettingsApplications
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import com.example.data.telemetry.LiveBatterySnapshot
import com.example.data.usage.AppUsageManager
import com.example.ui.theme.AppVisualTheme
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalAppVisualTheme
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

object SystemSettingsHelper {

    fun hasNotificationPermission(context: Context): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) return false
            }
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        } catch (_: Throwable) {
            false
        }
    }

    fun openNotificationSettings(context: Context) {
        try {
            val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            } else {
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", context.packageName, null)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(intent)
        } catch (_: Throwable) {
            openAppDetailsSettings(context)
        }
    }

    @SuppressLint("BatteryLife")
    fun openBackgroundBatterySettings(context: Context) {
        try {
            val directIntent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(directIntent)
        } catch (_: Throwable) {
            try {
                val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            } catch (_: Throwable) {
                openAppDetailsSettings(context)
            }
        }
    }

    fun openAppDetailsSettings(context: Context) {
        try {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Throwable) {
        }
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        return try {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            pm?.isIgnoringBatteryOptimizations(context.packageName) ?: false
        } catch (_: Throwable) {
            false
        }
    }
}

/**
 * Full-screen First Setup screen:
 * - Upper section prominently displays "Calibrating…" with a live liquid calibration ring.
 * - Middle section displays any ungranted permissions (Notifications, Background, App Usage) and
 *   automatically hides each item the instant it is granted.
 * - Lower section ("down you put the compoments") lists all detected hardware battery components
 *   and provides a pinned Continue button at the bottom.
 */
@Composable
fun FirstLaunchCalibrationWizard(
    snapshot: LiveBatterySnapshot,
    designCapacityMah: Int,
    onRequestNotificationRuntimePermission: () -> Unit,
    onOpenNotificationSystemSettings: () -> Unit,
    onOpenBackgroundSystemSettings: () -> Unit,
    onCompleteInitialCalibration: (performBaselineCalibration: Boolean) -> Unit
) {
    val theme = LocalAppVisualTheme.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var targetCalibrationProgress by remember { mutableFloatStateOf(0.25f) }

    var hasNotifPerm by remember { mutableStateOf(SystemSettingsHelper.hasNotificationPermission(context)) }
    var hasBgPerm by remember { mutableStateOf(SystemSettingsHelper.isIgnoringBatteryOptimizations(context)) }
    var hasUsagePerm by remember { mutableStateOf(AppUsageManager.hasUsageStatsPermission(context)) }
    var hasPressedBgPerm by remember { mutableStateOf(SystemSettingsHelper.isIgnoringBatteryOptimizations(context)) }
    var showBgRequiredError by remember { mutableStateOf(false) }

    val refreshPermissionsState = {
        hasNotifPerm = SystemSettingsHelper.hasNotificationPermission(context)
        hasBgPerm = SystemSettingsHelper.isIgnoringBatteryOptimizations(context)
        hasUsagePerm = AppUsageManager.hasUsageStatsPermission(context)
        if (hasBgPerm) {
            hasPressedBgPerm = true
            showBgRequiredError = false
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshPermissionsState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(Unit) {
        delay(100L)
        targetCalibrationProgress = 0.65f
        delay(250L)
        targetCalibrationProgress = 1.0f
        while (true) {
            refreshPermissionsState()
            delay(800L)
        }
    }

    val animatedProgress by animateFloatAsState(
        targetValue = targetCalibrationProgress,
        animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
        label = "calibration_sweep"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "calibrating_wave")
    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(theme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 12.dp)
            .testTag("first_launch_calibration_modal"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // TOP HERO SECTION: Prominent "Calibrating…" display
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BatteryGuruCrestLogo(size = 24.dp)
                    Text(
                        text = "BATTERY PULSE • INITIAL CALIBRATION",
                        style = MaterialTheme.typography.labelSmall,
                        color = theme.secondaryAccent,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Liquid Calibrating Core Ring
                Box(
                    modifier = Modifier.size(128.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height
                        val cx = w / 2f
                        val cy = h / 2f
                        val stroke = 8.dp.toPx()
                        val r = (minOf(w, h) / 2f) - stroke

                        val innerR = r - stroke * 0.65f
                        val clipOval = Path().apply {
                            addOval(Rect(cx - innerR, cy - innerR, cx + innerR, cy + innerR))
                        }
                        clipPath(clipOval) {
                            drawCircle(
                                color = theme.surfaceElevated,
                                radius = innerR,
                                center = Offset(cx, cy)
                            )
                            val bottomY = cy + innerR
                            val totalH = innerR * 2f
                            val waterY = bottomY - (totalH * (animatedProgress * 0.78f).coerceIn(0.15f, 0.85f))
                            val wavePath = Path().apply {
                                val leftX = cx - innerR
                                val rightX = cx + innerR
                                moveTo(leftX, bottomY)
                                var x = leftX
                                while (x <= rightX) {
                                    val norm = (x - leftX) / totalH
                                    val y = waterY + sin(norm * 2f * PI.toFloat() + wavePhase) * 4.dp.toPx()
                                    lineTo(x, y)
                                    x += 8f
                                }
                                lineTo(rightX, bottomY)
                                close()
                            }
                            drawPath(
                                path = wavePath,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        theme.primaryAccent.copy(alpha = 0.28f),
                                        theme.secondaryAccent.copy(alpha = 0.08f)
                                    ),
                                    startY = waterY,
                                    endY = bottomY
                                )
                            )
                        }

                        drawCircle(
                            color = theme.outline.copy(alpha = 0.35f),
                            radius = r,
                            center = Offset(cx, cy),
                            style = Stroke(width = stroke)
                        )

                        drawArc(
                            brush = Brush.sweepGradient(
                                colors = listOf(
                                    theme.secondaryAccent,
                                    theme.primaryAccent,
                                    theme.secondaryAccent
                                ),
                                center = Offset(cx, cy)
                            ),
                            startAngle = -90f,
                            sweepAngle = animatedProgress * 360f,
                            useCenter = false,
                            topLeft = Offset(cx - r, cy - r),
                            size = Size(r * 2f, r * 2f),
                            style = Stroke(width = stroke, cap = StrokeCap.Round)
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${(animatedProgress * 100).roundToInt()}%",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = theme.textPrimary,
                            fontFamily = JetBrainsMonoFontFamily
                        )
                        Text(
                            text = "Calibrating…",
                            style = MaterialTheme.typography.labelMedium,
                            color = theme.primaryAccent,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Calibrating…",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = theme.textPrimary,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "Reading battery sensors & hardware components (${snapshot.androidReleaseLabel})",
                    style = MaterialTheme.typography.bodySmall,
                    color = theme.textSecondary,
                    textAlign = TextAlign.Center
                )
            }

            // MIDDLE SECTION (filling the space between Calibrating and Battery Components):
            // Direct cards/buttons to open Android Settings for Notifications, Background & App Usage.
            // Each permission row automatically disappears once granted!
            if (!hasNotifPerm || !hasBgPerm || !hasUsagePerm) {
                Spacer(modifier = Modifier.height(10.dp))

                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = theme.surface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, theme.primaryAccent.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "PERMISSIONS & BACKGROUND SETUP",
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.primaryAccent,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "TAP TO ENABLE IN SETTINGS",
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.secondaryAccent,
                                fontFamily = JetBrainsMonoFontFamily
                            )
                        }

                        if (!hasBgPerm) {
                            SetupPermissionActionRow(
                                icon = Icons.Filled.SettingsApplications,
                                title = "Background Battery Monitor (Required)",
                                subtitle = if (hasPressedBgPerm) {
                                    "Background permission opened — ready to continue"
                                } else {
                                    "Required: tap here first to enable 24/7 background monitoring"
                                },
                                accentColor = if (showBgRequiredError && !hasPressedBgPerm) {
                                    theme.dangerAccent
                                } else {
                                    theme.secondaryAccent
                                },
                                buttonTag = "onboarding_bg_settings_btn",
                                onClick = {
                                    hasPressedBgPerm = true
                                    showBgRequiredError = false
                                    onOpenBackgroundSystemSettings()
                                }
                            )
                        }

                        if (!hasNotifPerm) {
                            SetupPermissionActionRow(
                                icon = Icons.Filled.NotificationsActive,
                                title = "Status Bar Notifications",
                                subtitle = "Show live mA, Voltage & Temp in status bar",
                                accentColor = theme.primaryAccent,
                                buttonTag = "onboarding_notif_settings_btn",
                                onClick = {
                                    onRequestNotificationRuntimePermission()
                                    onOpenNotificationSystemSettings()
                                }
                            )
                        }

                        if (!hasUsagePerm) {
                            SetupPermissionActionRow(
                                icon = Icons.Filled.Bolt,
                                title = "App Usage Drain Access",
                                subtitle = "See which apps are draining your phone battery",
                                accentColor = theme.warningAccent,
                                buttonTag = "onboarding_usage_settings_btn",
                                onClick = { AppUsageManager.openUsageAccessSettings(context) }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // LOWER SECTION: Detected Battery Components ("and down you put the compoments")
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = theme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, theme.outline.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "BATTERY COMPONENTS",
                            style = MaterialTheme.typography.labelSmall,
                            color = theme.primaryAccent,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "HARDWARE SENSORS",
                            style = MaterialTheme.typography.labelSmall,
                            color = theme.secondaryAccent,
                            fontFamily = JetBrainsMonoFontFamily
                        )
                    }

                    ComponentSensorRow(
                        icon = Icons.Filled.Memory,
                        label = "Chemistry & Design Capacity",
                        value = "${snapshot.technology} • $designCapacityMah mAh"
                    )

                    ComponentSensorRow(
                        icon = Icons.Filled.Bolt,
                        label = "Voltage & Power Bus",
                        value = "${snapshot.voltageMv} mV • ${String.format(Locale.US, "%.2f W", snapshot.powerWatts)} (${snapshot.pluggedLabel})"
                    )

                    val sign = if (snapshot.currentNowMa >= 0) "+" else ""
                    val counterMah = snapshot.chargeCounterMah?.roundToInt() ?: ((snapshot.socPercent * designCapacityMah) / 100)
                    ComponentSensorRow(
                        icon = Icons.Filled.Speed,
                        label = "Current & Coulomb Counter",
                        value = "$sign${snapshot.currentNowMa} mA • $counterMah mAh"
                    )

                    ComponentSensorRow(
                        icon = Icons.Filled.Thermostat,
                        label = "NTC Thermal Sensor",
                        value = "${String.format(Locale.US, "%.1f°C", snapshot.temperatureC)} • ${snapshot.thermalStressZone.label}"
                    )

                    ComponentSensorRow(
                        icon = Icons.Filled.HealthAndSafety,
                        label = "Battery Health & State",
                        value = "Calculating… • ${snapshot.socPercent}% (${snapshot.osHealthLabel})"
                    )

                    ComponentSensorRow(
                        icon = Icons.Filled.SettingsApplications,
                        label = "Android 16–17 Battery & Thermal HAL",
                        value = "${snapshot.androidReleaseLabel} • ${snapshot.chargingPolicyLabel} • ${snapshot.osThermalStatusLabel}"
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        val canProceed = (hasBgPerm || hasPressedBgPerm) && hasUsagePerm

        if (showBgRequiredError && !canProceed) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(theme.dangerAccent.copy(alpha = 0.16f))
                    .border(1.dp, theme.dangerAccent, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .testTag("bg_perm_required_warning")
            ) {
                Text(
                    text = "You must enable both Background Battery Monitor and App Usage Access permissions before continuing!",
                    style = MaterialTheme.typography.labelMedium,
                    color = theme.dangerAccent,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
        }

        // PINNED BOTTOM ACTION BAR: Continue to Dashboard (gated on Background and Usage Permissions)
        Button(
            onClick = {
                if (canProceed) {
                    onCompleteInitialCalibration(false)
                } else {
                    showBgRequiredError = true
                }
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = if (canProceed) theme.primaryAccent else theme.surfaceElevated,
                contentColor = if (canProceed) Color(0xFF001F0E) else theme.textPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = if (canProceed) 0.dp else 1.dp,
                    color = if (showBgRequiredError) theme.dangerAccent else theme.secondaryAccent.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(12.dp)
                )
                .testTag("finish_onboarding_calculating_btn"),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(
                text = if (canProceed) {
                    "Continue to Dashboard"
                } else if (showBgRequiredError) {
                    "Enable Background & Usage Permissions First"
                } else {
                    "Continue to Dashboard"
                },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun SetupPermissionActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accentColor: Color,
    buttonTag: String,
    onClick: () -> Unit
) {
    val theme = LocalAppVisualTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(theme.surfaceElevated)
            .border(1.dp, accentColor.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag(buttonTag),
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
                    .clip(RoundedCornerShape(8.dp))
                    .background(accentColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(17.dp)
                )
            }
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = theme.textPrimary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = theme.textSecondary
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(accentColor.copy(alpha = 0.2f))
                .border(1.dp, accentColor.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                .padding(horizontal = 10.dp, vertical = 5.dp)
        ) {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.labelSmall,
                color = accentColor,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun ComponentSensorRow(
    icon: ImageVector,
    label: String,
    value: String
) {
    val theme = LocalAppVisualTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(theme.surfaceElevated)
            .border(1.dp, theme.outline.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = theme.primaryAccent,
                modifier = Modifier.size(15.dp)
            )
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = theme.textSecondary
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.labelMedium,
                    color = theme.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = JetBrainsMonoFontFamily
                )
            }
        }
        Icon(
            imageVector = Icons.Filled.CheckCircle,
            contentDescription = "Detected",
            tint = theme.primaryAccent,
            modifier = Modifier.size(15.dp)
        )
    }
}

/**
 * Interactive Theme Selector Dialog.
 */
@Composable
fun ThemePickerDialog(
    currentTheme: AppVisualTheme,
    onSelectTheme: (AppVisualTheme) -> Unit,
    onDismiss: () -> Unit
) {
    val activeTheme = LocalAppVisualTheme.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = activeTheme.surface,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Palette,
                    contentDescription = null,
                    tint = activeTheme.primaryAccent
                )
                Text(
                    text = "Theme Appearance",
                    style = MaterialTheme.typography.titleLarge,
                    color = activeTheme.textPrimary,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AppVisualTheme.entries.forEach { candidate ->
                    val isSelected = candidate == currentTheme
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(candidate.surfaceElevated)
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) candidate.primaryAccent else candidate.outline.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(16.dp)
                            )
                            .clickable { onSelectTheme(candidate) }
                            .padding(14.dp)
                            .testTag("theme_option_${candidate.id}"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(candidate.primaryAccent)
                                        .border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape)
                                )
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(candidate.secondaryAccent)
                                        .border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape)
                                )
                            }
                            Column {
                                Text(
                                    text = candidate.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = candidate.textPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = candidate.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = candidate.textSecondary
                                )
                            }
                        }

                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = "Selected",
                                tint = candidate.primaryAccent
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", color = activeTheme.primaryAccent, fontWeight = FontWeight.Bold)
            }
        }
    )
}
