package dev.pi0trdotsys.systemhud.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.util.Log
import android.view.View
import android.widget.RemoteViews
import dev.pi0trdotsys.systemhud.MainActivity
import dev.pi0trdotsys.systemhud.R
import dev.pi0trdotsys.systemhud.stats.SystemStats
import dev.pi0trdotsys.systemhud.stats.SystemStatsCollector
import java.util.Locale
import java.util.concurrent.Executors

/**
 * Native home-screen widget (AppWidgetProvider + RemoteViews), styled to match
 * the in-app HUD's card grid (same 12 tiles, same colors) rather than a
 * widget-specific look. Swaps between a compact 2x2 subset and the full
 * 12-card grid based on the widget's current placed size — classic
 * RemoteViews has no Glance-style responsive breakpoints, so a manual swap in
 * onAppWidgetOptionsChanged is the standard approach.
 *
 * Each card's border + key numbers recolor by severity (ok/warn/crit) based on
 * simple, real thresholds (RAM/storage usage, battery level, uptime, core
 * temperature, daily data use) — see [Severity] and the `severityFor*` helpers.
 *
 * Refresh is entirely self-driven (updatePeriodMillis=0 in the widget info xml):
 * SystemStatsWorker gives a WorkManager-floor 15-minute baseline that survives
 * process death, and TickAlarm gives a much faster ~30s cadence since every
 * stat here is a cheap local syscall (no network, unlike a weather widget).
 */
class SystemStatsWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { refreshWidget(context, appWidgetManager, it) }
        SystemStatsWorker.enqueuePeriodic(context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: android.os.Bundle,
    ) {
        refreshWidget(context, appWidgetManager, appWidgetId)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_REFRESH -> {
                val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
                if (id != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    refreshWidget(context, AppWidgetManager.getInstance(context), id)
                }
            }
            ACTION_TICK -> {
                val appWidgetManager = AppWidgetManager.getInstance(context)
                allWidgetIds(context).forEach { id -> refreshWidget(context, appWidgetManager, id) }
            }
        }
    }

    override fun onEnabled(context: Context) {
        SystemStatsWorker.enqueuePeriodic(context)
        TickAlarm.start(context)
    }

    override fun onDisabled(context: Context) {
        SystemStatsWorker.cancelPeriodic(context)
        TickAlarm.stop(context)
    }

    /** Simple three-tier state used to recolor a card's border and its key number. */
    private enum class Severity { OK, WARN, CRIT }

    companion object {
        const val ACTION_REFRESH = "dev.pi0trdotsys.systemhud.ACTION_REFRESH"
        const val ACTION_TICK = "dev.pi0trdotsys.systemhud.ACTION_TICK"
        private const val COMPACT_WIDTH_THRESHOLD_DP = 220
        private const val COMPACT_HEIGHT_THRESHOLD_DP = 250

        private const val GB = 1024.0 * 1024.0 * 1024.0
        private const val MB = 1024.0 * 1024.0

        private val COLOR_OK = Color.parseColor("#f4f4f5")
        private val COLOR_WARN = Color.parseColor("#f59e0b")
        private val COLOR_CRIT = Color.parseColor("#ef4444")
        private val COLOR_GREEN = Color.parseColor("#22c55e")

        private val bgExecutor = Executors.newSingleThreadExecutor()

        fun componentName(context: Context) = ComponentName(context, SystemStatsWidgetProvider::class.java)

        fun allWidgetIds(context: Context): IntArray =
            AppWidgetManager.getInstance(context).getAppWidgetIds(componentName(context))

        fun refreshWidget(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int) {
            bgExecutor.execute {
                try {
                    val rv = buildRemoteViews(context, appWidgetManager, appWidgetId)
                    appWidgetManager.updateAppWidget(appWidgetId, rv)
                } catch (e: Exception) {
                    // Best-effort widget; a single bad refresh must never crash the host process.
                    Log.e("SystemHudWidget", "refresh failed for widget $appWidgetId", e)
                }
            }
        }

        private fun buildRemoteViews(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
        ): RemoteViews {
            val options = appWidgetManager.getAppWidgetOptions(appWidgetId)
            val widthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 280)
            val heightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 340)
            val compact = widthDp < COMPACT_WIDTH_THRESHOLD_DP || heightDp < COMPACT_HEIGHT_THRESHOLD_DP

            val stats = HolderCollector.instance(context).collect()

            val rv = if (compact) buildCompact(context, stats) else buildFull(context, stats)

            val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            val openAppIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openAppPending = PendingIntent.getActivity(context, appWidgetId * 10, openAppIntent, pendingFlags)
            rv.setOnClickPendingIntent(R.id.widget_root, openAppPending)

            if (!compact) {
                val refreshIntent = Intent(context, SystemStatsWidgetProvider::class.java).apply {
                    action = ACTION_REFRESH
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                    data = Uri.parse("refresh://widget/$appWidgetId")
                }
                val refreshPending =
                    PendingIntent.getBroadcast(context, appWidgetId * 10 + 1, refreshIntent, pendingFlags)
                rv.setOnClickPendingIntent(R.id.widget_refresh_btn, refreshPending)
            }

            return rv
        }

        // ---- severity thresholds (real data only — see SystemStats.kt) ----

        private fun severityForPercent(percent: Int, warnAt: Int, critAt: Int): Severity = when {
            percent >= critAt -> Severity.CRIT
            percent >= warnAt -> Severity.WARN
            else -> Severity.OK
        }

        private fun severityForBytesToday(bytes: Long, warnAtBytes: Long, critAtBytes: Long): Severity = when {
            bytes >= critAtBytes -> Severity.CRIT
            bytes >= warnAtBytes -> Severity.WARN
            else -> Severity.OK
        }

        private fun severityForUptime(uptimeSec: Long): Severity = when {
            uptimeSec >= 7 * 86400 -> Severity.CRIT // hasn't restarted in a week+
            uptimeSec >= 3 * 86400 -> Severity.WARN // hasn't restarted in 3+ days
            else -> Severity.OK
        }

        private fun severityForBatteryLevel(stats: SystemStats): Severity {
            if (stats.isCharging) return Severity.OK
            return when {
                stats.batteryPercent <= 15 -> Severity.CRIT
                stats.batteryPercent <= 30 -> Severity.WARN
                else -> Severity.OK
            }
        }

        private fun severityForTemp(tempC: Double?): Severity {
            val t = tempC ?: return Severity.OK
            return when {
                t > 65 -> Severity.CRIT
                t > 45 -> Severity.WARN
                else -> Severity.OK
            }
        }

        private fun severityForVoltage(voltage: Double?): Severity {
            val v = voltage ?: return Severity.OK
            return when {
                v < 3.5 -> Severity.CRIT
                v < 3.8 -> Severity.WARN
                else -> Severity.OK
            }
        }

        private fun cardBgRes(severity: Severity): Int = when (severity) {
            Severity.OK -> R.drawable.widget_card_bg
            Severity.WARN -> R.drawable.widget_card_bg_warn
            Severity.CRIT -> R.drawable.widget_card_bg_crit
        }

        private fun numberColor(severity: Severity): Int = when (severity) {
            Severity.OK -> COLOR_OK
            Severity.WARN -> COLOR_WARN
            Severity.CRIT -> COLOR_CRIT
        }

        /** Applies a card's border tint and, optionally, its big number's text color. */
        private fun RemoteViews.applyCardSeverity(cardId: Int, numberId: Int?, severity: Severity) {
            setInt(cardId, "setBackgroundResource", cardBgRes(severity))
            if (numberId != null) setTextColor(numberId, numberColor(severity))
        }

        /** Shows exactly one of a 3-stacked-bar {ok, warn, crit} set based on severity. */
        private fun RemoteViews.showSeverityBar(okId: Int, warnId: Int, critId: Int, severity: Severity, progress: Int) {
            setViewVisibility(okId, if (severity == Severity.OK) View.VISIBLE else View.GONE)
            setViewVisibility(warnId, if (severity == Severity.WARN) View.VISIBLE else View.GONE)
            setViewVisibility(critId, if (severity == Severity.CRIT) View.VISIBLE else View.GONE)
            setProgressBar(okId, 100, progress, false)
            setProgressBar(warnId, 100, progress, false)
            setProgressBar(critId, 100, progress, false)
        }

        private fun formatBytes(bytes: Long): Pair<String, String> {
            return if (bytes >= GB) {
                String.format(Locale.US, "%.2f", bytes / GB) to "GB"
            } else {
                String.format(Locale.US, "%.0f", bytes / MB) to "MB"
            }
        }

        // ---- layouts ----

        private fun buildCompact(context: Context, stats: SystemStats): RemoteViews {
            val rv = RemoteViews(context.packageName, R.layout.widget_compact)

            val ramSeverity = severityForPercent(stats.ramUsedPercent, warnAt = 70, critAt = 90)
            rv.setTextViewText(R.id.widget_c_ram, "${stats.ramUsedPercent}%")
            rv.applyCardSeverity(R.id.widget_c_card_ram, R.id.widget_c_ram, ramSeverity)

            val diskSeverity = severityForPercent(stats.storageUsedPercent, warnAt = 80, critAt = 95)
            rv.setTextViewText(R.id.widget_c_disk, "${stats.storageUsedPercent}%")
            rv.applyCardSeverity(R.id.widget_c_card_disk, R.id.widget_c_disk, diskSeverity)

            val (remHours, remMinutes) = remainingTime(stats)
            val batterySeverity = severityForBatteryLevel(stats)
            rv.setTextViewText(R.id.widget_c_remaining, String.format(Locale.US, "%02d:%02d", remHours, remMinutes))
            rv.applyCardSeverity(R.id.widget_c_card_remaining, R.id.widget_c_remaining, batterySeverity)

            val (downNum, downUnit) = formatBytes(stats.netDownTodayBytes)
            val downSeverity = severityForBytesToday(
                stats.netDownTodayBytes,
                warnAtBytes = (1.0 * GB).toLong(),
                critAtBytes = (3.0 * GB).toLong(),
            )
            rv.setTextViewText(R.id.widget_c_net, "$downNum$downUnit")
            rv.applyCardSeverity(R.id.widget_c_card_down, R.id.widget_c_net, downSeverity)

            return rv
        }

        private fun buildFull(context: Context, stats: SystemStats): RemoteViews {
            val rv = RemoteViews(context.packageName, R.layout.widget_full)
            val dp = context.resources.displayMetrics.density
            fun dpToPx(v: Int) = (v * dp).toInt()

            // CPU — no public system-wide CPU% API on Android without root; left
            // flat at 0 rather than faked (see SystemStats.kt). No severity: a
            // permanently-0 reading isn't a real signal to color.
            rv.setTextViewText(R.id.widget_cpu_num, "0")
            rv.setProgressBar(R.id.widget_cpu_bar, 100, 0, false)
            rv.setImageViewBitmap(
                R.id.widget_cpu_spark,
                SparklineRenderer.render(List(20) { 0f }, dpToPx(60), dpToPx(14), COLOR_GREEN),
            )

            // RAM
            val ramSeverity = severityForPercent(stats.ramUsedPercent, warnAt = 70, critAt = 90)
            rv.setTextViewText(R.id.widget_ram_num, "${stats.ramUsedPercent}")
            rv.setTextColor(R.id.widget_ram_pct, numberColor(ramSeverity))
            rv.showSeverityBar(
                R.id.widget_ram_bar_ok,
                R.id.widget_ram_bar_warn,
                R.id.widget_ram_bar_crit,
                ramSeverity,
                stats.ramUsedPercent,
            )
            rv.setTextViewText(
                R.id.widget_ram_sub,
                String.format(Locale.US, "%.1f / %.0fGB", stats.ramUsedGb, stats.ramTotalGb),
            )
            rv.applyCardSeverity(R.id.widget_card_ram, R.id.widget_ram_num, ramSeverity)

            // Storage
            val diskSeverity = severityForPercent(stats.storageUsedPercent, warnAt = 80, critAt = 95)
            rv.setTextViewText(R.id.widget_disk_num, "${stats.storageUsedPercent}")
            rv.setTextColor(R.id.widget_disk_pct, numberColor(diskSeverity))
            rv.showSeverityBar(
                R.id.widget_disk_bar_ok,
                R.id.widget_disk_bar_warn,
                R.id.widget_disk_bar_crit,
                diskSeverity,
                stats.storageUsedPercent,
            )
            rv.setTextViewText(R.id.widget_disk_sub, String.format(Locale.US, "%.0fGB total", stats.storageTotalGb))
            rv.applyCardSeverity(R.id.widget_card_disk, R.id.widget_disk_num, diskSeverity)

            // GPU — no public GPU-usage API on Android; left flat at 0, no severity.
            rv.setTextViewText(R.id.widget_gpu_num, "0")
            rv.setProgressBar(R.id.widget_gpu_bar, 100, 0, false)
            rv.setImageViewBitmap(
                R.id.widget_gpu_spark,
                SparklineRenderer.render(List(20) { 0f }, dpToPx(60), dpToPx(14), COLOR_GREEN),
            )

            // Download / upload today (accumulated since local midnight — see
            // SystemStats.kt; TrafficStats only gives a since-boot total, not a
            // daily one).
            val (downNum, downUnit) = formatBytes(stats.netDownTodayBytes)
            val downSeverity = severityForBytesToday(
                stats.netDownTodayBytes,
                warnAtBytes = (1.0 * GB).toLong(),
                critAtBytes = (3.0 * GB).toLong(),
            )
            rv.setTextViewText(R.id.widget_netdown_num, downNum)
            rv.setTextViewText(R.id.widget_netdown_unit, downUnit)
            rv.applyCardSeverity(R.id.widget_card_down, R.id.widget_netdown_num, downSeverity)

            val (upNum, upUnit) = formatBytes(stats.netUpTodayBytes)
            val upSeverity = severityForBytesToday(
                stats.netUpTodayBytes,
                warnAtBytes = (200.0 * MB).toLong(),
                critAtBytes = (1.0 * GB).toLong(),
            )
            rv.setTextViewText(R.id.widget_netup_num, upNum)
            rv.setTextViewText(R.id.widget_netup_unit, upUnit)
            rv.applyCardSeverity(R.id.widget_card_up, R.id.widget_netup_num, upSeverity)

            // Remaining battery time (real derived estimate — see remainingTime())
            val (remHours, remMinutes) = remainingTime(stats)
            val batterySeverity = severityForBatteryLevel(stats)
            rv.setTextViewText(R.id.widget_remaining_time, String.format(Locale.US, "%02d:%02d", remHours, remMinutes))
            rv.setTextColor(R.id.widget_remaining_time, numberColor(batterySeverity))
            rv.setTextViewText(R.id.widget_remaining_status, if (stats.isCharging) "CHARGING" else "DISCHARGING")
            rv.setTextColor(
                R.id.widget_remaining_status,
                if (stats.isCharging) COLOR_GREEN else numberColor(batterySeverity),
            )
            rv.applyCardSeverity(R.id.widget_card_remaining, null, batterySeverity)

            // Voltage
            val voltage = stats.batteryVoltageV ?: 0.0
            val voltageSeverity = severityForVoltage(stats.batteryVoltageV)
            rv.setTextViewText(R.id.widget_voltage_num, String.format(Locale.US, "%.2f", voltage))
            val segments = if (voltage >= 3.95) 3 else if (voltage >= 3.8) 2 else 1
            val amber = Color.parseColor("#f59e0b")
            val dim = Color.parseColor("#27272a")
            rv.setInt(R.id.widget_volt_seg1, "setBackgroundColor", if (segments >= 1) amber else dim)
            rv.setInt(R.id.widget_volt_seg2, "setBackgroundColor", if (segments >= 2) amber else dim)
            rv.setInt(R.id.widget_volt_seg3, "setBackgroundColor", if (segments >= 3) amber else dim)
            rv.applyCardSeverity(R.id.widget_card_voltage, R.id.widget_voltage_num, voltageSeverity)

            // Charge counter — Android has no public design-capacity API, so no
            // "design" comparison is shown; just the real current charge.
            val chargeMah = stats.batteryChargeCounterMah?.let { Math.round(it).toInt() }
            rv.setTextViewText(R.id.widget_capacity_num, chargeMah?.toString() ?: "----")

            // Health — Android exposes only a coarse GOOD/OVERHEAT/DEAD status, not
            // a %, so this is left at a flat nominal value rather than measured.
            rv.setTextViewText(R.id.widget_health_num, "100")

            // Temp (battery temperature is the closest real hardware temperature
            // Android exposes to apps)
            val temp = stats.batteryTempC
            val tempSeverity = severityForTemp(temp)
            rv.setTextViewText(R.id.widget_coretemp_num, temp?.let { String.format(Locale.US, "%.1f", it) } ?: "--")
            rv.setTextColor(R.id.widget_coretemp_num, numberColor(tempSeverity))
            rv.setTextColor(R.id.widget_coretemp_unit, numberColor(tempSeverity))
            val tempProgress = temp?.coerceIn(0.0, 100.0)?.toInt() ?: 0
            rv.showSeverityBar(
                R.id.widget_coretemp_bar_ok,
                R.id.widget_coretemp_bar_warn,
                R.id.widget_coretemp_bar_crit,
                tempSeverity,
                tempProgress,
            )
            rv.applyCardSeverity(R.id.widget_card_temp, null, tempSeverity)

            // Uptime — flagged once the device has gone a while without a real
            // restart, since a long-lived process can accumulate memory/battery
            // drain issues that a reboot clears.
            val days = stats.uptimeSec / 86400
            val hours = (stats.uptimeSec % 86400) / 3600
            val minutes = (stats.uptimeSec % 3600) / 60
            val seconds = stats.uptimeSec % 60
            val uptimeSeverity = severityForUptime(stats.uptimeSec)
            rv.setTextViewText(R.id.widget_uptime_short, String.format(Locale.US, "${days}d %02dh", hours))
            rv.setTextColor(R.id.widget_uptime_short, numberColor(uptimeSeverity))
            rv.setTextViewText(R.id.widget_uptime_long, String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds))
            rv.setTextViewText(
                R.id.widget_uptime_hint,
                when (uptimeSeverity) {
                    Severity.CRIT -> "restart advised"
                    Severity.WARN -> "consider a restart"
                    Severity.OK -> ""
                },
            )
            rv.setTextColor(R.id.widget_uptime_hint, numberColor(uptimeSeverity))
            rv.applyCardSeverity(R.id.widget_card_uptime, null, uptimeSeverity)

            return rv
        }

        private fun remainingTime(stats: SystemStats): Pair<Int, Int> {
            if (stats.isCharging) return 0 to 0
            val charge = stats.batteryChargeCounterMah
            val current = stats.batteryCurrentMa
            if (charge == null || current == null || current <= 0) return 0 to 0
            val totalMinutes = ((charge / current) * 60).toInt().coerceAtLeast(0)
            return (totalMinutes / 60) to (totalMinutes % 60)
        }
    }
}

/**
 * A single collector instance per process — network throughput needs consecutive
 * samples, so a fresh collector on every call would always read 0 KB/s.
 */
private object HolderCollector {
    @Volatile
    private var cached: SystemStatsCollector? = null

    fun instance(context: Context): SystemStatsCollector {
        return cached ?: synchronized(this) {
            cached ?: SystemStatsCollector(context.applicationContext).also { cached = it }
        }
    }
}
