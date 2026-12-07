import { useState } from 'react';
import { CheckCircle2, FileText, Sparkles, Upload } from 'lucide-react';
import { Badge, Button, Card, Input, Modal, Textarea } from '..';
import { mechanicService } from '../../services';
import { useRiderData, useToast } from '../../store';
import type { ParsedServiceBill } from '../../types';
import { parseReceiptTextLocally } from '../../utilities/billParserLocal';
import { fileToResizedJpegBase64 } from '../../utilities/media';

interface BillParserModalProps {
  isOpen: boolean;
  onClose: () => void;
}

const SAMPLE_INVOICE = `Authorized Two-Wheeler Service Center
Date: ${new Date().toISOString().slice(0, 10)}
Odometer: 12450 km
1. Motul 7100 10W50 Engine Oil + Oil Filter - Rs 1450
2. Chain Clean & Lube + Front Brake Pads - Rs 850
Grand Total: Rs 2300 (Paid)
Next Service Due at 17450 km`;

export function BillParserModal({ isOpen, onClose }: BillParserModalProps) {
  const { activeBike, addMaintenanceRecord } = useRiderData();
  const { showToast } = useToast();

  const [billImageUrl, setBillImageUrl] = useState('');
  const [attachedFileName, setAttachedFileName] = useState('');
  const [ocrText, setOcrText] = useState('');
  const [isParsing, setIsParsing] = useState(false);
  const [parsed, setParsed] = useState<ParsedServiceBill | null>(null);
  const [isUpcomingOverride, setIsUpcomingOverride] = useState(false);
  const [isSaving, setIsSaving] = useState(false);

  async function handleImagePreview(e: React.ChangeEvent<HTMLInputElement>) {
    const file = e.target.files?.[0];
    e.target.value = '';
    if (!file) return;
    try {
      const res = await fileToResizedJpegBase64(file, 960, 0.85);
      setBillImageUrl(res.dataUrl);
      setAttachedFileName(file.name);
    } catch (err) {
      showToast({
        type: 'error',
        title: 'Image preview failed',
        message: err instanceof Error ? err.message : 'Unable to preview image.',
      });
    }
  }

  async function handleParseBill(e: React.FormEvent) {
    e.preventDefault();
    if (!ocrText.trim()) {
      showToast({
        type: 'warning',
        title: 'Invoice text required',
        message: 'Paste workshop receipt text or load a sample invoice first.',
      });
      return;
    }
    setIsParsing(true);
    const currentOdo = activeBike?.odometerKm ?? 0;
    try {
      const res = await mechanicService.parseBill({
        ocrText: ocrText.trim(),
        currentOdometer: currentOdo,
      });
      setParsed(res);
      setIsUpcomingOverride(res.isUpcomingService);
    } catch {
      const localRes = parseReceiptTextLocally(ocrText.trim(), currentOdo);
      setParsed(localRes);
      setIsUpcomingOverride(localRes.isUpcomingService);
      showToast({
        type: 'info',
        title: 'Parsed locally',
        message: 'PHP parser unreachable; extracted items using MotoBuddy browser rules.',
      });
    } finally {
      setIsParsing(false);
    }
  }

  async function handleSaveParsedBill() {
    if (!parsed) return;
    setIsSaving(true);
    try {
      await addMaintenanceRecord({
        title: parsed.title,
        category: parsed.category,
        date: parsed.date || new Date().toISOString().slice(0, 10),
        odometerKm: Math.max(0, parsed.odometerKm),
        notes: parsed.notes,
        isCompleted: !isUpcomingOverride,
      });
      showToast({
        type: 'success',
        title: 'Service record saved',
        message: 'Component lifespans updated cleanly.',
      });
      setParsed(null);
      onClose();
    } catch (err) {
      showToast({
        type: 'error',
        title: 'Save failed',
        message: err instanceof Error ? err.message : 'Unable to save parsed service bill.',
      });
    } finally {
      setIsSaving(false);
    }
  }

  return (
    <Modal
      isOpen={isOpen}
      onClose={onClose}
      title="AI Service Bill Parser"
      subtitle="Extracts line items, costs, odometer, and completed vs upcoming status via /mechanic/parse_bill.php"
      size="lg"
    >
      <div className="space-y-4">
        <div className="rounded-xl border border-subtle bg-graphite p-3 text-xs text-ink-secondary">
          Note: Android uses on-device Google ML Kit Vision OCR to read photos offline. In the browser, attach an invoice photo for reference and paste or review your workshop text below for structured parsing.
        </div>

        <div className="flex flex-wrap items-center justify-between gap-2">
          <label className="inline-flex items-center gap-2 rounded-xl border border-divider bg-graphite hover:border-brand/50 px-3.5 h-9 text-xs font-semibold text-ink-primary cursor-pointer transition-colors">
            <Upload className="w-3.5 h-3.5 text-brand" />
            <span>{billImageUrl ? 'Replace Receipt Photo' : 'Attach Bill Photo (Preview)'}</span>
            <input type="file" accept="image/*" className="sr-only" onChange={(e) => void handleImagePreview(e)} />
          </label>
          <Button
            type="button"
            variant="ghost"
            size="sm"
            leftIcon={<FileText className="w-3.5 h-3.5" />}
            onClick={() => setOcrText(SAMPLE_INVOICE)}
          >
            Load Sample Invoice Text
          </Button>
        </div>

        {billImageUrl && (
          <div className="space-y-1 text-center">
            <img
              src={billImageUrl}
              alt="Bill preview"
              className="max-h-40 rounded-xl border border-divider object-contain mx-auto"
            />
            {attachedFileName && (
              <p className="text-[11px] text-ink-muted">Attached preview: {attachedFileName}</p>
            )}
          </div>
        )}

        <form onSubmit={(e) => void handleParseBill(e)} className="space-y-3">
          <Textarea
            label="Workshop Invoice / Service Text"
            rows={5}
            placeholder="Paste invoice items (e.g. Motul 15W50 Engine Oil, Brake Pads, Odometer 14500 km, Grand Total Rs 2400)..."
            value={ocrText}
            onChange={(e) => setOcrText(e.target.value)}
            required
          />
          <Button
            type="submit"
            variant="primary"
            isLoading={isParsing}
            leftIcon={<Sparkles className="w-4 h-4" />}
            fullWidth
          >
            Parse Workshop Bill
          </Button>
        </form>

        {parsed && (
          <Card accent="cyan" className="space-y-3">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div className="flex items-center gap-2">
                <CheckCircle2 className="w-5 h-5 text-cyan" />
                <h4 className="text-sm font-extrabold text-ink-primary">{parsed.title}</h4>
              </div>
              <Badge tone={isUpcomingOverride ? 'warning' : 'success'}>
                {isUpcomingOverride ? 'Upcoming Due' : 'Completed Bill'}
              </Badge>
            </div>

            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 text-xs">
              <Input
                label="Extracted Title"
                value={parsed.title}
                onChange={(e) => setParsed({ ...parsed, title: e.target.value })}
              />
              <Input
                label="Odometer (km)"
                type="number"
                value={String(parsed.odometerKm)}
                onChange={(e) =>
                  setParsed({ ...parsed, odometerKm: Number(e.target.value) || 0 })
                }
              />
            </div>

            <div className="flex flex-wrap items-center gap-1.5">
              {parsed.matchedCategories.map((cat) => (
                <Badge key={cat} tone="neutral">
                  {cat}
                </Badge>
              ))}
              {parsed.totalCost && <Badge tone="orange">{parsed.totalCost}</Badge>}
            </div>

            <p className="text-xs text-ink-secondary">{parsed.notes}</p>
            {parsed.hasExtractableSignals === false && (
              <p className="text-xs font-semibold text-status-warning">
                No workshop service items, cost, or odometer value could be recognized in that text. Review or add real bill details before saving.
              </p>
            )}

            <div className="flex flex-wrap items-center justify-between gap-2 pt-2 border-t border-subtle">
              <Button
                type="button"
                variant="secondary"
                size="sm"
                onClick={() => setIsUpcomingOverride((v) => !v)}
              >
                Switch to {isUpcomingOverride ? 'Completed Bill' : 'Upcoming Reminder'}
              </Button>
              <Button
                type="button"
                variant="primary"
                size="sm"
                isLoading={isSaving}
                disabled={parsed.hasExtractableSignals === false && parsed.title === 'Workshop Periodic Service'}
                onClick={() => void handleSaveParsedBill()}
              >
                Save to Service Logbook
              </Button>
            </div>
          </Card>
        )}
      </div>
    </Modal>
  );
}
