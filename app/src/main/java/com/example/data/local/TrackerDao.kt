package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

data class AppDailyAggregateRow(
    val packageName: String,
    val dateKey: String,
    val totalTimeMs: Long,
    val launchCount: Int,
    val firstUsedAt: Long?,
    val lastUsedAt: Long?
)

data class AppLifetimeRollupRow(
    val packageName: String,
    val totalTimeMs: Long,
    val totalLaunchCount: Int,
    val firstUsedAt: Long?,
    val lastUsedAt: Long?
)

@Dao
interface TrackerDao {

    // --- Reactive queries for UI ---

    @Query("SELECT * FROM tracked_apps ORDER BY totalTimeMs DESC, appName COLLATE NOCASE ASC")
    fun observeAllApps(): Flow<List<TrackedAppEntity>>

    @Query("SELECT * FROM tracked_apps WHERE packageName = :packageName LIMIT 1")
    fun observeAppByPackage(packageName: String): Flow<TrackedAppEntity?>

    @Query(
        "SELECT * FROM daily_app_usage " +
            "WHERE dateKey >= :startDateKey AND dateKey <= :endDateKey"
    )
    fun observeDailyUsageInRange(
        startDateKey: String,
        endDateKey: String
    ): Flow<List<DailyAppUsageEntity>>

    @Query("SELECT * FROM daily_app_usage")
    fun observeAllDailyUsage(): Flow<List<DailyAppUsageEntity>>

    @Query(
        "SELECT * FROM daily_app_usage " +
            "WHERE packageName = :packageName AND dateKey >= :startDateKey AND dateKey <= :endDateKey " +
            "ORDER BY dateKey ASC"
    )
    fun observeDailyUsageForApp(
        packageName: String,
        startDateKey: String,
        endDateKey: String
    ): Flow<List<DailyAppUsageEntity>>

    @Query(
        "SELECT * FROM daily_app_usage WHERE packageName = :packageName ORDER BY dateKey DESC"
    )
    fun observeAllDailyUsageForApp(packageName: String): Flow<List<DailyAppUsageEntity>>

    @Query(
        "SELECT * FROM usage_sessions WHERE dateKey = :dateKey ORDER BY startTimeMs DESC"
    )
    fun observeSessionsForDate(dateKey: String): Flow<List<UsageSessionEntity>>

    @Query(
        "SELECT * FROM usage_sessions WHERE packageName = :packageName " +
            "ORDER BY startTimeMs DESC LIMIT :limit"
    )
    fun observeSessionsForApp(packageName: String, limit: Int): Flow<List<UsageSessionEntity>>

    @Query(
        "SELECT MAX(durationMs) FROM usage_sessions WHERE packageName = :packageName"
    )
    fun observeLongestSessionForApp(packageName: String): Flow<Long?>

    @Query(
        "SELECT * FROM package_lifecycle_events ORDER BY timestampMs DESC, id DESC LIMIT :limit"
    )
    fun observeRecentLifecycleEvents(limit: Int): Flow<List<PackageLifecycleEventEntity>>

    @Query(
        "SELECT * FROM package_lifecycle_events WHERE packageName = :packageName " +
            "ORDER BY timestampMs DESC, id DESC"
    )
    fun observeLifecycleEventsForApp(packageName: String): Flow<List<PackageLifecycleEventEntity>>

    @Query("SELECT COUNT(*) FROM usage_sessions")
    fun observeSessionCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM daily_app_usage")
    fun observeDailyRecordCount(): Flow<Int>

    // --- One-shot queries & permanent upserts (no history-deleting calls on uninstall) ---

    @Query("SELECT * FROM tracked_apps")
    suspend fun getAllAppsOnce(): List<TrackedAppEntity>

    @Query("SELECT * FROM tracked_apps WHERE packageName = :packageName LIMIT 1")
    suspend fun getAppOnce(packageName: String): TrackedAppEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertApps(apps: List<TrackedAppEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertApp(app: TrackedAppEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSessions(sessions: List<UsageSessionEntity>)

    @Query(
        "SELECT packageName, dateKey, " +
            "SUM(durationMs) AS totalTimeMs, " +
            "SUM(CASE WHEN countsAsLaunch = 1 THEN 1 ELSE 0 END) AS launchCount, " +
            "MIN(startTimeMs) AS firstUsedAt, " +
            "MAX(endTimeMs) AS lastUsedAt " +
            "FROM usage_sessions " +
            "WHERE dateKey IN (:dateKeys) " +
            "GROUP BY packageName, dateKey"
    )
    suspend fun aggregateSessionsForDates(dateKeys: List<String>): List<AppDailyAggregateRow>

    @Query("SELECT * FROM daily_app_usage WHERE dateKey IN (:dateKeys)")
    suspend fun getDailyUsageForDates(dateKeys: List<String>): List<DailyAppUsageEntity>

    @Query("SELECT * FROM daily_app_usage ORDER BY dateKey DESC, totalTimeMs DESC")
    suspend fun getAllDailyUsageOnce(): List<DailyAppUsageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDailyUsage(records: List<DailyAppUsageEntity>)

    @Query(
        "SELECT packageName, " +
            "SUM(totalTimeMs) AS totalTimeMs, " +
            "SUM(launchCount) AS totalLaunchCount, " +
            "MIN(firstUsedAt) AS firstUsedAt, " +
            "MAX(lastUsedAt) AS lastUsedAt " +
            "FROM daily_app_usage " +
            "GROUP BY packageName"
    )
    suspend fun getLifetimeRollups(): List<AppLifetimeRollupRow>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLifecycleEvents(events: List<PackageLifecycleEventEntity>)
}
