package com.example.motobuddy.mapping

data class RoutePoint(
    val latitude: Double,
    val longitude: Double,
    val label: String
)

data class RouteStep(
    val instruction: String,
    val distanceMeters: Double,
    val maneuverType: String,
    val maneuverModifier: String = "",
    val latitude: Double,
    val longitude: Double
)

data class RouteResult(
    val origin: String,
    val destination: String,
    val distanceKm: Double,
    val estimatedDurationMinutes: Double,
    val isRealTimeRouting: Boolean,
    val points: List<RoutePoint> = emptyList(),
    val steps: List<RouteStep> = emptyList(),
    val errorMessage: String? = null
)

/** Replaceable routing provider (OSRM, GraphHopper, or another routing service). */
interface RouteProvider {
    suspend fun calculateRoute(origin: String, destination: String): RouteResult
}
