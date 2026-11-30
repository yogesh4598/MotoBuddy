package com.example.motobuddy

import com.example.motobuddy.data.mechanic.BikeSpecsCatalog
import com.example.motobuddy.data.mechanic.CvPixelSignals
import com.example.motobuddy.data.mechanic.MechanicKnowledgeEngine
import com.example.motobuddy.data.mechanic.SmartGarageIntelligence
import com.example.motobuddy.data.mechanic.WearInspectionEngine
import com.example.motobuddy.data.mechanic.WearTarget
import com.example.motobuddy.data.model.Motorcycle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BikeSpecsAndVisionTest {

    @Test
    fun bikeSpecsCatalog_resolvesExactAndAliasModels() {
        val him = BikeSpecsCatalog.findSpec("Royal Enfield", "Himalayan 411")
        assertTrue(him.engineOilGrade.contains("15W-50"))
        assertEquals(25, him.coldTyrePsiFront)
        assertEquals(32, him.coldTyrePsiRear)
        assertEquals(5000, him.oilIntervalKm)

        val honda = BikeSpecsCatalog.findSpec("Honda", "highness")
        assertEquals("H'ness CB350", honda.model)
        assertTrue(honda.engineOilGrade.contains("10W-30"))
        assertEquals(6000, honda.oilIntervalKm)

        val ktm = BikeSpecsCatalog.findSpec("KTM", "390 duke")
        assertEquals("Duke 390", ktm.model)
        assertEquals("1.7 L (2 oil screens + filter)", ktm.engineOilCapacity)
    }

    @Test
    fun smartGarageIntelligence_usesPerModelServiceIntervalsAndSpecHints() {
        val cb350 = Motorcycle(make = "Honda", model = "H'ness CB350", year = 2024, odometerKm = 1500)
        val forecasts = SmartGarageIntelligence.forecastComponentHealth(cb350, emptyList())
        val oil = forecasts.first { it.componentName.contains("Engine Oil") }
        // 6000 km interval at 1500 km odometer -> 4500 km remaining (75% health)
        assertEquals(4500, oil.remainingKm)
        assertEquals(75, oil.healthPercent)
        assertTrue(oil.specHint.contains("10W-30"))
    }

    @Test
    fun mechanicKnowledgeEngine_handlesSpecsQueriesAndSpecNotes() {
        val him = Motorcycle(make = "Royal Enfield", model = "Himalayan 411", year = 2023, odometerKm = 8200)
        val specReply = MechanicKnowledgeEngine.diagnoseOffline("what is the oil grade and torque specs?", him)
        assertFalse(specReply.isWarning)
        assertTrue(specReply.text.contains("15W-50"))
        assertTrue(specReply.text.contains("75 Nm"))

        val chainReply = MechanicKnowledgeEngine.diagnoseOffline("drive chain slapping swingarm", him)
        assertTrue(chainReply.text.contains("25–30 mm"))
        assertTrue(chainReply.text.contains("75 Nm"))
    }

    @Test
    fun wearInspectionEngine_boostsOcrAndFormatsNewPartTargets() {
        val neutralCv = CvPixelSignals(
            edgeDensity = 15.0,
            centerEdge = 15.0,
            shoulderEdge = 15.0,
            darkRatio = 0.25,
            rustRatio = 0.02,
            redAlertRatio = 0.0,
            amberAlertRatio = 0.02,
            whiteChalkRatio = 0.05,
            wetGlossRatio = 0.02
        )
        val absBoost = WearInspectionEngine.computeSignalBoost(WearTarget.DASHBOARD_LIGHT, "ABS_WARNING", neutralCv, "abs error")
        val normalBoost = WearInspectionEngine.computeSignalBoost(WearTarget.DASHBOARD_LIGHT, "NORMAL_DASH", neutralCv, "abs error")
        assertTrue(absBoost > normalBoost)

        val spec = BikeSpecsCatalog.findSpec("Royal Enfield", "Himalayan 411")
        val plugGuidance = WearInspectionEngine.buildConditionGuidance(
            target = WearTarget.SPARK_PLUG,
            conditionId = "OIL_FOULED",
            cv = neutralCv,
            ocrHint = "",
            spec = spec,
            motoModel = "Himalayan 411"
        )
        assertTrue(plugGuidance.second.contains("15W-50"))
        assertTrue(plugGuidance.third.contains("oil fouled"))
    }
}
