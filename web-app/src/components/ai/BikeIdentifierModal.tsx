import { useEffect, useMemo, useState } from 'react';
import {
  BatteryCharging,
  Bike,
  Check,
  Droplets,
  Fuel,
  Gauge,
  Sparkles,
  Upload,
  Wrench,
} from 'lucide-react';
import { Badge, Button, Card, Input, Modal } from '..';
import { mechanicService } from '../../services';
import { useRiderData, useToast } from '../../store';
import type { IdentifyBikeResult } from '../../types';
import { extractBikeVisualFeaturesFromFile } from '../../utilities/media';
import {
  BIKE_SPECS_CATALOG,
  findBikeEconomy,
  findBikeSpec,
} from '../../utilities/bikeSpecsCatalog';

interface BikeIdentifierModalProps {
  isOpen: boolean;
  onClose: () => void;
  mode?: 'assign' | 'add';
  onAssigned?: (make: string, model: string) => void;
}

export function BikeIdentifierModal({
  isOpen,
  onClose,
  mode = 'assign',
  onAssigned,
}: BikeIdentifierModalProps) {
  const { activeBike, saveActiveBike } = useRiderData();
  const { showToast } = useToast();

  const [hintText, setHintText] = useState('');
  const [previewUrl, setPreviewUrl] = useState('');
  const [isScanning, setIsScanning] = useState(false);
  const [result, setResult] = useState<IdentifyBikeResult | null>(null);
  const [selectedCandidate, setSelectedCandidate] = useState<{
    make: string;
    model: string;
    confidence: number;
  } | null>(null);
  const [addAsNew, setAddAsNew] = useState(mode === 'add' || !activeBike);
  const [yearInput, setYearInput] = useState(String(new Date().getFullYear()));
  const [odometerInput, setOdometerInput] = useState('0');
  const [isApplying, setIsApplying] = useState(false);

  useEffect(() => {
    setAddAsNew(mode === 'add' || !activeBike);
  }, [mode, activeBike, isOpen]);

  const activeSpec = useMemo(() => {
    if (!selectedCandidate) return null;
    return findBikeSpec(selectedCandidate.make, selectedCandidate.model);
  }, [selectedCandidate]);

  const activeEconomy = useMemo(() => {
    if (!activeSpec) return null;
    return findBikeEconomy(activeSpec.make, activeSpec.model);
  }, [activeSpec]);

  async function handleSelectPhoto(e: React.ChangeEvent<HTMLInputElement>) {
    const file = e.target.files?.[0];
    e.target.value = '';
    if (!file) return;
    setIsScanning(true);
    setResult(null);
    setSelectedCandidate(null);
    try {
      const resized = await extractBikeVisualFeaturesFromFile(file);
      setPreviewUrl(resized.dataUrl);
      if (resized.qualityIssue && !hintText.trim()) {
        setResult({
          make: 'Unidentified',
          model: 'Retake Photo',
          confidence: 0,
          source: 'quality_gate',
          matchReason:
            resized.qualityMessage ??
            'Photo lacks sufficient edge contrast. Upload a crisp side-profile motorcycle image or type a tank badge hint.',
          alternatives: [],
        });
        return;
      }
      const res = await mechanicService.identifyBike({
        imageBase64: resized.base64,
        filename: file.name,
        ocrText: hintText.trim() || undefined,
        visualFeatures: resized.visualFeatures,
      });
      setResult(res);
      if (
        res.make !== 'Unidentified' &&
        res.source !== 'insufficient_evidence' &&
        res.source !== 'quality_gate' &&
        res.confidence > 0
      ) {
        setSelectedCandidate({
          make: res.make,
          model: res.model,
          confidence: res.confidence,
        });
      }
    } catch (err) {
      showToast({
        type: 'error',
        title: 'Identification failed',
        message: err instanceof Error ? err.message : 'Unable to reach bike recognition service.',
      });
    } finally {
      setIsScanning(false);
    }
  }

  async function applyModel(make: string, model: string) {
    const parsedYear = Number(yearInput);
    const parsedOdo = Number(odometerInput);
    const finalYear =
      Number.isFinite(parsedYear) && parsedYear >= 1970 && parsedYear <= new Date().getFullYear() + 1
        ? Math.round(parsedYear)
        : (activeBike?.year ?? new Date().getFullYear());
    const finalOdo =
      Number.isFinite(parsedOdo) && parsedOdo >= 0
        ? Math.round(parsedOdo)
        : (addAsNew ? 0 : (activeBike?.odometerKm ?? 0));

    setIsApplying(true);
    try {
      await saveActiveBike({
        id: addAsNew ? undefined : activeBike?.id,
        make,
        model,
        year: finalYear,
        odometerKm: finalOdo,
      });
      onAssigned?.(make, model);
      showToast({
        type: 'success',
        title: addAsNew ? 'Motorcycle added to garage' : 'Active motorcycle updated',
        message: `${make} ${model} specs and maintenance profile loaded.`,
      });
      onClose();
    } catch (err) {
      showToast({
        type: 'error',
        title: 'Save failed',
        message: err instanceof Error ? err.message : 'Unable to save motorcycle.',
      });
    } finally {
      setIsApplying(false);
    }
  }

  return (
    <Modal
      isOpen={isOpen}
      onClose={onClose}
      title="AI Bike Model Identifier"
      subtitle={`Identifies ${BIKE_SPECS_CATALOG.length}+ motorcycles & Indian commuters via backend AI + badge hints`}
      size="lg"
    >
      <div className="space-y-4">
        <Input
          label="Badge / Tank Decal Text Hint (optional)"
          placeholder="e.g. Splendor, RS 457, Activa 6G, Classic 350, MT-15"
          value={hintText}
          onChange={(e) => setHintText(e.target.value)}
        />

        <label className="flex flex-col items-center justify-center gap-2 rounded-2xl border border-dashed border-brand/50 bg-graphite hover:bg-elevated p-5 cursor-pointer transition-colors">
          {previewUrl ? (
            <img src={previewUrl} alt="Motorcycle preview" className="max-h-44 rounded-xl object-contain" />
          ) : (
            <Bike className="w-8 h-8 text-brand" />
          )}
          <div className="flex items-center gap-2 text-xs font-semibold text-brand">
            <Upload className="w-4 h-4" />
            <span>
              {isScanning ? 'Identifying motorcycle make & model...' : 'Upload Motorcycle Photo'}
            </span>
          </div>
          <input
            type="file"
            accept="image/*"
            className="sr-only"
            disabled={isScanning}
            onChange={(e) => void handleSelectPhoto(e)}
          />
        </label>

        {result && (() => {
          const isUnidentified =
            result.make === 'Unidentified' ||
            result.source === 'insufficient_evidence' ||
            result.source === 'quality_gate' ||
            result.confidence <= 0;
          const displayCandidate = selectedCandidate ?? {
            make: result.make,
            model: result.model,
            confidence: result.confidence,
          };
          const isLowConfidence = !isUnidentified && displayCandidate.confidence < 0.55;
          return (
            <Card accent={isUnidentified || isLowConfidence ? 'warning' : 'orange'} className="space-y-3">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div className="flex items-center gap-2">
                  <Sparkles className="w-5 h-5 text-brand" />
                  <h4 className="text-base font-extrabold text-ink-primary">
                    {isUnidentified
                      ? 'Unconfirmed / Blurry Photo'
                      : `${displayCandidate.make} ${displayCandidate.model}`}
                  </h4>
                </div>
                <div className="flex items-center gap-2">
                  <Badge tone="neutral">{result.source}</Badge>
                  <Badge
                    tone={
                      isUnidentified
                        ? 'danger'
                        : isLowConfidence
                          ? 'warning'
                          : 'success'
                    }
                  >
                    {isUnidentified
                      ? 'Rejected'
                      : `${Math.round(displayCandidate.confidence * 100)}% match`}
                  </Badge>
                </div>
              </div>

              {result.matchReason && <p className="text-xs text-ink-secondary">{result.matchReason}</p>}

              {!isUnidentified && activeSpec && activeEconomy && (
                <div className="rounded-xl border border-divider bg-carbon/90 p-3.5 space-y-3">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <p className="text-[11px] font-extrabold uppercase tracking-wider text-cyan">
                      Full Factory Specs · {activeSpec.make} {activeSpec.model}
                    </p>
                    <span className="text-[11px] font-semibold text-ink-muted">
                      ~{activeEconomy.kmPerLiter} km/L · {activeEconomy.tankLiters} L tank
                    </span>
                  </div>

                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-2.5 text-xs">
                    <div className="rounded-lg border border-subtle bg-graphite p-2.5">
                      <p className="text-[10px] font-bold uppercase tracking-wider text-ink-muted flex items-center gap-1">
                        <Droplets className="w-3 h-3 text-cyan" />
                        Engine Oil &amp; Interval
                      </p>
                      <p className="mt-1 font-semibold text-ink-primary">
                        {activeSpec.engineOilGrade}
                      </p>
                      <p className="text-[11px] text-ink-secondary">
                        Capacity: {activeSpec.engineOilCapacity} · Every {activeSpec.oilIntervalKm.toLocaleString()} km
                      </p>
                    </div>

                    <div className="rounded-lg border border-subtle bg-graphite p-2.5">
                      <p className="text-[10px] font-bold uppercase tracking-wider text-ink-muted flex items-center gap-1">
                        <Gauge className="w-3 h-3 text-brand" />
                        Cold Tyre PSI &amp; Chain Slack
                      </p>
                      <p className="mt-1 font-semibold text-ink-primary">
                        {activeSpec.coldTyrePsiFront} PSI Front / {activeSpec.coldTyrePsiRear} PSI Rear
                      </p>
                      <p className="text-[11px] text-ink-secondary">
                        Chain: {activeSpec.chainSlackMm} (check every {activeSpec.chainIntervalKm} km)
                      </p>
                    </div>

                    <div className="rounded-lg border border-subtle bg-graphite p-2.5">
                      <p className="text-[10px] font-bold uppercase tracking-wider text-ink-muted flex items-center gap-1">
                        <Wrench className="w-3 h-3 text-status-warning" />
                        Ignition, Brakes &amp; Cooling
                      </p>
                      <p className="mt-1 font-semibold text-ink-primary">{activeSpec.sparkPlugSpec}</p>
                      <p className="text-[11px] text-ink-secondary">
                        {activeSpec.brakeFluidType} · {activeSpec.coolantSpec}
                      </p>
                    </div>

                    <div className="rounded-lg border border-subtle bg-graphite p-2.5">
                      <p className="text-[10px] font-bold uppercase tracking-wider text-ink-muted flex items-center gap-1">
                        <BatteryCharging className="w-3 h-3 text-status-success" />
                        Battery &amp; Wear Intervals
                      </p>
                      <p className="mt-1 font-semibold text-ink-primary">{activeSpec.batterySpec}</p>
                      <p className="text-[11px] text-ink-secondary">
                        Brakes {activeSpec.brakeIntervalKm.toLocaleString()} km · Filter/Plug {activeSpec.airFilterSparkIntervalKm.toLocaleString()} km · Tyres {activeSpec.tyreIntervalKm.toLocaleString()} km
                      </p>
                    </div>
                  </div>

                  <div className="rounded-lg border border-subtle bg-graphite p-2.5 space-y-1.5">
                    <p className="text-[10px] font-bold uppercase tracking-wider text-cyan">
                      Factory Fastener Torque Specs
                    </p>
                    <div className="grid grid-cols-2 sm:grid-cols-4 gap-2 text-xs">
                      {activeSpec.torqueSpecs.map((item) => (
                        <div key={item.component} className="rounded bg-carbon px-2 py-1.5">
                          <p className="text-[10px] text-ink-muted truncate">{item.component}</p>
                          <p className="font-bold text-ink-primary tabular-nums">{item.torqueNm}</p>
                        </div>
                      ))}
                    </div>
                  </div>

                  <p className="text-[11px] text-ink-secondary leading-relaxed flex items-start gap-1.5">
                    <Fuel className="w-3.5 h-3.5 text-brand shrink-0 mt-0.5" />
                    <span>{activeSpec.quickCareNote}</span>
                  </p>
                </div>
              )}

              {!isUnidentified && (
                <div className="space-y-3 pt-1">
                  <div className="grid grid-cols-2 gap-2.5">
                    <Input
                      label="Model Year"
                      type="number"
                      min={1970}
                      max={new Date().getFullYear() + 1}
                      value={yearInput}
                      onChange={(e) => setYearInput(e.target.value)}
                    />
                    <Input
                      label="Odometer (km)"
                      type="number"
                      min={0}
                      value={odometerInput}
                      onChange={(e) => setOdometerInput(e.target.value)}
                    />
                  </div>
                  {activeBike && (
                    <label className="flex items-center gap-2 text-xs text-ink-secondary cursor-pointer select-none">
                      <input
                        type="checkbox"
                        checked={addAsNew}
                        onChange={(e) => setAddAsNew(e.target.checked)}
                        className="accent-brand"
                      />
                      <span>Add as a new garage motorcycle (instead of overwriting {activeBike.make} {activeBike.model})</span>
                    </label>
                  )}
                  <Button
                    variant={isLowConfidence ? 'secondary' : 'primary'}
                    size="sm"
                    leftIcon={<Check className="w-3.5 h-3.5" />}
                    isLoading={isApplying}
                    onClick={() => void applyModel(displayCandidate.make, displayCandidate.model)}
                  >
                    {addAsNew
                      ? (isLowConfidence ? 'Confirm & Add to Garage' : 'Add Bike to My Garage')
                      : (isLowConfidence ? 'Confirm & Assign Estimate' : 'Update Active Bike')}
                  </Button>
                </div>
              )}

              {result.alternatives && result.alternatives.length > 0 && (
                <div className="pt-2 border-t border-subtle space-y-1.5">
                  <p className="text-[11px] font-bold uppercase tracking-wider text-ink-muted">
                    Other Candidates (Tap to Preview Specs)
                  </p>
                  <div className="flex flex-wrap gap-2">
                    <Button
                      variant={
                        displayCandidate.make === result.make && displayCandidate.model === result.model
                          ? 'primary'
                          : 'secondary'
                      }
                      size="sm"
                      onClick={() =>
                        setSelectedCandidate({
                          make: result.make,
                          model: result.model,
                          confidence: result.confidence,
                        })
                      }
                      disabled={isApplying}
                    >
                      {result.make} {result.model} ({Math.round(result.confidence * 100)}%)
                    </Button>
                    {result.alternatives.map((alt) => (
                      <Button
                        key={`${alt.make}-${alt.model}`}
                        variant={
                          displayCandidate.make === alt.make && displayCandidate.model === alt.model
                            ? 'primary'
                            : 'secondary'
                        }
                        size="sm"
                        onClick={() =>
                          setSelectedCandidate({
                            make: alt.make,
                            model: alt.model,
                            confidence: alt.confidence,
                          })
                        }
                        disabled={isApplying}
                      >
                        {alt.make} {alt.model} ({Math.round(alt.confidence * 100)}%)
                      </Button>
                    ))}
                  </div>
                </div>
              )}
            </Card>
          );
        })()}
      </div>
    </Modal>
  );
}
