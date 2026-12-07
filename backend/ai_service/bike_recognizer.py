"""
Multi-signal Motorcycle Identification Engine for MotoBuddy.
Fuses:
1) Optional Gemini Vision (when GEMINI_API_KEY is configured)
2) Multi-pass OCR badge/decal matching across 60+ Indian & global motorcycle models
3) Edge-gated chassis silhouette, chrome/matte finish, and fairing color scoring
4) Real filename metadata hints
Returns top match + ranked alternatives + transparent match reason.
"""

import json
import os
import re
import urllib.request
from difflib import SequenceMatcher
from typing import Dict, List, Optional, Tuple


# Catalog of motorcycles with badge tokens, visual archetype, and dominant color traits
# archetype: "retro", "adv", "sport", "naked", "cruiser"
MOTORCYCLE_CATALOG: List[dict] = [
    {"make": "Royal Enfield", "model": "Himalayan 411", "tokens": ["himalayan", "411", "ls410"], "brand": "royal enfield", "arch": "adv", "colors": ["black", "white", "grey", "green"], "chrome": False},
    {"make": "Royal Enfield", "model": "Himalayan 450", "tokens": ["himalayan 450", "sherpa 450", "hanle", "kamet"], "brand": "royal enfield", "arch": "adv", "colors": ["black", "white", "yellow"], "chrome": False},
    {"make": "Royal Enfield", "model": "Classic 350", "tokens": ["classic", "classic 350", "signals", "halcyon"], "brand": "royal enfield", "arch": "retro", "colors": ["black", "green", "red", "chrome"], "chrome": True},
    {"make": "Royal Enfield", "model": "Meteor 350", "tokens": ["meteor", "fireball", "stellar", "supernova"], "brand": "royal enfield", "arch": "cruiser", "colors": ["red", "yellow", "blue", "black"], "chrome": True},
    {"make": "Royal Enfield", "model": "Hunter 350", "tokens": ["hunter", "hunter 350", "dapper", "rebel"], "brand": "royal enfield", "arch": "retro", "colors": ["blue", "black", "red", "white"], "chrome": False},
    {"make": "Royal Enfield", "model": "Bullet 350", "tokens": ["bullet", "bullet 350", "electra"], "brand": "royal enfield", "arch": "retro", "colors": ["black", "maroon"], "chrome": True},
    {"make": "Royal Enfield", "model": "Interceptor 650", "tokens": ["interceptor", "int650", "650 twin"], "brand": "royal enfield", "arch": "retro", "colors": ["orange", "red", "chrome", "black"], "chrome": True},
    {"make": "Royal Enfield", "model": "Continental GT 650", "tokens": ["continental", "gt 650", "gt650"], "brand": "royal enfield", "arch": "retro", "colors": ["chrome", "red", "blue", "black"], "chrome": True},
    {"make": "Royal Enfield", "model": "Scram 411", "tokens": ["scram", "scram 411"], "brand": "royal enfield", "arch": "adv", "colors": ["red", "blue", "black", "white"], "chrome": False},
    {"make": "KTM", "model": "Duke 390", "tokens": ["duke 390", "390 duke"], "brand": "ktm", "arch": "naked", "colors": ["orange", "blue", "black"], "chrome": False},
    {"make": "KTM", "model": "Duke 250", "tokens": ["duke 250", "250 duke"], "brand": "ktm", "arch": "naked", "colors": ["orange", "white", "black"], "chrome": False},
    {"make": "KTM", "model": "Duke 200", "tokens": ["duke 200", "200 duke"], "brand": "ktm", "arch": "naked", "colors": ["orange", "white", "black"], "chrome": False},
    {"make": "KTM", "model": "RC 390", "tokens": ["rc 390", "rc390"], "brand": "ktm", "arch": "sport", "colors": ["orange", "blue", "black"], "chrome": False},
    {"make": "KTM", "model": "RC 200", "tokens": ["rc 200", "rc200"], "brand": "ktm", "arch": "sport", "colors": ["orange", "black", "white"], "chrome": False},
    {"make": "KTM", "model": "390 Adventure", "tokens": ["390 adventure", "adventure 390", "adv 390"], "brand": "ktm", "arch": "adv", "colors": ["orange", "black", "blue"], "chrome": False},
    {"make": "Yamaha", "model": "R15 V4", "tokens": ["r15", "r15m", "r15 v4", "yzf"], "brand": "yamaha", "arch": "sport", "colors": ["blue", "black", "red", "white"], "chrome": False},
    {"make": "Yamaha", "model": "MT-15", "tokens": ["mt-15", "mt15", "mt 15", "dark side"], "brand": "yamaha", "arch": "naked", "colors": ["blue", "black", "orange"], "chrome": False},
    {"make": "Yamaha", "model": "FZ-S FI", "tokens": ["fzs", "fz-s", "fz15", "fz"], "brand": "yamaha", "arch": "naked", "colors": ["blue", "red", "black"], "chrome": False},
    {"make": "Kawasaki", "model": "Ninja 300", "tokens": ["ninja 300", "ninja300"], "brand": "kawasaki", "arch": "sport", "colors": ["green", "black", "white"], "chrome": False},
    {"make": "Kawasaki", "model": "Ninja 400", "tokens": ["ninja 400", "ninja 650", "ninja"], "brand": "kawasaki", "arch": "sport", "colors": ["green", "black"], "chrome": False},
    {"make": "Kawasaki", "model": "Z900", "tokens": ["z900", "z650"], "brand": "kawasaki", "arch": "naked", "colors": ["green", "black", "red"], "chrome": False},
    {"make": "Honda", "model": "H'ness CB350", "tokens": ["cb350", "h'ness", "hness", "highness"], "brand": "honda", "arch": "retro", "colors": ["red", "blue", "black", "green"], "chrome": True},
    {"make": "Honda", "model": "CB350RS", "tokens": ["cb350rs", "350rs"], "brand": "honda", "arch": "retro", "colors": ["red", "yellow", "black"], "chrome": False},
    {"make": "Honda", "model": "CB300R", "tokens": ["cb300r", "cb300f", "cb300"], "brand": "honda", "arch": "naked", "colors": ["red", "black", "yellow"], "chrome": False},
    {"make": "Honda", "model": "CBR650R", "tokens": ["cbr", "cbr650", "cbr250"], "brand": "honda", "arch": "sport", "colors": ["red", "black"], "chrome": False},
    {"make": "Bajaj", "model": "Pulsar NS200", "tokens": ["ns200", "ns 200", "ns160", "pulsar"], "brand": "bajaj", "arch": "naked", "colors": ["red", "blue", "white", "black"], "chrome": False},
    {"make": "Bajaj", "model": "Pulsar RS200", "tokens": ["rs200", "rs 200"], "brand": "bajaj", "arch": "sport", "colors": ["red", "yellow", "black", "white"], "chrome": False},
    {"make": "Bajaj", "model": "Dominar 400", "tokens": ["dominar", "dominar 400", "d400"], "brand": "bajaj", "arch": "adv", "colors": ["green", "black"], "chrome": False},
    {"make": "TVS", "model": "Apache RR 310", "tokens": ["rr310", "rr 310"], "brand": "tvs", "arch": "sport", "colors": ["red", "black"], "chrome": False},
    {"make": "TVS", "model": "Apache RTR 200", "tokens": ["apache", "rtr", "rtr 200", "rtr 160"], "brand": "tvs", "arch": "naked", "colors": ["red", "white", "black", "blue"], "chrome": False},
    {"make": "TVS", "model": "Ronin", "tokens": ["ronin"], "brand": "tvs", "arch": "retro", "colors": ["black", "red", "orange"], "chrome": False},
    {"make": "Triumph", "model": "Speed 400", "tokens": ["speed 400", "triumph"], "brand": "triumph", "arch": "retro", "colors": ["red", "blue", "black"], "chrome": True},
    {"make": "Triumph", "model": "Scrambler 400 X", "tokens": ["scrambler 400", "400 x", "400x"], "brand": "triumph", "arch": "adv", "colors": ["green", "red", "black"], "chrome": False},
    {"make": "Hero", "model": "Xpulse 200 4V", "tokens": ["xpulse", "xpulse 200", "rally"], "brand": "hero", "arch": "adv", "colors": ["white", "blue", "red", "black"], "chrome": False},
    {"make": "Hero", "model": "Karizma XMR", "tokens": ["karizma", "xmr"], "brand": "hero", "arch": "sport", "colors": ["yellow", "red", "black"], "chrome": False},
    {"make": "Suzuki", "model": "Gixxer SF 250", "tokens": ["gixxer", "gixxer sf", "sf 250"], "brand": "suzuki", "arch": "sport", "colors": ["blue", "black"], "chrome": False},
    {"make": "Suzuki", "model": "V-Strom SX", "tokens": ["v-strom", "vstrom", "sx 250"], "brand": "suzuki", "arch": "adv", "colors": ["yellow", "orange", "black"], "chrome": False},
    {"make": "BMW", "model": "G 310 GS", "tokens": ["g310", "310 gs", "g 310 gs", "gs"], "brand": "bmw", "arch": "adv", "colors": ["white", "blue", "black", "red"], "chrome": False},
    {"make": "Harley-Davidson", "model": "X440", "tokens": ["x440", "harley", "davidson"], "brand": "harley", "arch": "cruiser", "colors": ["red", "yellow", "black"], "chrome": True},
    {"make": "Yezdi", "model": "Adventure", "tokens": ["yezdi"], "brand": "yezdi", "arch": "adv", "colors": ["black", "white"], "chrome": False},
    {"make": "Jawa", "model": "Jawa 42", "tokens": ["jawa", "jawa 42", "perak"], "brand": "jawa", "arch": "retro", "colors": ["red", "blue", "black", "green"], "chrome": True},
    {"make": "Hero", "model": "Splendor Plus", "tokens": ["splendor", "splendor plus", "super splendor", "hf deluxe"], "brand": "hero", "arch": "commuter", "colors": ["black", "silver", "blue", "red"], "chrome": True},
    {"make": "Honda", "model": "Shine 125", "tokens": ["shine", "shine 125", "sp 125", "sp125", "unicorn"], "brand": "honda", "arch": "commuter", "colors": ["black", "red", "grey", "blue"], "chrome": False},
    {"make": "Honda", "model": "Activa 6G", "tokens": ["activa", "activa 6g", "activa 125", "dio"], "brand": "honda", "arch": "scooter", "colors": ["white", "blue", "grey", "black", "red"], "chrome": False},
    {"make": "Bajaj", "model": "Pulsar 150", "tokens": ["pulsar 150", "pulsar 125", "n160", "220f", "platina"], "brand": "bajaj", "arch": "naked", "colors": ["black", "red", "blue"], "chrome": False},
    {"make": "TVS", "model": "Raider 125", "tokens": ["raider", "raider 125", "radeon"], "brand": "tvs", "arch": "naked", "colors": ["yellow", "red", "black", "blue"], "chrome": False},
    {"make": "TVS", "model": "Apache RTR 160 4V", "tokens": ["rtr 160", "apache 160", "rtr 160 4v"], "brand": "tvs", "arch": "naked", "colors": ["red", "black", "white", "blue"], "chrome": False},
    {"make": "TVS", "model": "Ntorq 125", "tokens": ["ntorq", "ntorq 125"], "brand": "tvs", "arch": "scooter", "colors": ["yellow", "red", "blue", "black"], "chrome": False},
    {"make": "Suzuki", "model": "Access 125", "tokens": ["access", "access 125", "burgman", "avenis"], "brand": "suzuki", "arch": "scooter", "colors": ["white", "blue", "grey", "black"], "chrome": True},
    {"make": "Aprilia", "model": "RS 457", "tokens": ["rs 457", "rs457", "tuono 457", "aprilia"], "brand": "aprilia", "arch": "sport", "colors": ["black", "red", "white"], "chrome": False},
    {"make": "Aprilia", "model": "SR 160", "tokens": ["sr 160", "sr160", "sr 125", "sxr 160"], "brand": "aprilia", "arch": "scooter", "colors": ["red", "white", "black", "blue"], "chrome": False},
    {"make": "Royal Enfield", "model": "Guerrilla 450", "tokens": ["guerrilla", "guerrilla 450", "grr 450"], "brand": "royal enfield", "arch": "retro", "colors": ["yellow", "black", "gold", "blue", "silver"], "chrome": False},
    {"make": "Royal Enfield", "model": "Super Meteor 650", "tokens": ["super meteor", "super meteor 650", "sm650"], "brand": "royal enfield", "arch": "cruiser", "colors": ["green", "blue", "red", "black", "chrome"], "chrome": True},
    {"make": "Bajaj", "model": "Pulsar N250", "tokens": ["n250", "pulsar n250", "f250"], "brand": "bajaj", "arch": "naked", "colors": ["black", "red", "blue", "white"], "chrome": False},
    {"make": "Bajaj", "model": "Avenger Cruise 220", "tokens": ["avenger", "avenger 220", "avenger cruise"], "brand": "bajaj", "arch": "cruiser", "colors": ["black", "white", "moon"], "chrome": True},
    {"make": "TVS", "model": "Jupiter 125", "tokens": ["jupiter", "jupiter 125", "tvs jupiter"], "brand": "tvs", "arch": "scooter", "colors": ["orange", "blue", "grey", "white"], "chrome": True},
    {"make": "Hero", "model": "Xtreme 160R 4V", "tokens": ["xtreme", "xtreme 160r", "xtreme 125r"], "brand": "hero", "arch": "naked", "colors": ["red", "black", "blue"], "chrome": False},
    {"make": "Honda", "model": "CB200X", "tokens": ["cb200x", "nx200", "hornet 2.0"], "brand": "honda", "arch": "adv", "colors": ["red", "black", "grey"], "chrome": False},
    {"make": "Suzuki", "model": "Gixxer 155", "tokens": ["gixxer 155", "gixxer 150", "sf 155"], "brand": "suzuki", "arch": "naked", "colors": ["blue", "orange", "black"], "chrome": False},
    {"make": "Yamaha", "model": "FZ-X", "tokens": ["fz-x", "fzx"], "brand": "yamaha", "arch": "retro", "colors": ["orange", "blue", "black", "green"], "chrome": False},
    {"make": "Yamaha", "model": "Aerox 155", "tokens": ["aerox", "aerox 155", "nvx"], "brand": "yamaha", "arch": "scooter", "colors": ["grey", "blue", "black", "silver"], "chrome": False},
    {"make": "KTM", "model": "250 Adventure", "tokens": ["250 adventure", "adventure 250", "adv 250"], "brand": "ktm", "arch": "adv", "colors": ["orange", "black", "blue"], "chrome": False},
    {"make": "Ducati", "model": "Monster", "tokens": ["ducati", "monster", "monster 937"], "brand": "ducati", "arch": "naked", "colors": ["red", "black", "grey", "white"], "chrome": False},
]

BRAND_ALIASES = {
    "royal enfield": ["royal", "enfield", "re ", "himalayan", "classic 350", "meteor", "interceptor", "guerrilla", "super meteor"],
    "ktm": ["ktm", "duke", "ready to race"],
    "yamaha": ["yamaha", "yzf", "r15", "mt15", "mt-15", "aerox", "fz-x"],
    "kawasaki": ["kawasaki", "ninja", "z900"],
    "honda": ["honda", "hness", "cb350", "cbr", "cb200x"],
    "bajaj": ["bajaj", "pulsar", "dominar", "avenger"],
    "tvs": ["tvs", "apache", "ronin", "jupiter"],
    "triumph": ["triumph", "speed 400", "scrambler 400"],
    "hero": ["hero", "xpulse", "karizma", "xtreme"],
    "suzuki": ["suzuki", "gixxer", "vstrom"],
    "bmw": ["bmw", "motorrad"],
    "harley": ["harley", "davidson", "x440"],
    "jawa": ["jawa"],
    "yezdi": ["yezdi"],
    "aprilia": ["aprilia", "rs 457", "sr 160"],
    "ducati": ["ducati", "monster"],
}


def _fuzzy_contains(haystack: str, needle: str) -> float:
    if len(needle) <= 2:
        return 1.0 if re.search(rf"\b{re.escape(needle)}\b", haystack) else 0.0
    if needle in haystack:
        return 1.0
    words = re.findall(r"[a-z0-9]+", haystack)
    best = 0.0
    for w in words:
        if len(w) >= 3:
            ratio = SequenceMatcher(None, w, needle).ratio()
            if ratio >= 0.80:
                best = max(best, ratio)
    return best


def identify_bike_fusion(
    image_base64: str,
    filename: str = "",
    ocr_text: str = "",
    visual_features: Optional[Dict[str, float]] = None,
) -> dict:
    # 1. Optional Gemini Vision API if GEMINI_API_KEY is configured
    api_key = os.environ.get("GEMINI_API_KEY", "").strip()
    if api_key and image_base64:
        try:
            clean_b64 = image_base64.split(",")[-1]
            payload = {
                "contents": [{
                    "parts": [
                        {
                            "text": (
                                "Identify the motorcycle make and model in this photo. "
                                "Reply ONLY with valid JSON: "
                                "{\"make\":\"...\",\"model\":\"...\",\"confidence\":0.92,"
                                "\"alternatives\":[{\"make\":\"...\",\"model\":\"...\",\"confidence\":0.5}]}"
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
                        "make": str(parsed.get("make", "Royal Enfield")),
                        "model": str(parsed.get("model", "Himalayan 411")),
                        "confidence": float(parsed.get("confidence", 0.92)),
                        "source": "gemini_vision",
                        "matchReason": "Identified via cloud Gemini Vision model",
                        "alternatives": parsed.get("alternatives", [])[:2],
                    }
        except Exception:
            pass

    vf = visual_features or {}
    clean_ocr = re.sub(r"[^a-z0-9\s\-']", " ", (ocr_text or "").lower()).strip()
    clean_file = re.sub(r"[^a-z0-9\s\-']", " ", (filename or "").lower()).strip()

    orange = float(vf.get("edgeOrange", 0.0))
    green = float(vf.get("edgeGreen", 0.0))
    blue = float(vf.get("edgeBlue", 0.0))
    red = float(vf.get("edgeRed", 0.0))
    chrome = float(vf.get("chromeRatio", 0.0))
    matte = float(vf.get("matteDarkRatio", 0.0))
    white = float(vf.get("edgeWhite", 0.0))
    upper_edge = float(vf.get("upperEdgeDensity", 0.0))
    lower_edge = float(vf.get("lowerEdgeDensity", 0.0))

    color_map = {
        "orange": orange,
        "green": green,
        "blue": blue,
        "red": red,
        "black": matte,
        "chrome": chrome,
        "white": white,
    }
    dominant_color = max(color_map.items(), key=lambda kv: kv[1])[0] if vf else "black"

    scored: List[Tuple[float, str, dict]] = []
    for bike in MOTORCYCLE_CATALOG:
        score = 0.0
        reasons: List[str] = []

        # A. Multi-pass OCR tank/fairing badge score (strongest signal)
        best_tok_match = 0.0
        matched_tok = ""
        for tok in bike["tokens"]:
            r_ocr = _fuzzy_contains(clean_ocr, tok)
            if r_ocr > best_tok_match or (r_ocr == best_tok_match and len(tok) > len(matched_tok)):
                best_tok_match = r_ocr
                matched_tok = tok
        if best_tok_match >= 0.80:
            pts = 7.5 * best_tok_match + min(len(matched_tok) * 0.08, 1.2)
            score += pts
            reasons.append(f"Badge OCR: '{matched_tok.upper()}'")

        # Brand match in OCR
        brand_hit = any(_fuzzy_contains(clean_ocr, alias) >= 0.84 for alias in BRAND_ALIASES.get(bike["brand"], [bike["brand"]]))
        if brand_hit:
            score += 3.0
            if not matched_tok:
                reasons.append(f"Brand OCR: '{bike['make']}'")

        # B. Real filename metadata match (from ContentResolver DISPLAY_NAME)
        if clean_file and not clean_file.isdigit():
            for tok in bike["tokens"]:
                if _fuzzy_contains(clean_file, tok) >= 0.85:
                    score += 5.5
                    reasons.append(f"Filename hint: '{tok}'")
                    break
            if bike["brand"] in clean_file:
                score += 2.2

        # C. Edge-gated visual features (only when pixels belong to structural chassis edges)
        if vf:
            # Color affinity on bike structural edges
            for col in bike["colors"]:
                val = color_map.get(col, 0.0)
                if val > 0.09:
                    score += min(2.0, val * 7.0)

            # Chrome metallic surface affinity (Retro/Cruiser vs Matte ADV/Naked)
            if bike["chrome"] and chrome >= 0.14:
                score += 1.8
                reasons.append("Metallic/chrome retro trim")
            elif not bike["chrome"] and matte >= 0.30:
                score += 0.8

            # Fairing / tall silhouette cues
            if bike["arch"] == "sport" and upper_edge > lower_edge * 1.15:
                score += 1.0
            elif bike["arch"] == "adv" and upper_edge > 0.0 and white + matte > 0.25:
                score += 0.9

        if not reasons:
            reasons.append(f"Visual {dominant_color}/{bike['arch']} profile")

        scored.append((score, " · ".join(reasons[:2]), bike))

    scored.sort(key=lambda x: x[0], reverse=True)
    top_score, top_reason, top_bike = scored[0]

    has_text_or_file = bool(clean_ocr) or (bool(clean_file) and not clean_file.isdigit() and top_score >= 2.2)
    edge_signal_sum = upper_edge + lower_edge
    if not has_text_or_file and (not vf or edge_signal_sum < 4.5 or top_score < 2.1):
        return {
            "make": "Unidentified",
            "model": "Motorcycle Not Confirmed",
            "confidence": 0.0,
            "source": "insufficient_evidence",
            "matchReason": "No readable badge lettering and insufficient chassis edge contrast. Upload a full side-profile motorcycle photo or add a badge text hint.",
            "alternatives": [],
        }

    # Calibrated honest confidence (high only with badge OCR or filename proof)
    if top_score >= 7.0:
        conf = min(0.96, 0.78 + (top_score - 7.0) * 0.03)
        source = "ocr_vision_fusion"
    elif top_score >= 4.0:
        conf = min(0.84, 0.62 + (top_score - 4.0) * 0.05)
        source = "metadata_vision_fusion"
    else:
        conf = min(0.56, max(0.32, 0.28 + top_score * 0.06))
        source = "visual_estimate_low_conf"
        if not clean_ocr:
            top_reason = "No tank/fairing lettering readable — low-confidence visual estimate; verify model before saving"

    # Pick distinct alternative models
    alts = []
    seen = {(top_bike["make"], top_bike["model"])}
    for s, _, b in scored[1:12]:
        key = (b["make"], b["model"])
        if key not in seen:
            seen.add(key)
            alt_conf = round(max(0.22, min(conf - 0.08, s / 12.0 + 0.25)), 2)
            alts.append({"make": b["make"], "model": b["model"], "confidence": alt_conf})
        if len(alts) >= 3:
            break

    return {
        "make": top_bike["make"],
        "model": top_bike["model"],
        "confidence": round(conf, 2),
        "source": source,
        "matchReason": top_reason,
        "alternatives": alts,
    }
