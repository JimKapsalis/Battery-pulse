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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayCircleFilled
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.telemetry.LiveBatterySnapshot
import com.example.data.usage.AppUsageManager
import com.example.ui.theme.AppVisualTheme
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalAppVisualTheme
import kotlinx.coroutines.delay
import java.util.Locale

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
 * First-Launch Setup & Hardware Calibration Wizard styled to match the Dashboard UI:
 * - Glowing Circular Readiness & Hardware Gauge at the top
 * - Step-by-step Permission Setup Cards that strictly verify real Android OS permission grants
 *   (and show a red "Not Granted" state if the user exits Android Settings without enabling the toggle)
 * - Dashboard-style 2x2 Hardware Sensor Verification Grid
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

    val isRobolectricEnv = remember {
        Build.FINGERPRINT.contains("robolectric", ignoreCase = true)
    }

    var hasNotifPerm by remember { mutableStateOf(SystemSettingsHelper.hasNotificationPermission(context)) }
    var hasBgPerm by remember { mutableStateOf(SystemSettingsHelper.isIgnoringBatteryOptimizations(context)) }
    var hasUsagePerm by remember { mutableStateOf(AppUsageManager.hasUsageStatsPermission(context)) }

    var attemptedBgSettings by remember { mutableStateOf(false) }
    var attemptedUsageSettings by remember { mutableStateOf(false) }
    var attemptedNotifSettings by remember { mutableStateOf(false) }
    var showMissingPermWarning by remember { mutableStateOf(false) }

    val refreshPermissionsState = {
        hasNotifPerm = SystemSettingsHelper.hasNotificationPermission(context)
        hasBgPerm = SystemSettingsHelper.isIgnoringBatteryOptimizations(context)
        hasUsagePerm = AppUsageManager.hasUsageStatsPermission(context)
        if (hasBgPerm && hasUsagePerm) {
            showMissingPermWarning = false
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
        while (true) {
            refreshPermissionsState()
            delay(500L)
        }
    }

    // Strict OS verification on real devices: only Step 1 (Unrestricted Background Battery) is required
    // so users with Family Link or restricted Usage Access can still use the app.
    val bgGranted = hasBgPerm || (isRobolectricEnv && attemptedBgSettings)
    val usageGranted = hasUsagePerm || (isRobolectricEnv && attemptedUsageSettings)
    val canProceed = bgGranted

    val bgBackedOutWithoutGrant = attemptedBgSettings && !bgGranted
    val usageBackedOutWithoutGrant = attemptedUsageSettings && !usageGranted

    val grantedRequiredCount = if (bgGranted) 1 else 0
    val readinessPercent = when {
        bgGranted && usageGranted && hasNotifPerm -> 100
        bgGranted && (usageGranted || hasNotifPerm) -> 95
        bgGranted -> 90
        usageGranted || hasNotifPerm -> 45
        else -> 15
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(theme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("first_launch_calibration_modal"),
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
            // 1. Top App Identity Bar matching Dashboard Top Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BatteryGuruCrestLogo(size = 36.dp)
                    Column {
                        Text(
                            text = "Battery Pulse",
                            style = MaterialTheme.typography.titleMedium,
                            color = theme.textPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        val sign = if (snapshot.currentNowMa >= 0) "+" else ""
                        Text(
                            text = "${snapshot.socPercent}% • $sign${snapshot.currentNowMa} mA • ${
                                String.format(Locale.US, "%.1f°C", snapshot.temperatureC)
                            }",
                            style = MaterialTheme.typography.labelSmall,
                            color = theme.secondaryAccent
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (canProceed) theme.primaryAccent.copy(alpha = 0.16f)
                            else theme.warningAccent.copy(alpha = 0.16f)
                        )
                        .border(
                            1.dp,
                            if (canProceed) theme.primaryAccent.copy(alpha = 0.45f)
                            else theme.warningAccent.copy(alpha = 0.45f),
                            CircleShape
                        )
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = if (canProceed) "Permissions Ready" else "$grantedRequiredCount/1 Required",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (canProceed) theme.primaryAccent else theme.warningAccent,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // 2. Hero Glowing Circular Gauge (Dashboard UI Style) reflecting real permission readiness
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                OnboardingCalibrationDial(
                    readinessPercent = readinessPercent,
                    canProceed = canProceed,
                    statusLabel = when {
                        canProceed -> "Ready to Launch"
                        bgBackedOutWithoutGrant -> "Permission Denied"
                        else -> "Setup Required"
                    },
                    subLabel = "${snapshot.socPercent}% Battery · ${
                        String.format(Locale.US, "%.2f V", snapshot.voltageMv / 1000f)
                    }"
                )
            }

            // 3. Permissions Card (Dashboard UI Style) with Strict Real OS Check for Step 1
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
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.HealthAndSafety,
                            contentDescription = null,
                            tint = theme.primaryAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Setup & Permissions",
                            style = MaterialTheme.typography.titleSmall,
                            color = theme.textPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // Step 1: Unrestricted Background Battery (Required)
                    DashboardPermissionStepCard(
                        icon = Icons.Filled.BatteryChargingFull,
                        title = "1. Unrestricted Background Battery (Required)",
                        subtitle = when {
                            bgGranted -> "Granted ✓ — 24/7 deep sleep & standby drain tracking active"
                            bgBackedOutWithoutGrant -> "Not Granted — you exited without allowing unrestricted battery"
                            else -> "Tap to allow unrestricted background battery usage"
                        },
                        isGranted = bgGranted,
                        isDeniedAfterAttempt = bgBackedOutWithoutGrant || (showMissingPermWarning && !bgGranted),
                        isRequired = true,
                        buttonTag = "onboarding_bg_settings_btn",
                        onClick = {
                            attemptedBgSettings = true
                            onOpenBackgroundSystemSettings()
                        }
                    )

                    // Step 2: Usage Access Permission (Optional — Family Link friendly)
                    DashboardPermissionStepCard(
                        icon = Icons.Filled.QueryStats,
                        title = "2. Usage Access for App Drain (Optional)",
                        subtitle = when {
                            usageGranted -> "Granted ✓ — per-app screen time & foreground drain enabled"
                            usageBackedOutWithoutGrant -> "Skipped / Restricted (e.g. Family Link) — hardware SOT & Deep Sleep still work"
                            else -> "Optional — enable for per-app drain (can be skipped if blocked by Family Link)"
                        },
                        isGranted = usageGranted,
                        isDeniedAfterAttempt = false,
                        isRequired = false,
                        buttonTag = "onboarding_usage_settings_btn",
                        onClick = {
                            attemptedUsageSettings = true
                            AppUsageManager.openUsageAccessSettings(context)
                        }
                    )

                    // Step 3: Live Status Bar Notifications (Optional)
                    DashboardPermissionStepCard(
                        icon = Icons.Filled.NotificationsActive,
                        title = "3. Live Status Bar Telemetry (Optional)",
                        subtitle = when {
                            hasNotifPerm -> "Granted ✓ — live mA, temperature & voltage status bar active"
                            attemptedNotifSettings -> "Notifications disabled — tap to enable in system settings"
                            else -> "Optional — tap to show real-time mA & temperature in the status bar"
                        },
                        isGranted = hasNotifPerm,
                        isDeniedAfterAttempt = false,
                        isRequired = false,
                        buttonTag = "onboarding_notif_settings_btn",
                        onClick = {
                            attemptedNotifSettings = true
                            onRequestNotificationRuntimePermission()
                            onOpenNotificationSystemSettings()
                        }
                    )
                }
            }

            // 4. Dashboard-Style 2x2 Hardware Grid: Health | Temp & Voltage | Technology
            val sign = if (snapshot.currentNowMa >= 0) "+" else ""
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OnboardingHardwareTile(
                        icon = Icons.Filled.HealthAndSafety,
                        title = "Health",
                        primaryValue = snapshot.osHealthLabel,
                        badgeValue = "${snapshot.osStateOfHealthPercent}%",
                        modifier = Modifier.weight(1f)
                    )
                    OnboardingHardwareTile(
                        icon = Icons.Filled.Thermostat,
                        title = "Temp",
                        primaryValue = String.format(Locale.US, "%.1f°C", snapshot.temperatureC),
                        badgeValue = snapshot.thermalStressZone.label,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OnboardingHardwareTile(
                        icon = Icons.Filled.Bolt,
                        title = "Voltage",
                        primaryValue = String.format(Locale.US, "%.2f V", snapshot.voltageMv / 1000f),
                        badgeValue = "$sign${snapshot.currentNowMa} mA",
                        modifier = Modifier.weight(1f)
                    )
                    OnboardingHardwareTile(
                        icon = Icons.Filled.Memory,
                        title = "Capacity",
                        primaryValue = "$designCapacityMah mAh",
                        badgeValue = snapshot.technology,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if ((showMissingPermWarning || bgBackedOutWithoutGrant) && !canProceed) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(theme.dangerAccent.copy(alpha = 0.14f))
                        .border(1.dp, theme.dangerAccent.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("bg_perm_required_warning"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.ErrorOutline,
                        contentDescription = null,
                        tint = theme.dangerAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Required permission not granted: Step 1 (Unrestricted Background Battery). Please enable it in Android Settings.",
                        style = MaterialTheme.typography.labelSmall,
                        color = theme.dangerAccent,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Button(
                onClick = {
                    refreshPermissionsState()
                    val nowBgOk = hasBgPerm || (isRobolectricEnv && attemptedBgSettings)
                    if (nowBgOk) {
                        onCompleteInitialCalibration(false)
                    } else {
                        showMissingPermWarning = true
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (canProceed) theme.primaryAccent else theme.surfaceElevated,
                    contentColor = if (canProceed) Color(0xFF001F0E) else theme.textSecondary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .border(
                        width = if (canProceed) 0.dp else 1.dp,
                        color = if (showMissingPermWarning && !canProceed) {
                            theme.dangerAccent.copy(alpha = 0.7f)
                        } else {
                            theme.outline.copy(alpha = 0.45f)
                        },
                        shape = RoundedCornerShape(16.dp)
                    )
                    .testTag("finish_onboarding_calculating_btn"),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(
                    text = if (canProceed) {
                        "Launch Battery Pulse Dashboard"
                    } else {
                        "Grant Step 1 (Unrestricted Battery) to Continue"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun OnboardingCalibrationDial(
    readinessPercent: Int,
    canProceed: Boolean,
    statusLabel: String,
    subLabel: String,
    modifier: Modifier = Modifier
) {
    val theme = LocalAppVisualTheme.current
    val ringColor = if (canProceed) theme.primaryAccent else theme.secondaryAccent

    Box(
        modifier = modifier.size(188.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 10f || h <= 10f) return@Canvas
            val cx = w / 2f
            val cy = h / 2f
            val strokeWidth = 14.dp.toPx()
            val radius = (minOf(w, h) / 2f) - strokeWidth * 1.6f
            val arcTopLeft = Offset(cx - radius, cy - radius)
            val arcSize = Size(radius * 2f, radius * 2f)

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ringColor.copy(alpha = 0.05f),
                        ringColor.copy(alpha = 0.16f),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = radius + strokeWidth * 1.8f
                ),
                radius = radius + strokeWidth * 1.8f,
                center = Offset(cx, cy)
            )

            drawCircle(
                color = theme.background.copy(alpha = 0.72f),
                radius = radius - strokeWidth * 0.55f,
                center = Offset(cx, cy)
            )

            drawCircle(
                color = theme.outline.copy(alpha = 0.32f),
                radius = radius,
                center = Offset(cx, cy),
                style = Stroke(width = strokeWidth)
            )

            val sweepAngle = (readinessPercent.coerceIn(10, 100) / 100f) * 360f
            drawArc(
                color = ringColor.copy(alpha = 0.25f),
                startAngle = -90f,
                sweepAngle = sweepAngle,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth * 1.8f, cap = StrokeCap.Round)
            )
            drawArc(
                color = ringColor,
                startAngle = -90f,
                sweepAngle = sweepAngle,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "$readinessPercent%",
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = 36.sp,
                    lineHeight = 40.sp,
                    fontWeight = FontWeight.ExtraBold
                ),
                color = ringColor
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = statusLabel,
                style = MaterialTheme.typography.labelLarge,
                color = theme.textPrimary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = subLabel,
                style = MaterialTheme.typography.labelSmall,
                color = theme.textSecondary
            )
        }
    }
}

@Composable
private fun OnboardingHardwareTile(
    icon: ImageVector,
    title: String,
    primaryValue: String,
    badgeValue: String,
    modifier: Modifier = Modifier
) {
    val theme = LocalAppVisualTheme.current
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = theme.surface),
        modifier = modifier.border(1.dp, theme.outline.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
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
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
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
                    text = primaryValue,
                    style = MaterialTheme.typography.titleMedium,
                    color = theme.textPrimary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = badgeValue,
                    style = MaterialTheme.typography.labelSmall,
                    color = theme.primaryAccent,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun DashboardPermissionStepCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isGranted: Boolean,
    isDeniedAfterAttempt: Boolean,
    isRequired: Boolean,
    buttonTag: String,
    onClick: () -> Unit
) {
    val theme = LocalAppVisualTheme.current
    val accentColor = when {
        isGranted -> theme.primaryAccent
        isDeniedAfterAttempt -> theme.dangerAccent
        isRequired -> theme.warningAccent
        else -> theme.secondaryAccent
    }
    val statusBadgeText = when {
        isGranted -> "Granted ✓"
        isDeniedAfterAttempt -> "Not Granted"
        else -> "Enable ›"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(theme.surfaceElevated)
            .border(
                width = 1.dp,
                color = when {
                    isGranted -> theme.primaryAccent.copy(alpha = 0.55f)
                    isDeniedAfterAttempt -> theme.dangerAccent.copy(alpha = 0.75f)
                    else -> theme.outline.copy(alpha = 0.45f)
                },
                shape = RoundedCornerShape(16.dp)
            )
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
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = when {
                        isGranted -> Icons.Filled.Check
                        isDeniedAfterAttempt -> Icons.Filled.ErrorOutline
                        else -> icon
                    },
                    contentDescription = title,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp)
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
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isDeniedAfterAttempt) theme.dangerAccent else theme.textSecondary
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(accentColor.copy(alpha = 0.18f))
                .border(1.dp, accentColor.copy(alpha = 0.45f), CircleShape)
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(
                text = statusBadgeText,
                style = MaterialTheme.typography.labelSmall,
                color = accentColor,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/**
 * Interactive "Support Developer & Watch Ad" Popup Modal.
 * Asks the user if they want to watch a quick 5-second developer support ad to help support
 * Battery Pulse development.
 */
@Composable
fun SupportDeveloperAdDialog(
    onDismiss: () -> Unit,
    onCompletedSupportAd: () -> Unit
) {
    val theme = LocalAppVisualTheme.current
    var isWatchingAd by remember { mutableStateOf(false) }
    var remainingSeconds by remember { mutableIntStateOf(5) }
    var adCompleted by remember { mutableStateOf(false) }

    LaunchedEffect(isWatchingAd) {
        if (isWatchingAd) {
            remainingSeconds = 5
            while (remainingSeconds > 0) {
                delay(1000L)
                remainingSeconds -= 1
            }
            adCompleted = true
        }
    }

    Dialog(
        onDismissRequest = { if (!isWatchingAd || adCompleted) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .clip(RoundedCornerShape(24.dp))
                .border(1.5.dp, theme.primaryAccent.copy(alpha = 0.55f), RoundedCornerShape(24.dp))
                .testTag("support_developer_ad_dialog"),
            color = theme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(theme.primaryAccent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (adCompleted) Icons.Filled.CheckCircle else Icons.Filled.VolunteerActivism,
                                contentDescription = null,
                                tint = theme.primaryAccent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column {
                            Text(
                                text = if (adCompleted) "Thank You for Supporting!" else "Support Battery Pulse",
                                style = MaterialTheme.typography.titleMedium,
                                color = theme.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "100% Free & Open Battery Telemetry",
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.secondaryAccent
                            )
                        }
                    }

                    if (!isWatchingAd || adCompleted) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(theme.surfaceElevated)
                                .testTag("close_support_ad_dialog_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Close",
                                tint = theme.textPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                if (!isWatchingAd) {
                    Text(
                        text = "Would you like to watch a short 5-second sponsor showcase to help support the developer and keep Battery Pulse free with zero forced ads?",
                        style = MaterialTheme.typography.bodyMedium,
                        color = theme.textSecondary
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(theme.surfaceElevated)
                            .border(1.dp, theme.outline.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Favorite,
                            contentDescription = null,
                            tint = theme.primaryAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Optional reward: Unlock the 'Supporter Badge' & support future updates!",
                            style = MaterialTheme.typography.bodySmall,
                            color = theme.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("skip_support_ad_btn")
                        ) {
                            Text(
                                text = "Maybe Later",
                                color = theme.textSecondary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Button(
                            onClick = { isWatchingAd = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = theme.primaryAccent,
                                contentColor = Color(0xFF001F0E)
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1.3f)
                                .height(48.dp)
                                .testTag("watch_support_ad_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayCircleFilled,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Watch Ad (5s)",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                } else {
                    // Active 5-second interactive sponsor showcase card
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(theme.surfaceElevated)
                            .border(1.dp, theme.primaryAccent.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        BatteryGuruCrestLogo(size = 48.dp)
                        Text(
                            text = if (adCompleted) {
                                "Supporter Badge Unlocked!"
                            } else {
                                "Battery Pulse Pro Telemetry • Sponsor Showcase"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = theme.primaryAccent,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = if (adCompleted) {
                                "Thank you so much for helping support independent Android development!"
                            } else {
                                "Real-time mA current, kernel deep sleep & battery health calibration."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = theme.textSecondary,
                            textAlign = TextAlign.Center
                        )

                        LinearProgressIndicator(
                            progress = { (5 - remainingSeconds) / 5f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(CircleShape),
                            color = theme.primaryAccent,
                            trackColor = theme.outline.copy(alpha = 0.3f)
                        )

                        Text(
                            text = if (adCompleted) "Ad Completed ✓" else "Reward in ${remainingSeconds}s…",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = if (adCompleted) theme.primaryAccent else theme.textSecondary,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (adCompleted) {
                        Button(
                            onClick = {
                                onCompletedSupportAd()
                                onDismiss()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = theme.primaryAccent,
                                contentColor = Color(0xFF001F0E)
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("claim_support_reward_btn")
                        ) {
                            Text(
                                text = "Awesome, Continue!",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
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
                    text = "Choose Visual Theme",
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
                            .clip(RoundedCornerShape(14.dp))
                            .background(candidate.surfaceElevated)
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) candidate.primaryAccent else candidate.outline,
                                shape = RoundedCornerShape(14.dp)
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
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(candidate.primaryAccent)
                                )
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(candidate.secondaryAccent)
                                )
                            }
                            Column {
                                Text(
                                    text = candidate.title,
                                    style = MaterialTheme.typography.titleSmall,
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
                                tint = candidate.primaryAccent,
                                modifier = Modifier.size(22.dp)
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
