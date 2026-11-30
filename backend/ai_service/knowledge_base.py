"""
Structured Motorcycle Mechanical Knowledge Base for MotoBuddy AI Mechanic.
Covers 16 well-defined fault domains with severity levels, probable causes,
actionable field inspection steps, numeric specs, and model-family guidance.
"""

from typing import Dict, List, Optional

FAULT_KNOWLEDGE_BASE: Dict[str, dict] = {
    "BATTERY_DEAD": {
        "display_name": "Dead 12V Battery / Open Starting Circuit",
        "severity": "CAUTION",
        "ride_status": "BIKE IMMOBILIZED — CHECK ELECTRICALS",
        "is_warning": False,
        "summary": "The starter relay is receiving insufficient or zero current to spin the starter motor, or the primary power circuit is interrupted.",
        "probable_causes": [
            "Deeply discharged or sulfated 12V battery (< 11.5V resting)",
            "Loose, corroded, or oxidized battery terminal clamps",
            "Faulty starter solenoid relay, blown main fuse (20A/30A), or stuck kill/side-stand switch",
        ],
        "inspection_steps": [
            "Measure resting battery voltage with a multimeter: healthy is 12.6V–12.8V; below 11.8V requires recharging or replacement.",
            "Confirm engine kill switch is RUN, gear is in Neutral, and side-stand switch is fully retracted.",
            "Inspect both battery terminals for white/green corrosion and tighten 10mm terminal bolts.",
            "Check the main fuse (20A/30A) under the seat/side panel near the starter relay.",
        ],
        "preventive_tip": "If the bike sits unused for >10 days, disconnect the negative terminal or use a smart trickle charger.",
    },
    "BATTERY_WEAK": {
        "display_name": "Weak Battery / High Cranking Voltage Drop",
        "severity": "ADVISORY",
        "ride_status": "START WITH CAUTION — INSPECT SOON",
        "is_warning": False,
        "summary": "The battery has enough voltage to trigger the relay, but lacks Cold Cranking Amps (CCA) to spin the engine past compression.",
        "probable_causes": [
            "Aging 12V battery losing capacity (typically 2.5–4 years lifespan)",
            "Parasitic drain or short urban commutes not replenishing charge",
            "High starter motor draw due to worn carbon brushes or thick cold oil",
        ],
        "inspection_steps": [
            "Check voltage drop while pressing the starter button: if it plunges below 9.6V, the battery cells are failing.",
            "Slow-charge the battery overnight (12V @ 0.8A–1.5A) and test morning cold cranking.",
            "Verify charging voltage at 3,000 RPM (should read 13.8V–14.5V) to rule out alternator/RR issues.",
        ],
        "preventive_tip": "Avoid running auxiliary fog lamps or phone chargers with the engine off.",
    },
    "BRAKES_FLUID_LOW": {
        "display_name": "Low Brake Fluid / Air in Hydraulic Lines",
        "severity": "CRITICAL",
        "ride_status": "DO NOT RIDE — IMMEDIATE BRAKE INSPECTION",
        "is_warning": True,
        "summary": "Spongy lever feel or excessive pedal travel indicates trapped air bubbles, moisture-contaminated fluid, or a hydraulic seal leak.",
        "probable_causes": [
            "Brake fluid level dropped below MIN mark due to worn pads or hose leak",
            "Air trapped in master cylinder, caliper, or ABS modulator",
            "Perished master cylinder piston seal or weeping banjo bolt washer",
        ],
        "inspection_steps": [
            "Inspect front master cylinder sight glass and rear reservoir — top up only with sealed DOT 4 (or specified DOT) fluid.",
            "Check brake hoses, banjo fittings, and caliper pistons for wet fluid residue.",
            "Bleed the hydraulic line until lever pressure is firm and stops well before touching the handlebar.",
        ],
        "preventive_tip": "Flush hydraulic brake fluid every 12,000 km or 12–18 months to prevent moisture boiling and brake fade.",
    },
    "BRAKES_PADS_WORN": {
        "display_name": "Worn Brake Pads / Rotor Scoring",
        "severity": "CRITICAL",
        "ride_status": "DO NOT RIDE — REPLACE PADS IMMEDIATELY",
        "is_warning": True,
        "summary": "Metallic squealing or grinding indicates friction material is exhausted and the metal backing plate is gouging the brake disc.",
        "probable_causes": [
            "Brake pad lining worn below the 1.5 mm minimum service thickness",
            "Sticking caliper slide pins causing uneven single-pad wear",
            "Glazed pad surface or embedded grit between pad and rotor",
        ],
        "inspection_steps": [
            "Look directly into the brake caliper gap with a flashlight: replace pads immediately if friction material is < 2 mm.",
            "Run a finger gently over a cool brake rotor to check for deep grooves or lip scoring.",
            "Clean caliper pistons and lubricate slide pins with silicone grease before fitting new pads.",
        ],
        "preventive_tip": "Inspect pad thickness every 2,500–3,000 km, especially after monsoon or dusty trail rides.",
    },
    "ENGINE_OVERHEAT": {
        "display_name": "Engine Overheating / Cooling System Failure",
        "severity": "CRITICAL",
        "ride_status": "PULL OVER & SWITCH OFF ENGINE IMMEDIATELY",
        "is_warning": True,
        "summary": "Excessive cylinder head temperature risks warping the head gasket, seizing pistons, or boiling off coolant.",
        "probable_causes": [
            "Low coolant level, trapped air pocket, or leaking radiator hose/cap",
            "Radiator cooling fan fuse blown, faulty thermo-switch, or jammed fan motor",
            "Clogged radiator fins (mud/bugs) or stuck closed thermostat valve",
        ],
        "inspection_steps": [
            "Switch off the engine and let it cool for 25–30 minutes before EVER opening the radiator cap.",
            "Check the coolant expansion tank level (must sit between MIN and MAX when cold).",
            "Verify whether the radiator fan spins freely and check its 10A/15A fuse.",
            "Inspect radiator fins for mud blockage and look underneath for green/pink coolant drips.",
        ],
        "preventive_tip": "Flush coolant every 20,000 km / 2 years and wash mud off radiator fins after wet rides.",
    },
    "CHAIN_SLACK": {
        "display_name": "Excessive Drive Chain Slack / Dry Chain Wear",
        "severity": "CAUTION",
        "ride_status": "ADJUST BEFORE HIGHWAY RIDING",
        "is_warning": False,
        "summary": "An overly loose, dry, or unevenly stretched chain slaps the swingarm, causes jerky throttle transitions, and can derail.",
        "probable_causes": [
            "Chain slack exceeding the standard 25–35 mm play window",
            "Dry or rusted O-ring/X-ring links creating tight spots",
            "Hooked or shark-fin worn front/rear sprocket teeth",
        ],
        "inspection_steps": [
            "With the bike upright and in Neutral, measure mid-span chain up-and-down play: target 25–35 mm.",
            "Spin the rear wheel slowly and check slack at 3 different points to detect uneven tight spots.",
            "Clean with kerosene/O-ring safe cleaner, dry for 10 min, and apply EP/synthetic chain lube on the inner rollers.",
            "Inspect rear sprocket teeth — sharp hooked teeth mean the full chain + sprocket kit needs replacement.",
        ],
        "preventive_tip": "Clean and lube the drive chain every 500 km (or every 250 km in rain/dust).",
    },
    "OIL_LOW": {
        "display_name": "Critical Low Engine Oil / Oil Pressure Drop",
        "severity": "CRITICAL",
        "ride_status": "DO NOT RIDE — RISK OF ENGINE SEIZURE",
        "is_warning": True,
        "summary": "Insufficient oil volume or pressure starves the valvetrain and crankshaft bearings, causing loud ticking/knocking and rapid seizure.",
        "probable_causes": [
            "Engine oil consumed or leaked below the MIN sight-glass / dipstick mark",
            "Clogged oil filter or failing oil pump reducing top-end lubrication",
            "Leaking drain plug crush washer, oil cooler line, or crankcase gasket",
        ],
        "inspection_steps": [
            "Switch off the engine immediately and hold the motorcycle completely upright on level ground.",
            "Wait 3 minutes and check the oil sight glass or dipstick — oil must sit between MIN and MAX.",
            "Inspect the sump drain bolt, oil filter cover, and engine base for fresh oil leaks.",
            "Top up with the exact manufacturer-recommended viscosity (e.g., 15W-50 or 10W-50 JASO MA2) before restarting.",
        ],
        "preventive_tip": "Check oil level weekly via sight glass and replace oil + filter strictly every 3,000–5,000 km.",
    },
    "CLUTCH_SLIPPING": {
        "display_name": "Clutch Slippage / Cable & Plate Wear",
        "severity": "CAUTION",
        "ride_status": "RIDE GENTLY — SCHEDULE SERVICE",
        "is_warning": False,
        "summary": "Engine RPM flares up without proportional acceleration when clutch friction plates wear down, glaze, or lack lever free-play.",
        "probable_causes": [
            "Zero free-play in the clutch cable keeping plates slightly disengaged",
            "Worn clutch friction plates or weakened clutch springs",
            "Non-JASO MA2 (car) engine oil causing wet-clutch glazing",
        ],
        "inspection_steps": [
            "Check clutch lever free-play at the perch: adjust cable barrel to leave 2–3 mm of free play before resistance.",
            "Verify clutch cable slides smoothly without fraying or binding when turning handlebars.",
            "If RPM rises on uphill throttle while speed lags, or you smell burnt clutch, schedule clutch plate & spring inspection.",
        ],
        "preventive_tip": "Always use JASO MA2 certified motorcycle oil and avoid riding with fingers resting on the clutch lever.",
    },
    "FUEL_DELIVERY_FAULT": {
        "display_name": "Fuel Delivery / Injector or Carburetor Hesitation",
        "severity": "CAUTION",
        "ride_status": "RIDE WITH CAUTION — INSPECT FUEL SYSTEM",
        "is_warning": False,
        "summary": "Bogging, sputtering under throttle, or stalling at idle points to restricted fuel flow, clogged injectors, or fuel pump pressure loss.",
        "probable_causes": [
            "Clogged inline fuel filter, tank strainer, or dirty fuel injector nozzle",
            "Water/sediment contamination in fuel tank or stale petrol",
            "Weak electric fuel pump (EFI) or clogged carburetor pilot/main jets",
        ],
        "inspection_steps": [
            "Turn ignition ON and listen closely for the 2–3 second fuel pump priming whine (EFI bikes).",
            "Check fuel tank breather hose for kinks or vacuum lock (test by briefly cracking the fuel cap open).",
            "Drain a small sample or inspect fuel filter/carburetor float bowl for water droplets or rust.",
            "Run a fuel-system/injector cleaner or have fuel pressure tested at a workshop.",
        ],
        "preventive_tip": "Avoid running the tank down to empty residue and refuel at high-turnover stations.",
    },
    "SPARK_IGNITION_MISFIRE": {
        "display_name": "Ignition Misfire / Spark Plug or Coil Fault",
        "severity": "CAUTION",
        "ride_status": "INSPECT SPARK PLUG & IGNITION LEAD",
        "is_warning": False,
        "summary": "Rough idling, jerky misfires under load, or exhaust popping indicates weak or intermittent spark combustion.",
        "probable_causes": [
            "Carbon-fouled, worn, or improperly gapped spark plug",
            "Cracked spark plug boot/cap letting moisture short out ignition",
            "Failing ignition coil or crank position sensor (CKP)",
        ],
        "inspection_steps": [
            "Remove and inspect spark plug electrode: healthy is tan/light brown; black soot or wet oil signals fouling.",
            "Verify spark plug gap (typically 0.7–0.8 mm) or fit a fresh plug.",
            "Ensure the spark plug cap clicks firmly onto the plug terminal and check for moisture after rain/washing.",
        ],
        "preventive_tip": "Inspect spark plugs every 5,000 km and replace every 10,000–12,000 km.",
    },
    "CHARGING_STATOR_FAULT": {
        "display_name": "Charging System / Stator or Rectifier-Regulator Fault",
        "severity": "CAUTION",
        "ride_status": "RISK OF ROADSIDE SHUTDOWN — TEST CHARGING",
        "is_warning": True,
        "summary": "A battery that repeatedly dies mid-ride or flickers lights with RPM indicates the alternator/stator or RR unit isn't recharging the battery.",
        "probable_causes": [
            "Failed Rectifier-Regulator (RR unit) overcharging or undercharging",
            "Burnt stator coil winding or melted 3-phase yellow stator connector",
            "Corroded charging harness plug or weak ground strap",
        ],
        "inspection_steps": [
            "Test voltage across battery terminals with engine running at 3,000–4,000 RPM: must read 13.8V–14.5V.",
            "If voltage stays near 12.2V (undercharging) or spikes > 15.2V (overcharging), the RR unit or stator is faulty.",
            "Inspect the 3-pin stator coupler for melted plastic or burnt pins.",
        ],
        "preventive_tip": "Keep the RR unit cooling fins clean and check charging voltage before multi-day tours.",
    },
    "TYRE_WHEEL_HAZARD": {
        "display_name": "Tyre Damage / Wobble or Wheel Alignment Hazard",
        "severity": "CRITICAL",
        "ride_status": "STOP & INSPECT TYRES BEFORE CONTINUING",
        "is_warning": True,
        "summary": "Handlebar wobble, thumping, or sudden air loss compromises grip and high-speed stability.",
        "probable_causes": [
            "Nail/puncture causing rapid or slow tyre pressure drop",
            "Sidewall bulge, ply separation, or bald tread below 1.6 mm wear bars",
            "Bent wheel rim, missing balance weights, or loose steering-stem/wheel bearings",
        ],
        "inspection_steps": [
            "Check cold tyre pressures against spec (typically 28–32 PSI front, 32–36 PSI rear).",
            "Rotate both tyres slowly and inspect the entire tread and sidewalls for nails, cuts, or bulges.",
            "With wheel off the ground, rock the tyre side-to-side to check for worn wheel bearings.",
            "Do NOT ride at highway speed on a bulging sidewall or bent rim.",
        ],
        "preventive_tip": "Check cold tyre pressure weekly and carry a tubeless puncture plug kit + portable inflator on tours.",
    },
    "SUSPENSION_FORK_LEAK": {
        "display_name": "Fork Oil Seal Leak / Suspension Wear",
        "severity": "CAUTION",
        "ride_status": "RIDE CAUTIOUSLY — AVOID BRAKE CONTAMINATION",
        "is_warning": False,
        "summary": "Oily rings on front fork tubes or harsh bottoming means fork seals are blown, reducing damping and risking oil dripping onto brake discs.",
        "probable_causes": [
            "Torn or dirt-trapped front fork oil seal / dust wiper",
            "Pitted or nicked chrome fork stanchion damaging the seal lip",
            "Degraded fork oil or worn rear monoshock damper",
        ],
        "inspection_steps": [
            "Wipe the fork stanchions clean, compress the front suspension firmly 5 times, and check for a fresh oily ring.",
            "Ensure fork oil has NOT dripped onto the front brake caliper or rotor (clean immediately with brake cleaner if present).",
            "Inspect fork chrome tubes for stone chips before replacing oil seals and fork oil.",
        ],
        "preventive_tip": "Wipe dust and dried mud off fork stanchions after off-road or monsoon rides (or fit fork gaiters).",
    },
    "AIR_INTAKE_CLOGGED": {
        "display_name": "Clogged Air Filter / Intake Airflow Restriction",
        "severity": "ADVISORY",
        "ride_status": "SAFE TO RIDE — CLEAN/REPLACE FILTER",
        "is_warning": False,
        "summary": "Choked intake airflow causes rich fuel running, sluggish throttle pickup, dark exhaust soot, and noticeably worse mileage.",
        "probable_causes": [
            "Dust-clogged paper or foam air filter element",
            "Blocked airbox intake snorkel or water/oil inside airbox drain tube",
            "Cracked intake manifold rubber boot causing vacuum leak",
        ],
        "inspection_steps": [
            "Open the airbox and inspect the air filter element against bright light.",
            "Replace clogged paper filters (do not wash paper elements) or clean & re-oil foam filters.",
            "Drain any accumulated oil/condensation from the clear airbox breather tube.",
        ],
        "preventive_tip": "Inspect the air filter every 2,500 km if riding on dusty highways or trails, and replace every 5,000–10,000 km.",
    },
    "ABS_SENSOR_FAULT": {
        "display_name": "ABS Warning / Wheel Speed Sensor Issue",
        "severity": "CAUTION",
        "ride_status": "RIDE WITH EXTRA BRAKE MARGIN — ABS DISABLED",
        "is_warning": True,
        "summary": "An illuminated ABS light means standard hydraulic brakes still work, but anti-lock wheel modulation is disabled under hard braking.",
        "probable_causes": [
            "Mud, metal filings, or grime covering the front/rear ABS wheel speed sensor",
            "Damaged/bent ABS tone (reluctor) ring or pinched sensor wire",
            "Low battery voltage (< 11.5V) triggering false ABS ECU fault",
        ],
        "inspection_steps": [
            "Note if the ABS light turns off above 10 km/h (normal self-test) vs stays solid while riding.",
            "Inspect both front and rear ABS tone rings and clean the magnetic sensor tip carefully.",
            "Check sensor cable routing along the fork leg/swingarm for pinch marks or cuts.",
        ],
        "preventive_tip": "Avoid spraying high-pressure washer jets directly onto ABS wheel speed sensors and connectors.",
    },
    "EXHAUST_SMOKE_LEAK": {
        "display_name": "Abnormal Exhaust Smoke / Header Gasket Leak",
        "severity": "CAUTION",
        "ride_status": "INSPECT OIL LEVEL & ENGINE COMBUSTION",
        "is_warning": True,
        "summary": "Colored exhaust smoke indicates oil, coolant, or excess fuel entering combustion; loud popping at the cylinder head signals an exhaust leak.",
        "probable_causes": [
            "Blue/grey smoke: worn piston rings or valve stem seals burning engine oil",
            "Dense white sweet-smelling smoke (after warmup): coolant leaking past head gasket",
            "Black smoke: overly rich air-fuel mixture / choked air filter; loud tick/hiss: blown header gasket",
        ],
        "inspection_steps": [
            "Identify smoke color when engine is warm: Blue = burning oil, Black = rich fuel/dirty air filter, Thick White = coolant.",
            "Check engine oil level immediately in the sight glass if smoke has a blue tint.",
            "Feel carefully around the exhaust header flange (from a safe distance) on cold start for exhaust puff leaks.",
        ],
        "preventive_tip": "Allow 30–45 seconds of gentle idle warmup before revving a cold engine to protect rings and valve seals.",
    },
}


def get_bike_model_note(moto_model: str, fault_category: str) -> Optional[str]:
    """Provides motorcycle-family specific technical notes when recognizable."""
    m = (moto_model or "").lower()
    if any(k in m for k in ["himalayan", "classic", "meteor", "bullet", "interceptor", "hunter", "royal enfield", "scram"]):
        if fault_category in ("OIL_LOW", "ENGINE_OVERHEAT"):
            return f"Model Note ({moto_model}): Royal Enfield singles typically specify 15W-50 JASO MA2 semi/full synthetic oil and rely heavily on clean cooling fins/oil-cooler airflow in slow traffic."
        if fault_category in ("BATTERY_DEAD", "CHARGING_STATOR_FAULT"):
            return f"Model Note ({moto_model}): Check the side-stand switch wiring and under-seat relay connectors (known moisture traps on Royal Enfield models)."
        if fault_category == "CHAIN_SLACK":
            return f"Model Note ({moto_model}): Standard chain slack on most Royal Enfield touring frames is ~25–30 mm on the side stand."
    elif any(k in m for k in ["ktm", "duke", "rc", "390", "250", "adventure"]):
        if fault_category == "ENGINE_OVERHEAT":
            return f"Model Note ({moto_model}): High-compression KTM liquid-cooled engines run warm in traffic — verify the radiator fan relay kicks in cleanly and coolant is topped to MAX."
        if fault_category in ("BATTERY_DEAD", "BATTERY_WEAK", "ABS_SENSOR_FAULT"):
            return f"Model Note ({moto_model}): KTM FI/ABS ECUs are sensitive to voltage drops below 12.2V during cranking."
    elif any(k in m for k in ["yamaha", "r15", "mt", "fz", "honda", "cb", "bajaj", "dominar", "pulsar", "tvs", "apache"]):
        if fault_category == "CLUTCH_SLIPPING":
            return f"Model Note ({moto_model}): Check clutch cable free-play (2–3 mm at lever) and verify JASO MA2 grade oil was used on the last service."
    return None


def format_diagnostic_reply(
    fault_category: str,
    moto_model: str,
    confidence: float = 1.0,
    odometer_km: Optional[int] = None,
) -> dict:
    """Formats a rich, structured diagnostic response from the Knowledge Base."""
    entry = FAULT_KNOWLEDGE_BASE.get(fault_category)
    if not entry:
        return {
            "reply": (
                f"MotoBuddy AI Mechanic: I need a bit more detail to safely diagnose your {moto_model}.\n\n"
                "Try describing:\n"
                "• Where the sound/feel comes from (starter, engine, clutch, chain, brakes, tyres)\n"
                "• When it happens (cold start, idling, accelerating, braking, high speed)\n"
                "• Any dashboard warning lights, smoke color, or fluid leaks."
            ),
            "isWarning": False,
        }

    is_warning = bool(entry["is_warning"])
    header_prefix = "⚠️ " if is_warning else "🔧 "
    lines: List[str] = [
        f"{header_prefix}{entry['display_name'].upper()} ({moto_model})",
        f"Status: {entry['ride_status']}",
        "",
        entry["summary"],
        "",
        "Probable Causes:",
    ]
    for cause in entry["probable_causes"]:
        lines.append(f"• {cause}")

    lines.append("")
    lines.append("Inspection Steps:")
    for idx, step in enumerate(entry["inspection_steps"], start=1):
        lines.append(f"{idx}. {step}")

    model_note = get_bike_model_note(moto_model, fault_category)
    if model_note:
        lines.append("")
        lines.append(model_note)

    if odometer_km is not None and odometer_km > 0:
        lines.append(f"Odometer Context: Logged at {odometer_km:,} km.")

    lines.append("")
    lines.append(f"Tip: {entry['preventive_tip']}")

    return {
        "reply": "\n".join(lines),
        "isWarning": is_warning,
    }
