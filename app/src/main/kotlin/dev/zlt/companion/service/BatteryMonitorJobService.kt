package dev.zlt.companion.service

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import dev.zlt.companion.data.BatteryMonitor
import dev.zlt.companion.data.RouterRepository
import dev.zlt.companion.data.SettingsStore
import dev.zlt.companion.util.BatteryNotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Periodic background check for the router's battery level so low-battery
 * alerts can fire even when the app is not in the foreground.
 */
class BatteryMonitorJobService : JobService() {

    private var scope: CoroutineScope? = null
    private var activeJob: Job? = null

    override fun onStartJob(params: JobParameters?): Boolean {
        val jobScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope = jobScope
        activeJob = jobScope.launch {
            try {
                val store = SettingsStore(applicationContext)
                val settings = store.current()
                if (!settings.isConfigured || settings.demoMode || !settings.lowBatteryAlertEnabled) {
                    return@launch
                }

                val snapshot = RouterRepository.from(store).snapshot()
                val alreadyNotified = store.isLowBatteryNotified()
                val decision = BatteryMonitor.evaluate(
                    percent = snapshot.status.batteryPercent,
                    isCharging = snapshot.status.isCharging,
                    enabled = settings.lowBatteryAlertEnabled,
                    threshold = settings.lowBatteryThreshold,
                    alreadyNotified = alreadyNotified,
                )

                if (decision.nextNotifiedState != alreadyNotified) {
                    store.setLowBatteryNotified(decision.nextNotifiedState)
                }
                val pct = snapshot.status.batteryPercent
                if (decision.shouldNotify && pct != null) {
                    BatteryNotificationHelper.showLowBatteryNotification(
                        context = applicationContext,
                        percent = pct,
                        threshold = settings.lowBatteryThreshold,
                    )
                }
            } catch (_: Exception) {
                // Router may simply be out of range when away from the hotspot.
            } finally {
                jobFinished(params, false)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        activeJob?.cancel()
        scope?.cancel()
        return true
    }

    companion object {
        private const val JOB_ID = 3001
        private const val INTERVAL_MS = 15L * 60L * 1000L

        fun syncSchedule(context: Context, enabled: Boolean) {
            if (enabled) schedule(context) else cancel(context)
        }

        fun schedule(context: Context) {
            val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as JobScheduler
            if (scheduler.getPendingJob(JOB_ID) != null) return

            val component = ComponentName(context, BatteryMonitorJobService::class.java)
            val info = JobInfo.Builder(JOB_ID, component)
                .setPeriodic(INTERVAL_MS)
                .setPersisted(false)
                .build()
            try {
                scheduler.schedule(info)
            } catch (_: Exception) {
                // Ignore if JobScheduler rejects scheduling on this device state.
            }
        }

        fun cancel(context: Context) {
            val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as JobScheduler
            scheduler.cancel(JOB_ID)
        }
    }
}
