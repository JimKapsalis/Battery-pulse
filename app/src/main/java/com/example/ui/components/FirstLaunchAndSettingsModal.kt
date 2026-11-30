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
 * Full-screen Initial Setup & Calibration Step Screen styled to match the Dashboard UI across the whole app:
 * - Step progress header (Step 1: Permissions • Step 2: Sensors • Step 3: Ready)
 * - Dashboard-style glowing circular calibration gauge (static & eco-efficient, 0 infinite animations)
 * - Dashboard-style RoundedCornerShape(20.dp) cards for Required Permissions (Background Monitor, Usage Access, Notifications)
 * - Dashboard-style 2x2 Hardware Telemetry & Sensor Grid at the bottom + pinned Continue button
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
    var targetCalibrationProgress by remember { mutableFloatStateOf(0.35f) }

    var hasNotifPerm by remember { mutableStateOf(SystemSettingsHelper.hasNotificationPermission(context)) }
    var hasBgPerm by remember { mutableStateOf(SystemSettingsHelper.isIgnoringBatteryOptimizations(context)) }
    var hasUsagePerm by remember { mutableStateOf(AppUsageManager.hasUsageStatsPermission(context)) }
    var hasPressedBgPerm by remember { mutableStateOf(SystemSettingsHelper.isIgnoringBatteryOptimizations(context)) }
    var hasPressedUsagePerm by remember { mutableStateOf(AppUsageManager.hasUsageStatsPermission(context)) }
    var showBgRequiredError by remember { mutableStateOf(false) }

    val refreshPermissionsState = {
        hasNotifPerm = SystemSettingsHelper.hasNotificationPermission(context)
        hasBgPerm = SystemSettingsHelper.isIgnoringBatteryOptimizations(context)
        hasUsagePerm = AppUsageManager.hasUsageStatsPermission(context)
        if (hasBgPerm) {
            hasPressedBgPerm = true
        }
        if (hasUsagePerm) {
            hasPressedUsagePerm = true
        }
        if ((hasBgPerm || hasPressedBgPerm) && (hasUsagePerm || hasPressedUsagePerm)) {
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
        refreshPermissionsState()
        delay(120L)
        targetCalibrationProgress = 0.72f
        delay(220L)
        targetCalibrationProgress = 1.0f
    }

    val animatedProgress by animateFloatAsState(
        targetValue = targetCalibrationProgress,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "calibration_sweep"
    )

    val bgReady = hasBgPerm || hasPressedBgPerm
    val usageReady = hasUsagePerm || hasPressedUsagePerm
    val canProceed = bgReady && usageReady
    val completedRequiredSteps = (if (bgReady) 1 else 0) + (if (usageReady) 1 else 0)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(theme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp)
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Dashboard-Style App Header + 3-Step Setup Progress Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BatteryGuruCrestLogo(size = 34.dp)
                    Column {
                        Text(
                            text = "Battery Pulse",
                            style = MaterialTheme.typography.titleMedium,
                            color = theme.textPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Setup & Hardware Calibration",
                            style = MaterialTheme.typography.labelSmall,
                            color = theme.primaryAccent
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (canProceed) theme.primaryAccent.copy(alpha = 0.16f)
                            else theme.warningAccent.copy(alpha = 0.16f)
                        )
                        .border(
                            1.dp,
                            if (canProceed) theme.primaryAccent.copy(alpha = 0.45f)
                            else theme.warningAccent.copy(alpha = 0.45f),
                            RoundedCornerShape(50)
                        )
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = if (canProceed) "Step 3/3 • Ready" else "Step ${completedRequiredSteps + 1} of 3",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (canProceed) theme.primaryAccent else theme.warningAccent,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Segmented 3-Step Pill Indicator (matching App Usage & Dashboard Segmented Bar)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(50))
                    .background(theme.surface)
                    .border(1.dp, theme.outline.copy(alpha = 0.45f), RoundedCornerShape(50))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val steps = listOf(
                    "1. Background" to bgReady,
                    "2. App Usage" to usageReady,
                    "3. Sensors" to true
                )
                steps.forEach { (label, done) ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(50))
                            .background(
                                if (done) theme.primaryAccent.copy(alpha = 0.20f)
                                else theme.surfaceElevated
                            )
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (done) "✓ $label" else label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (done) theme.primaryAccent else theme.textSecondary,
                            fontWeight = if (done) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }

            // 2. Dashboard-Style Circular Calibration Gauge + Status Summary Card
            Box(
                modifier = Modifier.size(164.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val cx = w / 2f
                    val cy = h / 2f
                    val stroke = 12.dp.toPx()
                    val r = (minOf(w, h) / 2f) - stroke * 1.4f
                    val arcTopLeft = Offset(cx - r, cy - r)
                    val arcSize = Size(r * 2f, r * 2f)

                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                theme.primaryAccent.copy(alpha = 0.06f),
                                theme.primaryAccent.copy(alpha = 0.16f),
                                Color.Transparent
                            ),
                            center = Offset(cx, cy),
                            radius = r + stroke * 1.6f
                        ),
                        radius = r + stroke * 1.6f,
                        center = Offset(cx, cy)
                    )

                    drawCircle(
                        color = theme.surface,
                        radius = r - stroke * 0.55f,
                        center = Offset(cx, cy)
                    )

                    drawCircle(
                        color = theme.outline.copy(alpha = 0.32f),
                        radius = r,
                        center = Offset(cx, cy),
                        style = Stroke(width = stroke)
                    )

                    val sweep = (animatedProgress * 360f).coerceIn(10f, 360f)
                    drawArc(
                        color = theme.primaryAccent.copy(alpha = 0.25f),
                        startAngle = -90f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = stroke * 1.75f, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = theme.primaryAccent,
                        startAngle = -90f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${(animatedProgress * 100).roundToInt()}%",
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontSize = 32.sp,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = theme.primaryAccent
                    )
                    Text(
                        text = if (canProceed) "Calibrated" else "Calibrating…",
                        style = MaterialTheme.typography.bodySmall,
                        color = theme.textSecondary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Dashboard-style "Calibration & Sensor Status" Card
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = theme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, theme.outline.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = if (canProceed) theme.primaryAccent else theme.warningAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (canProceed) "All Required Setup Steps Completed" else "Complete Required Setup Steps",
                            style = MaterialTheme.typography.titleSmall,
                            color = theme.textPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "$completedRequiredSteps of 2 Required Permissions Ready",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (canProceed) theme.primaryAccent else theme.warningAccent,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "Hardware sensors connected on ${snapshot.androidReleaseLabel} • ${snapshot.socPercent}% (${snapshot.voltageMv} mV)",
                        style = MaterialTheme.typography.bodySmall,
                        color = theme.textSecondary
                    )
                }
            }

            // 3. Required & Optional Permission Step Cards (Dashboard UI Card Style)
            if (!hasNotifPerm || !hasBgPerm || !hasUsagePerm) {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = theme.surface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, theme.outline.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Setup Permissions",
                                style = MaterialTheme.typography.titleSmall,
                                color = theme.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Tap each step to enable",
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.primaryAccent
                            )
                        }

                        if (!hasBgPerm) {
                            SetupPermissionActionRow(
                                icon = Icons.Filled.SettingsApplications,
                                title = "Step 1: Background Monitor (Required)",
                                subtitle = if (hasPressedBgPerm) {
                                    "Opened in Settings — ready to continue"
                                } else {
                                    "Allow unrestricted background battery & deep sleep tracking"
                                },
                                isReady = hasPressedBgPerm,
                                accentColor = if (showBgRequiredError && !hasPressedBgPerm) {
                                    theme.dangerAccent
                                } else if (hasPressedBgPerm) {
                                    theme.primaryAccent
                                } else {
                                    theme.secondaryAccent
                                },
                                buttonTag = "onboarding_bg_settings_btn",
                                onClick = {
                                    hasPressedBgPerm = true
                                    if (hasUsagePerm || hasPressedUsagePerm) {
                                        showBgRequiredError = false
                                    }
                                    onOpenBackgroundSystemSettings()
                                }
                            )
                        }

                        if (!hasUsagePerm) {
                            SetupPermissionActionRow(
                                icon = Icons.Filled.Bolt,
                                title = "Step 2: App Usage Access (Required)",
                                subtitle = if (hasPressedUsagePerm) {
                                    "Opened in Settings — ready to continue"
                                } else {
                                    "Required for accurate screen time & per-app battery drain"
                                },
                                isReady = hasPressedUsagePerm,
                                accentColor = if (showBgRequiredError && !hasPressedUsagePerm) {
                                    theme.dangerAccent
                                } else if (hasPressedUsagePerm) {
                                    theme.primaryAccent
                                } else {
                                    theme.warningAccent
                                },
                                buttonTag = "onboarding_usage_settings_btn",
                                onClick = {
                                    hasPressedUsagePerm = true
                                    if (hasBgPerm || hasPressedBgPerm) {
                                        showBgRequiredError = false
                                    }
                                    AppUsageManager.openUsageAccessSettings(context)
                                }
                            )
                        }

                        if (!hasNotifPerm) {
                            SetupPermissionActionRow(
                                icon = Icons.Filled.NotificationsActive,
                                title = "Optional: Status Bar Telemetry",
                                subtitle = "Show live mA, Voltage & Temp in your status bar",
                                isReady = false,
                                accentColor = theme.primaryAccent,
                                buttonTag = "onboarding_notif_settings_btn",
                                onClick = {
                                    onRequestNotificationRuntimePermission()
                                    onOpenNotificationSystemSettings()
                                }
                            )
                        }
                    }
                }
            }

            // 4. Dashboard-Style 2x2 Hardware Sensor Grid (matching DashboardScreen 2x2 grid)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Detected Hardware Sensors",
                        style = MaterialTheme.typography.titleSmall,
                        color = theme.textPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = snapshot.technology,
                        style = MaterialTheme.typography.labelSmall,
                        color = theme.primaryAccent,
                        fontWeight = FontWeight.Bold
                    )
                }

                val sign = if (snapshot.currentNowMa >= 0) "+" else ""
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ComponentSensorRow(
                        icon = Icons.Filled.Memory,
                        label = "Capacity",
                        value = "$designCapacityMah mAh",
                        subValue = snapshot.technology,
                        modifier = Modifier.weight(1f)
                    )
                    ComponentSensorRow(
                        icon = Icons.Filled.Bolt,
                        label = "Voltage & Power",
                        value = String.format(Locale.US, "%.2f V", snapshot.voltageMv / 1000f),
                        subValue = String.format(Locale.US, "%.2f W", snapshot.powerWatts),
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ComponentSensorRow(
                        icon = Icons.Filled.Speed,
                        label = "Live Current",
                        value = "$sign${snapshot.currentNowMa} mA",
                        subValue = snapshot.pluggedLabel,
                        modifier = Modifier.weight(1f)
                    )
                    ComponentSensorRow(
                        icon = Icons.Filled.Thermostat,
                        label = "Temperature",
                        value = String.format(Locale.US, "%.1f°C", snapshot.temperatureC),
                        subValue = snapshot.thermalStressZone.label,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (showBgRequiredError && !canProceed) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(theme.dangerAccent.copy(alpha = 0.16f))
                    .border(1.dp, theme.dangerAccent, RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag("bg_perm_required_warning")
            ) {
                Text(
                    text = "Please enable Step 1 (Background Monitor) and Step 2 (App Usage Access) before continuing!",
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
                containerColor = if (canProceed) theme.primaryAccent else theme.surface,
                contentColor = if (canProceed) Color(0xFF001F0E) else theme.textPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .border(
                    width = if (canProceed) 0.dp else 1.dp,
                    color = if (showBgRequiredError) theme.dangerAccent else theme.outline.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(16.dp)
                )
                .testTag("finish_onboarding_calculating_btn"),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text(
                text = if (canProceed) {
                    "Continue to Dashboard"
                } else if (showBgRequiredError) {
                    "Enable Step 1 & Step 2 Permissions First"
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
    isReady: Boolean,
    accentColor: Color,
    buttonTag: String,
    onClick: () -> Unit
) {
    val theme = LocalAppVisualTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(theme.surfaceElevated)
            .border(1.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag(buttonTag),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accentColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isReady) Icons.Filled.CheckCircle else icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = theme.textPrimary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = theme.textSecondary
                )
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(accentColor.copy(alpha = 0.18f))
                .border(1.dp, accentColor.copy(alpha = 0.55f), RoundedCornerShape(50))
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(
                text = if (isReady) "Ready ✓" else "Enable ›",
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
    value: String,
    subValue: String,
    modifier: Modifier = Modifier
) {
    val theme = LocalAppVisualTheme.current
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = theme.surface),
        modifier = modifier
            .border(1.dp, theme.outline.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = theme.primaryAccent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = theme.textPrimary,
                    fontWeight = FontWeight.Bold
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMedium,
                    color = theme.textPrimary,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = subValue,
                    style = MaterialTheme.typography.labelSmall,
                    color = theme.primaryAccent,
                    fontWeight = FontWeight.Bold
                )
            }
        }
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
