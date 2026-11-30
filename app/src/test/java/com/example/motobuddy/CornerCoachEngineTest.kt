package com.example.motobuddy

import com.example.motobuddy.mapping.RoutePoint
import com.example.motobuddy.tracking.CornerCoachEngine
import com.example.motobuddy.tracking.CurveDirection
import com.example.motobuddy.tracking.CurveSeverity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class CornerCoachEngineTest {

    private fun offsetPoint(lat0: Double, lon0: Double, northM: Double, eastM: Double): RoutePoint {
        val dLat = northM / 111_132.0
        val dLon = eastM / (111_320.0 * cos(Math.toRadians(lat0)))
        return RoutePoint(lat0 + dLat, lon0 + dLon, "")
    }

    @Test
    fun analyzeUpcomingCurve_ignoresStraightHighway() {
        val lat0 = 18.5204
        val lon0 = 73.8567
        val points = (0..15).map { i ->
            offsetPoint(lat0, lon0, northM = i * 35.0, eastM = 0.0)
        }
        val alert = CornerCoachEngine.analyzeUpcomingCurve(
            riderLat = points[0].latitude,
            riderLon = points[0].longitude,
            currentSpeedKmH = 85,
            riderPolyIndex = 0,
            routePoints = points
        )
        assertNull(alert)
    }

    @Test
    fun analyzeUpcomingCurve_detectsRightHairpinAndOverspeed() {
        val lat0 = 18.5204
        val lon0 = 73.8567
        val pts = mutableListOf<RoutePoint>()
        // Straight north approach (~180m)
        for (k in 0..6) {
            pts.add(offsetPoint(lat0, lon0, northM = k * 30.0, eastM = 0.0))
        }
        // Tight right-hand 180-deg hairpin radius ~18m
        val r = 18.0
        val centerN = 180.0
        val centerE = r
        for (deg in 150 downTo 0 step 30) {
            val rad = Math.toRadians(deg.toDouble())
            // Start from angle 180 (east = centerE + r * cos(180) = 0, north = 180) swinging clockwise north->east->south
            val n = centerN + r * sin(rad)
            val e = centerE + r * cos(rad)
            pts.add(offsetPoint(lat0, lon0, northM = n, eastM = e))
        }
        // Exit going south
        for (k in 1..4) {
            pts.add(offsetPoint(lat0, lon0, northM = centerN - k * 30.0, eastM = 2 * r))
        }

        val alert = CornerCoachEngine.analyzeUpcomingCurve(
            riderLat = pts[0].latitude,
            riderLon = pts[0].longitude,
            currentSpeedKmH = 62,
            riderPolyIndex = 0,
            routePoints = pts
        )

        assertNotNull(alert)
        assertEquals(CurveSeverity.HAIRPIN, alert!!.severity)
        assertEquals(CurveDirection.RIGHT, alert.direction)
        assertTrue(alert.distanceMeters in 130..250)
        assertTrue(alert.recommendedSpeedKmH <= 35)
        assertTrue(alert.isOverspeed)

        val spoken = CornerCoachEngine.buildSpokenWarning(alert, useKm = true)
        assertTrue(spoken.contains("Slow down."))
        assertTrue(spoken.contains("hairpin right"))
    }

    @Test
    fun analyzeUpcomingCurve_detectsLeftBendAndSafeSpeed() {
        val lat0 = 18.5204
        val lon0 = 73.8567
        val pts = mutableListOf<RoutePoint>()
        // North approach (~140m)
        for (k in 0..4) {
            pts.add(offsetPoint(lat0, lon0, northM = k * 35.0, eastM = 0.0))
        }
        // Sharp left bend (~90 deg toward west)
        for (k in 1..5) {
            pts.add(offsetPoint(lat0, lon0, northM = 140.0 + 15.0 * kotlin.math.min(k, 1), eastM = -k * 30.0))
        }

        val alert = CornerCoachEngine.analyzeUpcomingCurve(
            riderLat = pts[0].latitude,
            riderLon = pts[0].longitude,
            currentSpeedKmH = 25,
            riderPolyIndex = 0,
            routePoints = pts
        )

        assertNotNull(alert)
        assertEquals(CurveDirection.LEFT, alert!!.direction)
        assertFalse(alert.isOverspeed)
    }
}
