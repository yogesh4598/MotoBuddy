"""
Per-motorcycle factory maintenance specifications, fluid capacities, tyre PSI,
chain slack & fastener torque lookup for MotoBuddy AI Mechanic Backend.
"""

from typing import Dict, List, Optional


def _torques(rear_axle: str, drain_plug: str, front_caliper: str, spark_plug: str) -> List[Dict[str, str]]:
    return [
        {"component": "Rear Axle Nut", "torqueNm": rear_axle},
        {"component": "Oil Drain Plug", "torqueNm": drain_plug},
        {"component": "Front Brake Caliper Bolts", "torqueNm": front_caliper},
        {"component": "Spark Plug", "torqueNm": spark_plug},
    ]


BIKE_SPECS: List[dict] = [
    {
        "make": "Royal Enfield",
        "model": "Himalayan 411",
        "oilGrade": "15W-50 JASO MA2 Semi-Synthetic",
        "oilCapacity": "2.0 L (with filter)",
        "oilIntervalKm": 5000,
        "chainSlackMm": "25–30 mm",
        "tyrePsiFront": 25,
        "tyrePsiRear": 32,
        "brakeFluid": "DOT 4",
        "sparkPlug": "NGK CR8E (0.7–0.8 mm)",
        "coolant": "Air + Oil Cooler",
        "battery": "12V 8Ah MF",
        "torques": _torques("75 Nm", "25 Nm", "30 Nm", "15 Nm"),
        "note": "Keep oil cooler fins mud-free and protect under-seat relays & side-stand switch after wet trails.",
        "aliases": ["himalayan 411", "himalayan", "ls410", "scram 411"],
    },
    {
        "make": "Royal Enfield",
        "model": "Himalayan 450",
        "oilGrade": "10W-40 JASO MA2 Full Synthetic",
        "oilCapacity": "2.4 L",
        "oilIntervalKm": 5000,
        "chainSlackMm": "30–35 mm",
        "tyrePsiFront": 32,
        "tyrePsiRear": 32,
        "brakeFluid": "DOT 4",
        "sparkPlug": "NGK LKAR8A-9 (0.8–0.9 mm)",
        "coolant": "1.1 L Ethylene Glycol 50:50",
        "battery": "12V 8Ah MF",
        "torques": _torques("90 Nm", "20 Nm", "32 Nm", "12 Nm"),
        "note": "Sherpa 450 liquid-cooled engine runs tight clearances; keep expansion tank between MIN–MAX.",
        "aliases": ["himalayan 450", "sherpa 450"],
    },
    {
        "make": "Royal Enfield",
        "model": "Classic 350",
        "oilGrade": "15W-50 JASO MA2 Semi-Synthetic",
        "oilCapacity": "1.7 L",
        "oilIntervalKm": 5000,
        "chainSlackMm": "25–30 mm",
        "tyrePsiFront": 32,
        "tyrePsiRear": 34,
        "brakeFluid": "DOT 4",
        "sparkPlug": "Bosch/NGK 12mm (0.7–0.8 mm)",
        "coolant": "Air + Oil Cooled",
        "battery": "12V 8Ah MF",
        "torques": _torques("70 Nm", "25 Nm", "30 Nm", "15 Nm"),
        "note": "Check oil sight glass upright 3 min after warm shutdown; inspect under-seat starter relays periodically.",
        "aliases": ["classic 350", "classic", "meteor 350", "hunter 350", "bullet 350", "royal enfield"],
    },
    {
        "make": "Royal Enfield",
        "model": "Interceptor 650",
        "oilGrade": "10W-50 JASO MA2 Full Synthetic",
        "oilCapacity": "3.1 L",
        "oilIntervalKm": 5000,
        "chainSlackMm": "20–30 mm",
        "tyrePsiFront": 32,
        "tyrePsiRear": 36,
        "brakeFluid": "DOT 4",
        "sparkPlug": "NGK CR8E Twin (0.7–0.8 mm)",
        "coolant": "Air + Twin Oil Cooler",
        "battery": "12V 12Ah AGM",
        "torques": _torques("90 Nm", "25 Nm", "35 Nm", "15 Nm"),
        "note": "Use strictly 10W-50 JASO MA2 synthetic and inspect RR regulator connector before tours.",
        "aliases": ["interceptor 650", "interceptor", "continental gt", "gt 650"],
    },
    {
        "make": "KTM",
        "model": "Duke 390",
        "oilGrade": "15W-50 JASO MA2 Full Synthetic",
        "oilCapacity": "1.7 L",
        "oilIntervalKm": 5000,
        "chainSlackMm": "30–35 mm",
        "tyrePsiFront": 29,
        "tyrePsiRear": 32,
        "brakeFluid": "DOT 4",
        "sparkPlug": "NGK LKAR8A-9 (0.8 mm)",
        "coolant": "1.2 L OAT Coolant",
        "battery": "12V 8Ah AGM (ECU sensitive <12.2V)",
        "torques": _torques("90 Nm", "20 Nm", "45 Nm", "12 Nm"),
        "note": "Clean both oil strainer screens every oil change and ensure radiator fan engages cleanly in traffic.",
        "aliases": ["duke 390", "rc 390", "390 adventure", "duke 200", "ktm"],
    },
    {
        "make": "Yamaha",
        "model": "R15 V4",
        "oilGrade": "10W-40 JASO MA2 Full Synthetic",
        "oilCapacity": "1.0 L",
        "oilIntervalKm": 4000,
        "chainSlackMm": "30–40 mm",
        "tyrePsiFront": 29,
        "tyrePsiRear": 33,
        "brakeFluid": "DOT 4",
        "sparkPlug": "NGK CPR8EA-9 (0.8–0.9 mm)",
        "coolant": "0.85 L Ethylene Glycol",
        "battery": "12V 5Ah VRLA",
        "torques": _torques("85 Nm", "20 Nm", "35 Nm", "13 Nm"),
        "note": "1.0 L sump capacity — check oil window weekly if riding at sustained high RPM.",
        "aliases": ["r15", "mt-15", "mt15", "fz-s", "fzs", "yamaha"],
    },
    {
        "make": "Honda",
        "model": "H'ness CB350",
        "oilGrade": "10W-30 JASO MA2 Synthetic Blend",
        "oilCapacity": "2.0 L",
        "oilIntervalKm": 6000,
        "chainSlackMm": "25–35 mm",
        "tyrePsiFront": 29,
        "tyrePsiRear": 36,
        "brakeFluid": "DOT 4",
        "sparkPlug": "NGK CPR7EA-9 (0.8–0.9 mm)",
        "coolant": "Air Cooled",
        "battery": "12V 6Ah MF",
        "torques": _torques("88 Nm", "24 Nm", "30 Nm", "16 Nm"),
        "note": "Requires thin 10W-30 MA2 oil for crisp slipper-clutch & HSTC traction response.",
        "aliases": ["cb350", "h'ness", "cb300", "cbr", "honda"],
    },
    {
        "make": "Bajaj",
        "model": "Dominar 400",
        "oilGrade": "10W-50 JASO MA2 Full Synthetic",
        "oilCapacity": "1.75 L",
        "oilIntervalKm": 5000,
        "chainSlackMm": "25–30 mm",
        "tyrePsiFront": 29,
        "tyrePsiRear": 32,
        "brakeFluid": "DOT 4",
        "sparkPlug": "NGK LKAR8A-9 + Twin Side Plugs (0.8 mm)",
        "coolant": "1.1 L Glycol Coolant",
        "battery": "12V 8Ah VRLA",
        "torques": _torques("90 Nm", "22 Nm", "40 Nm", "14 Nm"),
        "note": "Keep triple-spark plug boots waterproofed and inspect rear cush-drive rubbers at tire changes.",
        "aliases": ["dominar", "pulsar", "ns200", "bajaj"],
    },
    {
        "make": "TVS",
        "model": "Apache RR 310",
        "oilGrade": "10W-50 JASO MA2 Full Synthetic",
        "oilCapacity": "1.7 L",
        "oilIntervalKm": 5000,
        "chainSlackMm": "30–35 mm",
        "tyrePsiFront": 29,
        "tyrePsiRear": 32,
        "brakeFluid": "DOT 4",
        "sparkPlug": "NGK LMAR9D-J (0.7–0.8 mm)",
        "coolant": "1.1 L Ethylene Glycol",
        "battery": "12V 8Ah MF",
        "torques": _torques("100 Nm", "20 Nm", "35 Nm", "12 Nm"),
        "note": "Reverse-inclined engine runs cleanest on 10W-50 full synthetic.",
        "aliases": ["rr 310", "rr310", "apache", "tvs", "g 310", "g310"],
    },
    {
        "make": "Triumph",
        "model": "Speed 400",
        "oilGrade": "10W-50 JASO MA2 Full Synthetic",
        "oilCapacity": "2.1 L",
        "oilIntervalKm": 8000,
        "chainSlackMm": "30–35 mm",
        "tyrePsiFront": 29,
        "tyrePsiRear": 33,
        "brakeFluid": "DOT 4",
        "sparkPlug": "NGK LKAR8A-9 (0.8–0.9 mm)",
        "coolant": "1.1 L OAT Coolant",
        "battery": "12V 8Ah MF",
        "torques": _torques("95 Nm", "25 Nm", "40 Nm", "12 Nm"),
        "note": "Check 43mm USD fork dust wipers & ByBre caliper pads every 3,000 km.",
        "aliases": ["speed 400", "scrambler 400", "triumph"],
    },
    {
        "make": "Hero",
        "model": "Xpulse 200",
        "oilGrade": "10W-30 JASO MA",
        "oilCapacity": "1.2 L",
        "oilIntervalKm": 3500,
        "chainSlackMm": "25–35 mm",
        "tyrePsiFront": 25,
        "tyrePsiRear": 33,
        "brakeFluid": "DOT 4",
        "sparkPlug": "NGK CPR8EA-9 (0.8–0.9 mm)",
        "coolant": "Air + Oil Cooler",
        "battery": "12V 4Ah MF",
        "torques": _torques("68 Nm", "24 Nm", "30 Nm", "16 Nm"),
        "note": "Trail riding dust fills airbox & fork wipers fast — clean after off-road loops.",
        "aliases": ["xpulse", "hero"],
    },
    {
        "make": "Kawasaki",
        "model": "Ninja 300",
        "oilGrade": "10W-40 JASO MA2 Full Synthetic",
        "oilCapacity": "2.2 L",
        "oilIntervalKm": 6000,
        "chainSlackMm": "20–30 mm",
        "tyrePsiFront": 29,
        "tyrePsiRear": 32,
        "brakeFluid": "DOT 4",
        "sparkPlug": "NGK CR8E Twin (0.7–0.8 mm)",
        "coolant": "1.2 L Silicate-Free Coolant",
        "battery": "12V 8Ah AGM",
        "torques": _torques("98 Nm", "29 Nm", "25 Nm", "13 Nm"),
        "note": "Inspect slipper clutch free-play (2–3 mm) and keep twin plug caps moisture-free.",
        "aliases": ["ninja", "kawasaki"],
    },
    {
        "make": "Suzuki",
        "model": "Gixxer SF 250",
        "oilGrade": "10W-40 JASO MA2 Full Synthetic",
        "oilCapacity": "1.2 L",
        "oilIntervalKm": 4000,
        "chainSlackMm": "20–30 mm",
        "tyrePsiFront": 29,
        "tyrePsiRear": 33,
        "brakeFluid": "DOT 4",
        "sparkPlug": "NGK LMAR8A-9 (0.8–0.9 mm)",
        "coolant": "SOCS Oil Cooled",
        "battery": "12V 6Ah MF",
        "torques": _torques("65 Nm", "23 Nm", "25 Nm", "11 Nm"),
        "note": "SOCS oil cooler uses engine oil directly for head cooling — keep drain intervals sharp.",
        "aliases": ["gixxer", "suzuki"],
    },
    {
        "make": "Hero",
        "model": "Splendor Plus",
        "oilGrade": "10W-30 JASO MA2",
        "oilCapacity": "0.9 L",
        "oilIntervalKm": 3000,
        "chainSlackMm": "25–30 mm",
        "tyrePsiFront": 25,
        "tyrePsiRear": 36,
        "brakeFluid": "Drum / IBS",
        "sparkPlug": "NGK CPR7EA-9 (0.6–0.7 mm)",
        "coolant": "Air Cooled",
        "battery": "12V 3Ah / 4Ah MF",
        "torques": _torques("54 Nm", "24 Nm", "25 Nm", "12 Nm"),
        "note": "Clean the centrifugal oil filter screen every 12,000 km and keep the enclosed chain guard lubricated.",
        "aliases": ["splendor plus", "splendor", "super splendor", "hf deluxe"],
    },
    {
        "make": "Honda",
        "model": "Shine 125",
        "oilGrade": "10W-30 JASO MA2",
        "oilCapacity": "0.8 L",
        "oilIntervalKm": 4000,
        "chainSlackMm": "25–35 mm",
        "tyrePsiFront": 25,
        "tyrePsiRear": 36,
        "brakeFluid": "DOT 3 / DOT 4",
        "sparkPlug": "NGK CPR8EA-9 (0.8–0.9 mm)",
        "coolant": "Air Cooled (eSP)",
        "battery": "12V 4Ah MF",
        "torques": _torques("59 Nm", "24 Nm", "30 Nm", "16 Nm"),
        "note": "Honda eSP engines take 0.8 L; check dipstick unscrewed per manual.",
        "aliases": ["shine 125", "shine", "sp 125", "sp125", "unicorn"],
    },
    {
        "make": "Honda",
        "model": "Activa 6G",
        "oilGrade": "10W-30 JASO MB (Scooter)",
        "oilCapacity": "0.65 L",
        "oilIntervalKm": 4000,
        "chainSlackMm": "CVT V-Belt (8,000 km)",
        "tyrePsiFront": 22,
        "tyrePsiRear": 36,
        "brakeFluid": "Drum / CBS",
        "sparkPlug": "NGK MR7C-9N (0.8–0.9 mm)",
        "coolant": "Forced Air Cooled",
        "battery": "12V 4Ah MF",
        "torques": _torques("118 Nm", "24 Nm", "25 Nm", "16 Nm"),
        "note": "Always use JASO MB scooter oil and change CVT final-drive gear oil (120 ml) every 2nd service.",
        "aliases": ["activa 6g", "activa 125", "activa", "dio", "grazia"],
    },
    {
        "make": "Bajaj",
        "model": "Pulsar 150",
        "oilGrade": "20W-50 JASO MA2",
        "oilCapacity": "1.0 L",
        "oilIntervalKm": 5000,
        "chainSlackMm": "20–30 mm",
        "tyrePsiFront": 25,
        "tyrePsiRear": 32,
        "brakeFluid": "DOT 4",
        "sparkPlug": "Twin Spark RG4HC (0.7–0.8 mm)",
        "coolant": "Air Cooled (DTS-i)",
        "battery": "12V 5Ah / 8Ah MF",
        "torques": _torques("70 Nm", "22 Nm", "28 Nm", "14 Nm"),
        "note": "Inspect both DTS-i spark plugs together and clean the foam air filter element every 5,000 km.",
        "aliases": ["pulsar 150", "pulsar 125", "pulsar n160", "n160", "220f", "platina"],
    },
    {
        "make": "TVS",
        "model": "Raider 125",
        "oilGrade": "10W-30 JASO MA2",
        "oilCapacity": "1.0 L",
        "oilIntervalKm": 4000,
        "chainSlackMm": "25–30 mm",
        "tyrePsiFront": 25,
        "tyrePsiRear": 32,
        "brakeFluid": "DOT 3 / DOT 4",
        "sparkPlug": "NGK CPR7EA-9 (0.7–0.8 mm)",
        "coolant": "Air + Oil Cooled",
        "battery": "12V 4Ah MF",
        "torques": _torques("65 Nm", "20 Nm", "28 Nm", "14 Nm"),
        "note": "Keep the oil-cooler duct clear and maintain 25–30 mm chain slack.",
        "aliases": ["raider 125", "raider", "radeon", "star city"],
    },
    {
        "make": "TVS",
        "model": "Apache RTR 160 4V",
        "oilGrade": "10W-30 JASO MA2 Synthetic",
        "oilCapacity": "1.2 L",
        "oilIntervalKm": 4000,
        "chainSlackMm": "25–30 mm",
        "tyrePsiFront": 25,
        "tyrePsiRear": 32,
        "brakeFluid": "DOT 4",
        "sparkPlug": "Bosch UR4KE (0.7–0.8 mm)",
        "coolant": "Oil Cooled (O3C)",
        "battery": "12V 6Ah MF",
        "torques": _torques("75 Nm", "20 Nm", "30 Nm", "14 Nm"),
        "note": "Oil-cooled 4V head runs warm in city traffic; stick to 4,000 km synthetic oil changes.",
        "aliases": ["rtr 160", "apache 160", "rtr 160 4v"],
    },
    {
        "make": "TVS",
        "model": "Ntorq 125",
        "oilGrade": "10W-30 JASO MB (Scooter)",
        "oilCapacity": "0.75 L",
        "oilIntervalKm": 4000,
        "chainSlackMm": "CVT V-Belt (8,000 km)",
        "tyrePsiFront": 24,
        "tyrePsiRear": 36,
        "brakeFluid": "DOT 3 / DOT 4",
        "sparkPlug": "NGK CR7HSA (0.7 mm)",
        "coolant": "Forced Air Cooled",
        "battery": "12V 4Ah MF",
        "torques": _torques("110 Nm", "20 Nm", "28 Nm", "14 Nm"),
        "note": "Clean CVT variator rollers & belt dust every 8,000 km to prevent launch shudder.",
        "aliases": ["ntorq 125", "ntorq", "jupiter", "jupiter 125"],
    },
    {
        "make": "Suzuki",
        "model": "Access 125",
        "oilGrade": "10W-30 / 10W-40 JASO MB",
        "oilCapacity": "0.70 L",
        "oilIntervalKm": 4000,
        "chainSlackMm": "CVT V-Belt (8,000 km)",
        "tyrePsiFront": 22,
        "tyrePsiRear": 36,
        "brakeFluid": "DOT 4",
        "sparkPlug": "NGK CR7HSA (0.6–0.7 mm)",
        "coolant": "Forced Air Cooled (SEP)",
        "battery": "12V 4Ah MF",
        "torques": _torques("115 Nm", "23 Nm", "26 Nm", "14 Nm"),
        "note": "Use JASO MB low-friction scooter oil and inspect the paper air filter early in dusty commutes.",
        "aliases": ["access 125", "access", "burgman", "avenis"],
    },
    {
        "make": "Aprilia",
        "model": "RS 457",
        "oilGrade": "10W-50 JASO MA2 Full Synthetic",
        "oilCapacity": "2.2 L",
        "oilIntervalKm": 6000,
        "chainSlackMm": "25–30 mm",
        "tyrePsiFront": 32,
        "tyrePsiRear": 36,
        "brakeFluid": "DOT 4",
        "sparkPlug": "NGK MR9E-9 Twin (0.7–0.8 mm)",
        "coolant": "1.4 L OAT Red Coolant",
        "battery": "12V 8Ah MF",
        "torques": _torques("100 Nm", "25 Nm", "35 Nm", "12 Nm"),
        "note": "Parallel-twin 457cc high-revving engine; use 10W-50 full synthetic and inspect sintered pads.",
        "aliases": ["rs 457", "rs457", "tuono 457", "aprilia"],
    },
    {
        "make": "Aprilia",
        "model": "SR 160",
        "oilGrade": "5W-40 / 10W-40 JASO MB Full Synthetic",
        "oilCapacity": "0.85 L",
        "oilIntervalKm": 3000,
        "chainSlackMm": "CVT V-Belt (6,000 km)",
        "tyrePsiFront": 26,
        "tyrePsiRear": 36,
        "brakeFluid": "DOT 4",
        "sparkPlug": "NGK CR7E (0.7–0.8 mm)",
        "coolant": "Forced Air Cooled",
        "battery": "12V 5Ah MF",
        "torques": _torques("115 Nm", "22 Nm", "28 Nm", "14 Nm"),
        "note": "14-inch sporty scooter wheels benefit from strict cold PSI checks (26/36 PSI) and 3,000 km oil changes.",
        "aliases": ["sr 160", "sr160", "sr 125", "sxr 160"],
    },
]

DEFAULT_SPEC: dict = {
    "make": "Motorcycle",
    "model": "Standard Street / Tourer",
    "oilGrade": "10W-40 / 15W-50 JASO MA2",
    "oilCapacity": "1.4–2.0 L",
    "oilIntervalKm": 4000,
    "chainSlackMm": "25–35 mm",
    "tyrePsiFront": 29,
    "tyrePsiRear": 33,
    "brakeFluid": "DOT 4",
    "sparkPlug": "NGK Resistor Plug (0.7–0.8 mm)",
    "coolant": "Check Expansion Tank MIN–MAX (Liquid Cooled)",
    "battery": "12V MF (12.6V rest / 13.8–14.5V @ 3k RPM)",
    "torques": _torques("80 Nm", "22 Nm", "32 Nm", "14 Nm"),
    "note": "Check cold tyre pressure weekly, keep chain slack 25–35 mm, and use JASO MA2 motorcycle oil.",
}


def find_bike_spec(moto_model: str) -> dict:
    hay = (moto_model or "").lower().strip()
    if not hay:
        return DEFAULT_SPEC
    for spec in BIKE_SPECS:
        if spec["model"].lower() in hay or hay == f"{spec['make']} {spec['model']}".lower():
            return spec
    best_spec: Optional[dict] = None
    best_len = 0
    for spec in BIKE_SPECS:
        for alias in spec.get("aliases", []):
            if alias in hay and len(alias) > best_len:
                best_spec = spec
                best_len = len(alias)
    return best_spec or DEFAULT_SPEC


def is_specs_or_torque_query(msg: str) -> bool:
    lower = (msg or "").lower()
    symptom_cues = [
        "drop", "dropping", "low", "flat", "puncture", "leak", "leaking",
        "wobbl", "bulge", "los", "loose", "slack", "rattle", "slap",
        "noise", "sound", "problem", "issue", "fail", "bad", "weak",
    ]
    # Pure spec/torque lookup only when user isn't reporting an active breakdown/leak/drop
    if any(cue in lower for cue in symptom_cues) and not any(
        s in lower for s in ["torque", "nm", "spec", "specs", "grade", "capacity", "recommend"]
    ):
        return False
    triggers = [
        "spec", "specs", "torque", "nm", "oil grade", "which oil", "oil capacity",
        "chain slack", "tyre pressure", "tire pressure", "air pressure", "psi",
        "spark plug gap", "plug gap", "which spark plug", "brake fluid type",
        "coolant spec", "battery spec", "drain plug", "axle nut",
    ]
    return any(t in lower for t in triggers)


def format_specs_reply(moto_model: str, query: str = "") -> str:
    spec = find_bike_spec(moto_model)
    lines = [
        f"📋 FACTORY SPECS & TORQUE LOOKUP ({moto_model})",
        f"• Engine Oil: {spec['oilGrade']} ({spec['oilCapacity']}) every {spec['oilIntervalKm']} km",
        f"• Chain Slack: {spec['chainSlackMm']}",
        f"• Cold Tyre Pressure: {spec['tyrePsiFront']} PSI Front / {spec['tyrePsiRear']} PSI Rear",
        f"• Brake Fluid: {spec['brakeFluid']}",
        f"• Spark Plug: {spec['sparkPlug']}",
        f"• Cooling: {spec['coolant']}",
        f"• Battery: {spec['battery']}",
        "",
        "Key Torque Values:",
    ]
    for t in spec["torques"]:
        lines.append(f"• {t['component']}: {t['torqueNm']}")
    lines.append("")
    lines.append(f"Note: {spec['note']}")
    return "\n".join(lines)


def get_fault_spec_note(moto_model: str, fault_category: str) -> Optional[str]:
    spec = find_bike_spec(moto_model)
    t_map = {t["component"]: t["torqueNm"] for t in spec["torques"]}
    if fault_category in ("OIL_LOW", "ENGINE_OVERHEAT"):
        return f"Factory Spec ({moto_model}): Oil {spec['oilGrade']} ({spec['oilCapacity']}) · Cooling: {spec['coolant']} · Drain Plug: {t_map.get('Oil Drain Plug', '25 Nm')}."
    if fault_category == "CHAIN_SLACK":
        return f"Factory Spec ({moto_model}): Target Chain Slack {spec['chainSlackMm']} · Rear Axle Nut Torque: {t_map.get('Rear Axle Nut', '75 Nm')}."
    if fault_category in ("BRAKES_FLUID_LOW", "BRAKES_PADS_WORN"):
        return f"Factory Spec ({moto_model}): Brake Fluid {spec['brakeFluid']} · Caliper Bolts Torque: {t_map.get('Front Brake Caliper Bolts', '30 Nm')}."
    if fault_category == "TYRE_WHEEL_HAZARD":
        return f"Factory Spec ({moto_model}): Cold Tyre Pressure {spec['tyrePsiFront']} PSI Front / {spec['tyrePsiRear']} PSI Rear · Rear Axle Nut: {t_map.get('Rear Axle Nut', '75 Nm')}."
    if fault_category == "SPARK_IGNITION_MISFIRE":
        return f"Factory Spec ({moto_model}): {spec['sparkPlug']} · Spark Plug Torque: {t_map.get('Spark Plug', '14 Nm')}."
    if fault_category in ("BATTERY_DEAD", "BATTERY_WEAK", "CHARGING_STATOR_FAULT", "ABS_SENSOR_FAULT"):
        return f"Factory Spec ({moto_model}): Battery {spec['battery']}. {spec['note']}"
    return None
