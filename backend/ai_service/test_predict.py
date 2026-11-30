import requests
import subprocess
import time
import os
import sys

print("Starting Uvicorn server in background on port 8010...")
server_process = subprocess.Popen(
    [sys.executable, '-m', 'uvicorn', 'app:app', '--host', '127.0.0.1', '--port', '8010', '--log-level', 'warning'],
    cwd=os.path.join(os.path.dirname(__file__)),
    stdout=subprocess.DEVNULL,
    stderr=subprocess.DEVNULL
)

for _ in range(25):
    try:
        r = requests.get('http://127.0.0.1:8010/health', timeout=1)
        if r.status_code == 200:
            break
    except Exception:
        time.sleep(0.4)
url = 'http://127.0.0.1:8010/predict'

test_cases = [
    # FAULT CATEGORY: BATTERY_DEAD
    {"desc": "Battery Dead - starter clicking", "msg": "starter relay makes a continuous clicking noise", "expected": "BATTERY_DEAD"},
    {"desc": "Battery Dead - dash resets", "msg": "when I push the button the display turns off completely", "expected": "BATTERY_DEAD"},
    {"desc": "Battery Dead - completely silent", "msg": "motorcycle has no electrical current anywhere", "expected": "BATTERY_DEAD"},
    {"desc": "Battery Dead - horn dead", "msg": "even the horn doesn't work when I turn the key", "expected": "BATTERY_DEAD"},
    {"desc": "Battery Dead - indian term", "msg": "meter console goes blank when I use self start", "expected": "BATTERY_DEAD"},
    {"desc": "Battery Dead - rapid fire", "msg": "machine gun clicking from under the seat", "expected": "BATTERY_DEAD"},
    {"desc": "Battery Dead - fuel pump", "msg": "ignition is on but no whine from fuel pump", "expected": "BATTERY_DEAD"},

    # FAULT CATEGORY: BATTERY_WEAK
    {"desc": "Battery Weak - morning cold", "msg": "really hard to start in the mornings, cranks super slow", "expected": "BATTERY_WEAK"},
    {"desc": "Battery Weak - sluggish", "msg": "starter is dragging and engine barely spins", "expected": "BATTERY_WEAK"},
    {"desc": "Battery Weak - long crank", "msg": "takes like 10 seconds of holding the button to fire up", "expected": "BATTERY_WEAK"},
    {"desc": "Battery Weak - tired sound", "msg": "sounds like it barely has enough current to turn over", "expected": "BATTERY_WEAK"},
    {"desc": "Battery Weak - hot start", "msg": "when engine is hot the crank is very sluggish", "expected": "BATTERY_WEAK"},
    {"desc": "Battery Weak - dim lights", "msg": "headlight dims heavily while cranking", "expected": "BATTERY_WEAK"},
    {"desc": "Battery Weak - slow rotation", "msg": "very slow rrr rrr rrr sound when trying to start", "expected": "BATTERY_WEAK"},

    # FAULT CATEGORY: BRAKES_FLUID_LOW
    {"desc": "Brakes Fluid - lever pull", "msg": "front brake touches the handle when I squeeze it", "expected": "BRAKES_FLUID_LOW"},
    {"desc": "Brakes Fluid - spongy feel", "msg": "lever is super spongy and I can't stop fast", "expected": "BRAKES_FLUID_LOW"},
    {"desc": "Brakes Fluid - pumping", "msg": "have to pump the rear brake pedal twice to feel it", "expected": "BRAKES_FLUID_LOW"},
    {"desc": "Brakes Fluid - missing resistance", "msg": "absolutely no firmness in the brake lever", "expected": "BRAKES_FLUID_LOW"},
    {"desc": "Brakes Fluid - fluid dry", "msg": "master cylinder reservoir window is totally dry", "expected": "BRAKES_FLUID_LOW"},
    {"desc": "Brakes Fluid - air bubbles", "msg": "brakes are mushy and I think I need to bleed them", "expected": "BRAKES_FLUID_LOW"},
    {"desc": "Brakes Fluid - pedal sink", "msg": "rear pedal goes straight to the silencer", "expected": "BRAKES_FLUID_LOW"},

    # FAULT CATEGORY: BRAKES_PADS_WORN
    {"desc": "Brakes Pads - squeak", "msg": "really bad high pitched screech when I come to a stop", "expected": "BRAKES_PADS_WORN"},
    {"desc": "Brakes Pads - grinding", "msg": "sounds like metal scraping metal from the front disc", "expected": "BRAKES_PADS_WORN"},
    {"desc": "Brakes Pads - loud noise", "msg": "horrible squealing noise when braking", "expected": "BRAKES_PADS_WORN"},
    {"desc": "Brakes Pads - thin pads", "msg": "disc pad looks paper thin", "expected": "BRAKES_PADS_WORN"},
    {"desc": "Brakes Pads - pulsing", "msg": "pulsing and grinding coming from the front rotor", "expected": "BRAKES_PADS_WORN"},
    {"desc": "Brakes Pads - rear screech", "msg": "horrible rear brake screech in traffic", "expected": "BRAKES_PADS_WORN"},
    {"desc": "Brakes Pads - metal rubbing", "msg": "metal backing plate is rubbing the disc", "expected": "BRAKES_PADS_WORN"},

    # FAULT CATEGORY: ENGINE_OVERHEAT
    {"desc": "Overheat - temp light", "msg": "red thermometer light came on while stuck in traffic", "expected": "ENGINE_OVERHEAT"},
    {"desc": "Overheat - steam", "msg": "white smoke and steam coming out of the radiator area", "expected": "ENGINE_OVERHEAT"},
    {"desc": "Overheat - smell", "msg": "smells like sweet burning syrup from the engine block", "expected": "ENGINE_OVERHEAT"},
    {"desc": "Overheat - gauge pegged", "msg": "temp gauge is pegged at H", "expected": "ENGINE_OVERHEAT"},
    {"desc": "Overheat - fan off", "msg": "radiator fan never kicks on and engine is roasting", "expected": "ENGINE_OVERHEAT"},
    {"desc": "Overheat - legs burning", "msg": "legs are burning from the engine heat and losing power", "expected": "ENGINE_OVERHEAT"},
    {"desc": "Overheat - boiling", "msg": "coolant is bubbling and boiling over", "expected": "ENGINE_OVERHEAT"},

    # FAULT CATEGORY: CHAIN_SLACK
    {"desc": "Chain Slack - slapping", "msg": "I hear the chain slapping the metal swingarm", "expected": "CHAIN_SLACK"},
    {"desc": "Chain Slack - rear wheel clicking", "msg": "clicking sound from rear wheel when pushing", "expected": "CHAIN_SLACK"},
    {"desc": "Chain Slack - jerky", "msg": "throttle response is very jerky because the drive chain is loose", "expected": "CHAIN_SLACK"},
    {"desc": "Chain Slack - coasting noise", "msg": "loud clatter from the chain sprocket area while coasting", "expected": "CHAIN_SLACK"},
    {"desc": "Chain Slack - khut khut", "msg": "chain is making a khut khut sound", "expected": "CHAIN_SLACK"},
    {"desc": "Chain Slack - jumping teeth", "msg": "chain feels like it jumps teeth on the rear sprocket", "expected": "CHAIN_SLACK"},
    {"desc": "Chain Slack - too much play", "msg": "excessive chain play and rattling", "expected": "CHAIN_SLACK"},

    # FAULT CATEGORY: OIL_LOW
    {"desc": "Oil Low - pressure light", "msg": "the little oil can symbol is glowing red on my dash", "expected": "OIL_LOW"},
    {"desc": "Oil Low - sight glass", "msg": "checked the engine window and I don't see any mobil", "expected": "OIL_LOW"},
    {"desc": "Oil Low - tapping noise", "msg": "engine is making a loud ticking and knocking sound", "expected": "OIL_LOW"},
    {"desc": "Oil Low - valves loud", "msg": "valves are tapping very loudly and sounds harsh", "expected": "OIL_LOW"},
    {"desc": "Oil Low - dry dipstick", "msg": "dipstick is totally dry no oil left", "expected": "OIL_LOW"},
    {"desc": "Oil Low - clattering", "msg": "loud clattering from inside the engine block", "expected": "OIL_LOW"},
    {"desc": "Oil Low - warning on braking", "msg": "oil warning light flashes when I brake hard", "expected": "OIL_LOW"},

    # UNRELATED (Should be UNKNOWN)
    {"desc": "Unrelated - tyre pressure", "msg": "what should the front tyre pressure be?", "expected": "UNKNOWN"},
    {"desc": "Unrelated - helmet", "msg": "recommend a good full face helmet under 5000", "expected": "UNKNOWN"},
    {"desc": "Unrelated - indicators", "msg": "my left indicator is not blinking anymore", "expected": "UNKNOWN"},
    {"desc": "Unrelated - purchase", "msg": "is the classic 350 a good bike to buy?", "expected": "UNKNOWN"},
    {"desc": "Unrelated - greeting", "msg": "hi good morning mechanic", "expected": "UNKNOWN"},
    {"desc": "Unrelated - cost", "msg": "how much does it cost to change the oil?", "expected": "UNKNOWN"},
    {"desc": "Unrelated - exhaust", "msg": "which exhaust pipe is best for loud sound", "expected": "UNKNOWN"},
    {"desc": "Unrelated - license", "msg": "how do I get my driving license", "expected": "UNKNOWN"},

    # AMBIGUOUS (Should be UNKNOWN)
    {"desc": "Ambiguous - won't start", "msg": "bike won't start", "expected": "UNKNOWN"},
    {"desc": "Ambiguous - brakes bad", "msg": "my brakes are bad", "expected": "UNKNOWN"},
    {"desc": "Ambiguous - broken", "msg": "it is completely broken", "expected": "UNKNOWN"},
    {"desc": "Ambiguous - clicking (vague)", "msg": "it makes a clicking noise", "expected": "UNKNOWN"},
    {"desc": "Ambiguous - feels weird", "msg": "the ride feels very weird today", "expected": "UNKNOWN"},
    {"desc": "Ambiguous - weird sound", "msg": "making a weird sound", "expected": "UNKNOWN"},
    {"desc": "Ambiguous - help", "msg": "I have an issue please help", "expected": "UNKNOWN"},

    # VAGUE CLICKING & CONTEXT CHECKS
    {"desc": "Vague clicking 1", "msg": "just clicking", "expected": "UNKNOWN"},
    {"desc": "Vague clicking 2", "msg": "my bike clicks", "expected": "UNKNOWN"},
    {"desc": "Vague clicking 3", "msg": "hearing a click", "expected": "UNKNOWN"},
    {"desc": "Context Starter 1", "msg": "clicking when pressing self start", "expected": "BATTERY_DEAD"},
    {"desc": "Context Starter 2", "msg": "hit starter button and it just clicks", "expected": "BATTERY_DEAD"},
    {"desc": "Context Engine 1", "msg": "engine clicking while idling", "expected": "OIL_LOW"},
    {"desc": "Context Engine 2", "msg": "clicking sound from engine block", "expected": "OIL_LOW"},
    {"desc": "Context Wheel 1", "msg": "chain is clicking when rolling", "expected": "CHAIN_SLACK"},
    {"desc": "Context Wheel 2", "msg": "rear wheel clicks when pushing", "expected": "CHAIN_SLACK"},

    # NEW FAULT CATEGORIES (9 EXPANDED DOMAINS)
    {"desc": "Clutch Slipping 1", "msg": "clutch is slipping and rpm shoots up without acceleration", "expected": "CLUTCH_SLIPPING"},
    {"desc": "Clutch Slipping 2", "msg": "burning clutch smell on steep uphill climb", "expected": "CLUTCH_SLIPPING"},
    {"desc": "Fuel Delivery 1", "msg": "bike bogs down and sputters when twisting throttle", "expected": "FUEL_DELIVERY_FAULT"},
    {"desc": "Fuel Delivery 2", "msg": "petrol leaking from carburetor overflow pipe and stalling", "expected": "FUEL_DELIVERY_FAULT"},
    {"desc": "Ignition Misfire 1", "msg": "engine misfiring and loud backfire from silencer", "expected": "SPARK_IGNITION_MISFIRE"},
    {"desc": "Ignition Misfire 2", "msg": "spark plug fouled black with carbon causing rough idle", "expected": "SPARK_IGNITION_MISFIRE"},
    {"desc": "Charging Stator 1", "msg": "new battery keeps dying after riding and rectifier is hot", "expected": "CHARGING_STATOR_FAULT"},
    {"desc": "Charging Stator 2", "msg": "multimeter shows 12.1v while engine is running no charging", "expected": "CHARGING_STATOR_FAULT"},
    {"desc": "Tyre Hazard 1", "msg": "handlebar wobbling violently at 70 kmph", "expected": "TYRE_WHEEL_HAZARD"},
    {"desc": "Tyre Hazard 2", "msg": "bulge on rear tyre sidewall and slow puncture", "expected": "TYRE_WHEEL_HAZARD"},
    {"desc": "Suspension Leak 1", "msg": "oil leaking down front fork tube blown fork seal", "expected": "SUSPENSION_FORK_LEAK"},
    {"desc": "Suspension Leak 2", "msg": "front suspension bottoms out hard over potholes", "expected": "SUSPENSION_FORK_LEAK"},
    {"desc": "Air Intake 1", "msg": "air filter is completely choked with dust and black smoke", "expected": "AIR_INTAKE_CLOGGED"},
    {"desc": "Air Intake 2", "msg": "mileage dropped suddenly and bike feels choked at throttle", "expected": "AIR_INTAKE_CLOGGED"},
    {"desc": "ABS Sensor 1", "msg": "abs warning light stays on while riding above 10 kmph", "expected": "ABS_SENSOR_FAULT"},
    {"desc": "ABS Sensor 2", "msg": "rear wheel locked up and abs tone ring is bent", "expected": "ABS_SENSOR_FAULT"},
    {"desc": "Exhaust Smoke 1", "msg": "blue smoke coming out of exhaust pipe when revving", "expected": "EXHAUST_SMOKE_LEAK"},
    {"desc": "Exhaust Smoke 2", "msg": "exhaust header gasket blown with loud ticking leak", "expected": "EXHAUST_SMOKE_LEAK"},
]

print(f"\n--- Testing API Endpoints ({len(test_cases)} cases) ---")
passed = 0
for tc in test_cases:
    data = {
        "message": tc['msg'],
        "motorcycleModel": "Royal Enfield Classic 350"
    }
    try:
        response = requests.post(url, json=data)
        if response.status_code == 200:
            res_json = response.json()
            pred = res_json['fault']
            is_pass = (pred == tc['expected'])
            if is_pass: passed += 1

            status = "[PASS]" if is_pass else "[FAIL]"
            print(f"{status} {tc['desc']}")
            print(f"  Input: '{tc['msg']}'")
            print(f"  Expected: {tc['expected']} | Predicted: {pred} | Conf: {res_json['confidence']}")
            print(f"  Reply: {res_json['reply']}")
        else:
            print(f"[ERROR] Test failed with status {response.status_code}: {response.text}")
    except Exception as e:
        print(f"[ERROR] Error testing {tc['desc']}: {e}")

print(f"\n--- Final Results: {passed}/{len(test_cases)} Passed ---")

print("\nShutting down server...")
server_process.terminate()
server_process.wait()
print("Done.")
