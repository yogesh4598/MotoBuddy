package com.example.motobuddy

import com.example.motobuddy.data.model.RideTrackPoint
import com.example.motobuddy.tracking.RideTrackEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RideTrackEngineTest {

    @Test
    fun buildSummary_computesLeanAnglesAndElevationGain() {
        val pts = listOf(
            RideTrackPoint(18.5204, 73.8567, altitudeMeters = 560.0, speedKmH = 30.0, leanAngleDeg = -8.2f, timestampMs = 1000L),
            RideTrackPoint(18.5220, 73.8580, altitudeMeters = 561.0, speedKmH = 48.0, leanAngleDeg = -21.4f, timestampMs = 6000L),
            RideTrackPoint(18.5240, 73.8600, altitudeMeters = 574.0, speedKmH = 62.0, leanAngleDeg = 24.7f, timestampMs = 11000L),
            RideTrackPoint(18.5260, 73.8620, altitudeMeters = 570.0, speedKmH = 44.0, leanAngleDeg = 12.1f, timestampMs = 16000L),
            RideTrackPoint(18.5280, 73.8640, altitudeMeters = 582.0, speedKmH = 55.0, leanAngleDeg = -5.0f, timestampMs = 21000L)
        )

        val summary = RideTrackEngine.buildSummary(pts, durationMins = 12.0, distanceKm = 9.0, fallbackMaxSpeedKmH = 40)

        assertEquals(21.4f, summary.maxLeftLeanDeg, 0.05f)
        assertEquals(24.7f, summary.maxRightLeanDeg, 0.05f)
        assertEquals(62, summary.maxSpeedKmH)
        assertEquals(45, summary.avgSpeedKmH)
        assertEquals(560, summary.minAltitudeMeters)
        assertEquals(582, summary.maxAltitudeMeters)
        // Expected stable gains: 560 -> 574 (+14), 574 -> 570 (reset), 570 -> 582 (+12) => +26m
        assertEquals(26, summary.elevationGainMeters)
    }

    @Test
    fun shouldRecordPoint_filtersTinyStationaryJitter() {
        val origin = RideTrackPoint(18.520400, 73.856700, timestampMs = 10_000L)
        // ~1m away and 1s later -> should be skipped
        assertFalse(RideTrackEngine.shouldRecordPoint(origin, 18.520408, 73.856705, 11_000L))
        // >= 5s later -> should record heartbeat point
        assertTrue(RideTrackEngine.shouldRecordPoint(origin, 18.520408, 73.856705, 16_000L))
        // > 12m moved quickly -> should record immediately
        assertTrue(RideTrackEngine.shouldRecordPoint(origin, 18.520650, 73.856700, 11_000L))
    }

    @Test
    fun buildGpxXml_generatesValidEscapedGpxTrack() {
        val pts = listOf(
            RideTrackPoint(18.5204, 73.8567, altitudeMeters = 562.5, speedKmH = 42.3, leanAngleDeg = -14.2f, timestampMs = 1700000000000L),
            RideTrackPoint(18.5214, 73.8577, altitudeMeters = 568.0, speedKmH = 51.0, leanAngleDeg = 18.6f, timestampMs = 1700000010000L)
        )
        val summary = RideTrackEngine.buildSummary(pts, durationMins = 1.0, distanceKm = 0.8, fallbackMaxSpeedKmH = 51)
        val xml = RideTrackEngine.buildGpxXml("Pune & Ghats <Loop>", "Himalayan 411", summary)

        assertTrue(xml.contains("<gpx version=\"1.1\""))
        assertTrue(xml.contains("Pune &amp; Ghats &lt;Loop&gt;"))
        assertTrue(xml.contains("lat=\"18.520400\" lon=\"73.856700\""))
        assertTrue(xml.contains("<ele>562.5</ele>"))
        assertTrue(xml.contains("<lean_deg>-14.2</lean_deg>"))
        assertTrue(xml.contains("</gpx>"))
    }

    @Test
    fun formatElapsedTime_formatsMinutesSecondsAndHours() {
        assertEquals("00:00", RideTrackEngine.formatElapsedTime(0L))
        assertEquals("00:45", RideTrackEngine.formatElapsedTime(45L))
        assertEquals("1:02:05", RideTrackEngine.formatElapsedTime(3725L))
    }

    @Test
    fun buildSummary_preservesRecordedLeanPeaksWhenPointsEmpty() {
        val summary = RideTrackEngine.buildSummary(
            points = emptyList(),
            durationMins = 0.5,
            distanceKm = 0.0,
            fallbackMaxSpeedKmH = 38,
            recordedPeakLeftLeanDeg = 27.3f,
            recordedPeakRightLeanDeg = 31.8f
        )

        assertEquals(27.3f, summary.maxLeftLeanDeg, 0.05f)
        assertEquals(31.8f, summary.maxRightLeanDeg, 0.05f)
        assertEquals(38, summary.maxSpeedKmH)
    }

    @Test
    fun buildExportFileName_sanitizesTitleAndAppliesExtension() {
        val name = RideTrackEngine.buildExportFileName("Chennai -> Pondy!!", "png")
        assertTrue(name.startsWith("chennai_pondy_"))
        assertTrue(name.endsWith(".png"))
    }
}
