import { useEffect, useState } from 'react';
import {
  Activity,
  Bike,
  Bot,
  Camera,
  FileText,
  Sparkles,
  Stethoscope,
} from 'lucide-react';
import { Link, useSearchParams } from 'react-router-dom';
import { Badge, Button, Card, PageHeader, SlideDeckCarousel } from '../../components';
import {
  AcousticScannerModal,
  BikeIdentifierModal,
  BillParserModal,
  WearInspectorModal,
} from '../../components/ai';
import { ROUTE_PATHS } from '../../routes/paths';
import { useRiderData } from '../../store';
import { displayBikeTitle } from '../../utilities/smartGarage';
import { BIKE_SPECS_CATALOG } from '../../utilities/bikeSpecsCatalog';

export function AiHubPage() {
  const { activeBike } = useRiderData();
  const [searchParams, setSearchParams] = useSearchParams();

  const [wearOpen, setWearOpen] = useState(false);
  const [acousticOpen, setAcousticOpen] = useState(false);
  const [bikeIdOpen, setBikeIdOpen] = useState(false);
  const [billOpen, setBillOpen] = useState(false);

  useEffect(() => {
    const tool = searchParams.get('tool');
    if (!tool) return;
    if (tool === 'wear') setWearOpen(true);
    else if (tool === 'audio') setAcousticOpen(true);
    else if (tool === 'bike') setBikeIdOpen(true);
    else if (tool === 'bill') setBillOpen(true);
    setSearchParams({}, { replace: true });
  }, [searchParams, setSearchParams]);

  return (
    <div className="space-y-6">
      <PageHeader
        kicker="MotoBuddy AI Diagnostic Suite"
        title="AI Features Hub"
        description={`Launch conversational 16-domain repair advice, FFT engine sound scanning, 6-part visual wear detection, bike recognition, and service bill parsing for ${displayBikeTitle(
          activeBike
        )}.`}
      />

      <SlideDeckCarousel
        slides={[
          {
            id: 'ai-acoustic',
            badge: 'SciPy Spectral FFT',
            title: 'Acoustic Engine Noise Scanner',
            subtitle: 'Capture 4 seconds of engine idle sound to flag valve tappet ticking, timing chain rattle & clutch whine.',
            metric: '16 kHz FFT',
            tone: 'orange',
            icon: <Activity className="w-3.5 h-3.5" />,
            actionLabel: 'Launch Audio Scan',
            onAction: () => setAcousticOpen(true),
          },
          {
            id: 'ai-wear',
            badge: 'Vision Wear Scanner',
            title: '6-Part Mechanical Wear Inspector',
            subtitle: 'Inspect tyre tread, chain rust, brake rotors, spark plugs, fork oil seals & dashboard warning icons.',
            metric: '6 Components',
            tone: 'cyan',
            icon: <Camera className="w-3.5 h-3.5" />,
            actionLabel: 'Inspect Part',
            onAction: () => setWearOpen(true),
          },
          {
            id: 'ai-bikeid',
            badge: '60+ Bike Catalog',
            title: 'Photo Bike Model & Specs Identifier',
            subtitle: 'Upload a motorcycle picture to detect make & model and inspect all factory fluids, PSI & torques.',
            metric: `${BIKE_SPECS_CATALOG.length}+ Models`,
            tone: 'success',
            icon: <Bike className="w-3.5 h-3.5" />,
            actionLabel: 'Identify Bike',
            onAction: () => setBikeIdOpen(true),
          },
          {
            id: 'ai-bill',
            badge: 'Receipt OCR',
            title: 'Service Bill Parser & Health Sync',
            subtitle: 'Scan completed or upcoming service receipts to calibrate your 5 component wear meters automatically.',
            metric: 'OCR Engine',
            tone: 'warning',
            icon: <FileText className="w-3.5 h-3.5" />,
            actionLabel: 'Parse Bill',
            onAction: () => setBillOpen(true),
          },
        ]}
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
              <Badge tone="neutral">{BIKE_SPECS_CATALOG.length}+ Bikes</Badge>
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
