import { useCallback, useEffect, useRef, useState } from 'react';
import { Mic, MicOff, Send, Volume2 } from 'lucide-react';
import { useNavigate } from 'react-router-dom';
import { Badge, Button, Card, Input, Modal } from '..';
import { ROUTE_PATHS } from '../../routes/paths';
import { mechanicService } from '../../services';
import { useRiderData } from '../../store';
import type { VoiceIntentResult, VoiceIntentType } from '../../types';
import { displayBikeTitle, formatOdometerUnit } from '../../utilities/smartGarage';

interface SpeechRecognitionInstance {
  lang: string;
  interimResults: boolean;
  maxAlternatives: number;
  onresult: ((ev: { results: ArrayLike<ArrayLike<{ transcript: string }>> }) => void) | null;
  onerror: ((ev: { error?: string }) => void) | null;
  onend: (() => void) | null;
  start: () => void;
  stop: () => void;
}

const VOICE_QUICK_CHIPS = [
  'Nearest petrol pump',
  'Nearest bike workshop',
  'Check riding weather',
  'My bike health status',
  'Show my bike documents',
  'Open SOS emergency help',
  'Engine making ticking noise',
];

function classifyVoiceLocally(text: string): VoiceIntentResult {
  const q = text.toLowerCase();
  if (q.includes('petrol') || q.includes('fuel pump') || q.includes('gas')) {
    return { intent: 'NEAREST_PETROL', confidence: 0.9, spokenAdvice: 'Opening nearby petrol pumps.' };
  }
  if (q.includes('repair') || q.includes('workshop') || q.includes('mechanic shop') || q.includes('puncture')) {
    return { intent: 'NEAREST_REPAIR', confidence: 0.88, spokenAdvice: 'Searching nearby motorcycle workshops.' };
  }
  if (q.includes('hospital') || q.includes('doctor')) {
    return { intent: 'NEAREST_HOSPITAL', confidence: 0.9, spokenAdvice: 'Locating nearest hospitals.' };
  }
  if (q.includes('weather') || q.includes('rain') || q.includes('wind')) {
    return { intent: 'WEATHER_CHECK', confidence: 0.9, spokenAdvice: 'Checking live riding weather.' };
  }
  if (q.includes('status') || q.includes('odometer') || q.includes('spec') || q.includes('garage')) {
    return { intent: 'BIKE_STATUS', confidence: 0.88, spokenAdvice: 'Opening your motorcycle status in My Garage.' };
  }
  if (q.includes('scenic') || q.includes('route') || q.includes('explore')) {
    return { intent: 'SCENIC_ROUTES', confidence: 0.85, spokenAdvice: 'Opening scenic riding routes.' };
  }
  if (q.includes('document') || q.includes('insurance') || q.includes('license') || q.includes('puc')) {
    return { intent: 'DOCUMENTS', confidence: 0.9, spokenAdvice: 'Opening digital bike documents vault.' };
  }
  if (q.includes('plan') || q.includes('navigate') || q.includes('trip')) {
    return { intent: 'TRIP_PLANNING', confidence: 0.86, spokenAdvice: 'Opening OSRM Route Planner.' };
  }
  if (q.includes('fuel') || q.includes('mileage') || q.includes('calculator')) {
    return { intent: 'FUEL_LOG', confidence: 0.85, spokenAdvice: 'Opening Fuel Calculator and Refill Log.' };
  }
  if (q.includes('sos') || q.includes('emergency') || q.includes('crash') || q.includes('accident')) {
    return { intent: 'EMERGENCY_SOS', confidence: 0.94, spokenAdvice: 'Opening Emergency SOS Console.' };
  }
  return {
    intent: 'MECHANIC_DIAGNOSIS',
    confidence: 0.78,
    spokenAdvice: 'Sending your query to the AI Mechanic Assistant.',
  };
}

export function VoiceAssistantButton() {
  const { activeBike, preferences } = useRiderData();
  const navigate = useNavigate();

  const [isOpen, setIsOpen] = useState(false);
  const [commandText, setCommandText] = useState('');
  const [isListening, setIsListening] = useState(false);
  const [isRouting, setIsRouting] = useState(false);
  const [lastResult, setLastResult] = useState<VoiceIntentResult | null>(null);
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
    return () => {
      recognitionRef.current?.stop();
    };
  }, []);

  const speakAdvice = useCallback((message: string) => {
    if (typeof window !== 'undefined' && 'speechSynthesis' in window) {
      window.speechSynthesis.cancel();
      const utt = new SpeechSynthesisUtterance(message);
      window.speechSynthesis.speak(utt);
    }
  }, []);

  const executeIntentNavigation = useCallback(
    (res: VoiceIntentResult, rawText: string) => {
      const map: Record<VoiceIntentType, string> = {
        NEAREST_PETROL: ROUTE_PATHS.nearby,
        NEAREST_REPAIR: ROUTE_PATHS.nearby,
        NEAREST_HOSPITAL: ROUTE_PATHS.nearby,
        WEATHER_CHECK: ROUTE_PATHS.weather,
        BIKE_STATUS: ROUTE_PATHS.garage,
        SCENIC_ROUTES: ROUTE_PATHS.trips,
        TOURIST_PLACES: ROUTE_PATHS.trips,
        DOCUMENTS: ROUTE_PATHS.documents,
        TRIP_PLANNING: ROUTE_PATHS.tripPlan,
        FUEL_LOG: ROUTE_PATHS.fuel,
        EMERGENCY_SOS: ROUTE_PATHS.safety,
        MECHANIC_DIAGNOSIS: `${ROUTE_PATHS.mechanic}?prompt=${encodeURIComponent(rawText)}`,
        UNKNOWN: `${ROUTE_PATHS.mechanic}?prompt=${encodeURIComponent(rawText)}`,
      };
      const target = map[res.intent] ?? ROUTE_PATHS.mechanic;
      const bikeLine = activeBike
        ? `${displayBikeTitle(activeBike)} (${formatOdometerUnit(activeBike.odometerKm, preferences)})`
        : 'MotoBuddy Cockpit';
      const spoken =
        res.spokenAdvice || `${bikeLine}: navigating to requested module.`;
      speakAdvice(spoken);
      setIsOpen(false);
      navigate(target);
    },
    [activeBike, preferences, navigate, speakAdvice]
  );

  const runCommand = useCallback(
    async (text: string) => {
      const cleaned = text.trim();
      if (!cleaned) return;
      setCommandText(cleaned);
      setIsRouting(true);
      try {
        const res = await mechanicService.voiceIntent({
          text: cleaned,
          motorcycleModel: displayBikeTitle(activeBike),
          odometerKm: activeBike?.odometerKm,
        });
        setLastResult(res);
        executeIntentNavigation(res, cleaned);
      } catch {
        const local = classifyVoiceLocally(cleaned);
        setLastResult(local);
        executeIntentNavigation(local, cleaned);
      } finally {
        setIsRouting(false);
      }
    },
    [activeBike, executeIntentNavigation]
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
    rec.interimResults = false;
    rec.maxAlternatives = 1;
    rec.onresult = (ev) => {
      const transcript = ev.results?.[0]?.[0]?.transcript ?? '';
      setIsListening(false);
      if (transcript.trim()) {
        void runCommand(transcript);
      }
    };
    rec.onerror = () => setIsListening(false);
    rec.onend = () => setIsListening(false);
    recognitionRef.current = rec;
    setIsListening(true);
    rec.start();
  }

  return (
    <>
      <button
        type="button"
        onClick={() => setIsOpen(true)}
        aria-label="Open Voice Riding Assistant"
        className="fixed right-5 bottom-20 lg:bottom-6 z-30 h-13 w-13 rounded-full bg-brand text-midnight shadow-xl hover:bg-brand-light flex items-center justify-center border-2 border-midnight transition-transform hover:scale-105 cursor-pointer"
        title="Voice Riding Assistant"
      >
        <Mic className="w-5 h-5" />
      </button>

      <Modal
        isOpen={isOpen}
        onClose={() => {
          recognitionRef.current?.stop();
          setIsListening(false);
          setIsOpen(false);
        }}
        title="MotoBuddy Voice Assistant"
        subtitle="Browser SpeechRecognition + Web Speech + /mechanic/voice_intent.php"
        size="md"
      >
        <div className="space-y-4">
          <div className="rounded-xl border border-subtle bg-graphite p-4 flex items-center justify-between gap-3">
            <div>
              <p className="text-xs font-bold uppercase tracking-wider text-cyan">Hands-Free Routing</p>
              <p className="text-xs text-ink-secondary mt-0.5">
                {SpeechRecognitionCtor
                  ? isListening
                    ? 'Listening now... speak a rider command or symptom.'
                    : 'Click Start Mic or choose a quick voice command below.'
                  : 'Browser SpeechRecognition unsupported here; type or click a command chip below.'}
              </p>
            </div>
            {SpeechRecognitionCtor && (
              <Button
                variant={isListening ? 'danger' : 'cyan'}
                size="sm"
                leftIcon={isListening ? <MicOff className="w-4 h-4" /> : <Mic className="w-4 h-4" />}
                onClick={toggleListening}
              >
                {isListening ? 'Stop' : 'Start Mic'}
              </Button>
            )}
          </div>

          <form
            onSubmit={(e) => {
              e.preventDefault();
              void runCommand(commandText);
            }}
            className="flex gap-2"
          >
            <div className="flex-1">
              <Input
                placeholder="Ask e.g. 'Nearest petrol pump' or 'Brakes feel spongy'"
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
              Go
            </Button>
          </form>

          <div className="space-y-2">
            <p className="text-[11px] font-bold uppercase tracking-wider text-ink-muted">
              Quick Voice Intents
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

          {lastResult && (
            <Card accent="cyan" className="text-xs space-y-1">
              <div className="flex items-center justify-between">
                <Badge tone="cyan">{lastResult.intent}</Badge>
                <span className="text-ink-muted">
                  Confidence {Math.round(lastResult.confidence * 100)}%
                </span>
              </div>
              {lastResult.spokenAdvice && (
                <p className="text-ink-primary flex items-center gap-1.5 pt-1">
                  <Volume2 className="w-3.5 h-3.5 text-brand shrink-0" />
                  <span>{lastResult.spokenAdvice}</span>
                </p>
              )}
            </Card>
          )}
        </div>
      </Modal>
    </>
  );
}
