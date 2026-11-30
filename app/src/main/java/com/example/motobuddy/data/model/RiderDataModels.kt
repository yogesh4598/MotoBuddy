package com.example.motobuddy.data.model

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

data class EmergencyContact(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val relationship: String = "Family",
    val phone: String = ""
)

enum class DocExpiryStatus(val label: String) {
    VALID("VERIFIED"),
    EXPIRING_SOON("EXPIRING SOON"),
    EXPIRED("EXPIRED"),
    NO_DATE("SAVED")
}

data class VehicleDocument(
    val id: String = UUID.randomUUID().toString(),
    val docType: String = "",
    val docNumber: String = "",
    val expiryDate: String = "",
    val photoUri: String = "",
    val notes: String = ""
) {
    fun computeExpiryStatus(now: Date = Date()): Pair<DocExpiryStatus, Int?> {
        val raw = expiryDate.trim()
        if (raw.isBlank()) return DocExpiryStatus.NO_DATE to null

        val formats = listOf(
            "dd MMM yyyy",
            "yyyy-MM-dd",
            "dd/MM/yyyy",
            "dd-MM-yyyy",
            "MMM yyyy"
        )
        var parsed: Date? = null
        for (fmt in formats) {
            try {
                val sdf = SimpleDateFormat(fmt, Locale.US).apply { isLenient = false }
                parsed = sdf.parse(raw)
                if (parsed != null) break
            } catch (_: Exception) {
            }
        }
        if (parsed == null) return DocExpiryStatus.NO_DATE to null

        val diffDays = ((parsed.time - now.time) / (1000L * 60L * 60L * 24L)).toInt()
        return when {
            diffDays < 0 -> DocExpiryStatus.EXPIRED to diffDays
            diffDays <= 30 -> DocExpiryStatus.EXPIRING_SOON to diffDays
            else -> DocExpiryStatus.VALID to diffDays
        }
    }
}

data class RiderPreferences(
    val useKm: Boolean = true,
    val offlineMapCache: Boolean = true,
    val weatherAlerts: Boolean = true,
    val maintenanceAlerts: Boolean = true,
    val cornerCoachAlerts: Boolean = true
) {
    fun distanceUnit(): String = if (useKm) "km" else "mi"

    fun convertDistance(km: Double): Double = if (useKm) km else km * 0.621371

    fun formatOdometer(km: Int): String {
        val v = if (useKm) km else (km * 0.621371).roundToInt()
        return "$v ${distanceUnit()}"
    }

    fun formatDistance(km: Double, decimals: Int = 1): String {
        val v = convertDistance(km)
        return String.format(Locale.US, "%.${decimals}f %s", v, distanceUnit())
    }
}
