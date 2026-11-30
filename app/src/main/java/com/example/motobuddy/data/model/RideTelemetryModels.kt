package com.example.motobuddy.data.model

import org.json.JSONArray
import org.json.JSONObject

data class RideTrackPoint(
    val latitude: Double,
    val longitude: Double,
    val altitudeMeters: Double = 0.0,
    val speedKmH: Double = 0.0,
    val leanAngleDeg: Float = 0f,
    val timestampMs: Long = System.currentTimeMillis()
)

data class RideTelemetrySummary(
    val maxLeftLeanDeg: Float = 0f,
    val maxRightLeanDeg: Float = 0f,
    val elevationGainMeters: Int = 0,
    val minAltitudeMeters: Int = 0,
    val maxAltitudeMeters: Int = 0,
    val avgSpeedKmH: Int = 0,
    val maxSpeedKmH: Int = 0,
    val trackPoints: List<RideTrackPoint> = emptyList()
) {
    fun peakLeanDeg(): Float = maxOf(maxLeftLeanDeg, maxRightLeanDeg)

    fun toJsonString(): String {
        val root = JSONObject().apply {
            put("maxLeftLeanDeg", maxLeftLeanDeg.toDouble())
            put("maxRightLeanDeg", maxRightLeanDeg.toDouble())
            put("elevationGainMeters", elevationGainMeters)
            put("minAltitudeMeters", minAltitudeMeters)
            put("maxAltitudeMeters", maxAltitudeMeters)
            put("avgSpeedKmH", avgSpeedKmH)
            put("maxSpeedKmH", maxSpeedKmH)
            val arr = JSONArray()
            trackPoints.forEach { pt ->
                arr.put(
                    JSONObject().apply {
                        put("lat", pt.latitude)
                        put("lon", pt.longitude)
                        put("ele", pt.altitudeMeters)
                        put("spd", pt.speedKmH)
                        put("lean", pt.leanAngleDeg.toDouble())
                        put("ts", pt.timestampMs)
                    }
                )
            }
            put("points", arr)
        }
        return root.toString()
    }

    companion object {
        fun fromJsonString(raw: String?): RideTelemetrySummary? {
            if (raw.isNullOrBlank()) return null
            return try {
                val root = JSONObject(raw)
                val arr = root.optJSONArray("points") ?: JSONArray()
                val pts = ArrayList<RideTrackPoint>(arr.length())
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val lat = o.optDouble("lat", Double.NaN)
                    val lon = o.optDouble("lon", Double.NaN)
                    if (!lat.isFinite() || !lon.isFinite()) continue
                    pts.add(
                        RideTrackPoint(
                            latitude = lat,
                            longitude = lon,
                            altitudeMeters = o.optDouble("ele", 0.0),
                            speedKmH = o.optDouble("spd", 0.0),
                            leanAngleDeg = o.optDouble("lean", 0.0).toFloat(),
                            timestampMs = o.optLong("ts", 0L)
                        )
                    )
                }
                RideTelemetrySummary(
                    maxLeftLeanDeg = root.optDouble("maxLeftLeanDeg", 0.0).toFloat(),
                    maxRightLeanDeg = root.optDouble("maxRightLeanDeg", 0.0).toFloat(),
                    elevationGainMeters = root.optInt("elevationGainMeters", 0),
                    minAltitudeMeters = root.optInt("minAltitudeMeters", 0),
                    maxAltitudeMeters = root.optInt("maxAltitudeMeters", 0),
                    avgSpeedKmH = root.optInt("avgSpeedKmH", 0),
                    maxSpeedKmH = root.optInt("maxSpeedKmH", 0),
                    trackPoints = pts
                )
            } catch (_: Exception) {
                null
            }
        }
    }
}
