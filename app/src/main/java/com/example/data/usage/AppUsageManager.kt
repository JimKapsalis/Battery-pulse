package com.example.data.usage

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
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
    val screenTimeMs: Long,
    val screenTimeHours: Float,
    val formattedDuration: String,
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
        val startTime = when (timeRange) {
            UsageTimeRange.TODAY -> {
                val midnightMs = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                // If it's right after midnight (< 1 hour into the new day), include last 6 hours so Today is never blank
                if (endTime - midnightMs < 3_600_000L) {
                    endTime - 6L * 3_600_000L
                } else {
                    midnightMs
                }
            }
            UsageTimeRange.LAST_24_HOURS -> endTime - 24L * 60L * 60L * 1000L
            UsageTimeRange.LAST_7_DAYS -> endTime - 7L * 24L * 60L * 60L * 1000L
        }

        val maxWindowMs = (endTime - startTime).coerceAtLeast(60_000L)
        val packageUsageMap = mutableMapOf<String, RawPackageUsage>()

        // 1. High-precision UsageEvents stream calculation for [startTime, endTime]
        var hasProcessedUsageEvents = false
        try {
            val events = usageStatsManager.queryEvents(startTime - 1_800_000L, endTime)
            val event = UsageEvents.Event()
            val activeResumeMap = mutableMapOf<String, Long>()
            val activeFgServiceMap = mutableMapOf<String, Long>()

            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                val pkg = event.packageName ?: continue
                val rawTs = event.timeStamp
                val ts = rawTs.coerceIn(startTime, endTime)

                when (event.eventType) {
                    UsageEvents.Event.ACTIVITY_RESUMED,
                    UsageEvents.Event.MOVE_TO_FOREGROUND -> {
                        hasProcessedUsageEvents = true
                        // Close any other package that was previously in the foreground
                        val previouslyOpen = activeResumeMap.entries.filter { it.key != pkg }.toList()
                        for ((otherPkg, otherResumeTs) in previouslyOpen) {
                            activeResumeMap.remove(otherPkg)
                            if (ts > otherResumeTs) {
                                val delta = (ts - otherResumeTs).coerceAtMost(4 * 3600_000L)
                                val otherEntry = packageUsageMap.getOrPut(otherPkg) { RawPackageUsage() }
                                otherEntry.foregroundMs += delta
                                if (ts > otherEntry.lastTimeUsedMs) otherEntry.lastTimeUsedMs = ts
                            }
                        }

                        val entry = packageUsageMap.getOrPut(pkg) { RawPackageUsage() }
                        if (rawTs >= startTime) {
                            entry.launchCount += 1
                        }
                        if (ts > entry.lastTimeUsedMs) entry.lastTimeUsedMs = ts
                        if (!activeResumeMap.containsKey(pkg)) {
                            activeResumeMap[pkg] = ts
                        }
                    }
                    UsageEvents.Event.ACTIVITY_PAUSED,
                    UsageEvents.Event.ACTIVITY_STOPPED,
                    UsageEvents.Event.MOVE_TO_BACKGROUND -> {
                        val resumeTs = activeResumeMap.remove(pkg)
                        if (resumeTs != null && ts > resumeTs) {
                            val delta = (ts - resumeTs).coerceAtMost(4 * 3600_000L)
                            val entry = packageUsageMap.getOrPut(pkg) { RawPackageUsage() }
                            entry.foregroundMs += delta
                            if (ts > entry.lastTimeUsedMs) entry.lastTimeUsedMs = ts
                        }
                    }
                    UsageEvents.Event.SCREEN_NON_INTERACTIVE,
                    UsageEvents.Event.KEYGUARD_SHOWN -> {
                        val openEntries = activeResumeMap.entries.toList()
                        activeResumeMap.clear()
                        for ((openPkg, resumeTs) in openEntries) {
                            if (ts > resumeTs) {
                                val delta = (ts - resumeTs).coerceAtMost(4 * 3600_000L)
                                val entry = packageUsageMap.getOrPut(openPkg) { RawPackageUsage() }
                                entry.foregroundMs += delta
                                if (ts > entry.lastTimeUsedMs) entry.lastTimeUsedMs = ts
                            }
                        }
                    }
                    UsageEvents.Event.FOREGROUND_SERVICE_START -> {
                        activeFgServiceMap[pkg] = ts
                        val entry = packageUsageMap.getOrPut(pkg) { RawPackageUsage() }
                        if (ts > entry.lastTimeUsedMs) entry.lastTimeUsedMs = ts
                    }
                    UsageEvents.Event.FOREGROUND_SERVICE_STOP -> {
                        val serviceStart = activeFgServiceMap.remove(pkg)
                        if (serviceStart != null && ts > serviceStart) {
                            val delta = (ts - serviceStart).coerceAtMost(12 * 3600_000L)
                            val entry = packageUsageMap.getOrPut(pkg) { RawPackageUsage() }
                            entry.backgroundServiceMs += delta
                            if (ts > entry.lastTimeUsedMs) entry.lastTimeUsedMs = ts
                        }
                    }
                }
            }

            // Close only the single most recently resumed activity at endTime (capped to 30m if still active now)
            val currentOpenEntry = activeResumeMap.entries.maxByOrNull { it.value }
            if (currentOpenEntry != null && endTime > currentOpenEntry.value) {
                val delta = (endTime - currentOpenEntry.value).coerceAtMost(30 * 60_000L)
                val entry = packageUsageMap.getOrPut(currentOpenEntry.key) { RawPackageUsage() }
                entry.foregroundMs += delta
                entry.lastTimeUsedMs = max(entry.lastTimeUsedMs, endTime)
            }
            for ((pkg, serviceStart) in activeFgServiceMap) {
                if (endTime > serviceStart) {
                    val delta = (endTime - serviceStart).coerceAtMost(4 * 3600_000L)
                    val entry = packageUsageMap.getOrPut(pkg) { RawPackageUsage() }
                    entry.backgroundServiceMs += delta
                    entry.lastTimeUsedMs = max(entry.lastTimeUsedMs, endTime)
                }
            }
        } catch (_: Throwable) {
        }

        // 2. Supplement with queryUsageStats(INTERVAL_DAILY, startTime, endTime) accurately scoped to [startTime, endTime]
        try {
            val dailyStats = usageStatsManager.queryUsageStats(
                UsageStatsManager.INTERVAL_DAILY,
                startTime,
                endTime
            ) ?: emptyList()

            // Deduplicate daily buckets by (packageName, firstTimeStamp) and sum across buckets in [startTime, endTime]
            val seenBuckets = HashSet<String>()
            val bucketFgSumMap = mutableMapOf<String, Long>()
            val bucketBgSumMap = mutableMapOf<String, Long>()
            val bucketLastUsedMap = mutableMapOf<String, Long>()

            for (stat in dailyStats) {
                val pkg = stat.packageName ?: continue
                val bucketEnd = max(stat.lastTimeUsed, stat.lastTimeStamp)
                if (bucketEnd < startTime) continue

                val bucketKey = "$pkg:${stat.firstTimeStamp}"
                if (!seenBuckets.add(bucketKey)) continue

                // If a daily bucket started before startTime, scale it proportionally to the overlap inside [startTime, endTime]
                val bucketSpan = (stat.lastTimeStamp - stat.firstTimeStamp).coerceAtLeast(1L)
                val overlapStart = max(stat.firstTimeStamp, startTime)
                val overlapEnd = minOf(max(stat.lastTimeStamp, bucketEnd), endTime)
                val overlapRatio = if (stat.firstTimeStamp < startTime && overlapEnd > overlapStart) {
                    ((overlapEnd - overlapStart).toFloat() / bucketSpan.toFloat()).coerceIn(0.15f, 1.0f)
                } else {
                    1.0f
                }

                val fgMs = (stat.totalTimeInForeground * overlapRatio).toLong().coerceIn(0L, maxWindowMs)
                val bgServiceMs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    (stat.totalTimeForegroundServiceUsed * overlapRatio).toLong().coerceIn(0L, maxWindowMs)
                } else 0L

                if (fgMs > 500L || bgServiceMs > 500L) {
                    bucketFgSumMap[pkg] = ((bucketFgSumMap[pkg] ?: 0L) + fgMs).coerceAtMost(maxWindowMs)
                    bucketBgSumMap[pkg] = ((bucketBgSumMap[pkg] ?: 0L) + bgServiceMs).coerceAtMost(maxWindowMs)
                    bucketLastUsedMap[pkg] = max(bucketLastUsedMap[pkg] ?: 0L, bucketEnd)
                }
            }

            for ((pkg, bucketFgMs) in bucketFgSumMap) {
                val entry = packageUsageMap.getOrPut(pkg) { RawPackageUsage() }
                // For 7-day range (where raw UsageEvents may be pruned for older days) or if UsageEvents had no data for this pkg, merge bucket sum
                if (!hasProcessedUsageEvents || timeRange == UsageTimeRange.LAST_7_DAYS || entry.foregroundMs == 0L) {
                    entry.foregroundMs = max(entry.foregroundMs, bucketFgMs)
                }
                val bgMs = bucketBgSumMap[pkg] ?: 0L
                if (entry.backgroundServiceMs == 0L && bgMs > 0L) {
                    entry.backgroundServiceMs = bgMs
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

        // 3. Always include any real live telemetry recorded during the current session
        for ((pkg, liveAcc) in liveAppTelemetry) {
            if (liveAcc.lastSampleTimeMs >= startTime && liveAcc.accumulatedForegroundMs > 0L) {
                val entry = packageUsageMap.getOrPut(pkg) { RawPackageUsage() }
                if (entry.foregroundMs < liveAcc.accumulatedForegroundMs) {
                    entry.foregroundMs = liveAcc.accumulatedForegroundMs
                }
                if (entry.launchCount == 0) entry.launchCount = 1
                entry.lastTimeUsedMs = max(entry.lastTimeUsedMs, liveAcc.lastSampleTimeMs)
            }
        }

        // Pre-build a fallback label/icon map from Launcher intents so we know which apps are user-facing
        val launcherAppMap = buildLauncherMetadataCache(pm)

        // Include apps that actually ran in the foreground (screen-on usage >= 5s)
        // Exclude headless OEM system daemons (e.g. Xiaomi HyperAI Engine, Mi Connect, Earphones) that have 0m active screen time
        val activePackages = packageUsageMap.filter { (pkg, raw) ->
            val isLauncherApp = launcherAppMap.containsKey(pkg)
            val appInfo = resolveApplicationInfo(pm, pkg)
            val isPureSystem = if (appInfo != null) {
                (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                    (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0 &&
                    !isLauncherApp
            } else {
                pkg.startsWith("com.android.") || pkg.startsWith("com.miui.") || pkg.startsWith("com.xiaomi.") || pkg == "android"
            }
            raw.foregroundMs >= 5_000L && (!isPureSystem || isLauncherApp || raw.foregroundMs >= 60_000L)
        }

        val totalScreenTimeMs = activePackages.values.sumOf { it.foregroundMs }
        val totalBackgroundTimeMs = activePackages.values.sumOf { it.backgroundServiceMs }

        // Baseline hardware discharge current (calibrated from live device sensor)
        val baseDeviceMa = abs(liveDeviceDischargeMa).coerceIn(220, 1200)
        val safeCapacityMah = designCapacityMah.coerceAtLeast(1500)

        val rawItems = activePackages.map { (pkg, raw) ->
            val appInfo = resolveApplicationInfo(pm, pkg)
            val label = when {
                appInfo != null -> try {
                    pm.getApplicationLabel(appInfo).toString().takeIf { it.isNotBlank() }
                } catch (_: Throwable) { null }
                else -> null
            } ?: launcherAppMap[pkg]?.first ?: formatPackageFallbackName(pkg)

            val icon = when {
                appInfo != null -> try { pm.getApplicationIcon(appInfo) } catch (_: Throwable) { null }
                else -> null
            } ?: launcherAppMap[pkg]?.second

            val isSystem = if (appInfo != null) {
                (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                    (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0 &&
                    !launcherAppMap.containsKey(pkg)
            } else {
                pkg.startsWith("com.android.") || pkg == "android"
            }

            val (categoryLabel, categoryMultiplier) = resolveCategoryAndMultiplier(pkg, appInfo, isSystem)

            val liveAcc = liveAppTelemetry[pkg]
            val hasLiveSamples = liveAcc != null && liveAcc.sampleCount >= 2

            // Active foreground current draw (mA) for this app (calibrated around typical 280–650 mA screen-on draw)
            val referenceScreenMa = baseDeviceMa.coerceIn(240, 520)
            val appForegroundMa = if (hasLiveSamples && liveAcc != null) {
                (liveAcc.sumCurrentMa / liveAcc.sampleCount).toInt().coerceIn(140, 1400)
            } else {
                (referenceScreenMa * categoryMultiplier).roundToInt().coerceIn(160, 920)
            }

            // Foreground screen-on drain (mAh) + light background contribution if the app also ran a service
            val fgHours = raw.foregroundMs / 3_600_000f
            val effectiveBgHours = (raw.backgroundServiceMs / 3_600_000f).coerceAtMost(fgHours * 1.5f + 0.5f)
            val appBackgroundMa = (appForegroundMa * 0.05f).roundToInt().coerceIn(6, 28)

            val fgDrainMah = fgHours * appForegroundMa
            val bgDrainMah = effectiveBgHours * appBackgroundMa
            val launchSpikeMah = (raw.launchCount.coerceAtMost(120) * 0.15f)

            val totalAppDrainMah = (fgDrainMah + bgDrainMah + launchSpikeMah).coerceAtLeast(0.2f)
            val batteryPctUsed = ((totalAppDrainMah / safeCapacityMah.toFloat()) * 100f).coerceIn(0.01f, 100f)

            val avgVoltageV = if (hasLiveSamples && liveAcc != null) {
                (liveAcc.sumVoltageMv.toFloat() / liveAcc.sampleCount) / 1000f
            } else {
                (liveVoltageMv.coerceIn(3400, 4450)) / 1000f
            }
            val effectiveAvgMa = appForegroundMa
            val avgWatts = (effectiveAvgMa / 1000f) * avgVoltageV

            val isHighBg = bgDrainMah >= 12f && raw.backgroundServiceMs >= 15 * 60_000L

            val drainCause = when {
                effectiveAvgMa >= 520 -> "Heavy Power Draw ($effectiveAvgMa mA)"
                isHighBg -> "Foreground + Background Service"
                raw.launchCount >= 20 -> "Frequent Wakeups (${raw.launchCount}×)"
                else -> "Active Foreground Usage"
            }

            AppBatteryUsageItem(
                packageName = pkg,
                appLabel = label,
                categoryLabel = categoryLabel,
                foregroundTimeMs = raw.foregroundMs,
                backgroundServiceTimeMs = raw.backgroundServiceMs,
                formattedTime = formatDuration(raw.foregroundMs),
                formattedBackgroundTime = formatDuration(raw.backgroundServiceMs),
                estimatedDrainMah = totalAppDrainMah,
                foregroundDrainMah = fgDrainMah,
                backgroundDrainMah = bgDrainMah,
                batteryPercentConsumed = batteryPctUsed,
                usagePercentage = 0f, // Populated below once sum is known
                avgCurrentMa = effectiveAvgMa,
                avgPowerWatts = avgWatts,
                launchCount = raw.launchCount.coerceAtLeast(1),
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
            todayMeasuredScreenTimeMs = if (timeRange == UsageTimeRange.TODAY) totalScreenTimeMs else 0L,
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
        launcherAppMap: Map<String, Pair<String, Drawable?>>,
        todayMeasuredScreenTimeMs: Long,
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

        // Build 7 calendar day windows ending today [dayStartMs, dayEndMs]
        data class DaySlot(
            val index: Int,
            val startMs: Long,
            val endMs: Long,
            val letter: String,
            val label: String,
            val isToday: Boolean,
            var totalScreenMs: Long = 0L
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
            DaySlot(
                index = idx,
                startMs = start,
                endMs = end,
                letter = letter,
                label = if (daysAgo == 0) "Today" else label,
                isToday = daysAgo == 0
            )
        }

        try {
            val sevenDaysStart = slots.first().startMs
            val stats = usageStatsManager.queryUsageStats(
                UsageStatsManager.INTERVAL_DAILY,
                sevenDaysStart,
                nowMs
            ) ?: emptyList()

            val seenBucketKeys = HashSet<String>()
            for (stat in stats) {
                val pkg = stat.packageName ?: continue
                val fgMs = stat.totalTimeInForeground
                if (fgMs < 5_000L) continue

                val isLauncher = launcherAppMap.containsKey(pkg)
                val appInfo = resolveApplicationInfo(pm, pkg)
                val isPureSystem = if (appInfo != null) {
                    (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                        (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0 &&
                        !isLauncher
                } else {
                    pkg.startsWith("com.android.") || pkg.startsWith("com.miui.") || pkg.startsWith("com.xiaomi.") || pkg == "android"
                }
                if (isPureSystem && !isLauncher) continue

                val bucketKey = "$pkg:${stat.firstTimeStamp}"
                if (!seenBucketKeys.add(bucketKey)) continue

                // Assign bucket to the day slot containing the midpoint or lastTimeUsed
                val anchorTs = if (stat.lastTimeUsed in sevenDaysStart..nowMs) {
                    stat.lastTimeUsed
                } else {
                    ((stat.firstTimeStamp + stat.lastTimeStamp) / 2L).coerceIn(sevenDaysStart, nowMs)
                }
                val targetSlot = slots.firstOrNull { anchorTs in it.startMs..it.endMs }
                if (targetSlot != null) {
                    targetSlot.totalScreenMs = (targetSlot.totalScreenMs + fgMs).coerceAtMost(16 * 3_600_000L)
                }
            }
        } catch (_: Throwable) {
        }

        // Ensure today's bar matches todayMeasuredScreenTimeMs if UsageEvents measured it
        val todaySlot = slots.lastOrNull()
        if (todaySlot != null && todayMeasuredScreenTimeMs > 0L) {
            todaySlot.totalScreenMs = todayMeasuredScreenTimeMs
        }

        return slots.map { slot ->
            val hours = (slot.totalScreenMs / 3_600_000f).coerceIn(0f, 24f)
            DailyScreenTimeBar(
                dayLetter = slot.letter,
                dayLabel = slot.label,
                screenTimeMs = slot.totalScreenMs,
                screenTimeHours = hours,
                formattedDuration = formatDuration(slot.totalScreenMs),
                isToday = slot.isToday
            )
        }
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

    private fun buildLauncherMetadataCache(pm: PackageManager): Map<String, Pair<String, Drawable?>> {
        val result = mutableMapOf<String, Pair<String, Drawable?>>()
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
                    val icon = try { ri.loadIcon(pm) } catch (_: Throwable) { null }
                    if (label.isNotBlank()) {
                        result[pkg] = label to icon
                    }
                }
            }
        } catch (_: Throwable) {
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
