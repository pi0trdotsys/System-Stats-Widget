package dev.pi0trdotsys.systemhud.stats

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import org.json.JSONArray
import org.json.JSONException
import dev.pi0trdotsys.systemhud.AppLanguage
import java.io.IOException
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Whether this Android version still gets security updates, and since when it doesn't ("2026-02-02"). */
data class AndroidSupport(val supported: Boolean, val endedOn: String? = null)

/**
 * The two readings that need the network. Both are extras: null means "not known",
 * and the HUD then shows exactly what it showed before they existed.
 */
data class OnlineStatus(
    val connected: Boolean,
    val latencyMs: Int?,
    val support: AndroidSupport?,
) {
    /**
     * The line under today's download: "ping 24ms", "offline", or null when connected but not
     * measured recently. On a small phone a tile of the widget has room for 10 characters.
     */
    fun downLine(polish: Boolean): String? = when {
        !connected -> if (polish) "brak sieci" else "offline"
        latencyMs == null -> null
        latencyMs < 1_000 -> "ping ${latencyMs}ms"
        else -> String.format(AppLanguage.locale(polish), "ping %.1fs", latencyMs / 1_000f)
    }

    /** "supported", "updates ended 2026-02", or null when unknown. */
    fun supportLabel(polish: Boolean): String? = support?.let {
        when {
            it.supported -> if (polish) "wspierany" else "supported"
            it.endedOn != null -> (if (polish) "bez łatek od " else "updates ended ") + it.endedOn.take(7)
            else -> if (polish) "bez aktualizacji" else "no updates"
        }
    }

    /**
     * The `os` row of the HUD. The widget has room for about 35 characters there, so the
     * codename gives way to the support, and for a version without updates so does the API level.
     */
    fun osLine(device: DeviceInfo, polish: Boolean): String {
        val version = device.osVersion.split('.').take(2).joinToString(".")
        return when (support?.supported) {
            null -> "${device.osLabel} · API ${device.apiLevel}"
            true -> "Android $version · API ${device.apiLevel} · ${supportLabel(polish)}"
            false -> "Android $version · ${supportLabel(polish)}"
        }
    }
}

/** Talking to the two servers, free of Android classes so that plain unit tests cover it. */
internal object OnlineSources {
    /** Cloudflare's public resolver, by address: the time contains no DNS lookup. */
    const val LATENCY_HOST = "1.1.1.1"
    const val LATENCY_PORT = 443
    const val SUPPORT_URL = "https://endoflife.date/api/android.json"

    private const val ATTEMPTS = 3

    /** Android's default header names the phone's model and system version. The server needs neither. */
    private const val USER_AGENT = "System-Stats-Widget"

    /**
     * One network round trip: how long a TCP connection takes to open. Nothing is sent
     * over it. The best of three, because the first one may include waking up the radio.
     */
    fun latencyMs(host: String = LATENCY_HOST, port: Int = LATENCY_PORT, timeoutMs: Int = 2_000): Int? {
        var best: Long? = null
        repeat(ATTEMPTS) {
            val nanos = try {
                Socket().use { socket ->
                    val start = System.nanoTime()
                    socket.connect(InetSocketAddress(host, port), timeoutMs)
                    System.nanoTime() - start
                }
            } catch (e: IOException) {
                return best?.let(::toMs)
            }
            best = minOf(best ?: nanos, nanos)
        }
        return best?.let(::toMs)
    }

    private fun toMs(nanos: Long): Int = (nanos / 1_000_000).toInt().coerceAtLeast(1)

    /** The body of a successful answer, or null for anything else. */
    fun fetch(url: String, timeoutMs: Int = 8_000): String? = try {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = timeoutMs
            connection.readTimeout = timeoutMs
            connection.setRequestProperty("User-Agent", USER_AGENT)
            if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                connection.inputStream.bufferedReader().use { it.readText() }
            } else {
                null
            }
        } finally {
            connection.disconnect()
        }
    } catch (e: IOException) {
        null
    }

    /**
     * Finds [apiLevel] in endoflife.date's list. `eol` is false, true, or the date of the
     * last security bulletin; a date still ahead means the version is supported until then.
     * Null for an answer in another shape and for versions the list doesn't have.
     */
    fun support(json: String?, apiLevel: Int, today: String): AndroidSupport? {
        if (json == null) return null
        return try {
            val versions = JSONArray(json)
            val version = (0 until versions.length())
                .mapNotNull { versions.optJSONObject(it) }
                .firstOrNull { it.optString("apiVersion") == apiLevel.toString() }
            when (val eol = version?.opt("eol")) {
                is Boolean -> AndroidSupport(supported = !eol)
                is String -> if (DATE.matches(eol)) AndroidSupport(eol > today, eol.takeIf { it <= today }) else null
                else -> null
            }
        } catch (e: JSONException) {
            null
        }
    }

    private val DATE = Regex("""\d{4}-\d{2}-\d{2}""")
}

/**
 * Keeps the last answers, so the widget's 30-second tick costs no traffic: [current] only
 * reads, [refresh] measures and is meant for a background thread.
 */
class OnlineStatusReader(context: Context) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("system_stats_online", Context.MODE_PRIVATE)

    fun current(): OnlineStatus {
        val fresh = System.currentTimeMillis() - prefs.getLong(KEY_LATENCY_AT, 0L) in 0..LATENCY_VALID_MS
        return OnlineStatus(
            connected = isConnected(),
            latencyMs = prefs.getInt(KEY_LATENCY, 0).takeIf { fresh && it > 0 },
            support = savedSupport(),
        )
    }

    fun refresh(): OnlineStatus {
        if (isConnected()) {
            prefs.edit()
                .putInt(KEY_LATENCY, OnlineSources.latencyMs() ?: 0)
                .putLong(KEY_LATENCY_AT, System.currentTimeMillis())
                .apply()
            refreshSupport()
        }
        return current()
    }

    /** Once a day; after a failure the previous answer stays and the next try waits an hour. */
    private fun refreshSupport() {
        val now = System.currentTimeMillis()
        val sameSystem = prefs.getInt(KEY_SUPPORT_API, 0) == Build.VERSION.SDK_INT
        if (sameSystem && now - prefs.getLong(KEY_SUPPORT_NEXT, 0L) in -DAY_MS..-1L) return

        val list = OnlineSources.fetch(OnlineSources.SUPPORT_URL)
        val answer = OnlineSources.support(list, Build.VERSION.SDK_INT, today())
        val edit = prefs.edit()
            .putInt(KEY_SUPPORT_API, Build.VERSION.SDK_INT)
            .putLong(KEY_SUPPORT_NEXT, now + if (answer != null) DAY_MS else HOUR_MS)
        if (answer != null) {
            edit.putString(KEY_SUPPORT, if (answer.supported) SUPPORTED else answer.endedOn.orEmpty())
        } else if (!sameSystem) {
            edit.remove(KEY_SUPPORT)
        }
        edit.apply()
    }

    private fun savedSupport(): AndroidSupport? {
        if (prefs.getInt(KEY_SUPPORT_API, 0) != Build.VERSION.SDK_INT) return null
        val saved = prefs.getString(KEY_SUPPORT, null) ?: return null
        return if (saved == SUPPORTED) AndroidSupport(true) else AndroidSupport(false, saved.ifEmpty { null })
    }

    /**
     * Looks at every network, not at the active one: Android reports no active network to
     * an app whose background traffic is restricted, and that isn't being offline.
     */
    @Suppress("DEPRECATION")
    private fun isConnected(): Boolean {
        val manager = app.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        return manager.allNetworks.any { network ->
            val capabilities = manager.getNetworkCapabilities(network)
            capabilities != null &&
                capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        }
    }

    private fun today(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    companion object {
        private const val KEY_LATENCY = "latency_ms"
        private const val KEY_LATENCY_AT = "latency_at"
        private const val KEY_SUPPORT = "support"
        private const val KEY_SUPPORT_API = "support_api"
        private const val KEY_SUPPORT_NEXT = "support_next"
        private const val SUPPORTED = "supported"

        private const val HOUR_MS = 3_600_000L
        private const val DAY_MS = 24 * HOUR_MS

        /** A little over two runs of the 15-minute worker. */
        private const val LATENCY_VALID_MS = 35 * 60_000L
    }
}
