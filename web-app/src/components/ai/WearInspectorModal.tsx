import { useState } from 'react';
import { Bot, Camera, CheckCircle2, ShieldAlert, Upload } from 'lucide-react';
import { useNavigate } from 'react-router-dom';
import { Badge, Button, Card, Modal } from '..';
import { ROUTE_PATHS } from '../../routes/paths';
import { mechanicService } from '../../services';
import { useRiderData, useToast } from '../../store';
import type { InspectWearResult, WearTarget } from '../../types';
import { extractWearMetricsFromFile } from '../../utilities/media';
import { displayBikeTitle } from '../../utilities/smartGarage';

const WEAR_TARGETS: { key: WearTarget; label: string; tip: string }[] = [
  { key: 'TYRE', label: 'Tyres & Tread', tip: 'Capture tread grooves & sidewall closely' },
  { key: 'CHAIN', label: 'Chain & Sprocket', tip: 'Show rollers & rear sprocket teeth' },
  { key: 'BRAKE_DISC_PAD', label: 'Brake Disc & Pad', tip: 'Frame rotor surface & caliper pad edge' },
  { key: 'SPARK_PLUG', label: 'Spark Plug Tip', tip: 'Focus on center electrode & insulator' },
  { key: 'FORK_SEAL', label: 'Fork Stanchion / Seal', tip: 'Frame upper chrome tube above dust seal' },
  { key: 'DASHBOARD_LIGHT', label: 'Dash Warning Light', tip: 'Capture illuminated warning symbols' },
];

interface WearInspectorModalProps {
  isOpen: boolean;
  onClose: () => void;
  initialTarget?: WearTarget;
}

export function WearInspectorModal({
  isOpen,
  onClose,
  initialTarget = 'TYRE',
}: WearInspectorModalProps) {
  const { activeBike } = useRiderData();
  const { showToast } = useToast();
  const navigate = useNavigate();

  const [target, setTarget] = useState<WearTarget>(initialTarget);
  const [previewUrl, setPreviewUrl] = useState<string>('');
  const [isAnalyzing, setIsAnalyzing] = useState(false);
  const [result, setResult] = useState<InspectWearResult | null>(null);

  async function handleSelectPhoto(e: React.ChangeEvent<HTMLInputElement>) {
    const file = e.target.files?.[0];
    e.target.value = '';
    if (!file) return;

    setIsAnalyzing(true);
    setResult(null);
    try {
      const metrics = await extractWearMetricsFromFile(file);
      setPreviewUrl(`data:image/jpeg;base64,${metrics.imageBase64}`);
      if (metrics.qualityIssue) {
        setResult({
          target,
          conditionLabel: 'POOR IMAGE QUALITY — RETAKE PHOTO',
          healthScore: 0,
          isWarning: true,
          findings:
            metrics.qualityMessage ??
            'Captured photo is too dark, washed out, or lacks surface texture.',
          recommendedAction:
            'Capture a sharp, well-lit close-up of the actual motorcycle part before saving or acting on a diagnosis.',
          source: 'quality_gate',
        });
        return;
      }
      const res = await mechanicService.inspectWear({
        target,
        edgeDensity: metrics.edgeDensity,
        darkRatio: metrics.darkRatio,
        rustRatio: metrics.rustRatio,
        centerEdgeDensity: metrics.centerEdgeDensity,
        shoulderEdgeDensity: metrics.shoulderEdgeDensity,
        lumaStdDev: metrics.lumaStdDev,
        motorcycleModel: displayBikeTitle(activeBike),
        imageBase64: metrics.imageBase64,
      });
      setResult(res);
    } catch (err) {
      showToast({
        type: 'error',
        title: 'Wear inspection error',
        message: err instanceof Error ? err.message : 'Unable to analyze component image.',
      });
    } finally {
      setIsAnalyzing(false);
    }
  }

  function handleDiscussInMechanic() {
    if (!result) return;
    onClose();
    navigate(
      `${ROUTE_PATHS.mechanic}?prompt=${encodeURIComponent(
        `Visual inspection on ${result.target}: ${result.conditionLabel} (score ${result.healthScore}/100). ${result.findings}`
      )}`
    );
  }

  return (
    <Modal
      isOpen={isOpen}
      onClose={onClose}
      title="AI Component Wear Inspector"
      subtitle="HTML5 Canvas Sobel/HSV texture signals + server vision diagnostic"
      size="lg"
    >
      <div className="space-y-4">
        <div className="grid grid-cols-2 sm:grid-cols-3 gap-2">
          {WEAR_TARGETS.map((item) => (
            <button
              key={item.key}
              type="button"
              onClick={() => {
                setTarget(item.key);
                setResult(null);
              }}
              className={[
                'rounded-xl border px-3 py-2 text-left text-xs transition-colors cursor-pointer',
                target === item.key
                  ? 'border-brand bg-brand/15 text-ink-primary'
                  : 'border-divider bg-graphite text-ink-secondary hover:bg-elevated',
              ].join(' ')}
            >
              <p className="font-bold">{item.label}</p>
              <p className="text-[10px] text-ink-muted mt-0.5 line-clamp-1">{item.tip}</p>
            </button>
          ))}
        </div>

        <label className="flex flex-col items-center justify-center gap-2 rounded-2xl border border-dashed border-cyan/50 bg-graphite hover:bg-elevated p-5 cursor-pointer transition-colors">
          {previewUrl ? (
            <img
              src={previewUrl}
              alt="Inspection Preview"
              className="max-h-44 rounded-xl object-contain"
            />
          ) : (
            <Camera className="w-8 h-8 text-cyan" />
          )}
          <div className="flex items-center gap-2 text-xs font-semibold text-cyan">
            <Upload className="w-4 h-4" />
            <span>
              {isAnalyzing
                ? 'Extracting Sobel/HSV signals & running AI diagnostics...'
                : 'Select Component Photo (JPEG / PNG / WebP)'}
            </span>
          </div>
          <input
            type="file"
            accept="image/*"
            className="sr-only"
            disabled={isAnalyzing}
            onChange={(e) => void handleSelectPhoto(e)}
          />
        </label>

        {result && (
          <Card accent={result.isWarning ? 'danger' : 'success'} className="space-y-3">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div className="flex items-center gap-2">
                {result.isWarning ? (
                  <ShieldAlert className="w-5 h-5 text-status-danger" />
                ) : (
                  <CheckCircle2 className="w-5 h-5 text-status-success" />
                )}
                <h4 className="text-sm font-extrabold text-ink-primary">{result.conditionLabel}</h4>
              </div>
              <div className="flex items-center gap-2">
                <Badge tone="neutral">{result.source}</Badge>
                <Badge tone={result.isWarning ? 'danger' : 'success'}>
                  Health {result.healthScore}/100
                </Badge>
              </div>
            </div>
            <p className="text-xs text-ink-secondary leading-relaxed">{result.findings}</p>
            <p className="text-xs font-semibold text-cyan">Action: {result.recommendedAction}</p>
            {result.source !== 'quality_gate' && result.healthScore > 0 && (
              <Button
                variant="primary"
                size="sm"
                leftIcon={<Bot className="w-3.5 h-3.5" />}
                onClick={handleDiscussInMechanic}
              >
                Ask AI Mechanic About Result
              </Button>
            )}
          </Card>
        )}
      </div>
    </Modal>
  );
}
