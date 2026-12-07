import { useCallback, useEffect, useRef, useState } from 'react';
import {
  ArrowRight,
  HelpCircle,
  Mic,
  MicOff,
  RotateCcw,
  Send,
  Sparkles,
  Volume2,
  VolumeX,
} from 'lucide-react';
import { useNavigate } from 'react-router-dom';
import { Badge, Button, Card, Input, Modal } from '..';
import { ROUTE_PATHS } from '../../routes/paths';
import { mechanicService, publicGeoWeatherService } from '../../services';
import { useRiderData } from '../../store';
import type { VoiceIntentResult, VoiceIntentType } from '../../types';
import { findBikeEconomy, findBikeSpec } from '../../utilities/bikeSpecsCatalog';
import {
  calculateAverageMileage,
  countActiveRiderAlerts,
  displayBikeTitle,
  formatOdometerUnit,
} from '../../utilities/smartGarage';

interface SpeechRecognitionInstance {
  lang: string;
  interimResults: boolean;
  maxAlternatives: number;
  onresult: ((ev: { results: ArrayLike<ArrayLike<{ transcript: string }> & { isFinal?: boolean }> }) => void) | null;
  onerror: ((ev: { error?: string }) => void) | null;
  onend: (() => void) | null;
  start: () => void;
  stop: () => void;
}

const VOICE_QUICK_CHIPS = [
  'Tyre PSI & oil grade',
  'Full tank range',
  'Bike health status',
  'Check riding weather',
  'Nearest petrol pump',
  'Nearest bike workshop',
  'Scan engine sound',
  'Service history',
  'Start live ride',
  'Engine ticking noise',
  'Emergency SOS',
];

const COMMAND_GUIDE_GROUPS = [
  { label: 'Bike Specs', examples: '"Tyre pressure", "Oil grade", "Chain slack", "Drain plug torque", "Spark plug"' },
  { label: 'Health & Range', examples: '"Bike health status", "Full tank range", "Service history", "Fuel cost log"' },
  { label: 'Nearby Maps', examples: '"Nearest petrol pump", "Bike workshop", "Nearest hospital", "Scenic viewpoints"' },
  { label: 'Riding & Weather', examples: '"Check riding weather", "Start live ride", "Plan a trip", "Saved trip history"' },
  { label: 'AI & Safety', examples: '"Scan engine sound", "Inspect tyre wear", "Scan bill", "Brakes squealing", "Emergency SOS", "ICE contacts", "Documents"' },
];

const MECHANIC_SYMPTOM_WORDS = [
  'brake', 'clutch', 'chain', 'engine', 'noise', 'sound', 'smoke',
  'battery', 'overheat', 'wobble', 'tyre', 'tire', 'abs', 'fork',
  'misfire', 'stall', 'click', 'squeal', 'leak', 'tick', 'rattle', 'vibrat', 'start',
];

const SPECS_TRIGGER_WORDS = [
  'spec', 'specs', 'torque', 'nm', 'oil grade', 'which oil', 'what oil',
  'how much oil', 'oil capacity', 'chain slack', 'tyre pressure', 'tire pressure',
  'air pressure', 'psi', 'tyre hawa', 'spark plug', 'brake fluid', 'coolant', 'battery spec',
];

function classifyVoiceLocally(text: string): VoiceIntentResult {
  const q = text.toLowerCase();
  if (['emergency contact', 'ice contact', 'family contact', 'sos contact'].some((k) => q.includes(k))) {
    return { intent: 'ICE_CONTACTS', confidence: 0.94, spokenAdvice: 'Opening your emergency ICE contacts.' };
  }
  if (q.includes('sos') || q.includes('emergency') || q.includes('crash') || q.includes('accident')) {
    if (q.includes('hospital') || q.includes('clinic')) {
      return { intent: 'NEAREST_HOSPITAL', confidence: 0.94, spokenAdvice: 'Locating nearest hospitals.' };
    }
    return { intent: 'EMERGENCY_SOS', confidence: 0.95, spokenAdvice: 'Opening Emergency SOS Console.' };
  }
  if (
    SPECS_TRIGGER_WORDS.some((w) => q.includes(w)) &&
    !['drop', 'flat', 'puncture', 'leak', 'wobbl', 'rattle', 'noise'].some((s) => q.includes(s))
  ) {
    return { intent: 'SPECS_LOOKUP', confidence: 0.94, spokenAdvice: '' };
  }
  if (['tank range', 'fuel range', 'how far can i', 'remaining range', 'full tank range'].some((k) => q.includes(k))) {
    return { intent: 'FUEL_RANGE', confidence: 0.93, spokenAdvice: '' };
  }
  if (['service history', 'service bill', 'maintenance log', 'maintenance record', 'logbook'].some((k) => q.includes(k))) {
    return { intent: 'SERVICE_HISTORY', confidence: 0.92, spokenAdvice: 'Opening Service History and maintenance logbook.' };
  }
  if (['scan wear', 'wear scan', 'inspect wear', 'engine sound', 'audio scan', 'acoustic', 'scan bill', 'identify bike', 'bike photo', 'ai hub', 'diagnostics'].some((k) => q.includes(k))) {
    return { intent: 'AI_DIAGNOSTICS', confidence: 0.92, spokenAdvice: 'Launching AI Diagnostic Scanner.' };
  }
  if (['trip history', 'past ride', 'saved trip', 'previous ride', 'ride history'].some((k) => q.includes(k))) {
    return { intent: 'TRIP_HISTORY', confidence: 0.91, spokenAdvice: 'Opening your saved Trip History.' };
  }
  if (['start ride', 'live ride', 'track ride', 'track my ride', 'speedometer'].some((k) => q.includes(k))) {
    return { intent: 'LIVE_RIDE', confidence: 0.92, spokenAdvice: 'Launching Live GPS Ride Telemetry.' };
  }
  if (q.includes('petrol') || q.includes('fuel pump') || q.includes('gas station') || q.includes('refuel') || q.includes('petrol bunk')) {
    if (q.includes('log') || q.includes('mileage') || q.includes('calculator') || q.includes('cost')) {
      return { intent: 'FUEL_LOG', confidence: 0.9, spokenAdvice: 'Opening Fuel Calculator and Refill Log.' };
    }
    return { intent: 'NEAREST_PETROL', confidence: 0.92, spokenAdvice: 'Opening nearby petrol pumps map.' };
  }
  if (q.includes('repair') || q.includes('workshop') || q.includes('mechanic shop') || q.includes('puncture') || q.includes('service center')) {
    return { intent: 'NEAREST_REPAIR', confidence: 0.9, spokenAdvice: 'Opening nearby motorcycle repair workshops.' };
  }
  if (q.includes('hospital') || q.includes('doctor') || q.includes('clinic')) {
    return { intent: 'NEAREST_HOSPITAL', confidence: 0.9, spokenAdvice: 'Locating nearest hospitals.' };
  }
  if (q.includes('weather') || q.includes('rain') || q.includes('wind') || q.includes('forecast')) {
    return { intent: 'WEATHER_CHECK', confidence: 0.9, spokenAdvice: '' };
  }
  if (q.includes('status') || q.includes('health') || q.includes('odometer') || q.includes('garage')) {
    return { intent: 'BIKE_STATUS', confidence: 0.88, spokenAdvice: '' };
  }
  if (q.includes('scenic') || q.includes('twisty') || q.includes('ghat') || q.includes('explore')) {
    return { intent: 'SCENIC_ROUTES', confidence: 0.85, spokenAdvice: 'Opening curated scenic riding routes.' };
  }
  if (q.includes('viewpoint') || q.includes('waterfall') || q.includes('tourist')) {
    return { intent: 'TOURIST_PLACES', confidence: 0.88, spokenAdvice: 'Opening nearby scenic viewpoints and pit stops.' };
  }
  if (q.includes('document') || q.includes('insurance') || q.includes('license') || q.includes('puc')) {
    return { intent: 'DOCUMENTS', confidence: 0.9, spokenAdvice: 'Opening digital vehicle documents vault.' };
  }
  if (q.includes('plan') || q.includes('navigate') || q.includes('trip') || q.includes('route')) {
    return { intent: 'TRIP_PLANNING', confidence: 0.86, spokenAdvice: 'Opening OSRM Route Planner.' };
  }
  if (q.includes('fuel') || q.includes('mileage') || q.includes('calculator')) {
    return { intent: 'FUEL_LOG', confidence: 0.85, spokenAdvice: 'Opening Fuel Calculator and Refill Log.' };
  }
  if (MECHANIC_SYMPTOM_WORDS.some((w) => q.includes(w))) {
    return {
      intent: 'MECHANIC_DIAGNOSIS',
      confidence: 0.82,
      spokenAdvice: 'Ready to run full 16-domain AI Mechanic diagnostics for that symptom.',
    };
  }
  return {
    intent: 'UNKNOWN',
    confidence: 0,
    spokenAdvice:
      "I didn't recognize that command. Tap 'View Commands' below or try 'Tyre PSI & oil grade', 'Full tank range', or 'Nearest petrol pump'.",
  };
}

function buildTargetedSpecSpeech(make: string, model: string, rawQuery: string): string {
  const spec = findBikeSpec(make, model);
  const q = rawQuery.toLowerCase();
  const title = `${spec.make} ${spec.model}`;
  const axle = spec.torqueSpecs[0]?.torqueNm ?? '90 Nm';
  const drain = spec.torqueSpecs[1]?.torqueNm ?? '22 Nm';
  const parts: string[] = [];

  if (['psi', 'tyre', 'tire', 'air', 'pressure', 'hawa'].some((k) => q.includes(k))) {
    parts.push(`cold tyre pressure is ${spec.coldTyrePsiFront} PSI front and ${spec.coldTyrePsiRear} PSI rear`);
  }
  if (['oil', 'grade', 'capacity', 'lubricant'].some((k) => q.includes(k))) {
    parts.push(`engine oil is ${spec.engineOilGrade} (${spec.engineOilCapacity}) every ${spec.oilIntervalKm} km`);
  }
  if (['chain', 'slack'].some((k) => q.includes(k))) {
    parts.push(`chain slack is ${spec.chainSlackMm}`);
  }
  if (['torque', 'nm', 'axle', 'drain'].some((k) => q.includes(k))) {
    parts.push(`rear axle torque is ${axle} and oil drain plug is ${drain}`);
  }
  if (['plug', 'spark'].some((k) => q.includes(k))) {
    parts.push(`spark plug is ${spec.sparkPlugSpec}`);
  }
  if (['coolant', 'battery', 'brake fluid'].some((k) => q.includes(k))) {
    parts.push(`brake fluid ${spec.brakeFluidType}, cooling ${spec.coolantSpec}, battery ${spec.batterySpec}`);
  }
  if (parts.length > 0) {
    return `For your ${title}, ${parts.join('; ')}.`;
  }
  return `${title}: Engine oil ${spec.engineOilGrade} (${spec.engineOilCapacity}), cold tyres ${spec.coldTyrePsiFront}/${spec.coldTyrePsiRear} PSI, chain slack ${spec.chainSlackMm}, rear axle torque ${axle}.`;
}

function resolveAiHubDeepLink(rawQuery: string): string {
  const q = rawQuery.toLowerCase();
  if (q.includes('sound') || q.includes('audio') || q.includes('acoustic')) return `${ROUTE_PATHS.aiHub}?tool=audio`;
  if (q.includes('wear') || q.includes('inspect') || q.includes('tyre')) return `${ROUTE_PATHS.aiHub}?tool=wear`;
  if (q.includes('bill') || q.includes('receipt')) return `${ROUTE_PATHS.aiHub}?tool=bill`;
  if (q.includes('identify') || q.includes('photo')) return `${ROUTE_PATHS.aiHub}?tool=bike`;
  return ROUTE_PATHS.aiHub;
}

const ROUTE_MAP: Partial<Record<VoiceIntentType, { path: string; label: string; stayInModal?: boolean }>> = {
  NEAREST_PETROL: { path: `${ROUTE_PATHS.nearby}?category=fuel`, label: 'Open Petrol Pumps' },
  NEAREST_REPAIR: { path: `${ROUTE_PATHS.nearby}?category=repair`, label: 'Open Repair Shops' },
  NEAREST_HOSPITAL: { path: `${ROUTE_PATHS.nearby}?category=hospital`, label: 'Open Hospitals' },
  TOURIST_PLACES: { path: `${ROUTE_PATHS.nearby}?category=viewpoint`, label: 'Open Scenic Stops' },
  WEATHER_CHECK: { path: ROUTE_PATHS.weather, label: 'Full Weather Forecast', stayInModal: true },
  SCENIC_ROUTES: { path: ROUTE_PATHS.trips, label: 'Explore Routes' },
  DOCUMENTS: { path: ROUTE_PATHS.documents, label: 'Open Docs Vault' },
  ICE_CONTACTS: { path: ROUTE_PATHS.contacts, label: 'Open ICE Contacts' },
  SERVICE_HISTORY: { path: ROUTE_PATHS.serviceHistory, label: 'Open Service Logbook' },
  AI_DIAGNOSTICS: { path: ROUTE_PATHS.aiHub, label: 'Open AI Suite' },
  TRIP_PLANNING: { path: ROUTE_PATHS.tripPlan, label: 'Open Planner' },
  TRIP_HISTORY: { path: ROUTE_PATHS.tripHistory, label: 'Open Trip History' },
  LIVE_RIDE: { path: ROUTE_PATHS.tripLive, label: 'Open Live Ride' },
  FUEL_LOG: { path: ROUTE_PATHS.fuel, label: 'Open Fuel Log' },
  EMERGENCY_SOS: { path: ROUTE_PATHS.safety, label: 'Open SOS' },
  SPECS_LOOKUP: { path: ROUTE_PATHS.garage, label: 'Open Full Garage Specs', stayInModal: true },
  FUEL_RANGE: { path: ROUTE_PATHS.fuel, label: 'Open Fuel Calculator', stayInModal: true },
  BIKE_STATUS: { path: ROUTE_PATHS.garage, label: 'Open My Garage', stayInModal: true },
  MECHANIC_DIAGNOSIS: { path: ROUTE_PATHS.mechanic, label: 'Open AI Mechanic Chat', stayInModal: true },
};

async function fetchBrowserWeatherSummary(): Promise<string> {
  try {
    let lat = 12.9716;
    let lon = 77.5946;
    let label = 'Local Area';
    if (typeof navigator !== 'undefined' && navigator.geolocation) {
      const coords = await new Promise<{ lat: number; lon: number } | null>((resolve) => {
        navigator.geolocation.getCurrentPosition(
          (pos) => resolve({ lat: pos.coords.latitude, lon: pos.coords.longitude }),
          () => resolve(null),
          { timeout: 3500 }
        );
      });
      if (coords) {
        lat = coords.lat;
        lon = coords.lon;
        label = 'Current Location';
      }
    }
    const w = await publicGeoWeatherService.fetchLiveWeather(lat, lon, label);
    const rainText = w.rainProbPercentage !== null ? `${w.rainProbPercentage}% rain chance` : `${w.humidity}% humidity`;
    const tip = w.isWetRoadCaution
      ? 'Wet road caution active; ride with extra braking margin.'
      : w.windSpeed >= 30
        ? 'Watch out for strong crosswinds.'
        : 'Conditions look good for riding.';
    return `${w.locationName}: ${Math.round(w.temperature)}°C, ${w.conditionText}, wind ${Math.round(w.windSpeed)} km/h, ${rainText}. ${tip}`;
  } catch {
    return 'Opening Live Riding Weather report.';
  }
}

export function VoiceAssistantButton() {
  const { activeBike, maintenance, fuelEntries, documents, contacts, preferences } = useRiderData();
  const navigate = useNavigate();

  const [isOpen, setIsOpen] = useState(false);
  const [commandText, setCommandText] = useState('');
  const [interimText, setInterimText] = useState('');
  const [isListening, setIsListening] = useState(false);
  const [isRouting, setIsRouting] = useState(false);
  const [isMuted, setIsMuted] = useState(false);
  const [showCommandsGuide, setShowCommandsGuide] = useState(false);
  const [lastResult, setLastResult] = useState<(VoiceIntentResult & { rawQuery: string; actionPath?: string; actionLabel?: string }) | null>(null);
  const [history, setHistory] = useState<string[]>([]);
  const recognitionRef = useRef<SpeechRecognitionInstance | null>(null);

  const SpeechRecognitionCtor =
    typeof window !== 'undefined'
      ? ((window as unknown as {
          SpeechRecognition?: new () => SpeechRecognitionInstance;
          webkitSpeechRecognition?: new () => SpeechRecognitionInstance;
        }).SpeechRecognition ??
        (window as unknown as {
          webkitSpeechRecognition?: new () => SpeechRecognitionInstance;
        }).webkitSpeechRecognition)
      : undefined;

  useEffect(() => {
    function onShortcut(e: KeyboardEvent) {
      if ((e.ctrlKey || e.metaKey) && e.shiftKey && e.key.toLowerCase() === 'v') {
        e.preventDefault();
        setIsOpen((prev) => !prev);
      }
    }
    window.addEventListener('keydown', onShortcut);
    return () => {
      window.removeEventListener('keydown', onShortcut);
      recognitionRef.current?.stop();
    };
  }, []);

  const speakAdvice = useCallback(
    (message: string) => {
      if (isMuted || !message) return;
      if (typeof window !== 'undefined' && 'speechSynthesis' in window) {
        window.speechSynthesis.cancel();
        const utt = new SpeechSynthesisUtterance(message);
        utt.rate = 1.02;
        window.speechSynthesis.speak(utt);
      }
    },
    [isMuted]
  );

  const buildRichAdvice = useCallback(
    async (res: VoiceIntentResult, rawText: string): Promise<string> => {
      const make = activeBike?.make ?? '';
      const model = activeBike?.model ?? '';
      const spec = findBikeSpec(make, model);
      const econ = findBikeEconomy(spec.make, spec.model);

      if (res.intent === 'SPECS_LOOKUP') {
        return res.spokenAdvice && res.spokenAdvice.trim().length > 0
          ? res.spokenAdvice
          : buildTargetedSpecSpeech(make, model, rawText);
      }
      if (res.intent === 'FUEL_RANGE') {
        const measuredKmL = calculateAverageMileage(fuelEntries);
        const effKmL = measuredKmL > 0 ? measuredKmL : econ.kmPerLiter;
        const source = measuredKmL > 0 ? 'logged average' : 'catalog baseline';
        const rangeKm = Math.round(effKmL * econ.tankLiters);
        return `${spec.make} ${spec.model} has a ${econ.tankLiters}L tank and ${effKmL.toFixed(1)} km/L (${source}), giving ~${rangeKm} km full-tank range.`;
      }
      if (res.intent === 'WEATHER_CHECK') {
        return await fetchBrowserWeatherSummary();
      }
      if (res.intent === 'BIKE_STATUS') {
        const alerts = countActiveRiderAlerts({
          motorcycle: activeBike,
          maintenance,
          fuelLogs: fuelEntries,
          documents,
          contacts,
        });
        const bikeName = activeBike ? displayBikeTitle(activeBike) : 'Motorcycle not set';
        const odo = activeBike ? formatOdometerUnit(activeBike.odometerKm, preferences) : '0 km';
        return `${bikeName} at ${odo}. Cold PSI ${spec.coldTyrePsiFront}/${spec.coldTyrePsiRear}, oil ${spec.engineOilGrade}, baseline ~${econ.kmPerLiter} km/L. ${alerts > 0 ? `${alerts} active maintenance or document alert(s).` : 'All tracked checks look clear.'}`;
      }
      if (res.spokenAdvice && res.spokenAdvice.trim().length > 0) {
        return res.spokenAdvice;
      }
      return `${displayBikeTitle(activeBike)}: opening requested cockpit view.`;
    },
    [activeBike, maintenance, fuelEntries, documents, contacts, preferences]
  );

  const handleIntentOutcome = useCallback(
    async (res: VoiceIntentResult, rawText: string) => {
      const spoken = await buildRichAdvice(res, rawText);
      speakAdvice(spoken);

      if (res.intent === 'UNKNOWN') {
        setLastResult({ ...res, spokenAdvice: spoken, rawQuery: rawText });
        return;
      }

      const routeInfo = ROUTE_MAP[res.intent];
      if (!routeInfo) return;

      const finalPath =
        res.intent === 'MECHANIC_DIAGNOSIS'
          ? `${routeInfo.path}?prompt=${encodeURIComponent(rawText)}`
          : res.intent === 'AI_DIAGNOSTICS'
            ? resolveAiHubDeepLink(rawText)
            : routeInfo.path;

      setLastResult({
        ...res,
        spokenAdvice: spoken,
        rawQuery: rawText,
        actionPath: finalPath,
        actionLabel: routeInfo.label,
      });

      if (!routeInfo.stayInModal) {
        setIsOpen(false);
        navigate(finalPath);
      }
    },
    [buildRichAdvice, navigate, speakAdvice]
  );

  const runCommand = useCallback(
    async (text: string) => {
      const cleaned = text.trim();
      if (!cleaned) return;
      setCommandText(cleaned);
      setInterimText('');
      setShowCommandsGuide(false);
      setHistory((prev) => [cleaned, ...prev.filter((x) => x.toLowerCase() !== cleaned.toLowerCase())].slice(0, 4));
      setIsRouting(true);
      try {
        const res = await mechanicService.voiceIntent({
          text: cleaned,
          motorcycleModel: displayBikeTitle(activeBike),
          odometerKm: activeBike?.odometerKm,
        });
        await handleIntentOutcome(res, cleaned);
      } catch {
        const local = classifyVoiceLocally(cleaned);
        await handleIntentOutcome(local, cleaned);
      } finally {
        setIsRouting(false);
      }
    },
    [activeBike, handleIntentOutcome]
  );

  function toggleListening() {
    if (!SpeechRecognitionCtor) return;
    if (isListening) {
      recognitionRef.current?.stop();
      setIsListening(false);
      return;
    }

    const rec = new SpeechRecognitionCtor();
    rec.lang = 'en-IN';
    rec.interimResults = true;
    rec.maxAlternatives = 1;
    rec.onresult = (ev) => {
      const latest = ev.results?.[ev.results.length - 1];
      const transcript = latest?.[0]?.transcript ?? '';
      if (latest?.isFinal) {
        setIsListening(false);
        setInterimText('');
        if (transcript.trim()) {
          void runCommand(transcript);
        }
      } else {
        setInterimText(transcript);
      }
    };
    rec.onerror = () => {
      setIsListening(false);
      setInterimText('');
    };
    rec.onend = () => setIsListening(false);
    recognitionRef.current = rec;
    setInterimText('');
    setIsListening(true);
    rec.start();
  }

  return (
    <>
      <button
        type="button"
        onClick={() => setIsOpen(true)}
        aria-label="Open Voice Riding Co-Pilot"
        className="fixed right-5 bottom-20 lg:bottom-6 z-30 h-13 w-13 rounded-full bg-gradient-to-br from-brand-light via-brand to-brand-deep text-midnight shadow-[0_12px_30px_-6px_rgba(255,107,0,0.85)] hover:brightness-110 flex items-center justify-center border-2 border-midnight transition-transform hover:scale-105 active:scale-95 cursor-pointer"
        title="Voice Co-Pilot (Ctrl+Shift+V)"
      >
        <Mic className="w-5 h-5" />
      </button>

      <Modal
        isOpen={isOpen}
        onClose={() => {
          recognitionRef.current?.stop();
          setIsListening(false);
          setInterimText('');
          setIsOpen(false);
        }}
        title="MotoBuddy Voice Co-Pilot"
        subtitle="Hands-free specs, live weather, fuel range & 18-command cockpit · Ctrl+Shift+V"
        size="md"
      >
        <div className="space-y-4">
          <div className="rounded-xl border border-divider bg-carbon/70 p-4 flex items-center justify-between gap-3">
            <div className="min-w-0">
              <div className="flex items-center gap-2">
                <span
                  className={[
                    'h-2 w-2 rounded-full',
                    isListening ? 'bg-brand animate-ping' : 'bg-status-success',
                  ].join(' ')}
                />
                <p className="text-xs font-extrabold uppercase tracking-wider text-cyan">
                  {isListening ? 'Listening Live...' : 'Hands-Free Co-Pilot Ready'}
                </p>
              </div>
              <p className="text-xs text-ink-secondary mt-1 truncate">
                {interimText
                  ? `"${interimText}"`
                  : SpeechRecognitionCtor
                    ? 'Ask about tyre PSI, tank range, weather, nearby pumps, or bike symptoms.'
                    : 'SpeechRecognition unavailable in this browser; type or tap a command below.'}
              </p>
            </div>
            <div className="flex items-center gap-2 shrink-0">
              <button
                type="button"
                onClick={() => setShowCommandsGuide((prev) => !prev)}
                aria-label="View supported voice commands"
                title="View supported voice commands"
                className={[
                  'h-9 w-9 rounded-xl border flex items-center justify-center transition-colors cursor-pointer',
                  showCommandsGuide
                    ? 'border-brand/60 bg-brand/15 text-brand'
                    : 'border-divider bg-surface hover:bg-elevated text-ink-secondary hover:text-ink-primary',
                ].join(' ')}
              >
                <HelpCircle className="w-4 h-4" />
              </button>
              <button
                type="button"
                onClick={() => {
                  const next = !isMuted;
                  setIsMuted(next);
                  if (next && typeof window !== 'undefined' && 'speechSynthesis' in window) {
                    window.speechSynthesis.cancel();
                  }
                }}
                aria-label={isMuted ? 'Unmute voice replies' : 'Mute voice replies'}
                title={isMuted ? 'Unmute voice replies' : 'Mute voice replies'}
                className="h-9 w-9 rounded-xl border border-divider bg-surface hover:bg-elevated flex items-center justify-center text-ink-secondary hover:text-cyan transition-colors cursor-pointer"
              >
                {isMuted ? <VolumeX className="w-4 h-4 text-ink-muted" /> : <Volume2 className="w-4 h-4 text-cyan" />}
              </button>
              {SpeechRecognitionCtor && (
                <Button
                  variant={isListening ? 'danger' : 'cyan'}
                  size="sm"
                  leftIcon={isListening ? <MicOff className="w-4 h-4" /> : <Mic className="w-4 h-4" />}
                  onClick={toggleListening}
                >
                  {isListening ? 'Stop' : 'Speak'}
                </Button>
              )}
            </div>
          </div>

          {showCommandsGuide && (
            <div className="rounded-xl border border-divider bg-carbon/80 p-3.5 space-y-2 text-xs">
              <p className="text-[11px] font-extrabold uppercase tracking-wider text-brand">
                Supported Voice &amp; Text Commands
              </p>
              {COMMAND_GUIDE_GROUPS.map((g) => (
                <div key={g.label} className="leading-relaxed">
                  <span className="font-bold text-ink-primary">{g.label}: </span>
                  <span className="text-ink-secondary">{g.examples}</span>
                </div>
              ))}
            </div>
          )}

          <form
            onSubmit={(e) => {
              e.preventDefault();
              void runCommand(commandText);
            }}
            className="flex gap-2"
          >
            <div className="flex-1">
              <Input
                placeholder="Ask e.g. 'Full tank range', 'Nearest workshop', or 'Brakes spongy'"
                value={commandText}
                onChange={(e) => setCommandText(e.target.value)}
              />
            </div>
            <Button
              type="submit"
              variant="primary"
              isLoading={isRouting}
              leftIcon={<Send className="w-4 h-4" />}
            >
              Ask
            </Button>
          </form>

          <div className="space-y-2">
            <p className="text-[11px] font-bold uppercase tracking-wider text-ink-muted">
              Quick Co-Pilot Prompts
            </p>
            <div className="flex flex-wrap gap-2">
              {VOICE_QUICK_CHIPS.map((chip) => (
                <button
                  key={chip}
                  type="button"
                  onClick={() => void runCommand(chip)}
                  disabled={isRouting}
                  className="rounded-full border border-divider bg-graphite hover:border-cyan/60 hover:text-cyan px-3 py-1.5 text-xs font-medium text-ink-secondary transition-colors cursor-pointer"
                >
                  {chip}
                </button>
              ))}
            </div>
          </div>

          {history.length > 0 && (
            <div className="flex flex-wrap items-center gap-1.5 text-[11px]">
              <span className="text-ink-muted font-semibold flex items-center gap-1">
                <RotateCcw className="w-3 h-3" /> Recent:
              </span>
              {history.map((item) => (
                <button
                  key={item}
                  type="button"
                  onClick={() => void runCommand(item)}
                  className="rounded-md border border-subtle bg-carbon/80 px-2 py-0.5 text-ink-secondary hover:text-brand hover:border-brand/40 transition-colors cursor-pointer"
                >
                  {item}
                </button>
              ))}
            </div>
          )}

          {lastResult && (
            <Card accent={lastResult.intent === 'UNKNOWN' ? 'warning' : 'cyan'} className="text-xs space-y-2.5">
              <div className="flex items-center justify-between gap-2">
                <div className="flex items-center gap-2">
                  <Sparkles className="w-3.5 h-3.5 text-cyan" />
                  <Badge tone={lastResult.intent === 'UNKNOWN' ? 'warning' : 'cyan'}>
                    {lastResult.intent}
                  </Badge>
                </div>
                <div className="flex items-center gap-2">
                  <span className="text-ink-muted tabular-nums">
                    {Math.round(lastResult.confidence * 100)}% match
                  </span>
                  {lastResult.spokenAdvice && (
                    <button
                      type="button"
                      onClick={() => speakAdvice(lastResult.spokenAdvice!)}
                      className="rounded-md border border-divider bg-carbon px-2 py-0.5 text-[10px] font-semibold text-cyan hover:border-cyan/50 cursor-pointer"
                    >
                      Replay
                    </button>
                  )}
                </div>
              </div>
              {lastResult.spokenAdvice && (
                <p className="text-sm text-ink-primary leading-relaxed">{lastResult.spokenAdvice}</p>
              )}
              {lastResult.actionPath && lastResult.actionLabel && (
                <Button
                  variant="primary"
                  size="sm"
                  rightIcon={<ArrowRight className="w-3.5 h-3.5" />}
                  onClick={() => {
                    setIsOpen(false);
                    navigate(lastResult.actionPath!);
                  }}
                >
                  {lastResult.actionLabel}
                </Button>
              )}
            </Card>
          )}
        </div>
      </Modal>
    </>
  );
}
