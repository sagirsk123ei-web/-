package com.example.tracking

import android.app.job.JobParameters
import android.app.job.JobService
import com.example.DanzzyApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Background JobService triggered by Android's JobScheduler to copy UsageEvents snapshots
 * and reconcile package install/update/uninstall state into the permanent Room database.
 */
class UsageSyncJobService : JobService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var activeJob: Job? = null

    override fun onStartJob(params: JobParameters?): Boolean {
        val app = application as? DanzzyApplication ?: return false
        activeJob?.cancel()
        activeJob = scope.launch {
            var reschedule = false
            try {
                app.repository.syncNow(runDailyBackfill = false)
            } catch (_: Throwable) {
                reschedule = true
            } finally {
                jobFinished(params, reschedule)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        activeJob?.cancel()
        return true
    }
}
