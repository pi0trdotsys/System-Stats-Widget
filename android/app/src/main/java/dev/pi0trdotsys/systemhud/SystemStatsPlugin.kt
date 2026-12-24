package dev.pi0trdotsys.systemhud

import com.getcapacitor.JSObject
import com.getcapacitor.Plugin
import com.getcapacitor.PluginCall
import com.getcapacitor.PluginMethod
import com.getcapacitor.annotation.CapacitorPlugin
import dev.pi0trdotsys.systemhud.stats.DeviceInfo
import dev.pi0trdotsys.systemhud.stats.OnlineStatusReader
import dev.pi0trdotsys.systemhud.stats.SystemStatsCollector
import dev.pi0trdotsys.systemhud.widget.SystemStatsWidgetProvider
import java.util.concurrent.Executors

/**
 * Lets the in-app (WebView) HUD screen show the exact same real numbers as the
 * native widget, instead of the browser-only simulated fallback in
 * useSystemStats.ts. Absent on web -> the TS side just keeps using the
 * simulated data there.
 */
@CapacitorPlugin(name = "SystemStats")
class SystemStatsPlugin : Plugin() {

    private val collector by lazy { SystemStatsCollector(context.applicationContext) }
    private val online by lazy { OnlineStatusReader(context) }

    /** Waiting for a server must not hold up getStats, which shares Capacitor's own thread. */
    private val network = Executors.newSingleThreadExecutor()

    override fun load() {
        // Discard the very first sample: network throughput needs two
        // consecutive reads to compute a delta, so the first call would
        // otherwise always report 0 KB/s.
        collector.collect()
    }

    @PluginMethod
    fun getStats(call: PluginCall) {
        val stats = collector.collect()
        val result = JSObject().apply {
            put("batteryPercent", stats.batteryPercent)
            put("batteryVoltageV", stats.batteryVoltageV)
            put("batteryTempC", stats.batteryTempC)
            put("batteryCurrentMa", stats.batteryCurrentMa)
            put("batteryChargeCounterMah", stats.batteryChargeCounterMah)
            put("isCharging", stats.isCharging)
            put("ramUsedPercent", stats.ramUsedPercent)
            put("ramUsedGb", stats.ramUsedGb)
            put("ramTotalGb", stats.ramTotalGb)
            put("storageUsedPercent", stats.storageUsedPercent)
            put("storageUsedGb", stats.storageUsedGb)
            put("storageTotalGb", stats.storageTotalGb)
            put("netDownKBs", stats.netDownKBs)
            put("netUpKBs", stats.netUpKBs)
            put("netDownTodayBytes", stats.netDownTodayBytes)
            put("netUpTodayBytes", stats.netUpTodayBytes)
            put("cpuCoreCount", stats.cpuCoreCount)
            put("uptimeSec", stats.uptimeSec)
        }
        call.resolve(result)
    }

    /** Measures latency and, once a day, asks whether this Android version is still supported. */
    @PluginMethod
    fun getOnlineStatus(call: PluginCall) {
        network.execute {
            try {
                val status = online.refresh()
                val polish = AppLanguage.polish(context)
                call.resolve(
                    JSObject().apply {
                        put("connected", status.connected)
                        put("downLine", status.downLine(polish))
                        put("supported", status.support?.supported)
                        put("os", status.osLine(DeviceInfo.current(), polish))
                    },
                )
            } catch (e: Exception) {
                call.reject("No online status", e)
            }
        }
    }

    /** The page shows its own words in this language, see src/lib/i18n.ts. */
    @PluginMethod
    fun getLanguage(call: PluginCall) {
        call.resolve(language())
    }

    @PluginMethod
    fun setLanguage(call: PluginCall) {
        val choice = call.getString("choice")
        if (choice != "pl" && choice != "en" && choice != AppLanguage.SYSTEM) {
            call.reject("Unknown language")
            return
        }
        AppLanguage.choose(context, choice)
        SystemStatsWidgetProvider.refreshAll(context)
        call.resolve(language())
    }

    private fun language() = JSObject().apply {
        put("choice", AppLanguage.choice(context))
        put("polish", AppLanguage.polish(context))
    }

    override fun handleOnDestroy() {
        network.shutdownNow()
    }

    /**
     * Static device identity. Separate from [getStats] because none of it can
     * change while the process lives, so the HUD fetches it once on mount
     * rather than every second alongside the live readings.
     */
    @PluginMethod
    fun getDeviceInfo(call: PluginCall) {
        val info = DeviceInfo.current()
        val result = JSObject().apply {
            put("osVersion", info.osVersion)
            put("osCodename", info.osCodename)
            put("osLabel", info.osLabel)
            put("apiLevel", info.apiLevel)
            put("deviceName", info.deviceName)
            put("deviceModel", info.deviceModel)
            put("socLabel", info.socLabel)
            put("cpuCores", info.cpuCores)
            put("cpuMaxMhz", info.cpuMaxMhz)
        }
        call.resolve(result)
    }
}
