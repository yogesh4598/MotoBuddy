package com.example.motobuddy.data.mechanic

import com.example.motobuddy.data.model.MaintenanceRecord
import com.example.motobuddy.data.model.Motorcycle
import com.example.motobuddy.ui.viewmodel.ChatMessage

/**
 * Structured on-device motorcycle mechanical diagnostic & knowledge engine covering 16 fault domains.
 * Used as a rich, bike-aware fallback when the Python FastAPI backend is unreachable (e.g., riding offline).
 */
object MechanicKnowledgeEngine {

    private data class FaultEntry(
        val id: String,
        val displayName: String,
        val rideStatus: String,
        val isWarning: Boolean,
        val summary: String,
        val probableCauses: List<String>,
        val inspectionSteps: List<String>,
        val preventiveTip: String,
        val weightedKeywords: Map<String, Int>
    )

    private val knowledgeBase = listOf(
        FaultEntry(
            id = "BATTERY_DEAD",
            displayName = "Dead 12V Battery / Open Starting Circuit",
            rideStatus = "BIKE IMMOBILIZED — CHECK ELECTRICALS",
            isWarning = false,
            summary = "The starter relay is receiving insufficient or zero current to spin the starter motor, or the primary power circuit is interrupted.",
            probableCauses = listOf(
                "Deeply discharged or sulfated 12V battery (< 11.5V resting)",
                "Loose, corroded, or oxidized battery terminal clamps",
                "Faulty starter solenoid relay, blown main fuse (20A/30A), or stuck kill/side-stand switch"
            ),
            inspectionSteps = listOf(
                "Measure resting battery voltage: healthy is 12.6V–12.8V; below 11.8V requires charging or replacement.",
                "Confirm engine kill switch is RUN, gear is Neutral, and side-stand switch is fully up.",
                "Inspect and tighten 10mm battery terminal clamps and remove any white/green corrosion.",
                "Check the main 20A/30A fuse near the starter relay under the seat/side cover."
            ),
            preventiveTip = "If parked for >10 days, disconnect the negative terminal or use a smart trickle charger.",
            weightedKeywords = mapOf(
                "rapid click" to 5, "relay click" to 5, "solenoid" to 5, "dash resets" to 5,
                "meter console" to 4, "no lights" to 4, "completely dead" to 5, "dead battery" to 5,
                "no fuel pump" to 4, "kills the dash" to 5, "zero voltage" to 5, "no current" to 4,
                "horn doesn't work" to 4, "self start" to 3, "won't start" to 2, "click" to 2
            )
        ),
        FaultEntry(
            id = "BATTERY_WEAK",
            displayName = "Weak Battery / High Cranking Voltage Drop",
            rideStatus = "START WITH CAUTION — INSPECT SOON",
            isWarning = false,
            summary = "The battery activates the relay, but lacks Cold Cranking Amps (CCA) to spin the engine quickly past compression.",
            probableCauses = listOf(
                "Aging 12V battery losing capacity (2.5–4 year typical lifespan)",
                "Short urban trips or auxiliary loads draining state of charge",
                "Worn starter motor brushes or thick cold engine oil"
            ),
            inspectionSteps = listOf(
                "Watch voltage during cranking: dropping below 9.6V indicates failing cells.",
                "Slow-charge the battery overnight (0.8A–1.5A) and re-test cold start.",
                "Verify charging voltage at 3,000 RPM reads 13.8V–14.5V."
            ),
            preventiveTip = "Avoid running auxiliary fog lamps or phone chargers with the engine off.",
            weightedKeywords = mapOf(
                "cranks slowly" to 5, "slow crank" to 5, "sluggish" to 5, "weak crank" to 5,
                "dims heavily" to 4, "barely spins" to 5, "tired starter" to 4, "weak battery" to 5,
                "hard to start" to 3, "cold morning" to 3, "lazy crank" to 4
            )
        ),
        FaultEntry(
            id = "BRAKES_FLUID_LOW",
            displayName = "Low Brake Fluid / Air in Hydraulic Lines",
            rideStatus = "DO NOT RIDE — IMMEDIATE BRAKE INSPECTION",
            isWarning = true,
            summary = "Spongy lever feel or excessive pedal travel indicates trapped air bubbles, moisture contamination, or a hydraulic fluid leak.",
            probableCauses = listOf(
                "Brake fluid below MIN mark due to worn pads or line leak",
                "Air trapped in master cylinder, caliper, or ABS modulator",
                "Weeping master cylinder seal or loose banjo bolt washer"
            ),
            inspectionSteps = listOf(
                "Check front & rear brake fluid reservoirs — top up only with sealed DOT 4 (or specified DOT) fluid.",
                "Inspect brake hoses, banjo bolts, and calipers for wet fluid leaks.",
                "Bleed hydraulic lines until lever feel is firm well before the handlebar."
            ),
            preventiveTip = "Flush brake fluid every 12,000 km or 12–18 months to prevent moisture-induced brake fade.",
            weightedKeywords = mapOf(
                "spongy" to 5, "mushy" to 5, "squishy" to 5, "touches the grip" to 5,
                "pump brakes" to 5, "pump the lever" to 5, "air in" to 4, "bleed" to 4,
                "brake fluid" to 5, "master cylinder" to 5, "no resistance" to 4, "soft brake" to 4, "lever" to 2
            )
        ),
        FaultEntry(
            id = "BRAKES_PADS_WORN",
            displayName = "Worn Brake Pads / Rotor Scoring",
            rideStatus = "DO NOT RIDE — REPLACE PADS IMMEDIATELY",
            isWarning = true,
            summary = "Metallic squealing or grinding means friction material is exhausted and the metal backing plate is gouging the brake rotor.",
            probableCauses = listOf(
                "Brake pad friction lining worn below 1.5 mm minimum thickness",
                "Sticking caliper slide pins causing uneven pad wear",
                "Glazed pads or embedded grit against the brake disc"
            ),
            inspectionSteps = listOf(
                "Inspect the caliper gap with a flashlight: replace pads immediately if lining is < 2 mm.",
                "Check cool brake discs for deep grooves or uneven lip scoring.",
                "Clean caliper pistons and grease slide pins before installing fresh pads."
            ),
            preventiveTip = "Check brake pad thickness every 2,500–3,000 km, especially after wet or dusty rides.",
            weightedKeywords = mapOf(
                "squeal" to 5, "screech" to 5, "grind" to 5, "metal on metal" to 5, "metal to metal" to 5,
                "brake pad" to 5, "disc pad" to 5, "rotor" to 4, "caliper" to 4, "scraping" to 4, "squeak" to 4
            )
        ),
        FaultEntry(
            id = "ENGINE_OVERHEAT",
            displayName = "Engine Overheating / Cooling System Failure",
            rideStatus = "PULL OVER & SWITCH OFF ENGINE IMMEDIATELY",
            isWarning = true,
            summary = "Excessive cylinder head temperature risks warping the head gasket, boiling coolant, or seizing pistons.",
            probableCauses = listOf(
                "Low coolant level, air lock, or leaking radiator hose/cap",
                "Radiator fan fuse blown, faulty thermo-switch, or jammed fan",
                "Mud-clogged radiator fins or stuck thermostat valve"
            ),
            inspectionSteps = listOf(
                "Switch off the engine and let it cool 25–30 minutes before EVER opening the radiator cap.",
                "Check coolant expansion tank level between MIN and MAX when cool.",
                "Verify the radiator fan spins freely and inspect its 10A/15A fuse.",
                "Clean mud/bugs off radiator fins and check under the bike for coolant drips."
            ),
            preventiveTip = "Flush coolant every 20,000 km / 2 years and rinse radiator fins after muddy rides.",
            weightedKeywords = mapOf(
                "overheat" to 5, "boiling" to 5, "coolant" to 5, "radiator" to 5, "steam" to 5,
                "temp gauge" to 5, "thermometer" to 5, "red zone" to 4, "sweet smell" to 4, "too hot" to 4
            )
        ),
        FaultEntry(
            id = "CHAIN_SLACK",
            displayName = "Excessive Drive Chain Slack / Dry Chain Wear",
            rideStatus = "ADJUST BEFORE HIGHWAY RIDING",
            isWarning = false,
            summary = "A loose, dry, or unevenly stretched chain slaps the swingarm, causes jerky throttle response, and risks derailing.",
            probableCauses = listOf(
                "Chain slack exceeding the 25–35 mm play specification",
                "Dry or rusted O-ring/X-ring links creating tight spots",
                "Worn hooked/shark-fin sprocket teeth"
            ),
            inspectionSteps = listOf(
                "Measure mid-span chain up-and-down play in Neutral: target 25–35 mm.",
                "Rotate the rear wheel and check slack at 3 positions for tight spots.",
                "Clean with O-ring safe cleaner, dry 10 min, and apply EP/synthetic chain lube.",
                "Inspect sprocket teeth — hooked teeth require a full chain & sprocket kit."
            ),
            preventiveTip = "Clean and lubricate the drive chain every 500 km (250 km in rain/dust).",
            weightedKeywords = mapOf(
                "chain" to 5, "sprocket" to 5, "swingarm" to 5, "slack" to 5, "khut khut" to 5,
                "slapping" to 4, "clacking" to 4, "snatchy" to 4, "rear wheel" to 3, "lube" to 4
            )
        ),
        FaultEntry(
            id = "OIL_LOW",
            displayName = "Critical Low Engine Oil / Oil Pressure Drop",
            rideStatus = "DO NOT RIDE — RISK OF ENGINE SEIZURE",
            isWarning = true,
            summary = "Insufficient oil volume or pressure starves the valvetrain and crankshaft bearings, causing loud ticking/knocking and engine seizure.",
            probableCauses = listOf(
                "Engine oil level below MIN sight-glass / dipstick mark",
                "Clogged oil filter or failing oil pump",
                "Leaking drain bolt crush washer, oil cooler line, or gasket"
            ),
            inspectionSteps = listOf(
                "Switch off the engine immediately and hold the motorcycle upright on level ground.",
                "Wait 3 minutes and check the sight glass or dipstick — oil must sit between MIN and MAX.",
                "Check sump drain bolt and filter cover for fresh oil leaks.",
                "Top up with manufacturer-specified viscosity (e.g., 15W-50 / 10W-50 JASO MA2) before restarting."
            ),
            preventiveTip = "Check sight-glass oil level weekly and change oil + filter every 3,000–5,000 km.",
            weightedKeywords = mapOf(
                "oil pressure" to 5, "oil light" to 5, "oil can" to 5, "sight glass" to 5, "dipstick" to 5,
                "mobil" to 5, "engine oil" to 5, "knocking" to 4, "valves tapping" to 5, "ticking" to 3, "seizing" to 4
            )
        ),
        FaultEntry(
            id = "CLUTCH_SLIPPING",
            displayName = "Clutch Slippage / Cable & Plate Wear",
            rideStatus = "RIDE GENTLY — SCHEDULE SERVICE",
            isWarning = false,
            summary = "Engine RPM rises without matching acceleration when clutch friction plates wear, glaze, or lack lever free-play.",
            probableCauses = listOf(
                "Zero free-play in clutch cable keeping plates slightly disengaged",
                "Worn friction plates or weakened clutch springs",
                "Non-JASO MA2 oil causing wet-clutch slippage"
            ),
            inspectionSteps = listOf(
                "Adjust clutch cable barrel to leave 2–3 mm of free-play at the lever perch.",
                "Check cable routing for binding or frayed strands.",
                "If RPM flares on hills or you smell burnt clutch, replace friction plates & springs."
            ),
            preventiveTip = "Use JASO MA2 motorcycle oil only and avoid resting fingers on the clutch lever.",
            weightedKeywords = mapOf(
                "clutch" to 5, "slipping" to 5, "rpm shoots" to 5, "false neutral" to 5,
                "hard to shift" to 4, "gearbox" to 4, "burning clutch" to 5, "free play" to 4, "pickup loss" to 3
            )
        ),
        FaultEntry(
            id = "FUEL_DELIVERY_FAULT",
            displayName = "Fuel Delivery / Injector or Carburetor Hesitation",
            rideStatus = "RIDE WITH CAUTION — INSPECT FUEL SYSTEM",
            isWarning = false,
            summary = "Bogging, sputtering under throttle, or stalling at idle indicates restricted fuel flow, clogged injectors, or fuel pump pressure loss.",
            probableCauses = listOf(
                "Clogged inline fuel filter, tank strainer, or dirty injector",
                "Water contamination or sediment in the fuel tank",
                "Weak electric fuel pump (EFI) or clogged carburetor jets"
            ),
            inspectionSteps = listOf(
                "Turn key ON and listen for the 2–3 second fuel pump priming whine (EFI bikes).",
                "Check fuel tank breather hose for kinks or vacuum lock.",
                "Inspect fuel filter / carburetor bowl for water droplets or rust.",
                "Use fuel injector cleaner or test fuel rail pressure."
            ),
            preventiveTip = "Avoid running the tank dry and refuel at high-turnover stations.",
            weightedKeywords = mapOf(
                "fuel injector" to 5, "carburetor" to 5, "fuel pump" to 5, "bogs down" to 5,
                "sputter" to 4, "hesitat" to 4, "stalling" to 4, "stalls" to 4, "petrol" to 4, "starved" to 4
            )
        ),
        FaultEntry(
            id = "SPARK_IGNITION_MISFIRE",
            displayName = "Ignition Misfire / Spark Plug or Coil Fault",
            rideStatus = "INSPECT SPARK PLUG & IGNITION LEAD",
            isWarning = false,
            summary = "Rough idling, jerky misfires, or silencer backfiring indicates weak or intermittent spark combustion.",
            probableCauses = listOf(
                "Carbon-fouled, worn, or mis-gapped spark plug",
                "Cracked spark plug cap letting rain/moisture short ignition",
                "Failing HT ignition coil or crank position sensor"
            ),
            inspectionSteps = listOf(
                "Inspect spark plug electrode: healthy is tan/light brown; black soot indicates fouling.",
                "Check spark plug gap (0.7–0.8 mm) or replace the plug.",
                "Ensure the spark plug boot snaps tightly and is dry inside."
            ),
            preventiveTip = "Inspect spark plugs every 5,000 km and replace every 10,000–12,000 km.",
            weightedKeywords = mapOf(
                "misfir" to 5, "backfir" to 5, "spark plug" to 5, "ignition coil" to 5,
                "rough idle" to 4, "rough idling" to 4, "silencer bang" to 5, "popping" to 4, "fouled" to 5
            )
        ),
        FaultEntry(
            id = "CHARGING_STATOR_FAULT",
            displayName = "Charging System / Stator or Rectifier-Regulator Fault",
            rideStatus = "RISK OF ROADSIDE SHUTDOWN — TEST CHARGING",
            isWarning = true,
            summary = "A battery that keeps dying after rides or headlights flickering with RPM points to a failing stator coil or rectifier-regulator (RR unit).",
            probableCauses = listOf(
                "Failed Rectifier-Regulator (RR unit) under- or over-charging",
                "Burnt stator coil winding or melted 3-phase connector",
                "Corroded charging harness plug or weak ground"
            ),
            inspectionSteps = listOf(
                "Measure battery voltage at 3,000–4,000 RPM: healthy charging is 13.8V–14.5V.",
                "Voltage staying near 12.2V or spiking >15.2V confirms an RR unit or stator fault.",
                "Inspect the 3-pin stator coupler for melted plastic or burnt pins."
            ),
            preventiveTip = "Keep RR unit cooling fins clean and verify charging voltage before long tours.",
            weightedKeywords = mapOf(
                "rectifier" to 5, "regulator" to 5, "stator" to 5, "alternator" to 5, "rr unit" to 5,
                "keeps dying" to 4, "flickers" to 4, "overcharging" to 5, "12.1v" to 4, "not charging" to 5
            )
        ),
        FaultEntry(
            id = "TYRE_WHEEL_HAZARD",
            displayName = "Tyre Damage / Wobble or Wheel Alignment Hazard",
            rideStatus = "STOP & INSPECT TYRES BEFORE CONTINUING",
            isWarning = true,
            summary = "Handlebar wobble, thumping, or sudden air loss compromises grip and high-speed stability.",
            probableCauses = listOf(
                "Nail/puncture causing rapid or slow air pressure loss",
                "Sidewall bulge, ply separation, or bald tread (< 1.6 mm)",
                "Bent wheel rim, missing balance weight, or worn wheel bearings"
            ),
            inspectionSteps = listOf(
                "Check cold tyre pressure (typically 28–32 PSI front, 32–36 PSI rear).",
                "Rotate both wheels slowly to check tread & sidewalls for nails, cuts, or bulges.",
                "Rock wheels side-to-side off the ground to check wheel bearing play.",
                "Do NOT ride at highway speed on a bulging sidewall or bent rim."
            ),
            preventiveTip = "Check cold PSI weekly and carry a tubeless puncture kit + inflator on tours.",
            weightedKeywords = mapOf(
                "wobbl" to 5, "headshake" to 5, "bulge" to 5, "puncture" to 5, "flat tyre" to 5,
                "flat tire" to 5, "losing air" to 5, "bent rim" to 5, "wheel bearing" to 5, "nail" to 4, "tyre" to 3, "tire" to 3
            )
        ),
        FaultEntry(
            id = "SUSPENSION_FORK_LEAK",
            displayName = "Fork Oil Seal Leak / Suspension Wear",
            rideStatus = "RIDE CAUTIOUSLY — AVOID BRAKE CONTAMINATION",
            isWarning = false,
            summary = "Oily rings on fork tubes or harsh bottoming indicate blown fork oil seals, reducing damping and risking oil on brake discs.",
            probableCauses = listOf(
                "Torn or dirt-trapped front fork oil seal",
                "Stone-nicked chrome fork stanchion",
                "Degraded fork oil or worn rear monoshock"
            ),
            inspectionSteps = listOf(
                "Wipe fork tubes clean, compress front suspension 5 times, and check for fresh oily rings.",
                "Confirm fork oil hasn't dripped onto the front brake rotor/caliper.",
                "Inspect chrome stanchions for stone chips before replacing seals & fork oil."
            ),
            preventiveTip = "Wipe mud and dried grit off fork stanchions after off-road or rainy rides.",
            weightedKeywords = mapOf(
                "fork seal" to 5, "fork oil" to 5, "stanchion" to 5, "bottoms out" to 5, "bottoming out" to 5,
                "monoshock" to 5, "suspension" to 4, "shocker" to 5, "pogo" to 4
            )
        ),
        FaultEntry(
            id = "AIR_INTAKE_CLOGGED",
            displayName = "Clogged Air Filter / Intake Airflow Restriction",
            rideStatus = "SAFE TO RIDE — CLEAN/REPLACE FILTER",
            isWarning = false,
            summary = "Restricted intake airflow causes rich combustion, sluggish throttle response, dark soot, and reduced fuel economy.",
            probableCauses = listOf(
                "Dust-clogged paper or foam air filter element",
                "Blocked airbox snorkel or oil sludge in breather drain",
                "Cracked rubber intake boot"
            ),
            inspectionSteps = listOf(
                "Open airbox and inspect the air filter element against bright light.",
                "Replace clogged paper elements (never wash paper) or clean & oil foam elements.",
                "Drain any oil/water from the clear airbox breather tube."
            ),
            preventiveTip = "Inspect air filter every 2,500 km in dusty conditions; replace every 5,000–10,000 km.",
            weightedKeywords = mapOf(
                "air filter" to 5, "airbox" to 5, "choked" to 5, "suffocating" to 5, "black smoke" to 4,
                "mileage dropped" to 5, "breathless" to 4, "air intake" to 5
            )
        ),
        FaultEntry(
            id = "ABS_SENSOR_FAULT",
            displayName = "ABS Warning / Wheel Speed Sensor Issue",
            rideStatus = "RIDE WITH EXTRA BRAKE MARGIN — ABS DISABLED",
            isWarning = true,
            summary = "A solid ABS warning light means conventional brakes still operate, but anti-lock modulation is disabled under hard braking.",
            probableCauses = listOf(
                "Mud or metal debris on front/rear ABS wheel speed sensor",
                "Bent ABS tone/reluctor ring or pinched sensor wire",
                "Low battery voltage (< 11.5V) triggering false ABS ECU error"
            ),
            inspectionSteps = listOf(
                "Check if the ABS light stays lit above 10 km/h.",
                "Clean mud off both wheel speed sensors and tone rings.",
                "Inspect the sensor cable along the fork leg and swingarm for cuts."
            ),
            preventiveTip = "Avoid aiming high-pressure washers directly at wheel speed sensors.",
            weightedKeywords = mapOf(
                "abs" to 5, "tone ring" to 5, "reluctor" to 5, "wheel speed sensor" to 5, "anti lock" to 5
            )
        ),
        FaultEntry(
            id = "EXHAUST_SMOKE_LEAK",
            displayName = "Abnormal Exhaust Smoke / Header Gasket Leak",
            rideStatus = "INSPECT OIL LEVEL & ENGINE COMBUSTION",
            isWarning = true,
            summary = "Colored exhaust smoke indicates oil, coolant, or rich fuel entering combustion; loud ticking at the cylinder head signals an exhaust leak.",
            probableCauses = listOf(
                "Blue/grey smoke: worn piston rings or valve stem seals burning oil",
                "Thick white smoke after warmup: coolant leaking past head gasket",
                "Blown exhaust header gasket or loose flange bolts"
            ),
            inspectionSteps = listOf(
                "Check smoke color when warm: Blue = oil, Black = rich fuel/choked air filter, Thick White = coolant.",
                "Inspect sight-glass oil level immediately if smoke looks blue/grey.",
                "Check exhaust header flange bolts on a cool engine for blowby leaks."
            ),
            preventiveTip = "Warm up the engine gently for 30–45 seconds before hard throttle.",
            weightedKeywords = mapOf(
                "blue smoke" to 5, "white smoke" to 4, "exhaust" to 4, "silencer" to 4,
                "header gasket" to 5, "muffler" to 4, "piston ring" to 5, "valve seal" to 5
            )
        )
    )

    fun diagnoseOffline(
        query: String,
        motorcycle: Motorcycle,
        maintenanceRecords: List<MaintenanceRecord> = emptyList()
    ): ChatMessage {
        val trimmed = query.trim()
        val lower = trimmed.lowercase()
        val alphaTokens = Regex("[a-z]+").findAll(lower).map { it.value }.toList()
        val vowelTokens = alphaTokens.filter { t -> Regex("[aeiouy]").containsMatchIn(t) }
        val mechAcronyms = setOf("abs", "rpm", "efi", "mil", "cct", "oil", "psi", "rr", "tcs", "ecu", "cdi")
        if (trimmed.length < 3 || alphaTokens.isEmpty() || (vowelTokens.isEmpty() && alphaTokens.none { it in mechAcronyms })) {
            return ChatMessage(
                sender = "AI",
                text = "Offline Mode: I could not interpret '$trimmed' as a motorcycle symptom for your ${motorcycle.make} ${motorcycle.model}.\n\nPlease describe a clear physical issue (for example: clicking starter, brake squeal, chain rattle, oil light) or ask for factory specs.",
                isOffline = true
            )
        }

        // 0. Per-bike factory maintenance, fluid, tyre pressure & torque specs lookup
        if (BikeSpecsCatalog.isSpecsOrTorqueQuery(trimmed)) {
            val spec = BikeSpecsCatalog.findSpec(motorcycle.make, motorcycle.model)
            return ChatMessage(
                sender = "AI",
                text = spec.formatFullSpecSheet(),
                isWarning = false,
                isOffline = true
            )
        }

        // 1. Non-diagnostic greetings / unrelated questions
        val unrelatedPhrases = listOf(
            "how much", "price", "helmet", "insurance", "driving license",
            "good bike to buy", "tell me a joke", "who made you", "hi", "hello", "good morning"
        )
        if (unrelatedPhrases.any { lower == it || (it.length > 3 && lower.contains(it)) }) {
            return ChatMessage(
                sender = "AI",
                text = "MotoBuddy Offline Mechanic: I specialize in motorcycle mechanical & electrical fault diagnostics and bike specs for your ${motorcycle.make} ${motorcycle.model}.\n\nDescribe a physical symptom (e.g., clicking starter, brake squeal, clutch slipping, engine misfire) or ask for oil grade, tyre PSI, chain slack & torque specs.",
                isOffline = true
            )
        }

        // 2. Vague clicking disambiguation
        if (lower.contains("click")) {
            val hasStarter = listOf("start", "ignition", "key", "button", "crank", "dash", "self", "relay", "battery").any { lower.contains(it) }
            val hasEngine = listOf("engine", "motor", "running", "idling", "block", "valves", "tapping").any { lower.contains(it) }
            val hasWheel = listOf("wheel", "chain", "pushing", "moving", "rolling", "sprocket").any { lower.contains(it) }
            if (!hasStarter && !hasEngine && !hasWheel) {
                return ChatMessage(
                    sender = "AI",
                    text = "Offline Mode: I need a bit more detail about the clicking noise. Is it:\n1. Clicking when pressing the starter button?\n2. Clicking/ticking from the engine while running?\n3. Clicking from the drive chain or rear wheel while moving?",
                    isOffline = true
                )
            }
        }

        // 3. Score all 16 fault categories
        val scored = knowledgeBase.map { entry ->
            var score = 0
            for ((kw, weight) in entry.weightedKeywords) {
                if (lower.contains(kw)) score += weight
            }
            entry to score
        }.sortedByDescending { it.second }

        val best = scored.firstOrNull()
        if (best == null || best.second < 3) {
            return ChatMessage(
                sender = "AI",
                text = "Offline Mode: I received your note about '$trimmed'.\n\nTo narrow down the fault on your ${motorcycle.make} ${motorcycle.model}, please tell me:\n• Which area is affected (starter, battery, engine, clutch, chain, brakes, tyres, suspension)?\n• Any warning lights, smoke color, or lever feel?\n• Or tap any Quick Diagnostic Symptom chip above!",
                isOffline = true
            )
        }

        val fault = best.first
        val sb = StringBuilder()
        val prefix = if (fault.isWarning) "⚠️ " else "🔧 "
        sb.appendLine("$prefix${fault.displayName.uppercase()} (${motorcycle.make} ${motorcycle.model})")
        sb.appendLine("Status: ${fault.rideStatus}")
        sb.appendLine()
        sb.appendLine(fault.summary)
        sb.appendLine()
        sb.appendLine("Probable Causes:")
        fault.probableCauses.forEach { sb.appendLine("• $it") }
        sb.appendLine()
        sb.appendLine("Inspection Steps:")
        fault.inspectionSteps.forEachIndexed { idx, step -> sb.appendLine("${idx + 1}. $step") }

        val bikeNote = buildModelAndHistoryNote(motorcycle, fault.id, maintenanceRecords)
        if (bikeNote != null) {
            sb.appendLine()
            sb.appendLine(bikeNote)
        }

        sb.appendLine()
        sb.append("Tip: ${fault.preventiveTip}")

        return ChatMessage(
            sender = "AI",
            text = sb.toString(),
            isWarning = fault.isWarning,
            isOffline = true
        )
    }

    private fun buildModelAndHistoryNote(
        moto: Motorcycle,
        faultId: String,
        records: List<MaintenanceRecord>
    ): String? {
        val spec = BikeSpecsCatalog.findSpec(moto.make, moto.model)
        val notes = mutableListOf<String>()

        val torqueSummary = spec.torqueSpecs.joinToString(" · ") { "${it.component}: ${it.torqueNm}" }
        when (faultId) {
            "OIL_LOW" -> notes.add("Factory Spec (${spec.make} ${spec.model}): Oil ${spec.engineOilGrade} (${spec.engineOilCapacity}) · Drain Plug Torque: ${spec.torqueSpecs.getOrNull(1)?.torqueNm ?: "25 Nm"}.")
            "ENGINE_OVERHEAT" -> notes.add("Factory Spec (${spec.make} ${spec.model}): ${spec.coolantSpec} · Oil ${spec.engineOilGrade}. ${spec.quickCareNote}")
            "CHAIN_SLACK" -> notes.add("Factory Spec (${spec.make} ${spec.model}): Chain Slack ${spec.chainSlackMm} · Rear Axle Nut Torque: ${spec.torqueSpecs.firstOrNull()?.torqueNm ?: "check manual"}.")
            "BRAKES_FLUID_LOW", "BRAKES_PADS_WORN" -> notes.add("Factory Spec (${spec.make} ${spec.model}): Brake Fluid ${spec.brakeFluidType} · Caliper Bolts Torque: ${spec.torqueSpecs.getOrNull(2)?.torqueNm ?: "30 Nm"}.")
            "TYRE_WHEEL_HAZARD" -> notes.add("Factory Spec (${spec.make} ${spec.model}): Cold Tyre Pressure ${spec.coldTyrePsiFront} PSI Front / ${spec.coldTyrePsiRear} PSI Rear · Rear Axle: ${spec.torqueSpecs.firstOrNull()?.torqueNm ?: "spec"}.")
            "SPARK_IGNITION_MISFIRE" -> notes.add("Factory Spec (${spec.make} ${spec.model}): ${spec.sparkPlugSpec} · Spark Plug Torque: ${spec.torqueSpecs.getOrNull(3)?.torqueNm ?: "14 Nm"}.")
            "BATTERY_DEAD", "BATTERY_WEAK", "CHARGING_STATOR_FAULT" -> notes.add("Factory Spec (${spec.make} ${spec.model}): Battery ${spec.batterySpec}. ${spec.quickCareNote}")
            "AIR_INTAKE_CLOGGED", "FUEL_DELIVERY_FAULT" -> notes.add("Factory Spec (${spec.make} ${spec.model}): Service interval ${spec.airFilterSparkIntervalKm} km (${spec.sparkPlugSpec}).")
            else -> notes.add("Factory Spec (${spec.make} ${spec.model}): ${spec.quickCareNote} ($torqueSummary)")
        }

        val lastRelevant = records.firstOrNull {
            (faultId == "OIL_LOW" && it.category.contains("Oil", ignoreCase = true)) ||
                (faultId == "CHAIN_SLACK" && it.category.contains("Chain", ignoreCase = true)) ||
                ((faultId == "BRAKES_PADS_WORN" || faultId == "BRAKES_FLUID_LOW") && it.category.contains("Brake", ignoreCase = true)) ||
                (faultId == "SPARK_IGNITION_MISFIRE" && it.category.contains("Spark", ignoreCase = true)) ||
                (faultId == "TYRE_WHEEL_HAZARD" && it.category.contains("Tyre", ignoreCase = true))
        }
        if (lastRelevant != null) {
            val kmSince = (moto.odometerKm - lastRelevant.odometerKm).coerceAtLeast(0)
            notes.add("Service Log Context: Last '${lastRelevant.title}' was logged $kmSince km ago (${lastRelevant.date}).")
        } else {
            notes.add("Odometer Context: Current reading is ${moto.odometerKm} km.")
        }

        return notes.joinToString("\n")
    }
}
