package com.example.data.usage

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import android.util.LruCache
import com.example.data.telemetry.LiveBatterySnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

enum class UsageTimeRange(val label: String) {
    TODAY("Today"),
    LAST_24_HOURS("Past 24h"),
    LAST_7_DAYS("7 Days")
}

enum class AppDrainFilter(val label: String) {
    ALL_APPS("All Drainers"),
    USER_APPS("Installed Apps"),
    BACKGROUND_DRAIN("Background Drain"),
    SYSTEM_APPS("System")
}

data class AppBatteryUsageItem(
    val packageName: String,
    val appLabel: String,
    val categoryLabel: String,
    val foregroundTimeMs: Long,
    val backgroundServiceTimeMs: Long = 0L,
    val formattedTime: String,
    val formattedBackgroundTime: String = "0m",
    val estimatedDrainMah: Float,
    val foregroundDrainMah: Float = estimatedDrainMah,
    val backgroundDrainMah: Float = 0f,
    val batteryPercentConsumed: Float = 0f,
    val usagePercentage: Float,
    val avgCurrentMa: Int = 380,
    val avgPowerWatts: Float = 1.48f,
    val launchCount: Int = 1,
    val lastTimeUsedMs: Long = 0L,
    val drainCauseLabel: String = "Active Screen Usage",
    val isHighBackgroundDrainer: Boolean = false,
    val hasLiveHardwareSamples: Boolean = false,
    val icon: Drawable? = null,
    val isSystemApp: Boolean = false
)

data class DailyScreenTimeBar(
    val dayLetter: String,
    val dayLabel: String,
    val dateTitle: String = dayLabel,
    val screenTimeMs: Long,
    val screenTimeHours: Float,
    val formattedDuration: String,
    val estimatedDrainMah: Float = 0f,
    val batteryPercentUsed: Float = 0f,
    val drainRatePercentPerHour: Float = 0f,
    val isToday: Boolean
)

data class AppUsageSummary(
    val isCalculating: Boolean = false,
    val totalScreenTimeMs: Long,
    val totalBackgroundServiceTimeMs: Long = 0L,
    val formattedTotalScreenTime: String,
    val formattedTotalBackgroundTime: String = "Calculating…",
    val totalEstimatedDrainMah: Float,
    val totalBatteryPercentConsumed: Float = 0f,
    val topAppLabel: String?,
    val topAppDrainMah: Float,
    val topBackgroundDrainerLabel: String? = null,
    val weeklyScreenTimeBars: List<DailyScreenTimeBar> = emptyList(),
    val items: List<AppBatteryUsageItem>
)

object AppUsageManager {

    private data class LiveAppTelemetryAccumulator(
        var sampleCount: Int = 0,
        var sumCurrentMa: Long = 0L,
        var sumVoltageMv: Long = 0L,
        var peakCurrentMa: Int = 0,
        var accumulatedDrainMah: Float = 0f,
        var accumulatedForegroundMs: Long = 0L,
        var accumulatedBackgroundMs: Long = 0L,
        var lastSampleTimeMs: Long = 0L
    )

    private val liveAppTelemetry = ConcurrentHashMap<String, LiveAppTelemetryAccumulator>()
    private var lastTrackedForegroundPkg: String? = null
    private var lastRecordTickMs: Long = 0L
    @Volatile
    private var lastAutoResetTimestampMs: Long = 0L

    // Compact 72x72px icon cache (max 28 icons = ~560 KB total RAM instead of 130+ MB of full-res AdaptiveIconDrawables)
    private val compactIconCache = object : LruCache<String, Bitmap>(28) {}
    @Volatile
    private var cachedLauncherLabels: Map<String, String> = emptyMap()
    @Volatile
    private var cachedHomePackages: Set<String> = emptySet()
    @Volatile
    private var lastMetadataCacheTimeMs: Long = 0L

    /**
     * Releases cached icon bitmaps when the UI goes to the background or system requests memory trim.
     */
    fun trimMemory() {
        try {
            compactIconCache.evictAll()
        } catch (_: Throwable) {
        }
    }

    /**
     * Lazily loads a compact 72x72 downsampled Bitmap for a package ONLY when visible in the App Usage list.
     */
    fun getOrLoadCompactIconBitmap(
        context: Context,
        packageName: String,
        fallbackDrawable: Drawable? = null
    ): Bitmap? {
        if (packageName.isBlank()) return null
        synchronized(compactIconCache) {
            compactIconCache.get(packageName)?.let { cached ->
                if (!cached.isRecycled) return cached
            }
        }
        return try {
            val drawable = fallbackDrawable ?: run {
                val pm = context.packageManager
                val appInfo = resolveApplicationInfo(pm, packageName)
                if (appInfo != null) pm.getApplicationIcon(appInfo) else pm.getApplicationIcon(packageName)
            }
            val targetPx = 72
            val bmp = Bitmap.createBitmap(targetPx, targetPx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            drawable.setBounds(0, 0, targetPx, targetPx)
            drawable.draw(canvas)
            synchronized(compactIconCache) {
                compactIconCache.put(packageName, bmp)
            }
            bmp
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Automatically called by HardwareBatteryReader when the battery session resets alone
     * (unplugged from charger, charged to 100%, or midnight daily rollover).
     */
    fun onSessionAutoReset() {
        liveAppTelemetry.clear()
        lastTrackedForegroundPkg = null
        lastRecordTickMs = 0L
        lastAutoResetTimestampMs = System.currentTimeMillis()
    }

    fun hasUsageStatsPermission(context: Context): Boolean {
        return try {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
            val mode = if (appOps != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    appOps.unsafeCheckOpNoThrow(
                        AppOpsManager.OPSTR_GET_USAGE_STATS,
                        Process.myUid(),
                        context.packageName
                    )
                } else {
                    @Suppress("DEPRECATION")
                    appOps.checkOpNoThrow(
                        AppOpsManager.OPSTR_GET_USAGE_STATS,
                        Process.myUid(),
                        context.packageName
                    )
                }
            } else {
                AppOpsManager.MODE_IGNORED
            }
            if (mode == AppOpsManager.MODE_ALLOWED) {
                return true
            }
            if (mode == AppOpsManager.MODE_DEFAULT &&
                context.checkCallingOrSelfPermission(android.Manifest.permission.PACKAGE_USAGE_STATS) ==
                PackageManager.PERMISSION_GRANTED
            ) {
                return true
            }
            // Fallback check for OEM ROMs (MIUI, OneUI, ColorOS) where AppOps may lag after user toggles ON:
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            val now = System.currentTimeMillis()
            val stats = usm?.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, now - 86_400_000L, now)
            !stats.isNullOrEmpty()
        } catch (_: Throwable) {
            false
        }
    }

    fun openUsageAccessSettings(context: Context) {
        try {
            // Try direct package-targeted Usage Access screen first (supported on Android 10+)
            val pkgIntent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(pkgIntent)
        } catch (_: Throwable) {
            try {
                val generalIntent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(generalIntent)
            } catch (_: Throwable) {
                try {
                    val settingsIntent = Intent(Settings.ACTION_SETTINGS).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(settingsIntent)
                } catch (_: Throwable) {
                }
            }
        }
    }

    fun openAppDetails(context: Context, packageName: String) {
        try {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Throwable) {
        }
    }

    /**
     * Records real-time hardware current draw (mA), voltage (mV), and coulomb drain (mAh)
     * against whichever app is actively in the foreground.
     */
    fun recordLiveHardwareSample(context: Context, snapshot: LiveBatterySnapshot) {
        val now = snapshot.timestampMs
        val dtMs = if (lastRecordTickMs > 0L) (now - lastRecordTickMs).coerceIn(500L, 30_000L) else 3_000L
        lastRecordTickMs = now

        val activePkg = detectCurrentForegroundPackage(context, now) ?: context.packageName
        val currentAbsMa = abs(snapshot.currentNowMa).coerceAtLeast(60)
        val voltageMv = snapshot.voltageMv.coerceIn(3200, 4550)

        val acc = liveAppTelemetry.getOrPut(activePkg) { LiveAppTelemetryAccumulator() }
        synchronized(acc) {
            acc.sampleCount += 1
            acc.sumCurrentMa += currentAbsMa
            acc.sumVoltageMv += voltageMv
            if (currentAbsMa > acc.peakCurrentMa) {
                acc.peakCurrentMa = currentAbsMa
            }
            acc.accumulatedForegroundMs += dtMs
            if (!snapshot.isCharging) {
                val dtHours = dtMs / 3_600_000f
                acc.accumulatedDrainMah += currentAbsMa * dtHours
            }
            acc.lastSampleTimeMs = now
        }
    }

    private var lastForegroundQueryMs: Long = 0L

    private fun detectCurrentForegroundPackage(context: Context, nowMs: Long): String? {
        if (!hasUsageStatsPermission(context)) {
            return context.packageName
        }
        // Battery efficiency: throttle UsageStatsManager IPC queries to at most once every 12 seconds
        if (lastTrackedForegroundPkg != null && (nowMs - lastForegroundQueryMs) in 0L..12_000L) {
            return lastTrackedForegroundPkg
        }
        lastForegroundQueryMs = nowMs
        return try {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return lastTrackedForegroundPkg
            val events = usm.queryEvents(nowMs - 30_000L, nowMs)
            val event = UsageEvents.Event()
            var latestPkg: String? = null
            var latestTime = 0L
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED ||
                    event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
                ) {
                    if (event.timeStamp >= latestTime && !event.packageName.isNullOrBlank()) {
                        latestTime = event.timeStamp
                        latestPkg = event.packageName
                    }
                }
            }
            if (latestPkg != null) {
                lastTrackedForegroundPkg = latestPkg
            }
            lastTrackedForegroundPkg ?: context.packageName
        } catch (_: Throwable) {
            lastTrackedForegroundPkg ?: context.packageName
        }
    }

    private data class RawPackageUsage(
        var foregroundMs: Long = 0L,
        var backgroundServiceMs: Long = 0L,
        var launchCount: Int = 0,
        var lastTimeUsedMs: Long = 0L
    )

    suspend fun queryBatteryUsage(
        context: Context,
        timeRange: UsageTimeRange,
        designCapacityMah: Int = 4500,
        liveDeviceDischargeMa: Int = 380,
        liveVoltageMv: Int = 3880
    ): AppUsageSummary = withContext(Dispatchers.IO) {
        val usageStatsManager = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
        val pm = context.packageManager
        val hasPermission = hasUsageStatsPermission(context)

        // Never return fake/example app usage data when permission is not granted
        if (!hasPermission || usageStatsManager == null) {
            return@withContext AppUsageSummary(
                isCalculating = true,
                totalScreenTimeMs = 0L,
                totalBackgroundServiceTimeMs = 0L,
                formattedTotalScreenTime = "Calculating…",
                formattedTotalBackgroundTime = "Calculating…",
                totalEstimatedDrainMah = 0f,
                totalBatteryPercentConsumed = 0f,
                topAppLabel = "Calculating…",
                topAppDrainMah = 0f,
                topBackgroundDrainerLabel = null,
                items = emptyList()
            )
        }

        val endTime = System.currentTimeMillis()
        val todayMidnightMs = Calendar.getInstance().apply {
            timeInMillis = endTime
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val startTime = when (timeRange) {
            UsageTimeRange.TODAY -> todayMidnightMs
            UsageTimeRange.LAST_24_HOURS -> endTime - 24L * 60L * 60L * 1000L
            UsageTimeRange.LAST_7_DAYS -> endTime - 7L * 24L * 60L * 60L * 1000L
        }

        val maxWindowMs = (endTime - startTime).coerceAtLeast(60_000L)
        val packageUsageMap = mutableMapOf<String, RawPackageUsage>()

        // Pre-build a fallback label/icon map from Launcher intents so we know which apps are user-facing
        val launcherAppMap = buildLauncherMetadataCache(pm)
        val homeLauncherPackages = resolveHomeLauncherPackages(pm)

        // 1. High-precision UsageEvents stream calculation for [startTime, endTime]
        // Tracks active (packageName, className set) so internal Activity transitions inside the same app
        // NEVER drop the active foreground session when the previous Activity pauses after the new Activity resumes!
        var hasProcessedUsageEvents = false
        try {
            val events = usageStatsManager.queryEvents(startTime - 1_800_000L, endTime)
            val event = UsageEvents.Event()
            var currentFgPkg: String? = null
            var currentFgStartTs: Long = startTime
            val currentFgClasses = HashSet<String>()
            val activeFgServiceMap = mutableMapOf<String, Long>()
            var isScreenInteractive = true

            fun flushCurrentForeground(upToTs: Long) {
                val activePkg = currentFgPkg ?: return
                if (isScreenInteractive && upToTs > currentFgStartTs) {
                    val clampedStart = max(currentFgStartTs, startTime)
                    val clampedEnd = upToTs.coerceAtMost(endTime)
                    if (clampedEnd > clampedStart) {
                        val delta = (clampedEnd - clampedStart).coerceAtMost(4 * 3_600_000L)
                        val entry = packageUsageMap.getOrPut(activePkg) { RawPackageUsage() }
                        entry.foregroundMs = (entry.foregroundMs + delta).coerceAtMost(maxWindowMs)
                        if (clampedEnd > entry.lastTimeUsedMs) {
                            entry.lastTimeUsedMs = clampedEnd
                        }
                    }
                }
                currentFgStartTs = upToTs
            }

            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                val pkg = event.packageName ?: continue
                val cls = event.className?.takeIf { it.isNotBlank() } ?: "__main__"
                val rawTs = event.timeStamp
                val ts = rawTs.coerceIn(startTime, endTime)

                when (event.eventType) {
                    UsageEvents.Event.SCREEN_INTERACTIVE -> {
                        isScreenInteractive = true
                        currentFgStartTs = ts
                    }
                    UsageEvents.Event.SCREEN_NON_INTERACTIVE,
                    UsageEvents.Event.KEYGUARD_SHOWN,
                    UsageEvents.Event.DEVICE_SHUTDOWN -> {
                        flushCurrentForeground(ts)
                        if (event.eventType == UsageEvents.Event.SCREEN_NON_INTERACTIVE ||
                            event.eventType == UsageEvents.Event.DEVICE_SHUTDOWN
                        ) {
                            isScreenInteractive = false
                        }
                        if (event.eventType == UsageEvents.Event.DEVICE_SHUTDOWN) {
                            // Close all active foreground services when the device powers off
                            for ((svcPkg, svcStart) in activeFgServiceMap) {
                                val clampedStart = max(svcStart, startTime)
                                if (ts > clampedStart) {
                                    val delta = (ts - clampedStart).coerceAtMost(maxWindowMs)
                                    val entry = packageUsageMap.getOrPut(svcPkg) { RawPackageUsage() }
                                    entry.backgroundServiceMs = (entry.backgroundServiceMs + delta).coerceAtMost(maxWindowMs)
                                    if (ts > entry.lastTimeUsedMs) entry.lastTimeUsedMs = ts
                                }
                            }
                            activeFgServiceMap.clear()
                        }
                        currentFgPkg = null
                        currentFgClasses.clear()
                    }
                    UsageEvents.Event.ACTIVITY_RESUMED,
                    UsageEvents.Event.MOVE_TO_FOREGROUND -> {
                        hasProcessedUsageEvents = true
                        isScreenInteractive = true

                        if (currentFgPkg != null && currentFgPkg != pkg) {
                            // Another package was in the foreground -> close it at ts
                            flushCurrentForeground(ts)
                            currentFgClasses.clear()
                            currentFgPkg = pkg
                            currentFgStartTs = ts
                            currentFgClasses.add(cls)
                            val entry = packageUsageMap.getOrPut(pkg) { RawPackageUsage() }
                            if (rawTs >= startTime) {
                                entry.launchCount += 1
                            }
                            if (ts > entry.lastTimeUsedMs) entry.lastTimeUsedMs = ts
                        } else if (currentFgPkg == null) {
                            currentFgPkg = pkg
                            currentFgStartTs = ts
                            currentFgClasses.clear()
                            currentFgClasses.add(cls)
                            val entry = packageUsageMap.getOrPut(pkg) { RawPackageUsage() }
                            if (rawTs >= startTime) {
                                entry.launchCount += 1
                            }
                            if (ts > entry.lastTimeUsedMs) entry.lastTimeUsedMs = ts
                        } else {
                            // Same package transitioning to a new Activity -> flush accrued time and keep package active
                            flushCurrentForeground(ts)
                            currentFgClasses.add(cls)
                            val entry = packageUsageMap.getOrPut(pkg) { RawPackageUsage() }
                            if (ts > entry.lastTimeUsedMs) entry.lastTimeUsedMs = ts
                        }
                    }
                    UsageEvents.Event.ACTIVITY_PAUSED,
                    UsageEvents.Event.ACTIVITY_STOPPED,
                    UsageEvents.Event.MOVE_TO_BACKGROUND -> {
                        if (currentFgPkg == pkg) {
                            flushCurrentForeground(ts)
                            currentFgClasses.remove(cls)
                            if (currentFgClasses.isEmpty()) {
                                currentFgPkg = null
                            }
                        }
                    }
                    UsageEvents.Event.FOREGROUND_SERVICE_START -> {
                        if (!activeFgServiceMap.containsKey(pkg)) {
                            activeFgServiceMap[pkg] = ts
                        }
                        val entry = packageUsageMap.getOrPut(pkg) { RawPackageUsage() }
                        if (ts > entry.lastTimeUsedMs) entry.lastTimeUsedMs = ts
                    }
                    UsageEvents.Event.FOREGROUND_SERVICE_STOP -> {
                        val serviceStart = activeFgServiceMap.remove(pkg)
                        if (serviceStart != null && ts > serviceStart) {
                            val clampedStart = max(serviceStart, startTime)
                            if (ts > clampedStart) {
                                val delta = (ts - clampedStart).coerceAtMost(maxWindowMs)
                                val entry = packageUsageMap.getOrPut(pkg) { RawPackageUsage() }
                                entry.backgroundServiceMs = (entry.backgroundServiceMs + delta).coerceAtMost(maxWindowMs)
                                if (ts > entry.lastTimeUsedMs) entry.lastTimeUsedMs = ts
                            }
                        }
                    }
                }
            }

            // Close any activity still active in the foreground right now (capped to 20m since last event)
            if (currentFgPkg != null && isScreenInteractive && endTime > currentFgStartTs) {
                val activePkg = currentFgPkg!!
                val clampedStart = max(currentFgStartTs, startTime)
                if (endTime > clampedStart) {
                    val delta = (endTime - clampedStart).coerceAtMost(20 * 60_000L)
                    val entry = packageUsageMap.getOrPut(activePkg) { RawPackageUsage() }
                    entry.foregroundMs = (entry.foregroundMs + delta).coerceAtMost(maxWindowMs)
                    entry.lastTimeUsedMs = max(entry.lastTimeUsedMs, endTime)
                }
            }
            for ((pkg, serviceStart) in activeFgServiceMap) {
                val clampedStart = max(serviceStart, startTime)
                if (endTime > clampedStart) {
                    val delta = (endTime - clampedStart).coerceAtMost(minOf(2 * 3_600_000L, maxWindowMs))
                    val entry = packageUsageMap.getOrPut(pkg) { RawPackageUsage() }
                    entry.backgroundServiceMs = (entry.backgroundServiceMs + delta).coerceAtMost(maxWindowMs)
                    entry.lastTimeUsedMs = max(entry.lastTimeUsedMs, endTime)
                }
            }
        } catch (_: Throwable) {
        }

        // 2. Query strictly-filtered DAILY UsageStats buckets (bucketSpan <= 30h)
        // Always supplement background service time (totalTimeForegroundServiceUsed on API 29+) when UsageEvents
        // missed the service START event before the query window; supplement foreground time only when UsageEvents
        // are unavailable or for LAST_7_DAYS where older events may be pruned.
        val needFgFromBuckets = !hasProcessedUsageEvents || timeRange == UsageTimeRange.LAST_7_DAYS
        val needBgFromBuckets = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q || needFgFromBuckets
        if (needFgFromBuckets || needBgFromBuckets) {
            try {
                val dailyStats = usageStatsManager.queryUsageStats(
                    UsageStatsManager.INTERVAL_DAILY,
                    startTime,
                    endTime
                ) ?: emptyList()

                val seenBuckets = HashSet<String>()
                val bucketFgSumMap = mutableMapOf<String, Long>()
                val bucketBgSumMap = mutableMapOf<String, Long>()
                val bucketLastUsedMap = mutableMapOf<String, Long>()

                for (stat in dailyStats) {
                    val pkg = stat.packageName ?: continue
                    val bucketSpan = stat.lastTimeStamp - stat.firstTimeStamp
                    // Reject weekly, monthly, and yearly rollup buckets (> 30 hours)
                    if (bucketSpan <= 0L || bucketSpan > 30 * 3_600_000L) continue

                    val bucketEnd = max(stat.lastTimeUsed, stat.lastTimeStamp)
                    if (bucketEnd < startTime || stat.lastTimeUsed < startTime) continue

                    val bucketKey = "$pkg:${stat.firstTimeStamp}"
                    if (!seenBuckets.add(bucketKey)) continue

                    val overlapStart = max(stat.firstTimeStamp, startTime)
                    val overlapEnd = minOf(bucketEnd, endTime)
                    if (overlapEnd <= overlapStart) continue

                    val overlapRatio = if (stat.firstTimeStamp < startTime) {
                        ((overlapEnd - overlapStart).toFloat() / bucketSpan.toFloat()).coerceIn(0.05f, 1.0f)
                    } else {
                        1.0f
                    }

                    val fgMs = (stat.totalTimeInForeground * overlapRatio).toLong().coerceIn(0L, maxWindowMs)
                    val bgServiceMs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        (stat.totalTimeForegroundServiceUsed * overlapRatio).toLong().coerceIn(0L, maxWindowMs)
                    } else 0L

                    if (fgMs > 1_000L || bgServiceMs > 1_000L) {
                        if (fgMs > 1_000L) {
                            bucketFgSumMap[pkg] = ((bucketFgSumMap[pkg] ?: 0L) + fgMs).coerceAtMost(maxWindowMs)
                        }
                        if (bgServiceMs > 1_000L) {
                            bucketBgSumMap[pkg] = ((bucketBgSumMap[pkg] ?: 0L) + bgServiceMs).coerceAtMost(maxWindowMs)
                        }
                        bucketLastUsedMap[pkg] = max(bucketLastUsedMap[pkg] ?: 0L, stat.lastTimeUsed)
                    }
                }

                val allBucketPkgs = bucketFgSumMap.keys + bucketBgSumMap.keys
                for (pkg in allBucketPkgs) {
                    val entry = packageUsageMap.getOrPut(pkg) { RawPackageUsage() }
                    val bucketFgMs = bucketFgSumMap[pkg] ?: 0L
                    if (needFgFromBuckets && bucketFgMs > 0L) {
                        entry.foregroundMs = max(entry.foregroundMs, bucketFgMs).coerceAtMost(maxWindowMs)
                    }
                    val bgMs = bucketBgSumMap[pkg] ?: 0L
                    if (bgMs > entry.backgroundServiceMs) {
                        entry.backgroundServiceMs = bgMs.coerceAtMost(maxWindowMs)
                    }
                    val lastUsed = bucketLastUsedMap[pkg] ?: 0L
                    if (lastUsed > entry.lastTimeUsedMs) {
                        entry.lastTimeUsedMs = lastUsed
                    }
                    if (entry.launchCount == 0 && entry.foregroundMs > 0L) {
                        entry.launchCount = 1
                    }
                }
            } catch (_: Throwable) {
            }
        }

        // 3. Merge live session foreground time recorded while Battery Pulse is active
        for ((pkg, liveAcc) in liveAppTelemetry) {
            if (liveAcc.lastSampleTimeMs >= startTime && liveAcc.accumulatedForegroundMs > 0L) {
                val entry = packageUsageMap.getOrPut(pkg) { RawPackageUsage() }
                if (entry.foregroundMs < liveAcc.accumulatedForegroundMs) {
                    entry.foregroundMs = liveAcc.accumulatedForegroundMs.coerceAtMost(maxWindowMs)
                }
                if (entry.launchCount == 0) entry.launchCount = 1
                entry.lastTimeUsedMs = max(entry.lastTimeUsedMs, liveAcc.lastSampleTimeMs)
            }
        }

        // 4. Filter to real user/active packages, excluding the Home Screen Launcher and headless OS daemons
        val activePackages = packageUsageMap.filter { (pkg, raw) ->
            if (isExcludedHomeOrLockscreenPackage(pkg, homeLauncherPackages)) {
                return@filter false
            }
            val isLauncherApp = launcherAppMap.containsKey(pkg)
            val appInfo = resolveApplicationInfo(pm, pkg)
            val isPureSystem = if (appInfo != null) {
                (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                    (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0 &&
                    !isLauncherApp
            } else {
                pkg.startsWith("com.android.") || pkg.startsWith("com.miui.") || pkg.startsWith("com.xiaomi.") || pkg == "android"
            }
            // Enforce per-app physical ceiling: foreground and background service time cannot exceed the elapsed window
            raw.foregroundMs = raw.foregroundMs.coerceIn(0L, maxWindowMs)
            raw.backgroundServiceMs = raw.backgroundServiceMs.coerceIn(0L, maxWindowMs)

            val hasMeaningfulFg = raw.foregroundMs >= 5_000L
            val hasMeaningfulBg = raw.backgroundServiceMs >= 30_000L
            (hasMeaningfulFg || hasMeaningfulBg) &&
                (!isPureSystem || isLauncherApp || raw.foregroundMs >= 60_000L || raw.backgroundServiceMs >= 5 * 60_000L)
        }

        // Physical wall-clock cap: total screen time across all apps cannot exceed elapsed window
        val rawTotalScreenTimeMs = activePackages.values.sumOf { it.foregroundMs }
        val totalScreenTimeMs = rawTotalScreenTimeMs.coerceAtMost(maxWindowMs)
        val screenScaleFactor = if (rawTotalScreenTimeMs > maxWindowMs && rawTotalScreenTimeMs > 0L) {
            maxWindowMs.toFloat() / rawTotalScreenTimeMs.toFloat()
        } else {
            1.0f
        }

        // Physical wall-clock cap for background service time: never exceed elapsed window
        val rawTotalBackgroundTimeMs = activePackages.values.sumOf { it.backgroundServiceMs }
        val totalBackgroundTimeMs = rawTotalBackgroundTimeMs.coerceAtMost(maxWindowMs)

        // Steady-state hardware discharge current baseline (prevents momentary 1.6A spikes from distorting historical drain)
        val baseDeviceMa = abs(liveDeviceDischargeMa).coerceIn(250, 520)
        val safeCapacityMah = designCapacityMah.coerceAtLeast(1500)
        val referenceScreenMa = baseDeviceMa.coerceIn(280, 440)

        val rawItems = activePackages.map { (pkg, raw) ->
            val scaledFgMs = (raw.foregroundMs * screenScaleFactor).toLong().coerceAtLeast(0L)
            val appInfo = resolveApplicationInfo(pm, pkg)
            val label = when {
                appInfo != null -> try {
                    pm.getApplicationLabel(appInfo).toString().takeIf { it.isNotBlank() }
                } catch (_: Throwable) { null }
                else -> null
            } ?: launcherAppMap[pkg] ?: formatPackageFallbackName(pkg)

            // Do NOT eagerly decode full-resolution Drawables here; AppUsageScreen lazily loads 72x72 icons on demand
            val icon: Drawable? = null

            val isSystem = if (appInfo != null) {
                (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                    (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0 &&
                    !launcherAppMap.containsKey(pkg)
            } else {
                pkg.startsWith("com.android.") || pkg == "android"
            }

            val (categoryLabel, categoryMultiplier) = resolveCategoryAndMultiplier(pkg, appInfo, isSystem)
            val profileForegroundMa = (referenceScreenMa * categoryMultiplier).roundToInt().coerceIn(190, 680)

            val liveAcc = liveAppTelemetry[pkg]
            val hasLiveSamples = liveAcc != null && liveAcc.sampleCount >= 3

            // Blend live sampled current proportionally to how much of the app's usage was actually sampled live,
            // so a brief 10-second current spike doesn't inflate 30 minutes of historical usage!
            val appForegroundMa = if (hasLiveSamples && liveAcc != null) {
                val liveSampledMa = (liveAcc.sumCurrentMa / liveAcc.sampleCount).toInt().coerceIn(180, 780)
                val liveCoverage = (liveAcc.accumulatedForegroundMs.toFloat() / scaledFgMs.toFloat()).coerceIn(0.05f, 0.65f)
                ((liveSampledMa * liveCoverage) + (profileForegroundMa * (1f - liveCoverage))).roundToInt().coerceIn(180, 720)
            } else {
                profileForegroundMa
            }

            val fgHours = scaledFgMs / 3_600_000f
            val effectiveBgHours = (raw.backgroundServiceMs / 3_600_000f).coerceIn(0f, maxWindowMs / 3_600_000f)
            val appBackgroundMa = when {
                categoryLabel.contains("Navigation", ignoreCase = true) || categoryLabel.contains("GPS", ignoreCase = true) -> 65
                categoryLabel.contains("Audio", ignoreCase = true) || categoryLabel.contains("Music", ignoreCase = true) -> 34
                categoryLabel.contains("Video", ignoreCase = true) -> 42
                categoryLabel.contains("Gaming", ignoreCase = true) -> 28
                categoryLabel.contains("Social", ignoreCase = true) -> 18
                isSystem -> 10
                else -> (appForegroundMa * 0.055f).roundToInt().coerceIn(10, 26)
            }

            val fgDrainMah = fgHours * appForegroundMa
            val bgDrainMah = effectiveBgHours * appBackgroundMa
            val launchSpikeMah = (raw.launchCount.coerceAtMost(80) * 0.08f)

            val totalAppDrainMah = (fgDrainMah + bgDrainMah + launchSpikeMah).coerceAtLeast(0.1f)
            val batteryPctUsed = ((totalAppDrainMah / safeCapacityMah.toFloat()) * 100f).coerceIn(0.01f, 100f)

            val avgVoltageV = if (hasLiveSamples && liveAcc != null) {
                (liveAcc.sumVoltageMv.toFloat() / liveAcc.sampleCount) / 1000f
            } else {
                (liveVoltageMv.coerceIn(3400, 4450)) / 1000f
            }
            val effectiveAvgMa = if (scaledFgMs >= 5_000L) appForegroundMa else appBackgroundMa
            val avgWatts = (effectiveAvgMa / 1000f) * avgVoltageV

            val isHighBg = bgDrainMah >= 6f && raw.backgroundServiceMs >= 10 * 60_000L

            val drainCause = when {
                scaledFgMs < 5_000L && raw.backgroundServiceMs >= 30_000L -> "Background Service (${appBackgroundMa} mA)"
                effectiveAvgMa >= 520 -> "Heavy Power Draw ($effectiveAvgMa mA)"
                isHighBg -> "Foreground + Background Service"
                raw.launchCount >= 20 -> "Frequent Wakeups (${raw.launchCount}×)"
                else -> "Active Foreground Usage"
            }

            AppBatteryUsageItem(
                packageName = pkg,
                appLabel = label,
                categoryLabel = categoryLabel,
                foregroundTimeMs = scaledFgMs,
                backgroundServiceTimeMs = raw.backgroundServiceMs,
                formattedTime = formatDuration(scaledFgMs),
                formattedBackgroundTime = formatDuration(raw.backgroundServiceMs),
                estimatedDrainMah = totalAppDrainMah,
                foregroundDrainMah = fgDrainMah,
                backgroundDrainMah = bgDrainMah,
                batteryPercentConsumed = batteryPctUsed,
                usagePercentage = 0f,
                avgCurrentMa = effectiveAvgMa,
                avgPowerWatts = avgWatts,
                launchCount = raw.launchCount.coerceAtLeast(if (scaledFgMs > 0L) 1 else 0),
                lastTimeUsedMs = raw.lastTimeUsedMs,
                drainCauseLabel = drainCause,
                isHighBackgroundDrainer = isHighBg,
                hasLiveHardwareSamples = hasLiveSamples,
                icon = icon,
                isSystemApp = isSystem
            )
        }.sortedByDescending { it.estimatedDrainMah }

        val totalEstimatedDrainMah = rawItems.sumOf { it.estimatedDrainMah.toDouble() }.toFloat()
        val totalBatteryPercentConsumed = ((totalEstimatedDrainMah / safeCapacityMah.toFloat()) * 100f)
            .coerceIn(0f, 100f)

        val normalizedItems = rawItems.map { item ->
            val sharePct = if (totalEstimatedDrainMah > 0f) {
                ((item.estimatedDrainMah / totalEstimatedDrainMah) * 100f).coerceIn(0.1f, 100f)
            } else {
                0f
            }
            item.copy(usagePercentage = sharePct)
        }

        val topDrainer = normalizedItems.firstOrNull()
        val topBgDrainer = normalizedItems
            .filter { it.backgroundServiceTimeMs >= 60_000L }
            .maxByOrNull { it.backgroundDrainMah }

        val isStillCalculating = normalizedItems.isEmpty()
        val weeklyBars = queryWeeklyScreenTimeBars(
            usageStatsManager = usageStatsManager,
            pm = pm,
            launcherAppMap = launcherAppMap,
            homeLauncherPackages = homeLauncherPackages,
            todayMeasuredScreenTimeMs = if (timeRange == UsageTimeRange.TODAY) totalScreenTimeMs else 0L,
            todayMeasuredDrainMah = if (timeRange == UsageTimeRange.TODAY) totalEstimatedDrainMah else 0f,
            baseDeviceMa = baseDeviceMa,
            safeCapacityMah = safeCapacityMah,
            nowMs = endTime
        )

        AppUsageSummary(
            isCalculating = isStillCalculating,
            totalScreenTimeMs = totalScreenTimeMs,
            totalBackgroundServiceTimeMs = totalBackgroundTimeMs,
            formattedTotalScreenTime = if (isStillCalculating) "Calculating…" else formatDuration(totalScreenTimeMs),
            formattedTotalBackgroundTime = if (isStillCalculating) "Calculating…" else formatDuration(totalBackgroundTimeMs),
            totalEstimatedDrainMah = totalEstimatedDrainMah,
            totalBatteryPercentConsumed = totalBatteryPercentConsumed,
            topAppLabel = topDrainer?.appLabel ?: "Calculating…",
            topAppDrainMah = topDrainer?.estimatedDrainMah ?: 0f,
            topBackgroundDrainerLabel = topBgDrainer?.appLabel,
            weeklyScreenTimeBars = weeklyBars,
            items = normalizedItems
        )
    }

    private fun queryWeeklyScreenTimeBars(
        usageStatsManager: UsageStatsManager,
        pm: PackageManager,
        launcherAppMap: Map<String, String>,
        homeLauncherPackages: Set<String>,
        todayMeasuredScreenTimeMs: Long,
        todayMeasuredDrainMah: Float,
        baseDeviceMa: Int,
        safeCapacityMah: Int,
        nowMs: Long
    ): List<DailyScreenTimeBar> {
        val dayLetters = mapOf(
            Calendar.MONDAY to ("M" to "Mon"),
            Calendar.TUESDAY to ("T" to "Tue"),
            Calendar.WEDNESDAY to ("W" to "Wed"),
            Calendar.THURSDAY to ("T" to "Thu"),
            Calendar.FRIDAY to ("F" to "Fri"),
            Calendar.SATURDAY to ("S" to "Sat"),
            Calendar.SUNDAY to ("S" to "Sun")
        )
        val monthShortNames = arrayOf(
            "Jan", "Feb", "Mar", "Apr", "May", "Jun",
            "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
        )
        val referenceScreenMa = baseDeviceMa.coerceIn(280, 440)

        data class DaySlot(
            val index: Int,
            val startMs: Long,
            val endMs: Long,
            val letter: String,
            val label: String,
            val dateTitle: String,
            val isToday: Boolean,
            var totalScreenMs: Long = 0L,
            var totalDrainMah: Float = 0f
        )

        val slots = (6 downTo 0).mapIndexed { idx, daysAgo ->
            val cal = Calendar.getInstance().apply {
                timeInMillis = nowMs
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                add(Calendar.DAY_OF_YEAR, -daysAgo)
            }
            val start = cal.timeInMillis
            val end = if (daysAgo == 0) nowMs else (start + 86_400_000L - 1L)
            val dow = cal.get(Calendar.DAY_OF_WEEK)
            val (letter, label) = dayLetters[dow] ?: ("D" to "Day")
            val monthName = monthShortNames.getOrElse(cal.get(Calendar.MONTH)) { "" }
            val dayOfMonth = cal.get(Calendar.DAY_OF_MONTH)
            val formattedDateTitle = if (daysAgo == 0) {
                "Today, $monthName $dayOfMonth"
            } else {
                "$label, $monthName $dayOfMonth"
            }
            DaySlot(
                index = idx,
                startMs = start,
                endMs = end,
                letter = letter,
                label = if (daysAgo == 0) "Today" else label,
                dateTitle = formattedDateTitle,
                isToday = daysAgo == 0
            )
        }

        val sevenDaysStart = slots.first().startMs
        val appMultiplierCache = HashMap<String, Pair<Boolean, Int>>()

        fun getEligibilityAndMa(pkg: String): Pair<Boolean, Int> {
            return appMultiplierCache.getOrPut(pkg) {
                if (isExcludedHomeOrLockscreenPackage(pkg, homeLauncherPackages)) {
                    return@getOrPut false to referenceScreenMa
                }
                val isLauncher = launcherAppMap.containsKey(pkg)
                val appInfo = resolveApplicationInfo(pm, pkg)
                val isPureSystem = if (appInfo != null) {
                    (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                        (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0 &&
                        !isLauncher
                } else {
                    pkg.startsWith("com.android.") || pkg.startsWith("com.miui.") || pkg.startsWith("com.xiaomi.") || pkg == "android"
                }
                if (isPureSystem && !isLauncher) {
                    false to referenceScreenMa
                } else {
                    val (_, mult) = resolveCategoryAndMultiplier(pkg, appInfo, isPureSystem)
                    val appMa = (referenceScreenMa * mult).roundToInt().coerceIn(190, 680)
                    true to appMa
                }
            }
        }

        // Primary 7-day screen time pass: exact non-overlapping UsageEvents across [sevenDaysStart, nowMs]
        try {
            val events = usageStatsManager.queryEvents(sevenDaysStart, nowMs)
            val event = UsageEvents.Event()
            var currentFgPkg: String? = null
            var currentFgStartTs: Long = sevenDaysStart
            val currentFgClasses = HashSet<String>()
            var isScreenInteractive = true

            fun attributeIntervalToDaySlots(pkg: String, fromTs: Long, toTs: Long) {
                if (!isScreenInteractive || toTs <= fromTs) return
                val (eligible, appMa) = getEligibilityAndMa(pkg)
                if (!eligible) return
                val clampedStart = max(fromTs, sevenDaysStart)
                val clampedEnd = minOf(toTs, nowMs)
                if (clampedEnd <= clampedStart || (clampedEnd - clampedStart) > 4 * 3_600_000L) return

                for (slot in slots) {
                    val overlapStart = max(clampedStart, slot.startMs)
                    val overlapEnd = minOf(clampedEnd, slot.endMs)
                    if (overlapEnd > overlapStart) {
                        val deltaMs = overlapEnd - overlapStart
                        val maxDayCap = (slot.endMs - slot.startMs).coerceAtLeast(60_000L)
                        val prevMs = slot.totalScreenMs
                        val nextMs = (prevMs + deltaMs).coerceAtMost(maxDayCap)
                        val addedMs = (nextMs - prevMs).coerceAtLeast(0L)
                        slot.totalScreenMs = nextMs
                        if (addedMs > 0L) {
                            slot.totalDrainMah += (addedMs / 3_600_000f) * appMa
                        }
                    }
                }
            }

            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                val pkg = event.packageName ?: continue
                val cls = event.className?.takeIf { it.isNotBlank() } ?: "__main__"
                val ts = event.timeStamp.coerceIn(sevenDaysStart, nowMs)

                when (event.eventType) {
                    UsageEvents.Event.SCREEN_INTERACTIVE -> {
                        isScreenInteractive = true
                        currentFgStartTs = ts
                    }
                    UsageEvents.Event.SCREEN_NON_INTERACTIVE,
                    UsageEvents.Event.KEYGUARD_SHOWN,
                    UsageEvents.Event.DEVICE_SHUTDOWN -> {
                        val activePkg = currentFgPkg
                        if (activePkg != null) {
                            attributeIntervalToDaySlots(activePkg, currentFgStartTs, ts)
                        }
                        if (event.eventType == UsageEvents.Event.SCREEN_NON_INTERACTIVE ||
                            event.eventType == UsageEvents.Event.DEVICE_SHUTDOWN
                        ) {
                            isScreenInteractive = false
                        }
                        currentFgPkg = null
                        currentFgClasses.clear()
                    }
                    UsageEvents.Event.ACTIVITY_RESUMED,
                    UsageEvents.Event.MOVE_TO_FOREGROUND -> {
                        isScreenInteractive = true
                        if (currentFgPkg != null && currentFgPkg != pkg) {
                            attributeIntervalToDaySlots(currentFgPkg!!, currentFgStartTs, ts)
                            currentFgClasses.clear()
                            currentFgPkg = pkg
                            currentFgStartTs = ts
                            currentFgClasses.add(cls)
                        } else if (currentFgPkg == null) {
                            currentFgPkg = pkg
                            currentFgStartTs = ts
                            currentFgClasses.clear()
                            currentFgClasses.add(cls)
                        } else {
                            attributeIntervalToDaySlots(pkg, currentFgStartTs, ts)
                            currentFgStartTs = ts
                            currentFgClasses.add(cls)
                        }
                    }
                    UsageEvents.Event.ACTIVITY_PAUSED,
                    UsageEvents.Event.ACTIVITY_STOPPED,
                    UsageEvents.Event.MOVE_TO_BACKGROUND -> {
                        if (currentFgPkg == pkg) {
                            attributeIntervalToDaySlots(pkg, currentFgStartTs, ts)
                            currentFgStartTs = ts
                            currentFgClasses.remove(cls)
                            if (currentFgClasses.isEmpty()) {
                                currentFgPkg = null
                            }
                        }
                    }
                }
            }

            if (currentFgPkg != null && isScreenInteractive && nowMs > currentFgStartTs) {
                val tailEnd = minOf(nowMs, currentFgStartTs + 20 * 60_000L)
                attributeIntervalToDaySlots(currentFgPkg!!, currentFgStartTs, tailEnd)
            }
        } catch (_: Throwable) {
        }

        // Supplement older days (days 0..5) ONLY if raw UsageEvents were already pruned by the OS for that older day,
        // and strictly reject any multi-day/weekly/monthly UsageStats buckets (bucketSpan > 30h).
        try {
            val emptyOlderSlots = slots.filter { !it.isToday && it.totalScreenMs < 30_000L }
            if (emptyOlderSlots.isNotEmpty()) {
                val stats = usageStatsManager.queryUsageStats(
                    UsageStatsManager.INTERVAL_DAILY,
                    sevenDaysStart,
                    nowMs
                ) ?: emptyList()

                val seenBucketKeys = HashSet<String>()
                for (stat in stats) {
                    val pkg = stat.packageName ?: continue
                    val bucketSpan = stat.lastTimeStamp - stat.firstTimeStamp
                    if (bucketSpan <= 0L || bucketSpan > 30 * 3_600_000L) continue

                    val fgMs = stat.totalTimeInForeground
                    if (fgMs < 5_000L) continue

                    val (eligible, appMa) = getEligibilityAndMa(pkg)
                    if (!eligible) continue

                    val bucketKey = "$pkg:${stat.firstTimeStamp}"
                    if (!seenBucketKeys.add(bucketKey)) continue

                    val midpointTs = ((stat.firstTimeStamp + stat.lastTimeStamp) / 2L).coerceIn(sevenDaysStart, nowMs)
                    val targetSlot = emptyOlderSlots.firstOrNull { midpointTs in it.startMs..it.endMs }
                    if (targetSlot != null) {
                        val maxDayCap = (targetSlot.endMs - targetSlot.startMs).coerceAtLeast(60_000L)
                        val prevScreenMs = targetSlot.totalScreenMs
                        val newScreenMs = (prevScreenMs + fgMs).coerceAtMost(minOf(14 * 3_600_000L, maxDayCap))
                        val addedMs = (newScreenMs - prevScreenMs).coerceAtLeast(0L)
                        targetSlot.totalScreenMs = newScreenMs
                        if (addedMs > 0L) {
                            targetSlot.totalDrainMah += (addedMs / 3_600_000f) * appMa
                        }
                    }
                }
            }
        } catch (_: Throwable) {
        }

        // Ensure Today's bar (index 6) matches todayMeasuredScreenTimeMs & todayMeasuredDrainMah when Today is active
        val todaySlot = slots.lastOrNull()
        if (todaySlot != null && todayMeasuredScreenTimeMs > 0L) {
            todaySlot.totalScreenMs = todayMeasuredScreenTimeMs
            if (todayMeasuredDrainMah > 0f) {
                todaySlot.totalDrainMah = todayMeasuredDrainMah
            } else {
                todaySlot.totalDrainMah = (todayMeasuredScreenTimeMs / 3_600_000f) * referenceScreenMa
            }
        }

        val defaultHourlyPctRate = ((referenceScreenMa.toFloat() / safeCapacityMah.toFloat()) * 100f).coerceIn(4.0f, 18.0f)

        return slots.map { slot ->
            val hours = (slot.totalScreenMs / 3_600_000f).coerceIn(0f, 24f)
            val drainMah = if (slot.totalDrainMah > 0f) {
                slot.totalDrainMah
            } else if (hours > 0f) {
                hours * referenceScreenMa
            } else {
                0f
            }
            val batteryPctUsed = ((drainMah / safeCapacityMah.toFloat()) * 100f).coerceIn(0f, 150f)
            val drainRatePctPerHour = if (hours >= 0.05f) {
                (batteryPctUsed / hours).coerceIn(2.5f, 35.0f)
            } else if (hours > 0f) {
                defaultHourlyPctRate
            } else {
                0f
            }

            DailyScreenTimeBar(
                dayLetter = slot.letter,
                dayLabel = slot.label,
                dateTitle = slot.dateTitle,
                screenTimeMs = slot.totalScreenMs,
                screenTimeHours = hours,
                formattedDuration = formatDuration(slot.totalScreenMs),
                estimatedDrainMah = drainMah,
                batteryPercentUsed = batteryPctUsed,
                drainRatePercentPerHour = drainRatePctPerHour,
                isToday = slot.isToday
            )
        }
    }

    private fun resolveHomeLauncherPackages(pm: PackageManager): Set<String> {
        val now = System.currentTimeMillis()
        if (cachedHomePackages.isNotEmpty() && (now - lastMetadataCacheTimeMs) < 300_000L) {
            return cachedHomePackages
        }
        val homePkgs = HashSet<String>()
        try {
            val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
            }
            val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(homeIntent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(homeIntent, 0)
            }
            for (ri in resolveInfos) {
                val pkg = ri.activityInfo?.packageName
                if (!pkg.isNullOrBlank()) {
                    homePkgs.add(pkg)
                }
            }
        } catch (_: Throwable) {
        }
        if (homePkgs.isNotEmpty()) {
            cachedHomePackages = homePkgs
        }
        return homePkgs
    }

    private fun isExcludedHomeOrLockscreenPackage(pkg: String, homeLauncherPackages: Set<String>): Boolean {
        if (homeLauncherPackages.contains(pkg)) return true
        val lower = pkg.lowercase(Locale.US)
        return lower == "com.android.systemui" ||
            lower == "com.miui.home" ||
            lower == "com.sec.android.app.launcher" ||
            lower == "com.google.android.apps.nexuslauncher" ||
            lower == "com.android.launcher" ||
            lower == "com.android.launcher3" ||
            lower == "com.huawei.android.launcher" ||
            lower == "com.oppo.launcher" ||
            lower == "com.bbk.launcher2" ||
            lower == "com.android.permissioncontroller" ||
            lower == "com.google.android.permissioncontroller"
    }

    private fun resolveApplicationInfo(pm: PackageManager, pkg: String): ApplicationInfo? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0L))
            } else {
                pm.getApplicationInfo(pkg, 0)
            }
        } catch (_: Throwable) {
            try {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(pkg, PackageManager.MATCH_UNINSTALLED_PACKAGES)
            } catch (_: Throwable) {
                null
            }
        }
    }

    private fun buildLauncherMetadataCache(pm: PackageManager): Map<String, String> {
        val now = System.currentTimeMillis()
        if (cachedLauncherLabels.isNotEmpty() && (now - lastMetadataCacheTimeMs) < 300_000L) {
            return cachedLauncherLabels
        }
        val result = mutableMapOf<String, String>()
        try {
            val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(mainIntent, 0)
            }
            for (ri in resolveInfos) {
                val pkg = ri.activityInfo?.packageName ?: continue
                if (!result.containsKey(pkg)) {
                    val label = try { ri.loadLabel(pm).toString() } catch (_: Throwable) { "" }
                    if (label.isNotBlank()) {
                        result[pkg] = label
                    }
                }
            }
        } catch (_: Throwable) {
        }
        if (result.isNotEmpty()) {
            cachedLauncherLabels = result
            lastMetadataCacheTimeMs = now
        }
        return result
    }

    private fun resolveCategoryAndMultiplier(
        pkg: String,
        appInfo: ApplicationInfo?,
        isSystem: Boolean
    ): Pair<String, Float> {
        val lower = pkg.lowercase(Locale.US)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && appInfo != null) {
            when (appInfo.category) {
                ApplicationInfo.CATEGORY_GAME -> return "Gaming (High GPU/CPU)" to 1.65f
                ApplicationInfo.CATEGORY_VIDEO -> return "Video & Streaming" to 1.32f
                ApplicationInfo.CATEGORY_IMAGE -> return "Camera & Media" to 1.38f
                ApplicationInfo.CATEGORY_SOCIAL -> return "Social & Feeds" to 1.24f
                ApplicationInfo.CATEGORY_MAPS -> return "Navigation & GPS" to 1.45f
                ApplicationInfo.CATEGORY_AUDIO -> return "Audio & Music" to 0.92f
                ApplicationInfo.CATEGORY_PRODUCTIVITY -> return "Productivity" to 0.95f
                ApplicationInfo.CATEGORY_NEWS -> return "News & Reading" to 0.96f
            }
        }
        return when {
            lower.contains("game") || lower.contains("pubg") || lower.contains("genshin") ||
                lower.contains("roblox") || lower.contains("minecraft") -> "Gaming (High GPU/CPU)" to 1.65f
            lower.contains("youtube") || lower.contains("tiktok") || lower.contains("musically") ||
                lower.contains("netflix") || lower.contains("twitch") -> "Video & Streaming" to 1.34f
            lower.contains("instagram") || lower.contains("facebook") || lower.contains("snapchat") ||
                lower.contains("twitter") || lower.contains("reddit") || lower.contains("whatsapp") ||
                lower.contains("telegram") || lower.contains("discord") -> "Social & Messaging" to 1.25f
            lower.contains("camera") || lower.contains("Maps") || lower.contains("maps") -> "Camera / GPS" to 1.48f
            lower.contains("chrome") || lower.contains("browser") || lower.contains("firefox") -> "Web Browser" to 1.15f
            isSystem -> "Android System" to 0.88f
            else -> "Application" to 1.08f
        }
    }

    private fun formatPackageFallbackName(packageName: String): String {
        val segments = packageName.split('.').filter {
            it.isNotBlank() && it !in listOf("com", "org", "net", "io", "android", "google", "app", "apps")
        }
        val best = segments.lastOrNull() ?: packageName.substringAfterLast('.')
        return best.replace('_', ' ').replaceFirstChar {
            if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString()
        }
    }

    /**
     * Reconstructs exact OS-recorded Screen-On and Screen-Off durations within [startWallMs, endWallMs]
     * using UsageEvents (SCREEN_INTERACTIVE / SCREEN_NON_INTERACTIVE / DEVICE_SHUTDOWN).
     * Returns null when Usage Access is not granted or when no events are available.
     */
    fun querySessionScreenDurations(
        context: Context,
        startWallMs: Long,
        endWallMs: Long = System.currentTimeMillis()
    ): Pair<Long, Long>? {
        if (endWallMs <= startWallMs + 1_000L) return null
        if (!hasUsageStatsPermission(context)) return null
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return null
        return try {
            val lookbackStart = (startWallMs - 12L * 3_600_000L).coerceAtLeast(0L)
            val events = usm.queryEvents(lookbackStart, endWallMs)
            val event = UsageEvents.Event()
            var hasAnyScreenEvent = false
            var isScreenOn = false
            var lastTs = startWallMs
            var screenOnMs = 0L
            var screenOffMs = 0L

            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                val ts = event.timeStamp
                val type = event.eventType
                if (ts < startWallMs) {
                    when (type) {
                        UsageEvents.Event.SCREEN_INTERACTIVE -> {
                            hasAnyScreenEvent = true
                            isScreenOn = true
                        }
                        UsageEvents.Event.SCREEN_NON_INTERACTIVE,
                        UsageEvents.Event.DEVICE_SHUTDOWN -> {
                            hasAnyScreenEvent = true
                            isScreenOn = false
                        }
                        UsageEvents.Event.ACTIVITY_RESUMED,
                        UsageEvents.Event.MOVE_TO_FOREGROUND -> {
                            isScreenOn = true
                        }
                    }
                    continue
                }
                if (ts > endWallMs) break
                val delta = (ts - lastTs).coerceAtLeast(0L)
                if (delta > 0L) {
                    if (isScreenOn) screenOnMs += delta else screenOffMs += delta
                }
                lastTs = ts
                when (type) {
                    UsageEvents.Event.SCREEN_INTERACTIVE -> {
                        hasAnyScreenEvent = true
                        isScreenOn = true
                    }
                    UsageEvents.Event.SCREEN_NON_INTERACTIVE,
                    UsageEvents.Event.DEVICE_SHUTDOWN -> {
                        hasAnyScreenEvent = true
                        isScreenOn = false
                    }
                    UsageEvents.Event.ACTIVITY_RESUMED,
                    UsageEvents.Event.MOVE_TO_FOREGROUND -> {
                        hasAnyScreenEvent = true
                        isScreenOn = true
                    }
                }
            }

            if (!hasAnyScreenEvent) return null
            val finalDelta = (endWallMs - lastTs).coerceAtLeast(0L)
            if (finalDelta > 0L) {
                if (isScreenOn) screenOnMs += finalDelta else screenOffMs += finalDelta
            }
            val totalWindow = (endWallMs - startWallMs).coerceAtLeast(1L)
            screenOnMs.coerceIn(0L, totalWindow) to screenOffMs.coerceIn(0L, totalWindow)
        } catch (_: Throwable) {
            null
        }
    }

    fun formatDuration(millis: Long): String {
        if (millis <= 0L) return "0m"
        val totalSeconds = millis / 1000L
        if (totalSeconds < 60L) return "${totalSeconds}s"
        val totalMins = totalSeconds / 60L
        val hours = totalMins / 60L
        val mins = totalMins % 60L
        return when {
            hours > 0L && mins > 0L -> "${hours}h ${mins}m"
            hours > 0L -> "${hours}h"
            else -> "${mins}m"
        }
    }
}
