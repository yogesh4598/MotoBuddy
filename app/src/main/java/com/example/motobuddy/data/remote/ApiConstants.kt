
package com.example.motobuddy.data.remote

import android.content.Context
import android.os.Build
import java.net.HttpURLConnection
import java.net.URL

object ApiConstants {
    const val PC_IPV4_ADDRESS = "172.23.176.204"
    const val EMULATOR_BASE_URL = "http://10.0.2.2/motobuddy_api/"
    const val ADB_REVERSE_BASE_URL = "http://127.0.0.1:8088/motobuddy_api/"

    private const val PREF_NAME = "motobuddy_local_store"
    private const val KEY_SERVER_HOST = "server_host_override"

    @Volatile
    private var customBaseUrlOverride: String? = null

    val USE_EMULATOR: Boolean
        get() = isRunningOnEmulator()

    val PHYSICAL_DEVICE_BASE_URL: String
        get() = "http://$PC_IPV4_ADDRESS/motobuddy_api/"

    val BASE_URL: String
        get() = customBaseUrlOverride
            ?: if (isRunningOnEmulator()) EMULATOR_BASE_URL else PHYSICAL_DEVICE_BASE_URL

    fun init(context: Context) {
        val saved = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SERVER_HOST, null)
        customBaseUrlOverride = normalizeToBaseUrl(saved)
    }

    fun getConfiguredHostDisplay(context: Context): String {
        init(context)
        val raw = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SERVER_HOST, null)
            ?.trim()
            .orEmpty()
        return if (raw.isNotEmpty()) raw else if (isRunningOnEmulator()) "10.0.2.2 (Auto Emulator)" else "$PC_IPV4_ADDRESS (Default LAN)"
    }

    fun setCustomHost(context: Context, hostOrUrl: String?) {
        val cleaned = hostOrUrl?.trim().orEmpty()
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        if (cleaned.isEmpty()) {
            prefs.edit().remove(KEY_SERVER_HOST).commit()
            customBaseUrlOverride = null
        } else {
            prefs.edit().putString(KEY_SERVER_HOST, cleaned).commit()
            customBaseUrlOverride = normalizeToBaseUrl(cleaned)
        }
    }

    fun isRunningOnEmulator(): Boolean {
        val fingerprint = Build.FINGERPRINT.lowercase()
        val model = Build.MODEL.lowercase()
        val manufacturer = Build.MANUFACTURER.lowercase()
        val brand = Build.BRAND.lowercase()
        val device = Build.DEVICE.lowercase()
        val product = Build.PRODUCT.lowercase()
        val hardware = Build.HARDWARE.lowercase()
        return fingerprint.startsWith("generic") ||
            fingerprint.startsWith("unknown") ||
            model.contains("google_sdk") ||
            model.contains("emulator") ||
            model.contains("android sdk built for x86") ||
            manufacturer.contains("genymotion") ||
            hardware.contains("goldfish") ||
            hardware.contains("ranchu") ||
            product.contains("sdk_gphone") ||
            product.contains("emulator") ||
            (brand.startsWith("generic") && device.startsWith("generic"))
    }

    fun fallbackBaseUrls(primaryUrl: String): List<String> {
        val normalizedPrimary = normalizeToBaseUrl(primaryUrl) ?: primaryUrl
        val candidates = if (isRunningOnEmulator()) {
            listOf(EMULATOR_BASE_URL, PHYSICAL_DEVICE_BASE_URL, ADB_REVERSE_BASE_URL)
        } else {
            listOf(PHYSICAL_DEVICE_BASE_URL, ADB_REVERSE_BASE_URL)
        }
        return candidates.distinct().filterNot { it.equals(normalizedPrimary, ignoreCase = true) }
    }

    fun isUrlReachable(baseUrl: String, timeoutMs: Int = 2000): Boolean {
        return try {
            val probeUrl = "${baseUrl.trimEnd('/')}/api/v1/auth/login.php"
            val conn = (URL(probeUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                useCaches = false
            }
            val code = conn.responseCode
            conn.disconnect()
            code in 200..499
        } catch (_: Exception) {
            false
        }
    }

    fun discoverWorkingBaseUrl(context: Context): String? {
        init(context)
        val candidates = buildList {
            customBaseUrlOverride?.let { add(it) }
            if (isRunningOnEmulator()) {
                add(EMULATOR_BASE_URL)
                add(PHYSICAL_DEVICE_BASE_URL)
                add(ADB_REVERSE_BASE_URL)
            } else {
                add(PHYSICAL_DEVICE_BASE_URL)
                add(ADB_REVERSE_BASE_URL)
            }
        }.distinct()

        for (candidate in candidates) {
            if (isUrlReachable(candidate, timeoutMs = 1800)) {
                return candidate
            }
        }
        return null
    }

    private fun normalizeToBaseUrl(input: String?): String? {
        val raw = input?.trim().orEmpty()
        if (raw.isEmpty()) return null
        val withScheme = if (raw.startsWith("http://") || raw.startsWith("https://")) raw else "http://$raw"
        val trimmed = withScheme.trimEnd('/')
        return if (trimmed.endsWith("motobuddy_api")) "$trimmed/" else "$trimmed/motobuddy_api/"
    }
}
