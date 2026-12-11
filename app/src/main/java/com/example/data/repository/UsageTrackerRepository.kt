package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.data.local.DailyAppUsageEntity
import com.example.data.local.PackageLifecycleEventEntity
import com.example.data.local.TrackedAppEntity
import com.example.data.local.TrackerDao
import com.example.data.local.TrackerPreferences
import com.example.data.local.TrackerSettings
import com.example.data.local.UsageSessionEntity
import com.example.data.model.SyncSummary
import com.example.tracking.AppIconCache
import com.example.tracking.DiscoveredPackage
import com.example.tracking.UsageEventParser
import com.example.tracking.UsagePermissionHelper
import com.example.tracking.UsageStatsCollector
import com.example.tracking.UsageSyncScheduler
import com.example.util.TimeFormatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.OutputStreamWriter

/**
 * Single source of truth orchestrating package reconciliation, permanent icon caching,
 * official UsageStatsManager ingestion, non-destructive uninstall preservation, automatic
 * reinstall reconnection by packageName, and CSV reporting.
 */
class UsageTrackerRepository(
    context: Context,
    private val dao: TrackerDao,
    private val preferences: TrackerPreferences,
    private val collector: UsageStatsCollector,
    val iconCache: AppIconCache
) {
    private val appContext = context.applicationContext
    private val syncMutex = Mutex()

    val allAppsFlow: Flow<List<TrackedAppEntity>> = dao.observeAllApps()
    val allDailyUsageFlow: Flow<List<DailyAppUsageEntity>> = dao.observeAllDailyUsage()
    val settingsFlow: Flow<TrackerSettings> = preferences.settingsFlow
    val sessionCountFlow: Flow<Int> = dao.observeSessionCount()
    val dailyRecordCountFlow: Flow<Int> = dao.observeDailyRecordCount()

    fun observeApp(packageName: String): Flow<TrackedAppEntity?> =
        dao.observeAppByPackage(packageName)

    fun observeDailyUsageInRange(startDateKey: String, endDateKey: String): Flow<List<DailyAppUsageEntity>> =
        dao.observeDailyUsageInRange(startDateKey, endDateKey)

    fun observeAllDailyUsageForApp(packageName: String): Flow<List<DailyAppUsageEntity>> =
        dao.observeAllDailyUsageForApp(packageName)

    fun observeSessionsForDate(dateKey: String): Flow<List<UsageSessionEntity>> =
        dao.observeSessionsForDate(dateKey)

    fun observeSessionsForApp(packageName: String, limit: Int = 50): Flow<List<UsageSessionEntity>> =
        dao.observeSessionsForApp(packageName, limit)

    fun observeLongestSessionForApp(packageName: String): Flow<Long?> =
        dao.observeLongestSessionForApp(packageName)

    fun observeRecentLifecycleEvents(limit: Int = 30): Flow<List<PackageLifecycleEventEntity>> =
        dao.observeRecentLifecycleEvents(limit)

    fun observeLifecycleEventsForApp(packageName: String): Flow<List<PackageLifecycleEventEntity>> =
        dao.observeLifecycleEventsForApp(packageName)

    fun hasUsagePermission(): Boolean = UsagePermissionHelper.hasUsageStatsPermission(appContext)

    fun isPeriodicSyncScheduled(): Boolean = UsageSyncScheduler.isSyncScheduled(appContext)

    suspend fun ensureBackgroundSyncConfigured() {
        val settings = preferences.getSettingsOnce()
        if (settings.autoSyncEnabled && !UsageSyncScheduler.isSyncScheduled(appContext)) {
            UsageSyncScheduler.schedulePeriodicSync(appContext, settings.syncIntervalMinutes)
        }
    }

    suspend fun updateDailyGoalMinutes(minutes: Int) {
        preferences.setDailyGoalMinutes(minutes)
    }

    suspend fun updateAutoSync(enabled: Boolean) {
        preferences.setAutoSyncEnabled(enabled)
        if (enabled) {
            val interval = preferences.getSettingsOnce().syncIntervalMinutes
            UsageSyncScheduler.schedulePeriodicSync(appContext, interval)
        } else {
            UsageSyncScheduler.cancelPeriodicSync(appContext)
        }
    }

    suspend fun updateSyncInterval(minutes: Int) {
        preferences.setSyncIntervalMinutes(minutes)
        if (preferences.getSettingsOnce().autoSyncEnabled) {
            UsageSyncScheduler.schedulePeriodicSync(appContext, minutes)
        }
    }

    suspend fun updateIncludeSystemApps(include: Boolean) {
        preferences.setIncludeSystemAppsOnDashboard(include)
    }

    suspend fun syncNow(runDailyBackfill: Boolean = true): SyncSummary = withContext(Dispatchers.IO) {
        syncMutex.withLock {
            val nowMs = System.currentTimeMillis()
            val settings = preferences.getSettingsOnce()
            val existingByPkg = dao.getAllAppsOnce().associateBy { it.packageName }.toMutableMap()
            val visibleInstalled = collector.collectVisibleInstalledPackages()
            val hasPermission = UsagePermissionHelper.hasUsageStatsPermission(appContext)

            val appsToUpsert = LinkedHashMap<String, TrackedAppEntity>()
            val lifecycleEvents = mutableListOf<PackageLifecycleEventEntity>()
            var newlyDetected = 0
            var uninstalledCount = 0
            var reinstalledCount = 0

            // 1. Upsert all currently visible installed packages (user, system, and hidden non-launcher).
            for ((pkg, discovered) in visibleInstalled) {
                val existing = existingByPkg[pkg]
                val needsIconRefresh = existing == null ||
                    existing.iconPath.isNullOrBlank() ||
                    !existing.isInstalled ||
                    existing.versionCode != discovered.versionCode ||
                    existing.lastUpdateTime != discovered.lastUpdateTime

                val cachedIconPath = if (needsIconRefresh) {
                    discovered.iconLoader()?.let { drawable ->
                        iconCache.cacheIconFromDrawable(pkg, drawable, forceRefresh = true)
                    } ?: existing?.iconPath
                } else {
                    existing?.iconPath
                }

                val updatedEntity = when {
                    existing == null -> {
                        newlyDetected++
                        val eventType = if (settings.initialCatalogSeeded) {
                            PackageLifecycleEventEntity.TYPE_INSTALLED
                        } else {
                            PackageLifecycleEventEntity.TYPE_DETECTED
                        }
                        if (settings.initialCatalogSeeded) {
                            lifecycleEvents.add(
                                PackageLifecycleEventEntity(
                                    packageName = pkg,
                                    appName = discovered.appName,
                                    eventType = eventType,
                                    timestampMs = discovered.firstInstallTime ?: nowMs,
                                    versionName = discovered.versionName,
                                    details = buildVisibilityNote(discovered)
                                )
                            )
                        }
                        TrackedAppEntity(
                            packageName = pkg,
                            appName = discovered.appName,
                            iconPath = cachedIconPath,
                            isInstalled = true,
                            isSystemApp = discovered.isSystemApp,
                            isHiddenFromLauncher = discovered.isHiddenFromLauncher,
                            isVisibilityRestricted = false,
                            versionName = discovered.versionName,
                            versionCode = discovered.versionCode,
                            firstInstallTime = discovered.firstInstallTime,
                            lastUpdateTime = discovered.lastUpdateTime,
                            firstSeenAt = discovered.firstInstallTime ?: nowMs,
                            lastSeenAt = nowMs
                        )
                    }

                    !existing.isInstalled -> {
                        // Automatically reconnect previously uninstalled app history by packageName.
                        reinstalledCount++
                        lifecycleEvents.add(
                            PackageLifecycleEventEntity(
                                packageName = pkg,
                                appName = discovered.appName,
                                eventType = PackageLifecycleEventEntity.TYPE_REINSTALLED,
                                timestampMs = nowMs,
                                versionName = discovered.versionName,
                                details = "Reconnected to preserved history (${TimeFormatters.formatDurationHoursMinutes(existing.totalTimeMs)})"
                            )
                        )
                        existing.copy(
                            appName = discovered.appName,
                            iconPath = cachedIconPath ?: existing.iconPath,
                            isInstalled = true,
                            isSystemApp = discovered.isSystemApp,
                            isHiddenFromLauncher = discovered.isHiddenFromLauncher,
                            isVisibilityRestricted = false,
                            versionName = discovered.versionName,
                            versionCode = discovered.versionCode,
                            lastUpdateTime = discovered.lastUpdateTime,
                            lastSeenAt = nowMs,
                            uninstalledAt = null,
                            reinstalledAt = nowMs,
                            reinstallCount = existing.reinstallCount + 1
                        )
                    }

                    else -> {
                        if (existing.versionCode != 0L &&
                            discovered.versionCode != 0L &&
                            discovered.versionCode != existing.versionCode
                        ) {
                            lifecycleEvents.add(
                                PackageLifecycleEventEntity(
                                    packageName = pkg,
                                    appName = discovered.appName,
                                    eventType = PackageLifecycleEventEntity.TYPE_UPDATED,
                                    timestampMs = discovered.lastUpdateTime ?: nowMs,
                                    versionName = discovered.versionName,
                                    details = "Updated from v${existing.versionName ?: existing.versionCode} to v${discovered.versionName ?: discovered.versionCode}"
                                )
                            )
                        }
                        existing.copy(
                            appName = discovered.appName,
                            iconPath = cachedIconPath ?: existing.iconPath,
                            isInstalled = true,
                            isSystemApp = discovered.isSystemApp,
                            isHiddenFromLauncher = discovered.isHiddenFromLauncher,
                            isVisibilityRestricted = false,
                            versionName = discovered.versionName,
                            versionCode = discovered.versionCode,
                            firstInstallTime = existing.firstInstallTime ?: discovered.firstInstallTime,
                            lastUpdateTime = discovered.lastUpdateTime,
                            lastSeenAt = nowMs
                        )
                    }
                }
                appsToUpsert[pkg] = updatedEntity
                existingByPkg[pkg] = updatedEntity
            }

            // 2. Mark previously visible installed apps that disappeared as Uninstalled (NEVER delete).
            for ((pkg, existing) in existingByPkg.toMap()) {
                if (existing.isInstalled && !existing.isVisibilityRestricted && pkg !in visibleInstalled) {
                    // Double-check via explicit lookup in case omitted from list query.
                    val direct = collector.inspectSinglePackage(pkg)
                    if (direct == null) {
                        uninstalledCount++
                        val archived = existing.copy(
                            isInstalled = false,
                            uninstalledAt = nowMs,
                            uninstallCount = existing.uninstallCount + 1
                        )
                        appsToUpsert[pkg] = archived
                        existingByPkg[pkg] = archived
                        lifecycleEvents.add(
                            PackageLifecycleEventEntity(
                                packageName = pkg,
                                appName = existing.appName,
                                eventType = PackageLifecycleEventEntity.TYPE_UNINSTALLED,
                                timestampMs = nowMs,
                                versionName = existing.versionName,
                                details = "History preserved (${TimeFormatters.formatDurationHoursMinutes(existing.totalTimeMs)})"
                            )
                        )
                    }
                }
            }

            var sessionsUpserted = 0
            var latestEventTs = settings.lastSyncedEventAtMs
            val usagePackagesLastSeen = HashMap<String, Long>()

            // 3. Ingest real Android UsageStatsManager telemetry when permission is granted.
            if (hasPermission) {
                val defaultWindowStart = nowMs - EVENTS_LOOKBACK_DAYS * ONE_DAY_MS
                val windowStart = if (settings.lastSyncedEventAtMs > 0L) {
                    maxOf(defaultWindowStart, settings.lastSyncedEventAtMs - EVENTS_OVERLAP_MS)
                } else {
                    defaultWindowStart
                }

                val collected = collector.queryUsageEvents(windowStart, nowMs)
                if (collected.latestEventTimestampMs > latestEventTs) {
                    latestEventTs = collected.latestEventTimestampMs
                }

                val sessions = UsageEventParser.parseToDailySessions(collected.events, nowMs)
                if (sessions.isNotEmpty()) {
                    dao.upsertSessions(sessions)
                    sessionsUpserted = sessions.size

                    val affectedDates = sessions.map { it.dateKey }.distinct()
                    val earliestEventDate = affectedDates.minOrNull()
                    val existingDailyMap = dao.getDailyUsageForDates(affectedDates)
                        .associateBy { it.recordKey }
                    val aggregates = dao.aggregateSessionsForDates(affectedDates)

                    val dailyUpserts = aggregates.mapNotNull { row ->
                        usagePackagesLastSeen[row.packageName] = maxOf(
                            usagePackagesLastSeen[row.packageName] ?: 0L,
                            row.lastUsedAt ?: nowMs
                        )
                        val key = DailyAppUsageEntity.key(row.packageName, row.dateKey)
                        val prev = existingDailyMap[key]
                        // On the boundary day where OS raw events partially expired, preserve a larger system bucket.
                        if (prev != null &&
                            prev.source == DailyAppUsageEntity.SOURCE_SYSTEM_BUCKET &&
                            row.dateKey == earliestEventDate &&
                            prev.totalTimeMs > row.totalTimeMs * 1.2
                        ) {
                            prev.copy(
                                launchCount = maxOf(prev.launchCount, row.launchCount),
                                firstUsedAt = minTs(prev.firstUsedAt, row.firstUsedAt),
                                lastUsedAt = maxTs(prev.lastUsedAt, row.lastUsedAt),
                                updatedAt = nowMs
                            )
                        } else {
                            DailyAppUsageEntity(
                                recordKey = key,
                                packageName = row.packageName,
                                dateKey = row.dateKey,
                                totalTimeMs = row.totalTimeMs,
                                launchCount = maxOf(row.launchCount, if (row.totalTimeMs > 0L) 1 else 0),
                                firstUsedAt = row.firstUsedAt,
                                lastUsedAt = row.lastUsedAt,
                                source = DailyAppUsageEntity.SOURCE_EVENTS,
                                isEstimatedLaunchCount = false,
                                updatedAt = nowMs
                            )
                        }
                    }
                    if (dailyUpserts.isNotEmpty()) {
                        dao.upsertDailyUsage(dailyUpserts)
                    }
                }

                // Backfill up to 30 days using INTERVAL_DAILY buckets for days lacking event-level data.
                if (runDailyBackfill || !settings.initialCatalogSeeded) {
                    val buckets = collector.queryDailySystemBuckets(BUCKET_BACKFILL_DAYS, nowMs)
                    if (buckets.isNotEmpty()) {
                        val bucketDates = buckets.map { it.dateKey }.distinct()
                        val existingDaily = dao.getDailyUsageForDates(bucketDates)
                            .associateBy { it.recordKey }

                        val bucketUpserts = mutableListOf<DailyAppUsageEntity>()
                        for (bucket in buckets) {
                            usagePackagesLastSeen[bucket.packageName] = maxOf(
                                usagePackagesLastSeen[bucket.packageName] ?: 0L,
                                bucket.lastUsedAt ?: TimeFormatters.dayBoundsForKey(bucket.dateKey).first
                            )
                            val key = DailyAppUsageEntity.key(bucket.packageName, bucket.dateKey)
                            val existing = existingDaily[key]
                            if (existing == null ||
                                (existing.source == DailyAppUsageEntity.SOURCE_SYSTEM_BUCKET &&
                                    bucket.totalTimeMs > existing.totalTimeMs)
                            ) {
                                bucketUpserts.add(
                                    DailyAppUsageEntity(
                                        recordKey = key,
                                        packageName = bucket.packageName,
                                        dateKey = bucket.dateKey,
                                        totalTimeMs = bucket.totalTimeMs,
                                        launchCount = existing?.launchCount ?: 1,
                                        firstUsedAt = minTs(existing?.firstUsedAt, bucket.firstUsedAt),
                                        lastUsedAt = maxTs(existing?.lastUsedAt, bucket.lastUsedAt),
                                        source = DailyAppUsageEntity.SOURCE_SYSTEM_BUCKET,
                                        isEstimatedLaunchCount = true,
                                        updatedAt = nowMs
                                    )
                                )
                            }
                        }
                        if (bucketUpserts.isNotEmpty()) {
                            dao.upsertDailyUsage(bucketUpserts)
                        }
                    }
                }
            }

            // 4. Register any packages seen in UsageStatsManager that PackageManager hid or already uninstalled.
            for ((pkg, seenAt) in usagePackagesLastSeen) {
                if (pkg !in existingByPkg && pkg.isNotBlank()) {
                    val direct = collector.inspectSinglePackage(pkg)
                    val entity = if (direct != null) {
                        val iconPath = direct.iconLoader()?.let {
                            iconCache.cacheIconFromDrawable(pkg, it, forceRefresh = false)
                        }
                        TrackedAppEntity(
                            packageName = pkg,
                            appName = direct.appName,
                            iconPath = iconPath,
                            isInstalled = true,
                            isSystemApp = direct.isSystemApp,
                            isHiddenFromLauncher = direct.isHiddenFromLauncher,
                            isVisibilityRestricted = false,
                            versionName = direct.versionName,
                            versionCode = direct.versionCode,
                            firstInstallTime = direct.firstInstallTime,
                            lastUpdateTime = direct.lastUpdateTime,
                            firstSeenAt = direct.firstInstallTime ?: seenAt,
                            lastSeenAt = nowMs
                        )
                    } else {
                        val likelyStillPresent = (nowMs - seenAt) <= ONE_DAY_MS
                        TrackedAppEntity(
                            packageName = pkg,
                            appName = UsageStatsCollector.deriveReadableName(pkg),
                            iconPath = null,
                            isInstalled = likelyStillPresent,
                            isSystemApp = isLikelySystemPackage(pkg),
                            isHiddenFromLauncher = true,
                            isVisibilityRestricted = true,
                            firstSeenAt = seenAt,
                            lastSeenAt = seenAt,
                            uninstalledAt = if (likelyStillPresent) null else seenAt
                        )
                    }
                    newlyDetected++
                    appsToUpsert[pkg] = entity
                    existingByPkg[pkg] = entity
                }
            }

            if (appsToUpsert.isNotEmpty()) {
                dao.upsertApps(appsToUpsert.values.toList())
            }

            // 5. Recompute lifetime rollups directly from durable daily_app_usage table.
            val rollups = dao.getLifetimeRollups()
            val rollupUpdates = mutableListOf<TrackedAppEntity>()
            for (rollup in rollups) {
                val app = existingByPkg[rollup.packageName] ?: continue
                if (app.totalTimeMs != rollup.totalTimeMs ||
                    app.totalLaunchCount != rollup.totalLaunchCount ||
                    app.firstUsedAt != rollup.firstUsedAt ||
                    app.lastUsedAt != rollup.lastUsedAt
                ) {
                    rollupUpdates.add(
                        app.copy(
                            totalTimeMs = rollup.totalTimeMs,
                            totalLaunchCount = rollup.totalLaunchCount,
                            firstUsedAt = minTs(app.firstUsedAt, rollup.firstUsedAt),
                            lastUsedAt = maxTs(app.lastUsedAt, rollup.lastUsedAt)
                        )
                    )
                }
            }
            if (rollupUpdates.isNotEmpty()) {
                dao.upsertApps(rollupUpdates)
            }

            if (lifecycleEvents.isNotEmpty()) {
                dao.insertLifecycleEvents(lifecycleEvents)
            }

            preferences.recordSyncCompletion(
                syncTimeMs = nowMs,
                latestEventTimeMs = latestEventTs,
                catalogSeeded = true
            )

            SyncSummary(
                syncedAppsCount = existingByPkg.size,
                newlyDetectedCount = newlyDetected,
                uninstalledDetectedCount = uninstalledCount,
                reinstalledDetectedCount = reinstalledCount,
                sessionsUpserted = sessionsUpserted,
                usageAccessGranted = hasPermission
            )
        }
    }

    suspend fun markPackageUninstalled(packageName: String) = withContext(Dispatchers.IO) {
        syncMutex.withLock {
            val existing = dao.getAppOnce(packageName) ?: return@withLock
            if (!existing.isInstalled) return@withLock
            val nowMs = System.currentTimeMillis()
            dao.upsertApp(
                existing.copy(
                    isInstalled = false,
                    uninstalledAt = nowMs,
                    uninstallCount = existing.uninstallCount + 1
                )
            )
            dao.insertLifecycleEvents(
                listOf(
                    PackageLifecycleEventEntity(
                        packageName = packageName,
                        appName = existing.appName,
                        eventType = PackageLifecycleEventEntity.TYPE_UNINSTALLED,
                        timestampMs = nowMs,
                        versionName = existing.versionName,
                        details = "History preserved (${TimeFormatters.formatDurationHoursMinutes(existing.totalTimeMs)})"
                    )
                )
            )
        }
    }

    suspend fun reconcileSinglePackage(packageName: String) = withContext(Dispatchers.IO) {
        syncMutex.withLock {
            val discovered = collector.inspectSinglePackage(packageName) ?: return@withLock
            val existing = dao.getAppOnce(packageName)
            val nowMs = System.currentTimeMillis()
            val iconPath = discovered.iconLoader()?.let {
                iconCache.cacheIconFromDrawable(packageName, it, forceRefresh = true)
            } ?: existing?.iconPath

            val (entity, event) = when {
                existing == null -> {
                    TrackedAppEntity(
                        packageName = packageName,
                        appName = discovered.appName,
                        iconPath = iconPath,
                        isInstalled = true,
                        isSystemApp = discovered.isSystemApp,
                        isHiddenFromLauncher = discovered.isHiddenFromLauncher,
                        isVisibilityRestricted = false,
                        versionName = discovered.versionName,
                        versionCode = discovered.versionCode,
                        firstInstallTime = discovered.firstInstallTime ?: nowMs,
                        lastUpdateTime = discovered.lastUpdateTime ?: nowMs,
                        firstSeenAt = nowMs,
                        lastSeenAt = nowMs
                    ) to PackageLifecycleEventEntity(
                        packageName = packageName,
                        appName = discovered.appName,
                        eventType = PackageLifecycleEventEntity.TYPE_INSTALLED,
                        timestampMs = nowMs,
                        versionName = discovered.versionName,
                        details = buildVisibilityNote(discovered)
                    )
                }

                !existing.isInstalled -> {
                    existing.copy(
                        appName = discovered.appName,
                        iconPath = iconPath,
                        isInstalled = true,
                        isSystemApp = discovered.isSystemApp,
                        isHiddenFromLauncher = discovered.isHiddenFromLauncher,
                        isVisibilityRestricted = false,
                        versionName = discovered.versionName,
                        versionCode = discovered.versionCode,
                        lastUpdateTime = discovered.lastUpdateTime ?: nowMs,
                        lastSeenAt = nowMs,
                        uninstalledAt = null,
                        reinstalledAt = nowMs,
                        reinstallCount = existing.reinstallCount + 1
                    ) to PackageLifecycleEventEntity(
                        packageName = packageName,
                        appName = discovered.appName,
                        eventType = PackageLifecycleEventEntity.TYPE_REINSTALLED,
                        timestampMs = nowMs,
                        versionName = discovered.versionName,
                        details = "Reconnected to preserved history (${TimeFormatters.formatDurationHoursMinutes(existing.totalTimeMs)})"
                    )
                }

                else -> {
                    val eventIfUpdated = if (existing.versionCode != discovered.versionCode) {
                        PackageLifecycleEventEntity(
                            packageName = packageName,
                            appName = discovered.appName,
                            eventType = PackageLifecycleEventEntity.TYPE_UPDATED,
                            timestampMs = nowMs,
                            versionName = discovered.versionName,
                            details = "Updated to v${discovered.versionName ?: discovered.versionCode}"
                        )
                    } else {
                        null
                    }
                    existing.copy(
                        appName = discovered.appName,
                        iconPath = iconPath,
                        isSystemApp = discovered.isSystemApp,
                        isHiddenFromLauncher = discovered.isHiddenFromLauncher,
                        isVisibilityRestricted = false,
                        versionName = discovered.versionName,
                        versionCode = discovered.versionCode,
                        lastUpdateTime = discovered.lastUpdateTime ?: nowMs,
                        lastSeenAt = nowMs
                    ) to eventIfUpdated
                }
            }

            dao.upsertApp(entity)
            if (event != null) {
                dao.insertLifecycleEvents(listOf(event))
            }
        }
    }

    suspend fun exportDailyUsageCsv(uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val appsByPkg = dao.getAllAppsOnce().associateBy { it.packageName }
            val records = dao.getAllDailyUsageOnce()
            appContext.contentResolver.openOutputStream(uri)?.use { out ->
                OutputStreamWriter(out, Charsets.UTF_8).use { writer ->
                    writer.appendLine(
                        "date,app_name,package_name,status,type,hidden_from_launcher,duration_ms,duration_formatted,opens,estimated_opens,first_used,last_used,source"
                    )
                    for (rec in records) {
                        val app = appsByPkg[rec.packageName]
                        val name = csvEscape(app?.appName ?: rec.packageName)
                        val pkg = csvEscape(rec.packageName)
                        val status = if (app?.isInstalled == false) "Uninstalled" else "Installed"
                        val type = if (app?.isSystemApp == true) "System" else "User"
                        val hidden = if (app?.isHiddenFromLauncher == true) "Yes" else "No"
                        val formatted = csvEscape(TimeFormatters.formatDurationHoursMinutes(rec.totalTimeMs))
                        val first = csvEscape(TimeFormatters.formatDateTimeShort(rec.firstUsedAt))
                        val last = csvEscape(TimeFormatters.formatDateTimeShort(rec.lastUsedAt))
                        writer.appendLine(
                            "${rec.dateKey},$name,$pkg,$status,$type,$hidden,${rec.totalTimeMs},$formatted,${rec.launchCount},${rec.isEstimatedLaunchCount},$first,$last,${rec.source}"
                        )
                    }
                }
            } ?: error("Unable to open destination file.")
            records.size
        }
    }

    private fun buildVisibilityNote(pkg: DiscoveredPackage): String {
        val parts = mutableListOf<String>()
        parts.add(if (pkg.isSystemApp) "System package" else "User app")
        if (pkg.isHiddenFromLauncher) parts.add("Hidden from launcher")
        return parts.joinToString(" · ")
    }

    private fun isLikelySystemPackage(packageName: String): Boolean {
        return packageName == "android" ||
            packageName.startsWith("com.android.") ||
            packageName.startsWith("com.google.android.ext.") ||
            packageName.startsWith("com.google.android.permission")
    }

    private fun csvEscape(raw: String): String {
        val escaped = raw.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    private fun minTs(a: Long?, b: Long?): Long? = when {
        a == null -> b
        b == null -> a
        else -> minOf(a, b)
    }

    private fun maxTs(a: Long?, b: Long?): Long? = when {
        a == null -> b
        b == null -> a
        else -> maxOf(a, b)
    }

    companion object {
        private const val ONE_DAY_MS = 24L * 60L * 60L * 1000L
        private const val EVENTS_LOOKBACK_DAYS = 10L
        private const val EVENTS_OVERLAP_MS = 10L * 60L * 1000L
        private const val BUCKET_BACKFILL_DAYS = 30
    }
}
