package com.example.motobuddy.ai

import android.content.Context
import com.example.motobuddy.data.local.AuthManager
import com.example.motobuddy.data.mechanic.BikeMaintenanceSpec
import com.example.motobuddy.data.mechanic.BikeSpecsCatalog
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
    SPECS_LOOKUP("SPECS"),
    FUEL_RANGE("RANGE"),
    SERVICE_HISTORY("SERVICE"),
    AI_DIAGNOSTICS("AI SUITE"),
    LIVE_RIDE("LIVE RIDE"),
    SCENIC_ROUTES("ROUTES"),
    TRIP_PLANNING("PLANNER"),
    TRIP_HISTORY("TRIPS"),
    FUEL_LOG("FUEL LOG"),
    EMERGENCY_SOS("SOS"),
    ICE_CONTACTS("ICE"),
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
    val btnLabel: String? = null,
    val pendingMechanicPrompt: String? = null,
    val setFreeTrackMode: Boolean = false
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
            "I did not catch that. Try: tyre pressure, fuel range, nearest petrol pump, weather, bike status, or SOS."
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
        VoiceIntent.NEAREST_REPAIR -> VoiceResult(intent, "Finding nearby repair workshops.", Screen.NearbyRepairShops.route, Screen.NearbyRepairShops.route, "Repair Shops")
        VoiceIntent.NEAREST_HOSPITAL -> VoiceResult(intent, "Locating nearest hospitals.", Screen.NearbyHospitals.route, Screen.NearbyHospitals.route, "Hospitals")
        VoiceIntent.SCENIC_ROUTES -> VoiceResult(intent, "Opening scenic riding routes.", Screen.ScenicRoutes.route, Screen.ScenicRoutes.route, "Scenic Routes")
        VoiceIntent.TOURIST_PLACES -> VoiceResult(intent, "Opening nearby viewpoints and pit stops.", Screen.TouristPlaces.route, Screen.TouristPlaces.route, "Viewpoints")
        VoiceIntent.DOCUMENTS -> VoiceResult(intent, "Opening your vehicle documents vault.", Screen.BikeDocuments.route, Screen.BikeDocuments.route, "Documents")
        VoiceIntent.ICE_CONTACTS -> VoiceResult(intent, "Opening your ICE emergency contacts.", Screen.EmergencyContacts.route, Screen.EmergencyContacts.route, "Emergency Contacts")
        VoiceIntent.SERVICE_HISTORY -> VoiceResult(intent, "Opening service history and maintenance logbook.", Screen.ServiceHistory.route, Screen.ServiceHistory.route, "Service History")
        VoiceIntent.AI_DIAGNOSTICS -> VoiceResult(intent, "Opening MotoBuddy AI diagnostic scanners.", Screen.AiFeaturesHub.route, Screen.AiFeaturesHub.route, "AI Suite")
        VoiceIntent.TRIP_HISTORY -> VoiceResult(intent, "Opening your saved trip history.", Screen.TripHistory.route, Screen.TripHistory.route, "Trip History")
        VoiceIntent.TRIP_PLANNING -> VoiceResult(intent, "Opening route planner.", Screen.RouteSelection.route, Screen.RouteSelection.route, "Plan Route")
        VoiceIntent.LIVE_RIDE -> VoiceResult(
            intent = intent,
            spoken = "Starting live GPS ride telemetry.",
            navRoute = Screen.LiveNavigation.route,
            btnRoute = Screen.LiveNavigation.route,
            btnLabel = "Live Ride",
            setFreeTrackMode = true
        )
        VoiceIntent.FUEL_LOG -> VoiceResult(intent, "Opening fuel calculator and log.", Screen.FuelCostCalculator.route, Screen.FuelCostCalculator.route, "Fuel Tracker")
        VoiceIntent.EMERGENCY_SOS -> VoiceResult(intent, "Activating emergency SOS.", Screen.EmergencySOS.route, Screen.EmergencySOS.route, "Emergency SOS")
        VoiceIntent.WEATHER_CHECK -> {
            val w = getWeatherSpeech(ctx)
            VoiceResult(intent, w, null, Screen.WeatherRoadConditions.route, "Full Weather")
        }
        VoiceIntent.SPECS_LOOKUP -> {
            val spec = BikeSpecsCatalog.findSpec(bike.make, bike.model)
            val sp = if (!advice.isNullOrBlank()) advice else buildTargetedSpecSpeech(spec, raw)
            VoiceResult(intent, sp, null, Screen.MyBike.route, "Full Garage Specs")
        }
        VoiceIntent.FUEL_RANGE -> {
            val (catalogKmL, tankL) = BikeSpecsCatalog.findEconomy(bike.make, bike.model)
            val measuredAvg = repo.calculateAverageMileage(repo.getFuelEntries())
            val effectiveKmL = if (measuredAvg > 0.0) measuredAvg else catalogKmL
            val sourceLabel = if (measuredAvg > 0.0) "your logged average" else "catalog estimate"
            val fullTankRangeKm = (effectiveKmL * tankL).roundToInt()
            val spoken = "${bike.make} ${bike.model} has a $tankL liter tank and ${String.format(Locale.US, "%.1f", effectiveKmL)} km per liter ($sourceLabel), giving roughly $fullTankRangeKm km full-tank range."
            VoiceResult(intent, spoken, null, Screen.FuelCostCalculator.route, "Fuel Calculator")
        }
        VoiceIntent.BIKE_STATUS -> {
            val prefs = repo.getPreferences()
            val recs = repo.getMaintenanceRecords()
            val fuel = repo.getFuelEntries()
            val avg = repo.calculateAverageMileage(fuel)
            val spec = BikeSpecsCatalog.findSpec(bike.make, bike.model)
            val last = recs.firstOrNull()
            val s = buildString {
                append("${bike.make} ${bike.model} at ${prefs.formatOdometer(bike.odometerKm)}. ")
                append("Cold PSI ${spec.coldTyrePsiFront}/${spec.coldTyrePsiRear}, oil ${spec.engineOilGrade}. ")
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
            VoiceResult(
                intent = intent,
                spoken = sp,
                navRoute = null,
                btnRoute = Screen.MechanicAssistant.route,
                btnLabel = "Ask AI Mechanic",
                pendingMechanicPrompt = raw
            )
        }
        VoiceIntent.UNKNOWN -> VoiceResult(
            intent,
            "Try: tyre pressure, oil grade, fuel range, nearest petrol pump, repair shop, weather, start live ride, service history, or describe a bike symptom."
        )
    }

    private fun buildTargetedSpecSpeech(spec: BikeMaintenanceSpec, raw: String): String {
        val q = raw.lowercase(Locale.US)
        val axleNm = spec.torqueSpecs.firstOrNull()?.torqueNm ?: "90 Nm"
        val drainNm = spec.torqueSpecs.getOrNull(1)?.torqueNm ?: "22 Nm"
        val parts = mutableListOf<String>()
        if (listOf("psi", "tyre", "tire", "air", "pressure", "hawa").any { q.contains(it) }) {
            parts.add("cold tyre pressure is ${spec.coldTyrePsiFront} PSI front and ${spec.coldTyrePsiRear} PSI rear")
        }
        if (listOf("oil", "grade", "capacity", "lubricant").any { q.contains(it) }) {
            parts.add("engine oil is ${spec.engineOilGrade} (${spec.engineOilCapacity}) every ${spec.oilIntervalKm} km")
        }
        if (listOf("chain", "slack").any { q.contains(it) }) {
            parts.add("chain slack is ${spec.chainSlackMm}")
        }
        if (listOf("torque", "nm", "axle", "drain").any { q.contains(it) }) {
            parts.add("rear axle torque is $axleNm and oil drain plug is $drainNm")
        }
        if (listOf("plug", "spark").any { q.contains(it) }) {
            parts.add("spark plug is ${spec.sparkPlugSpec}")
        }
        if (listOf("coolant", "battery", "brake fluid").any { q.contains(it) }) {
            parts.add("brake fluid ${spec.brakeFluidType}, cooling ${spec.coolantSpec}, battery ${spec.batterySpec}")
        }
        if (parts.isNotEmpty()) {
            return "For your ${spec.make} ${spec.model}, ${parts.joinToString("; ")}."
        }
        return "${spec.make} ${spec.model}: Engine oil ${spec.engineOilGrade} (${spec.engineOilCapacity}), cold tyres ${spec.coldTyrePsiFront}/${spec.coldTyrePsiRear} PSI, chain slack ${spec.chainSlackMm}, rear axle torque $axleNm."
    }

    private fun tryRemote(ctx: Context, text: String, bike: Motorcycle): Pair<VoiceIntent, String?>? {
        return try {
            ApiConstants.init(ctx)
            val tok = AuthManager(ctx).getAuthToken() ?: return null
            val body = JSONObject().apply {
                put("text", text)
                put("motorcycleModel", "${bike.make} ${bike.model}")
                put("odometerKm", bike.odometerKm)
            }.toString()

            val baseCandidates = listOf(ApiConstants.BASE_URL) + ApiConstants.fallbackBaseUrls(ApiConstants.BASE_URL)
            for (base in baseCandidates.distinct()) {
                try {
                    val rq = Request.Builder()
                        .url("${base.trimEnd('/')}/api/v1/mechanic/voice_intent.php")
                        .addHeader("Authorization", "Bearer $tok")
                        .post(body.toRequestBody("application/json".toMediaType()))
                        .build()
                    http.newCall(rq).execute().use { r ->
                        if (!r.isSuccessful) continue
                        val j = JSONObject(r.body?.string().orEmpty())
                        if (!j.optBoolean("success")) continue
                        val d = j.optJSONObject("data") ?: continue
                        val iStr = d.optString("intent", "")
                        val vi = VoiceIntent.entries.firstOrNull { it.name == iStr } ?: continue
                        val adv = d.optString("spokenAdvice").takeIf { it.isNotBlank() && it != "null" }
                        return vi to adv
                    }
                } catch (_: Exception) {
                    // Try next host candidate
                }
            }
            null
        } catch (_: Exception) { null }
    }

    private fun localClassify(text: String): VoiceIntent {
        val l = text.lowercase(Locale.US)
        return when {
            listOf("emergency contact", "ice contact", "family contact", "sos contact").any { l.contains(it) } -> VoiceIntent.ICE_CONTACTS
            listOf("sos", "emergency", "crash", "accident", "help me", "ambulance", "dial 112").any { l.contains(it) } ->
                if (l.contains("hospital") || l.contains("clinic")) VoiceIntent.NEAREST_HOSPITAL else VoiceIntent.EMERGENCY_SOS
            BikeSpecsCatalog.isSpecsOrTorqueQuery(l) ||
                listOf("which oil", "what oil", "how much oil", "which coolant", "what battery", "tyre hawa", "air in tyre").any { l.contains(it) } ->
                VoiceIntent.SPECS_LOOKUP
            listOf("start ride", "live ride", "track ride", "track my ride", "speedometer", "start tracking").any { l.contains(it) } -> VoiceIntent.LIVE_RIDE
            listOf("tank range", "fuel range", "how far can i", "remaining range", "full tank range", "mileage of my bike").any { l.contains(it) } -> VoiceIntent.FUEL_RANGE
            listOf("service history", "service bill", "maintenance log", "maintenance record", "service record", "logbook").any { l.contains(it) } -> VoiceIntent.SERVICE_HISTORY
            listOf("scan wear", "wear scan", "inspect wear", "engine sound", "audio scan", "acoustic", "scan bill", "bill parser", "identify bike", "bike photo", "ai hub", "ai suite", "diagnostics").any { l.contains(it) } -> VoiceIntent.AI_DIAGNOSTICS
            listOf("trip history", "past ride", "saved trip", "previous ride", "ride history").any { l.contains(it) } -> VoiceIntent.TRIP_HISTORY
            listOf("petrol", "fuel", "gas station", "refuel", "pump", "bunk").any { l.contains(it) } ->
                if (listOf("log", "mileage", "cost", "calculator", "budget", "economy").any { l.contains(it) }) VoiceIntent.FUEL_LOG else VoiceIntent.NEAREST_PETROL
            listOf("repair", "workshop", "service center", "puncture", "mechanic shop", "bike garage").any { l.contains(it) } -> VoiceIntent.NEAREST_REPAIR
            listOf("hospital", "clinic", "medical", "doctor", "trauma").any { l.contains(it) } -> VoiceIntent.NEAREST_HOSPITAL
            listOf("weather", "rain", "wind", "temperature", "forecast", "storm").any { l.contains(it) } -> VoiceIntent.WEATHER_CHECK
            listOf("scenic", "curvy", "twisty", "mountain route", "ghat").any { l.contains(it) } -> VoiceIntent.SCENIC_ROUTES
            listOf("viewpoint", "waterfall", "tourist", "pit stop", "sightseeing").any { l.contains(it) } -> VoiceIntent.TOURIST_PLACES
            listOf("document", "license", "insurance", "puc", "registration", "rc ").any { l.contains(it) } -> VoiceIntent.DOCUMENTS
            listOf("plan trip", "plan a ride", "route", "navigate").any { l.contains(it) } -> VoiceIntent.TRIP_PLANNING
            listOf("fuel log", "mileage", "fuel cost").any { l.contains(it) } -> VoiceIntent.FUEL_LOG
            listOf("bike status", "bike health", "odometer", "maintenance", "garage").any { l.contains(it) } -> VoiceIntent.BIKE_STATUS
            listOf("brake", "clutch", "chain", "engine", "noise", "sound", "smoke", "battery", "overheat", "wobble", "tyre", "tire", "abs", "fork", "misfire", "stall", "click", "squeal", "leak", "tick", "rattle", "start").any { l.contains(it) } -> VoiceIntent.MECHANIC_DIAGNOSIS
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
