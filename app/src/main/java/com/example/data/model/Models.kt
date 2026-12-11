package com.example.data.model

import com.example.data.local.PackageLifecycleEventEntity
import com.example.data.local.TrackedAppEntity
import com.example.data.local.TrackerSettings
import com.example.data.local.UsageSessionEntity

enum class DashboardPeriod(val label: String) {
    TODAY("Today"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly")
}

enum class AppsDateScope(val label: String) {
    TODAY("Today"),
    WEEKLY("7 Days"),
    MONTHLY("30 Days"),
    ALL_TIME("All Time"),
    CUSTOM_DATE("Specific Date")
}

enum class AppFilterType(val label: String) {
    ALL("All"),
    INSTALLED("Installed"),
    UNINSTALLED("Uninstalled"),
    USER("User"),
    SYSTEM("System"),
    HIDDEN("Hidden")
}

enum class AppSortType(val label: String) {
    HIGHEST_USAGE("Highest Usage"),
    LOWEST_USAGE("Lowest Usage"),
    MOST_OPENED("Most Opened"),
    LAST_USED("Last Used"),
    NAME_ASC("Name A–Z"),
    RECENTLY_DETECTED("Recently Detected")
}

data class AppUsageSummary(
    val app: TrackedAppEntity,
    val periodTimeMs: Long,
    val periodLaunchCount: Int,
    val periodFirstUsedAt: Long?,
    val periodLastUsedAt: Long?,
    val isEstimatedLaunches: Boolean = false
)

data class HourlyUsagePoint(
    val hour: Int,
    val durationMs: Long,
    val sessionCount: Int,
    val topAppName: String? = null
)

data class DailyTrendPoint(
    val dateKey: String,
    val shortLabel: String,
    val detailLabel: String,
    val durationMs: Long,
    val launchCount: Int
)

data class SessionWithApp(
    val session: UsageSessionEntity,
    val app: TrackedAppEntity?
) {
    val displayName: String
        get() = app?.appName ?: session.packageName
    val isUninstalled: Boolean
        get() = app?.isInstalled == false
    val isSystemApp: Boolean
        get() = app?.isSystemApp == true
    val isHiddenFromLauncher: Boolean
        get() = app?.isHiddenFromLauncher == true
}

data class CatalogCounts(
    val total: Int = 0,
    val installed: Int = 0,
    val uninstalled: Int = 0,
    val user: Int = 0,
    val system: Int = 0,
    val hidden: Int = 0,
    val restricted: Int = 0
)

data class DashboardUiState(
    val hasUsagePermission: Boolean = false,
    val isSyncing: Boolean = false,
    val selectedPeriod: DashboardPeriod = DashboardPeriod.TODAY,
    val periodDateLabel: String = "",
    val selectedPeriodTotalMs: Long = 0L,
    val todayTotalMs: Long = 0L,
    val weeklyTotalMs: Long = 0L,
    val monthlyTotalMs: Long = 0L,
    val dailyGoalMinutes: Int = 240,
    val selectedPeriodOpens: Int = 0,
    val activeAppsInPeriod: Int = 0,
    val catalogCounts: CatalogCounts = CatalogCounts(),
    val hourlyToday: List<HourlyUsagePoint> = emptyList(),
    val weeklyTrend: List<DailyTrendPoint> = emptyList(),
    val monthlyTrend: List<DailyTrendPoint> = emptyList(),
    val mostUsedApps: List<AppUsageSummary> = emptyList(),
    val leastUsedApps: List<AppUsageSummary> = emptyList(),
    val rankedApps: List<AppUsageSummary> = emptyList(),
    val recentTodaySessions: List<SessionWithApp> = emptyList(),
    val includeSystemApps: Boolean = true,
    val lastSyncAtMs: Long? = null
)

data class AppsUiState(
    val searchQuery: String = "",
    val selectedFilter: AppFilterType = AppFilterType.ALL,
    val usedOnly: Boolean = false,
    val dateScope: AppsDateScope = AppsDateScope.TODAY,
    val customDateKey: String = "",
    val sortType: AppSortType = AppSortType.HIGHEST_USAGE,
    val counts: CatalogCounts = CatalogCounts(),
    val apps: List<AppUsageSummary> = emptyList(),
    val totalFilteredTimeMs: Long = 0L
)

data class TimelineUiState(
    val hasUsagePermission: Boolean = false,
    val selectedDateKey: String = "",
    val isToday: Boolean = true,
    val totalDayTimeMs: Long = 0L,
    val totalSessions: Int = 0,
    val firstActiveAtMs: Long? = null,
    val lastActiveAtMs: Long? = null,
    val hasBucketFallbackOnly: Boolean = false,
    val selectedHourFilter: Int? = null,
    val hourlyPoints: List<HourlyUsagePoint> = emptyList(),
    val groupedSessions: List<Pair<Int, List<SessionWithApp>>> = emptyList()
)

data class AppDetailUiState(
    val isLoading: Boolean = true,
    val app: TrackedAppEntity? = null,
    val todayTimeMs: Long = 0L,
    val todayOpens: Int = 0,
    val weekTimeMs: Long = 0L,
    val weekOpens: Int = 0,
    val monthTimeMs: Long = 0L,
    val monthOpens: Int = 0,
    val allTimeMs: Long = 0L,
    val allTimeOpens: Int = 0,
    val longestSessionMs: Long = 0L,
    val activeDayAverageMs: Long = 0L,
    val activeDaysCount: Int = 0,
    val dailyHistory14Days: List<DailyTrendPoint> = emptyList(),
    val recentSessions: List<UsageSessionEntity> = emptyList(),
    val lifecycleEvents: List<PackageLifecycleEventEntity> = emptyList()
)

data class SystemUiState(
    val hasUsagePermission: Boolean = false,
    val isPeriodicJobScheduled: Boolean = false,
    val isSyncing: Boolean = false,
    val settings: TrackerSettings = TrackerSettings(),
    val counts: CatalogCounts = CatalogCounts(),
    val storedSessionsCount: Int = 0,
    val storedDailyRecordsCount: Int = 0,
    val recentLifecycleEvents: List<PackageLifecycleEventEntity> = emptyList(),
    val androidVersionLabel: String = ""
)

data class SyncSummary(
    val syncedAppsCount: Int,
    val newlyDetectedCount: Int,
    val uninstalledDetectedCount: Int,
    val reinstalledDetectedCount: Int,
    val sessionsUpserted: Int,
    val usageAccessGranted: Boolean
)
