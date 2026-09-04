package dev.pi0trdotsys.systemhud.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Re-enqueues the periodic widget refresh and re-arms TickAlarm after a device
 * reboot — WorkManager's periodic work survives reboot on its own, but
 * AlarmManager alarms are cleared by the system on every reboot.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            if (SystemStatsWidgetProvider.allWidgetIds(context).isNotEmpty()) {
                SystemStatsWorker.enqueuePeriodic(context)
                TickAlarm.start(context)
            }
        }
    }
}
