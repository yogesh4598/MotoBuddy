
package com.example.motobuddy.data.remote

import android.content.Context
import android.os.Build

object ApiConstants {
    const val PC_IPV4_ADDRESS = "172.23.176.204"
    const val EMULATOR_BASE_URL = "http://10.0.2.2/motobuddy_api/"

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
            prefs.edit().remove(KEY_SERVER_HOST).apply()
            customBaseUrlOverride = null
        } else {
            prefs.edit().putString(KEY_SERVER_HOST, cleaned).apply()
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

    private fun normalizeToBaseUrl(input: String?): String? {
        val raw = input?.trim().orEmpty()
        if (raw.isEmpty()) return null
        val withScheme = if (raw.startsWith("http://") || raw.startsWith("https://")) raw else "http://$raw"
        val trimmed = withScheme.trimEnd('/')
        return if (trimmed.endsWith("motobuddy_api")) "$trimmed/" else "$trimmed/motobuddy_api/"
    }
}
