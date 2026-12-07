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
    luma_std_dev: Optional[float] = None,
) -> dict:
    # Strict pre-flight quality gate so blank/pitch-black/blown-out shots never score as healthy parts
    if (
        (luma_std_dev is not None and luma_std_dev < 8.5)
        or edge_density < 2.2
        or (edge_density < 3.6 and (dark_ratio > 0.96 or dark_ratio < 0.01))
    ):
        return {
            "target": target.upper(),
            "conditionLabel": "POOR IMAGE QUALITY — RETAKE PHOTO",
            "healthScore": 0,
            "isWarning": True,
            "findings": (
                f"Captured photo lacks surface detail or proper exposure "
                f"(Sobel edge index {edge_density:.1f}, dark area {int(round(dark_ratio * 100))}%)."
            ),
            "recommendedAction": "Capture a sharp, evenly lit close-up of the actual motorcycle part before saving or acting on a diagnosis.",
            "source": "quality_gate",
        }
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
    elif t == "SPARK_PLUG":
        # Dark ratio gauges heavy black carbon fouling; oxidation rust gauges lean/ash overheating
        carbon_pct = int(round(dark_ratio * 100))
        rust_pct = int(round(rust_ratio * 100))
        if dark_ratio >= 0.62:
            score = int(np.clip(44 - (carbon_pct - 62), 18, 45))
            return {
                "target": "SPARK_PLUG",
                "conditionLabel": "CARBON FOULED",
                "healthScore": score,
                "isWarning": True,
                "findings": f"Heavy dark soot signature ({carbon_pct}% dark pixel density) on electrode tip of {moto_model}, indicating rich air-fuel mix or clogged air filter.",
                "recommendedAction": "Clean/replace spark plug, inspect gap (0.7–0.8 mm), and check air filter blockage.",
                "source": "cv_edge_backend",
            }
        elif rust_pct >= 18:
            score = int(np.clip(58 - rust_pct, 25, 62))
            return {
                "target": "SPARK_PLUG",
                "conditionLabel": "ASH / OXIDE DEPOSITS",
                "healthScore": score,
                "isWarning": True,
                "findings": f"Elevated crusty warm/amber deposits (~{rust_pct}% oxidation ratio) near insulator nose.",
                "recommendedAction": "Replace spark plug on schedule and check engine cooling / lean fueling.",
                "source": "cv_hsv_backend",
            }
        else:
            score = int(np.clip(88 - int(carbon_pct * 0.25), 68, 95))
            return {
                "target": "SPARK_PLUG",
                "conditionLabel": "HEALTHY COMBUSTION TAN",
                "healthScore": score,
                "isWarning": False,
                "findings": f"Clean insulator & crisp electrode edges ({edge_density:.1f} Sobel index, {carbon_pct}% dark area).",
                "recommendedAction": "Combustion tone looks clean. Verify electrode gap every 5,000 km.",
                "source": "cv_edge_backend",
            }
    elif t == "BRAKE_DISC_PAD":
        rust_pct = int(round(rust_ratio * 100))
        groove_score = float(edge_density)
        if rust_pct >= 16 or (groove_score >= 19.0 and dark_ratio >= 0.45):
            score = int(np.clip(45 - rust_pct, 16, 48))
            return {
                "target": "BRAKE_DISC_PAD",
                "conditionLabel": "ROTOR SCORING / CORROSION",
                "healthScore": score,
                "isWarning": True,
                "findings": f"High surface scoring/rust index ({groove_score:.1f} Sobel, ~{rust_pct}% oxide) on brake rotor/caliper face.",
                "recommendedAction": "Inspect pad thickness (<2 mm replace immediately), check for rotor grooves, and clean caliper pistons.",
                "source": "cv_edge_backend",
            }
        else:
            score = int(np.clip(86 - rust_pct * 2, 55, 95))
            return {
                "target": "BRAKE_DISC_PAD",
                "conditionLabel": "DISC SURFACE NORMAL",
                "healthScore": score,
                "isWarning": False,
                "findings": f"Uniform metallic disc swept path ({groove_score:.1f} Sobel index, low oxidation ~{rust_pct}%).",
                "recommendedAction": "Physically verify inner brake pad friction lining remains > 2 mm thick.",
                "source": "cv_edge_backend",
            }
    elif t == "FORK_SEAL":
        # Leaking fork stanchion exhibits wet dark oil band & grime sticking to chrome tube
        oil_pct = int(round(dark_ratio * 100))
        if dark_ratio >= 0.48 or (rust_ratio >= 0.14 and edge_density >= 11.0):
            score = int(np.clip(46 - int(oil_pct * 0.25), 18, 49))
            return {
                "target": "FORK_SEAL",
                "conditionLabel": "SUSPECT FORK OIL WEEP",
                "healthScore": score,
                "isWarning": True,
                "findings": f"Detected dark oil/grime sheen banding ({oil_pct}% dark ratio, {edge_density:.1f} contrast) on stanchion surface.",
                "recommendedAction": "Wipe tube clean, bounce front suspension 5 times to check for fresh oil rings, and ensure oil has not reached brake pads.",
                "source": "cv_edge_backend",
            }
        else:
            score = int(np.clip(90 - int(oil_pct * 0.3), 65, 96))
            return {
                "target": "FORK_SEAL",
                "conditionLabel": "STANCHION CLEAN / DRY",
                "healthScore": score,
                "isWarning": False,
                "findings": f"Clean reflective fork tube profile ({oil_pct}% dark area, minimal residue).",
                "recommendedAction": "Fork seals appear dry. Wipe dust seals clean after muddy or rainy rides.",
                "source": "cv_edge_backend",
            }
    elif t == "DASHBOARD_LIGHT":
        amber_red_pct = int(round(rust_ratio * 100))
        if rust_ratio >= 0.08:
            score = int(np.clip(52 - amber_red_pct, 25, 58))
            return {
                "target": "DASHBOARD_LIGHT",
                "conditionLabel": "WARNING INDICATOR LIT",
                "healthScore": score,
                "isWarning": True,
                "findings": f"Detected illuminated amber/red telltale clusters (~{amber_red_pct}% warm glow ratio) on instrument console for {moto_model}.",
                "recommendedAction": "Verify whether MIL/Check Engine, ABS, Oil Pressure, or Coolant light stays lit with engine idling and consult AI Mechanic.",
                "source": "cv_hsv_backend",
            }
        else:
            return {
                "target": "DASHBOARD_LIGHT",
                "conditionLabel": "CLUSTER NO AMBER/RED GLOW",
                "healthScore": 86,
                "isWarning": False,
                "findings": f"No concentrated amber/red dashboard warning cluster glow detected ({amber_red_pct}% warm ratio).",
                "recommendedAction": "Confirm ignition bulb-check sweeps cleanly after startup above 10 km/h.",
                "source": "cv_hsv_backend",
            }
    else:
        rust_pct = int(round(rust_ratio * 100))
        score = int(np.clip(78 - (rust_pct * 2), 25, 92))
        return {
            "target": t,
            "conditionLabel": f"{t} INSPECTED",
            "healthScore": score,
            "isWarning": score < 50,
            "findings": f"Visual surface scan completed on {moto_model} (edge index {edge_density:.1f}, oxidation ~{rust_pct}%).",
            "recommendedAction": "Inspect physically or discuss these findings with AI Mechanic before long rides.",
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
        r"(?:next\s*(?:service|oil|maintenance|due)\s*(?:due|date|odo|odometer|km)?|upcoming\s*(?:service|due)\s*(?:at|on|@|km)?|(?:service|oil)\s*due\s*(?:at|on|@|km)?|due\s*(?:at|on|@|km))[\s:.\-@]*([0-9][0-9,]{2,6})",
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
    explicit_odo_found = False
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
                explicit_odo_found = True
                break

    upcoming_cue = any(k in lower for k in ["upcoming", "next service", "service due", "due at", "reminder", "estimate", "scheduled", "appointment"])
    paid_cue = any(k in lower for k in ["paid", "tax invoice", "cash memo", "receipt", "grand total", "gst"])
    is_upcoming = upcoming_cue and not paid_cue and (next_due_odo is not None or odo_km >= current_odometer)
    if is_upcoming and odo_km == current_odometer and next_due_odo is not None:
        odo_km = next_due_odo

    # 4. Extract Total Cost (strictly exclude odometer km/cc/ml values)
    cost_str = ""
    cost_patterns = [
        r"(?:grand\s*total|net\s*amount|total\s*amount|total\s*payable|total\s*due|subtotal|amount\s*due|total|amount|est(?:imate)?)[\s:.\-]*(?:rs\.?|inr|₹)?\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)(?!\s*(?:km|kms|cc|ml|psi)\b)",
        r"(?:rs\.?|inr|₹)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)(?!\s*(?:km|kms)\b)",
    ]
    found_amounts = []
    for pat in cost_patterns:
        for m in re.finditer(pat, lower):
            try:
                num = float(m.group(1).replace(",", ""))
                if 50.0 <= num <= 200000.0 and int(round(num)) != odo_km and int(round(num)) != (next_due_odo or -1):
                    found_amounts.append(num)
            except Exception:
                pass
    if found_amounts:
        cost_str = f"₹{int(round(max(found_amounts)))}"

    has_extractable_signals = bool(matched_items or found_amounts or next_due_odo is not None or explicit_odo_found)

    # 5. Extract Date
    date_match = re.search(
        r"\b(\d{1,2}[/\-.]\d{1,2}[/\-.]\d{2,4}|\d{1,2}\s+(?:jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]*\s+\d{2,4})\b",
        lower,
    )
    date_str = date_match.group(1).title() if date_match else "Today"

    parts_summary = ", ".join(dict.fromkeys(matched_items[:5]))
    notes_parts = (
        ["Upcoming Due Service" if is_upcoming else "Completed Service Bill"]
        if has_extractable_signals
        else ["No workshop line-items, odometer, or amount detected — check bill text"]
    )
    if parts_summary:
        notes_parts.append(f"Items: {parts_summary}")
    if cost_str:
        notes_parts.append(f"Total: {cost_str}")
    if next_due_odo is not None and not is_upcoming:
        notes_parts.append(f"Next Due @ {next_due_odo} km")

    return {
        "title": title,
        "category": category,
        "matchedCategories": matched_categories,
        "isUpcomingService": is_upcoming,
        "date": date_str,
        "odometerKm": odo_km,
        "nextDueOdometerKm": next_due_odo,
        "totalCost": cost_str,
        "notes": " · ".join(notes_parts),
        "hasExtractableSignals": has_extractable_signals,
    }
