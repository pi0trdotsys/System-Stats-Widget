package dev.pi0trdotsys.systemhud.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequest
import androidx.work.Worker
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

/**
 * Battery-friendly baseline refresh that survives process death and reboot
 * (re-armed by BootReceiver). WorkManager's real minimum period is 15 minutes —
 * TickAlarm covers the much faster "looks live" cadence in between.
 */
class SystemStatsWorker(context: Context, params: WorkerParameters) : Worker(context, params) {

    override fun doWork(): Result {
        val context = applicationContext
        val appWidgetManager = AppWidgetManager.getInstance(context)
        SystemStatsWidgetProvider.allWidgetIds(context).forEach { id ->
            try {
                SystemStatsWidgetProvider.refreshWidget(context, appWidgetManager, id)
            } catch (e: Exception) {
                // best-effort, continue with the next widget
            }
        }
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "system_stats_widget_periodic_refresh"

        fun enqueuePeriodic(context: Context) {
            val request = PeriodicWorkRequest.Builder(SystemStatsWorker::class.java, 15, TimeUnit.MINUTES).build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }

        fun cancelPeriodic(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        }
    }
}
