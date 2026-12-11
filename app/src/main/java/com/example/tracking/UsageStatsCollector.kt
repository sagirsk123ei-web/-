package com.example.tracking

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import com.example.util.TimeFormatters
import java.util.Locale

data class DiscoveredPackage(
    val packageName: String,
    val appName: String,
    val isSystemApp: Boolean,
    val isHiddenFromLauncher: Boolean,
    val versionName: String?,
    val versionCode: Long,
    val firstInstallTime: Long?,
    val lastUpdateTime: Long?,
    val iconLoader: () -> Drawable?
)

data class SystemDailyBucket(
    val packageName: String,
    val dateKey: String,
    val totalTimeMs: Long,
    val firstUsedAt: Long?,
    val lastUsedAt: Long?
)

data class CollectedEventsResult(
    val events: List<RawUsageEvent>,
    val latestEventTimestampMs: Long
)

/**
 * Interfaces directly with Android's PackageManager and UsageStatsManager using official APIs.
 * Combines declared <queries> intent filters with getInstalledPackages(MATCH_ALL) so system and
 * non-launcher apps are detected wherever Android's package visibility rules allow.
 */
class UsageStatsCollector(context: Context) {

    private val appContext = context.applicationContext
    private val pm: PackageManager = appContext.packageManager
    private val usageStatsManager: UsageStatsManager? =
        appContext.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager

    fun collectVisibleInstalledPackages(): Map<String, DiscoveredPackage> {
        val launcherPackages = queryLauncherPackages()
        val packageInfoMap = LinkedHashMap<String, PackageInfo>()

        val installedList = queryInstalledPackagesSafely()
        for (info in installedList) {
            packageInfoMap[info.packageName] = info
        }

        // Supplement with explicit intent queries declared in AndroidManifest <queries>.
        val supplementaryNames = querySupplementaryPackages() + launcherPackages
        for (pkg in supplementaryNames) {
            if (pkg !in packageInfoMap) {
                getPackageInfoSafely(pkg)?.let { packageInfoMap[pkg] = it }
            }
        }

        val discovered = LinkedHashMap<String, DiscoveredPackage>(packageInfoMap.size)
        for ((pkg, pkgInfo) in packageInfoMap) {
            toDiscoveredPackage(pkgInfo, launcherPackages)?.let { discovered[pkg] = it }
        }
        return discovered
    }

    fun inspectSinglePackage(packageName: String): DiscoveredPackage? {
        val pkgInfo = getPackageInfoSafely(packageName) ?: return null
        val launcherPackages = queryLauncherPackages()
        return toDiscoveredPackage(pkgInfo, launcherPackages)
    }

    fun queryUsageEvents(startTimeMs: Long, endTimeMs: Long): CollectedEventsResult {
        val manager = usageStatsManager ?: return CollectedEventsResult(emptyList(), 0L)
        if (endTimeMs <= startTimeMs) return CollectedEventsResult(emptyList(), 0L)

        val rawList = mutableListOf<RawUsageEvent>()
        var latestTs = 0L

        runCatching {
            val usageEvents = manager.queryEvents(startTimeMs, endTimeMs)
            val holder = UsageEvents.Event()
            while (usageEvents.hasNextEvent()) {
                usageEvents.getNextEvent(holder)
                val type = holder.eventType
                if (isTrackedEventType(type)) {
                    val ts = holder.timeStamp
                    if (ts > latestTs) latestTs = ts
                    rawList.add(
                        RawUsageEvent(
                            packageName = holder.packageName.orEmpty(),
                            className = holder.className,
                            eventType = type,
                            timestampMs = ts
                        )
                    )
                }
            }
        }

        return CollectedEventsResult(rawList, latestTs)
    }

    /**
     * Reads Android's daily interval aggregates to backfill historical days prior to the
     * ~7–10 day raw UsageEvents retention ring buffer.
     */
    fun queryDailySystemBuckets(daysBack: Int, nowMs: Long): List<SystemDailyBucket> {
        val manager = usageStatsManager ?: return emptyList()
        val todayKey = TimeFormatters.todayDateKey(nowMs)
        val dateKeys = TimeFormatters.dateKeysEndingAt(todayKey, daysBack)
        val aggregated = LinkedHashMap<String, SystemDailyBucket>()

        for (dateKey in dateKeys) {
            val (dayStart, dayEnd) = TimeFormatters.dayBoundsForKey(dateKey)
            val queryEnd = minOf(dayEnd, nowMs)
            if (queryEnd <= dayStart) continue

            val stats = runCatching {
                manager.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, dayStart, queryEnd)
            }.getOrNull().orEmpty()

            for (stat in stats) {
                val pkg = stat.packageName
                val fgMs = stat.totalTimeInForeground
                if (pkg.isNullOrBlank() || fgMs <= 0L) continue

                val midpoint = stat.firstTimeStamp + (stat.lastTimeStamp - stat.firstTimeStamp) / 2L
                val belongsToDay = (midpoint in dayStart until dayEnd) ||
                    (stat.lastTimeUsed in dayStart until dayEnd && stat.firstTimeStamp >= dayStart - SIX_HOURS_MS)
                if (!belongsToDay) continue

                val validLastUsed = stat.lastTimeUsed.takeIf { it in dayStart..nowMs }
                val validFirstUsed = validLastUsed?.let { (it - fgMs).coerceAtLeast(dayStart) }
                val mapKey = "${pkg}_$dateKey"
                val existing = aggregated[mapKey]
                if (existing == null || fgMs > existing.totalTimeMs) {
                    aggregated[mapKey] = SystemDailyBucket(
                        packageName = pkg,
                        dateKey = dateKey,
                        totalTimeMs = fgMs.coerceAtMost(ONE_DAY_MS),
                        firstUsedAt = minTimestamp(existing?.firstUsedAt, validFirstUsed),
                        lastUsedAt = maxTimestamp(existing?.lastUsedAt, validLastUsed)
                    )
                }
            }
        }

        return aggregated.values.toList()
    }

    private fun isTrackedEventType(type: Int): Boolean {
        return type == UsageEventParser.EVENT_ACTIVITY_RESUMED ||
            type == UsageEventParser.EVENT_ACTIVITY_PAUSED ||
            type == UsageEventParser.EVENT_ACTIVITY_STOPPED ||
            type == UsageEventParser.EVENT_SCREEN_NON_INTERACTIVE ||
            type == UsageEventParser.EVENT_KEYGUARD_SHOWN ||
            type == UsageEventParser.EVENT_DEVICE_SHUTDOWN ||
            type == UsageEventParser.EVENT_DEVICE_STARTUP
    }

    private fun queryLauncherPackages(): Set<String> {
        val result = HashSet<String>()
        val intents = listOf(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
        )
        for (intent in intents) {
            queryIntentActivitiesSafely(intent).forEach { resolveInfo ->
                resolveInfo.activityInfo?.packageName?.let { result.add(it) }
            }
        }
        return result
    }

    private fun querySupplementaryPackages(): Set<String> {
        val result = HashSet<String>()
        val activityIntents = listOf(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_INFO),
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_DEFAULT),
            Intent(Intent.ACTION_MAIN),
            Intent(Intent.ACTION_VIEW).addCategory(Intent.CATEGORY_DEFAULT),
            Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")).addCategory(Intent.CATEGORY_BROWSABLE),
            Intent(Intent.ACTION_SEND).setType("*/*")
        )
        for (intent in activityIntents) {
            queryIntentActivitiesSafely(intent).forEach { info ->
                info.activityInfo?.packageName?.let { result.add(it) }
            }
        }
        val receiverIntents = listOf(Intent("android.appwidget.action.APPWIDGET_UPDATE"))
        for (intent in receiverIntents) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.queryBroadcastReceivers(intent, PackageManager.ResolveInfoFlags.of(0L))
                } else {
                    @Suppress("DEPRECATION")
                    pm.queryBroadcastReceivers(intent, 0)
                }
            }.getOrNull().orEmpty().forEach { info ->
                info.activityInfo?.packageName?.let { result.add(it) }
            }
        }
        return result
    }

    private fun queryIntentActivitiesSafely(intent: Intent) = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(
                intent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
        }
    }.getOrNull().orEmpty()

    private fun queryInstalledPackagesSafely(): List<PackageInfo> {
        val flagsLong = (
            PackageManager.MATCH_ALL or
                PackageManager.MATCH_DISABLED_COMPONENTS or
                PackageManager.MATCH_DISABLED_UNTIL_USED_COMPONENTS
            ).toLong()
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(flagsLong))
            } else {
                @Suppress("DEPRECATION")
                pm.getInstalledPackages(flagsLong.toInt())
            }
        }.getOrElse {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(0L))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getInstalledPackages(0)
                }
            }.getOrDefault(emptyList())
        }
    }

    private fun getPackageInfoSafely(packageName: String): PackageInfo? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(PackageManager.MATCH_ALL.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, PackageManager.MATCH_ALL)
            }
        }.getOrNull()
    }

    private fun toDiscoveredPackage(
        pkgInfo: PackageInfo,
        launcherPackages: Set<String>
    ): DiscoveredPackage? {
        val appInfo = pkgInfo.applicationInfo ?: return null
        val pkg = pkgInfo.packageName
        val label = runCatching { pm.getApplicationLabel(appInfo).toString().trim() }
            .getOrDefault("")
            .ifEmpty { deriveReadableName(pkg) }
        val flags = appInfo.flags
        val isSystem = (flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
            (flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
        val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pkgInfo.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            pkgInfo.versionCode.toLong()
        }
        return DiscoveredPackage(
            packageName = pkg,
            appName = label,
            isSystemApp = isSystem,
            isHiddenFromLauncher = pkg !in launcherPackages,
            versionName = pkgInfo.versionName,
            versionCode = versionCode,
            firstInstallTime = pkgInfo.firstInstallTime.takeIf { it > 0L },
            lastUpdateTime = pkgInfo.lastUpdateTime.takeIf { it > 0L },
            iconLoader = { runCatching { pm.getApplicationIcon(appInfo) }.getOrNull() }
        )
    }

    companion object {
        private const val SIX_HOURS_MS = 6L * 60L * 60L * 1000L
        private const val ONE_DAY_MS = 24L * 60L * 60L * 1000L

        fun deriveReadableName(packageName: String): String {
            val segment = packageName.substringAfterLast('.').ifBlank { packageName }
            return segment
                .replace('_', ' ')
                .replace('-', ' ')
                .split(' ')
                .filter { it.isNotBlank() }
                .joinToString(" ") { part ->
                    part.replaceFirstChar { ch ->
                        if (ch.isLowerCase()) ch.titlecase(Locale.getDefault()) else ch.toString()
                    }
                }
                .ifBlank { packageName }
        }

        private fun minTimestamp(a: Long?, b: Long?): Long? = when {
            a == null -> b
            b == null -> a
            else -> minOf(a, b)
        }

        private fun maxTimestamp(a: Long?, b: Long?): Long? = when {
            a == null -> b
            b == null -> a
            else -> maxOf(a, b)
        }
    }
}
