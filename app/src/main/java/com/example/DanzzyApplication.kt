package com.example

import android.app.Application
import com.example.data.local.AppDatabase
import com.example.data.local.TrackerPreferences
import com.example.data.repository.UsageTrackerRepository
import com.example.tracking.AppIconCache
import com.example.tracking.SystemEventReceiver
import com.example.tracking.UsageStatsCollector
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class DanzzyApplication : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var database: AppDatabase
        private set

    lateinit var preferences: TrackerPreferences
        private set

    lateinit var iconCache: AppIconCache
        private set

    lateinit var repository: UsageTrackerRepository
        private set

    private var packageObserver: SystemEventReceiver? = null

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.getInstance(this)
        preferences = TrackerPreferences(this)
        iconCache = AppIconCache(this)
        val collector = UsageStatsCollector(this)
        repository = UsageTrackerRepository(
            context = this,
            dao = database.trackerDao(),
            preferences = preferences,
            collector = collector,
            iconCache = iconCache
        )

        runCatching {
            packageObserver = SystemEventReceiver.registerDynamicPackageObserver(this)
        }

        appScope.launch {
            repository.ensureBackgroundSyncConfigured()
        }
    }
}
