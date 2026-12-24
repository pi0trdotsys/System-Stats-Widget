package dev.pi0trdotsys.systemhud.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.SystemClock

/**
 * Repeating AlarmManager tick (~30s) that pushes a fresh RemoteViews read to
 * every placed widget. All reads on a tick are local (latency and Android support
 * come from SystemStatsWorker's last run), so unlike a weather widget's blink-only
 * tick, this one can afford to redo the *entire* stat read on every fire and still
 * stay cheap.
 *
 * AlarmManager alarms are cleared by the system on every reboot (unlike
 * WorkManager's periodic work) and must be re-armed explicitly — see BootReceiver.
 */
object TickAlarm {
    private const val INTERVAL_MS = 30_000L

    private fun pendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, SystemStatsWidgetProvider::class.java).apply {
            action = SystemStatsWidgetProvider.ACTION_TICK
        }
        return PendingIntent.getBroadcast(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun start(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.setInexactRepeating(
            AlarmManager.ELAPSED_REALTIME,
            SystemClock.elapsedRealtime() + INTERVAL_MS,
            INTERVAL_MS,
            pendingIntent(context),
        )
    }

    fun stop(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.cancel(pendingIntent(context))
    }
}
