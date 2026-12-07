"""
Hybrid Voice Intent Classifier for MotoBuddy hands-free riding mode.
Fuses safety-critical deterministic rules with the trained scikit-learn
TF-IDF LogisticRegression classifier (`voice_intent_model.pkl`).
"""

import os
import pickle

if __package__:
    from .bike_specs import is_specs_or_torque_query
else:
    from bike_specs import is_specs_or_torque_query

VOICE_PATTERNS = {
    "ICE_CONTACTS": ["emergency contact", "ice contact", "family contact", "sos contact"],
    "EMERGENCY_SOS": ["sos", "emergency", "crash", "accident", "help me", "ambulance", "dial 112"],
    "NEAREST_HOSPITAL": ["hospital", "clinic", "medical", "doctor", "trauma"],
    "NEAREST_PETROL": ["petrol", "fuel pump", "gas station", "refuel", "nearest fuel", "petrol bunk", "petrol pump"],
    "NEAREST_REPAIR": ["repair", "workshop", "service center", "puncture", "mechanic shop", "bike garage"],
    "WEATHER_CHECK": ["weather", "rain", "wind", "temperature", "forecast", "storm"],
    "SCENIC_ROUTES": ["scenic", "curvy", "twisty", "mountain route", "explore route", "ghat"],
    "TOURIST_PLACES": ["viewpoint", "waterfall", "tourist", "pit stop", "sightseeing"],
    "DOCUMENTS": ["document", "license", "insurance", "puc", "registration", "rc ", "vehicle papers"],
    "SERVICE_HISTORY": ["service history", "service bill", "maintenance log", "maintenance record", "service record", "logbook", "past service"],
    "AI_DIAGNOSTICS": ["scan wear", "wear scan", "inspect wear", "engine sound", "audio scan", "acoustic", "scan bill", "bill parser", "identify bike", "bike photo", "ai hub", "ai suite", "diagnostics"],
    "TRIP_HISTORY": ["trip history", "past ride", "saved trip", "previous ride", "ride history"],
    "TRIP_PLANNING": ["plan trip", "plan a ride", "route selection", "directions to", "route planner"],
    "LIVE_RIDE": ["start ride", "live ride", "track ride", "track my ride", "speedometer", "start tracking"],
    "FUEL_RANGE": ["tank range", "fuel range", "how far can i", "remaining range", "full tank range", "mileage of my bike"],
    "FUEL_LOG": ["fuel log", "fuel cost", "mileage tracker", "fuel economy", "petrol budget"],
    "BIKE_STATUS": ["bike status", "bike health", "odometer", "maintenance", "service due"],
}

SPECS_EXTRA_CUES = [
    "which oil", "what oil", "how much oil", "engine oil grade", "oil interval",
    "which coolant", "coolant type", "what battery", "battery voltage",
    "tyre hawa", "air in tyre", "how much air",
]

SYMPTOM_WORDS = [
    "brake", "clutch", "chain", "engine", "noise", "smoke",
    "battery", "overheat", "wobble", "tyre", "tire", "abs",
    "fork", "misfire", "stalling", "click", "squeal", "leak",
]


_VOICE_MODEL = None
_MODEL_PATH = os.path.join(os.path.dirname(__file__), "saved_models", "voice_intent_model.pkl")


def _get_voice_model():
    global _VOICE_MODEL
    if _VOICE_MODEL is False:
        return None
    if _VOICE_MODEL is None:
        if os.path.exists(_MODEL_PATH):
            try:
                with open(_MODEL_PATH, "rb") as f:
                    _VOICE_MODEL = pickle.load(f)
            except Exception:
                _VOICE_MODEL = False
        else:
            _VOICE_MODEL = False
    return _VOICE_MODEL if _VOICE_MODEL else None


def reload_voice_model() -> None:
    global _VOICE_MODEL
    _VOICE_MODEL = None
    _get_voice_model()


def classify_voice_text(text: str) -> tuple:
    """Returns (intent_string, confidence)."""
    lower = (text or "").lower().strip()
    if not lower:
        return ("UNKNOWN", 0.0)

    # 0. Emergency contacts before generic SOS
    if any(k in lower for k in VOICE_PATTERNS["ICE_CONTACTS"]):
        return ("ICE_CONTACTS", 0.95)

    # 1. Safety-critical emergency rules always win
    if any(k in lower for k in VOICE_PATTERNS["EMERGENCY_SOS"]):
        if any(k in lower for k in VOICE_PATTERNS["NEAREST_HOSPITAL"]):
            return ("NEAREST_HOSPITAL", 0.96)
        return ("EMERGENCY_SOS", 0.98)

    # 1b. Factory maintenance specs & torque Q&A (before symptom fallback)
    if is_specs_or_torque_query(lower) or any(c in lower for c in SPECS_EXTRA_CUES):
        return ("SPECS_LOOKUP", 0.94)

    # 1c. High-precision cockpit feature triggers
    for exact_intent in ["LIVE_RIDE", "FUEL_RANGE", "SERVICE_HISTORY", "AI_DIAGNOSTICS", "TRIP_HISTORY"]:
        if any(k in lower for k in VOICE_PATTERNS[exact_intent]):
            return (exact_intent, 0.93)

    if any(k in lower for k in ["petrol", "fuel", "gas station", "refuel", "pump"]):
        if any(k in lower for k in ["log", "mileage", "cost", "calculator", "budget", "economy"]):
            return ("FUEL_LOG", 0.91)
        if any(k in lower for k in ["nearest", "closest", "nearby", "pump", "bunk", "station", "fill"]):
            return ("NEAREST_PETROL", 0.94)

    # 2. Trained ML Voice Intent Classifier over TF-IDF n-grams
    model = _get_voice_model()
    if model is not None:
        probs = model.predict_proba([lower])[0]
        idx = int(probs.argmax())
        ml_intent = str(model.classes_[idx])
        ml_conf = float(probs[idx])
        if ml_intent == "MECHANIC_DIAGNOSIS":
            if ml_conf >= 0.58 or any(kw in lower for kw in SYMPTOM_WORDS):
                return (ml_intent, round(ml_conf, 3))
        elif ml_conf >= 0.44:
            return (ml_intent, round(ml_conf, 3))

    # 3. Deterministic fallback rules
    for intent_name in [
        "NEAREST_REPAIR",
        "NEAREST_HOSPITAL",
        "WEATHER_CHECK",
        "SCENIC_ROUTES",
        "TOURIST_PLACES",
        "DOCUMENTS",
        "TRIP_PLANNING",
        "FUEL_LOG",
        "BIKE_STATUS",
    ]:
        if any(k in lower for k in VOICE_PATTERNS[intent_name]):
            return (intent_name, 0.90)

    if any(kw in lower for kw in SYMPTOM_WORDS):
        return ("MECHANIC_DIAGNOSIS", 0.85)

    return ("UNKNOWN", 0.40)
