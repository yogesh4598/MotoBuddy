import { useState } from 'react';
import { Bike, Check, Sparkles, Upload } from 'lucide-react';
import { Badge, Button, Card, Input, Modal } from '..';
import { mechanicService } from '../../services';
import { useRiderData, useToast } from '../../store';
import type { IdentifyBikeResult } from '../../types';
import { extractBikeVisualFeaturesFromFile } from '../../utilities/media';

interface BikeIdentifierModalProps {
  isOpen: boolean;
  onClose: () => void;
}

export function BikeIdentifierModal({ isOpen, onClose }: BikeIdentifierModalProps) {
  const { activeBike, saveActiveBike } = useRiderData();
  const { showToast } = useToast();

  const [hintText, setHintText] = useState('');
  const [previewUrl, setPreviewUrl] = useState('');
  const [isScanning, setIsScanning] = useState(false);
  const [result, setResult] = useState<IdentifyBikeResult | null>(null);
  const [isApplying, setIsApplying] = useState(false);

  async function handleSelectPhoto(e: React.ChangeEvent<HTMLInputElement>) {
    const file = e.target.files?.[0];
    if (!file) return;
    setIsScanning(true);
    setResult(null);
    try {
      const resized = await extractBikeVisualFeaturesFromFile(file);
      setPreviewUrl(resized.dataUrl);
      const res = await mechanicService.identifyBike({
        imageBase64: resized.base64,
        filename: file.name,
        ocrText: hintText.trim() || undefined,
        visualFeatures: resized.visualFeatures,
      });
      setResult(res);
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
    setIsApplying(true);
    try {
      await saveActiveBike({
        id: activeBike?.id,
        make,
        model,
        year: activeBike?.year ?? new Date().getFullYear(),
        odometerKm: activeBike?.odometerKm ?? 0,
      });
      showToast({
        type: 'success',
        title: 'Active motorcycle updated',
        message: `${make} ${model} assigned to your garage.`,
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
      subtitle="Identifies 40+ motorcycles & Indian commuters via backend AI + badge hints"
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

        {result && (
          <Card accent="orange" className="space-y-3">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div className="flex items-center gap-2">
                <Sparkles className="w-5 h-5 text-brand" />
                <h4 className="text-base font-extrabold text-ink-primary">
                  {result.make} {result.model}
                </h4>
              </div>
              <div className="flex items-center gap-2">
                <Badge tone="neutral">{result.source}</Badge>
                <Badge tone="success">{Math.round(result.confidence * 100)}% match</Badge>
              </div>
            </div>

            {result.matchReason && <p className="text-xs text-ink-secondary">{result.matchReason}</p>}

            <Button
              variant="primary"
              size="sm"
              leftIcon={<Check className="w-3.5 h-3.5" />}
              isLoading={isApplying}
              onClick={() => void applyModel(result.make, result.model)}
            >
              Assign to My Garage
            </Button>

            {result.alternatives && result.alternatives.length > 0 && (
              <div className="pt-2 border-t border-subtle space-y-1.5">
                <p className="text-[11px] font-bold uppercase tracking-wider text-ink-muted">
                  Other Candidates
                </p>
                <div className="flex flex-wrap gap-2">
                  {result.alternatives.map((alt) => (
                    <Button
                      key={`${alt.make}-${alt.model}`}
                      variant="secondary"
                      size="sm"
                      onClick={() => void applyModel(alt.make, alt.model)}
                      disabled={isApplying}
                    >
                      {alt.make} {alt.model} ({Math.round(alt.confidence * 100)}%)
                    </Button>
                  ))}
                </div>
              </div>
            )}
          </Card>
        )}
      </div>
    </Modal>
  );
}
