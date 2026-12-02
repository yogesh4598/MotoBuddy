package com.example.motobuddy

import com.example.motobuddy.data.mechanic.BikeSpecsCatalog
import com.example.motobuddy.data.mechanic.CvPixelSignals
import com.example.motobuddy.data.mechanic.MechanicKnowledgeEngine
import com.example.motobuddy.data.mechanic.ServiceBillOcrParser
import com.example.motobuddy.data.mechanic.SmartGarageIntelligence
import com.example.motobuddy.data.mechanic.WearInspectionEngine
import com.example.motobuddy.data.mechanic.WearTarget
import com.example.motobuddy.data.model.MaintenanceRecord
import com.example.motobuddy.data.model.Motorcycle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
    fun smartGarageIntelligence_requiresRealServiceBillsAndSupportsPreviousAndUpcoming() {
        val cb350 = Motorcycle(make = "Honda", model = "H'ness CB350", year = 2024, odometerKm = 2500)

        // 1. No service bills -> never fabricate percentages or remaining km from odometer modulo
        val noBillForecasts = SmartGarageIntelligence.forecastComponentHealth(cb350, emptyList())
        assertTrue(noBillForecasts.all { !it.hasBillBasis && it.healthPercent == null && it.remainingKm == null && !it.isWarning })
        val noBillOil = noBillForecasts.first { it.componentName.contains("Engine Oil") }
        assertEquals("No Bill Yet", noBillOil.statusLabel)
        assertTrue(noBillOil.specHint.contains("10W-30"))

        // 2. Previous completed service bill at 1000 km -> remaining = 6000 - (2500 - 1000) = 4500 km (75%)
        val prevOilBill = MaintenanceRecord(
            title = "1st Service - Engine Oil",
            category = "Engine Oil",
            date = "10 Nov 2026",
            odometerKm = 1000,
            isCompleted = true
        )
        // 3. Upcoming scheduled service bill due at 3000 km -> remaining = 3000 - 2500 = 500 km
        val upcomingChainSlip = MaintenanceRecord(
            title = "Next Chain Service Due",
            category = "Drive Chain",
            date = "Scheduled",
            odometerKm = 3000,
            isCompleted = false
        )
        val billedForecasts = SmartGarageIntelligence.forecastComponentHealth(cb350, listOf(prevOilBill, upcomingChainSlip))
        val oil = billedForecasts.first { it.componentName.contains("Engine Oil") }
        assertTrue(oil.hasBillBasis)
        assertEquals(4500, oil.remainingKm)
        assertEquals(75, oil.healthPercent)

        val chain = billedForecasts.first { it.componentName.contains("Drive Chain") }
        assertTrue(chain.hasBillBasis)
        assertEquals(500, chain.remainingKm)
        assertTrue(chain.basisDescription.contains("3000"))

        val brakes = billedForecasts.first { it.componentName.contains("Brake") }
        assertFalse(brakes.hasBillBasis)
        assertNull(brakes.healthPercent)
    }

    @Test
    fun serviceBillOcrParser_extractsMultiCategoryAndUpcomingDueOdometer() {
        val completedBill = ServiceBillOcrParser.parseReceiptTextLocally(
            rawText = """
                ROYAL ENFIELD AUTHORIZED SERVICE
                Odo: 5200 km
                Motul 10W-50 Engine Oil + Oil Filter
                Drive Chain Sprocket Kit Clean & Lube
                Front Brake Pad Set
                Total Paid Rs. 3,450
            """.trimIndent(),
            currentOdometer = 5500
        )
        assertFalse(completedBill.isUpcomingService)
        assertEquals(5200, completedBill.odometerKm)
        assertTrue(completedBill.matchedCategories.contains("Engine Oil"))
        assertTrue(completedBill.matchedCategories.contains("Chain Lube"))
        assertTrue(completedBill.matchedCategories.contains("Brakes"))

        val upcomingSlip = ServiceBillOcrParser.parseReceiptTextLocally(
            rawText = """
                UPCOMING SERVICE REMINDER
                Next Service Due at 10500 km
                Scheduled: Engine Oil & Air Filter Change
                Est Rs 1850
            """.trimIndent(),
            currentOdometer = 8200
        )
        assertTrue(upcomingSlip.isUpcomingService)
        assertEquals(10500, upcomingSlip.nextDueOdometerKm)
        assertEquals(10500, upcomingSlip.odometerKm)
        assertTrue(upcomingSlip.matchedCategories.contains("Engine Oil"))
        assertTrue(upcomingSlip.matchedCategories.contains("Air Filter"))
    }

    @Test
    fun motorcycleAndEconomyCatalog_haveCleanDefaultsAndPerBikeEconomy() {
        val freshBike = Motorcycle()
        assertEquals(0, freshBike.odometerKm)
        assertEquals("", freshBike.make)
        assertEquals("", freshBike.model)
        assertEquals("Tap + to Select Motorcycle", freshBike.displayTitle())

        val gt650 = BikeSpecsCatalog.findEconomy("Royal Enfield", "Continental GT 650")
        assertEquals(25.0, gt650.first, 0.1)
        assertEquals(12.5, gt650.second, 0.1)

        val cb = BikeSpecsCatalog.findEconomy("Honda", "H'ness CB350")
        assertEquals(35.0, cb.first, 0.1)
        assertEquals(15.0, cb.second, 0.1)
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
