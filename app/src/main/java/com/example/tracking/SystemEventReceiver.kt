package com.example.tracking

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.UserManager
import androidx.core.content.ContextCompat
import com.example.DanzzyApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Resumes periodic tracking after device reboot or app update, and reacts promptly to package
 * install, update, and permanent removal broadcasts without deleting stored history.
 */
class SystemEventReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return

        // Avoid reading credential-encrypted Room/DataStore while device is still locked in Direct Boot.
        val userManager = context.getSystemService(Context.USER_SERVICE) as? UserManager
        if (userManager != null && !userManager.isUserUnlocked) {
            return
        }

        val app = context.applicationContext as? DanzzyApplication ?: return
        val pendingResult = goAsync()

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                withTimeoutOrNull(MAX_RECEIVER_WORK_MS) {
                    when (action) {
                        Intent.ACTION_BOOT_COMPLETED,
                        QUICKBOOT_ACTION,
                        Intent.ACTION_MY_PACKAGE_REPLACED -> {
                            val now = System.currentTimeMillis()
                            if (action != Intent.ACTION_MY_PACKAGE_REPLACED) {
                                app.preferences.recordBootResumed(now)
                            }
                            val settings = app.preferences.getSettingsOnce()
                            if (settings.autoSyncEnabled) {
                                UsageSyncScheduler.schedulePeriodicSync(context, settings.syncIntervalMinutes)
                            }
                            app.repository.syncNow(runDailyBackfill = false)
                        }

                        Intent.ACTION_PACKAGE_FULLY_REMOVED -> {
                            val pkg = intent.data?.schemeSpecificPart
                            if (!pkg.isNullOrBlank() && pkg != context.packageName) {
                                app.repository.markPackageUninstalled(pkg)
                            }
                        }

                        Intent.ACTION_PACKAGE_REMOVED -> {
                            val replacing = intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)
                            val pkg = intent.data?.schemeSpecificPart
                            if (!replacing && !pkg.isNullOrBlank() && pkg != context.packageName) {
                                app.repository.markPackageUninstalled(pkg)
                            }
                        }

                        Intent.ACTION_PACKAGE_ADDED,
                        Intent.ACTION_PACKAGE_REPLACED -> {
                            val pkg = intent.data?.schemeSpecificPart
                            if (!pkg.isNullOrBlank()) {
                                app.repository.reconcileSinglePackage(pkg)
                            }
                        }
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val QUICKBOOT_ACTION = "android.intent.action.QUICKBOOT_POWERON"
        private const val MAX_RECEIVER_WORK_MS = 8_000L

        fun registerDynamicPackageObserver(context: Context): SystemEventReceiver {
            val receiver = SystemEventReceiver()
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_PACKAGE_ADDED)
                addAction(Intent.ACTION_PACKAGE_REMOVED)
                addAction(Intent.ACTION_PACKAGE_REPLACED)
                addAction(Intent.ACTION_PACKAGE_FULLY_REMOVED)
                addDataScheme("package")
            }
            ContextCompat.registerReceiver(
                context.applicationContext,
                receiver,
                filter,
                ContextCompat.RECEIVER_EXPORTED
            )
            return receiver
        }
    }
}
