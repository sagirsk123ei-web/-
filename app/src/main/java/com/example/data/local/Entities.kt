package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Permanent catalog entry for every detected Android package.
 * Rows are NEVER deleted on uninstall so label, cached icon, and history stay intact
 * and automatically reconnect if the same packageName is reinstalled later.
 */
@Entity(
    tableName = "tracked_apps",
    indices = [
        Index(value = ["isInstalled"]),
        Index(value = ["appName"])
    ]
)
data class TrackedAppEntity(
    @PrimaryKey val packageName: String,
    val appName: String,
    val iconPath: String? = null,
    val isInstalled: Boolean = true,
    val isSystemApp: Boolean = false,
    val isHiddenFromLauncher: Boolean = false,
    val isVisibilityRestricted: Boolean = false,
    val versionName: String? = null,
    val versionCode: Long = 0L,
    val firstInstallTime: Long? = null,
    val lastUpdateTime: Long? = null,
    val firstSeenAt: Long,
    val lastSeenAt: Long,
    val uninstalledAt: Long? = null,
    val reinstalledAt: Long? = null,
    val uninstallCount: Int = 0,
    val reinstallCount: Int = 0,
    val firstUsedAt: Long? = null,
    val lastUsedAt: Long? = null,
    val totalTimeMs: Long = 0L,
    val totalLaunchCount: Int = 0
)

/**
 * Individual foreground app usage segment split cleanly at local midnight boundaries.
 * Deterministic [sessionKey] ("${packageName}_${startTimeMs}") guarantees idempotent upserts
 * across overlapping UsageEvents scans without double-counting.
 */
@Entity(
    tableName = "usage_sessions",
    indices = [
        Index(value = ["dateKey", "startTimeMs"]),
        Index(value = ["packageName", "startTimeMs"])
    ]
)
data class UsageSessionEntity(
    @PrimaryKey val sessionKey: String,
    val packageName: String,
    val dateKey: String,
    val startTimeMs: Long,
    val endTimeMs: Long,
    val durationMs: Long,
    val hourOfDay: Int,
    val countsAsLaunch: Boolean = true,
    val isOngoing: Boolean = false
)

/**
 * Permanent per-app, per-local-day summary retained even after Android purges
 * its UsageStatsService ring buffer or after the app is uninstalled.
 */
@Entity(
    tableName = "daily_app_usage",
    indices = [
        Index(value = ["dateKey"]),
        Index(value = ["packageName", "dateKey"])
    ]
)
data class DailyAppUsageEntity(
    @PrimaryKey val recordKey: String,
    val packageName: String,
    val dateKey: String,
    val totalTimeMs: Long,
    val launchCount: Int,
    val firstUsedAt: Long?,
    val lastUsedAt: Long?,
    val source: String,
    val isEstimatedLaunchCount: Boolean = false,
    val updatedAt: Long
) {
    companion object {
        const val SOURCE_EVENTS = "EVENTS"
        const val SOURCE_SYSTEM_BUCKET = "SYSTEM_BUCKET"

        fun key(packageName: String, dateKey: String): String = "${packageName}_$dateKey"
    }
}

/**
 * Audit trail of install, detection, update, uninstall, and reinstall events
 * for tracked packages.
 */
@Entity(
    tableName = "package_lifecycle_events",
    indices = [
        Index(value = ["packageName", "timestampMs"]),
        Index(value = ["timestampMs"])
    ]
)
data class PackageLifecycleEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val packageName: String,
    val appName: String,
    val eventType: String,
    val timestampMs: Long,
    val versionName: String? = null,
    val details: String? = null
) {
    companion object {
        const val TYPE_DETECTED = "DETECTED"
        const val TYPE_INSTALLED = "INSTALLED"
        const val TYPE_UPDATED = "UPDATED"
        const val TYPE_UNINSTALLED = "UNINSTALLED"
        const val TYPE_REINSTALLED = "REINSTALLED"
    }
}
