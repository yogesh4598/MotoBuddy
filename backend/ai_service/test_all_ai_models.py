"""
Comprehensive verification test suite across all MotoBuddy AI models and endpoints:
- /predict (16-domain fault model + Hinglish/Indian variants + specs lookup)
- /voice-intent (trained voice_intent_model.pkl across all 12 intents)
- /analyze-engine-audio (trained acoustic_model.pkl across all 5 synthesized waveforms)
- /inspect-wear (all 6 wear targets)
- /identify-bike (badge OCR + Indian commuter/scooter catalog)
- /parse-service-bill (completed + upcoming invoices)
"""

import base64
import io
import os
import subprocess
import sys
import time
import wave
import numpy as np
import requests

sys.path.insert(0, os.path.dirname(__file__))
from generate_data import _synth_waveform

PORT = 8011
BASE_URL = f"http://127.0.0.1:{PORT}"


def wav_b64_from_array(samples: np.ndarray, sr: int = 16000) -> str:
    pcm16 = np.clip(samples * 32767.0, -32768, 32767).astype("<i2")
    buf = io.BytesIO()
    with wave.open(buf, "wb") as wf:
        wf.setnchannels(1)
        wf.setsampwidth(2)
        wf.setframerate(sr)
        wf.writeframes(pcm16.tobytes())
    return base64.b64encode(buf.getvalue()).decode("ascii")


def main():
    proc = subprocess.Popen(
        [sys.executable, "-m", "uvicorn", "app:app", "--host", "127.0.0.1", "--port", str(PORT), "--log-level", "warning"],
        cwd=os.path.dirname(__file__),
        stdout=subprocess.DEVNULL,
        stderr=subprocess.DEVNULL,
    )
    try:
        for _ in range(30):
            try:
                if requests.get(f"{BASE_URL}/health", timeout=1).status_code == 200:
                    break
            except Exception:
                time.sleep(0.3)

        failures = []

        # 1. Enhanced /predict checks (Indian bikes + Hinglish + low tyre pressure disambiguation)
        predict_cases = [
            ("self start nahi le rahi just click sound", "Hero Splendor Plus", "BATTERY_DEAD"),
            ("pickup nahi de rahi rpm badh raha hai", "TVS Apache RTR 160 4V", "CLUTCH_SLIPPING"),
            ("activa shudders and slips on taking off", "Honda Activa 6G", "CLUTCH_SLIPPING"),
            ("missing maar rahi hai while riding on throttle", "Bajaj Pulsar 150", "SPARK_IGNITION_MISFIRE"),
            ("silencer se blue dhua nikal raha hai when accelerating", "Honda Shine 125", "EXHAUST_SMOKE_LEAK"),
            ("my front tyre pressure keeps dropping every morning", "Aprilia RS 457", "TYRE_WHEEL_HAZARD"),
            ("engine garam ho raha hai traffic mein temp light glowing", "KTM Duke 390", "ENGINE_OVERHEAT"),
            ("what is the oil grade and torque spec?", "Aprilia RS 457", "SPECS_LOOKUP"),
            ("what is the oil grade and tyre pressure?", "Royal Enfield Guerrilla 450", "SPECS_LOOKUP"),
            ("what oil capacity and torque spec?", "Ducati Monster", "SPECS_LOOKUP"),
            ("xyzqwv kkkk", "Hero Splendor Plus", "UNKNOWN"),
            ("order pizza for dinner", "Hero Splendor Plus", "UNKNOWN"),
        ]
        for msg, bike, exp in predict_cases:
            res = requests.post(f"{BASE_URL}/predict", json={"message": msg, "motorcycleModel": bike}, timeout=5).json()
            if res.get("fault") != exp:
                failures.append(f"PREDICT '{msg}' expected {exp} got {res.get('fault')}")

        # 2. All 12 Voice Assistant Intents via /voice-intent
        voice_cases = [
            ("sos i crashed my bike emergency", "EMERGENCY_SOS"),
            ("take me to nearest hospital clinic", "NEAREST_HOSPITAL"),
            ("where is the closest petrol pump", "NEAREST_PETROL"),
            ("find motorcycle repair workshop near me", "NEAREST_REPAIR"),
            ("will it rain today check riding weather", "WEATHER_CHECK"),
            ("show scenic mountain riding routes", "SCENIC_ROUTES"),
            ("waterfalls and viewpoints nearby", "TOURIST_PLACES"),
            ("open my insurance and rc documents vault", "DOCUMENTS"),
            ("plan a ride with turn by turn directions", "TRIP_PLANNING"),
            ("open fuel cost calculator and mileage tracker", "FUEL_LOG"),
            ("check my bike health status and odometer", "BIKE_STATUS"),
            ("my front brake is squealing loudly", "MECHANIC_DIAGNOSIS"),
            ("what is my cold tyre pressure and oil grade", "SPECS_LOOKUP"),
            ("start live ride tracking speedometer", "LIVE_RIDE"),
            ("open my service bills and maintenance logbook", "SERVICE_HISTORY"),
            ("how far can i ride full tank range", "FUEL_RANGE"),
            ("scan engine sound in ai diagnostics hub", "AI_DIAGNOSTICS"),
            ("show emergency contacts list", "ICE_CONTACTS"),
            ("open my saved trip history", "TRIP_HISTORY"),
        ]
        for txt, exp in voice_cases:
            res = requests.post(f"{BASE_URL}/voice-intent", json={"text": txt, "motorcycleModel": "Hero Splendor Plus"}, timeout=5).json()
            if res.get("intent") != exp:
                failures.append(f"VOICE '{txt}' expected {exp} got {res.get('intent')}")

        # 3. All 5 Acoustic Waveforms via /analyze-engine-audio
        rng = np.random.default_rng(101)
        for cond in ["HEALTHY_IDLE", "VALVE_TAPPET_TICK", "TIMING_CHAIN_RATTLE", "CLUTCH_BEARING_WHINE", "EXHAUST_LEAK_MISFIRE"]:
            b64 = wav_b64_from_array(_synth_waveform(cond, rng))
            res = requests.post(f"{BASE_URL}/analyze-engine-audio", json={"audioBase64": b64, "motorcycleModel": "Hero Splendor Plus"}, timeout=8).json()
            if res.get("condition") != cond:
                failures.append(f"AUDIO expected {cond} got {res.get('condition')}")

        # 4. All 6 Wear Inspection targets via /inspect-wear
        wear_cases = [
            ("TYRE", {"edgeDensity": 6.0, "darkRatio": 0.25, "rustRatio": 0.01, "centerEdgeDensity": 2.0, "shoulderEdgeDensity": 7.0}, True),
            ("CHAIN", {"edgeDensity": 12.0, "darkRatio": 0.35, "rustRatio": 0.22, "centerEdgeDensity": 12.0, "shoulderEdgeDensity": 12.0}, True),
            ("SPARK_PLUG", {"edgeDensity": 11.0, "darkRatio": 0.72, "rustRatio": 0.04, "centerEdgeDensity": 11.0, "shoulderEdgeDensity": 11.0}, True),
            ("BRAKE_DISC_PAD", {"edgeDensity": 21.0, "darkRatio": 0.52, "rustRatio": 0.18, "centerEdgeDensity": 21.0, "shoulderEdgeDensity": 21.0}, True),
            ("FORK_SEAL", {"edgeDensity": 13.0, "darkRatio": 0.58, "rustRatio": 0.05, "centerEdgeDensity": 13.0, "shoulderEdgeDensity": 13.0}, True),
            ("DASHBOARD_LIGHT", {"edgeDensity": 14.0, "darkRatio": 0.65, "rustRatio": 0.15, "centerEdgeDensity": 14.0, "shoulderEdgeDensity": 14.0}, True),
        ]
        for target, m, exp_warn in wear_cases:
            res = requests.post(f"{BASE_URL}/inspect-wear", json={"target": target, "motorcycleModel": "Aprilia RS 457", **m}, timeout=5).json()
            if bool(res.get("isWarning")) != exp_warn or "INSPECTED" in res.get("conditionLabel", ""):
                failures.append(f"WEAR {target} failed: {res}")

        # 5. Bike identification + Indian bikes
        for ocr, exp_make, exp_model in [
            ("Hero Splendor Plus", "Hero", "Splendor Plus"),
            ("Aprilia RS 457", "Aprilia", "RS 457"),
            ("Honda Activa 6G", "Honda", "Activa 6G"),
            ("TVS Ntorq 125", "TVS", "Ntorq 125"),
            ("TVS Jupiter 125", "TVS", "Jupiter 125"),
            ("Royal Enfield Guerrilla 450", "Royal Enfield", "Guerrilla 450"),
            ("Kawasaki Z900", "Kawasaki", "Z900"),
            ("Ducati Monster", "Ducati", "Monster"),
            ("Yamaha Aerox 155", "Yamaha", "Aerox 155"),
        ]:
            res = requests.post(f"{BASE_URL}/identify-bike", json={"imageBase64": "", "ocrText": ocr}, timeout=5).json()
            if res.get("make") != exp_make or res.get("model") != exp_model:
                failures.append(f"BIKE_ID '{ocr}' expected {exp_make} {exp_model} got {res.get('make')} {res.get('model')}")

        # 6. Strict AI quality / non-signal rejections
        strict_checks = 0
        voice_unknown = requests.post(f"{BASE_URL}/voice-intent", json={"text": "order pizza for dinner", "motorcycleModel": "Hero Splendor Plus"}, timeout=5).json()
        if voice_unknown.get("intent") != "UNKNOWN":
            failures.append(f"STRICT_VOICE expected UNKNOWN got {voice_unknown}")
        strict_checks += 1

        quiet_b64 = wav_b64_from_array(np.zeros(32000, dtype=np.float32))
        quiet_res = requests.post(f"{BASE_URL}/analyze-engine-audio", json={"audioBase64": quiet_b64, "motorcycleModel": "Hero Splendor Plus"}, timeout=5).json()
        if quiet_res.get("condition") != "SIGNAL_TOO_QUIET" or quiet_res.get("confidence", 1.0) > 0:
            failures.append(f"STRICT_AUDIO quiet failed: {quiet_res}")
        strict_checks += 1

        clipped_b64 = wav_b64_from_array(np.ones(32000, dtype=np.float32))
        clipped_res = requests.post(f"{BASE_URL}/analyze-engine-audio", json={"audioBase64": clipped_b64, "motorcycleModel": "Hero Splendor Plus"}, timeout=5).json()
        if clipped_res.get("condition") != "AUDIO_CLIPPED" or clipped_res.get("confidence", 1.0) > 0:
            failures.append(f"STRICT_AUDIO clipped failed: {clipped_res}")
        strict_checks += 1

        blank_wear = requests.post(
            f"{BASE_URL}/inspect-wear",
            json={"target": "CHAIN", "edgeDensity": 0.4, "darkRatio": 0.99, "rustRatio": 0.0, "centerEdgeDensity": 0.4, "shoulderEdgeDensity": 0.4, "lumaStdDev": 2.0, "motorcycleModel": "Aprilia RS 457"},
            timeout=5,
        ).json()
        if blank_wear.get("source") != "quality_gate" or blank_wear.get("healthScore") != 0:
            failures.append(f"STRICT_WEAR blank failed: {blank_wear}")
        strict_checks += 1

        blank_bike = requests.post(
            f"{BASE_URL}/identify-bike",
            json={"imageBase64": "", "ocrText": "", "visualFeatures": {"upperEdgeDensity": 1.0, "lowerEdgeDensity": 1.0}},
            timeout=5,
        ).json()
        if blank_bike.get("make") != "Unidentified" or blank_bike.get("confidence", 1.0) > 0:
            failures.append(f"STRICT_BIKE blank failed: {blank_bike}")
        strict_checks += 1

        bill_km = requests.post(
            f"{BASE_URL}/parse-service-bill",
            json={"ocrText": "HONDA SERVICE\nOdo: 14500 km\nTotal km run 14500 km\nMotul 10W30 Engine Oil\nTotal Payable Rs 1450", "currentOdometer": 14500},
            timeout=5,
        ).json()
        if bill_km.get("totalCost") != "₹1450" or not bill_km.get("hasExtractableSignals"):
            failures.append(f"STRICT_BILL km vs cost failed: {bill_km}")
        strict_checks += 1

        bill_junk = requests.post(
            f"{BASE_URL}/parse-service-bill",
            json={"ocrText": "random photo greeting note", "currentOdometer": 14500},
            timeout=5,
        ).json()
        if bill_junk.get("hasExtractableSignals"):
            failures.append(f"STRICT_BILL non-invoice failed: {bill_junk}")
        strict_checks += 1

        total = len(predict_cases) + len(voice_cases) + 5 + len(wear_cases) + 4 + strict_checks
        if failures:
            print("FAILURES:")
            for f in failures:
                print(" -", f)
            print(f"Summary: {total - len(failures)}/{total} passed")
            sys.exit(1)
        print(f"ALL {total}/{total} AI MODEL & HANDLER CHECKS PASSED!")
    finally:
        proc.terminate()
        try:
            proc.wait(timeout=5)
        except Exception:
            proc.kill()


if __name__ == "__main__":
    main()
