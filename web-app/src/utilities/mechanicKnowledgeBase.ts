import type { MaintenanceRecord, MechanicMessage, Motorcycle } from '../types';
import { type BikeMaintenanceSpec, findBikeSpec } from './bikeSpecsCatalog';

interface FaultEntry {
  id: string;
  displayName: string;
  rideStatus: string;
  isWarning: boolean;
  summary: string;
  probableCauses: string[];
  inspectionSteps: string[];
  preventiveTip: string;
  weightedKeywords: Record<string, number>;
}

const KNOWLEDGE_BASE: FaultEntry[] = [
  {
    id: 'BATTERY_DEAD',
    displayName: 'Dead 12V Battery / Open Starting Circuit',
    rideStatus: 'BIKE IMMOBILIZED — CHECK ELECTRICALS',
    isWarning: false,
    summary:
      'The starter relay is receiving insufficient or zero current to spin the starter motor, or the primary power circuit is interrupted.',
    probableCauses: [
      'Deeply discharged or sulfated 12V battery (< 11.5V resting)',
      'Loose, corroded, or oxidized battery terminal clamps',
      'Faulty starter solenoid relay, blown main fuse (20A/30A), or stuck kill/side-stand switch',
    ],
    inspectionSteps: [
      'Measure resting battery voltage: healthy is 12.6V–12.8V; below 11.8V requires charging or replacement.',
      'Confirm engine kill switch is RUN, gear is Neutral, and side-stand switch is fully up.',
      'Inspect and tighten 10mm battery terminal clamps and remove any white/green corrosion.',
      'Check the main 20A/30A fuse near the starter relay under the seat/side cover.',
    ],
    preventiveTip:
      'If parked for >10 days, disconnect the negative terminal or use a smart trickle charger.',
    weightedKeywords: {
      'rapid click': 5,
      'relay click': 5,
      solenoid: 5,
      'dash resets': 5,
      'meter console': 4,
      'no lights': 4,
      'completely dead': 5,
      'dead battery': 5,
      'no fuel pump': 4,
      'kills the dash': 5,
      'zero voltage': 5,
      'no current': 4,
      "horn doesn't work": 4,
      'self start': 3,
      "won't start": 2,
      click: 2,
    },
  },
  {
    id: 'BATTERY_WEAK',
    displayName: 'Weak Battery / High Cranking Voltage Drop',
    rideStatus: 'START WITH CAUTION — INSPECT SOON',
    isWarning: false,
    summary:
      'The battery activates the relay, but lacks Cold Cranking Amps (CCA) to spin the engine quickly past compression.',
    probableCauses: [
      'Aging 12V battery losing capacity (2.5–4 year typical lifespan)',
      'Short urban trips or auxiliary loads draining state of charge',
      'Worn starter motor brushes or thick cold engine oil',
    ],
    inspectionSteps: [
      'Watch voltage during cranking: dropping below 9.6V indicates failing cells.',
      'Slow-charge the battery overnight (0.8A–1.5A) and re-test cold start.',
      'Verify charging voltage at 3,000 RPM reads 13.8V–14.5V.',
    ],
    preventiveTip: 'Avoid running auxiliary fog lamps or phone chargers with the engine off.',
    weightedKeywords: {
      'cranks slowly': 5,
      'slow crank': 5,
      sluggish: 5,
      'weak crank': 5,
      'dims heavily': 4,
      'barely spins': 5,
      'tired starter': 4,
      'weak battery': 5,
      'hard to start': 3,
      'cold morning': 3,
      'lazy crank': 4,
    },
  },
  {
    id: 'BRAKES_FLUID_LOW',
    displayName: 'Low Brake Fluid / Air in Hydraulic Lines',
    rideStatus: 'DO NOT RIDE — IMMEDIATE BRAKE INSPECTION',
    isWarning: true,
    summary:
      'Spongy lever feel or excessive pedal travel indicates trapped air bubbles, moisture contamination, or a hydraulic fluid leak.',
    probableCauses: [
      'Brake fluid below MIN mark due to worn pads or line leak',
      'Air trapped in master cylinder, caliper, or ABS modulator',
      'Weeping master cylinder seal or loose banjo bolt washer',
    ],
    inspectionSteps: [
      'Check front & rear brake fluid reservoirs — top up only with sealed DOT 4 (or specified DOT) fluid.',
      'Inspect brake hoses, banjo bolts, and calipers for wet fluid leaks.',
      'Bleed hydraulic lines until lever feel is firm well before the handlebar.',
    ],
    preventiveTip:
      'Flush brake fluid every 12,000 km or 12–18 months to prevent moisture-induced brake fade.',
    weightedKeywords: {
      spongy: 5,
      mushy: 5,
      squishy: 5,
      'touches the grip': 5,
      'pump brakes': 5,
      'pump the lever': 5,
      'air in': 4,
      bleed: 4,
      'brake fluid': 5,
      'master cylinder': 5,
      'no resistance': 4,
      'soft brake': 4,
      lever: 2,
    },
  },
  {
    id: 'BRAKES_PADS_WORN',
    displayName: 'Worn Brake Pads / Rotor Scoring',
    rideStatus: 'DO NOT RIDE — REPLACE PADS IMMEDIATELY',
    isWarning: true,
    summary:
      'Metallic squealing or grinding means friction material is exhausted and the metal backing plate is gouging the brake rotor.',
    probableCauses: [
      'Brake pad friction lining worn below 1.5 mm minimum thickness',
      'Sticking caliper slide pins causing uneven pad wear',
      'Glazed pads or embedded grit against the brake disc',
    ],
    inspectionSteps: [
      'Inspect the caliper gap with a flashlight: replace pads immediately if lining is < 2 mm.',
      'Check cool brake discs for deep grooves or uneven lip scoring.',
      'Clean caliper pistons and grease slide pins before installing fresh pads.',
    ],
    preventiveTip: 'Check brake pad thickness every 2,500–3,000 km, especially after wet or dusty rides.',
    weightedKeywords: {
      squeal: 5,
      screech: 5,
      grind: 5,
      'metal on metal': 5,
      'metal to metal': 5,
      'brake pad': 5,
      'disc pad': 5,
      rotor: 4,
      caliper: 4,
      scraping: 4,
      squeak: 4,
    },
  },
  {
    id: 'ENGINE_OVERHEAT',
    displayName: 'Engine Overheating / Cooling System Failure',
    rideStatus: 'PULL OVER & SWITCH OFF ENGINE IMMEDIATELY',
    isWarning: true,
    summary:
      'Excessive cylinder head temperature risks warping the head gasket, boiling coolant, or seizing pistons.',
    probableCauses: [
      'Low coolant level, air lock, or leaking radiator hose/cap',
      'Radiator fan fuse blown, faulty thermo-switch, or jammed fan',
      'Mud-clogged radiator fins or stuck thermostat valve',
    ],
    inspectionSteps: [
      'Switch off the engine and let it cool 25–30 minutes before EVER opening the radiator cap.',
      'Check coolant expansion tank level between MIN and MAX when cool.',
      'Verify the radiator fan spins freely and inspect its 10A/15A fuse.',
      'Clean mud/bugs off radiator fins and check under the bike for coolant drips.',
    ],
    preventiveTip: 'Flush coolant every 20,000 km / 2 years and rinse radiator fins after muddy rides.',
    weightedKeywords: {
      overheat: 5,
      boiling: 5,
      coolant: 5,
      radiator: 5,
      steam: 5,
      'temp gauge': 5,
      thermometer: 5,
      'red zone': 4,
      'sweet smell': 4,
      'too hot': 4,
    },
  },
  {
    id: 'CHAIN_SLACK',
    displayName: 'Excessive Drive Chain Slack / Dry Chain Wear',
    rideStatus: 'ADJUST BEFORE HIGHWAY RIDING',
    isWarning: false,
    summary:
      'A loose, dry, or unevenly stretched chain slaps the swingarm, causes jerky throttle response, and risks derailing.',
    probableCauses: [
      'Chain slack exceeding the 25–35 mm play specification',
      'Dry or rusted O-ring/X-ring links creating tight spots',
      'Worn hooked/shark-fin sprocket teeth',
    ],
    inspectionSteps: [
      'Measure mid-span chain up-and-down play in Neutral: target 25–35 mm.',
      'Rotate the rear wheel and check slack at 3 positions for tight spots.',
      'Clean with O-ring safe cleaner, dry 10 min, and apply EP/synthetic chain lube.',
      'Inspect sprocket teeth — hooked teeth require a full chain & sprocket kit.',
    ],
    preventiveTip: 'Clean and lubricate the drive chain every 500 km (250 km in rain/dust).',
    weightedKeywords: {
      chain: 5,
      sprocket: 5,
      swingarm: 5,
      slack: 5,
      'khut khut': 5,
      slapping: 4,
      clacking: 4,
      snatchy: 4,
      'rear wheel': 3,
      lube: 4,
    },
  },
  {
    id: 'OIL_LOW',
    displayName: 'Critical Low Engine Oil / Oil Pressure Drop',
    rideStatus: 'DO NOT RIDE — RISK OF ENGINE SEIZURE',
    isWarning: true,
    summary:
      'Insufficient oil volume or pressure starves the valvetrain and crankshaft bearings, causing loud ticking/knocking and engine seizure.',
    probableCauses: [
      'Engine oil level below MIN sight-glass / dipstick mark',
      'Clogged oil filter or failing oil pump',
      'Leaking drain bolt crush washer, oil cooler line, or gasket',
    ],
    inspectionSteps: [
      'Switch off the engine immediately and hold the motorcycle upright on level ground.',
      'Wait 3 minutes and check the sight glass or dipstick — oil must sit between MIN and MAX.',
      'Check sump drain bolt and filter cover for fresh oil leaks.',
      'Top up with manufacturer-specified viscosity (e.g., 15W-50 / 10W-50 JASO MA2) before restarting.',
    ],
    preventiveTip: 'Check sight-glass oil level weekly and change oil + filter every 3,000–5,000 km.',
    weightedKeywords: {
      'oil pressure': 5,
      'oil light': 5,
      'oil can': 5,
      'sight glass': 5,
      dipstick: 5,
      mobil: 5,
      'engine oil': 5,
      knocking: 4,
      'valves tapping': 5,
      ticking: 3,
      seizing: 4,
    },
  },
  {
    id: 'CLUTCH_SLIPPING',
    displayName: 'Clutch Slippage / Cable & Plate Wear',
    rideStatus: 'RIDE GENTLY — SCHEDULE SERVICE',
    isWarning: false,
    summary:
      'Engine RPM rises without matching acceleration when clutch friction plates wear, glaze, or lack lever free-play.',
    probableCauses: [
      'Zero free-play in clutch cable keeping plates slightly disengaged',
      'Worn friction plates or weakened clutch springs',
      'Non-JASO MA2 oil causing wet-clutch slippage',
    ],
    inspectionSteps: [
      'Adjust clutch cable barrel to leave 2–3 mm of free-play at the lever perch.',
      'Check cable routing for binding or frayed strands.',
      'If RPM flares on hills or you smell burnt clutch, replace friction plates & springs.',
    ],
    preventiveTip: 'Use JASO MA2 motorcycle oil only and avoid resting fingers on the clutch lever.',
    weightedKeywords: {
      clutch: 5,
      slipping: 5,
      'rpm shoots': 5,
      'false neutral': 5,
      'hard to shift': 4,
      gearbox: 4,
      'burning clutch': 5,
      'free play': 4,
      'pickup loss': 3,
    },
  },
  {
    id: 'FUEL_DELIVERY_FAULT',
    displayName: 'Fuel Delivery / Injector or Carburetor Hesitation',
    rideStatus: 'RIDE WITH CAUTION — INSPECT FUEL SYSTEM',
    isWarning: false,
    summary:
      'Bogging, sputtering under throttle, or stalling at idle indicates restricted fuel flow, clogged injectors, or fuel pump pressure loss.',
    probableCauses: [
      'Clogged inline fuel filter, tank strainer, or dirty injector',
      'Water contamination or sediment in the fuel tank',
      'Weak electric fuel pump (EFI) or clogged carburetor jets',
    ],
    inspectionSteps: [
      'Turn key ON and listen for the 2–3 second fuel pump priming whine (EFI bikes).',
      'Check fuel tank breather hose for kinks or vacuum lock.',
      'Inspect fuel filter / carburetor bowl for water droplets or rust.',
      'Use fuel injector cleaner or test fuel rail pressure.',
    ],
    preventiveTip: 'Avoid running the tank dry and refuel at high-turnover stations.',
    weightedKeywords: {
      'fuel injector': 5,
      carburetor: 5,
      'fuel pump': 5,
      'bogs down': 5,
      sputter: 4,
      hesitat: 4,
      stalling: 4,
      stalls: 4,
      petrol: 4,
      starved: 4,
    },
  },
  {
    id: 'SPARK_IGNITION_MISFIRE',
    displayName: 'Ignition Misfire / Spark Plug or Coil Fault',
    rideStatus: 'INSPECT SPARK PLUG & IGNITION LEAD',
    isWarning: false,
    summary: 'Rough idling, jerky misfires, or silencer backfiring indicates weak or intermittent spark combustion.',
    probableCauses: [
      'Carbon-fouled, worn, or mis-gapped spark plug',
      'Cracked spark plug cap letting rain/moisture short ignition',
      'Failing HT ignition coil or crank position sensor',
    ],
    inspectionSteps: [
      'Inspect spark plug electrode: healthy is tan/light brown; black soot indicates fouling.',
      'Check spark plug gap (0.7–0.8 mm) or replace the plug.',
      'Ensure the spark plug boot snaps tightly and is dry inside.',
    ],
    preventiveTip: 'Inspect spark plugs every 5,000 km and replace every 10,000–12,000 km.',
    weightedKeywords: {
      misfir: 5,
      backfir: 5,
      'spark plug': 5,
      'ignition coil': 5,
      'rough idle': 4,
      'rough idling': 4,
      'silencer bang': 5,
      popping: 4,
      fouled: 5,
    },
  },
  {
    id: 'CHARGING_STATOR_FAULT',
    displayName: 'Charging System / Stator or Rectifier-Regulator Fault',
    rideStatus: 'RISK OF ROADSIDE SHUTDOWN — TEST CHARGING',
    isWarning: true,
    summary:
      'A battery that keeps dying after rides or headlights flickering with RPM points to a failing stator coil or rectifier-regulator (RR unit).',
    probableCauses: [
      'Failed Rectifier-Regulator (RR unit) under- or over-charging',
      'Burnt stator coil winding or melted 3-phase connector',
      'Corroded charging harness plug or weak ground',
    ],
    inspectionSteps: [
      'Measure battery voltage at 3,000–4,000 RPM: healthy charging is 13.8V–14.5V.',
      'Voltage staying near 12.2V or spiking >15.2V confirms an RR unit or stator fault.',
      'Inspect the 3-pin stator coupler for melted plastic or burnt pins.',
    ],
    preventiveTip: 'Keep RR unit cooling fins clean and verify charging voltage before long tours.',
    weightedKeywords: {
      rectifier: 5,
      regulator: 5,
      stator: 5,
      alternator: 5,
      'rr unit': 5,
      'keeps dying': 4,
      flickers: 4,
      overcharging: 5,
      '12.1v': 4,
      'not charging': 5,
    },
  },
  {
    id: 'TYRE_WHEEL_HAZARD',
    displayName: 'Tyre Damage / Wobble or Wheel Alignment Hazard',
    rideStatus: 'STOP & INSPECT TYRES BEFORE CONTINUING',
    isWarning: true,
    summary: 'Handlebar wobble, thumping, or sudden air loss compromises grip and high-speed stability.',
    probableCauses: [
      'Nail/puncture causing rapid or slow air pressure loss',
      'Sidewall bulge, ply separation, or bald tread (< 1.6 mm)',
      'Bent wheel rim, missing balance weight, or worn wheel bearings',
    ],
    inspectionSteps: [
      'Check cold tyre pressure (typically 28–32 PSI front, 32–36 PSI rear).',
      'Rotate both wheels slowly to check tread & sidewalls for nails, cuts, or bulges.',
      'Rock wheels side-to-side off the ground to check wheel bearing play.',
      'Do NOT ride at highway speed on a bulging sidewall or bent rim.',
    ],
    preventiveTip: 'Check cold PSI weekly and carry a tubeless puncture kit + inflator on tours.',
    weightedKeywords: {
      wobbl: 5,
      headshake: 5,
      bulge: 5,
      puncture: 5,
      'flat tyre': 5,
      'flat tire': 5,
      'losing air': 5,
      'bent rim': 5,
      'wheel bearing': 5,
      nail: 4,
      tyre: 3,
      tire: 3,
    },
  },
  {
    id: 'SUSPENSION_FORK_LEAK',
    displayName: 'Fork Oil Seal Leak / Suspension Wear',
    rideStatus: 'RIDE CAUTIOUSLY — AVOID BRAKE CONTAMINATION',
    isWarning: false,
    summary:
      'Oily rings on fork tubes or harsh bottoming indicate blown fork oil seals, reducing damping and risking oil on brake discs.',
    probableCauses: [
      'Torn or dirt-trapped front fork oil seal',
      'Stone-nicked chrome fork stanchion',
      'Degraded fork oil or worn rear monoshock',
    ],
    inspectionSteps: [
      'Wipe fork tubes clean, compress front suspension 5 times, and check for fresh oily rings.',
      "Confirm fork oil hasn't dripped onto the front brake rotor/caliper.",
      'Inspect chrome stanchions for stone chips before replacing seals & fork oil.',
    ],
    preventiveTip: 'Wipe mud and dried grit off fork stanchions after off-road or rainy rides.',
    weightedKeywords: {
      'fork seal': 5,
      'fork oil': 5,
      stanchion: 5,
      'bottoms out': 5,
      'bottoming out': 5,
      monoshock: 5,
      suspension: 4,
      shocker: 5,
      pogo: 4,
    },
  },
  {
    id: 'AIR_INTAKE_CLOGGED',
    displayName: 'Clogged Air Filter / Intake Airflow Restriction',
    rideStatus: 'SAFE TO RIDE — CLEAN/REPLACE FILTER',
    isWarning: false,
    summary:
      'Restricted intake airflow causes rich combustion, sluggish throttle response, dark soot, and reduced fuel economy.',
    probableCauses: [
      'Dust-clogged paper or foam air filter element',
      'Blocked airbox snorkel or oil sludge in breather drain',
      'Cracked rubber intake boot',
    ],
    inspectionSteps: [
      'Open airbox and inspect the air filter element against bright light.',
      'Replace clogged paper elements (never wash paper) or clean & oil foam elements.',
      'Drain any oil/water from the clear airbox breather tube.',
    ],
    preventiveTip: 'Inspect air filter every 2,500 km in dusty conditions; replace every 5,000–10,000 km.',
    weightedKeywords: {
      'air filter': 5,
      airbox: 5,
      choked: 5,
      suffocating: 5,
      'black smoke': 4,
      'mileage dropped': 5,
      breathless: 4,
      'air intake': 5,
    },
  },
  {
    id: 'ABS_SENSOR_FAULT',
    displayName: 'ABS Warning / Wheel Speed Sensor Issue',
    rideStatus: 'RIDE WITH EXTRA BRAKE MARGIN — ABS DISABLED',
    isWarning: true,
    summary:
      'A solid ABS warning light means conventional brakes still operate, but anti-lock modulation is disabled under hard braking.',
    probableCauses: [
      'Mud or metal debris on front/rear ABS wheel speed sensor',
      'Bent ABS tone/reluctor ring or pinched sensor wire',
      'Low battery voltage (< 11.5V) triggering false ABS ECU error',
    ],
    inspectionSteps: [
      'Check if the ABS light stays lit above 10 km/h.',
      'Clean mud off both wheel speed sensors and tone rings.',
      'Inspect the sensor cable along the fork leg and swingarm for cuts.',
    ],
    preventiveTip: 'Avoid aiming high-pressure washers directly at wheel speed sensors.',
    weightedKeywords: {
      abs: 5,
      'tone ring': 5,
      reluctor: 5,
      'wheel speed sensor': 5,
      'anti lock': 5,
    },
  },
  {
    id: 'EXHAUST_SMOKE_LEAK',
    displayName: 'Abnormal Exhaust Smoke / Header Gasket Leak',
    rideStatus: 'INSPECT OIL LEVEL & ENGINE COMBUSTION',
    isWarning: true,
    summary:
      'Colored exhaust smoke indicates oil, coolant, or rich fuel entering combustion; loud ticking at the cylinder head signals an exhaust leak.',
    probableCauses: [
      'Blue/grey smoke: worn piston rings or valve stem seals burning oil',
      'Thick white smoke after warmup: coolant leaking past head gasket',
      'Blown exhaust header gasket or loose flange bolts',
    ],
    inspectionSteps: [
      'Check smoke color when warm: Blue = oil, Black = rich fuel/choked air filter, Thick White = coolant.',
      'Inspect sight-glass oil level immediately if smoke looks blue/grey.',
      'Check exhaust header flange bolts on a cool engine for blowby leaks.',
    ],
    preventiveTip: 'Warm up the engine gently for 30–45 seconds before hard throttle.',
    weightedKeywords: {
      'blue smoke': 5,
      'white smoke': 4,
      exhaust: 4,
      silencer: 4,
      'header gasket': 5,
      muffler: 4,
      'piston ring': 5,
      'valve seal': 5,
    },
  },
];

export function isSpecsOrTorqueQuery(query: string): boolean {
  const q = query.toLowerCase();
  return [
    'torque',
    'spec',
    'psi',
    'tyre pressure',
    'tire pressure',
    'oil grade',
    'viscosity',
    'oil capacity',
    'chain slack',
    'spark plug',
    'coolant',
    'interval',
  ].some((kw) => q.includes(kw));
}

export function formatFullSpecSheet(spec: BikeMaintenanceSpec): string {
  const lines = [
    `FACTORY MAINTENANCE & TORQUE SHEET: ${spec.make} ${spec.model}`,
    `• Engine Oil: ${spec.engineOilGrade} (${spec.engineOilCapacity})`,
    `• Cold Tyre Pressure: ${spec.coldTyrePsiFront} PSI Front / ${spec.coldTyrePsiRear} PSI Rear`,
    `• Drive Chain Slack: ${spec.chainSlackMm}`,
    `• Brake Fluid: ${spec.brakeFluidType}`,
    `• Spark Plug: ${spec.sparkPlugSpec}`,
    `• Coolant: ${spec.coolantSpec}`,
    `• Battery: ${spec.batterySpec}`,
    `• Service Intervals: Oil ${spec.oilIntervalKm} km · Chain ${spec.chainIntervalKm} km · Brakes ${spec.brakeIntervalKm} km · Filter/Plug ${spec.airFilterSparkIntervalKm} km`,
    '',
    'Key Fastener Torques:',
    ...spec.torqueSpecs.map((t) => `  - ${t.component}: ${t.torqueNm}`),
    '',
    `Note: ${spec.quickCareNote}`,
  ];
  return lines.join('\n');
}

function buildModelAndHistoryNote(
  moto: Motorcycle,
  faultId: string,
  records: MaintenanceRecord[]
): string {
  const spec = findBikeSpec(moto.make, moto.model);
  const notes: string[] = [];
  const torqueSummary = spec.torqueSpecs.map((t) => `${t.component}: ${t.torqueNm}`).join(' · ');

  switch (faultId) {
    case 'OIL_LOW':
      notes.push(
        `Factory Spec (${spec.make} ${spec.model}): Oil ${spec.engineOilGrade} (${spec.engineOilCapacity}) · Drain Plug Torque: ${spec.torqueSpecs[1]?.torqueNm ?? '25 Nm'}.`
      );
      break;
    case 'ENGINE_OVERHEAT':
      notes.push(
        `Factory Spec (${spec.make} ${spec.model}): ${spec.coolantSpec} · Oil ${spec.engineOilGrade}. ${spec.quickCareNote}`
      );
      break;
    case 'CHAIN_SLACK':
      notes.push(
        `Factory Spec (${spec.make} ${spec.model}): Chain Slack ${spec.chainSlackMm} · Rear Axle Nut Torque: ${spec.torqueSpecs[0]?.torqueNm ?? 'check manual'}.`
      );
      break;
    case 'BRAKES_FLUID_LOW':
    case 'BRAKES_PADS_WORN':
      notes.push(
        `Factory Spec (${spec.make} ${spec.model}): Brake Fluid ${spec.brakeFluidType} · Caliper Bolts Torque: ${spec.torqueSpecs[2]?.torqueNm ?? '30 Nm'}.`
      );
      break;
    case 'TYRE_WHEEL_HAZARD':
      notes.push(
        `Factory Spec (${spec.make} ${spec.model}): Cold Tyre Pressure ${spec.coldTyrePsiFront} PSI Front / ${spec.coldTyrePsiRear} PSI Rear · Rear Axle: ${spec.torqueSpecs[0]?.torqueNm ?? 'spec'}.`
      );
      break;
    case 'SPARK_IGNITION_MISFIRE':
      notes.push(
        `Factory Spec (${spec.make} ${spec.model}): ${spec.sparkPlugSpec} · Spark Plug Torque: ${spec.torqueSpecs[3]?.torqueNm ?? '14 Nm'}.`
      );
      break;
    case 'BATTERY_DEAD':
    case 'BATTERY_WEAK':
    case 'CHARGING_STATOR_FAULT':
      notes.push(
        `Factory Spec (${spec.make} ${spec.model}): Battery ${spec.batterySpec}. ${spec.quickCareNote}`
      );
      break;
    case 'AIR_INTAKE_CLOGGED':
    case 'FUEL_DELIVERY_FAULT':
      notes.push(
        `Factory Spec (${spec.make} ${spec.model}): Service interval ${spec.airFilterSparkIntervalKm} km (${spec.sparkPlugSpec}).`
      );
      break;
    default:
      notes.push(`Factory Spec (${spec.make} ${spec.model}): ${spec.quickCareNote} (${torqueSummary})`);
  }

  const lastRelevant = records.find((r) => {
    const cat = r.category.toLowerCase();
    return (
      (faultId === 'OIL_LOW' && cat.includes('oil')) ||
      (faultId === 'CHAIN_SLACK' && cat.includes('chain')) ||
      ((faultId === 'BRAKES_PADS_WORN' || faultId === 'BRAKES_FLUID_LOW') && cat.includes('brake')) ||
      (faultId === 'SPARK_IGNITION_MISFIRE' && cat.includes('spark')) ||
      (faultId === 'TYRE_WHEEL_HAZARD' && (cat.includes('tyre') || cat.includes('tire')))
    );
  });

  if (lastRelevant) {
    const kmSince = Math.max(0, (moto.odometerKm || 0) - (lastRelevant.odometerKm || 0));
    notes.push(
      `Service Log Context: Last '${lastRelevant.title}' was logged ${kmSince} km ago (${lastRelevant.date}).`
    );
  } else {
    notes.push(`Odometer Context: Current reading is ${moto.odometerKm || 0} km.`);
  }

  return notes.join('\n');
}

export function diagnoseOffline(
  query: string,
  motorcycle: Motorcycle | null,
  maintenanceRecords: MaintenanceRecord[] = [],
  sessionId = 'offline'
): MechanicMessage {
  const moto: Motorcycle = motorcycle ?? {
    make: 'Your',
    model: 'Motorcycle',
    year: new Date().getFullYear(),
    odometerKm: 0,
  };
  const trimmed = query.trim();
  const lower = trimmed.toLowerCase();
  const alphaTokens = lower.match(/[a-z]+/g) ?? [];
  const vowelTokens = alphaTokens.filter((t) => /[aeiouy]/.test(t));
  const mechAcronyms = ['abs', 'rpm', 'efi', 'mil', 'cct', 'oil', 'psi', 'rr', 'tcs', 'ecu', 'cdi'];

  if (
    trimmed.length < 3 ||
    alphaTokens.length === 0 ||
    (vowelTokens.length === 0 && !alphaTokens.some((t) => mechAcronyms.includes(t)))
  ) {
    return {
      id: `off_${Date.now()}`,
      sessionId,
      senderRole: 'AI',
      content: `Offline Mode: I could not interpret '${trimmed}' as a motorcycle symptom for your ${moto.make} ${moto.model}.\n\nPlease describe a clear symptom (for example: clicking starter, brake squeal, chain rattle, low oil warning light) or ask for factory specs.`,
      isOffline: true,
    };
  }

  if (isSpecsOrTorqueQuery(trimmed)) {
    const spec = findBikeSpec(moto.make, moto.model);
    return {
      id: `off_${Date.now()}`,
      sessionId,
      senderRole: 'AI',
      content: formatFullSpecSheet(spec),
      isWarning: false,
      isOffline: true,
    };
  }

  const unrelated = [
    'how much',
    'price',
    'helmet',
    'insurance',
    'driving license',
    'good bike to buy',
    'tell me a joke',
    'who made you',
    'hi',
    'hello',
    'good morning',
  ];
  if (unrelated.some((it) => lower === it || (it.length > 3 && lower.includes(it)))) {
    return {
      id: `off_${Date.now()}`,
      sessionId,
      senderRole: 'AI',
      content: `MotoBuddy Offline Mechanic: I specialize in motorcycle mechanical & electrical fault diagnostics and bike specs for your ${moto.make} ${moto.model}.\n\nDescribe a physical symptom (e.g., clicking starter, brake squeal, clutch slipping, engine misfire) or ask for oil grade, tyre PSI, chain slack & torque specs.`,
      isOffline: true,
    };
  }

  if (lower.includes('click')) {
    const hasStarter = ['start', 'ignition', 'key', 'button', 'crank', 'dash', 'self', 'relay', 'battery'].some(
      (k) => lower.includes(k)
    );
    const hasEngine = ['engine', 'motor', 'running', 'idling', 'block', 'valves', 'tapping'].some(
      (k) => lower.includes(k)
    );
    const hasWheel = ['wheel', 'chain', 'pushing', 'moving', 'rolling', 'sprocket'].some((k) =>
      lower.includes(k)
    );
    if (!hasStarter && !hasEngine && !hasWheel) {
      return {
        id: `off_${Date.now()}`,
        sessionId,
        senderRole: 'AI',
        content:
          'Offline Mode: I need a bit more detail about the clicking noise. Is it:\n1. Clicking when pressing the starter button?\n2. Clicking/ticking from the engine while running?\n3. Clicking from the drive chain or rear wheel while moving?',
        isOffline: true,
      };
    }
  }

  const scored = KNOWLEDGE_BASE.map((entry) => {
    let score = 0;
    for (const [kw, weight] of Object.entries(entry.weightedKeywords)) {
      if (lower.includes(kw)) score += weight;
    }
    return { entry, score };
  }).sort((a, b) => b.score - a.score);

  const best = scored[0];
  if (!best || best.score < 3) {
    return {
      id: `off_${Date.now()}`,
      sessionId,
      senderRole: 'AI',
      content: `Offline Mode: I received your note about '${trimmed}'.\n\nTo narrow down the fault on your ${moto.make} ${moto.model}, please tell me:\n• Which area is affected (starter, battery, engine, clutch, chain, brakes, tyres, suspension)?\n• Any warning lights, smoke color, or lever feel?\n• Or click any Quick Diagnostic Symptom chip above!`,
      isOffline: true,
    };
  }

  const fault = best.entry;
  const lines: string[] = [
    `${fault.isWarning ? '⚠ ' : ''}${fault.displayName.toUpperCase()} (${moto.make} ${moto.model})`,
    `Status: ${fault.rideStatus}`,
    '',
    fault.summary,
    '',
    'Probable Causes:',
    ...fault.probableCauses.map((c) => `• ${c}`),
    '',
    'Inspection Steps:',
    ...fault.inspectionSteps.map((s, idx) => `${idx + 1}. ${s}`),
    '',
    buildModelAndHistoryNote(moto, fault.id, maintenanceRecords),
    '',
    `Tip: ${fault.preventiveTip}`,
  ];

  return {
    id: `off_${Date.now()}`,
    sessionId,
    senderRole: 'AI',
    content: lines.join('\n'),
    isWarning: fault.isWarning,
    isOffline: true,
  };
}
