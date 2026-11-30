package com.example.motobuddy.ai

import android.content.Context
import com.example.motobuddy.data.local.AuthManager
import com.example.motobuddy.data.mechanic.MechanicKnowledgeEngine
import com.example.motobuddy.data.model.Motorcycle
import com.example.motobuddy.data.remote.ApiConstants
import com.example.motobuddy.data.repository.MotoRepository
import com.example.motobuddy.mapping.LocationHelper
import com.example.motobuddy.navigation.Screen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

enum class VoiceIntent(val badge: String) {
    NEAREST_PETROL("FUEL"),
    NEAREST_REPAIR("REPAIR"),
    NEAREST_HOSPITAL("HOSPITAL"),
    WEATHER_CHECK("WEATHER"),
    BIKE_STATUS("GARAGE"),
    SCENIC_ROUTES("ROUTES"),
    TRIP_PLANNING("PLANNER"),
    FUEL_LOG("FUEL LOG"),
    EMERGENCY_SOS("SOS"),
    MECHANIC_DIAGNOSIS("MECHANIC"),
    TOURIST_PLACES("VIEWPOINTS"),
    DOCUMENTS("DOCUMENTS"),
    UNKNOWN("ASSISTANT")
}

data class VoiceResult(
    val intent: VoiceIntent,
    val spoken: String,
    val navRoute: String? = null,
    val btnRoute: String? = null,
    val btnLabel: String? = null
)

object VoiceRidingAssistant {

    private val http = OkHttpClient.Builder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .build()

    suspend fun process(ctx: Context, transcript: String): VoiceResult = withContext(Dispatchers.IO) {
        val t = transcript.trim()
        if (t.isBlank()) return@withContext VoiceResult(
            VoiceIntent.UNKNOWN,
            "I did not catch that. Try: nearest petrol pump, weather, bike status, or SOS."
        )

        val repo = MotoRepository(ctx)
        val bike = repo.getMotorcycle()

        val remote = tryRemote(ctx, t, bike)
        val intent = remote?.first ?: localClassify(t)
        val advice = remote?.second

        buildResult(intent, advice, ctx, repo, bike, t)
    }

    private suspend fun buildResult(
        intent: VoiceIntent,
        advice: String?,
        ctx: Context,
        repo: MotoRepository,
        bike: Motorcycle,
        raw: String
    ): VoiceResult = when (intent) {
        VoiceIntent.NEAREST_PETROL -> VoiceResult(intent, "Opening nearby petrol pumps.", Screen.NearbyPetrolPumps.route, Screen.NearbyPetrolPumps.route, "Petrol Pumps")
        VoiceIntent.NEAREST_REPAIR -> VoiceResult(intent, "Finding repair workshops.", Screen.NearbyRepairShops.route, Screen.NearbyRepairShops.route, "Repair Shops")
        VoiceIntent.NEAREST_HOSPITAL -> VoiceResult(intent, "Locating hospitals.", Screen.NearbyHospitals.route, Screen.NearbyHospitals.route, "Hospitals")
        VoiceIntent.SCENIC_ROUTES -> VoiceResult(intent, "Opening nearby scenic routes.", Screen.ScenicRoutes.route, Screen.ScenicRoutes.route, "Scenic Routes")
        VoiceIntent.TOURIST_PLACES -> VoiceResult(intent, "Opening nearby rider viewpoints and pit stops.", Screen.TouristPlaces.route, Screen.TouristPlaces.route, "Viewpoints")
        VoiceIntent.DOCUMENTS -> VoiceResult(intent, "Opening your vehicle documents vault.", Screen.BikeDocuments.route, Screen.BikeDocuments.route, "Documents")
        VoiceIntent.TRIP_PLANNING -> VoiceResult(intent, "Opening route planner.", Screen.RouteSelection.route, Screen.RouteSelection.route, "Plan Route")
        VoiceIntent.FUEL_LOG -> VoiceResult(intent, "Opening fuel tracker.", Screen.FuelCostCalculator.route, Screen.FuelCostCalculator.route, "Fuel Tracker")
        VoiceIntent.EMERGENCY_SOS -> VoiceResult(intent, "Activating emergency SOS.", Screen.EmergencySOS.route, Screen.EmergencySOS.route, "Emergency SOS")
        VoiceIntent.WEATHER_CHECK -> {
            val w = getWeatherSpeech(ctx)
            VoiceResult(intent, w, null, Screen.WeatherRoadConditions.route, "Full Report")
        }
        VoiceIntent.BIKE_STATUS -> {
            val prefs = repo.getPreferences()
            val recs = repo.getMaintenanceRecords()
            val fuel = repo.getFuelEntries()
            val avg = repo.calculateAverageMileage(fuel)
            val last = recs.firstOrNull()
            val s = buildString {
                append("${bike.make} ${bike.model} at ${prefs.formatOdometer(bike.odometerKm)}. ")
                if (last != null) {
                    val d = (bike.odometerKm - last.odometerKm).coerceAtLeast(0)
                    append("Last service: ${last.title}, ${prefs.formatOdometer(d)} ago. ")
                }
                append("Avg mileage: ${String.format(Locale.US, "%.1f", avg)} km per liter.")
            }
            VoiceResult(intent, s, null, Screen.MyBike.route, "Open Garage")
        }
        VoiceIntent.MECHANIC_DIAGNOSIS -> {
            val sp = if (!advice.isNullOrBlank()) advice else {
                val diag = MechanicKnowledgeEngine.diagnoseOffline(raw, bike, repo.getMaintenanceRecords())
                diag.text.lineSequence().filter { it.isNotBlank() }.take(3).joinToString(". ")
                    .replace("⚠️", "").replace("🔧", "").trim()
                    .ifBlank { "Open AI Mechanic for full diagnostic steps." }
            }
            VoiceResult(intent, sp, null, Screen.MechanicAssistant.route, "AI Mechanic")
        }
        VoiceIntent.UNKNOWN -> VoiceResult(intent, "Try: nearest petrol, weather, bike status, repair shop, or describe an issue.")
    }

    private fun tryRemote(ctx: Context, text: String, bike: Motorcycle): Pair<VoiceIntent, String?>? {
        return try {
            val tok = AuthManager(ctx).getAuthToken() ?: return null
            val body = JSONObject().apply {
                put("text", text)
                put("motorcycleModel", "${bike.make} ${bike.model}")
                put("odometerKm", bike.odometerKm)
            }.toString()
            val rq = Request.Builder()
                .url("${ApiConstants.BASE_URL}api/v1/mechanic/voice_intent.php")
                .addHeader("Authorization", "Bearer $tok")
                .post(body.toRequestBody("application/json".toMediaType()))
                .build()
            http.newCall(rq).execute().use { r ->
                if (!r.isSuccessful) return null
                val j = JSONObject(r.body?.string().orEmpty())
                if (!j.optBoolean("success")) return null
                val d = j.optJSONObject("data") ?: return null
                val iStr = d.optString("intent", "")
                val vi = VoiceIntent.entries.firstOrNull { it.name == iStr } ?: return null
                val adv = d.optString("spokenAdvice").takeIf { it.isNotBlank() && it != "null" }
                vi to adv
            }
        } catch (_: Exception) { null }
    }

    private fun localClassify(text: String): VoiceIntent {
        val l = text.lowercase(Locale.US)
        return when {
            listOf("sos", "emergency", "crash", "accident", "help me").any { l.contains(it) } ->
                if (l.contains("hospital") || l.contains("clinic")) VoiceIntent.NEAREST_HOSPITAL else VoiceIntent.EMERGENCY_SOS
            listOf("petrol", "fuel", "gas station", "refuel", "pump").any { l.contains(it) } ->
                if (listOf("log", "mileage", "cost").any { l.contains(it) }) VoiceIntent.FUEL_LOG else VoiceIntent.NEAREST_PETROL
            listOf("repair", "workshop", "service center", "puncture").any { l.contains(it) } -> VoiceIntent.NEAREST_REPAIR
            listOf("hospital", "clinic", "medical").any { l.contains(it) } -> VoiceIntent.NEAREST_HOSPITAL
            listOf("weather", "rain", "wind", "temperature", "forecast").any { l.contains(it) } -> VoiceIntent.WEATHER_CHECK
            listOf("scenic", "curvy", "twisty", "mountain route", "ghat").any { l.contains(it) } -> VoiceIntent.SCENIC_ROUTES
            listOf("viewpoint", "waterfall", "tourist", "pit stop", "sightseeing").any { l.contains(it) } -> VoiceIntent.TOURIST_PLACES
            listOf("document", "license", "insurance", "puc", "registration", "rc ").any { l.contains(it) } -> VoiceIntent.DOCUMENTS
            listOf("plan trip", "plan a ride", "route", "navigate").any { l.contains(it) } -> VoiceIntent.TRIP_PLANNING
            listOf("fuel log", "mileage", "fuel cost").any { l.contains(it) } -> VoiceIntent.FUEL_LOG
            listOf("bike status", "bike health", "odometer", "maintenance", "garage").any { l.contains(it) } -> VoiceIntent.BIKE_STATUS
            listOf("brake", "clutch", "chain", "engine", "noise", "smoke", "battery", "overheat", "wobble", "tyre", "abs", "fork", "misfire").any { l.contains(it) } -> VoiceIntent.MECHANIC_DIAGNOSIS
            else -> VoiceIntent.UNKNOWN
        }
    }

    private suspend fun getWeatherSpeech(ctx: Context): String {
        return try {
            val loc = LocationHelper.getCurrentLocation(ctx) ?: return "GPS unavailable. Enable location for weather."
            val place = LocationHelper.getPlaceName(ctx, loc.latitude, loc.longitude)
            val url = String.format(Locale.US,
                "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f&current=temperature_2m,wind_speed_10m&hourly=precipitation_probability&forecast_days=1",
                loc.latitude, loc.longitude)
            val rq = Request.Builder().url(url).header("User-Agent", "MotoBuddy/1.0").build()
            http.newCall(rq).execute().use { r ->
                if (!r.isSuccessful) return "Weather service unavailable."
                val j = JSONObject(r.body?.string().orEmpty())
                val c = j.optJSONObject("current") ?: return "No weather data."
                val t = c.optDouble("temperature_2m", 0.0).roundToInt()
                val w = c.optDouble("wind_speed_10m", 0.0).roundToInt()
                val rp = j.optJSONObject("hourly")?.optJSONArray("precipitation_probability")?.optInt(0, 0) ?: 0
                val tip = when { rp >= 60 -> "Rain likely, wear waterproof gear."; w >= 30 -> "Strong winds, watch crosswinds."; else -> "Clear for riding." }
                "$place: ${t}C, wind ${w} km/h, rain $rp%. $tip"
            }
        } catch (_: Exception) { "Cannot reach weather service." }
    }
}

