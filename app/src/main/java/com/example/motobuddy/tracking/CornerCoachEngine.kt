package com.example.motobuddy.tracking

import com.example.motobuddy.mapping.OsmRouteProvider
import com.example.motobuddy.mapping.RoutePoint
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

enum class CurveSeverity(val label: String) {
    MODERATE("SHARP CURVE"),
    SHARP("TIGHT BEND"),
    HAIRPIN("HAIRPIN")
}

enum class CurveDirection(val label: String) {
    LEFT("LEFT"),
    RIGHT("RIGHT")
}

data class UpcomingCurveAlert(
    val id: String,
    val severity: CurveSeverity,
    val direction: CurveDirection,
    val distanceMeters: Int,
    val recommendedSpeedKmH: Int,
    val curveRadiusMeters: Int,
    val turnAngleDeg: Int,
    val apexLat: Double,
    val apexLon: Double,
    val isOverspeed: Boolean
)

/**
 * Computes road curvature along OSRM route geometry ahead of the rider to detect sharp bends
 * and blind hairpins, estimate safe corner entry speeds, and trigger visual + TTS warnings.
 */
object CornerCoachEngine {

    private const val MIN_LOOKAHEAD_M = 18.0
    private const val MAX_LOOKAHEAD_M = 400.0
    private const val CHORD_SPAN_M = 28.0
    private const val WIDE_SPAN_M = 55.0

    fun analyzeUpcomingCurve(
        riderLat: Double,
        riderLon: Double,
        currentSpeedKmH: Int,
        riderPolyIndex: Int,
        routePoints: List<RoutePoint>
    ): UpcomingCurveAlert? {
        if (routePoints.size < 4) return null
        val safeIdx = riderPolyIndex.coerceIn(0, routePoints.lastIndex - 1)

        // Cumulative distance along polyline starting from safeIdx
        val cumDistFromStart = DoubleArray(routePoints.size)
        for (i in 1 until routePoints.size) {
            val stepM = OsmRouteProvider.haversineKm(
                routePoints[i - 1].latitude,
                routePoints[i - 1].longitude,
                routePoints[i].latitude,
                routePoints[i].longitude
            ) * 1000.0
            cumDistFromStart[i] = cumDistFromStart[i - 1] + stepM
        }

        val riderOffsetM = cumDistFromStart[safeIdx]
        val distToStartVertexM = OsmRouteProvider.haversineKm(
            riderLat,
            riderLon,
            routePoints[safeIdx].latitude,
            routePoints[safeIdx].longitude
        ) * 1000.0

        var bestAlert: UpcomingCurveAlert? = null
        var bestPriorityScore = Double.NEGATIVE_INFINITY

        for (i in (safeIdx + 1) until (routePoints.size - 1)) {
            val distAheadM = (cumDistFromStart[i] - riderOffsetM) + distToStartVertexM
            if (distAheadM < MIN_LOOKAHEAD_M) continue
            if (distAheadM > MAX_LOOKAHEAD_M) break

            val prevIdx = findIndexAtOffset(cumDistFromStart, i, -CHORD_SPAN_M) ?: continue
            val nextIdx = findIndexAtOffset(cumDistFromStart, i, +CHORD_SPAN_M) ?: continue
            val prevAnchor = routePoints[prevIdx]
            val nextAnchor = routePoints[nextIdx]
            val apex = routePoints[i]

            val inBearing = bearingDeg(prevAnchor.latitude, prevAnchor.longitude, apex.latitude, apex.longitude)
            val outBearing = bearingDeg(apex.latitude, apex.longitude, nextAnchor.latitude, nextAnchor.longitude)
            val signedTurnDeg = normalizeSignedAngle(outBearing - inBearing)
            val absTurnDeg = abs(signedTurnDeg)

            // Walk consecutive segments across the wide window so 180-deg hairpins never wrap sign
            val wideStartIdx = findIndexAtOffset(cumDistFromStart, i, -WIDE_SPAN_M) ?: prevIdx
            val wideEndIdx = findIndexAtOffset(cumDistFromStart, i, +WIDE_SPAN_M) ?: nextIdx
            val cumulativeSweepDeg = cumulativeSignedTurnDeg(routePoints, wideStartIdx, wideEndIdx)
            val effectiveSweepDeg = maxOf(absTurnDeg, abs(cumulativeSweepDeg))

            if (effectiveSweepDeg < 40.0) continue

            val radiusM = mengerCurvatureRadiusMeters(prevAnchor, apex, nextAnchor)
            if (!radiusM.isFinite() || radiusM > 145.0) continue

            val signedForDirection = if (abs(cumulativeSweepDeg) >= absTurnDeg && abs(cumulativeSweepDeg) > 1.0) {
                cumulativeSweepDeg
            } else {
                signedTurnDeg
            }
            val direction = if (signedForDirection >= 0.0) {
                CurveDirection.RIGHT
            } else {
                CurveDirection.LEFT
            }

            val severity = when {
                effectiveSweepDeg >= 115.0 || (radiusM <= 34.0 && effectiveSweepDeg >= 78.0) -> CurveSeverity.HAIRPIN
                effectiveSweepDeg >= 68.0 || (radiusM <= 72.0 && effectiveSweepDeg >= 48.0) -> CurveSeverity.SHARP
                else -> CurveSeverity.MODERATE
            }

            // Conservative motorcycle corner entry speed physics: v = sqrt(mu * g * R), mu ~ 0.36
            val physicsKmH = 3.6 * sqrt(0.36 * 9.81 * radiusM.coerceAtLeast(10.0))
            val capKmH = when (severity) {
                CurveSeverity.HAIRPIN -> 35.0
                CurveSeverity.SHARP -> 55.0
                CurveSeverity.MODERATE -> 75.0
            }
            val rawRecKmH = physicsKmH.coerceIn(22.0, capKmH)
            val recommendedSpeedKmH = ((rawRecKmH / 5.0).roundToInt() * 5).coerceIn(20, 75)

            // Prioritize nearest severe/overspeed hazard
            val severityWeight = when (severity) {
                CurveSeverity.HAIRPIN -> 3.0
                CurveSeverity.SHARP -> 2.0
                CurveSeverity.MODERATE -> 1.0
            }
            val score = (severityWeight * 100.0) - distAheadM * 0.45
            if (score > bestPriorityScore) {
                bestPriorityScore = score
                val isOverspeed = currentSpeedKmH > (recommendedSpeedKmH + 5)
                val stableId = String.format(Locale.US, "%s_%.4f_%.4f", severity.name, apex.latitude, apex.longitude)
                bestAlert = UpcomingCurveAlert(
                    id = stableId,
                    severity = severity,
                    direction = direction,
                    distanceMeters = ((distAheadM / 10.0).roundToInt() * 10).coerceAtLeast(10),
                    recommendedSpeedKmH = recommendedSpeedKmH,
                    curveRadiusMeters = radiusM.roundToInt(),
                    turnAngleDeg = effectiveSweepDeg.roundToInt(),
                    apexLat = apex.latitude,
                    apexLon = apex.longitude,
                    isOverspeed = isOverspeed
                )
            }
        }

        return bestAlert
    }

    fun buildSpokenWarning(alert: UpcomingCurveAlert, useKm: Boolean = true): String {
        val dirText = alert.direction.label.lowercase(Locale.US)
        val kind = when (alert.severity) {
            CurveSeverity.HAIRPIN -> "Sharp hairpin $dirText"
            CurveSeverity.SHARP -> "Tight $dirText bend"
            CurveSeverity.MODERATE -> "Sharp curve $dirText"
        }
        val distStr = if (useKm) {
            "${alert.distanceMeters} meters"
        } else {
            val feet = ((alert.distanceMeters * 3.28084) / 50.0).roundToInt() * 50
            "${feet.coerceAtLeast(50)} feet"
        }
        val speedStr = if (useKm) {
            "${alert.recommendedSpeedKmH} kilometers per hour"
        } else {
            val mph = ((alert.recommendedSpeedKmH * 0.621371) / 5.0).roundToInt() * 5
            "${mph.coerceAtLeast(15)} miles per hour"
        }
        val urgentPrefix = if (alert.isOverspeed) "Slow down. " else ""
        return "${urgentPrefix}$kind in $distStr. Recommended speed $speedStr."
    }

    private fun findIndexAtOffset(
        cumDist: DoubleArray,
        centerIdx: Int,
        deltaMeters: Double
    ): Int? {
        val targetDist = cumDist[centerIdx] + deltaMeters
        if (deltaMeters < 0) {
            if (centerIdx == 0) return null
            var idx = centerIdx - 1
            while (idx > 0 && cumDist[idx] > targetDist) {
                idx--
            }
            return idx
        } else {
            if (centerIdx >= cumDist.lastIndex) return null
            var idx = centerIdx + 1
            while (idx < cumDist.lastIndex && cumDist[idx] < targetDist) {
                idx++
            }
            return idx
        }
    }

    private fun cumulativeSignedTurnDeg(
        points: List<RoutePoint>,
        startIdx: Int,
        endIdx: Int
    ): Double {
        if (endIdx - startIdx < 2) return 0.0
        var prevBearing: Double? = null
        var sum = 0.0
        for (k in startIdx until endIdx) {
            val a = points[k]
            val b = points[k + 1]
            val segDistM = OsmRouteProvider.haversineKm(a.latitude, a.longitude, b.latitude, b.longitude) * 1000.0
            if (segDistM < 1.5) continue
            val bearing = bearingDeg(a.latitude, a.longitude, b.latitude, b.longitude)
            prevBearing?.let { prev ->
                sum += normalizeSignedAngle(bearing - prev)
            }
            prevBearing = bearing
        }
        return sum
    }

    /**
     * Local tangent-plane Menger circumcircle radius for triangle (A, B, C).
     */
    private fun mengerCurvatureRadiusMeters(a: RoutePoint, b: RoutePoint, c: RoutePoint): Double {
        val latRad = Math.toRadians(b.latitude)
        val mPerDegLat = 111_132.0
        val mPerDegLon = 111_320.0 * cos(latRad).coerceAtLeast(0.1)

        val ax = (a.longitude - b.longitude) * mPerDegLon
        val ay = (a.latitude - b.latitude) * mPerDegLat
        val cx = (c.longitude - b.longitude) * mPerDegLon
        val cy = (c.latitude - b.latitude) * mPerDegLat

        val lenAB = sqrt(ax * ax + ay * ay)
        val lenBC = sqrt(cx * cx + cy * cy)
        val dx = cx - ax
        val dy = cy - ay
        val lenAC = sqrt(dx * dx + dy * dy)

        val cross = abs(ax * cy - ay * cx)
        if (cross < 1e-3 || lenAB < 5.0 || lenBC < 5.0 || lenAC < 5.0) {
            return Double.POSITIVE_INFINITY
        }
        return (lenAB * lenBC * lenAC) / (2.0 * cross)
    }

    private fun bearingDeg(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val phi1 = Math.toRadians(lat1)
        val phi2 = Math.toRadians(lat2)
        val dLon = Math.toRadians(lon2 - lon1)
        val y = sin(dLon) * cos(phi2)
        val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(dLon)
        return (Math.toDegrees(atan2(y, x)) + 360.0) % 360.0
    }

    private fun normalizeSignedAngle(angleDeg: Double): Double {
        var a = angleDeg % 360.0
        if (a > 180.0) a -= 360.0
        if (a <= -180.0) a += 360.0
        return a
    }
}
