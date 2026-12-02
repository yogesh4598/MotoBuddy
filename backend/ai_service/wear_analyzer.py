"""
Computer Vision Wear Inspection & Service Bill Parser helpers for MotoBuddy AI Service.
"""

import json
import os
import re
import urllib.request
from typing import Optional
import numpy as np


def analyze_wear_metrics(
    target: str,
    edge_density: float,
    dark_ratio: float,
    rust_ratio: float,
    center_edge_density: float,
    shoulder_edge_density: float,
    moto_model: str = "Motorcycle",
    image_base64: Optional[str] = None,
) -> dict:
    # Optional Gemini Vision enhancement when key is configured
    api_key = os.environ.get("GEMINI_API_KEY", "").strip()
    if api_key and image_base64:
        try:
            clean_b64 = image_base64.split(",")[-1]
            target_labels = {
                "TYRE": "motorcycle tyre tread",
                "CHAIN": "motorcycle drive chain and sprockets",
                "SPARK_PLUG": "motorcycle spark plug insulator & electrode deposits",
                "BRAKE_DISC_PAD": "motorcycle brake disc rotor and caliper brake pads",
                "FORK_SEAL": "motorcycle front suspension fork stanchion tube & oil seal",
                "DASHBOARD_LIGHT": "motorcycle speedometer instrument cluster warning lights",
            }
            part_label = target_labels.get(target.upper(), "motorcycle component")
            payload = {
                "contents": [{
                    "parts": [
                        {
                            "text": (
                                f"Inspect this {part_label} photo for wear, tread depth or chain rust/dryness. "
                                "Reply ONLY with valid JSON: "
                                "{\"conditionLabel\":\"...\",\"healthScore\":75,\"isWarning\":false,\"findings\":\"...\",\"recommendedAction\":\"...\"}"
                            )
                        },
                        {"inline_data": {"mime_type": "image/jpeg", "data": clean_b64}},
                    ]
                }]
            }
            req = urllib.request.Request(
                f"https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent?key={api_key}",
                data=json.dumps(payload).encode("utf-8"),
                headers={"Content-Type": "application/json"},
                method="POST",
            )
            with urllib.request.urlopen(req, timeout=8) as resp:
                data = json.loads(resp.read().decode("utf-8"))
                raw_text = data["candidates"][0]["content"]["parts"][0]["text"]
                m = re.search(r"\{.*\}", raw_text, re.DOTALL)
                if m:
                    parsed = json.loads(m.group(0))
                    return {
                        "target": target.upper(),
                        "conditionLabel": str(parsed.get("conditionLabel", "INSPECTED")),
                        "healthScore": int(np.clip(parsed.get("healthScore", 70), 10, 99)),
                        "isWarning": bool(parsed.get("isWarning", False)),
                        "findings": str(parsed.get("findings", "")),
                        "recommendedAction": str(parsed.get("recommendedAction", "")),
                        "source": "gemini_vision",
                    }
        except Exception:
            pass

    t = target.upper().strip()
    if t == "TYRE":
        # Center-to-shoulder tread groove ratio detects squared-off commuting tyres
        groove_strength = float(np.clip(edge_density / 18.0, 0.0, 1.35))
        center_ratio = float(center_edge_density / max(shoulder_edge_density, 1.0))
        balance_factor = float(np.clip(center_ratio, 0.45, 1.15))
        score = int(np.clip((groove_strength * 58.0 * balance_factor) + (dark_ratio * 34.0), 18, 96))

        if score >= 72:
            return {
                "target": "TYRE",
                "conditionLabel": "GOOD TREAD",
                "healthScore": score,
                "isWarning": False,
                "findings": f"Strong tread groove contrast ({edge_density:.1f} Sobel index) and balanced center-to-shoulder profile on {moto_model}.",
                "recommendedAction": "Tread looks healthy. Keep cold pressures calibrated weekly (29–33 PSI) and check for embedded stones.",
                "source": "cv_edge_backend",
            }
        elif score >= 48:
            return {
                "target": "TYRE",
                "conditionLabel": "MODERATE WEAR",
                "healthScore": score,
                "isWarning": False,
                "findings": f"Center tread flattening detected (center/shoulder contrast {center_ratio:.2f}x, score {score}%).",
                "recommendedAction": "Wet-grip water channels are thinning. Plan replacement in ~2,000–3,000 km.",
                "source": "cv_edge_backend",
            }
        else:
            return {
                "target": "TYRE",
                "conditionLabel": "REPLACE SOON",
                "healthScore": score,
                "isWarning": True,
                "findings": f"Low tread groove contrast ({edge_density:.1f} Sobel index) indicates worn center strip near wear bars.",
                "recommendedAction": "Inspect physical TWI bars immediately. Replace tyre before touring or riding in wet weather.",
                "source": "cv_edge_backend",
            }
    elif t == "CHAIN":
        rust_pct = int(round(rust_ratio * 100))
        rust_penalty = int(round(rust_ratio * 285.0))
        score = int(np.clip(80 + (edge_density * 0.55) - rust_penalty, 16, 96))

        if rust_pct >= 13 or score < 50:
            return {
                "target": "CHAIN",
                "conditionLabel": "RUST / DRY CHAIN",
                "healthScore": score,
                "isWarning": True,
                "findings": f"Detected ~{rust_pct}% oxidation/rust chromaticity along side plates & dry rollers.",
                "recommendedAction": "Clean chain thoroughly with chain cleaner, scrub surface oxidation, apply heavy lube, and set 25–30mm slack.",
                "source": "cv_hsv_backend",
            }
        elif score < 74:
            return {
                "target": "CHAIN",
                "conditionLabel": "NEEDS LUBRICATION",
                "healthScore": score,
                "isWarning": False,
                "findings": f"Mild surface dryness detected (~{rust_pct}% oxidation tone). Rollers need fresh oil film.",
                "recommendedAction": "Clean and lubricate drive chain within the next 150–250 km.",
                "source": "cv_hsv_backend",
            }
        else:
            return {
                "target": "CHAIN",
                "conditionLabel": "WELL LUBRICATED",
                "healthScore": score,
                "isWarning": False,
                "findings": f"Clean lubricated metallic roller contrast with minimal surface rust (~{rust_pct}%).",
                "recommendedAction": "Chain condition looks healthy. Keep relubing every 500 km or after rain rides.",
                "source": "cv_hsv_backend",
            }
    else:
        # On-device MobileCLIP-S0 ONNX handles SPARK_PLUG / BRAKE_DISC_PAD / FORK_SEAL / DASHBOARD_LIGHT primarily;
        # backend keeps neutral telemetry fallback when Gemini Vision isn't configured.
        rust_pct = int(round(rust_ratio * 100))
        score = int(np.clip(78 - (rust_pct * 2), 25, 92))
        return {
            "target": t,
            "conditionLabel": f"{t} INSPECTED",
            "healthScore": score,
            "isWarning": score < 50,
            "findings": f"Visual surface scan completed on {moto_model} (edge index {edge_density:.1f}, oxidation ~{rust_pct}%).",
            "recommendedAction": "Use the on-device MobileCLIP ONNX verdict or inspect physically before touring.",
            "source": "cv_backend",
        }


def parse_service_bill_text(ocr_text: str, current_odometer: int = 0) -> dict:
    raw = (ocr_text or "").strip()
    lower = raw.lower()

    # 1. Multi-category & Title detection
    rules = [
        (["engine oil", "15w50", "15w-50", "10w40", "10w-40", "10w50", "10w-50", "10w30", "motul", "oil filter", "synthetic oil", "periodic service"], "Engine Oil & Filter Service", "Engine Oil"),
        (["chain", "sprocket", "lube", "tension", "chain slack"], "Chain & Sprocket Service", "Chain Lube"),
        (["brake pad", "brake shoe", "caliper", "dot 4", "dot4", "brake fluid", "disc pad", "rotor", "brakes"], "Brake Pad / Fluid Service", "Brakes"),
        (["air filter", "spark plug", "throttle body", "injector", "ignition", "plug"], "Air Intake & Ignition Tune-up", "Air Filter"),
        (["tyre", "tire", "puncture", "wheel balancing", "tread"], "Tyre / Wheel Service", "Tyres"),
        (["battery", "stator", "rectifier", "fuse", "charging"], "Battery & Electrical Service", "Battery"),
        (["fork seal", "fork oil", "shock", "suspension"], "Suspension / Fork Service", "Suspension"),
    ]
    title = "Workshop Periodic Service"
    category = "General Service"
    matched_items = []
    matched_categories = []
    for kws, t, cat in rules:
        hits = [k for k in kws if k in lower]
        if hits:
            if category == "General Service":
                title = t
                category = cat
            if cat not in matched_categories:
                matched_categories.append(cat)
            matched_items.extend(hits)
    if not matched_categories:
        matched_categories.append("General Service")
    if len(matched_categories) > 1:
        title = f"Multi-Point Workshop Service ({len(matched_categories)} items)"

    # 2. Next / Upcoming service due odometer
    next_due_odo = None
    next_due_patterns = [
        r"(?:next\s*(?:service|oil|due|maintenance)|upcoming\s*(?:service|due)|due\s*(?:at|on|@|km))[\s:.\-]*([0-9][0-9,]{2,6})",
        r"([0-9][0-9,]{2,6})\s*km\s*(?:due|next)",
    ]
    for pat in next_due_patterns:
        m = re.search(pat, lower)
        if m:
            val = int(m.group(1).replace(",", ""))
            if 100 <= val <= 400000:
                next_due_odo = val
                break

    # 3. Extract current/service odometer reading
    odo_km = max(0, int(current_odometer or 0))
    odo_patterns = [
        r"(?:odo|odometer|mileage|km\s*reading|kms?\s*run|present\s*km)[\s:.\-]*([0-9][0-9,]{2,6})",
        r"\b([0-9]{3,6})\s*(?:km|kms)\b",
    ]
    for pat in odo_patterns:
        m = re.search(pat, lower)
        if m:
            val = int(m.group(1).replace(",", ""))
            if 50 <= val <= 400000 and val != next_due_odo:
                odo_km = val
                break

    upcoming_cue = any(k in lower for k in ["upcoming", "next service", "service due", "due at", "reminder", "estimate", "scheduled", "appointment"])
    paid_cue = any(k in lower for k in ["paid", "tax invoice", "cash memo", "receipt", "grand total", "gst"])
    is_upcoming = upcoming_cue and not paid_cue and (next_due_odo is not None or odo_km >= current_odometer)
    if is_upcoming and odo_km == current_odometer and next_due_odo is not None:
        odo_km = next_due_odo

    # 4. Extract Total Cost
    cost_str = ""
    cost_patterns = [
        r"(?:grand\s*total|net\s*amount|total\s*amount|total\s*payable|total|amount)[\s:.\-]*(?:rs\.?|inr|₹)?\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)",
        r"(?:rs\.?|₹)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)",
    ]
    found_amounts = []
    for pat in cost_patterns:
        for m in re.finditer(pat, lower):
            try:
                num = float(m.group(1).replace(",", ""))
                if 50.0 <= num <= 200000.0:
                    found_amounts.append(num)
            except Exception:
                pass
    if found_amounts:
        cost_str = f"₹{int(round(max(found_amounts)))}"

    # 5. Extract Date
    date_match = re.search(
        r"\b(\d{1,2}[/\-.]\d{1,2}[/\-.]\d{2,4}|\d{1,2}\s+(?:jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]*\s+\d{2,4})\b",
        lower,
    )
    date_str = date_match.group(1).title() if date_match else "Today"

    parts_summary = ", ".join(dict.fromkeys(matched_items[:5]))
    notes_parts = ["Upcoming Due Service" if is_upcoming else "Completed Service Bill"]
    if parts_summary:
        notes_parts.append(f"Items: {parts_summary}")
    if cost_str:
        notes_parts.append(f"Total: {cost_str}")
    if next_due_odo is not None and not is_upcoming:
        notes_parts.append(f"Next Due @ {next_due_odo} km")

    res = {
        "title": title,
        "category": category,
        "matchedCategories": matched_categories,
        "isUpcomingService": is_upcoming,
        "date": date_str,
        "odometerKm": odo_km,
        "totalCost": cost_str,
        "notes": " · ".join(notes_parts),
    }
    if next_due_odo is not None:
        res["nextDueOdometerKm"] = next_due_odo
    return res
