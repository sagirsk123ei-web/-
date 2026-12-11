package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.trackerDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "danzzy_tracker_prefs"
)

data class TrackerSettings(
    val dailyGoalMinutes: Int = 240,
    val autoSyncEnabled: Boolean = true,
    val syncIntervalMinutes: Int = 30,
    val includeSystemAppsOnDashboard: Boolean = true,
    val lastSyncAtMs: Long? = null,
    val lastSyncedEventAtMs: Long = 0L,
    val lastBootResumedAtMs: Long? = null,
    val initialCatalogSeeded: Boolean = false
)

class TrackerPreferences(context: Context) {

    private val dataStore = context.applicationContext.trackerDataStore

    val settingsFlow: Flow<TrackerSettings> = dataStore.data.map { prefs ->
        TrackerSettings(
            dailyGoalMinutes = prefs[KEY_DAILY_GOAL_MINUTES] ?: 240,
            autoSyncEnabled = prefs[KEY_AUTO_SYNC_ENABLED] ?: true,
            syncIntervalMinutes = prefs[KEY_SYNC_INTERVAL_MINUTES] ?: 30,
            includeSystemAppsOnDashboard = prefs[KEY_INCLUDE_SYSTEM_DASHBOARD] ?: true,
            lastSyncAtMs = prefs[KEY_LAST_SYNC_AT],
            lastSyncedEventAtMs = prefs[KEY_LAST_SYNCED_EVENT_AT] ?: 0L,
            lastBootResumedAtMs = prefs[KEY_LAST_BOOT_RESUMED_AT],
            initialCatalogSeeded = prefs[KEY_INITIAL_CATALOG_SEEDED] ?: false
        )
    }

    suspend fun getSettingsOnce(): TrackerSettings = settingsFlow.first()

    suspend fun setDailyGoalMinutes(minutes: Int) {
        dataStore.edit { it[KEY_DAILY_GOAL_MINUTES] = minutes.coerceIn(30, 720) }
    }

    suspend fun setAutoSyncEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_AUTO_SYNC_ENABLED] = enabled }
    }

    suspend fun setSyncIntervalMinutes(minutes: Int) {
        dataStore.edit { it[KEY_SYNC_INTERVAL_MINUTES] = minutes.coerceIn(15, 240) }
    }

    suspend fun setIncludeSystemAppsOnDashboard(include: Boolean) {
        dataStore.edit { it[KEY_INCLUDE_SYSTEM_DASHBOARD] = include }
    }

    suspend fun recordSyncCompletion(syncTimeMs: Long, latestEventTimeMs: Long, catalogSeeded: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_LAST_SYNC_AT] = syncTimeMs
            if (latestEventTimeMs > (prefs[KEY_LAST_SYNCED_EVENT_AT] ?: 0L)) {
                prefs[KEY_LAST_SYNCED_EVENT_AT] = latestEventTimeMs
            }
            if (catalogSeeded) {
                prefs[KEY_INITIAL_CATALOG_SEEDED] = true
            }
        }
    }

    suspend fun recordBootResumed(bootTimeMs: Long) {
        dataStore.edit { it[KEY_LAST_BOOT_RESUMED_AT] = bootTimeMs }
    }

    companion object {
        private val KEY_DAILY_GOAL_MINUTES = intPreferencesKey("daily_goal_minutes")
        private val KEY_AUTO_SYNC_ENABLED = booleanPreferencesKey("auto_sync_enabled")
        private val KEY_SYNC_INTERVAL_MINUTES = intPreferencesKey("sync_interval_minutes")
        private val KEY_INCLUDE_SYSTEM_DASHBOARD = booleanPreferencesKey("include_system_dashboard")
        private val KEY_LAST_SYNC_AT = longPreferencesKey("last_sync_at")
        private val KEY_LAST_SYNCED_EVENT_AT = longPreferencesKey("last_synced_event_at")
        private val KEY_LAST_BOOT_RESUMED_AT = longPreferencesKey("last_boot_resumed_at")
        private val KEY_INITIAL_CATALOG_SEEDED = booleanPreferencesKey("initial_catalog_seeded")
    }
}
