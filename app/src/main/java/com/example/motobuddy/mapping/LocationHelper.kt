package com.example.motobuddy.mapping

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Looper
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.Locale
import kotlin.coroutines.resume

object LocationHelper {
    private val httpClient by lazy { OkHttpClient() }

    fun hasLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun isGpsEnabled(context: Context): Boolean {
        val locManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return false
        return locManager.isProviderEnabled(LocationManager.GPS_PROVIDER) || locManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
    }

    /**
     * Resolves latitude/longitude to a concise human-readable place name (e.g. "Kothrud, Pune")
     * using Android Geocoder with an OpenStreetMap Nominatim fallback.
     */
    suspend fun getPlaceName(context: Context, lat: Double, lon: Double): String = withContext(Dispatchers.IO) {
        try {
            if (Geocoder.isPresent()) {
                val geocoder = Geocoder(context, Locale.getDefault())
                @Suppress("DEPRECATION")
                val addresses = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    suspendCancellableCoroutine { cont ->
                        geocoder.getFromLocation(lat, lon, 1) { list ->
                            if (cont.isActive) cont.resume(list)
                        }
                    }
                } else {
                    geocoder.getFromLocation(lat, lon, 1)
                }

                val addr = addresses?.firstOrNull()
                if (addr != null) {
                    val area = addr.subLocality ?: addr.thoroughfare
                    val city = addr.locality ?: addr.subAdminArea ?: addr.adminArea
                    val parts = listOfNotNull(area, city)
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .distinct()
                    if (parts.isNotEmpty()) {
                        return@withContext parts.joinToString(", ")
                    }
                }
            }
        } catch (_: Exception) {
            // Fall through to Nominatim reverse geocoding
        }

        try {
            val url = "https://nominatim.openstreetmap.org/reverse?format=json&lat=$lat&lon=$lon&zoom=14&addressdetails=1"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "MotoBuddyAndroid/1.0 (contact@motobuddy.app)")
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val body = response.body?.string()
                    if (!body.isNullOrBlank()) {
                        val json = JSONObject(body)
                        val addr = json.optJSONObject("address")
                        if (addr != null) {
                            val area = addr.optString("suburb").ifBlank {
                                addr.optString("neighbourhood").ifBlank {
                                    addr.optString("road")
                                }
                            }
                            val city = addr.optString("city").ifBlank {
                                addr.optString("town").ifBlank {
                                    addr.optString("village").ifBlank {
                                        addr.optString("state_district").ifBlank {
                                            addr.optString("state")
                                        }
                                    }
                                }
                            }
                            val parts = listOf(area, city).filter { it.isNotBlank() }.distinct()
                            if (parts.isNotEmpty()) {
                                return@withContext parts.joinToString(", ")
                            }
                        }
                        val displayName = json.optString("display_name")
                        if (displayName.isNotBlank()) {
                            return@withContext displayName.split(",").take(2).joinToString(",") { it.trim() }
                        }
                    }
                }
            }
        } catch (_: Exception) {
            // Fall through to fallback label
        }

        "Current Location"
    }

    @SuppressLint("MissingPermission")
    fun requestLocationUpdates(
        context: Context,
        onLocationReceived: (Location) -> Unit
    ): LocationCallback? {
        if (!hasLocationPermission(context)) return null

        try {
            val fusedClient = LocationServices.getFusedLocationProviderClient(context)
            val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 2000L)
                .setMinUpdateIntervalMillis(1000L)
                .setMinUpdateDistanceMeters(2f)
                .build()

            val callback = object : LocationCallback() {
                override fun onLocationResult(result: LocationResult) {
                    result.lastLocation?.let { loc ->
                        onLocationReceived(loc)
                    }
                }
            }

            fusedClient.requestLocationUpdates(locationRequest, callback, Looper.getMainLooper())
            return callback
        } catch (e: Exception) {
            e.printStackTrace()
            return null
        }
    }

    fun removeLocationUpdates(context: Context, callback: LocationCallback?) {
        if (callback == null) return
        try {
            val fusedClient = LocationServices.getFusedLocationProviderClient(context)
            fusedClient.removeLocationUpdates(callback)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun getCurrentLocation(context: Context): Location? = withContext(Dispatchers.Main) {
        if (!hasLocationPermission(context)) return@withContext null

        val locManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return@withContext null

        val gpsLoc = try { locManager.getLastKnownLocation(LocationManager.GPS_PROVIDER) } catch (e: Exception) { null }
        if (gpsLoc != null && (System.currentTimeMillis() - gpsLoc.time) < 120000) {
            return@withContext gpsLoc
        }

        val netLoc = try { locManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER) } catch (e: Exception) { null }
        if (netLoc != null && (System.currentTimeMillis() - netLoc.time) < 120000) {
            return@withContext netLoc
        }

        val freshFix = withTimeoutOrNull(7_500L) {
            suspendCancellableCoroutine { continuation ->
                val listener = object : LocationListener {
                    override fun onLocationChanged(location: Location) {
                        try { locManager.removeUpdates(this) } catch (_: Exception) {}
                        if (continuation.isActive) continuation.resume(location)
                    }

                    @Deprecated("Deprecated in API 29")
                    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
                    override fun onProviderEnabled(provider: String) {}
                    override fun onProviderDisabled(provider: String) {
                        if (continuation.isActive) continuation.resume(gpsLoc ?: netLoc)
                    }
                }

                continuation.invokeOnCancellation {
                    try { locManager.removeUpdates(listener) } catch (_: Exception) {}
                }

                try {
                    if (locManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                        @Suppress("DEPRECATION")
                        locManager.requestSingleUpdate(LocationManager.GPS_PROVIDER, listener, Looper.getMainLooper())
                    } else if (locManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                        @Suppress("DEPRECATION")
                        locManager.requestSingleUpdate(LocationManager.NETWORK_PROVIDER, listener, Looper.getMainLooper())
                    } else {
                        if (continuation.isActive) continuation.resume(gpsLoc ?: netLoc)
                    }
                } catch (_: Exception) {
                    if (continuation.isActive) continuation.resume(gpsLoc ?: netLoc)
                }
            }
        }
        freshFix ?: gpsLoc ?: netLoc
    }
}
