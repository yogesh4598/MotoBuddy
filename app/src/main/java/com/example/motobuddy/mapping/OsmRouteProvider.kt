package com.example.motobuddy.mapping

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.math.*

/**
 * OpenStreetMap geocoding + OSRM routing with detailed diagnostic logging and Photon OSM fallback.
 */
object OsmRouteProvider : MapProvider, RouteProvider, PlaceSearchProvider {
    private const val TAG = "MotoBuddy_Nominatim"
    override val providerName: String = "OpenStreetMap Nominatim + OSRM"
    override val isConfigured: Boolean = true

    private const val NOMINATIM_BASE = "https://nominatim.openstreetmap.org"
    private const val OSRM_BASE = "https://router.project-osrm.org"
    private const val USER_AGENT = "MotoBuddy/1.0 (Android; contact@motobuddy.app)"
    private const val NOMINATIM_MIN_INTERVAL_MS = 1_500L

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .callTimeout(35, TimeUnit.SECONDS)
        .build()

    private val nominatimMutex = Mutex()
    private var lastNominatimRequestAtMs = 0L
    private val geocodeCache = ConcurrentHashMap<String, Pair<Double, Double>>()
    private val queryCountMap = ConcurrentHashMap<String, Int>()

    override fun getStatusMessage(): String = "Nominatim geocoding and OSRM driving routes configured"

    override suspend fun calculateRoute(origin: String, destination: String): RouteResult {
        return calculateRouteWithCoords(null, null, origin, destination)
    }

    suspend fun calculateRouteWithCoords(
        startLat: Double?,
        startLon: Double?,
        origin: String,
        destination: String,
        destLat: Double? = null,
        destLon: Double? = null
    ): RouteResult {
        val cleanOrigin = origin.trim()
        val cleanDestination = destination.trim()
        Log.d(TAG, "[calculateRouteWithCoords] Called with origin='$cleanOrigin', dest='$cleanDestination', startLat=$startLat, startLon=$startLon")

        if (cleanOrigin.isBlank() || cleanDestination.isBlank()) {
            return failure(cleanOrigin, cleanDestination, "Enter both a starting location and a destination.")
        }

        return try {
            // Use GPS coordinates directly when available (0 Nominatim requests for origin)
            val originCoord = if (startLat != null && startLon != null && startLat != 0.0 && startLon != 0.0) {
                Log.d(TAG, "[calculateRouteWithCoords] Using direct GPS coordinates for origin: $startLat, $startLon (0 Geocoding calls made for origin)")
                Pair(startLat, startLon)
            } else {
                geocodeLocation(cleanOrigin, "calculateRouteWithCoords:origin")
                    ?: return failure(cleanOrigin, cleanDestination, "Geocoding Service: Could not find starting location '$cleanOrigin'. Try adding city and country.")
            }

            val destinationCoord = if (destLat != null && destLon != null && destLat.isFinite() && destLon.isFinite() && !(destLat == 0.0 && destLon == 0.0)) {
                Pair(destLat, destLon)
            } else {
                geocodeLocation(cleanDestination, "calculateRouteWithCoords:destination")
                    ?: return failure(cleanOrigin, cleanDestination, "Geocoding Service: Could not find destination '$cleanDestination'. Try adding city and country.")
            }

            // Nominatim returns (latitude, longitude); OSRM URL requires longitude,latitude.
            val routeUrl = String.format(
                Locale.US,
                "$OSRM_BASE/route/v1/driving/%.6f,%.6f;%.6f,%.6f?overview=full&geometries=geojson&steps=true",
                originCoord.second, originCoord.first,
                destinationCoord.second, destinationCoord.first
            )
            Log.d(TAG, "[calculateRouteWithCoords] Requesting OSRM Route URL: $routeUrl")

            val request = Request.Builder()
                .url(routeUrl)
                .header("User-Agent", USER_AGENT)
                .header("Accept", "application/json")
                .build()

            val responseBody = withContext(Dispatchers.IO) {
                client.newCall(request).execute().use { response ->
                    Log.d(TAG, "[calculateRouteWithCoords] OSRM Response HTTP Code: ${response.code}")
                    if (!response.isSuccessful) {
                        throw IOException("OSRM service error (HTTP ${response.code})")
                    }
                    response.body?.string() ?: throw IOException("OSRM returned an empty response")
                }
            }

            val json = JSONObject(responseBody)
            val osrmCode = json.optString("code")
            if (osrmCode != "Ok") {
                val message = json.optString("message").takeIf { it.isNotBlank() }
                    ?: "OSRM could not calculate a driving route ($osrmCode)."
                return failure(cleanOrigin, cleanDestination, message)
            }

            val routes = json.optJSONArray("routes")
                ?: return failure(cleanOrigin, cleanDestination, "OSRM response did not contain routes.")
            if (routes.length() == 0) {
                return failure(cleanOrigin, cleanDestination, "OSRM Routing: No drivable road route was found between these locations.")
            }

            val route = routes.getJSONObject(0)
            val distanceMeters = route.optDouble("distance", 0.0)
            val durationSeconds = route.optDouble("duration", 0.0)
            val geometry = route.optJSONObject("geometry")
                ?: return failure(cleanOrigin, cleanDestination, "OSRM returned a route without road geometry.")
            val coordinates = geometry.optJSONArray("coordinates")
                ?: return failure(cleanOrigin, cleanDestination, "OSRM route geometry did not contain coordinates.")

            val routePoints = parseRouteCoordinates(coordinates, cleanOrigin, cleanDestination)
            if (distanceMeters <= 0.0 || durationSeconds <= 0.0 || routePoints.size < 2) {
                return failure(cleanOrigin, cleanDestination, "OSRM returned incomplete route data.")
            }

            // Parse turn-by-turn maneuver steps from legs[0].steps
            val routeSteps = parseRouteSteps(route, cleanDestination)

            Log.d(TAG, "[calculateRouteWithCoords] OSRM Route Calculation SUCCESS: Distance=${distanceMeters / 1000.0}km, Points=${routePoints.size}, Steps=${routeSteps.size}")
            routeSteps.take(5).forEachIndexed { i, step ->
                Log.d(TAG, "  Step $i: type='${step.maneuverType}', modifier='${step.maneuverModifier}', dist=${step.distanceMeters}m, instruction='${step.instruction}', loc=(${step.latitude}, ${step.longitude})")
            }

            RouteResult(
                origin = cleanOrigin,
                destination = cleanDestination,
                distanceKm = distanceMeters / 1_000.0,
                estimatedDurationMinutes = durationSeconds / 60.0,
                isRealTimeRouting = true,
                points = routePoints,
                steps = routeSteps
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            Log.e(TAG, "[calculateRouteWithCoords] Exception: ${e.message}", e)
            failure(
                cleanOrigin,
                cleanDestination,
                when (e) {
                    is IOException -> "Service error: ${e.message ?: "connection failed"}"
                    else -> "Routing process error: ${e.message ?: e.javaClass.simpleName}"
                }
            )
        }
    }

    private fun parseRouteSteps(route: JSONObject, destinationName: String): List<RouteStep> {
        val list = mutableListOf<RouteStep>()
        try {
            val legs = route.optJSONArray("legs") ?: return emptyList()
            if (legs.length() == 0) return emptyList()
            val leg = legs.getJSONObject(0)
            val stepsArray = leg.optJSONArray("steps") ?: return emptyList()

            for (i in 0 until stepsArray.length()) {
                val stepObj = stepsArray.getJSONObject(i)
                val stepDist = stepObj.optDouble("distance", 0.0)
                val streetName = stepObj.optString("name", "")
                val maneuver = stepObj.optJSONObject("maneuver")

                var mType = "turn"
                var mModifier = ""
                var stepLat = 0.0
                var stepLon = 0.0

                if (maneuver != null) {
                    mType = maneuver.optString("type", "turn")
                    mModifier = maneuver.optString("modifier", "")
                    val locArr = maneuver.optJSONArray("location")
                    if (locArr != null && locArr.length() >= 2) {
                        stepLon = locArr.getDouble(0)
                        stepLat = locArr.getDouble(1)
                    }
                }

                val instruction = buildTurnInstruction(mType, mModifier, streetName, destinationName)
                list.add(RouteStep(instruction, stepDist, mType, mModifier, stepLat, stepLon))
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return list
    }

    private fun buildTurnInstruction(type: String, modifier: String, streetName: String, destinationName: String): String {
        val street = if (streetName.isNotBlank()) " onto $streetName" else ""
        val mod = modifier.replace("_", " ")
        return when (type) {
            "depart" -> "Depart towards $destinationName"
            "arrive" -> "You have arrived at your destination"
            "turn" -> if (mod.isNotBlank() && mod != "straight") "Turn $mod$street" else "Continue straight$street"
            "fork" -> "Keep ${mod.ifBlank { "right" }} at the fork$street"
            "end of road" -> "At the end of the road, turn ${mod.ifBlank { "right" }}$street"
            "roundabout", "rotary" -> "Enter roundabout$street"
            "merge" -> "Merge ${mod.ifBlank { "onto road" }}$street"
            "on ramp", "off ramp" -> "Take the ramp$street"
            else -> if (mod.isNotBlank() && mod != "straight") "Head $mod$street" else "Continue straight$street"
        }
    }

    suspend fun reverseGeocode(lat: Double, lon: Double): String? = withContext(Dispatchers.IO) {
        val caller = "reverseGeocode"
        val url = String.format(Locale.US, "$NOMINATIM_BASE/reverse?format=jsonv2&lat=%.6f&lon=%.6f&zoom=16", lat, lon)
        Log.d(TAG, "[$caller] Reverse geocoding request: lat=$lat, lon=$lon")
        val body = try { fetchNominatim(url, caller) } catch (e: Exception) { null } ?: return@withContext null
        return@withContext try {
            val obj = JSONObject(body)
            val name = obj.optString("display_name", "")
            if (name.isNotBlank()) {
                val parts = name.split(",")
                if (parts.size >= 2) "${parts[0].trim()}, ${parts[1].trim()}" else name
            } else null
        } catch (e: Exception) {
            null
        }
    }

    /** Geocodes destination strings using in-memory geocodeCache to avoid duplicate calls. */
    suspend fun geocodeLocation(query: String, callerFunction: String = "geocodeLocation"): Pair<Double, Double>? {
        val cacheKey = query.trim().lowercase(Locale.ROOT)
        val count = (queryCountMap[cacheKey] ?: 0) + 1
        queryCountMap[cacheKey] = count

        geocodeCache[cacheKey]?.let {
            Log.d(TAG, "[$callerFunction] CACHE HIT for '$query' (Query count: $count). Returning cached coords: $it")
            return it
        }

        Log.d(TAG, "[$callerFunction] CACHE MISS for '$query' (Query count: $count). Executing Nominatim HTTP Request...")

        val encoded = URLEncoder.encode(query, Charsets.UTF_8.name())
        val url = "$NOMINATIM_BASE/search?format=jsonv2&q=$encoded&limit=1"
        
        try {
            val body = fetchNominatim(url, callerFunction)
            val results = JSONArray(body)
            if (results.length() > 0) {
                val result = results.getJSONObject(0)
                val latitude = result.optString("lat").toDoubleOrNull()
                val longitude = result.optString("lon").toDoubleOrNull()
                if (latitude != null && longitude != null && latitude.isFinite() && longitude.isFinite()) {
                    val coordinates = latitude to longitude
                    geocodeCache[cacheKey] = coordinates
                    Log.d(TAG, "[$callerFunction] Nominatim SUCCESS for '$query' -> $coordinates. Cached result.")
                    return coordinates
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "[$callerFunction] Nominatim Request Failed (${e.message}). Attempting Photon OpenStreetMap Geocoder fallback for '$query'...")
            val fallbackUrl = "https://photon.komoot.io/api/?q=$encoded&limit=1"
            val fallbackBody = fetchSimpleHttp(fallbackUrl, "Photon_OSM")
            if (fallbackBody != null) {
                try {
                    val json = JSONObject(fallbackBody)
                    val features = json.optJSONArray("features")
                    if (features != null && features.length() > 0) {
                        val feat = features.getJSONObject(0)
                        val geom = feat.optJSONObject("geometry")
                        val coords = geom?.optJSONArray("coordinates")
                        if (coords != null && coords.length() >= 2) {
                            val longitude = coords.getDouble(0)
                            val latitude = coords.getDouble(1)
                            val coordinates = latitude to longitude
                            geocodeCache[cacheKey] = coordinates
                            Log.d(TAG, "[$callerFunction] Photon OpenStreetMap SUCCESS for '$query' -> $coordinates. Cached result.")
                            return coordinates
                        }
                    }
                } catch (pe: Exception) {
                    Log.e(TAG, "[$callerFunction] Photon JSON Error: ${pe.message}")
                }
            }
        }
        return null
    }

    private suspend fun fetchSimpleHttp(url: String, callerTag: String): String? = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .build()
        try {
            client.newCall(request).execute().use { response ->
                Log.d(TAG, "[$callerTag] Simple HTTP Code: ${response.code} for $url")
                if (response.isSuccessful) response.body?.string() else null
            }
        } catch (e: Exception) {
            Log.e(TAG, "[$callerTag] Simple HTTP Exception: ${e.message}")
            null
        }
    }

    /** Serializes public Nominatim calls, spaces them apart, and logs diagnostic headers & responses. */
    private suspend fun fetchNominatim(url: String, callerFunction: String = "unknown"): String = nominatimMutex.withLock {
        val now = System.currentTimeMillis()
        val elapsed = now - lastNominatimRequestAtMs
        val waitMs = NOMINATIM_MIN_INTERVAL_MS - elapsed
        if (waitMs > 0) {
            Log.d(TAG, "[$callerFunction] Rate-limiting delay active. Waiting ${waitMs}ms before firing request...")
            delay(waitMs)
        }
        lastNominatimRequestAtMs = System.currentTimeMillis()

        val requestTime = System.currentTimeMillis()
        Log.d(TAG, "[$callerFunction] Requesting URL at timestamp $requestTime: $url")

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .header("Accept-Language", "en")
            .build()

        withContext(Dispatchers.IO) {
            try {
                client.newCall(request).execute().use { response ->
                    val code = response.code
                    val retryAfter = response.header("Retry-After")
                    val server = response.header("Server")
                    val bodyString = response.body?.string() ?: ""

                    Log.d(TAG, "[$callerFunction] Response Received. Code: $code | Retry-After: $retryAfter | Server: $server | Body Length: ${bodyString.length}")

                    if (code == 429) {
                        Log.e(TAG, "[$callerFunction] HTTP 429 RATE LIMIT EXCEEDED from $url. Body: ${bodyString.take(200)}")
                        throw IOException("Nominatim rate limit reached (HTTP 429). Please wait a moment and tap Calculate Route.")
                    }
                    if (!response.isSuccessful) {
                        Log.e(TAG, "[$callerFunction] HTTP Error $code from $url. Body: ${bodyString.take(200)}")
                        throw IOException("Nominatim returned HTTP $code")
                    }
                    bodyString
                }
            } catch (e: Exception) {
                Log.e(TAG, "[$callerFunction] HTTP Request Failure for $url: ${e.message}")
                throw e
            }
        }
    }

    private fun parseRouteCoordinates(
        coordinates: JSONArray,
        origin: String,
        destination: String
    ): List<RoutePoint> {
        val points = ArrayList<RoutePoint>(coordinates.length())
        for (index in 0 until coordinates.length()) {
            val pair = coordinates.optJSONArray(index) ?: continue
            if (pair.length() < 2) continue
            // GeoJSON is [longitude, latitude] (not [latitude, longitude]).
            val longitude = pair.optDouble(0, Double.NaN)
            val latitude = pair.optDouble(1, Double.NaN)
            if (!longitude.isFinite() || !latitude.isFinite()) continue
            if (longitude !in -180.0..180.0 || latitude !in -90.0..90.0) continue

            val label = when (index) {
                0 -> origin
                coordinates.length() - 1 -> destination
                else -> ""
            }
            points.add(RoutePoint(latitude = latitude, longitude = longitude, label = label))
        }
        return points
    }

    override suspend fun searchNearbyPlaces(query: String, location: String?): List<PlaceSearchResult> =
        searchNearbyPlacesWithCoords(query, location, null, null)

    suspend fun searchNearbyPlacesWithCoords(
        query: String,
        location: String?,
        userLat: Double?,
        userLon: Double?
    ): List<PlaceSearchResult> = withContext(Dispatchers.IO) {
        val caller = "searchNearbyPlacesWithCoords"
        try {
            // Resolve target center coordinates (either device GPS or geocoded manual location)
            var centerLat = userLat
            var centerLon = userLon
            if ((centerLat == null || centerLon == null) && !location.isNullOrBlank()) {
                val geocoded = geocodeLocation(location.trim(), caller)
                if (geocoded != null) {
                    centerLat = geocoded.first
                    centerLon = geocoded.second
                }
            }

            if (centerLat != null && centerLon != null) {
                val lower = query.lowercase(Locale.ROOT)
                if (isOverpassCategory(lower)) {
                    val radii = if (isScenicOrTouristQuery(lower)) listOf(25000, 65000) else listOf(10000, 25000)
                    for (radius in radii) {
                        val overpassResults = queryOverpassNearby(query, centerLat, centerLon, radiusMeters = radius)
                        if (overpassResults.isNotEmpty()) {
                            return@withContext overpassResults
                        }
                    }
                }

                // 2. Fallback: Bounded Nominatim viewbox (~20-45 km box) so far-away cities are never returned
                val delta = if (isScenicOrTouristQuery(lower)) 0.45 else 0.18
                val searchTerm = when {
                    lower.contains("petrol") || lower.contains("fuel") -> "fuel"
                    lower.contains("repair") -> "motorcycle"
                    lower.contains("scenic") || lower.contains("pass") || lower.contains("ghat") || lower.contains("twisty") -> "viewpoint"
                    lower.contains("tourist") || lower.contains("pit stop") -> "viewpoint"
                    else -> query
                }
                val encoded = URLEncoder.encode(searchTerm, Charsets.UTF_8.name())
                val boundedUrl = String.format(
                    Locale.US,
                    "$NOMINATIM_BASE/search?format=jsonv2&q=%s&viewbox=%.6f,%.6f,%.6f,%.6f&bounded=1&limit=15",
                    encoded,
                    centerLon - delta,
                    centerLat + delta,
                    centerLon + delta,
                    centerLat - delta
                )
                val body = fetchNominatim(boundedUrl, caller)
                val boundedResults = parseNominatimResults(JSONArray(body), query, centerLat, centerLon)
                if (boundedResults.isNotEmpty()) {
                    return@withContext boundedResults
                }
            }

            // Last-resort text search only when no coordinates could be resolved
            val searchText = if (location.isNullOrBlank()) query else "$query in $location"
            val encoded = URLEncoder.encode(searchText, Charsets.UTF_8.name())
            val url = "$NOMINATIM_BASE/search?format=jsonv2&q=$encoded&limit=15"
            val body = fetchNominatim(url, caller)
            parseNominatimResults(JSONArray(body), query, centerLat, centerLon)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    private fun isScenicOrTouristQuery(lower: String): Boolean {
        return listOf(
            "scenic", "pass", "ghat", "twisty", "twisties", "mountain",
            "tourist", "viewpoint", "attraction", "waterfall", "peak", "lake", "fort", "dam", "off-road", "trail"
        ).any { lower.contains(it) }
    }

    private fun isOverpassCategory(lower: String): Boolean {
        return lower.contains("petrol") || lower.contains("fuel") || lower.contains("gas") ||
            lower.contains("hospital") || lower.contains("clinic") ||
            lower.contains("repair") || lower.contains("workshop") || lower.contains("mechanic") ||
            lower.contains("cafe") || lower.contains("coffee") ||
            isScenicOrTouristQuery(lower)
    }

    private fun queryOverpassNearby(
        query: String,
        lat: Double,
        lon: Double,
        radiusMeters: Int
    ): List<PlaceSearchResult> {
        val lower = query.lowercase(Locale.ROOT)
        val filterBlock = when {
            lower.contains("petrol") || lower.contains("fuel") || lower.contains("gas") ->
                "nwr[\"amenity\"=\"fuel\"](around:$radiusMeters,$lat,$lon);"
            lower.contains("hospital") || lower.contains("clinic") ->
                "nwr[\"amenity\"=\"hospital\"](around:$radiusMeters,$lat,$lon);nwr[\"amenity\"=\"clinic\"](around:$radiusMeters,$lat,$lon);"
            lower.contains("cafe") || lower.contains("coffee") ->
                "nwr[\"amenity\"=\"cafe\"](around:$radiusMeters,$lat,$lon);"
            lower.contains("off-road") || lower.contains("trail") ->
                "nwr[\"natural\"=\"peak\"](around:$radiusMeters,$lat,$lon);nwr[\"tourism\"=\"camp_site\"](around:$radiusMeters,$lat,$lon);nwr[\"leisure\"=\"nature_reserve\"](around:$radiusMeters,$lat,$lon);"
            lower.contains("scenic") || lower.contains("pass") || lower.contains("ghat") || lower.contains("twisty") || lower.contains("twisties") || lower.contains("mountain") ->
                "nwr[\"mountain_pass\"=\"yes\"](around:$radiusMeters,$lat,$lon);nwr[\"natural\"=\"saddle\"](around:$radiusMeters,$lat,$lon);nwr[\"natural\"=\"peak\"](around:$radiusMeters,$lat,$lon);nwr[\"tourism\"=\"viewpoint\"](around:$radiusMeters,$lat,$lon);"
            lower.contains("tourist") || lower.contains("viewpoint") || lower.contains("attraction") || lower.contains("waterfall") || lower.contains("lake") || lower.contains("fort") || lower.contains("dam") ->
                "nwr[\"tourism\"=\"viewpoint\"](around:$radiusMeters,$lat,$lon);nwr[\"tourism\"=\"attraction\"](around:$radiusMeters,$lat,$lon);nwr[\"waterway\"=\"waterfall\"](around:$radiusMeters,$lat,$lon);nwr[\"historic\"=\"fort\"](around:$radiusMeters,$lat,$lon);"
            else ->
                "nwr[\"shop\"=\"motorcycle\"](around:$radiusMeters,$lat,$lon);nwr[\"shop\"=\"motorcycle_repair\"](around:$radiusMeters,$lat,$lon);nwr[\"craft\"=\"motorcycle_repair\"](around:$radiusMeters,$lat,$lon);nwr[\"shop\"=\"car_repair\"](around:$radiusMeters,$lat,$lon);"
        }
        val overpassQuery = "[out:json][timeout:12];($filterBlock);out center 25;"
        val encodedQuery = URLEncoder.encode(overpassQuery, Charsets.UTF_8.name())
        val url = "https://overpass-api.de/api/interpreter?data=$encodedQuery"

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .build()

        return try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return emptyList()
                val body = response.body?.string() ?: return emptyList()
                val json = JSONObject(body)
                val elements = json.optJSONArray("elements") ?: return emptyList()
                val results = mutableListOf<PlaceSearchResult>()
                val seenNames = mutableSetOf<String>()
                for (i in 0 until elements.length()) {
                    val el = elements.optJSONObject(i) ?: continue
                    val center = el.optJSONObject("center")
                    val pLat = center?.optDouble("lat", Double.NaN) ?: el.optDouble("lat", Double.NaN)
                    val pLon = center?.optDouble("lon", Double.NaN) ?: el.optDouble("lon", Double.NaN)
                    if (!pLat.isFinite() || !pLon.isFinite()) continue

                    val tags = el.optJSONObject("tags")
                    val rawName = tags?.optString("name", "").orEmpty().ifBlank {
                        tags?.optString("brand", "").orEmpty().ifBlank {
                            tags?.optString("operator", "").orEmpty()
                        }
                    }
                    if (isScenicOrTouristQuery(lower) && rawName.isBlank()) continue
                    val displayName = rawName.ifBlank {
                        when {
                            lower.contains("fuel") || lower.contains("petrol") -> "Fuel Station"
                            lower.contains("hospital") -> "Hospital / Clinic"
                            lower.contains("cafe") || lower.contains("coffee") -> "Rider Café"
                            else -> "Motorcycle Repair Shop"
                        }
                    }
                    if (!seenNames.add(displayName.lowercase(Locale.ROOT))) continue
                    val addrParts = listOfNotNull(
                        tags?.optString("addr:street")?.takeIf { it.isNotBlank() },
                        tags?.optString("addr:suburb")?.takeIf { it.isNotBlank() },
                        tags?.optString("addr:city")?.takeIf { it.isNotBlank() },
                        tags?.optString("ele")?.takeIf { it.isNotBlank() }?.let { "Elev. ${it}m" }
                    )
                    val addressText = if (addrParts.isNotEmpty()) {
                        addrParts.joinToString(" · ")
                    } else {
                        val brand = tags?.optString("brand", "").orEmpty()
                        val tagType = tags?.optString("tourism", "").orEmpty()
                            .ifBlank { tags?.optString("natural", "").orEmpty() }
                            .ifBlank { tags?.optString("historic", "").orEmpty() }
                            .ifBlank { brand }
                        if (tagType.isNotBlank() && !displayName.contains(tagType, ignoreCase = true)) {
                            "${tagType.replace('_', ' ').replaceFirstChar { it.uppercase() }} · Nearby OpenStreetMap POI"
                        } else {
                            "Nearby OpenStreetMap Location"
                        }
                    }

                    val dist = haversineKm(lat, lon, pLat, pLon)
                    results.add(
                        PlaceSearchResult(
                            id = el.optLong("id").toString(),
                            name = displayName,
                            address = addressText,
                            category = query,
                            distanceKm = dist,
                            latitude = pLat,
                            longitude = pLon
                        )
                    )
                }
                results.sortedBy { it.distanceKm ?: Double.MAX_VALUE }
            }
        } catch (e: Exception) {
            Log.w(TAG, "[queryOverpassNearby] Failed: ${e.message}")
            emptyList()
        }
    }

    private fun parseNominatimResults(
        array: JSONArray,
        query: String,
        userLat: Double?,
        userLon: Double?
    ): List<PlaceSearchResult> {
        val results = mutableListOf<PlaceSearchResult>()
        for (index in 0 until array.length()) {
            val item = array.getJSONObject(index)
            val latitude = item.optString("lat").toDoubleOrNull() ?: continue
            val longitude = item.optString("lon").toDoubleOrNull() ?: continue
            if (!latitude.isFinite() || !longitude.isFinite()) continue
            val distance = if (userLat != null && userLon != null) {
                haversineKm(userLat, userLon, latitude, longitude)
            } else null
            val address = item.optString("display_name")
            results.add(
                PlaceSearchResult(
                    id = item.optString("place_id").ifBlank { UUID.randomUUID().toString() },
                    name = address.substringBefore(",").ifBlank { query },
                    address = address,
                    category = query,
                    distanceKm = distance,
                    latitude = latitude,
                    longitude = longitude
                )
            )
        }
        return results.sortedBy { it.distanceKm ?: Double.MAX_VALUE }
    }

    private fun failure(origin: String, destination: String, message: String) = RouteResult(
        origin = origin,
        destination = destination,
        distanceKm = 0.0,
        estimatedDurationMinutes = 0.0,
        isRealTimeRouting = false,
        points = emptyList(),
        steps = emptyList(),
        errorMessage = message
    )

    fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val earthRadiusKm = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2) * sin(dLon / 2)
        return earthRadiusKm * 2 * atan2(sqrt(a), sqrt(1 - a))
    }
}
