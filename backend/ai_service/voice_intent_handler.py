"""
Voice intent classifier for MotoBuddy hands-free riding mode.
Categorizes spoken rider queries into actionable intents.
"""

VOICE_PATTERNS = {
    "EMERGENCY_SOS": ["sos", "emergency", "crash", "accident", "help me", "ambulance"],
    "NEAREST_HOSPITAL": ["hospital", "clinic", "medical", "doctor", "trauma"],
    "NEAREST_PETROL": ["petrol", "fuel pump", "gas station", "refuel", "nearest fuel"],
    "NEAREST_REPAIR": ["repair", "workshop", "service center", "puncture", "mechanic shop"],
    "WEATHER_CHECK": ["weather", "rain", "wind", "temperature", "forecast", "storm"],
    "SCENIC_ROUTES": ["scenic", "curvy", "twisty", "mountain route", "explore route"],
    "TRIP_PLANNING": ["plan trip", "plan a ride", "route selection", "directions to"],
    "FUEL_LOG": ["fuel log", "fuel cost", "mileage tracker", "fuel economy"],
    "BIKE_STATUS": ["bike status", "bike health", "odometer", "maintenance", "service due"],
}

SYMPTOM_WORDS = [
    "brake", "clutch", "chain", "engine", "noise", "smoke",
    "battery", "overheat", "wobble", "tyre", "tire", "abs",
    "fork", "misfire", "stalling", "click", "squeal", "leak",
]


def classify_voice_text(text: str) -> tuple:
    """Returns (intent_string, confidence)."""
    lower = text.lower().strip()
    if not lower:
        return ("UNKNOWN", 0.0)

    # Check emergency first (highest priority)
    if any(k in lower for k in VOICE_PATTERNS["EMERGENCY_SOS"]):
        if any(k in lower for k in VOICE_PATTERNS["NEAREST_HOSPITAL"]):
            return ("NEAREST_HOSPITAL", 0.95)
        return ("EMERGENCY_SOS", 0.98)

    # Fuel: disambiguate log vs pump
    if any(k in lower for k in ["petrol", "fuel", "gas station", "refuel", "pump"]):
        if any(k in lower for k in ["log", "mileage", "cost", "calculator"]):
            return ("FUEL_LOG", 0.90)
        return ("NEAREST_PETROL", 0.94)

    # Check remaining patterns in order
    for intent_name in ["NEAREST_REPAIR", "NEAREST_HOSPITAL", "WEATHER_CHECK",
                        "SCENIC_ROUTES", "TRIP_PLANNING", "FUEL_LOG", "BIKE_STATUS"]:
        if any(k in lower for k in VOICE_PATTERNS[intent_name]):
            return (intent_name, 0.92)

    # Check for mechanical symptom keywords
    if any(kw in lower for kw in SYMPTOM_WORDS):
        return ("MECHANIC_DIAGNOSIS", 0.85)

    return ("UNKNOWN", 0.4)
