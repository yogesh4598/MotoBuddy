import { Cpu, Globe, ShieldCheck, Smartphone } from 'lucide-react';
import { Badge, Card, PageHeader, SectionHeader } from '../../components';

const PARITY_NOTES = [
  {
    feature: 'Auth, Garage, Trips, Maintenance, Fuel, ICE & Docs Vault',
    web: 'Full MySQL sync via existing PHP REST API (backend/api/v1/)',
    android: 'Same endpoints, shared rider_metadata JSON bundle',
  },
  {
    feature: 'Interactive Maps, Routing & Nearby Services',
    web: 'MapLibre GL JS + OpenFreeMap Liberty tiles + OSRM + Overpass + Nominatim',
    android: 'MapLibre Native Android SDK + same open services',
  },
  {
    feature: 'AI Mechanic Chat & 16-Domain RAG',
    web: 'Calls mechanic/chat.php -> FastAPI SLM/RAG + local 16-domain offline fallback',
    android: 'Calls same chat.php + FastAPI + local Kotlin KB',
  },
  {
    feature: 'Acoustic Engine Anomaly & Wear Inspector',
    web: 'Web Audio API 4s WAV recorder + HTML5 Canvas Sobel/HSV signals + server AI',
    android: 'AudioRecord PCM + Canvas/MobileCLIP ONNX + server AI',
  },
  {
    feature: 'Service Bill Parser & Voice Assistant',
    web: 'Invoice text/file parser via parse_bill.php + Web SpeechRecognition/SpeechSynthesis',
    android: 'ML Kit Vision OCR + Android SpeechRecognizer + voice_intent.php',
  },
  {
    feature: 'Live Ride Speedometer & Lean Telemetry',
    web: 'Browser Geolocation watchPosition + GPX 1.1 download (0 deg lean on desktop)',
    android: 'FusedLocationProvider + hardware Rotation Vector gyroscope lean angle',
  },
];

export function AboutPage() {
  return (
    <div className="space-y-6">
      <PageHeader
        kicker="MotoBuddy Platform Architecture"
        title="About MotoBuddy Web"
        description="Unified browser companion to the MotoBuddy 2 Android application, sharing one PHP REST gateway, Python FastAPI AI microservice, and MySQL database."
      />

      <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
        <Card>
          <div className="flex items-center gap-2.5 text-brand mb-2">
            <Globe className="w-5 h-5" />
            <h3 className="text-sm font-extrabold uppercase tracking-wider">Web Client</h3>
          </div>
          <p className="text-xs text-ink-secondary leading-relaxed">
            React 19 + TypeScript + Tailwind CSS v4 + MapLibre GL JS running natively in desktop and mobile browsers without modifying Android or PHP codebases.
          </p>
        </Card>
        <Card>
          <div className="flex items-center gap-2.5 text-cyan mb-2">
            <Cpu className="w-5 h-5" />
            <h3 className="text-sm font-extrabold uppercase tracking-wider">Hybrid AI Engine</h3>
          </div>
          <p className="text-xs text-ink-secondary leading-relaxed">
            FastAPI diagnostic service (TF-IDF + sentence-transformers RAG, wear CV fusion, FFT audio classifier, bike recognizer, voice intents) with instant offline KB fallback.
          </p>
        </Card>
        <Card>
          <div className="flex items-center gap-2.5 text-status-success mb-2">
            <Smartphone className="w-5 h-5" />
            <h3 className="text-sm font-extrabold uppercase tracking-wider">Shared Account Sync</h3>
          </div>
          <p className="text-xs text-ink-secondary leading-relaxed">
            Sign in with your existing MotoBuddy Android account credentials — motorcycles, service bills, trips, fuel logs, ICE contacts, and docs sync cleanly via MySQL.
          </p>
        </Card>
      </div>

      <Card>
        <SectionHeader
          title="Web vs Native Android Capability Matrix"
          subtitle="Transparent breakdown of browser vs device-hardware features"
          action={<Badge tone="cyan">Honest Telemetry</Badge>}
        />
        <div className="mt-4 overflow-x-auto">
          <table className="w-full text-left border-collapse text-xs">
            <thead>
              <tr className="border-b border-divider text-ink-secondary uppercase tracking-wider">
                <th className="py-2.5 pr-4">Module</th>
                <th className="py-2.5 pr-4">Web Version Behavior</th>
                <th className="py-2.5">Android App Counterpart</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-subtle">
              {PARITY_NOTES.map((row) => (
                <tr key={row.feature}>
                  <td className="py-3 pr-4 font-bold text-ink-primary">{row.feature}</td>
                  <td className="py-3 pr-4 text-cyan">{row.web}</td>
                  <td className="py-3 text-ink-secondary">{row.android}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </Card>

      <Card>
        <div className="flex items-start gap-3 text-xs text-ink-secondary">
          <ShieldCheck className="w-5 h-5 text-brand shrink-0 mt-0.5" />
          <p className="leading-relaxed">
            Map tiles &amp; open geospatial data powered by OpenFreeMap, OpenStreetMap contributors, Nominatim, Photon, Overpass API, OSRM, and Open-Meteo. No user passwords or personal telemetry are stored in third-party analytics services.
          </p>
        </div>
      </Card>
    </div>
  );
}
