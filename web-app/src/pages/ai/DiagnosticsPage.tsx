import { useEffect, useMemo, useState } from 'react';
import { Activity, AlertTriangle, Bike, Bot, Camera, FileText } from 'lucide-react';
import { Link, useSearchParams } from 'react-router-dom';
import { Badge, Button, Card, PageHeader, SectionHeader } from '../../components';
import {
  AcousticScannerModal,
  BikeIdentifierModal,
  BillParserModal,
  WearInspectorModal,
} from '../../components/ai';
import { ROUTE_PATHS } from '../../routes/paths';
import { useRiderData } from '../../store';
import {
  analyzeFuelEconomy,
  displayBikeTitle,
  forecastComponentHealth,
  formatDistanceUnit,
} from '../../utilities/smartGarage';

export function DiagnosticsPage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const { activeBike, maintenance, fuelEntries, preferences } = useRiderData();

  const [wearOpen, setWearOpen] = useState(false);
  const [acousticOpen, setAcousticOpen] = useState(false);
  const [bikeIdOpen, setBikeIdOpen] = useState(false);
  const [billOpen, setBillOpen] = useState(false);

  useEffect(() => {
    if (searchParams.get('tab') === 'bill') {
      setBillOpen(true);
      setSearchParams({}, { replace: true });
    }
  }, [searchParams, setSearchParams]);

  const forecasts = useMemo(
    () => forecastComponentHealth(activeBike, maintenance),
    [activeBike, maintenance]
  );
  const fuelReport = useMemo(
    () => analyzeFuelEconomy(fuelEntries, activeBike),
    [fuelEntries, activeBike]
  );

  return (
    <div className="space-y-6">
      <PageHeader
        kicker="Vehicle Health & AI Scanners"
        title="Bike Diagnostics Console"
        description={`Subsystem interval lifespans, fuel efficiency anomaly monitor, and AI hardware inspection scanners for ${displayBikeTitle(
          activeBike
        )}.`}
        actions={
          <Link to={ROUTE_PATHS.mechanic}>
            <Button variant="cyan" size="sm" leftIcon={<Bot className="w-3.5 h-3.5" />}>
              Ask AI Mechanic
            </Button>
          </Link>
        }
      />

      {/* AI Scanner Action Bar */}
      <Card>
        <SectionHeader
          title="Interactive Hardware Scanners"
          subtitle="Run AI inspection checks and send results directly into AI Mechanic"
        />
        <div className="mt-4 grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3">
          <Button
            variant="primary"
            leftIcon={<Activity className="w-4 h-4" />}
            onClick={() => setAcousticOpen(true)}
            fullWidth
          >
            Acoustic Sound Scan
          </Button>
          <Button
            variant="cyan"
            leftIcon={<Camera className="w-4 h-4" />}
            onClick={() => setWearOpen(true)}
            fullWidth
          >
            6-Part Wear Inspector
          </Button>
          <Button
            variant="secondary"
            leftIcon={<FileText className="w-4 h-4 text-status-success" />}
            onClick={() => setBillOpen(true)}
            fullWidth
          >
            Parse Service Bill
          </Button>
          <Button
            variant="secondary"
            leftIcon={<Bike className="w-4 h-4 text-brand" />}
            onClick={() => setBikeIdOpen(true)}
            fullWidth
          >
            Identify Bike Model
          </Button>
        </div>
      </Card>

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        <Card className="lg:col-span-7">
          <SectionHeader
            title="Subsystem Interval Health"
            subtitle="Based on logged service bills vs active odometer"
            action={
              <Link to={ROUTE_PATHS.serviceHistory}>
                <Button variant="secondary" size="sm">
                  Service Logbook
                </Button>
              </Link>
            }
          />
          <div className="mt-4 space-y-3">
            {forecasts.map((item) => (
              <div
                key={item.componentName}
                className="rounded-xl border border-subtle bg-graphite p-3.5 space-y-2"
              >
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div>
                    <p className="text-sm font-bold text-ink-primary">{item.componentName}</p>
                    <p className="text-xs text-ink-muted">{item.specHint}</p>
                  </div>
                  <div className="flex items-center gap-2">
                    {item.hasBillBasis && item.remainingKm !== null && (
                      <span className="text-xs text-ink-secondary tabular-nums">
                        {formatDistanceUnit(item.remainingKm, preferences, 0)} left
                      </span>
                    )}
                    <Badge
                      tone={
                        !item.hasBillBasis
                          ? 'neutral'
                          : (item.healthPercent ?? 0) <= 15
                            ? 'danger'
                            : (item.healthPercent ?? 0) <= 30
                              ? 'warning'
                              : 'success'
                      }
                    >
                      {item.hasBillBasis ? `${item.healthPercent}% · ${item.statusLabel}` : item.statusLabel}
                    </Badge>
                  </div>
                </div>
                <p className="text-[11px] text-ink-muted">{item.basisDescription}</p>
              </div>
            ))}
          </div>
        </Card>

        <Card accent={fuelReport.hasAnomaly ? 'warning' : 'none'} className="lg:col-span-5 space-y-4">
          <SectionHeader
            title="Combustion & Fuel Efficiency"
            action={
              <Badge tone={fuelReport.hasAnomaly ? 'warning' : 'success'}>
                {fuelReport.hasAnomaly ? `-${fuelReport.dropPercent}% Drop` : 'Nominal'}
              </Badge>
            }
          />

          <p className="text-xs text-ink-secondary leading-relaxed">{fuelReport.summary}</p>

          {fuelReport.hasAnomaly && (
            <div className="rounded-xl border border-status-warning/50 bg-surface-warning p-3.5 space-y-2.5">
              <div className="flex items-center gap-2 text-xs font-bold text-status-warning">
                <AlertTriangle className="w-4 h-4" />
                <span>Recommended Action</span>
              </div>
              <Link
                to={`${ROUTE_PATHS.mechanic}?prompt=${encodeURIComponent(
                  fuelReport.suggestedSymptomPrompt
                )}`}
              >
                <Button variant="primary" size="sm" leftIcon={<Bot className="w-3.5 h-3.5" />}>
                  Diagnose Fuel Drop in AI Mechanic
                </Button>
              </Link>
            </div>
          )}

          <div className="rounded-xl border border-subtle bg-graphite p-3.5 text-xs space-y-1.5">
            <p className="font-bold text-ink-primary">Quick Diagnostic Tips</p>
            <p className="text-ink-muted">
              • Run Acoustic Engine Scanner while bike is warm at idle in a quiet spot.
            </p>
            <p className="text-ink-muted">
              • Use Visual Wear Inspector in bright daylight to keep Sobel tread &amp; pad edges crisp.
            </p>
          </div>
        </Card>
      </div>

      <WearInspectorModal isOpen={wearOpen} onClose={() => setWearOpen(false)} />
      <AcousticScannerModal isOpen={acousticOpen} onClose={() => setAcousticOpen(false)} />
      <BikeIdentifierModal isOpen={bikeIdOpen} onClose={() => setBikeIdOpen(false)} />
      <BillParserModal isOpen={billOpen} onClose={() => setBillOpen(false)} />
    </div>
  );
}
