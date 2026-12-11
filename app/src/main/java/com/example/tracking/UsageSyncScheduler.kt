package com.example.tracking

import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Context
import android.os.Build

/**
 * Schedules a battery-efficient persisted periodic JobScheduler task so usage telemetry is
 * archived into Room regularly without running a power-hungry polling loop.
 */
object UsageSyncScheduler {

    private const val SYNC_JOB_ID = 4109
    private const val MIN_PERIOD_MINUTES = 15L

    fun schedulePeriodicSync(context: Context, intervalMinutes: Int): Boolean {
        val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler
            ?: return false
        val periodMs = intervalMinutes.toLong().coerceAtLeast(MIN_PERIOD_MINUTES) * 60_000L
        val flexMs = (periodMs / 3L).coerceAtLeast(5L * 60_000L)

        val component = ComponentName(context.applicationContext, UsageSyncJobService::class.java)
        val builder = JobInfo.Builder(SYNC_JOB_ID, component)
            .setPersisted(true)
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_NONE)
            .setPeriodic(periodMs, flexMs)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            builder.setRequiresBatteryNotLow(false)
        }

        return runCatching {
            scheduler.schedule(builder.build()) == JobScheduler.RESULT_SUCCESS
        }.getOrDefault(false)
    }

    fun cancelPeriodicSync(context: Context) {
        val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler
            ?: return
        runCatching { scheduler.cancel(SYNC_JOB_ID) }
    }

    fun isSyncScheduled(context: Context): Boolean {
        val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler
            ?: return false
        return runCatching {
            scheduler.getPendingJob(SYNC_JOB_ID) != null
        }.getOrDefault(false)
    }
}
