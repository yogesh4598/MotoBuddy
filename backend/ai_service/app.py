from fastapi import FastAPI
from pydantic import BaseModel
from typing import Dict, List, Optional
import base64
import importlib
import json
import os
import pickle
import re
import urllib.request

if __package__:
    from .knowledge_base import FAULT_KNOWLEDGE_BASE, format_diagnostic_reply
    from .bike_specs import find_bike_spec, format_specs_reply, is_specs_or_torque_query
else:
    from knowledge_base import FAULT_KNOWLEDGE_BASE, format_diagnostic_reply
    from bike_specs import find_bike_spec, format_specs_reply, is_specs_or_torque_query


def _import_sibling(module_name: str):
    """Import sibling module whether launched as `backend.ai_service.app` or `app`."""
    if __package__:
        return importlib.import_module(f".{module_name}", __package__)
    return importlib.import_module(module_name)

app = FastAPI(title="MotoBuddy AI Mechanic API", version="2.0")


class PredictRequest(BaseModel):
    message: str
    motorcycleModel: str = "Motorcycle"
    odometerKm: Optional[int] = None


class PredictResponse(BaseModel):
    fault: str
    reply: str
    isWarning: bool
    confidence: float


class IdentifyBikeRequest(BaseModel):
    imageBase64: str
    filename: str = ""
    ocrText: str = ""
    visualFeatures: Dict[str, float] = {}


class IdentifyBikeResponse(BaseModel):
    make: str
    model: str
    confidence: float
    source: str
    matchReason: str = ""
    alternatives: List[dict] = []


class VoiceIntentReq(BaseModel):
    text: str
    motorcycleModel: str = "Motorcycle"
    odometerKm: Optional[int] = None


class VoiceIntentResp(BaseModel):
    intent: str
    confidence: float
    spokenAdvice: Optional[str] = None


class AudioAnalyzeReq(BaseModel):
    audioBase64: str
    motorcycleModel: str = "Motorcycle"


class WearInspectReq(BaseModel):
    target: str = "TYRE"
    edgeDensity: float = 0.0
    darkRatio: float = 0.0
    rustRatio: float = 0.0
    centerEdgeDensity: float = 0.0
    shoulderEdgeDensity: float = 0.0
    lumaStdDev: Optional[float] = None
    motorcycleModel: str = "Motorcycle"
    imageBase64: Optional[str] = None


class ParseBillReq(BaseModel):
    ocrText: str = ""
    currentOdometer: int = 0


models_dir = os.path.join(os.path.dirname(__file__), 'saved_models')
try:
    with open(os.path.join(models_dir, 'intent_model.pkl'), 'rb') as f:
        intent_model = pickle.load(f)
    with open(os.path.join(models_dir, 'diagnostic_model.pkl'), 'rb') as f:
        diagnostic_model = pickle.load(f)
    print("Models loaded successfully!")
except Exception as e:
    print(f"Warning: Could not load models. Error: {e}")
    intent_model = None
    diagnostic_model = None

CONFIDENCE_THRESHOLD = 0.38


def generate_response(
    fault_category: str,
    moto_model: str,
    confidence: float = 1.0,
    odometer_km: Optional[int] = None,
) -> dict:
    return format_diagnostic_reply(
        fault_category=fault_category,
        moto_model=moto_model,
        confidence=confidence,
        odometer_km=odometer_km,
    )


@app.get("/health")
async def health():
    return {
        "status": "ok" if (intent_model is not None and diagnostic_model is not None) else "degraded",
        "faultCategories": list(FAULT_KNOWLEDGE_BASE.keys()),
        "totalCategories": len(FAULT_KNOWLEDGE_BASE),
    }


@app.get("/knowledge")
async def get_knowledge_base():
    return {
        "categories": {
            k: {
                "displayName": v["display_name"],
                "severity": v["severity"],
                "rideStatus": v["ride_status"],
                "probableCauses": v["probable_causes"],
                "inspectionSteps": v["inspection_steps"],
                "preventiveTip": v["preventive_tip"],
            }
            for k, v in FAULT_KNOWLEDGE_BASE.items()
        }
    }


@app.get("/specs")
async def get_bike_specs(motorcycleModel: str = "Motorcycle"):
    return find_bike_spec(motorcycleModel)


@app.post("/predict", response_model=PredictResponse)
async def predict_fault(request: PredictRequest):
    if diagnostic_model is None or intent_model is None:
        return PredictResponse(
            fault="UNKNOWN",
            reply="AI Model is not currently loaded on the server.",
            isWarning=True,
            confidence=0.0,
        )

    msg_lower = request.message.lower().strip()
    tokens = re.findall(r"[a-z0-9']+", msg_lower)
    alpha_tokens = [t for t in tokens if re.search(r"[a-z]", t)]
    vowel_tokens = [t for t in alpha_tokens if re.search(r"[aeiouy]", t)]
    short_mech_acronyms = {"abs", "rpm", "efi", "mil", "cct", "oil", "psi", "rr", "tcs", "ecu", "cdi"}

    if len(msg_lower) < 3 or not alpha_tokens or (
        not vowel_tokens and not any(t in short_mech_acronyms for t in alpha_tokens)
    ):
        return PredictResponse(
            fault="UNKNOWN",
            reply=(
                f"MotoBuddy AI: I could not understand that symptom description for your {request.motorcycleModel}. "
                "Please describe a concrete issue such as starting difficulty, brake noise, engine misfire, chain play, or oil/temperature warning lights."
            ),
            isWarning=False,
            confidence=0.0,
        )

    # 0. Per-bike maintenance specs, fluid capacities, tyre PSI & torque lookup
    if is_specs_or_torque_query(request.message):
        other_spec_terms = (
            "spec", "torque", "nm", "oil grade", "oil capacity",
            "chain slack", "spark plug", "brake fluid", "coolant", "battery",
        )
        is_legacy_tyre_unknown = any(
            p in msg_lower for p in ["tyre pressure", "tire pressure", "air pressure"]
        ) and not any(term in msg_lower for term in other_spec_terms)
        return PredictResponse(
            fault="UNKNOWN" if is_legacy_tyre_unknown else "SPECS_LOOKUP",
            reply=format_specs_reply(request.motorcycleModel, request.message),
            isWarning=False,
            confidence=1.0,
        )

    # 1. Non-diagnostic / Unrelated domain guard (without blocking mechanical tyre/exhaust/mileage symptoms)
    unrelated_phrases = [
        "how much does", "how much is", "battery price", "service cost", "good bike to buy",
        "driving license", "recommend a good", "which helmet", "which exhaust", "best for loud sound",
        "how to wash", "insurance", "tell me a joke", "who made you",
        "connect bluetooth", "seat cover", "fog lights", "alloy wheels",
        "good morning", "hello mechanic", "hi motobuddy",
        "order pizza", "weather tomorrow", "cricket score", "stock price", "recipe for",
    ]
    unrelated_exact_words = {"helmet", "insurance", "license", "price", "cost", "buy", "hi", "hello", "joke", "pizza", "song", "movie"}
    indicator_unrelated = ("indicator" in tokens or "blinking" in tokens) and not any(
        k in msg_lower for k in ["oil", "abs", "temp", "heat", "battery", "engine"]
    )

    if (
        any(p in msg_lower for p in unrelated_phrases)
        or any(w in tokens for w in unrelated_exact_words)
        or indicator_unrelated
    ):
        return PredictResponse(
            fault="UNKNOWN",
            reply=(
                f"MotoBuddy AI: I specialize in motorcycle mechanical & electrical fault diagnostics for your {request.motorcycleModel}.\n\n"
                "Describe a physical symptom such as:\n"
                "• Starting or battery clicking issues\n"
                "• Brake squeal, spongy lever, or ABS warning light\n"
                "• Clutch slipping, engine misfire, overheating, or chain noise\n"
                "• Tyre wobble/puncture, fork oil leak, or exhaust smoke"
            ),
            isWarning=False,
            confidence=1.0,
        )

    # 2. Vague Clicking Context Filter
    if "click" in msg_lower:
        starter_keywords = ["start", "ignition", "key", "button", "crank", "dash", "meter", "self", "relay", "solenoid", "battery", "console", "under the seat", "seat"]
        engine_keywords = ["engine", "motor", "running", "idling", "block", "valves", "tapping"]
        wheel_keywords = ["wheel", "chain", "pushing", "moving", "rolling", "sprocket", "swingarm", "coasting"]

        has_starter = any(k in msg_lower for k in starter_keywords)
        has_engine = any(k in msg_lower for k in engine_keywords)
        has_wheel = any(k in msg_lower for k in wheel_keywords)

        if not (has_starter or has_engine or has_wheel):
            return PredictResponse(
                fault="UNKNOWN",
                reply=(
                    "MotoBuddy AI: I need a bit more detail about the clicking noise. Is it:\n"
                    "1. Clicking when pressing the starter button?\n"
                    "2. Clicking/ticking from the engine block while running?\n"
                    "3. Clicking from the drive chain or rear wheel while moving?"
                ),
                isWarning=False,
                confidence=1.0,
            )

    # 3. Ambiguous / Under-specified complaints (< 6 words with no clear symptom anchor)
    ambiguous_phrases = [
        "won't start", "wont start", "not working", "broken", "weird", "fix my bike",
        "doesn't work", "issue", "problem", "help", "brakes are bad", "brakes bad",
    ]
    specific_anchors = [
        "click", "slow", "sluggish", "spongy", "mushy", "soft", "squeal", "squeak", "grind",
        "scrap", "overheat", "hot", "steam", "coolant", "boil", "chain", "slack", "loose",
        "oil", "knock", "tick", "clutch", "slip", "rpm", "misfire", "backfire", "sputter",
        "stall", "bog", "stator", "rectifier", "wobble", "puncture", "bulge", "fork", "abs", "smoke",
    ]
    if len(tokens) <= 6 and any(p in msg_lower for p in ambiguous_phrases) and not any(a in msg_lower for a in specific_anchors):
        return PredictResponse(
            fault="UNKNOWN",
            reply=(
                "MotoBuddy AI: I need a bit more detail to safely diagnose this.\n"
                "For example: where is the sound coming from, does the dashboard dim/reset, "
                "or how does the brake/clutch lever feel?"
            ),
            isWarning=False,
            confidence=1.0,
        )

    # 4. Intent Classifier Model
    intent = intent_model.predict([request.message])[0]
    if intent == "UNRELATED":
        return PredictResponse(
            fault="UNKNOWN",
            reply=(
                f"MotoBuddy AI: I specialize only in motorcycle mechanical fault diagnostics. "
                f"Please describe the physical symptom your {request.motorcycleModel} is experiencing."
            ),
            isWarning=False,
            confidence=1.0,
        )
    if intent == "AMBIGUOUS":
        return PredictResponse(
            fault="UNKNOWN",
            reply=(
                "MotoBuddy AI: Could you share a bit more detail to narrow this down? "
                "For example, mention if there is a warning light, unusual noise, smoke, vibration, or lever feel."
            ),
            isWarning=False,
            confidence=1.0,
        )

    # 5. 16-Class Fault Classification
    probabilities = diagnostic_model.predict_proba([request.message])[0]
    max_prob = float(max(probabilities))
    predicted_class_index = int(probabilities.argmax())
    predicted_class = str(diagnostic_model.classes_[predicted_class_index])

    mech_domain_hints = [
        "bike", "engine", "brake", "clutch", "chain", "oil", "battery", "start", "starter",
        "crank", "tyre", "tire", "wheel", "abs", "fork", "shock", "exhaust", "silencer",
        "smoke", "heat", "overheat", "coolant", "spark", "plug", "fuel", "petrol", "carb",
        "injector", "stator", "rectifier", "rpm", "gear", "wobble", "leak", "click", "noise",
        "sound", "squeal", "grind", "stall", "sputter", "misfire", "mileage", "air filter",
        "choke", "self", "garam", "awaaz", "dhua", "band", "pickup",
    ]
    has_mech_hint = any(h in msg_lower for h in mech_domain_hints)
    if max_prob < CONFIDENCE_THRESHOLD or (not has_mech_hint and max_prob < 0.62):
        final_fault = "UNKNOWN"
    else:
        final_fault = predicted_class

    response_data = generate_response(
        fault_category=final_fault,
        moto_model=request.motorcycleModel,
        confidence=max_prob,
        odometer_km=request.odometerKm,
    )

    return PredictResponse(
        fault=final_fault,
        reply=response_data["reply"],
        isWarning=response_data["isWarning"],
        confidence=round(max_prob, 3),
    )


@app.post("/identify-bike", response_model=IdentifyBikeResponse)
async def identify_bike(request: IdentifyBikeRequest):
    identify_bike_fusion = _import_sibling("bike_recognizer").identify_bike_fusion
    result = identify_bike_fusion(
        image_base64=request.imageBase64,
        filename=request.filename,
        ocr_text=request.ocrText,
        visual_features=request.visualFeatures,
    )
    return IdentifyBikeResponse(**result)


def _build_voice_specs_speech(spec: dict, query: str) -> str:
    q = (query or "").lower()
    title = f"{spec['make']} {spec['model']}"
    torques = spec.get("torques") or []
    axle_nm = torques[0]["torqueNm"] if len(torques) > 0 else "90 Nm"
    drain_nm = torques[1]["torqueNm"] if len(torques) > 1 else "22 Nm"
    parts = []
    if any(k in q for k in ("psi", "tyre", "tire", "air", "pressure", "hawa")):
        parts.append(f"cold tyre pressure is {spec['tyrePsiFront']} PSI front and {spec['tyrePsiRear']} PSI rear")
    if any(k in q for k in ("oil", "grade", "capacity", "lubricant")):
        parts.append(f"engine oil is {spec['oilGrade']} ({spec['oilCapacity']}) every {spec['oilIntervalKm']} km")
    if any(k in q for k in ("chain", "slack")):
        parts.append(f"chain slack is {spec['chainSlackMm']}")
    if any(k in q for k in ("torque", "nm", "axle", "drain")):
        parts.append(f"rear axle nut torque is {axle_nm} and oil drain plug is {drain_nm}")
    if any(k in q for k in ("plug", "spark")):
        parts.append(f"spark plug is {spec['sparkPlug']}")
    if any(k in q for k in ("coolant", "battery", "brake fluid")):
        parts.append(f"brake fluid {spec['brakeFluid']}, cooling {spec['coolant']}, battery {spec['battery']}")
    if parts:
        return f"For your {title}, " + "; ".join(parts) + "."
    return (
        f"{title}: Engine oil {spec['oilGrade']} ({spec['oilCapacity']}), "
        f"cold tyre pressure {spec['tyrePsiFront']}/{spec['tyrePsiRear']} PSI, "
        f"chain slack {spec['chainSlackMm']}, rear axle torque {axle_nm}."
    )


@app.post("/voice-intent", response_model=VoiceIntentResp)
async def handle_voice_intent(req: VoiceIntentReq):
    classify_voice_text = _import_sibling("voice_intent_handler").classify_voice_text
    text = (req.text or "").strip()
    if not text:
        return VoiceIntentResp(intent="UNKNOWN", confidence=0.0)

    intent_name, conf = classify_voice_text(text)

    spoken = None
    if intent_name == "SPECS_LOOKUP":
        spec = find_bike_spec(req.motorcycleModel)
        spoken = _build_voice_specs_speech(spec, text)
    elif intent_name == "FUEL_RANGE":
        spec = find_bike_spec(req.motorcycleModel)
        spoken = f"Calculating tank range and mileage estimates for your {spec['make']} {spec['model']}."
    elif intent_name == "SERVICE_HISTORY":
        spoken = f"Opening service bills and maintenance records for {req.motorcycleModel}."
    elif intent_name == "AI_DIAGNOSTICS":
        spoken = f"Opening AI diagnostic scanners for {req.motorcycleModel}."
    elif intent_name == "ICE_CONTACTS":
        spoken = "Opening your emergency ICE contacts list."
    elif intent_name == "TRIP_HISTORY":
        spoken = "Opening your saved trip history."
    elif intent_name == "MECHANIC_DIAGNOSIS":
        if diagnostic_model is not None:
            probs = diagnostic_model.predict_proba([text])[0]
            mx = float(max(probs))
            idx = int(probs.argmax())
            pred = str(diagnostic_model.classes_[idx])
            if mx >= CONFIDENCE_THRESHOLD and pred in FAULT_KNOWLEDGE_BASE:
                kb = FAULT_KNOWLEDGE_BASE[pred]
                step1 = kb["inspection_steps"][0] if kb.get("inspection_steps") else ""
                spoken = (
                    f"{kb['display_name']} detected for your {req.motorcycleModel}. "
                    f"{kb['ride_status']}. {step1}"
                )
                conf = round(mx, 3)
        if not spoken:
            spoken = f"Routing your symptom to AI Mechanic for {req.motorcycleModel}."

    return VoiceIntentResp(intent=intent_name, confidence=conf, spokenAdvice=spoken)


@app.post("/analyze-engine-audio")
async def analyze_audio_endpoint(req: AudioAnalyzeReq):
    analyze_engine_audio = _import_sibling("audio_analyzer").analyze_engine_audio
    return analyze_engine_audio(req.audioBase64, req.motorcycleModel)


@app.post("/inspect-wear")
async def inspect_wear_endpoint(req: WearInspectReq):
    analyze_wear_metrics = _import_sibling("wear_analyzer").analyze_wear_metrics
    return analyze_wear_metrics(
        target=req.target,
        edge_density=req.edgeDensity,
        dark_ratio=req.darkRatio,
        rust_ratio=req.rustRatio,
        center_edge_density=req.centerEdgeDensity,
        shoulder_edge_density=req.shoulderEdgeDensity,
        moto_model=req.motorcycleModel,
        image_base64=req.imageBase64,
        luma_std_dev=req.lumaStdDev,
    )


@app.post("/parse-service-bill")
async def parse_bill_endpoint(req: ParseBillReq):
    parse_service_bill_text = _import_sibling("wear_analyzer").parse_service_bill_text
    return parse_service_bill_text(req.ocrText, req.currentOdometer)
