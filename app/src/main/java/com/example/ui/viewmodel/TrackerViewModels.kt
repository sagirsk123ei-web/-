package com.example.ui.viewmodel

import android.net.Uri
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.DailyAppUsageEntity
import com.example.data.local.TrackedAppEntity
import com.example.data.local.UsageSessionEntity
import com.example.data.model.AppDetailUiState
import com.example.data.model.AppFilterType
import com.example.data.model.AppSortType
import com.example.data.model.AppUsageSummary
import com.example.data.model.AppsDateScope
import com.example.data.model.AppsUiState
import com.example.data.model.CatalogCounts
import com.example.data.model.DailyTrendPoint
import com.example.data.model.DashboardPeriod
import com.example.data.model.DashboardUiState
import com.example.data.model.HourlyUsagePoint
import com.example.data.model.SessionWithApp
import com.example.data.model.SystemUiState
import com.example.data.model.TimelineUiState
import com.example.data.repository.UsageTrackerRepository
import com.example.util.TimeFormatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private data class AppsFilterCriteria(
    val query: String = "",
    val filter: AppFilterType = AppFilterType.ALL,
    val usedOnly: Boolean = false,
    val dateScope: AppsDateScope = AppsDateScope.TODAY,
    val customDateKey: String = TimeFormatters.todayDateKey(),
    val sort: AppSortType = AppSortType.HIGHEST_USAGE
)

private data class DashboardCoreFlags(
    val hasPermission: Boolean,
    val isSyncing: Boolean,
    val period: DashboardPeriod,
    val todayKey: String
)

private data class SystemStatusFlags(
    val hasPermission: Boolean,
    val isJobScheduled: Boolean,
    val isSyncing: Boolean
)

@OptIn(ExperimentalCoroutinesApi::class)
class MainTrackerViewModel(
    private val repository: UsageTrackerRepository
) : ViewModel() {

    private val hasUsagePermission = MutableStateFlow(repository.hasUsagePermission())
    private val isPeriodicJobScheduled = MutableStateFlow(repository.isPeriodicSyncScheduled())
    private val isSyncing = MutableStateFlow(false)
    private val todayDateKey = MutableStateFlow(TimeFormatters.todayDateKey())
    private val selectedDashboardPeriod = MutableStateFlow(DashboardPeriod.TODAY)
    private val appsFilterCriteria = MutableStateFlow(AppsFilterCriteria())
    private val timelineDateKey = MutableStateFlow(TimeFormatters.todayDateKey())
    private val timelineHourFilter = MutableStateFlow<Int?>(null)

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    private val last30DaysUsageFlow = todayDateKey.flatMapLatest { today ->
        val start = TimeFormatters.shiftDateKey(today, -29)
        repository.observeDailyUsageInRange(start, today)
    }

    private val todaySessionsFlow = todayDateKey.flatMapLatest { today ->
        repository.observeSessionsForDate(today)
    }

    private val selectedTimelineSessionsFlow = timelineDateKey.flatMapLatest { key ->
        repository.observeSessionsForDate(key)
    }

    private val selectedTimelineDailyFlow = timelineDateKey.flatMapLatest { key ->
        repository.observeDailyUsageInRange(key, key)
    }

    private val dashboardFlagsFlow = combine(
        hasUsagePermission,
        isSyncing,
        selectedDashboardPeriod,
        todayDateKey
    ) { perm, syncing, period, today ->
        DashboardCoreFlags(perm, syncing, period, today)
    }

    val dashboardState: StateFlow<DashboardUiState> = combine(
        dashboardFlagsFlow,
        repository.settingsFlow,
        repository.allAppsFlow,
        last30DaysUsageFlow,
        todaySessionsFlow
    ) { flags, settings, allApps, usage30Days, todaySessions ->
        val today = flags.todayKey
        val weekStart = TimeFormatters.shiftDateKey(today, -6)
        val monthStart = TimeFormatters.shiftDateKey(today, -29)
        val counts = computeCatalogCounts(allApps)
        val appsByPkg = allApps.associateBy { it.packageName }

        val eligiblePkgs: Set<String> = if (settings.includeSystemAppsOnDashboard) {
            allApps.map { it.packageName }.toSet()
        } else {
            allApps.filter { !it.isSystemApp }.map { it.packageName }.toSet()
        }

        val filtered30 = usage30Days.filter { it.packageName in eligiblePkgs }
        val filtered7 = filtered30.filter { it.dateKey >= weekStart }
        val filteredToday = filtered30.filter { it.dateKey == today }

        val todayTotalMs = filteredToday.sumOf { it.totalTimeMs }
        val weeklyTotalMs = filtered7.sumOf { it.totalTimeMs }
        val monthlyTotalMs = filtered30.sumOf { it.totalTimeMs }

        val activeRecords = when (flags.period) {
            DashboardPeriod.TODAY -> filteredToday
            DashboardPeriod.WEEKLY -> filtered7
            DashboardPeriod.MONTHLY -> filtered30
        }

        val summariesByPkg = aggregateRecordsToMap(activeRecords)
        val usedSummaries = summariesByPkg.mapNotNull { (pkg, agg) ->
            val app = appsByPkg[pkg] ?: return@mapNotNull null
            if (agg.totalTimeMs <= 0L) return@mapNotNull null
            AppUsageSummary(
                app = app,
                periodTimeMs = agg.totalTimeMs,
                periodLaunchCount = agg.launchCount,
                periodFirstUsedAt = agg.firstUsedAt,
                periodLastUsedAt = agg.lastUsedAt,
                isEstimatedLaunches = agg.isEstimated
            )
        }.sortedByDescending { it.periodTimeMs }

        val leastUsed = usedSummaries
            .filter { it.periodTimeMs >= 1_000L }
            .sortedWith(compareBy<AppUsageSummary> { it.periodTimeMs }.thenBy { it.app.appName.lowercase() })
            .take(4)

        val eligibleTodaySessions = todaySessions.filter { it.packageName in eligiblePkgs }
        val hourlyToday = buildHourlyPoints(eligibleTodaySessions, appsByPkg)
        val weeklyTrend = buildDailyTrendPoints(
            dateKeys = TimeFormatters.dateKeysEndingAt(today, 7),
            records = filtered7,
            useWeekdayLabel = true
        )
        val monthlyTrend = buildDailyTrendPoints(
            dateKeys = TimeFormatters.dateKeysEndingAt(today, 30),
            records = filtered30,
            useWeekdayLabel = false
        )

        val periodDateLabel = when (flags.period) {
            DashboardPeriod.TODAY -> TimeFormatters.formatFullDate(today)
            DashboardPeriod.WEEKLY -> "${TimeFormatters.formatMonthDay(weekStart)} – ${TimeFormatters.formatMonthDay(today)}"
            DashboardPeriod.MONTHLY -> "${TimeFormatters.formatMonthDay(monthStart)} – ${TimeFormatters.formatMonthDay(today)}"
        }

        DashboardUiState(
            hasUsagePermission = flags.hasPermission,
            isSyncing = flags.isSyncing,
            selectedPeriod = flags.period,
            periodDateLabel = periodDateLabel,
            selectedPeriodTotalMs = when (flags.period) {
                DashboardPeriod.TODAY -> todayTotalMs
                DashboardPeriod.WEEKLY -> weeklyTotalMs
                DashboardPeriod.MONTHLY -> monthlyTotalMs
            },
            todayTotalMs = todayTotalMs,
            weeklyTotalMs = weeklyTotalMs,
            monthlyTotalMs = monthlyTotalMs,
            dailyGoalMinutes = settings.dailyGoalMinutes,
            selectedPeriodOpens = activeRecords.sumOf { it.launchCount },
            activeAppsInPeriod = usedSummaries.size,
            catalogCounts = counts,
            hourlyToday = hourlyToday,
            weeklyTrend = weeklyTrend,
            monthlyTrend = monthlyTrend,
            mostUsedApps = usedSummaries.take(4),
            leastUsedApps = leastUsed,
            rankedApps = usedSummaries.take(12),
            recentTodaySessions = eligibleTodaySessions.take(5).map { s ->
                SessionWithApp(s, appsByPkg[s.packageName])
            },
            includeSystemApps = settings.includeSystemAppsOnDashboard,
            lastSyncAtMs = settings.lastSyncAtMs
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = DashboardUiState(
                hasUsagePermission = hasUsagePermission.value,
                periodDateLabel = TimeFormatters.formatFullDate(todayDateKey.value)
            )
        )

    val appsState: StateFlow<AppsUiState> = combine(
        appsFilterCriteria,
        todayDateKey,
        repository.allAppsFlow,
        repository.allDailyUsageFlow
    ) { criteria, today, allApps, allDaily ->
        val counts = computeCatalogCounts(allApps)
        val scopedRecords = when (criteria.dateScope) {
            AppsDateScope.TODAY -> allDaily.filter { it.dateKey == today }
            AppsDateScope.WEEKLY -> {
                val start = TimeFormatters.shiftDateKey(today, -6)
                allDaily.filter { it.dateKey in start..today }
            }
            AppsDateScope.MONTHLY -> {
                val start = TimeFormatters.shiftDateKey(today, -29)
                allDaily.filter { it.dateKey in start..today }
            }
            AppsDateScope.ALL_TIME -> allDaily
            AppsDateScope.CUSTOM_DATE -> allDaily.filter { it.dateKey == criteria.customDateKey }
        }

        val aggMap = aggregateRecordsToMap(scopedRecords)
        val queryLower = criteria.query.trim().lowercase()

        val filtered = allApps.asSequence()
            .filter { app ->
                when (criteria.filter) {
                    AppFilterType.ALL -> true
                    AppFilterType.INSTALLED -> app.isInstalled
                    AppFilterType.UNINSTALLED -> !app.isInstalled
                    AppFilterType.USER -> !app.isSystemApp
                    AppFilterType.SYSTEM -> app.isSystemApp
                    AppFilterType.HIDDEN -> app.isHiddenFromLauncher
                }
            }
            .filter { app ->
                queryLower.isEmpty() ||
                    app.appName.lowercase().contains(queryLower) ||
                    app.packageName.lowercase().contains(queryLower)
            }
            .map { app ->
                val agg = aggMap[app.packageName]
                AppUsageSummary(
                    app = app,
                    periodTimeMs = agg?.totalTimeMs ?: 0L,
                    periodLaunchCount = agg?.launchCount ?: 0,
                    periodFirstUsedAt = agg?.firstUsedAt,
                    periodLastUsedAt = agg?.lastUsedAt,
                    isEstimatedLaunches = agg?.isEstimated ?: false
                )
            }
            .filter { summary -> !criteria.usedOnly || summary.periodTimeMs > 0L }
            .let { seq ->
                when (criteria.sort) {
                    AppSortType.HIGHEST_USAGE -> seq.sortedWith(
                        compareByDescending<AppUsageSummary> { it.periodTimeMs }
                            .thenByDescending { it.periodLaunchCount }
                            .thenBy { it.app.appName.lowercase() }
                    )
                    AppSortType.LOWEST_USAGE -> seq.sortedWith(
                        compareBy<AppUsageSummary> { it.periodTimeMs }
                            .thenBy { it.app.appName.lowercase() }
                    )
                    AppSortType.MOST_OPENED -> seq.sortedWith(
                        compareByDescending<AppUsageSummary> { it.periodLaunchCount }
                            .thenByDescending { it.periodTimeMs }
                            .thenBy { it.app.appName.lowercase() }
                    )
                    AppSortType.LAST_USED -> seq.sortedWith(
                        compareByDescending<AppUsageSummary> { it.periodLastUsedAt ?: it.app.lastUsedAt ?: 0L }
                            .thenBy { it.app.appName.lowercase() }
                    )
                    AppSortType.NAME_ASC -> seq.sortedBy { it.app.appName.lowercase() }
                    AppSortType.RECENTLY_DETECTED -> seq.sortedWith(
                        compareByDescending<AppUsageSummary> { it.app.reinstalledAt ?: it.app.firstInstallTime ?: it.app.firstSeenAt }
                            .thenBy { it.app.appName.lowercase() }
                    )
                }
            }
            .toList()

        AppsUiState(
            searchQuery = criteria.query,
            selectedFilter = criteria.filter,
            usedOnly = criteria.usedOnly,
            dateScope = criteria.dateScope,
            customDateKey = criteria.customDateKey,
            sortType = criteria.sort,
            counts = counts,
            apps = filtered,
            totalFilteredTimeMs = filtered.sumOf { it.periodTimeMs }
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = AppsUiState(customDateKey = todayDateKey.value)
        )

    private val timelineHeaderFlow = combine(
        hasUsagePermission,
        timelineDateKey,
        todayDateKey,
        timelineHourFilter
    ) { perm, selectedDate, today, hourFilter ->
        Quad(perm, selectedDate, today, hourFilter)
    }

    val timelineState: StateFlow<TimelineUiState> = combine(
        timelineHeaderFlow,
        repository.allAppsFlow,
        selectedTimelineSessionsFlow,
        selectedTimelineDailyFlow
    ) { (perm, selectedDate, today, hourFilter), allApps, sessions, dailyRows ->
        val appsByPkg = allApps.associateBy { it.packageName }
        val hourlyPoints = buildHourlyPoints(sessions, appsByPkg)
        val visibleSessions = if (hourFilter != null) {
            sessions.filter { it.hourOfDay == hourFilter }
        } else {
            sessions
        }
        val grouped = visibleSessions
            .groupBy { it.hourOfDay }
            .entries
            .sortedByDescending { it.key }
            .map { (hour, list) ->
                hour to list.map { SessionWithApp(it, appsByPkg[it.packageName]) }
            }

        val totalFromSessions = sessions.sumOf { it.durationMs }
        val totalFromDaily = dailyRows.sumOf { it.totalTimeMs }
        val isBucketOnly = sessions.isEmpty() && dailyRows.any { it.totalTimeMs > 0L }

        TimelineUiState(
            hasUsagePermission = perm,
            selectedDateKey = selectedDate,
            isToday = selectedDate >= today,
            totalDayTimeMs = if (sessions.isNotEmpty()) totalFromSessions else totalFromDaily,
            totalSessions = sessions.count { it.countsAsLaunch }.takeIf { sessions.isNotEmpty() }
                ?: dailyRows.sumOf { it.launchCount },
            firstActiveAtMs = sessions.minOfOrNull { it.startTimeMs }
                ?: dailyRows.mapNotNull { it.firstUsedAt }.minOrNull(),
            lastActiveAtMs = sessions.maxOfOrNull { it.endTimeMs }
                ?: dailyRows.mapNotNull { it.lastUsedAt }.maxOrNull(),
            hasBucketFallbackOnly = isBucketOnly,
            selectedHourFilter = hourFilter,
            hourlyPoints = hourlyPoints,
            groupedSessions = grouped
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = TimelineUiState(
                hasUsagePermission = hasUsagePermission.value,
                selectedDateKey = todayDateKey.value,
                isToday = true
            )
        )

    private val systemFlagsFlow = combine(
        hasUsagePermission,
        isPeriodicJobScheduled,
        isSyncing
    ) { perm, scheduled, syncing ->
        SystemStatusFlags(perm, scheduled, syncing)
    }

    private val dbCountsFlow = combine(
        repository.sessionCountFlow,
        repository.dailyRecordCountFlow
    ) { sessions, daily -> sessions to daily }

    val systemState: StateFlow<SystemUiState> = combine(
        systemFlagsFlow,
        repository.settingsFlow,
        repository.allAppsFlow,
        dbCountsFlow,
        repository.observeRecentLifecycleEvents(40)
    ) { flags, settings, allApps, (sessionsCount, dailyCount), events ->
        SystemUiState(
            hasUsagePermission = flags.hasPermission,
            isPeriodicJobScheduled = flags.isJobScheduled,
            isSyncing = flags.isSyncing,
            settings = settings,
            counts = computeCatalogCounts(allApps),
            storedSessionsCount = sessionsCount,
            storedDailyRecordsCount = dailyCount,
            recentLifecycleEvents = events,
            androidVersionLabel = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = SystemUiState(
                hasUsagePermission = hasUsagePermission.value,
                isPeriodicJobScheduled = isPeriodicJobScheduled.value,
                androidVersionLabel = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
            )
        )

    fun refreshPermissionAndSync(showFeedback: Boolean = false, runDailyBackfill: Boolean = true) {
        val currentToday = TimeFormatters.todayDateKey()
        todayDateKey.value = currentToday
        val granted = repository.hasUsagePermission()
        hasUsagePermission.value = granted
        isPeriodicJobScheduled.value = repository.isPeriodicSyncScheduled()

        if (isSyncing.value) return
        viewModelScope.launch {
            isSyncing.value = true
            try {
                repository.ensureBackgroundSyncConfigured()
                isPeriodicJobScheduled.value = repository.isPeriodicSyncScheduled()
                val summary = repository.syncNow(runDailyBackfill = runDailyBackfill)
                hasUsagePermission.value = summary.usageAccessGranted
                if (showFeedback) {
                    val message = if (summary.usageAccessGranted) {
                        buildString {
                            append("Synced ${summary.syncedAppsCount} apps")
                            if (summary.reinstalledDetectedCount > 0) {
                                append(" · ${summary.reinstalledDetectedCount} reconnected")
                            }
                            if (summary.uninstalledDetectedCount > 0) {
                                append(" · ${summary.uninstalledDetectedCount} archived")
                            }
                        }
                    } else {
                        "Scanned ${summary.syncedAppsCount} visible apps. Enable Usage Access to track screen time."
                    }
                    _snackbarMessages.tryEmit(message)
                }
            } finally {
                isSyncing.value = false
            }
        }
    }

    fun selectDashboardPeriod(period: DashboardPeriod) {
        selectedDashboardPeriod.value = period
    }

    fun updateSearchQuery(query: String) {
        appsFilterCriteria.value = appsFilterCriteria.value.copy(query = query)
    }

    fun selectAppFilter(filter: AppFilterType) {
        appsFilterCriteria.value = appsFilterCriteria.value.copy(filter = filter)
    }

    fun toggleUsedOnly() {
        val current = appsFilterCriteria.value
        appsFilterCriteria.value = current.copy(usedOnly = !current.usedOnly)
    }

    fun selectAppsDateScope(scope: AppsDateScope) {
        appsFilterCriteria.value = appsFilterCriteria.value.copy(dateScope = scope)
    }

    fun selectAppsCustomDate(dateKey: String) {
        appsFilterCriteria.value = appsFilterCriteria.value.copy(
            dateScope = AppsDateScope.CUSTOM_DATE,
            customDateKey = dateKey
        )
    }

    fun selectAppSort(sort: AppSortType) {
        appsFilterCriteria.value = appsFilterCriteria.value.copy(sort = sort)
    }

    fun resetAppFilters() {
        appsFilterCriteria.value = AppsFilterCriteria(customDateKey = todayDateKey.value)
    }

    fun shiftTimelineDate(deltaDays: Int) {
        val next = TimeFormatters.shiftDateKey(timelineDateKey.value, deltaDays)
        if (next <= todayDateKey.value) {
            timelineDateKey.value = next
            timelineHourFilter.value = null
        }
    }

    fun selectTimelineDate(dateKey: String) {
        val clamped = if (dateKey > todayDateKey.value) todayDateKey.value else dateKey
        timelineDateKey.value = clamped
        timelineHourFilter.value = null
    }

    fun jumpTimelineToToday() {
        timelineDateKey.value = todayDateKey.value
        timelineHourFilter.value = null
    }

    fun toggleTimelineHourFilter(hour: Int) {
        timelineHourFilter.value = if (timelineHourFilter.value == hour) null else hour
    }

    fun updateDailyGoalMinutes(minutes: Int) {
        viewModelScope.launch { repository.updateDailyGoalMinutes(minutes) }
    }

    fun updateAutoSync(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateAutoSync(enabled)
            isPeriodicJobScheduled.value = repository.isPeriodicSyncScheduled()
        }
    }

    fun updateSyncInterval(minutes: Int) {
        viewModelScope.launch {
            repository.updateSyncInterval(minutes)
            isPeriodicJobScheduled.value = repository.isPeriodicSyncScheduled()
        }
    }

    fun updateIncludeSystemApps(include: Boolean) {
        viewModelScope.launch { repository.updateIncludeSystemApps(include) }
    }

    fun exportCsv(uri: Uri) {
        viewModelScope.launch {
            val result = repository.exportDailyUsageCsv(uri)
            result.onSuccess { rows ->
                _snackbarMessages.tryEmit("Exported $rows daily usage records to CSV.")
            }.onFailure { err ->
                _snackbarMessages.tryEmit("Export failed: ${err.message ?: "Unable to write file."}")
            }
        }
    }

    companion object {
        fun factory(repository: UsageTrackerRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return MainTrackerViewModel(repository) as T
                }
            }
    }
}

class AppDetailViewModel(
    packageName: String,
    repository: UsageTrackerRepository
) : ViewModel() {

    val uiState: StateFlow<AppDetailUiState> = combine(
        repository.observeApp(packageName),
        repository.observeAllDailyUsageForApp(packageName),
        repository.observeSessionsForApp(packageName, limit = 50),
        repository.observeLongestSessionForApp(packageName),
        repository.observeLifecycleEventsForApp(packageName)
    ) { app, allDaily, recentSessions, longestSession, lifecycleEvents ->
        val today = TimeFormatters.todayDateKey()
        val weekStart = TimeFormatters.shiftDateKey(today, -6)
        val monthStart = TimeFormatters.shiftDateKey(today, -29)

        val todayRows = allDaily.filter { it.dateKey == today }
        val weekRows = allDaily.filter { it.dateKey in weekStart..today }
        val monthRows = allDaily.filter { it.dateKey in monthStart..today }
        val activeDays = allDaily.filter { it.totalTimeMs > 0L }
        val allTimeMs = allDaily.sumOf { it.totalTimeMs }
        val activeAvg = if (activeDays.isNotEmpty()) allTimeMs / activeDays.size else 0L

        val history14 = buildDailyTrendPoints(
            dateKeys = TimeFormatters.dateKeysEndingAt(today, 14),
            records = monthRows,
            useWeekdayLabel = false
        )

        AppDetailUiState(
            isLoading = false,
            app = app,
            todayTimeMs = todayRows.sumOf { it.totalTimeMs },
            todayOpens = todayRows.sumOf { it.launchCount },
            weekTimeMs = weekRows.sumOf { it.totalTimeMs },
            weekOpens = weekRows.sumOf { it.launchCount },
            monthTimeMs = monthRows.sumOf { it.totalTimeMs },
            monthOpens = monthRows.sumOf { it.launchCount },
            allTimeMs = maxOf(allTimeMs, app?.totalTimeMs ?: 0L),
            allTimeOpens = maxOf(allDaily.sumOf { it.launchCount }, app?.totalLaunchCount ?: 0),
            longestSessionMs = longestSession ?: 0L,
            activeDayAverageMs = activeAvg,
            activeDaysCount = activeDays.size,
            dailyHistory14Days = history14,
            recentSessions = recentSessions,
            lifecycleEvents = lifecycleEvents
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = AppDetailUiState(isLoading = true)
        )

    companion object {
        fun factory(packageName: String, repository: UsageTrackerRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return AppDetailViewModel(packageName, repository) as T
                }
            }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

private data class PeriodAggregate(
    val totalTimeMs: Long,
    val launchCount: Int,
    val firstUsedAt: Long?,
    val lastUsedAt: Long?,
    val isEstimated: Boolean
)

private fun aggregateRecordsToMap(records: List<DailyAppUsageEntity>): Map<String, PeriodAggregate> {
    if (records.isEmpty()) return emptyMap()
    val grouped = HashMap<String, PeriodAggregate>()
    for (rec in records) {
        val prev = grouped[rec.packageName]
        grouped[rec.packageName] = if (prev == null) {
            PeriodAggregate(
                totalTimeMs = rec.totalTimeMs,
                launchCount = rec.launchCount,
                firstUsedAt = rec.firstUsedAt,
                lastUsedAt = rec.lastUsedAt,
                isEstimated = rec.isEstimatedLaunchCount
            )
        } else {
            PeriodAggregate(
                totalTimeMs = prev.totalTimeMs + rec.totalTimeMs,
                launchCount = prev.launchCount + rec.launchCount,
                firstUsedAt = listOfNotNull(prev.firstUsedAt, rec.firstUsedAt).minOrNull(),
                lastUsedAt = listOfNotNull(prev.lastUsedAt, rec.lastUsedAt).maxOrNull(),
                isEstimated = prev.isEstimated || rec.isEstimatedLaunchCount
            )
        }
    }
    return grouped
}

private fun computeCatalogCounts(apps: List<TrackedAppEntity>): CatalogCounts {
    var installed = 0
    var uninstalled = 0
    var system = 0
    var hidden = 0
    var restricted = 0
    for (app in apps) {
        if (app.isInstalled) installed++ else uninstalled++
        if (app.isSystemApp) system++
        if (app.isHiddenFromLauncher) hidden++
        if (app.isVisibilityRestricted) restricted++
    }
    return CatalogCounts(
        total = apps.size,
        installed = installed,
        uninstalled = uninstalled,
        user = apps.size - system,
        system = system,
        hidden = hidden,
        restricted = restricted
    )
}

private fun buildHourlyPoints(
    sessions: List<UsageSessionEntity>,
    appsByPkg: Map<String, TrackedAppEntity>
): List<HourlyUsagePoint> {
    val totals = LongArray(24)
    val counts = IntArray(24)
    val perHourPkg = Array(24) { HashMap<String, Long>() }

    for (session in sessions) {
        var cursor = session.startTimeMs
        val end = session.endTimeMs
        val startHour = session.hourOfDay.coerceIn(0, 23)
        if (session.countsAsLaunch) {
            counts[startHour]++
        }
        while (cursor < end) {
            val hour = TimeFormatters.hourOfDayForMillis(cursor).coerceIn(0, 23)
            val nextHourBoundary = TimeFormatters.nextHourAfter(cursor)
            val sliceEnd = minOf(end, nextHourBoundary)
            val delta = (sliceEnd - cursor).coerceAtLeast(0L)
            totals[hour] += delta
            perHourPkg[hour][session.packageName] = (perHourPkg[hour][session.packageName] ?: 0L) + delta
            cursor = sliceEnd
        }
    }

    return (0..23).map { hour ->
        val topPkg = perHourPkg[hour].maxByOrNull { it.value }?.key
        HourlyUsagePoint(
            hour = hour,
            durationMs = totals[hour],
            sessionCount = counts[hour],
            topAppName = topPkg?.let { appsByPkg[it]?.appName ?: it }
        )
    }
}

private fun buildDailyTrendPoints(
    dateKeys: List<String>,
    records: List<DailyAppUsageEntity>,
    useWeekdayLabel: Boolean
): List<DailyTrendPoint> {
    val byDate = records.groupBy { it.dateKey }
    return dateKeys.map { key ->
        val rows = byDate[key].orEmpty()
        DailyTrendPoint(
            dateKey = key,
            shortLabel = if (useWeekdayLabel) {
                TimeFormatters.formatShortDayLabel(key)
            } else {
                key.takeLast(2).trimStart('0').ifEmpty { "0" }
            },
            detailLabel = TimeFormatters.formatMonthDay(key),
            durationMs = rows.sumOf { it.totalTimeMs },
            launchCount = rows.sumOf { it.launchCount }
        )
    }
}
