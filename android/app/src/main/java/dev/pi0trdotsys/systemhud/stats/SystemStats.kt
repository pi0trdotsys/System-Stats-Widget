package dev.pi0trdotsys.systemhud.stats

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import android.net.TrafficStats
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Every field here maps to a real Android API — nothing simulated. Fields Android
 * doesn't expose to apps without root (system-wide CPU load %, GPU usage) are simply
 * absent rather than estimated. `cpuFreqMhz` entries are null when the per-core
 * cpufreq node isn't readable (SELinux blocks it on some OEM builds) — never a
 * fabricated number.
 */
data class SystemStats(
    val batteryPercent: Int,
    val batteryVoltageV: Double?,
    val batteryTempC: Double?,
    val batteryCurrentMa: Double?,
    val batteryChargeCounterMah: Double?,
    val isCharging: Boolean,
    val ramUsedPercent: Int,
    val ramUsedGb: Double,
    val ramTotalGb: Double,
    val storageUsedPercent: Int,
    val storageUsedGb: Double,
    val storageTotalGb: Double,
    val netDownKBs: Double,
    val netUpKBs: Double,
    val netDownTodayBytes: Long,
    val netUpTodayBytes: Long,
    val cpuCoreCount: Int,
    val cpuFreqMhz: List<Int?>,
    val uptimeSec: Long,
)

/**
 * Reads every stat fresh on each call. Network throughput needs two samples, so
 * callers that want a real KB/s figure (not 0 on the very first read) should call
 * [collect] once at startup and discard that first result.
 */
class SystemStatsCollector(private val context: Context) {

    private var lastSampleAtMs: Long = 0L
    private var lastRxBytes: Long = 0L
    private var lastTxBytes: Long = 0L

    fun collect(): SystemStats {
        val battery = readBattery()
        val ram = readRam()
        val storage = readStorage()
        val net = readNetworkThroughput()
        val cpu = readCpu()

        return SystemStats(
            batteryPercent = battery.percent,
            batteryVoltageV = battery.voltageV,
            batteryTempC = battery.tempC,
            batteryCurrentMa = battery.currentMa,
            batteryChargeCounterMah = battery.chargeCounterMah,
            isCharging = battery.isCharging,
            ramUsedPercent = ram.usedPercent,
            ramUsedGb = ram.usedGb,
            ramTotalGb = ram.totalGb,
            storageUsedPercent = storage.usedPercent,
            storageUsedGb = storage.usedGb,
            storageTotalGb = storage.totalGb,
            netDownKBs = net.downKBs,
            netUpKBs = net.upKBs,
            netDownTodayBytes = net.downTodayBytes,
            netUpTodayBytes = net.upTodayBytes,
            cpuCoreCount = cpu.coreCount,
            cpuFreqMhz = cpu.freqMhz,
            uptimeSec = SystemClock.elapsedRealtime() / 1000,
        )
    }

    private data class BatteryReading(
        val percent: Int,
        val voltageV: Double?,
        val tempC: Double?,
        val currentMa: Double?,
        val chargeCounterMah: Double?,
        val isCharging: Boolean,
    )

    private fun readBattery(): BatteryReading {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val percent = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)

        // Voltage/temperature/charging state aren't on BatteryManager's int-property
        // list; the sticky ACTION_BATTERY_CHANGED intent is the documented way to
        // read them without registering a long-lived receiver.
        val sticky = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val voltageMv = sticky?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1) ?: -1
        val tempTenthsC = sticky?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1
        val status = sticky?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val currentNowUa = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
        val chargeCounterUah = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)

        return BatteryReading(
            percent = percent,
            voltageV = if (voltageMv > 0) voltageMv / 1000.0 else null,
            tempC = if (tempTenthsC > -1000) tempTenthsC / 10.0 else null,
            // Sign convention for CURRENT_NOW varies by OEM; report magnitude in mA.
            currentMa = if (currentNowUa != Int.MIN_VALUE) Math.abs(currentNowUa) / 1000.0 else null,
            chargeCounterMah = if (chargeCounterUah > 0) chargeCounterUah / 1000.0 else null,
            isCharging = isCharging,
        )
    }

    private data class RamReading(val usedPercent: Int, val usedGb: Double, val totalGb: Double)

    private fun readRam(): RamReading {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val info = ActivityManager.MemoryInfo()
        am.getMemoryInfo(info)
        val totalGb = info.totalMem / 1_073_741_824.0
        val usedGb = (info.totalMem - info.availMem) / 1_073_741_824.0
        val usedPercent = if (info.totalMem > 0) {
            (((info.totalMem - info.availMem) * 100) / info.totalMem).toInt()
        } else {
            0
        }
        return RamReading(usedPercent, usedGb, totalGb)
    }

    private data class StorageReading(val usedPercent: Int, val usedGb: Double, val totalGb: Double)

    private fun readStorage(): StorageReading {
        val stat = StatFs(Environment.getDataDirectory().path)
        val totalBytes = stat.blockCountLong * stat.blockSizeLong
        val freeBytes = stat.availableBlocksLong * stat.blockSizeLong
        val usedBytes = totalBytes - freeBytes
        val totalGb = totalBytes / 1_073_741_824.0
        val usedGb = usedBytes / 1_073_741_824.0
        val usedPercent = if (totalBytes > 0) ((usedBytes * 100) / totalBytes).toInt() else 0
        return StorageReading(usedPercent, usedGb, totalGb)
    }

    private data class NetReading(
        val downKBs: Double,
        val upKBs: Double,
        val downTodayBytes: Long,
        val upTodayBytes: Long,
    )

    private val dayFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    /**
     * TrafficStats only gives a running total since the last reboot, not a daily
     * figure, so today's total is accumulated by hand: each tick's delta is added
     * to a running "today" counter persisted in SharedPreferences (survives this
     * process dying between ticks), reset whenever the calendar day changes. A
     * counter that goes backwards (raw < last-seen) means the device rebooted and
     * TrafficStats reset to ~0 — that tick's whole raw value is counted as the
     * delta rather than guessing what happened before the reset.
     */
    private fun readNetworkThroughput(): NetReading {
        val now = SystemClock.elapsedRealtime()
        val rx = TrafficStats.getTotalRxBytes()
        val tx = TrafficStats.getTotalTxBytes()
        val unsupported = rx == TrafficStats.UNSUPPORTED.toLong()

        val prefs = context.getSharedPreferences("system_stats_net", Context.MODE_PRIVATE)
        val today = dayFormat.format(Date())
        val storedDay = prefs.getString(KEY_DAY, null)
        val hasBaseline = prefs.contains(KEY_LAST_RX)
        val lastTotalRx = prefs.getLong(KEY_LAST_RX, rx)
        val lastTotalTx = prefs.getLong(KEY_LAST_TX, tx)
        var dayRx = if (storedDay == today) prefs.getLong(KEY_DAY_RX, 0L) else 0L
        var dayTx = if (storedDay == today) prefs.getLong(KEY_DAY_TX, 0L) else 0L

        if (!unsupported && hasBaseline) {
            val deltaRx = if (rx >= lastTotalRx) rx - lastTotalRx else rx
            val deltaTx = if (tx >= lastTotalTx) tx - lastTotalTx else tx
            dayRx += deltaRx
            dayTx += deltaTx
        }

        prefs.edit()
            .putString(KEY_DAY, today)
            .putLong(KEY_DAY_RX, dayRx)
            .putLong(KEY_DAY_TX, dayTx)
            .putLong(KEY_LAST_RX, rx)
            .putLong(KEY_LAST_TX, tx)
            .apply()

        val throughput = if (lastSampleAtMs == 0L || unsupported) {
            0.0 to 0.0
        } else {
            val elapsedSec = (now - lastSampleAtMs) / 1000.0
            if (elapsedSec <= 0) {
                0.0 to 0.0
            } else {
                val downKBs = ((rx - lastRxBytes).coerceAtLeast(0) / 1024.0) / elapsedSec
                val upKBs = ((tx - lastTxBytes).coerceAtLeast(0) / 1024.0) / elapsedSec
                downKBs to upKBs
            }
        }

        lastSampleAtMs = now
        lastRxBytes = rx
        lastTxBytes = tx
        return NetReading(throughput.first, throughput.second, dayRx, dayTx)
    }

    companion object {
        private const val KEY_DAY = "day"
        private const val KEY_DAY_RX = "day_rx"
        private const val KEY_DAY_TX = "day_tx"
        private const val KEY_LAST_RX = "last_rx"
        private const val KEY_LAST_TX = "last_tx"
    }

    private data class CpuReading(val coreCount: Int, val freqMhz: List<Int?>)

    private fun readCpu(): CpuReading {
        val coreCount = Runtime.getRuntime().availableProcessors()
        val freqs = (0 until coreCount).map { core ->
            try {
                val khz = File("/sys/devices/system/cpu/cpu$core/cpufreq/scaling_cur_freq")
                    .readText()
                    .trim()
                    .toLong()
                (khz / 1000).toInt()
            } catch (e: Exception) {
                // Not readable on this OEM build (common since Android 8) — omit, don't fake.
                null
            }
        }
        return CpuReading(coreCount, freqs)
    }
}
