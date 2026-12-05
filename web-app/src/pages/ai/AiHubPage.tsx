import { useState } from 'react';
import {
  Activity,
  Bike,
  Bot,
  Camera,
  FileText,
  Sparkles,
  Stethoscope,
} from 'lucide-react';
import { Link } from 'react-router-dom';
import { Badge, Button, Card, PageHeader } from '../../components';
import {
  AcousticScannerModal,
  BikeIdentifierModal,
  BillParserModal,
  WearInspectorModal,
} from '../../components/ai';
import { ROUTE_PATHS } from '../../routes/paths';
import { useRiderData } from '../../store';
import { displayBikeTitle } from '../../utilities/smartGarage';

export function AiHubPage() {
  const { activeBike } = useRiderData();

  const [wearOpen, setWearOpen] = useState(false);
  const [acousticOpen, setAcousticOpen] = useState(false);
  const [bikeIdOpen, setBikeIdOpen] = useState(false);
  const [billOpen, setBillOpen] = useState(false);

  return (
    <div className="space-y-6">
      <PageHeader
        kicker="MotoBuddy AI Diagnostic Suite"
        title="AI Features Hub"
        description={`Launch conversational 16-domain repair advice, FFT engine sound scanning, 6-part visual wear detection, bike recognition, and service bill parsing for ${displayBikeTitle(
          activeBike
        )}.`}
      />

      <div className="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-3 gap-5">
        <Card accent="cyan" className="flex flex-col justify-between gap-4">
          <div className="space-y-2.5">
            <div className="flex items-center justify-between">
              <div className="h-11 w-11 rounded-xl bg-cyan/15 text-cyan flex items-center justify-center">
                <Bot className="w-6 h-6" />
              </div>
              <Badge tone="cyan">SLM + RAG + Offline KB</Badge>
            </div>
            <h3 className="text-base font-extrabold text-ink-primary">AI Mechanic Chat</h3>
            <p className="text-xs text-ink-secondary leading-relaxed">
              Multi-session diagnostic assistant trained across 16 motorcycle fault domains plus 40-model factory specs and torques.
            </p>
          </div>
          <Link to={ROUTE_PATHS.mechanic}>
            <Button variant="cyan" fullWidth>
              Open AI Mechanic
            </Button>
          </Link>
        </Card>

        <Card accent="orange" className="flex flex-col justify-between gap-4">
          <div className="space-y-2.5">
            <div className="flex items-center justify-between">
              <div className="h-11 w-11 rounded-xl bg-brand/15 text-brand flex items-center justify-center">
                <Activity className="w-6 h-6" />
              </div>
              <Badge tone="orange">Web Audio + SciPy FFT</Badge>
            </div>
            <h3 className="text-base font-extrabold text-ink-primary">
              Acoustic Engine Scanner
            </h3>
            <p className="text-xs text-ink-secondary leading-relaxed">
              Records 4s of 16kHz audio near the cylinder head to detect valve tappet ticking, timing chain rattle, and misfires.
            </p>
          </div>
          <Button variant="primary" fullWidth onClick={() => setAcousticOpen(true)}>
            Start Acoustic Scan
          </Button>
        </Card>

        <Card className="flex flex-col justify-between gap-4">
          <div className="space-y-2.5">
            <div className="flex items-center justify-between">
              <div className="h-11 w-11 rounded-xl bg-graphite border border-divider text-cyan flex items-center justify-center">
                <Camera className="w-6 h-6" />
              </div>
              <Badge tone="neutral">6 Components</Badge>
            </div>
            <h3 className="text-base font-extrabold text-ink-primary">
              Visual Component Wear Inspector
            </h3>
            <p className="text-xs text-ink-secondary leading-relaxed">
              Inspect tyres, chains, brake discs/pads, spark plugs, fork seals, and dashboard lights using canvas Sobel/HSV + vision AI.
            </p>
          </div>
          <Button variant="secondary" fullWidth onClick={() => setWearOpen(true)}>
            Inspect Part Photo
          </Button>
        </Card>

        <Card className="flex flex-col justify-between gap-4">
          <div className="space-y-2.5">
            <div className="flex items-center justify-between">
              <div className="h-11 w-11 rounded-xl bg-graphite border border-divider text-brand flex items-center justify-center">
                <Bike className="w-6 h-6" />
              </div>
              <Badge tone="neutral">40+ Bikes</Badge>
            </div>
            <h3 className="text-base font-extrabold text-ink-primary">AI Bike Identifier</h3>
            <p className="text-xs text-ink-secondary leading-relaxed">
              Identify motorcycle models including Indian commuters and sport bikes and assign them straight to your garage.
            </p>
          </div>
          <Button variant="secondary" fullWidth onClick={() => setBikeIdOpen(true)}>
            Identify Bike Photo
          </Button>
        </Card>

        <Card className="flex flex-col justify-between gap-4">
          <div className="space-y-2.5">
            <div className="flex items-center justify-between">
              <div className="h-11 w-11 rounded-xl bg-graphite border border-divider text-status-success flex items-center justify-center">
                <FileText className="w-6 h-6" />
              </div>
              <Badge tone="success">Completed / Upcoming</Badge>
            </div>
            <h3 className="text-base font-extrabold text-ink-primary">Service Bill Parser</h3>
            <p className="text-xs text-ink-secondary leading-relaxed">
              Extract categories, costs, and next-due odometer targets from workshop invoices and sync them into your service logbook.
            </p>
          </div>
          <Button variant="secondary" fullWidth onClick={() => setBillOpen(true)}>
            Parse Service Invoice
          </Button>
        </Card>

        <Card className="flex flex-col justify-between gap-4">
          <div className="space-y-2.5">
            <div className="flex items-center justify-between">
              <div className="h-11 w-11 rounded-xl bg-graphite border border-divider text-ink-primary flex items-center justify-center">
                <Stethoscope className="w-6 h-6" />
              </div>
              <Badge tone="neutral">Telemetry Check</Badge>
            </div>
            <h3 className="text-base font-extrabold text-ink-primary">
              Full Health &amp; Diagnostics
            </h3>
            <p className="text-xs text-ink-secondary leading-relaxed">
              Review all 5 bill-backed wear intervals, fuel efficiency drop anomalies, and voice assistant controls in one dashboard.
            </p>
          </div>
          <Link to={ROUTE_PATHS.diagnostics}>
            <Button variant="secondary" fullWidth leftIcon={<Sparkles className="w-4 h-4" />}>
              Open Diagnostics Console
            </Button>
          </Link>
        </Card>
      </div>

      <WearInspectorModal isOpen={wearOpen} onClose={() => setWearOpen(false)} />
      <AcousticScannerModal isOpen={acousticOpen} onClose={() => setAcousticOpen(false)} />
      <BikeIdentifierModal isOpen={bikeIdOpen} onClose={() => setBikeIdOpen(false)} />
      <BillParserModal isOpen={billOpen} onClose={() => setBillOpen(false)} />
    </div>
  );
}
