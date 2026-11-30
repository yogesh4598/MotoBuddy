package com.example.motobuddy.data.mechanic

import com.example.motobuddy.data.model.FuelEntry
import com.example.motobuddy.data.model.MaintenanceRecord
import com.example.motobuddy.data.model.Motorcycle
import java.util.Locale
import kotlin.math.roundToInt

data class ComponentHealthForecast(
    val componentName: String,
    val healthPercent: Int,
    val remainingKm: Int,
    val estimatedDaysLeft: Int,
    val statusLabel: String,
    val isWarning: Boolean,
    val specHint: String = ""
)

data class FuelAnomalyReport(
    val hasAnomaly: Boolean,
    val baselineKmPerL: Double,
    val latestKmPerL: Double,
    val dropPercent: Int,
    val summary: String,
    val suggestedSymptomPrompt: String
)

/**
 * Predictive Garage AI Engine (Section 3):
 * 1) Forecasts component lifespan (Engine Oil, Drive Chain, Brake Pads, Air Filter, Tyres)
 *    using odometer, service log history, and per-model factory intervals from [BikeSpecsCatalog].
 * 2) Detects abnormal fuel economy drops across refuel logs and links mechanical causes + model PSI/chain specs.
 */
object SmartGarageIntelligence {

    private const val ESTIMATED_DAILY_KM = 25

    fun forecastComponentHealth(
        motorcycle: Motorcycle,
        records: List<MaintenanceRecord>
    ): List<ComponentHealthForecast> {
        val currentOdo = motorcycle.odometerKm.coerceAtLeast(0)
        val spec = BikeSpecsCatalog.findSpec(motorcycle.make, motorcycle.model)

        fun buildForecast(
            name: String,
            intervalKm: Int,
            keywords: List<String>,
            specHint: String
        ): ComponentHealthForecast {
            val lastServiceOdo = records
                .filter { rec ->
                    val hay = "${rec.category} ${rec.title} ${rec.notes}".lowercase(Locale.US)
                    keywords.any { hay.contains(it) }
                }
                .maxOfOrNull { it.odometerKm }
                ?: (currentOdo - (currentOdo % intervalKm)).coerceAtLeast(0)

            val kmUsed = (currentOdo - lastServiceOdo).coerceAtLeast(0)
            val remaining = (intervalKm - kmUsed).coerceAtLeast(0)
            val health = (((intervalKm - kmUsed).toDouble() / intervalKm.toDouble()) * 100.0)
                .roundToInt()
                .coerceIn(0, 100)
            val daysLeft = (remaining / ESTIMATED_DAILY_KM).coerceAtLeast(if (remaining == 0) 0 else 1)

            val (status, warn) = when {
                health <= 15 -> "Due Immediately" to true
                health <= 30 -> "Service Soon" to true
                health <= 60 -> "Moderate Wear" to false
                else -> "Optimal" to false
            }
            return ComponentHealthForecast(
                componentName = name,
                healthPercent = health,
                remainingKm = remaining,
                estimatedDaysLeft = daysLeft,
                statusLabel = status,
                isWarning = warn,
                specHint = specHint
            )
        }

        return listOf(
            buildForecast(
                name = "Engine Oil & Filter",
                intervalKm = spec.oilIntervalKm,
                keywords = listOf("oil", "engine", "filter", "motul", "15w50", "10w40", "10w50", "10w30"),
                specHint = "${spec.engineOilGrade} · ${spec.engineOilCapacity}"
            ),
            buildForecast(
                name = "Drive Chain & Sprocket",
                intervalKm = spec.chainIntervalKm,
                keywords = listOf("chain", "lube", "sprocket"),
                specHint = "Slack ${spec.chainSlackMm} · Axle ${spec.torqueSpecs.firstOrNull()?.torqueNm ?: "check manual"}"
            ),
            buildForecast(
                name = "Brake Pads & Fluid",
                intervalKm = spec.brakeIntervalKm,
                keywords = listOf("brake", "pad", "caliper", "dot 4", "dot4", "rotor"),
                specHint = "${spec.brakeFluidType} · Min pad > 1.5 mm"
            ),
            buildForecast(
                name = "Air Filter & Spark Plug",
                intervalKm = spec.airFilterSparkIntervalKm,
                keywords = listOf("air filter", "spark", "intake", "plug"),
                specHint = spec.sparkPlugSpec
            ),
            buildForecast(
                name = "Tyres & Tread Life",
                intervalKm = spec.tyreIntervalKm,
                keywords = listOf("tyre", "tire", "tread", "wheel"),
                specHint = "Cold PSI: ${spec.coldTyrePsiFront}F / ${spec.coldTyrePsiRear}R"
            )
        )
    }

    fun analyzeFuelEconomy(
        fuelLogs: List<FuelEntry>,
        motorcycle: Motorcycle
    ): FuelAnomalyReport {
        val validLogs = fuelLogs
            .filter { it.liters > 0.2 && it.odometerKm > 0 }
            .sortedBy { it.odometerKm }

        if (validLogs.size < 2) {
            return FuelAnomalyReport(
                hasAnomaly = false,
                baselineKmPerL = 0.0,
                latestKmPerL = 0.0,
                dropPercent = 0,
                summary = "Log at least 3 full-tank refuels across increasing odometer readings for AI mileage anomaly detection.",
                suggestedSymptomPrompt = ""
            )
        }

        val segmentMileages = mutableListOf<Double>()
        for (i in 1 until validLogs.size) {
            val deltaKm = (validLogs[i].odometerKm - validLogs[i - 1].odometerKm).toDouble()
            val liters = validLogs[i].liters
            if (deltaKm in 15.0..1500.0 && liters > 0.2) {
                segmentMileages.add(deltaKm / liters)
            }
        }

        if (segmentMileages.size < 2) {
            val single = segmentMileages.firstOrNull() ?: 0.0
            return FuelAnomalyReport(
                hasAnomaly = false,
                baselineKmPerL = single,
                latestKmPerL = single,
                dropPercent = 0,
                summary = if (single > 0.0) {
                    String.format(Locale.US, "Current baseline is %.1f km/L. Add one more refuel log to detect efficiency trends.", single)
                } else {
                    "Add odometer-spaced refuel logs so AI can compare consecutive tank efficiency."
                },
                suggestedSymptomPrompt = ""
            )
        }

        val latest = segmentMileages.last()
        val baseline = segmentMileages.dropLast(1).average()
        if (baseline <= 0.0) {
            return FuelAnomalyReport(false, 0.0, latest, 0, "Monitoring refuel baseline.", "")
        }

        val dropRatio = (baseline - latest) / baseline
        val dropPct = (dropRatio * 100.0).roundToInt()

        return if (dropPct >= 15) {
            val latestStr = String.format(Locale.US, "%.1f", latest)
            val baseStr = String.format(Locale.US, "%.1f", baseline)
            val spec = BikeSpecsCatalog.findSpec(motorcycle.make, motorcycle.model)
            FuelAnomalyReport(
                hasAnomaly = true,
                baselineKmPerL = baseline,
                latestKmPerL = latest,
                dropPercent = dropPct,
                summary = "Mileage dropped $dropPct% ($latestStr vs $baseStr km/L baseline). Check cold PSI (${spec.coldTyrePsiFront}F/${spec.coldTyrePsiRear}R PSI), chain slack (${spec.chainSlackMm}), air filter, or dragging brake pads.",
                suggestedSymptomPrompt = "mileage dropped suddenly from $baseStr to $latestStr km/L and bike feels choked"
            )
        } else {
            val latestStr = String.format(Locale.US, "%.1f", latest)
            val baseStr = String.format(Locale.US, "%.1f", baseline)
            FuelAnomalyReport(
                hasAnomaly = false,
                baselineKmPerL = baseline,
                latestKmPerL = latest,
                dropPercent = dropPct.coerceAtLeast(0),
                summary = "Fuel efficiency is consistent at $latestStr km/L (baseline $baseStr km/L). Combustion & drivetrain drag look normal.",
                suggestedSymptomPrompt = ""
            )
        }
    }
}
