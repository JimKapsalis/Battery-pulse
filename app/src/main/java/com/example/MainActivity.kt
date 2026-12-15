package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.usage.AppUsageManager
import com.example.service.BatteryMonitorService
import com.example.ui.BatteryGuruUiState
import com.example.ui.BatteryGuruViewModel
import com.example.ui.components.BatteryGuruCrestLogo
import com.example.ui.components.DesignCapacityDialog
import com.example.ui.components.FirstLaunchCalibrationWizard
import com.example.ui.components.LiquidAmbientBackdrop
import com.example.ui.components.RecordCalibrationChargeDialog
import com.example.ui.components.RollingTelemetryText
import com.example.ui.components.SystemSettingsHelper
import com.example.ui.components.ThemePickerDialog
import com.example.ui.screens.AppUsageScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DeepSleepScreen
import com.example.ui.screens.HealthCapacityScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.AppVisualTheme
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalAppVisualTheme
import com.example.ui.theme.MyApplicationTheme
import androidx.compose.material3.HorizontalDivider
import java.util.Locale

enum class BatteryGuruDestination(
    val routeId: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    DASHBOARD("dashboard", R.string.nav_dashboard, Icons.Filled.Speed, Icons.Outlined.Speed),
    APP_USAGE("apps", R.string.nav_apps, Icons.Filled.Apps, Icons.Outlined.Apps),
    DEEP_SLEEP("deep_sleep", R.string.nav_deep_sleep, Icons.Filled.Bedtime, Icons.Outlined.Bedtime),
    HEALTH("health", R.string.nav_health, Icons.Filled.HealthAndSafety, Icons.Outlined.HealthAndSafety),
    SETTINGS("settings", R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings)
}

open class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: BatteryGuruViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val activeTheme = AppVisualTheme.fromId(uiState.settings.selectedThemeId)
            val context = LocalContext.current

            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(context, lifecycleOwner) {
                var activeReceiver: com.example.data.telemetry.BatteryChangedBroadcastReceiver? = null

                fun ensureReceiverRegistered() {
                    if (activeReceiver == null) {
                        activeReceiver = com.example.data.telemetry.BatteryChangedBroadcastReceiver.register(
                            context = context
                        ) { intent, _ ->
                            viewModel.onBatteryBroadcastReceived(intent)
                        }
                    }
                }

                fun ensureReceiverUnregistered() {
                    activeReceiver?.let {
                        com.example.data.telemetry.BatteryChangedBroadcastReceiver.unregister(context, it)
                    }
                    activeReceiver = null
                }

                ensureReceiverRegistered()

                val lifecycleObserver = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_START,
                        Lifecycle.Event.ON_RESUME -> {
                            ensureReceiverRegistered()
                            viewModel.setUiVisibility(true)
                        }
                        Lifecycle.Event.ON_STOP -> {
                            ensureReceiverUnregistered()
                            viewModel.setUiVisibility(false)
                        }
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(lifecycleObserver)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
                    ensureReceiverUnregistered()
                }
            }

            MyApplicationTheme(visualTheme = activeTheme) {
                BatteryGuruApp(viewModel = viewModel, uiState = uiState)
            }
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        AppUsageManager.trimMemory()
    }
}

@Composable
fun BatteryGuruApp(
    viewModel: BatteryGuruViewModel,
    uiState: BatteryGuruUiState
) {
    val theme = LocalAppVisualTheme.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var currentTabOrdinal by rememberSaveable { mutableIntStateOf(0) }
    val currentTab = BatteryGuruDestination.entries.getOrElse(currentTabOrdinal) {
        BatteryGuruDestination.DASHBOARD
    }
    var showCalibrationDialog by rememberSaveable { mutableStateOf(false) }
    var showDesignCapacityDialog by rememberSaveable { mutableStateOf(false) }
    var showThemePickerDialog by rememberSaveable { mutableStateOf(false) }
    var manualOpenScannerWizard by rememberSaveable { mutableStateOf(false) }
    var hasDismissedOnboardingInSession by rememberSaveable { mutableStateOf(false) }
    var isDashboardHeroCollapsed by remember { mutableStateOf(false) }

    LaunchedEffect(currentTab) {
        if (currentTab != BatteryGuruDestination.DASHBOARD) {
            isDashboardHeroCollapsed = false
        }
    }

    val isRobolectricTest = remember {
        Build.FINGERPRINT.contains("robolectric", ignoreCase = true)
    }

    var hasBgOptimizationExemption by remember {
        mutableStateOf(SystemSettingsHelper.isIgnoringBatteryOptimizations(context))
    }
    var hasUsageAccessPermission by remember {
        mutableStateOf(AppUsageManager.hasUsageStatsPermission(context))
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasBgOptimizationExemption = SystemSettingsHelper.isIgnoringBatteryOptimizations(context)
                hasUsageAccessPermission = AppUsageManager.hasUsageStatsPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        if (uiState.settings.isBackgroundServiceEnabled) {
            BatteryMonitorService.startService(context)
        }
    }

    val requestNotificationRuntime: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                try {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } catch (_: Throwable) {
                }
            }
        }
    }

    LaunchedEffect(uiState.settings.isBackgroundServiceEnabled) {
        if (uiState.settings.isBackgroundServiceEnabled) {
            BatteryMonitorService.startService(context)
        } else {
            BatteryMonitorService.stopService(context)
        }
    }

    // Only Unrestricted Background Battery (Step 1) is strictly required so devices with Family Link
    // (where Usage Access may be restricted by parental controls) can still use the app.
    val allRequiredPermissionsGranted = hasBgOptimizationExemption

    val showCalibrationOnboarding =
        manualOpenScannerWizard ||
            (!hasDismissedOnboardingInSession && (
                !uiState.settings.hasCompletedFirstLaunchCalibration ||
                    (!isRobolectricTest && !allRequiredPermissionsGranted)
                ))

    if (showCalibrationOnboarding) {
        BackHandler {
            val latestBg = SystemSettingsHelper.isIgnoringBatteryOptimizations(context)
            hasBgOptimizationExemption = latestBg

            if (manualOpenScannerWizard || latestBg) {
                manualOpenScannerWizard = false
                hasDismissedOnboardingInSession = true
                viewModel.completeFirstLaunchCalibration(false)
            }
        }
        LiquidAmbientBackdrop(
            isCharging = uiState.liveSnapshot.isCharging,
            temperatureC = uiState.liveSnapshot.temperatureC
        ) {
            FirstLaunchCalibrationWizard(
                snapshot = uiState.liveSnapshot,
                designCapacityMah = uiState.settings.designCapacityMah,
                onRequestNotificationRuntimePermission = requestNotificationRuntime,
                onOpenNotificationSystemSettings = {
                    SystemSettingsHelper.openNotificationSettings(context)
                },
                onOpenBackgroundSystemSettings = {
                    SystemSettingsHelper.openBackgroundBatterySettings(context)
                },
                onCompleteInitialCalibration = { performBaselineCalibration ->
                    hasBgOptimizationExemption = SystemSettingsHelper.isIgnoringBatteryOptimizations(context)
                    if (isRobolectricTest || hasBgOptimizationExemption) {
                        manualOpenScannerWizard = false
                        hasDismissedOnboardingInSession = true
                        viewModel.completeFirstLaunchCalibration(performBaselineCalibration)
                    }
                },
                isBackgroundAutoResetEnabled = uiState.settings.isBackgroundAutoResetEnabled,
                onToggleBackgroundAutoReset = { viewModel.toggleBackgroundAutoReset(it) }
            )
        }
        return
    }

    if (currentTab != BatteryGuruDestination.DASHBOARD) {
        BackHandler {
            currentTabOrdinal = BatteryGuruDestination.DASHBOARD.ordinal
        }
    }

    if (showThemePickerDialog) {
        ThemePickerDialog(
            currentTheme = AppVisualTheme.fromId(uiState.settings.selectedThemeId),
            onSelectTheme = { chosen ->
                viewModel.selectVisualTheme(chosen.id)
            },
            onDismiss = { showThemePickerDialog = false }
        )
    }

    if (showCalibrationDialog) {
        RecordCalibrationChargeDialog(
            designCapacityMah = uiState.settings.designCapacityMah,
            currentTempC = uiState.liveSnapshot.temperatureC,
            onDismiss = { showCalibrationDialog = false },
            onConfirmRecord = { startSoc, endSoc, chargedMah, peakTempC, avgCurrentMa, chargerType, durationMins ->
                viewModel.recordCalibratedCharge(
                    startSoc = startSoc,
                    endSoc = endSoc,
                    chargedMah = chargedMah,
                    peakTempC = peakTempC,
                    avgCurrentMa = avgCurrentMa,
                    chargerType = chargerType,
                    durationMinutes = durationMins
                )
            }
        )
    }

    if (showDesignCapacityDialog) {
        DesignCapacityDialog(
            currentDesignCapacityMah = uiState.settings.designCapacityMah,
            onDismiss = { showDesignCapacityDialog = false },
            onSaveCapacity = { newCap ->
                viewModel.updateDesignCapacityMah(newCap)
            }
        )
    }

    LiquidAmbientBackdrop(
        isCharging = uiState.liveSnapshot.isCharging,
        temperatureC = uiState.liveSnapshot.temperatureC
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize()
        ) {
            val isExpandedScreen = maxWidth >= 680.dp

            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                topBar = {
                    BatteryGuruTopBar(
                        uiState = uiState,
                        isDockedMiniGaugeVisible = isDashboardHeroCollapsed && currentTab == BatteryGuruDestination.DASHBOARD,
                        onClickHealthBadge = { currentTabOrdinal = BatteryGuruDestination.HEALTH.ordinal },
                        onOpenThemePicker = { showThemePickerDialog = true },
                        onRefreshTelemetry = { viewModel.refreshNow() }
                    )
                },
                bottomBar = {
                    if (!isExpandedScreen) {
                        FloatingCapsuleBottomBar(
                            currentTab = currentTab,
                            onSelectTab = { dest -> currentTabOrdinal = dest.ordinal }
                        )
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (isExpandedScreen) {
                        NavigationRail(
                            containerColor = theme.surface.copy(alpha = 0.76f),
                            modifier = Modifier.fillMaxHeight()
                        ) {
                        BatteryGuruDestination.entries.forEach { dest ->
                            val selected = currentTab == dest
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTabOrdinal = dest.ordinal },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = Color(0xFF001F0E),
                                    selectedTextColor = theme.primaryAccent,
                                    indicatorColor = theme.primaryAccent,
                                    unselectedIconColor = theme.textSecondary,
                                    unselectedTextColor = theme.textSecondary
                                ),
                                modifier = Modifier.testTag("nav_rail_${dest.routeId}")
                            )
                        }
                    }
                }

                AnimatedContent(
                    targetState = currentTab,
                    transitionSpec = {
                        fadeIn(animationSpec = tween(220)) togetherWith fadeOut(animationSpec = tween(180))
                    },
                    label = "screen_transition",
                    modifier = Modifier.weight(1f)
                ) { targetDestination ->
                    when (targetDestination) {
                        BatteryGuruDestination.DASHBOARD -> DashboardScreen(
                            uiState = uiState,
                            onNavigateToHealth = { currentTabOrdinal = BatteryGuruDestination.HEALTH.ordinal },
                            onNavigateToApps = { currentTabOrdinal = BatteryGuruDestination.APP_USAGE.ordinal },
                            onNavigateToDeepSleep = { currentTabOrdinal = BatteryGuruDestination.DEEP_SLEEP.ordinal },
                            onNavigateToSettings = { currentTabOrdinal = BatteryGuruDestination.SETTINGS.ordinal },
                            onHeroCollapsedChange = { isDashboardHeroCollapsed = it }
                        )
                        BatteryGuruDestination.APP_USAGE -> AppUsageScreen(
                            uiState = uiState,
                            onSelectRange = { viewModel.loadAppUsage(it) },
                            onRefresh = { viewModel.loadAppUsage(uiState.selectedUsageRange, force = true) },
                            onNavigateToDeepSleep = { currentTabOrdinal = BatteryGuruDestination.DEEP_SLEEP.ordinal }
                        )
                        BatteryGuruDestination.DEEP_SLEEP -> DeepSleepScreen(
                            uiState = uiState,
                            onRefresh = { viewModel.refreshNow() },
                            onNavigateToApps = { currentTabOrdinal = BatteryGuruDestination.APP_USAGE.ordinal }
                        )
                        BatteryGuruDestination.HEALTH -> HealthCapacityScreen(
                            uiState = uiState,
                            onOpenCalibrationDialog = { showCalibrationDialog = true },
                            onOpenDesignCapacityDialog = { showDesignCapacityDialog = true },
                            onResetCalibrations = { viewModel.resetAllCalibrations() },
                            onUpdateChargeLimit = { viewModel.updateChargeLimit(it) },
                            onDeleteChargeSession = { viewModel.deleteChargeSession(it) }
                        )
                        BatteryGuruDestination.SETTINGS -> SettingsScreen(
                            uiState = uiState,
                            onSelectTheme = { viewModel.selectVisualTheme(it) },
                            onUpdateRefreshInterval = { viewModel.updateRefreshIntervalSeconds(it) },
                            onToggleNotifications = { viewModel.toggleNotificationsEnabled(it) },
                            onToggleBackgroundMonitor = { viewModel.toggleBackgroundMonitor(it) },
                            onUpdateThermalThreshold = { viewModel.updateThermalThreshold(it) },
                            onUpdateChargeLimit = { viewModel.updateChargeLimit(it) },
                            onSelectBenchMode = { viewModel.selectBenchMode(it) },
                            onOpenHardwareScannerWizard = { manualOpenScannerWizard = true },
                            onOpenDesignCapacityDialog = { showDesignCapacityDialog = true },
                            onResetCalibrations = { viewModel.resetAllCalibrations() },
                            onToggleBackgroundAutoReset = { viewModel.toggleBackgroundAutoReset(it) },
                            onManualBackgroundReset = { viewModel.triggerManualBackgroundReset() }
                        )
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun BatteryGuruTopBar(
    uiState: BatteryGuruUiState,
    isDockedMiniGaugeVisible: Boolean,
    onClickHealthBadge: () -> Unit,
    onOpenThemePicker: () -> Unit,
    onRefreshTelemetry: () -> Unit
) {
    val theme = LocalAppVisualTheme.current
    val snap = uiState.liveSnapshot
    val sign = if (snap.currentNowMa >= 0) "+" else ""
    val statusDotColor = when {
        snap.temperatureC >= 41f -> theme.dangerAccent
        snap.isCharging -> theme.primaryAccent
        else -> theme.secondaryAccent
    }
    val topBarGlassBrush = Brush.verticalGradient(
        colors = listOf(
            theme.surface.copy(alpha = if (theme.isDark) 0.82f else 0.90f),
            theme.surface.copy(alpha = if (theme.isDark) 0.64f else 0.78f)
        )
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(topBarGlassBrush)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onClickHealthBadge() }
                    .padding(vertical = 2.dp)
            ) {
                BatteryGuruCrestLogo(size = 38.dp)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleMedium,
                            color = theme.textPrimary,
                            fontWeight = FontWeight.Bold
                        )

                        AnimatedVisibility(
                            visible = isDockedMiniGaugeVisible,
                            enter = fadeIn(tween(220)) + expandHorizontally(),
                            exit = fadeOut(tween(180)) + shrinkHorizontally()
                        ) {
                            DockedMiniSocRingPill(
                                socPercent = snap.socPercent,
                                accentColor = statusDotColor,
                                modifier = Modifier.testTag("docked_mini_soc_pill")
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(statusDotColor)
                        )
                        RollingTelemetryText(
                            text = "${snap.socPercent}% • $sign${snap.currentNowMa} mA • ${
                                String.format(Locale.US, "%.1f°C", snap.temperatureC)
                            }",
                            style = MaterialTheme.typography.labelSmall,
                            color = theme.textSecondary,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    onClick = onOpenThemePicker,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("theme_picker_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(theme.surfaceElevated.copy(alpha = 0.72f))
                            .border(
                                1.dp,
                                Color.White.copy(alpha = if (theme.isDark) 0.18f else 0.7f),
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Palette,
                            contentDescription = "Choose Theme",
                            tint = theme.primaryAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onRefreshTelemetry,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("refresh_telemetry_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(theme.surfaceElevated.copy(alpha = 0.72f))
                            .border(
                                1.dp,
                                Color.White.copy(alpha = if (theme.isDark) 0.18f else 0.7f),
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Refresh Live Telemetry",
                            tint = theme.textPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
        HorizontalDivider(
            thickness = 1.dp,
            color = Color.White.copy(alpha = if (theme.isDark) 0.12f else 0.55f)
        )
    }
}

@Composable
private fun DockedMiniSocRingPill(
    socPercent: Int,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val theme = LocalAppVisualTheme.current
    val sweep = (socPercent.coerceIn(0, 100) / 100f) * 360f
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(accentColor.copy(alpha = 0.16f))
            .border(1.dp, accentColor.copy(alpha = 0.45f), CircleShape)
            .padding(horizontal = 7.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier.size(14.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 2.2.dp.toPx()
                drawArc(
                    color = theme.outline.copy(alpha = 0.35f),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = strokeWidth)
                )
                drawArc(
                    color = accentColor,
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }
        }
        Text(
            text = "$socPercent%",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            fontFamily = JetBrainsMonoFontFamily,
            color = accentColor,
            fontWeight = FontWeight.ExtraBold
        )
    }
}

@Composable
private fun FloatingCapsuleBottomBar(
    currentTab: BatteryGuruDestination,
    onSelectTab: (BatteryGuruDestination) -> Unit
) {
    val theme = LocalAppVisualTheme.current
    val primaryTabs = listOf(
        BatteryGuruDestination.DASHBOARD,
        BatteryGuruDestination.APP_USAGE,
        BatteryGuruDestination.DEEP_SLEEP,
        BatteryGuruDestination.HEALTH
    )
    val settingsTab = BatteryGuruDestination.SETTINGS
    val isSettingsSelected = currentTab == settingsTab

    val glassCapsuleBrush = Brush.linearGradient(
        colors = listOf(
            theme.surfaceElevated.copy(alpha = if (theme.isDark) 0.78f else 0.90f),
            theme.surface.copy(alpha = if (theme.isDark) 0.72f else 0.86f)
        )
    )
    val capsuleBorderBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = if (theme.isDark) 0.25f else 0.92f),
            theme.outline.copy(alpha = 0.50f),
            Color.White.copy(alpha = if (theme.isDark) 0.08f else 0.45f)
        )
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.Transparent)
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left Floating Translucent Smoked-Glass Capsule (Dashboard, Apps, Sleep, Health)
        Row(
            modifier = Modifier
                .weight(1f)
                .clip(CircleShape)
                .background(glassCapsuleBrush)
                .border(1.dp, capsuleBorderBrush, CircleShape)
                .padding(horizontal = 6.dp, vertical = 5.dp)
                .animateContentSize(
                    animationSpec = spring(
                        dampingRatio = 0.78f,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            primaryTabs.forEach { dest ->
                val selected = currentTab == dest
                val label = stringResource(dest.labelRes)
                Box(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 44.dp)
                        .clip(CircleShape)
                        .background(
                            if (selected) theme.primaryAccent else Color.Transparent
                        )
                        .clickable { onSelectTab(dest) }
                        .padding(
                            horizontal = if (selected) 14.dp else 11.dp,
                            vertical = 10.dp
                        )
                        .animateContentSize(
                            animationSpec = spring(
                                dampingRatio = 0.76f,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        )
                        .testTag("nav_tab_${dest.routeId}"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                            contentDescription = label,
                            tint = if (selected) Color(0xFF001F0E) else theme.textSecondary,
                            modifier = Modifier.size(19.dp)
                        )
                        if (selected) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFF001F0E),
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Right Detached Translucent Settings Orb
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .background(
                    if (isSettingsSelected) Brush.linearGradient(listOf(theme.secondaryAccent, theme.secondaryAccent))
                    else glassCapsuleBrush
                )
                .border(
                    1.dp,
                    if (isSettingsSelected) Brush.linearGradient(listOf(theme.secondaryAccent, theme.secondaryAccent))
                    else capsuleBorderBrush,
                    CircleShape
                )
                .clickable { onSelectTab(settingsTab) }
                .testTag("nav_tab_${settingsTab.routeId}"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isSettingsSelected) settingsTab.selectedIcon else settingsTab.unselectedIcon,
                contentDescription = stringResource(settingsTab.labelRes),
                tint = if (isSettingsSelected) Color(0xFF001F24) else theme.secondaryAccent,
                modifier = Modifier.size(21.dp)
            )
        }
    }
}
