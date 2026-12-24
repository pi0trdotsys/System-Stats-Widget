package dev.pi0trdotsys.systemhud.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Log
import android.util.SizeF
import android.widget.RemoteViews
import dev.pi0trdotsys.systemhud.AppLanguage
import dev.pi0trdotsys.systemhud.MainActivity
import dev.pi0trdotsys.systemhud.R
import dev.pi0trdotsys.systemhud.stats.DeviceInfo
import dev.pi0trdotsys.systemhud.stats.OnlineStatus
import dev.pi0trdotsys.systemhud.stats.OnlineStatusReader
import dev.pi0trdotsys.systemhud.stats.SystemStats
import dev.pi0trdotsys.systemhud.stats.SystemStatsCollector
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

/**
 * Native home-screen widget (AppWidgetProvider + RemoteViews), drawn as a small
 * macOS-style terminal window: title bar with traffic lights and a
 * `device_info.sh` title, the script's "output" (what this phone is), then a
 * grid of live metric tiles.
 *
 * ## What it shows, and what it deliberately doesn't
 *
 * Every number is a real reading — see SystemStats.kt and DeviceInfo.kt. The
 * earlier CPU%, GPU% and battery-health% tiles are gone rather than fixed:
 * Android has no public system-wide CPU-load or GPU-usage API, and
 * BatteryManager reports only a coarse GOOD/OVERHEAT/DEAD status instead of a
 * wear percentage, so on an unrooted phone those three could only ever display
 * a hardcoded 0/0/100. The space they occupied now carries device identity,
 * which the platform does report truthfully.
 *
 * ## Sizing
 *
 * Four layouts cover the resize range — [Variant]. On Android 12+ all the
 * applicable ones are handed to the launcher at once via the sized-RemoteViews
 * constructor, so resizing switches layout instantly and without waking this
 * provider; on older versions (and on launchers that don't report their sizes)
 * a single layout is picked from the options bundle instead.
 *
 * ## Refresh
 *
 * Self-driven, since updatePeriodMillis=0 in the widget-info xml:
 * SystemStatsWorker gives a WorkManager-floor 15-minute baseline that survives
 * process death, and TickAlarm gives a ~30s cadence, which is affordable
 * because every stat here is a cheap local syscall. The two readings that need
 * the network (OnlineStatus.kt) are measured only by the worker and after a tap
 * on the refresh button; ticks show the last known answer.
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
                    SystemStatsWorker.runNow(context)
                }
            }
            ACTION_TICK, Intent.ACTION_LOCALE_CHANGED -> refreshAll(context)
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

    /**
     * The four layouts, smallest first. Which metrics each one carries is a
     * content decision baked into the layout xml; this enum only maps a
     * measured size onto one of them.
     */
    private enum class Variant(val layout: Int) {
        /** 1 cell tall (2x1..4x1). No chrome, three numbers, no refresh button. */
        NANO(R.layout.widget_nano),

        /** ~2x2..3x2. Window chrome, one device line, four headline tiles. */
        COMPACT(R.layout.widget_compact),

        /** ~4x3..4x4. Three identity lines, six tiles. */
        MEDIUM(R.layout.widget_medium),

        /** ~4x5 and up. Prompt line, three identity lines, all nine tiles. */
        FULL(R.layout.widget_full),
        ;

        val hasChrome: Boolean get() = this != NANO
        val hasIdentity: Boolean get() = this != NANO
        val hasPromptLine: Boolean get() = this == FULL
    }

    companion object {
        const val ACTION_REFRESH = "dev.pi0trdotsys.systemhud.ACTION_REFRESH"
        const val ACTION_TICK = "dev.pi0trdotsys.systemhud.ACTION_TICK"

        private const val GB = 1024.0 * 1024.0 * 1024.0
        private const val MB = 1024.0 * 1024.0

        /**
         * Daily-traffic meters need a ceiling to fill against; these are the same
         * numbers the crit thresholds use, so a full meter and a red tile mean
         * the same thing.
         */
        private const val DOWN_BUDGET_BYTES = 3.0 * GB
        private const val UP_BUDGET_BYTES = 1.0 * GB

        /** Li-ion operating window, used to scale the voltage meter. */
        private const val VOLT_MIN = 3.2
        private const val VOLT_MAX = 4.45

        /** The uptime meter fills over the same week that triggers "reboot now". */
        private const val UPTIME_BUDGET_SEC = 7.0 * 86400

        private val bgExecutor = Executors.newSingleThreadExecutor()

        /**
         * Safe as a shared instance because every format call happens on
         * [bgExecutor], which is single-threaded — SimpleDateFormat is not
         * thread-safe and this is the only thing that touches it.
         */
        private val clock = SimpleDateFormat("HH:mm:ss", Locale.US)

        @Volatile
        private var cachedPalette: Palette? = null

        /**
         * Resolved once per process. The colors are plain, theme-independent
         * resources, so there's nothing to invalidate.
         */
        private fun palette(context: Context): Palette = cachedPalette ?: synchronized(this) {
            cachedPalette ?: Palette(context.applicationContext).also { cachedPalette = it }
        }

        fun componentName(context: Context) = ComponentName(context, SystemStatsWidgetProvider::class.java)

        fun allWidgetIds(context: Context): IntArray =
            AppWidgetManager.getInstance(context).getAppWidgetIds(componentName(context))

        fun refreshAll(context: Context) {
            val appWidgetManager = AppWidgetManager.getInstance(context)
            allWidgetIds(context).forEach { id -> refreshWidget(context, appWidgetManager, id) }
        }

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

        // ---- size -> layout --------------------------------------------------

        /**
         * Thresholds are the minimum height each layout actually needs once its
         * title bar, identity rows and tile rows are stacked, plus a little
         * slack. Width matters much less: tiles are weighted, so they stretch,
         * but three columns stop being readable much below 250dp.
         */
        /**
         * The launcher's reported display sizes, or null when it doesn't publish
         * them (which some OEM launchers don't, even on new platform versions).
         *
         * The type-safe `getParcelableArrayList(key, clazz)` overload only exists
         * from API 33, so 31 and 32 go through the deprecated one.
         */
        @Suppress("DEPRECATION")
        private fun reportedSizes(options: android.os.Bundle): List<SizeF>? = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                options.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, SizeF::class.java)
            } else {
                options.getParcelableArrayList<SizeF>(AppWidgetManager.OPTION_APPWIDGET_SIZES)
            }
        }.getOrNull()?.filter { it.width > 0 && it.height > 0 }

        private fun variantFor(widthDp: Int, heightDp: Int): Variant = when {
            heightDp < 130 -> Variant.NANO
            widthDp < 250 || heightDp < 200 -> Variant.COMPACT
            heightDp < 305 -> Variant.MEDIUM
            else -> Variant.FULL
        }

        private fun buildRemoteViews(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
        ): RemoteViews {
            val stats = HolderCollector.instance(context).collect()
            val device = DeviceInfo.current()
            val online = OnlineStatusReader(context).current()
            val options = appWidgetManager.getAppWidgetOptions(appWidgetId)

            // Android 12+: hand the launcher one layout per size it reports, and
            // it swaps between them itself as the widget is resized.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val sizes = reportedSizes(options)
                if (!sizes.isNullOrEmpty()) {
                    // The launcher reports one size per orientation it will display
                    // the widget at, and expects a layout keyed to each. Two sizes
                    // often resolve to the same variant; each still needs its own
                    // RemoteViews instance, since the map's values aren't shared.
                    return RemoteViews(
                        sizes.associateWith { size ->
                            val variant = variantFor(size.width.toInt(), size.height.toInt())
                            bind(context, variant, stats, device, online, appWidgetId)
                        },
                    )
                }
            }

            // Pre-12, or a launcher that doesn't report sizes: a single layout,
            // chosen from the min-size the options bundle does carry.
            val widthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250)
            val heightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 300)
            return bind(context, variantFor(widthDp, heightDp), stats, device, online, appWidgetId)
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

        // ---- painting helpers ------------------------------------------------

        private fun cardBgRes(severity: Severity): Int = when (severity) {
            Severity.OK -> R.drawable.widget_card_bg
            Severity.WARN -> R.drawable.widget_card_bg_warn
            Severity.CRIT -> R.drawable.widget_card_bg_crit
        }

        private fun badgeBgRes(severity: Severity): Int = when (severity) {
            Severity.OK -> R.drawable.widget_badge_ok
            Severity.WARN -> R.drawable.widget_badge_warn
            Severity.CRIT -> R.drawable.widget_badge_crit
        }

        /**
         * Meter cell ids, by tile prefix. Written out rather than looked up by
         * resource name: RemoteViews needs the ids at build time, and a typo here
         * should be a compile error, not a silently dead meter.
         */
        private val METER_SEGMENTS: Map<String, IntArray> = mapOf(
            "ram" to intArrayOf(
                R.id.ram_seg0, R.id.ram_seg1, R.id.ram_seg2, R.id.ram_seg3, R.id.ram_seg4,
                R.id.ram_seg5, R.id.ram_seg6, R.id.ram_seg7, R.id.ram_seg8, R.id.ram_seg9,
            ),
            "disk" to intArrayOf(
                R.id.disk_seg0, R.id.disk_seg1, R.id.disk_seg2, R.id.disk_seg3, R.id.disk_seg4,
                R.id.disk_seg5, R.id.disk_seg6, R.id.disk_seg7, R.id.disk_seg8, R.id.disk_seg9,
            ),
            "temp" to intArrayOf(
                R.id.temp_seg0, R.id.temp_seg1, R.id.temp_seg2, R.id.temp_seg3, R.id.temp_seg4,
                R.id.temp_seg5, R.id.temp_seg6, R.id.temp_seg7, R.id.temp_seg8, R.id.temp_seg9,
            ),
            "batt" to intArrayOf(
                R.id.batt_seg0, R.id.batt_seg1, R.id.batt_seg2, R.id.batt_seg3, R.id.batt_seg4,
                R.id.batt_seg5, R.id.batt_seg6, R.id.batt_seg7, R.id.batt_seg8, R.id.batt_seg9,
            ),
            "volt" to intArrayOf(
                R.id.volt_seg0, R.id.volt_seg1, R.id.volt_seg2, R.id.volt_seg3, R.id.volt_seg4,
                R.id.volt_seg5, R.id.volt_seg6, R.id.volt_seg7, R.id.volt_seg8, R.id.volt_seg9,
            ),
            "down" to intArrayOf(
                R.id.down_seg0, R.id.down_seg1, R.id.down_seg2, R.id.down_seg3, R.id.down_seg4,
                R.id.down_seg5, R.id.down_seg6, R.id.down_seg7, R.id.down_seg8, R.id.down_seg9,
            ),
            "up" to intArrayOf(
                R.id.up_seg0, R.id.up_seg1, R.id.up_seg2, R.id.up_seg3, R.id.up_seg4,
                R.id.up_seg5, R.id.up_seg6, R.id.up_seg7, R.id.up_seg8, R.id.up_seg9,
            ),
            "upt" to intArrayOf(
                R.id.upt_seg0, R.id.upt_seg1, R.id.upt_seg2, R.id.upt_seg3, R.id.upt_seg4,
                R.id.upt_seg5, R.id.upt_seg6, R.id.upt_seg7, R.id.upt_seg8, R.id.upt_seg9,
            ),
        )

        /**
         * Lights the first `fraction` of a meter's cells.
         *
         * A partly-filled cell is rounded up, so any non-zero reading lights at
         * least one cell — a meter that reads completely empty at 3% would look
         * like a broken sensor rather than a low value.
         */
        private fun RemoteViews.setMeter(p: Palette, prefix: String, fraction: Double, fill: Int) {
            val cells = METER_SEGMENTS[prefix] ?: return
            val clamped = if (fraction.isNaN()) 0.0 else fraction.coerceIn(0.0, 1.0)
            val lit = if (clamped <= 0.0) 0 else Math.ceil(clamped * cells.size).toInt()
            cells.forEachIndexed { i, id ->
                setInt(id, "setBackgroundColor", if (i < lit) fill else p.track)
            }
        }

        /**
         * Applies a tile's border tint plus its number and unit colors.
         *
         * `okUnitColor` is the unit's hue while the tile is fine — each metric's
         * own accent. Pass null for `numberId`/`unitId` on tiles that don't have
         * one; a RemoteViews call against an id the inflated layout lacks is a
         * no-op on some launchers and a crash on others.
         */
        private fun RemoteViews.paintCard(
            p: Palette,
            cardId: Int,
            numberId: Int?,
            unitId: Int?,
            severity: Severity,
            okUnitColor: Int = p.muted,
        ) {
            setInt(cardId, "setBackgroundResource", cardBgRes(severity))
            if (numberId != null) setTextColor(numberId, p.numberColor(severity))
            if (unitId != null) setTextColor(unitId, p.accentColor(severity, okUnitColor))
        }

        private fun formatBytes(bytes: Long, locale: Locale): Pair<String, String> {
            return if (bytes >= GB) {
                String.format(locale, "%.2f", bytes / GB) to "GB"
            } else {
                String.format(locale, "%.0f", bytes / MB) to "MB"
            }
        }

        // ---- binding ---------------------------------------------------------

        /**
         * Fills one layout variant with the current reading.
         *
         * Every tile is bound unconditionally when the variant has it, and the
         * variant flags gate whole sections rather than individual views — a
         * RemoteViews call against an id that isn't in the inflated layout is a
         * no-op on some launchers and a crash on others, so nothing is set
         * speculatively.
         */
        private fun bind(
            context: Context,
            variant: Variant,
            stats: SystemStats,
            device: DeviceInfo,
            online: OnlineStatus,
            appWidgetId: Int,
        ): RemoteViews {
            val rv = RemoteViews(context.packageName, variant.layout)
            val p = palette(context)
            val words = AppLanguage.localized(context)
            val polish = AppLanguage.polish(context)
            val locale = AppLanguage.locale(polish)

            bindLabels(rv, words, variant)
            bindIntents(context, rv, variant, appWidgetId)
            if (variant.hasIdentity) bindIdentity(rv, p, variant, device, online, words, polish)

            // --- tiles present in every variant ---

            val ramSeverity = severityForPercent(stats.ramUsedPercent, warnAt = 70, critAt = 90)
            rv.setTextViewText(R.id.ram_num, stats.ramUsedPercent.toString())
            rv.setMeter(p, "ram", stats.ramUsedPercent / 100.0, p.fillColor(ramSeverity, p.fillBlue))
            rv.paintCard(p, R.id.card_ram, R.id.ram_num, R.id.ram_unit, ramSeverity, p.fillBlue)

            val diskSeverity = severityForPercent(stats.storageUsedPercent, warnAt = 80, critAt = 95)
            rv.setTextViewText(R.id.disk_num, stats.storageUsedPercent.toString())
            rv.setMeter(p, "disk", stats.storageUsedPercent / 100.0, p.fillColor(diskSeverity, p.fillGray))
            rv.paintCard(p, R.id.card_disk, R.id.disk_num, R.id.disk_unit, diskSeverity)

            val batterySeverity = severityForBatteryLevel(stats)
            rv.setTextViewText(R.id.batt_num, stats.batteryPercent.toString())
            rv.setMeter(p, "batt", stats.batteryPercent / 100.0, p.fillColor(batterySeverity, p.fillGreen))
            rv.paintCard(p, R.id.card_batt, R.id.batt_num, R.id.batt_unit, batterySeverity, p.greenText)

            // NANO stops here: it has no sub-lines and no further tiles.
            if (variant == Variant.NANO) return rv
            bindSubLines(rv, p, variant, stats, online, words, polish)

            // --- tiles from COMPACT up ---

            val temp = stats.batteryTempC
            val tempSeverity = severityForTemp(temp)
            rv.setTextViewText(R.id.temp_num, temp?.let { String.format(locale, "%.1f", it) } ?: "--")
            // Scaled over 0..60 °C rather than 0..100: a phone that reaches 60 is
            // already well past the crit threshold, so a 0..100 meter would spend
            // its whole life in the bottom third.
            rv.setMeter(p, "temp", (temp ?: 0.0) / 60.0, p.fillColor(tempSeverity, p.fillGreen))
            rv.paintCard(p, R.id.card_temp, R.id.temp_num, R.id.temp_unit, tempSeverity, p.greenText)

            if (variant == Variant.COMPACT) return rv

            // --- tiles from MEDIUM up ---

            rv.setTextViewText(R.id.run_num, runtimeLabel(stats))
            rv.setTextViewText(R.id.run_badge, words.getString(if (stats.isCharging) R.string.widget_badge_charging else R.string.widget_badge_discharging))
            rv.setInt(
                R.id.run_badge,
                "setBackgroundResource",
                if (stats.isCharging) R.drawable.widget_badge_ok else badgeBgRes(batterySeverity),
            )
            rv.setTextColor(
                R.id.run_badge,
                if (stats.isCharging) p.greenText else p.accentColor(batterySeverity, p.muted),
            )
            rv.paintCard(p, R.id.card_run, R.id.run_num, null, batterySeverity)

            val (downNum, downUnit) = formatBytes(stats.netDownTodayBytes, locale)
            val downSeverity = severityForBytesToday(
                stats.netDownTodayBytes,
                warnAtBytes = (1.0 * GB).toLong(),
                critAtBytes = DOWN_BUDGET_BYTES.toLong(),
            )
            rv.setTextViewText(R.id.down_num, downNum)
            rv.setTextViewText(R.id.down_unit, downUnit)
            rv.setMeter(p, "down", stats.netDownTodayBytes / DOWN_BUDGET_BYTES, p.fillColor(downSeverity, p.fillBlue))
            rv.paintCard(p, R.id.card_down, R.id.down_num, R.id.down_unit, downSeverity, p.fillBlue)

            if (variant == Variant.MEDIUM) return rv

            // --- tiles only in FULL ---

            val voltage = stats.batteryVoltageV
            val voltageSeverity = severityForVoltage(voltage)
            rv.setTextViewText(R.id.volt_num, voltage?.let { String.format(locale, "%.2f", it) } ?: "--")
            rv.setMeter(
                p,
                "volt",
                ((voltage ?: VOLT_MIN) - VOLT_MIN) / (VOLT_MAX - VOLT_MIN),
                p.fillColor(voltageSeverity, p.fillGreen),
            )
            rv.paintCard(p, R.id.card_volt, R.id.volt_num, R.id.volt_unit, voltageSeverity)

            val (upNum, upUnit) = formatBytes(stats.netUpTodayBytes, locale)
            val upSeverity = severityForBytesToday(
                stats.netUpTodayBytes,
                warnAtBytes = (200.0 * MB).toLong(),
                critAtBytes = UP_BUDGET_BYTES.toLong(),
            )
            rv.setTextViewText(R.id.up_num, upNum)
            rv.setTextViewText(R.id.up_unit, upUnit)
            rv.setMeter(p, "up", stats.netUpTodayBytes / UP_BUDGET_BYTES, p.fillColor(upSeverity, p.fillGray))
            rv.paintCard(p, R.id.card_up, R.id.up_num, R.id.up_unit, upSeverity)

            val uptimeSeverity = severityForUptime(stats.uptimeSec)
            val days = stats.uptimeSec / 86400
            val hours = (stats.uptimeSec % 86400) / 3600
            rv.setTextViewText(R.id.upt_num, String.format(Locale.US, "%dd %02dh", days, hours))
            rv.setMeter(p, "upt", stats.uptimeSec / UPTIME_BUDGET_SEC, p.fillColor(uptimeSeverity, p.fillGray))
            rv.paintCard(p, R.id.card_upt, R.id.upt_num, null, uptimeSeverity)

            return rv
        }

        /**
         * The words that never change with the readings. The layouts name the same resources, but the launcher
         * resolves those in the phone's language, so a language chosen in the app has to be set from here.
         */
        private fun bindLabels(rv: RemoteViews, words: Context, variant: Variant) {
            val labels = buildMap {
                put(R.id.ram_label, R.string.widget_label_ram)
                put(R.id.disk_label, R.string.widget_label_disk)
                put(R.id.batt_label, R.string.widget_label_batt)
                if (variant != Variant.NANO) put(R.id.temp_label, R.string.widget_label_temp)
                if (variant == Variant.MEDIUM || variant == Variant.FULL) {
                    put(R.id.run_label, R.string.widget_label_run)
                    put(R.id.down_label, R.string.widget_label_down)
                }
                if (variant == Variant.FULL) {
                    put(R.id.volt_label, R.string.widget_label_volt)
                    put(R.id.up_label, R.string.widget_label_up)
                    put(R.id.upt_label, R.string.widget_label_upt)
                }
            }
            labels.forEach { (id, text) -> rv.setTextViewText(id, words.getString(text)) }
            if (variant.hasChrome) {
                rv.setContentDescription(R.id.widget_refresh_btn, words.getString(R.string.widget_refresh_label))
            }
        }

        /**
         * Sub-lines under each value. Split out because NANO has no room for
         * them, and because a couple of them say something different depending
         * on severity (uptime turns into a nudge to restart).
         */
        private fun bindSubLines(
            rv: RemoteViews,
            p: Palette,
            variant: Variant,
            stats: SystemStats,
            online: OnlineStatus,
            words: Context,
            polish: Boolean,
        ) {
            val locale = AppLanguage.locale(polish)
            rv.setTextViewText(
                R.id.ram_sub,
                String.format(locale, "%.1f / %.0fGB", stats.ramUsedGb, stats.ramTotalGb),
            )
            rv.setTextViewText(
                R.id.disk_sub,
                String.format(
                    Locale.US,
                    "%.0f / %.0fGB",
                    stats.storageUsedGb,
                    stats.storageTotalGb,
                ),
            )
            // Android's only app-readable hardware temperature is the battery
            // sensor, so the tile says which sensor it is rather than implying SoC.
            rv.setTextViewText(R.id.temp_sub, words.getString(R.string.widget_sub_temp))
            rv.setTextViewText(
                R.id.batt_sub,
                stats.batteryChargeCounterMah?.let { String.format(Locale.US, "%.0f mAh", it) }
                    ?: words.getString(R.string.widget_sub_no_charge),
            )

            if (variant == Variant.COMPACT) return

            rv.setTextViewText(
                R.id.run_sub,
                words.getString(if (stats.isCharging) R.string.widget_sub_no_runtime else R.string.widget_sub_remaining),
            )
            // The colour is set in both cases: launchers reuse the inflated view.
            rv.setTextViewText(R.id.down_sub, online.downLine(polish) ?: words.getString(R.string.widget_sub_today_down))
            rv.setTextColor(R.id.down_sub, if (online.connected) p.dim else p.warnText)

            if (variant == Variant.MEDIUM) return

            rv.setTextViewText(
                R.id.volt_sub,
                stats.batteryCurrentMa?.let { String.format(Locale.US, "%.0f mA", it) }
                    ?: words.getString(R.string.widget_sub_no_current),
            )
            rv.setTextViewText(R.id.up_sub, words.getString(R.string.widget_sub_today_up))

            val hours = (stats.uptimeSec % 86400) / 3600
            val minutes = (stats.uptimeSec % 3600) / 60
            val seconds = stats.uptimeSec % 60
            val uptimeSeverity = severityForUptime(stats.uptimeSec)
            rv.setTextViewText(
                R.id.upt_sub,
                when (uptimeSeverity) {
                    Severity.CRIT -> words.getString(R.string.widget_sub_reboot_now)
                    Severity.WARN -> words.getString(R.string.widget_sub_reboot_soon)
                    Severity.OK -> String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
                },
            )
            rv.setTextColor(R.id.upt_sub, p.accentColor(uptimeSeverity, p.dim))
        }

        /** The `device_info.sh` output rows, plus the prompt line's clock. */
        private fun bindIdentity(
            rv: RemoteViews,
            p: Palette,
            variant: Variant,
            device: DeviceInfo,
            online: OnlineStatus,
            words: Context,
            polish: Boolean,
        ) {
            rv.setTextViewText(
                R.id.widget_device_value,
                if (device.deviceName == DeviceInfo.UNKNOWN) words.getString(R.string.widget_device_unknown) else device.deviceName,
            )

            if (variant == Variant.COMPACT) return

            rv.setTextViewText(R.id.widget_os_value, online.osLine(device, polish))
            rv.setTextColor(R.id.widget_os_value, if (online.support?.supported == false) p.warnText else p.soft)
            rv.setTextViewText(R.id.widget_soc_value, socLine(device, words, AppLanguage.locale(polish)))

            if (variant.hasPromptLine) {
                rv.setTextViewText(R.id.widget_synced_at, clock.format(Date()))
            }
        }

        /**
         * "Snapdragon 8 Elite Gen 5 · 8C" — the core count is worth the few
         * characters, and the peak clock joins it when cpufreq is readable (it
         * often isn't; see DeviceInfo).
         */
        private fun socLine(device: DeviceInfo, words: Context, locale: Locale): String {
            val soc = device.socLabel ?: words.getString(R.string.widget_soc_unknown)
            val peakClock = device.cpuMaxMhz?.let { String.format(locale, " %.1fGHz", it / 1000.0) } ?: ""
            return "$soc · ${device.cpuCores}C$peakClock"
        }

        private fun bindIntents(context: Context, rv: RemoteViews, variant: Variant, appWidgetId: Int) {
            val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

            val openAppIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            rv.setOnClickPendingIntent(
                R.id.widget_root,
                PendingIntent.getActivity(context, appWidgetId * 10, openAppIntent, pendingFlags),
            )

            if (!variant.hasChrome) return

            val refreshIntent = Intent(context, SystemStatsWidgetProvider::class.java).apply {
                action = ACTION_REFRESH
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                // Distinct data per widget so the PendingIntents don't collapse
                // into one another across instances.
                data = Uri.parse("refresh://widget/$appWidgetId")
            }
            rv.setOnClickPendingIntent(
                R.id.widget_refresh_btn,
                PendingIntent.getBroadcast(context, appWidgetId * 10 + 1, refreshIntent, pendingFlags),
            )
        }

        /**
         * Hours:minutes of battery left, from the real charge counter ÷ the real
         * current draw.
         *
         * "--:--" rather than "00:00" when it can't be computed: the estimate
         * needs something to divide by, so it's genuinely unavailable while
         * charging and on OEM builds that don't report CURRENT_NOW, and a zero
         * there would read as "no time left".
         */
        private fun runtimeLabel(stats: SystemStats): String {
            if (stats.isCharging) return "--:--"
            val charge = stats.batteryChargeCounterMah ?: return "--:--"
            val current = stats.batteryCurrentMa ?: return "--:--"
            if (current <= 0) return "--:--"
            val totalMinutes = ((charge / current) * 60).toInt().coerceAtLeast(0)
            if (totalMinutes == 0) return "--:--"
            return String.format(Locale.US, "%02d:%02d", totalMinutes / 60, totalMinutes % 60)
        }
    }
}

/** Simple three-tier state used to recolor a tile.s border, number and meter. */
private enum class Severity { OK, WARN, CRIT }

/**
 * The widget's colors, resolved from `res/values/widget_colors.xml`.
 *
 * Read from resources rather than written as hex literals here so the palette
 * lives in exactly one place on the Android side. (It is still mirrored by hand
 * in `src/styles.css` for the in-app HUD — RemoteViews can't read CSS and the
 * WebView can't read Android resources, so those two are the unavoidable
 * duplication. Three copies would not be.)
 *
 * The `*Text` variants are the lighter readings of each accent: the saturated
 * hue is fine as a meter fill but only reaches about 4:1 against the near-black
 * window as small text.
 */
private class Palette(private val context: Context) {
    private fun color(id: Int) = context.getColor(id)

    val text = color(R.color.widget_text_100)
    val soft = color(R.color.widget_text_300)
    val muted = color(R.color.widget_text_500)
    val dim = color(R.color.widget_text_600)
    val track = color(R.color.widget_track)

    val greenText = color(R.color.widget_green_text)
    val warnText = color(R.color.widget_amber_text)
    val critText = color(R.color.widget_red_text)

    val fillGreen = color(R.color.widget_green)
    val fillBlue = color(R.color.widget_blue)
    val fillGray = color(R.color.widget_gray)
    val fillWarn = color(R.color.widget_amber)
    val fillCrit = color(R.color.widget_red)

    /** A tile's headline number: neutral while fine, the severity hue once not. */
    fun numberColor(severity: Severity): Int = when (severity) {
        Severity.OK -> text
        Severity.WARN -> warnText
        Severity.CRIT -> critText
    }

    /** Small accent text (units, hints): keeps its own hue while fine. */
    fun accentColor(severity: Severity, okColor: Int): Int = when (severity) {
        Severity.OK -> okColor
        Severity.WARN -> warnText
        Severity.CRIT -> critText
    }

    /** A meter's lit cells: the metric's own accent while fine. */
    fun fillColor(severity: Severity, okFill: Int): Int = when (severity) {
        Severity.OK -> okFill
        Severity.WARN -> fillWarn
        Severity.CRIT -> fillCrit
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
