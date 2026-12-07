package com.example.motobuddy

import com.example.motobuddy.data.mechanic.AcousticAnalysisResult
import com.example.motobuddy.data.mechanic.BikePhotoRecognizer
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
        assertEquals(60, BikeSpecsCatalog.specs.size)

        val him = BikeSpecsCatalog.findSpec("Royal Enfield", "Himalayan 411")
        assertTrue(him.engineOilGrade.contains("15W-50"))
        assertEquals(25, him.coldTyrePsiFront)
        assertEquals(32, him.coldTyrePsiRear)
        assertEquals(5000, him.oilIntervalKm)

        val honda = BikeSpecsCatalog.findSpec("Honda", "highness")
        assertEquals("H'ness CB350", honda.model)
        assertTrue(honda.engineOilGrade.contains("10W-30"))
        assertEquals(6000, honda.oilIntervalKm)

        val cb350rs = BikeSpecsCatalog.findSpec("Honda", "cb350rs")
        assertEquals("CB350RS", cb350rs.model)

        val jupiter = BikeSpecsCatalog.findSpec("TVS", "jupiter")
        assertEquals("Jupiter 125", jupiter.model)
        assertEquals("Ntorq 125", BikeSpecsCatalog.findSpec("TVS", "ntorq").model)

        val scrambler = BikeSpecsCatalog.findSpec("Triumph", "scrambler 400")
        assertEquals("Scrambler 400 X", scrambler.model)
        assertEquals("Yezdi", BikeSpecsCatalog.findSpec("Yezdi", "yezdi").make)

        val guer = BikeSpecsCatalog.findSpec("Royal Enfield", "Guerrilla 450")
        assertTrue(guer.engineOilGrade.contains("10W-40"))
        assertEquals(32, guer.coldTyrePsiRear)

        val ducati = BikeSpecsCatalog.findSpec("Ducati", "Monster")
        assertTrue(ducati.engineOilGrade.contains("15W-50"))
        assertEquals(19.0, BikeSpecsCatalog.findEconomy("Ducati", "Monster").first, 0.01)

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

    @Test
    fun bikeSpecsCatalog_resolvesCommonIndianCommutersAndScooters() {
        val splendor = BikeSpecsCatalog.findSpec("Hero", "Splendor Plus")
        assertEquals("Splendor Plus", splendor.model)
        assertEquals(3000, splendor.oilIntervalKm)

        val shine = BikeSpecsCatalog.findSpec("Honda", "sp 125")
        assertEquals("Shine 125", shine.model)
        assertTrue(shine.engineOilCapacity.contains("0.8 L"))

        val activa = BikeSpecsCatalog.findSpec("Honda", "Activa 6G")
        assertEquals("Activa 6G", activa.model)
        assertTrue(activa.engineOilGrade.contains("JASO MB"))

        val pulsar = BikeSpecsCatalog.findSpec("Bajaj", "Pulsar 150")
        assertEquals("Pulsar 150", pulsar.model)
        assertEquals(5000, pulsar.oilIntervalKm)

        val raider = BikeSpecsCatalog.findSpec("TVS", "Raider 125")
        assertEquals("Raider 125", raider.model)

        val aprilia = BikeSpecsCatalog.findSpec("Aprilia", "RS 457")
        assertEquals("RS 457", aprilia.model)
        assertTrue(aprilia.engineOilGrade.contains("10W-50"))
    }

    @Test
    fun serviceBillOcrParser_parsesNextServiceDueFormatsAndIgnoresAmountDue() {
        val nextDueBill = ServiceBillOcrParser.parseReceiptTextLocally(
            rawText = """
                HONDA SERVICE TAX INVOICE
                Odo: 14500 km
                Engine Oil 10W-30 + Oil Filter
                Grand Total Rs. 1,450
                Next Service Due 18500 km
            """.trimIndent(),
            currentOdometer = 14500
        )
        assertEquals(14500, nextDueBill.odometerKm)
        assertEquals(18500, nextDueBill.nextDueOdometerKm)
        assertFalse(nextDueBill.isUpcomingService)

        val amountDueOnly = ServiceBillOcrParser.parseReceiptTextLocally(
            rawText = "BAJAJ SERVICE CASH MEMO Odo: 9000 km Chain Lube Amount Due Rs. 1500",
            currentOdometer = 9000
        )
        assertNull(amountDueOnly.nextDueOdometerKm)
    }

    @Test
    fun smartGarageIntelligence_newerCompletedBillSupersedesOlderUpcomingReminder() {
        val splendor = Motorcycle(make = "Hero", model = "Splendor Plus", year = 2023, odometerKm = 15600)
        val oldReminder = MaintenanceRecord(
            title = "Upcoming Oil Service",
            category = "Engine Oil",
            date = "Scheduled",
            odometerKm = 15000,
            isCompleted = false
        )
        val freshCompletedBill = MaintenanceRecord(
            title = "Completed Engine Oil Change",
            category = "Engine Oil",
            date = "Today",
            odometerKm = 15300,
            isCompleted = true
        )
        val forecasts = SmartGarageIntelligence.forecastComponentHealth(
            splendor,
            listOf(oldReminder, freshCompletedBill)
        )
        val oil = forecasts.first { it.componentName.contains("Engine Oil") }
        assertTrue(oil.hasBillBasis)
        // Splendor interval 3000 km - (15600 - 15300) = 2700 km remaining (90%)
        assertEquals(2700, oil.remainingKm)
        assertEquals(90, oil.healthPercent)
    }

    @Test
    fun bikePhotoRecognizer_andAcousticPromptHelpersWorkForAllModels() {
        val activaMatch = BikePhotoRecognizer.matchCatalogByOcrOrFilename("HONDA ACTIVA 6G", "IMG_001.jpg")
        assertEquals("Honda", activaMatch?.first)
        assertEquals("Activa 6G", activaMatch?.second)

        val rsMatch = BikePhotoRecognizer.matchCatalogByOcrOrFilename("", "aprilia_rs457_track.jpg")
        assertEquals("Aprilia", rsMatch?.first)
        assertEquals("RS 457", rsMatch?.second)

        val jupMatch = BikePhotoRecognizer.matchCatalogByOcrOrFilename("", "tvs_jupiter_125.jpg")
        assertEquals("TVS", jupMatch?.first)
        assertEquals("Jupiter 125", jupMatch?.second)

        val guerMatch = BikePhotoRecognizer.matchCatalogByOcrOrFilename("Guerrilla 450", "")
        assertEquals("Royal Enfield", guerMatch?.first)
        assertEquals("Guerrilla 450", guerMatch?.second)

        val ducatiMatch = BikePhotoRecognizer.matchCatalogByOcrOrFilename("", "ducati_monster_937.png")
        assertEquals("Ducati", ducatiMatch?.first)
        assertEquals("Monster", ducatiMatch?.second)

        val acoustic = AcousticAnalysisResult(
            condition = "VALVE_TAPPET_TICK",
            displayName = "Valve Tappet Ticking",
            severity = "CAUTION",
            confidence = 0.85f,
            peakFreqHz = 3420.0,
            spectralCentroidHz = 2100.0,
            impulseScore = 4.2,
            summary = "Ticking detected",
            recommendedChecks = emptyList(),
            source = "on_device_dsp"
        )
        assertTrue(acoustic.toMechanicPrompt().contains("3420 Hz"))
    }

    @Test
    fun strictAiGates_rejectPoorImagesAndExcludeKmFromInvoiceTotals() {
        val blankCv = CvPixelSignals(
            edgeDensity = 0.8,
            centerEdge = 0.8,
            shoulderEdge = 0.8,
            darkRatio = 0.99,
            rustRatio = 0.0,
            redAlertRatio = 0.0,
            amberAlertRatio = 0.0,
            whiteChalkRatio = 0.0,
            wetGlossRatio = 0.0,
            lumaMean = 8.0,
            lumaStdDev = 2.5
        )
        assertTrue(WearInspectionEngine.isPoorQualityImage(640, 480, blankCv))

        val sharpCv = blankCv.copy(edgeDensity = 16.0, lumaMean = 120.0, lumaStdDev = 42.0)
        assertFalse(WearInspectionEngine.isPoorQualityImage(640, 480, sharpCv))

        val kmBill = ServiceBillOcrParser.parseReceiptTextLocally(
            rawText = "Odo 12500 km\nTotal km: 12500 km\nEngine Oil 10W40\nTotal Payable Rs 1350",
            currentOdometer = 12500
        )
        assertTrue(kmBill.hasExtractableSignals)
        assertEquals("₹1350", kmBill.totalCost)

        val nonInvoice = ServiceBillOcrParser.parseReceiptTextLocally("hello world", 12500)
        assertFalse(nonInvoice.hasExtractableSignals)

        val him = Motorcycle(make = "Royal Enfield", model = "Himalayan 411", year = 2023, odometerKm = 8200)
        val gibberishReply = MechanicKnowledgeEngine.diagnoseOffline("xzqv kkk", him)
        assertFalse(gibberishReply.isWarning)
        assertTrue(gibberishReply.text.contains("could not interpret"))
    }
}
