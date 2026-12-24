package dev.pi0trdotsys.systemhud.stats

import android.os.Build
import java.io.File

/**
 * The static half of the HUD: what this phone *is*, rather than what it's doing.
 *
 * These three lines replaced the old CPU%/GPU%/battery-health% tiles. Those tiles
 * could never show a real number on an unrooted device — Android has no public
 * system-wide CPU-load or GPU-usage API, and [android.os.BatteryManager] reports
 * only a coarse GOOD/OVERHEAT/DEAD status rather than a wear percentage — so they
 * sat at a hardcoded 0/0/100 forever. Identity is information the platform *does*
 * hand out truthfully, so the space now carries something real.
 *
 * Everything here is fixed for the lifetime of the process, so [current] caches
 * one instance: the marketing-name lookup shells out to `getprop`, which is far
 * too expensive to repeat on every 30-second widget tick.
 */
data class DeviceInfo(
    /** e.g. "Android 16" — [Build.VERSION.RELEASE] as shipped by the OEM. */
    val osVersion: String,
    /** e.g. "Baklava" — AOSP's platform codename, or null when unmapped. */
    val osCodename: String?,
    /** e.g. 36 — [Build.VERSION.SDK_INT]. */
    val apiLevel: Int,
    /** e.g. "POCO F8 Ultra" — the name on the box, when the OEM publishes it. */
    val deviceName: String,
    /** e.g. "25099PCE5G" — [Build.MODEL], the internal model code. */
    val deviceModel: String,
    /** e.g. "Snapdragon 8 Elite Gen 5", else the raw part number, else null. */
    val socName: String?,
    /** e.g. "Qualcomm". */
    val socVendor: String?,
    val cpuCores: Int,
    /** Peak advertised clock across all cores, when cpufreq is readable. */
    val cpuMaxMhz: Int?,
) {
    /** "Android 16 Baklava" / "Android 16" when the codename is unknown. */
    val osLabel: String
        get() = osCodename?.let { "Android $osVersion $it" } ?: "Android $osVersion"

    /** "Snapdragon 8 Elite Gen 5" with the vendor folded in only if it isn't implied. */
    val socLabel: String?
        get() {
            val name = socName ?: return null
            // "Snapdragon"/"Dimensity"/"Tensor" already identify the vendor; a raw
            // part number like "SM8850" doesn't, so keep the vendor in front of it.
            val vendorIsImplied = KNOWN_BRANDS.any { name.startsWith(it, ignoreCase = true) }
            return if (vendorIsImplied || socVendor == null) name else "$socVendor $name"
        }

    companion object {
        /** Stands for a missing name; the widget and the page show it in their own words. */
        const val UNKNOWN = "unknown device"

        private val KNOWN_BRANDS = listOf("Snapdragon", "Dimensity", "Helio", "Tensor", "Exynos", "Kirin")

        @Volatile
        private var cached: DeviceInfo? = null

        fun current(): DeviceInfo = cached ?: synchronized(this) {
            cached ?: build().also { cached = it }
        }

        private fun build(): DeviceInfo {
            val props = readProps(
                // Marketing name, in OEM-preference order. Xiaomi/POCO/Redmi and
                // Realme use ro.product.marketname; Samsung/Huawei use
                // ro.config.marketing_name.
                "ro.product.marketname",
                "ro.vendor.product.marketname",
                "ro.product.vendor.marketname",
                "ro.product.odm.marketname",
                "ro.config.marketing_name",
                // SOC part number, for API < 31 where Build.SOC_MODEL doesn't exist.
                "ro.soc.model",
                "ro.board.platform",
            )

            val marketName = MARKET_NAME_PROPS.firstNotNullOfOrNull { props[it]?.takeIf(::isUsableName) }

            val socModel = socModelFromBuild() ?: props["ro.soc.model"] ?: props["ro.board.platform"]
            val socVendor = socVendorFromBuild()

            return DeviceInfo(
                osVersion = Build.VERSION.RELEASE.orEmpty().ifBlank { Build.VERSION.SDK_INT.toString() },
                osCodename = platformCodename(Build.VERSION.SDK_INT),
                apiLevel = Build.VERSION.SDK_INT,
                deviceName = marketName ?: fallbackDeviceName(),
                deviceModel = Build.MODEL.orEmpty().ifBlank { "unknown" },
                socName = socModel?.let { SOC_MARKETING_NAMES[it.uppercase()] ?: it },
                socVendor = socVendor,
                cpuCores = Runtime.getRuntime().availableProcessors(),
                cpuMaxMhz = readCpuMaxMhz(),
            )
        }

        private val MARKET_NAME_PROPS = listOf(
            "ro.product.marketname",
            "ro.vendor.product.marketname",
            "ro.product.vendor.marketname",
            "ro.product.odm.marketname",
            "ro.config.marketing_name",
        )

        /** Some builds set the prop to a placeholder rather than leaving it empty. */
        private fun isUsableName(value: String): Boolean {
            val v = value.trim()
            return v.isNotEmpty() && !v.equals("unknown", ignoreCase = true) && v != "0"
        }

        /** "Poco F8 Ultra" style fallback when no marketing-name prop is set. */
        private fun fallbackDeviceName(): String {
            val brand = (Build.MANUFACTURER.orEmpty().ifBlank { Build.BRAND.orEmpty() }).trim()
            val model = Build.MODEL.orEmpty().trim()
            if (brand.isEmpty()) return model.ifEmpty { UNKNOWN }
            // Manufacturer strings are inconsistently cased ("Xiaomi", "samsung", "HUAWEI").
            val prettyBrand = brand.lowercase().replaceFirstChar { it.uppercase() }
            return if (model.startsWith(brand, ignoreCase = true)) model else "$prettyBrand $model"
        }

        private fun socModelFromBuild(): String? =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Build.SOC_MODEL.takeIf { it.isNotBlank() && it != Build.UNKNOWN }
            } else {
                null
            }

        private fun socVendorFromBuild(): String? {
            val raw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Build.SOC_MANUFACTURER.takeIf { it.isNotBlank() && it != Build.UNKNOWN }
            } else {
                null
            } ?: return null
            // Qualcomm reports itself as "QTI" (Qualcomm Technologies, Inc.).
            return if (raw.equals("QTI", ignoreCase = true)) "Qualcomm" else raw
        }

        /**
         * AOSP platform codenames. Google stopped using dessert names in its public
         * branding after Pie, but the internal names are still published per release
         * in AOSP, and they're exactly the kind of detail this HUD is for.
         */
        private fun platformCodename(sdk: Int): String? = when (sdk) {
            36 -> "Baklava"
            35 -> "Vanilla Ice Cream"
            34 -> "Upside Down Cake"
            33 -> "Tiramisu"
            32 -> "Snow Cone v2"
            31 -> "Snow Cone"
            30 -> "Red Velvet Cake"
            29 -> "Quince Tart"
            28 -> "Pie"
            27, 26 -> "Oreo"
            25, 24 -> "Nougat"
            23 -> "Marshmallow"
            else -> null
        }

        /**
         * Part number -> the name the chip is actually sold under. Android only ever
         * reports the part number, and "SM8850" means nothing to a reader. Anything
         * not in this table falls through to the raw part number rather than being
         * guessed at.
         */
        private val SOC_MARKETING_NAMES = mapOf(
            // Qualcomm — flagship
            "SM8850" to "Snapdragon 8 Elite Gen 5",
            "SM8750" to "Snapdragon 8 Elite",
            "SM8735" to "Snapdragon 8s Gen 4",
            "SM8650" to "Snapdragon 8 Gen 3",
            "SM8635" to "Snapdragon 8s Gen 3",
            "SM8550" to "Snapdragon 8 Gen 2",
            "SM8475" to "Snapdragon 8+ Gen 1",
            "SM8450" to "Snapdragon 8 Gen 1",
            "SM8350" to "Snapdragon 888",
            "SM8250" to "Snapdragon 865",
            "SM8150" to "Snapdragon 855",
            // Qualcomm — upper mid
            "SM7675" to "Snapdragon 7+ Gen 3",
            "SM7635" to "Snapdragon 7s Gen 3",
            "SM7550" to "Snapdragon 7 Gen 3",
            "SM7475" to "Snapdragon 7+ Gen 2",
            "SM7450" to "Snapdragon 7 Gen 1",
            "SM6450" to "Snapdragon 6 Gen 1",
            // MediaTek
            "MT6991" to "Dimensity 9400",
            "MT6989" to "Dimensity 9300",
            "MT6985" to "Dimensity 9200",
            "MT6983" to "Dimensity 9000",
            "MT6897" to "Dimensity 8300",
            "MT6896" to "Dimensity 8200",
            // Samsung
            "S5E9945" to "Exynos 2400",
            "S5E9925" to "Exynos 2200",
        )

        /**
         * Peak clock across cores, from cpufreq's advertised maximum. Returns null
         * when SELinux blocks the node, which it does on a lot of OEM builds since
         * Android 8 — a missing clock is shown as missing, never as 0.
         */
        private fun readCpuMaxMhz(): Int? {
            val cores = Runtime.getRuntime().availableProcessors()
            val peak = (0 until cores).mapNotNull { core ->
                try {
                    File("/sys/devices/system/cpu/cpu$core/cpufreq/cpuinfo_max_freq")
                        .readText().trim().toLong() / 1000
                } catch (e: Exception) {
                    null
                }
            }.maxOrNull() ?: return null
            return peak.toInt().takeIf { it > 0 }
        }

        /**
         * Reads system properties in one `getprop` batch.
         *
         * `android.os.SystemProperties` would be cheaper but it's a non-SDK
         * interface, so it's subject to being blocked outright on newer platforms;
         * `getprop` is a normal executable every Android build ships. One shell
         * invocation covers every key so this costs a single fork, and [current]
         * caches the result for the life of the process.
         */
        private fun readProps(vararg keys: String): Map<String, String> {
            // Keys are compile-time constants from this file, never user input.
            val script = keys.joinToString("; ") { "echo \"$it=\$(getprop $it)\"" }
            return try {
                val process = ProcessBuilder("sh", "-c", script)
                    .redirectErrorStream(true)
                    .start()
                val output = process.inputStream.bufferedReader().use { it.readText() }
                process.waitFor()
                output.lineSequence()
                    .mapNotNull { line ->
                        val idx = line.indexOf('=')
                        if (idx <= 0) return@mapNotNull null
                        val value = line.substring(idx + 1).trim()
                        if (value.isEmpty()) null else line.substring(0, idx) to value
                    }
                    .toMap()
            } catch (e: Exception) {
                // No shell, or exec blocked — fall back to the Build fields only.
                emptyMap()
            }
        }
    }
}
