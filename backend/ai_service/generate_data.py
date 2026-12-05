"""
Generates MotoBuddy AI training datasets:
1) data/symptoms.csv       (16 fault domains + AMBIGUOUS + UNRELATED)
2) data/voice_intents.csv  (12 spoken voice-assistant rider intents)
3) data/acoustic_features.csv (500 DSP feature rows synthesized from 5 engine acoustic regimes)
"""

import os
import sys
import numpy as np
import pandas as pd

sys.path.insert(0, os.path.dirname(__file__))
from audio_analyzer import ACOUSTIC_FEATURE_COLUMNS, extract_audio_features


fault_data = {
    "BATTERY_DEAD": [
        "rapid clicking sound when pressing self start", "just hear a click and dash resets",
        "totally dead no lights on meter", "nothing happens when I press start button",
        "dash goes black when starting", "starter relay clicking but no crank", "won't start just clicks rapidly",
        "ignition on but no fuel pump prime sound", "dead battery completely lifeless",
        "hit the starter and entire electrical dies", "starter solenoid clicks repeatedly",
        "headlight turns off completely when pressing ignition", "doesn't try to crank at all no sound",
        "no current to the bike", "turn the key and meter console is blank",
        "rapid machine gun clicking from under the seat", "bike makes a buzzing click sound and stops",
        "battery is completely flat zero voltage", "left the key on now it won't self start",
        "won't jump start just clicking noise", "starter button does absolutely nothing",
        "battery voltage is 10v or lower", "headlights don't even turn on",
        "zero response from starter motor", "just a single loud click from relay",
        "fast clicking noise when hitting the start button", "meter screen flashes and clicks",
        "bike is completely bricked no power", "no clicking, no crank, completely dead",
        "lights are super dim and just clicks", "fuel pump doesn't whine when key turned",
        "pressing self start kills the dash", "battery is fully dead need replacement",
        "won't turn over just a relay click", "starter relay chatters",
        "chattering noise from under seat when starting", "dead as a doornail won't crank",
        "need a new battery no charge", "nothing but a click from side panel",
        "starter makes no sound at all", "no electrical power anywhere",
        "instrument cluster is dead", "bike won't wake up",
        "no starter clicking just absolute silence", "rapid fire clicking from battery area",
        "starter solenoid is just clicking", "lights drop out when pressing start",
        "completely dead battery", "no horn no lights no start", "self start not engaging just click",
        "when i push the button the display turns off completely", "even the horn doesn't work when i turn the key",
        "meter console goes blank when i use self start", "ignition is on but no whine from fuel pump",
        "self start nahi le rahi just click sound", "speedometer totally dark when key turned on",
        "battery clamp loose sparking and zero dash lights", "main 20a fuse keeps blowing no power on key turn",
        "kill switch issue or completely dead cell zero voltage", "electric start totally silent even horn is dead",
        "scooter self start clicks under seat and console shuts off", "battery terminal corroded with white powder no start",
        "starter relay buzzes fast like machine gun no crank", "press start button dash reboots immediately",
        "key turned on neutral light doesn't even glow"
    ],
    "BATTERY_WEAK": [
        "cranks very slowly", "sluggish turnover when cold", "struggles to spin the engine",
        "weak crank takes time to fire", "takes a long time cranking before starting",
        "barely cranks over in the morning", "starter motor sounds very weak",
        "have to hold the self start for 5 seconds", "slow crank", "feels like the battery is weak",
        "turns over but very slowly", "engine spins slow like low power",
        "starter sounds tired and slow", "cranks a few times then stops",
        "needs a push start to turn over fast enough", "sluggish start in the winter morning",
        "struggles to crank when cold", "slow engine rotation from starter",
        "weak battery crank", "starter is dragging", "hard to start turns very slow",
        "cranking speed is very low", "barely makes it past compression stroke",
        "lights dim heavily while cranking slowly", "sounds like it barely has enough current",
        "engine rotating very sluggishly", "weak starter noise",
        "slow rrr rrr rrr sound when starting", "cranks sluggishly", "battery seems weak",
        "not enough power to spin engine fast", "struggling to start self",
        "starter turns but barely", "very slow cranking speed",
        "takes 5 seconds of cranking to fire up", "starts but sounds weak",
        "slow crank when engine is hot", "battery struggling to provide amps",
        "tired starter motor sound", "engine turning over weak", "slow chug chug sound",
        "cranks but sounds dying", "weak turnover", "sluggish engine spin",
        "barely spinning the flywheel", "sounds weak when pressing self start",
        "starter sounds lazy", "lazy cranking", "takes forever to turn over", "starts slow low voltage",
        "headlight dims heavily while cranking", "really hard to start in the mornings cranks super slow",
        "self start slow ghum raha hai in morning", "starter barely spins engine twice then fades out",
        "battery is 3 years old cranks very slowly after parking overnight",
        "voltage drops to 9 volts while self starting", "starter engages sluggishly after short rides",
        "takes multiple long crank attempts to turn over in winter", "kick start works easily but self start cranks weakly",
        "scooter cranks slowly like weak battery amps"
    ],
    "BRAKES_FLUID_LOW": [
        "spongy brake lever", "front brakes feel soft", "brake lever pulls to the accelerator",
        "have to pump brakes to get pressure", "no resistance on front brake lever",
        "rear brake pedal goes down fully", "spongy feeling when braking",
        "mushy brakes need bleeding", "brake fluid looks low in reservoir",
        "brakes are weak lever travels too far", "lever touches the grip",
        "soft brake pedal travel", "no brake pressure in lines", "have to pump the lever to stop",
        "brake fluid is below minimum level", "air in the brake lines",
        "brakes feel squishy", "squishy front brake", "pedal goes straight to the exhaust",
        "lost all front brake pressure", "lever feels like a sponge",
        "brake master cylinder is empty", "no stopping power lever goes to bar",
        "rear brake has no feel or bite", "brakes fading completely",
        "brake lever travel is huge", "soft pull on the brake", "spongy disc brakes",
        "lever comes all the way back to handle", "no bite from the brakes just soft",
        "feels mushy when stopping the bike", "brake fluid leaking from hose",
        "master cylinder leaking fluid", "air bubbles in brake reservoir",
        "need to bleed the brakes", "brake line pressure is gone", "lost rear brake pressure",
        "front brake is useless lever travels completely", "lever pulls way too easily",
        "no firmness in the lever", "brakes feel spongy and weak", "brake pedal sinks to bottom",
        "soft lever pull", "squishy disc brakes", "fluid is dry in window",
        "empty brake fluid reservoir", "brake line leak no pressure", "mushy brake lever",
        "no resistance in brake", "brakes need pumping to work",
        "rear pedal goes straight to the silencer", "master cylinder reservoir window is totally dry",
        "dot 4 brake fluid weeping from banjo bolt", "front disc brake lever goes all the way to throttle grip",
        "brake line has air bubbles causing soft pedal", "lost rear disc pressure pedal sinks effortlessly",
        "brakes require pumping twice before catching on highway", "brake fluid level dropped well below lower line",
        "master cylinder piston seal leaking brake oil onto handlebar"
    ],
    "BRAKES_PADS_WORN": [
        "squealing noise when braking", "grinding sound from front wheel when stopping",
        "metal on metal scraping when braking", "brakes are squeaking badly",
        "loud screeching from disc pad", "brake pads look thin", "scraping noise from disc",
        "pulsing and grinding from caliper", "high pitched squeal when applying brake",
        "loud crunching from brake caliper", "metal grinding when I stop the bike",
        "brakes screaming like metal", "pads are down to the backing plate",
        "grooves in the brake rotor disc", "screeching sound when stopping",
        "grinding noise from brake shoe", "scraping sound from front brakes",
        "rear brakes squealing loudly", "worn out brake pads metal to metal",
        "pads are completely gone", "metal to metal sound from wheels",
        "horrible grinding noise when I pull the brake lever", "brake pads need replacing",
        "squeaking from the front tyre when stopping", "loud squeak when I apply brakes",
        "brakes grinding on the rotor", "rotors are getting scratched up", "screaming disc brakes",
        "pads are paper thin", "metal grinding feel in the lever", "loud scraping from front wheel",
        "screeching brakes", "horrible brake noise", "squealing disc brakes",
        "front brakes grinding", "rear brakes scraping", "worn brake shoe",
        "pads hitting the rotors", "metal rubbing metal sound", "brake screech sound",
        "grinding feeling in the brake pedal", "rough braking noise", "squeak when I brake",
        "loud squeal from caliper", "scraping brake pads", "metal backing plate rubbing disc",
        "pads look worn out", "need new brake pads", "brakes squeal loudly in traffic",
        "loud squeaking noise from the calipers", "pulsing and grinding coming from the front rotor",
        "front brake caliper stuck and scraping rotor", "brake pad jammed causing front wheel drag and squeal",
        "disc pad rubbing continuously making kich kich sound", "rear drum brake shoe squealing loudly in rain",
        "brake disc getting hot and making metallic grinding noise", "sintered pads worn under 1mm scraping steel disc",
        "brake binding wheel feels tight with screeching noise"
    ],
    "ENGINE_OVERHEAT": [
        "engine overheating warning light is on", "radiator fan not spinning and engine very hot",
        "white smoke from radiator and engine area", "temp gauge is pinned to the max redline",
        "coolant boiling over from reservoir", "bike smells like burning coolant",
        "temperature warning flashing on dash", "engine gets excessively hot in traffic",
        "feels extremely hot between my legs and smells sweet", "radiator is steaming",
        "coolant leaking everywhere from overflow", "bike is overheating",
        "temperature gauge is in the red zone", "temp gauge pegged at H",
        "engine is running too hot", "coolant bubbling in the reservoir",
        "spitting coolant out the overflow tube", "sweet burning smell from engine",
        "steam coming from radiator fins", "radiator fan never kicks on",
        "engine shut off from heat", "overheat light came on meter console",
        "red temperature light glowing", "running dangerously hot", "coolant is boiling",
        "smoke pouring off the engine block", "radiator is leaking and super hot",
        "bike overheating in heavy traffic", "temp gauge at 100 percent", "engine is roasting",
        "legs are burning from engine heat", "coolant light is illuminated", "high temp warning",
        "radiator fan broken bike hot", "steam from the engine casing",
        "hissing and steaming from radiator", "coolant overflow is boiling over",
        "running very hot losing power", "overheating at idle", "temp light illuminated in red",
        "engine block is smoking", "smells like hot metal and sweet coolant",
        "temp needle in the red", "max temperature reached warning", "bike is too hot to ride",
        "radiator is boiling over", "engine temperature critical warning",
        "warning light for heat", "smoking and hot engine", "engine overheating",
        "red thermometer light came on while stuck in traffic", "smells like sweet burning syrup from the engine block",
        "engine garam ho raha hai traffic mein temp light glowing", "coolant expansion bottle totally dry and engine very hot",
        "radiator cooling fan fuse blown causing high temp alert", "green coolant dripping under radiator hose",
        "radiator fins clogged with mud causing extreme heat", "bike overheats and switches off in slow city traffic"
    ],
    "CHAIN_SLACK": [
        "chain rattling while rolling", "clicking sound from rear wheel when pushing",
        "chain feels very loose", "jerky acceleration and chain noise", "chain slipping on sprocket",
        "metal clacking from left side when riding", "too much chain play", "snatchy throttle response",
        "chain looks saggy", "rattling noise near rear sprocket", "chain slapping the swingarm",
        "clacking noise when letting off throttle", "chain is hanging down", "very loose chain",
        "jerky when getting on the gas", "chain jumps teeth on sprocket",
        "popping sound from chain area", "chain hitting the exhaust or guard",
        "loud rattle from the drive chain", "chain tension is way off", "slack in the drive chain",
        "chain requires adjustment", "clunking sound from chain", "chain bouncing around over bumps",
        "chain noise when coasting", "chain sprocket making khut khut sound",
        "chain feels sloppy", "throttle feels jerky from loose chain", "chain slapping sound",
        "loose chain slapping swingarm", "chain clatter", "loud chain noise when rolling",
        "drive chain is slapping", "drive chain is loose", "excessive chain slack",
        "chain clanking sound", "chain hitting swingarm guard", "chain is too slack",
        "jerky ride from loose chain", "chain rattle sound", "chain clank", "chain sounds terrible",
        "snatchy ride chain", "chain is dragging", "chain jumping on sprocket teeth",
        "loose drive chain noise", "chain needs tightening", "chain play is huge",
        "clacking from chain area", "chain is loose need adjustment", "rear wheel clicking when moving forward",
        "rear wheel clicks when pushing", "chain is dry and noisy",
        "chain is rusted orange with tight and loose spots", "rear sprocket teeth look hooked like shark fins",
        "chain guard clanking every bump", "tight spot in drive chain causing jerky roll",
        "loud kach kach sound from drive chain when shifting down", "drive chain fell off rear sprocket"
    ],
    "OIL_LOW": [
        "mobil level below min mark in sight glass", "engine sounds louder than usual and knocking",
        "low oil pressure light is on", "can't see any oil in the window", "engine ticking noise when idling",
        "dipstick shows no oil", "oil warning light is red", "engine smells like burnt oil",
        "valves tapping loudly", "oil window empty", "red oil can light on dash",
        "engine knocking sound", "loud ticking from engine block", "no oil visible in the sight glass",
        "oil pressure warning light", "engine sounds clacky and harsh", "loud clattering from the engine",
        "oil light flashes on braking", "valves sound very noisy", "engine is seizing up",
        "metal clanking from inside engine block", "ran out of engine oil", "oil is completely gone",
        "dipstick is dry no oil", "oil pressure indicator on", "engine ticking sound",
        "knocking noise from bottom end of engine", "engine tapping noise", "needs engine oil",
        "oil level is empty", "low engine oil", "oil indicator is glowing red", "ticking valves",
        "loud engine knock under load", "engine sounds harsh and loud", "no oil pressure",
        "oil light illuminated", "sight glass is dry", "engine knocking sound tapping",
        "loud valve train noise", "clattering engine noise", "oil level critical",
        "engine oil light came on", "engine ticking loudly", "smells like burning engine oil",
        "oil leak and no oil left", "ticking from the top end", "engine knocking under load",
        "low oil pressure warning", "no engine oil left in crankcase",
        "the little oil can symbol is glowing red on my dash", "checked the engine window and i don't see any mobil",
        "mobil oil kam ho gaya hai engine tapping sound", "loud kat kat kat tappet ticking noise from head",
        "drain bolt leaking engine oil puddle under bike", "oil sump gasket dripping black engine oil",
        "clicking sound from engine block while idling", "engine rattling like loose marbles from dry top end"
    ],
    "CLUTCH_SLIPPING": [
        "clutch is slipping when accelerating", "high rpm but bike not picking up speed",
        "rpm shoots up without acceleration", "burning clutch smell on steep climb",
        "clutch lever has zero free play", "hard to shift gears and stuck in neutral",
        "gearbox feels stiff and false neutrals", "bike revs high in 4th gear without pulling",
        "clutch plates feel worn out", "clutch engages at the very end of lever release",
        "bike creeps forward with clutch pulled in", "clutch drag makes neutral impossible at traffic light",
        "clutch cable feels tight and sticky", "losing pickup even though engine revs high",
        "clutch slipping in higher gears", "gear shifting is clunky and hard",
        "clutch burns and slips uphill", "lever vibrates and clutch slips",
        "sudden pickup loss when twisting throttle hard", "clutch springs feel weak",
        "engine screams but speed does not increase", "clutch lever feels loose and sloppy",
        "shifting gears crunches loudly", "cannot find neutral when engine is hot",
        "clutch plate burnt smell", "slips when overtaking on highway",
        "clutch biting point is way too high", "stiff clutch cable snapping soon",
        "bike jerks when releasing clutch lever", "chattering from clutch cover when taking off",
        "clutch noise disappears when lever is pulled", "transmission slips under hard throttle",
        "gearbox refuses to downshift cleanly", "clutch pedal or lever not returning",
        "used wrong oil now clutch slips", "clutch is dead no power to rear wheel",
        "engine revs like crazy in gear", "gear pops out of second gear",
        "clutch feels spongy or cable frayed", "slipping clutch on uphill ride",
        "pickup nahi de rahi rpm badh raha hai", "scooter cvt belt slipping and vibrating at launch",
        "activa shudders and slips on taking off", "clutch friction plates glazed no pull in 3rd gear",
        "false neutral between 4th and 5th gear every shift", "clutch release bearing whining noise at idle",
        "scooter variator rollers noisy losing hill climb pickup",
        "rpm increases quickly without accelerating bike speed", "clutch engages suddenly causing lurch forward",
        "hard clutch lever pull hand hurts in city", "transmission clutch cable snapped at perch",
        "no torque transmission when twisting throttle high rpm", "gearbox false neutral while shifting rapidly"
    ],
    "FUEL_DELIVERY_FAULT": [
        "bike bogs down when twisting throttle", "engine sputters and hesitates on acceleration",
        "fuel injector seems clogged", "stalling at traffic lights when idling",
        "fuel pump whines loudly or cuts out", "bike feels starved of petrol at high speed",
        "jerks and stalls like running out of fuel", "carburetor overflowing petrol",
        "petrol leaking from carburetor overflow pipe", "engine dies when giving full throttle",
        "missing fuel supply during highway ride", "hesitation when opening throttle",
        "bike stalls immediately after starting", "fuel line might be blocked",
        "engine cuts out intermittently under load", "fuel smell leaking near tank or injector",
        "low fuel pressure from pump", "bike refuses to rev past 5000 rpm",
        "surging speed at steady throttle", "idle rpm fluctuates up and down wildly",
        "petrol tap or fuel petcock clogged", "water in fuel tank causing sputtering",
        "engine dies when bike leans or hits bumps", "bike stalls when pulling clutch at stops",
        "carburetor needs cleaning bike stalls", "efi check engine light with fuel hesitation",
        "fuel injector spraying poorly", "throttle delay and flat spot",
        "sputtering after refueling at local pump", "cannot maintain highway speed feels choked",
        "engine cuts off randomly while riding", "starts then dies after 3 seconds",
        "petrol not reaching carburetor", "dirty fuel filter starving engine",
        "choke needed even when engine is warm", "poor fuel delivery sputtering",
        "fuel pump stops priming on hot days", "vapor lock in petrol hose",
        "petrol dripping from fuel injector o ring", "bike loses fuel power climbing steep incline",
        "carburetor float needle stuck overflowing fuel", "fuel tank vacuum lock stalls after 10 minutes",
        "engine hesitates when twisting grip quickly", "fuel rail pressure low stalling",
        "bike band ho jaati hai red signal pe idling low", "petrol pipeline jammed sputtering in reserve",
        "engine coughs and dies on closing throttle at signals", "fuel pump cut out in hot sun stalling mid road",
        "water inside petrol tank after monsoon rain", "idle stalling repeatedly even when engine is warm",
        "clogged injector spray starvation on full throttle", "carburetor jet dirt sputters and stalls",
        "fuel strainer blocked starves engine of petrol", "bike hiccups and jerks from fuel shortage",
        "fuel pump not buzzing on key ignition", "efi injector warning with sudden bogging",
        "runs only on choke stalls when choke closed", "engine shuts off when opening throttle rapidly",
        "fuel pump relay clicking fuel starvation stalling", "petrol starvation uphill carburetor bowl runs dry",
        "fuel tank vent clogged vacuum starves petrol supply", "dirty petrol clogged inline fuel filter sputtering",
        "efi fuel pressure regulator weak stalling on idle", "float bowl overflowing petrol leaking out overflow hose",
        "bike lunges forward and stalls from fuel cut", "engine dies after 15 km from fuel tank vacuum lock",
        "kinked petrol pipe under tank cutting fuel flow", "carburetor pilot jet blocked refuses to idle",
        "injector cleaning needed misfuels and stalls under load", "petrol tap reserve mode still starving engine"
    ],
    "SPARK_IGNITION_MISFIRE": [
        "engine misfiring and popping from exhaust", "loud backfire bang from silencer",
        "spark plug is fouled black with carbon", "bike jerks and misses a beat while cruising",
        "rough idling and engine misses strokes", "hard cold start even though starter cranks strong",
        "engine cuts out in rain due to wet spark plug", "ignition coil misfire under acceleration",
        "popping and crackling noise when decelerating", "single cylinder feels like missing ignition",
        "cranks fast and strong but refuses to ignite", "weak spark from spark plug lead",
        "spark plug cap is loose or cracked", "misfire at low rpm",
        "bike shudders and hesitates like ignition cut", "unburnt fuel smell and misfiring",
        "exhaust backfiring loudly when off throttle", "bike stalled in heavy rain won't fire up",
        "intermittent spark loss when hot", "engine vibrates badly from misfire",
        "ignition switch cuts spark over bumps", "spark plug ceramic cracked",
        "strong crank no ignition fire", "sputtering and popping through intake",
        "fouled spark plug causing rough idle", "misfiring after pressure washing bike",
        "weak ignition coil hot weather failure", "no spark at plug when cranking",
        "engine runs on one cylinder intermittently", "stumbles and backfires on throttle",
        "ht coil wire arcing sparks in dark", "spark plug electrode burnt out gap huge",
        "miss firing sound from engine cylinder", "ignition pickup coil failing when warm",
        "spark plug wet with petrol no spark", "random ignition cut at 60 kmph",
        "engine jerks with loud silencer bang", "crank sensor misfire error",
        "missing maar rahi hai while riding on throttle", "silencer me patakha bang sound off throttle",
        "cranks fast but spark missing no combustion", "bike shuts off riding through deep rain water",
        "spark plug adapter loose cutting out over potholes", "intermittent missing beat at 4000 rpm",
        "wet spark plug boot misfires in heavy downpour", "burnt spark plug tip causing uneven firing",
        "engine missing strokes with loud silencer backfire", "faulty ignition coil cutting spark when engine warms up",
        "fouled plug gap too wide rough idle", "exhaust popping backfire every deceleration"
    ],
    "CHARGING_STATOR_FAULT": [
        "new battery keeps dying after riding", "battery drains while riding with headlight on",
        "rectifier regulator unit gets burning hot", "headlight flickers bright and dim with engine rpm",
        "stator coil burnt out not charging battery", "voltage stays at 12v even when revving",
        "charging warning light glowing on dash", "battery overcharging above 15 volts and boiling",
        "alternator not recharging battery", "melted wires on rectifier connector",
        "bike dies while riding because battery went flat", "voltage drops when turning on headlight",
        "battery died twice this week after short rides", "rr unit failure no charging current",
        "dim lights at idle getting bright only at high rpm", "electrical system cuts out at night",
        "3 phase stator yellow wires burnt", "battery refuses to hold charge from bike",
        "multimeter shows 12.1v while engine is running", "dash voltage reading too low while riding",
        "alternator charging fault", "regulator rectifier burnt smell",
        "dead battery even after 1 hour highway ride", "headlight bulb keeps blowing from overvoltage",
        "low voltage warning while cruising", "charging circuit not working",
        "stator winding shorted", "battery dies overnight or mid trip",
        "magneto coil not generating charging volts", "battery charging voltage stays under 13v",
        "rectifier fuse blows repeatedly", "headlights dim when braking and horn drains battery",
        "alternator output zero amps", "rr unit connector melted and smoking",
        "naya battery bhi drain ho jaata hai two days", "battery charger works fine but bike doesn't recharge it",
        "meter shows low battery warning while riding highway", "headlight dims when engine revs or horn pressed",
        "stator pickup coil burnt out no charging output", "rr regulator unit boiling battery acid",
        "charging voltage stays below 12.4v when revving", "alternator stator connector melted under side panel",
        "battery keeps getting drained while riding", "headlights dim down and battery dies mid journey",
        "rectifier regulator not charging new battery", "voltage fluctuates wildly above 15v blowing bulbs",
        "charging circuit broken new battery went dead", "three phase stator resistance dead no charge",
        "charging voltage only 12.2v at 4000 rpm not 14.2v", "stator coil ac output low alternator failing",
        "rectifier diode shorted draining battery overnight", "charging system voltage spikes to 16v blowing bulbs",
        "magneto alternator winding burnt brown inside cover", "battery goes dead every three days despite new cell",
        "voltage drops at higher rpm instead of climbing", "melted 3 pin stator socket beside battery tray",
        "regulator rectifier case scalding hot zero charge", "charging fuse melts from shorted rr regulator",
        "stator grounding out to engine case draining battery", "headlight pulses dim bright failing regulator unit"
    ],
    "TYRE_WHEEL_HAZARD": [
        "handlebar wobbling violently at 70 kmph", "front wheel headshake when letting go of bars",
        "bulge or bubble on tyre sidewall", "slow puncture nail stuck in rear tyre",
        "tyre keeps losing air every two days", "vibration and thumping from bent wheel rim",
        "rear tyre feels squirmy and sliding in corners", "tyre tread is completely bald",
        "worn wheel bearings making wheel rock side to side", "uneven cupping wear on front tyre",
        "flat tyre on highway", "hissing air leak from tyre valve stem",
        "spoke wheel rim out of true wobbling", "cracks in dry rotted tyre rubber",
        "front wheel shakes when braking or cruising", "rear wheel feels loose on axle",
        "severe vibration from unbalanced tyre", "tube punctured losing air rapidly",
        "tyre sidewall cracked and damaged", "wobble in steering at highway speed",
        "bump feel every wheel rotation", "rim dented after hitting deep pothole",
        "wheel bearing grinding noise", "rear tyre slips even on dry tarmac",
        "front wheel feels unstable over grooves", "tyre losing pressure quickly",
        "metal nail embedded in rear tire tread", "front tyre wobbles badly above 60",
        "tubeless tyre leaking around rim bead", "worn out tire threads showing cord",
        "loose spokes making wheel wobble", "rear tire flat sudden air loss",
        "my front tyre pressure keeps dropping every day", "low tyre air pressure making steering heavy",
        "handlebar pulling strongly to the left while riding", "rear tyre leaking air around puncture strip",
        "wheel alignment off bike wobbles over 65 kmph", "rear hub bearing making grinding noise and play",
        "front tyre bubbling sidewall deformation", "puncture air hiss from rear tubeless valve",
        "flat front tire losing air after hitting pothole", "tyre tread depth gone smooth slipping on wet road",
        "steering headshake and front wheel wobble at 70", "nail stuck inside tubeless tyre leaking slowly",
        "cracked dry rotted sidewall bulging outward", "bent alloy rim vibrating violently at speed",
        "worn rear wheel bearings wobbling laterally", "rear tire burst slow air leak on highway"
    ],
    "SUSPENSION_FORK_LEAK": [
        "oil leaking down front fork tube", "front fork oil seal is blown",
        "fork stanchion is wet with greasy oil ring", "front suspension bottoms out hard over potholes",
        "loud clunk from front forks over bumps", "rear monoshock bouncing like a pogo stick",
        "fork oil dripping near front brake disc", "front suspension feels way too soft and dives",
        "rear shock absorber leaking oil", "stiff harsh suspension not absorbing bumps",
        "fork dust seal cracked and weeping oil", "front end wobbles in corners from bad shock",
        "rear suspension squeaks over speed breakers", "fork seal leaking after trail ride",
        "front brake dive is excessive", "oil stain on lower fork leg",
        "front forks feel uneven left and right", "rear spring lost all damping",
        "clunking sound from steering head or forks", "blown fork seal leaking",
        "fork chrome tube scratched and leaking oil", "suspension hitting bump stop hard",
        "greasy oil ring on front shocker pipe", "front shocker oil seal burst",
        "rear shocker bottoming out with pillion", "fork seal weeping fluid on fender",
        "front suspension clanks when hitting speed bump", "broken shock absorber oil leak",
        "telescopic fork leaking hydraulic oil", "rear monoshock spring feels dead",
        "handlebar cone set loose clicking over speed breakers", "steering neck bearing play clunking under front brake",
        "usd fork tube leaking hydraulic oil onto front fender", "rear shock oil wet and spring completely bouncy",
        "front shocker bottoming out thud on speed bumps", "damaged chrome inner fork pipe tearing dust seal",
        "hydraulic fork oil leaking down brake leg", "worn out front fork seal greasy black dirt ring",
        "suspension fork leaking oil on mudguard", "pogo bouncing rear shock absorber no rebound damping",
        "heavy dive on braking front fork springs soft", "front shocker oil dripping near caliper bolt",
        "knocks sharply at fork top when going over potholes", "rear monoshock oil leaking on swingarm",
        "cone set bearing play clacking on front brake", "fork leg oil stain after riding trail",
        "front fork oil leaking onto brake rotor and caliper", "blown shock absorber oil damping gone soft",
        "hydraulic fork stanchion seal torn oozing grease", "rear coilover shock oil wet losing rebound",
        "suspension fork tube seals weeping grease after mud", "soft spongy front forks bottoming out on speed breakers",
        "front shocker oil dripping near axle clamp", "motorcycle front forks diving sharply under light braking"
    ],
    "AIR_INTAKE_CLOGGED": [
        "air filter is completely choked with dust", "black smoke from exhaust and sluggish pickup",
        "mileage dropped suddenly and bike feels choked", "engine suffocating at full throttle",
        "dirty airbox filter starving engine of air", "heavy black soot on spark plug and exhaust",
        "throttle feels dull and breathless at high rpm", "airbox breather tube full of oil sludge",
        "poor acceleration after dusty off road trip", "engine bogs from clogged air intake",
        "fuel consumption doubled with black smoke", "bike feels breathless climbing hills",
        "air filter soaked in oil or water", "intake boot cracked letting dust in",
        "choked air intake reducing top speed", "sluggish response and rich fuel smell",
        "air filter clogged with mud and dirt", "rich running black soot from choked air filter",
        "engine gasping for air above 4000 rpm", "airbox snorkel blocked causing low power",
        "foam air filter torn and dirty", "fuel mileage dropped from 35 to 18 with black smoke",
        "bike feels suffocated when opening air throttle", "clogged air cleaner element",
        "air intake box full of dust and debris", "engine choking at high rpm clean air filter",
        "very poor pickup and black exhaust soot", "air filter element completely black and blocked",
        "intake rubber manifold leaking air", "engine sluggish because air filter is dirty",
        "mileage dropped from 45 to 25 and bike feels sluggish", "black smoke coming out when giving full gas",
        "pickup bilkul kam ho gaya hai after dusty highway ride", "airbox filled with water after pressure wash stalling",
        "paper filter element jammed with mud choking engine", "poor throttle response and sooty black plug",
        "air filter choked full of dirt low mileage", "dark black smoke from tailpipe rich mixture",
        "engine starved of intake air feels breathless", "airbox tube full of oily water choking revs",
        "blocked air filter element drops fuel average badly", "sluggish pickup and black carbon smoke above 4000 rpm",
        "dust clogged air cleaner restricting throttle power", "foam air filter crumbling starving engine air",
        "air intake snorkel crushed choking acceleration", "rich air fuel ratio black smoke clogged filter"
    ],
    "ABS_SENSOR_FAULT": [
        "abs warning light stays on while riding", "abs light blinking continuously on meter",
        "abs stopped working under hard braking", "front wheel abs sensor wire is cut",
        "abs tone ring bent or dirty with mud", "rear wheel locked up and abs light is glowing",
        "abs indicator refuses to turn off above 10 kmph", "abs malfunction warning on console",
        "dirt stuck on wheel speed sensor triggering abs error", "pulsing abs not activating when skidding",
        "abs light came on after hitting puddle", "broken abs reluctor ring on wheel hub",
        "abs warning illuminated after tyre change", "wheel speed sensor fault",
        "abs light solid orange on speedometer", "rear abs ring damaged causing warning light",
        "front abs sensor unplugged or damaged", "abs ecu fault light stays lit",
        "anti lock braking warning won't clear", "abs not engaging rear wheel skids",
        "abs sensor cable rubbed against brake disc", "abs light flashing fast while moving",
        "wheel speed sensor gap too wide", "abs system disabled warning on dash",
        "abs stays lit orange after wheel alignment", "front brake locks up completely abs warning glowing",
        "mud covered wheel sensor caused abs warning", "pinched abs cable along front fork leg",
        "abs light keeps blinking above 20 kmph", "speedometer zero and abs light glowing together",
        "front wheel abs reluctor tone ring bent after wash", "rear abs warning stays solid orange while cruising",
        "wheel speed sensor covered in metal shavings abs error", "brakes lock and skid because abs warning light on",
        "cut abs sensor harness rubbing against tire", "abs failure indicator blinking continuously",
        "anti lock brake disabled amber light lit", "abs error after replacing brake discs or tires",
        "rear wheel speed pulse sensor unplugged fault", "abs light won't reset above 10 km per hour",
        "abs error code wheel speed mismatch front rear", "damaged abs sensor tip from fork impact",
        "abs warning stays steady amber all ride", "brake pedal no longer pulses rear tyre skids abs light",
        "bent slotted tone ring rubbing wheel speed sensor", "broken front abs sensor wire near brake hose",
        "abs modulator warning lamp blinking nonstop", "no speedo reading and solid abs amber error lamp",
        "contaminated magnetic encoder ring causing abs failure", "abs deactivated warning light after pressure wash"
    ],
    "EXHAUST_SMOKE_LEAK": [
        "blue smoke coming out of exhaust pipe", "exhaust blowing thick grey oil smoke",
        "loud ticking exhaust leak at cylinder head flange", "white smoke pouring out even when engine is warm",
        "exhaust header gasket is blown and loud", "burning oil smell with blue exhaust fumes",
        "piston rings worn blowing blue smoke on throttle", "exhaust pipe leaking air near engine port",
        "dense white steam smoke from muffler", "oily black residue dripping from silencer tip",
        "excessive exhaust popping from header air leak", "valve stem seals leaking oil smoke on startup",
        "muffler rattling internally and leaking", "blueish smoke when revving high",
        "silencer puffing blue smoke every morning", "exhaust flange bolts loose loud noise",
        "smoke coming out of silencer pipe constantly", "thick white smoke from silencer after warm up",
        "oil burning blue smoke out the tailpipe", "broken baffle inside exhaust rattling",
        "loud puttering exhaust leak near engine head", "silencer joint blowing hot exhaust gas",
        "blue fumes from exhaust on deceleration", "rusted hole in exhaust pipe leaking gas",
        "grey oily smoke from silencer", "head gasket blowing white smoke out exhaust",
        "silencer se blue dhua nikal raha hai when accelerating", "loud faf faf air leak near engine exhaust bend pipe",
        "white steamy smoke coming out of muffler continuously when hot", "exhaust muffler gasket burnt making loud tractor sound",
        "valve guide oil burning smoke every morning cold start", "oil wet soot coating inside silencer outlet",
        "exhaust blowing thick white smoke continuously on hot engine", "blue oil smoke pouring from muffler under hard acceleration",
        "exhaust manifold copper gasket leaking loudly near cylinder head", "header pipe flange rattling and blowing hot exhaust fumes",
        "worn oil control piston ring smoking blue from silencer", "continuous greyish blue smoke trailing out exhaust",
        "exhaust head gasket leak loud ticking putt putt sound", "sweet white coolant smoke blowing out exhaust pipe warm",
        "burnt oil blue haze coming out muffler on shifts", "leaking silencer packing joint popping exhaust flames",
        "exhaust pipe cracked near engine flange blowing air", "blue oil exhaust fumes fouling tail end"
    ],
}

intent_data = {
    "AMBIGUOUS": [
        "bike won't start", "brakes not working", "clicking noise", "my bike feels weird",
        "it is broken", "making a weird sound", "engine makes noise", "doesn't work right",
        "not functioning", "fix my motorcycle", "how do I repair it", "something is wrong",
        "it stopped working", "having an issue", "need help with my bike", "it sounds bad",
        "bike won't turn on", "riding feels strange", "I have a problem", "please help fix",
        "motorcycle is dead", "brakes are bad", "chain has a problem", "engine issue",
        "help me diagnose", "what is wrong with it", "making a sound", "is this normal",
        "broken part", "not riding smoothly", "feels jerky", "won't run", "won't go",
        "what does this mean", "it broke down", "can you fix this", "needs repair",
        "what is that clicking", "brakes failed", "engine won't go", "why is it stopping",
        "why did it shut off", "won't move", "not starting up", "I hear something",
        "bad noise", "strange feeling", "it is damaged", "how to repair", "I am stuck",
        "my brakes are bad", "it is completely broken", "it makes a clicking noise",
        "the ride feels very weird today", "I have an issue please help", "just clicking",
        "my bike clicks", "hearing a click", "bike has a weird problem", "trouble with my motorcycle",
        "bike stopped suddenly", "something feels off", "weird noise while riding", "start problem",
        "pickup issue", "brake problem", "engine not right", "wheel problem", "vibrating a lot",
        "not running well", "stalling issue", "battery problem", "clutch issue", "scooter not starting",
        "problem in my motorcycle", "sound coming from bike", "not working properly", "help me check bike",
        "motorcycle behaving strangely", "issue while driving bike", "abnormal noise please help", "bike trouble"
    ],
    "UNRELATED": [
        "what is the best tyre pressure", "which helmet should I buy", "how to wash my bike",
        "when is my insurance due", "hi motobuddy", "hello mechanic", "good morning",
        "how much does a service cost", "where is the nearest petrol pump", "what is the mileage",
        "recommend a good exhaust", "my indicator light is broken", "horn is not beeping",
        "seat is uncomfortable", "what fuel should I use", "how to install fog lights",
        "where can I buy spare parts", "how to modify my bike", "what is the top speed",
        "who made you", "thank you for your help", "can you tell me a joke", "how to ride in rain",
        "what is abs", "how to get a driving license", "do I need to change tyres",
        "how to clean the chain", "when should I service my bike", "how to claim insurance",
        "is it safe to ride at night", "what gear oil to use", "how to polish the tank",
        "where is my bike located", "how to use the navigation", "what is my trip history",
        "who is the best rider", "can I install alloy wheels", "how to change the seat cover",
        "what is the engine cc", "what is the fuel tank capacity", "how to connect bluetooth",
        "turn signals not flashing", "tail light is fused", "speedometer is not working",
        "fuel gauge is wrong", "how to check tire tread", "where is the battery located",
        "how much does it weigh", "is this bike good for touring", "hi",
        "recommend a good full face helmet under 5000", "my left indicator is not blinking anymore",
        "is the classic 350 a good bike to buy", "hi good morning mechanic",
        "how much does it cost to change the oil", "which exhaust pipe is best for loud sound",
        "how do I get my driving license", "what should the front tyre pressure be",
        "suggest best riding jacket and gloves", "what is the ex showroom price of himalayan",
        "good morning how are you", "thanks mechanic bye", "where to buy mobile holder for bike",
        "which engine oil brand is cheapest", "compare duke 390 vs rs 457", "best ceramic coating for tank",
        "how much does puncture repair cost", "when should i renew vehicle insurance",
        "can you recommend rain gear for highway", "best bluetooth intercom for helmet"
    ]
}

voice_intent_data = {
    "EMERGENCY_SOS": [
        "sos emergency help", "i crashed my bike send help", "accident on highway emergency",
        "call ambulance sos", "emergency help me now", "i had an accident please help",
        "open emergency sos contacts", "send my gps location sos", "trigger crash alert",
        "need urgent roadside emergency assistance", "bike accident urgent help", "dial 112 emergency",
        "sos beacon activate", "share emergency location with family", "urgent help hurt on road",
        "call my emergency contact right now", "sos panic alert", "roadside crash assistance",
        "send emergency sms to ice contact", "i fell off my motorcycle send sos",
        "need police helpline 112", "emergency crash safety console", "trigger sos beacon now",
        "ambulance emergency help", "emergency contacts dial"
    ],
    "NEAREST_HOSPITAL": [
        "nearest hospital near me", "take me to a medical clinic", "find nearest emergency doctor",
        "where is the closest trauma center", "hospital directions please", "locate nearby clinic",
        "find a pharmacy and hospital nearby", "closest hospital on route", "need medical clinic now",
        "show hospitals around me", "nearest hospital map", "emergency clinic nearby",
        "find health center near my location", "closest medical care", "hospital locator",
        "take me to nearest doctor or clinic", "show trauma hospitals on map",
        "locate clinic within 5 km", "nearest first aid medical hospital", "directions to hospital"
    ],
    "NEAREST_PETROL": [
        "nearest petrol pump", "where can i fill petrol nearby", "find closest fuel station",
        "running low on petrol need gas station", "locate nearby fuel pump", "closest petrol bunk",
        "open petrol stations near me", "need to refuel find pump", "nearest indian oil or hp pump",
        "directions to nearest gas station", "fuel pump locator", "bike reserve petrol find pump",
        "closest petrol station on my route", "find petrol bunk quickly", "tank empty nearest fuel",
        "show petrol pumps around my gps", "bharat petroleum or shell pump nearby",
        "need gas station right now", "nearest petrol filling station", "refuel station near me"
    ],
    "NEAREST_REPAIR": [
        "nearest bike workshop", "find motorcycle repair shop", "puncture shop near me",
        "closest service center for bikes", "mechanic shop nearby", "need tyre puncture repair",
        "authorized motorcycle service station near me", "two wheeler garage nearby",
        "find bike mechanic shop on map", "breakdown help nearest workshop", "closest bike garage",
        "find repair workshop for puncture", "motorcycle mechanic near my gps", "nearby bike repair",
        "show motorcycle repair workshops around here", "puncture repair shop close by",
        "locate two wheeler mechanic shop", "nearest repair garage for breakdown", "tyre shop nearby"
    ],
    "WEATHER_CHECK": [
        "check riding weather", "will it rain today on my ride", "is it windy outside",
        "live weather and road conditions", "what is the temperature forecast", "rain probability check",
        "check storm alerts before riding", "wet road weather check", "weather forecast at destination",
        "is it safe weather to ride", "check crosswinds and visibility", "current riding weather",
        "monsoon forecast on route", "weather update near me", "is there rain warning ahead",
        "humidity and visibility forecast for riding", "check highway wind speed",
        "wet tarmac caution check", "show road weather report", "is it going to rain this evening"
    ],
    "SCENIC_ROUTES": [
        "find scenic riding routes", "show twisty ghat roads nearby", "best mountain routes to ride",
        "explore popular riding corridors", "curvy road routes around here", "weekend ride ideas",
        "open scenic bike trails", "discover motorcycle touring routes", "good canyon roads nearby",
        "explore weekend breakfast rides", "show hill station biking routes", "scenic ride explorer",
        "suggest best curvy mountain passes", "popular riding routes explore", "scenic ghat twisties",
        "show sunday dawn ride corridors", "explore off road and mountain trails", "browse scenic rides"
    ],
    "TOURIST_PLACES": [
        "find viewpoints and attractions", "waterfalls near me", "good rider pit stops",
        "sightseeing spots nearby", "famous viewpoints around city", "best biker cafe pit stops",
        "tourist attractions to visit", "hilltop sunrise lookout viewpoints", "local sightseeing attractions",
        "scenic viewpoint stops", "waterfalls to visit nearby", "lookout points near me",
        "popular tourist places nearby", "sightseeing viewpoints around ooty",
        "sunset lookout viewpoints", "tourist attractions and waterfalls", "landmarks and viewpoints",
        "famous tourist viewpoints", "waterfall lookout attraction", "historical fort sightseeing stop",
        "lakeside viewpoint stop", "cafe pit stop attraction"
    ],
    "DOCUMENTS": [
        "show my bike documents", "open insurance and rc vault", "check pollution certificate expiry",
        "view driving license digital copy", "is my puc expired", "open vehicle papers",
        "show bike registration certificate", "check bike insurance policy", "digital glovebox documents",
        "open my rc and dl", "when does my insurance expire", "vehicle documents vault",
        "check rc book and puc papers", "view my driving license scan", "vehicle papers expiry check",
        "open digital documents locker", "insurance renewal date check"
    ],
    "TRIP_PLANNING": [
        "plan a bike trip", "open route planner", "get turn by turn directions to nandi hills",
        "navigate to destination", "plan highway ride to ooty", "calculate route distance and time",
        "map route from bengaluru to mysuru", "start route selection", "open live navigation",
        "directions to lonavala", "plan weekend motorcycle tour", "launch route planner",
        "create a new riding trip", "calculate driving route distance", "start live gps navigation",
        "map my ride waypoints", "plan a road trip route", "start route planning map"
    ],
    "FUEL_LOG": [
        "open fuel cost calculator", "calculate trip petrol budget", "log a tank refill",
        "check my average bike mileage", "open fuel logbook", "how much fuel cost for 300 km",
        "check fuel economy trend", "add fuel fill entry", "view mileage history",
        "petrol expense tracker", "check reserve tank range", "fuel efficiency monitor",
        "record today petrol refill", "estimate petrol expense for ride", "check km per liter average",
        "open fuel and mileage page", "calculate petrol liters required", "fuel anomaly check"
    ],
    "BIKE_STATUS": [
        "my bike health status", "check active bike odometer", "open my garage",
        "when is next engine oil service due", "what is the cold tyre pressure for my bike",
        "check service schedule and bills", "show motorcycle maintenance health", "torque specs for my bike",
        "how much chain life left", "check diagnostic health", "show my bike details",
        "when did i last change engine oil", "service due status", "show factory specs for my bike",
        "open my garage details", "check remaining brake pad life", "odometer reading check"
    ],
    "MECHANIC_DIAGNOSIS": [
        "engine is making a ticking noise", "front brake lever feels spongy", "my clutch is slipping",
        "starter clicking won't start", "chain is slapping and loose", "bike overheating in traffic",
        "blue smoke coming out of silencer", "abs warning light stays on", "fork seal leaking oil",
        "handlebar wobbling at high speed", "spark plug misfiring and popping", "battery dies overnight",
        "ask ai mechanic why engine stalls", "diagnose grinding brake sound", "air filter choked low pickup",
        "why is my bike knocking at idle", "diagnose coolant boiling problem", "help fix misfiring engine"
    ],
}


def _synth_waveform(cond: str, rng: np.random.Generator, sr: int = 16000, seconds: float = 2.0) -> np.ndarray:
    n = int(sr * seconds)
    t = np.arange(n, dtype=np.float32) / sr
    f0 = float(rng.uniform(45.0, 120.0))

    # Fundamental engine idle firing harmonics + mild mechanical floor
    sig = (
        0.42 * np.sin(2 * np.pi * f0 * t)
        + 0.22 * np.sin(2 * np.pi * 2 * f0 * t)
        + 0.10 * np.sin(2 * np.pi * 3 * f0 * t)
        + rng.normal(0, 0.03, n).astype(np.float32)
    )

    if cond == "VALVE_TAPPET_TICK":
        # High-frequency periodic sharp metallic impulses (tappet ticks 7-18 Hz rate, 3.2-5.5 kHz ring)
        sig *= 0.28
        tick_rate = float(rng.uniform(7.5, 18.0))
        period = max(int(sr / tick_rate), 1)
        tick_hz = float(rng.uniform(3200.0, 5600.0))
        decay_n = int(0.012 * sr)
        tt = np.arange(decay_n, dtype=np.float32) / sr
        burst = float(rng.uniform(0.9, 1.35)) * np.exp(-tt * 380.0) * np.sin(2 * np.pi * tick_hz * tt)
        for pos in range(int(rng.integers(0, period)), n - decay_n, period):
            sig[pos:pos + decay_n] += burst
    elif cond == "EXHAUST_LEAK_MISFIRE":
        # Strong low-frequency puff bursts + irregular frame-to-frame amplitude modulation
        env = 0.25 + 0.75 * np.maximum(0.0, np.sin(2 * np.pi * float(rng.uniform(2.2, 5.5)) * t))
        if rng.random() > 0.35:
            # Dropouts simulating misfire stumble
            drop_start = int(n * rng.uniform(0.2, 0.5))
            drop_end = min(n, drop_start + int(sr * rng.uniform(0.25, 0.45)))
            env[drop_start:drop_end] *= 0.12
        sig = (sig + 0.55 * np.sin(2 * np.pi * float(rng.uniform(60.0, 130.0)) * t)) * env
    elif cond == "CLUTCH_BEARING_WHINE":
        # Strong narrowband tonal bearing whine in 1.1-2.5 kHz
        whine_hz = float(rng.uniform(1100.0, 2450.0))
        sig = 0.35 * sig + float(rng.uniform(0.45, 0.75)) * np.sin(2 * np.pi * whine_hz * t)
    elif cond == "TIMING_CHAIN_RATTLE":
        # Broadband mid-high metallic chatter (1.8-5.0 kHz modulated noise)
        noise = rng.normal(0, 1.0, n).astype(np.float32)
        fft_n = np.fft.rfft(noise)
        freqs = np.fft.rfftfreq(n, 1.0 / sr)
        band = ((freqs >= 2200.0) & (freqs <= 5600.0)).astype(np.float32)
        chatter = np.fft.irfft(fft_n * band, n=n)
        chatter /= max(float(np.std(chatter)), 1e-6)
        mod = 0.65 + 0.35 * np.sin(2 * np.pi * float(rng.uniform(8.0, 16.0)) * t)
        sig = 0.28 * sig + float(rng.uniform(0.42, 0.68)) * chatter.astype(np.float32) * mod

    peak = float(np.max(np.abs(sig)))
    if peak > 0.92:
        sig = (sig / peak) * 0.90
    return sig.astype(np.float32)


def main():
    data_dir = os.path.join(os.path.dirname(__file__), "data")
    os.makedirs(data_dir, exist_ok=True)

    # 1. Generate symptoms.csv
    sym_rows = []
    for fault, symptoms in fault_data.items():
        for s in dict.fromkeys(symptoms):
            sym_rows.append({"symptom": s, "fault": fault, "intent": "FAULT"})
    for intent, symptoms in intent_data.items():
        for s in dict.fromkeys(symptoms):
            sym_rows.append({"symptom": s, "fault": "UNKNOWN", "intent": intent})

    sym_df = pd.DataFrame(sym_rows)
    sym_path = os.path.join(data_dir, "symptoms.csv")
    sym_df.to_csv(sym_path, index=False)
    print(f"Saved {len(sym_df)} symptom rows ({len(fault_data)} fault domains) -> {sym_path}")

    # 2. Generate voice_intents.csv
    voice_rows = []
    for v_intent, phrases in voice_intent_data.items():
        for p in dict.fromkeys(phrases):
            voice_rows.append({"text": p, "intent": v_intent})

    voice_df = pd.DataFrame(voice_rows)
    voice_path = os.path.join(data_dir, "voice_intents.csv")
    voice_df.to_csv(voice_path, index=False)
    print(f"Saved {len(voice_df)} voice intent rows ({len(voice_intent_data)} intents) -> {voice_path}")

    # 3. Generate acoustic_features.csv (125 examples per class = 625 synthetic engine recordings)
    rng = np.random.default_rng(42)
    conditions = [
        "HEALTHY_IDLE",
        "VALVE_TAPPET_TICK",
        "TIMING_CHAIN_RATTLE",
        "CLUTCH_BEARING_WHINE",
        "EXHAUST_LEAK_MISFIRE",
    ]
    audio_rows = []
    for cond in conditions:
        for _ in range(125):
            wf = _synth_waveform(cond, rng)
            feats = extract_audio_features(wf, 16000)
            row = {col: feats[col] for col in ACOUSTIC_FEATURE_COLUMNS}
            row["condition"] = cond
            audio_rows.append(row)

    audio_df = pd.DataFrame(audio_rows)
    audio_path = os.path.join(data_dir, "acoustic_features.csv")
    audio_df.to_csv(audio_path, index=False)
    print(f"Saved {len(audio_df)} acoustic DSP rows ({len(conditions)} classes) -> {audio_path}")


if __name__ == "__main__":
    main()
