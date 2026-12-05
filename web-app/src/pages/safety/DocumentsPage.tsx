import { useState } from 'react';
import { Eye, FileText, Plus, Trash2, Upload } from 'lucide-react';
import {
  Badge,
  Button,
  Card,
  EmptyState,
  Input,
  Modal,
  PageHeader,
} from '../../components';
import { useRiderData, useToast } from '../../store';
import type { DocExpiryStatus, VehicleDocument } from '../../types';
import { fileToResizedJpegBase64, resolveMediaUrl } from '../../utilities/media';
import { computeDocumentExpiry } from '../../utilities/smartGarage';

const DOC_TYPES = [
  'Registration Certificate (RC)',
  'Insurance Policy',
  'Pollution Certificate (PUC)',
  'Driving License',
  'Warranty / Road Tax',
];

function badgeToneForStatus(status: DocExpiryStatus) {
  if (status === 'EXPIRED') return 'danger' as const;
  if (status === 'EXPIRING_SOON') return 'warning' as const;
  if (status === 'VALID') return 'success' as const;
  return 'neutral' as const;
}

export function DocumentsPage() {
  const { documents, saveRiderMetadata } = useRiderData();
  const { showToast } = useToast();

  const [addModalOpen, setAddModalOpen] = useState(false);
  const [docType, setDocType] = useState(DOC_TYPES[0]);
  const [docNumber, setDocNumber] = useState('');
  const [expiryDate, setExpiryDate] = useState('');
  const [notes, setNotes] = useState('');
  const [photoDataUrl, setPhotoDataUrl] = useState('');
  const [isSaving, setIsSaving] = useState(false);

  const [previewDoc, setPreviewDoc] = useState<VehicleDocument | null>(null);
  const [pendingDelete, setPendingDelete] = useState<VehicleDocument | null>(null);

  async function handleFileSelect(e: React.ChangeEvent<HTMLInputElement>) {
    const file = e.target.files?.[0];
    if (!file) return;
    try {
      const resized = await fileToResizedJpegBase64(file, 720, 0.78);
      setPhotoDataUrl(resized.dataUrl);
      showToast({ type: 'success', title: 'Document photo ready', message: file.name });
    } catch (err) {
      showToast({
        type: 'error',
        title: 'Photo error',
        message: err instanceof Error ? err.message : 'Unable to process selected image.',
      });
    }
  }

  async function handleSaveDocument(e: React.FormEvent) {
    e.preventDefault();
    if (!docNumber.trim()) {
      showToast({ type: 'warning', title: 'Number required', message: 'Enter document number or ID.' });
      return;
    }
    setIsSaving(true);
    try {
      const created: VehicleDocument = {
        id: `doc_${Date.now()}`,
        docType,
        docNumber: docNumber.trim(),
        expiryDate: expiryDate.trim(),
        photoUri: photoDataUrl,
        notes: notes.trim(),
      };
      await saveRiderMetadata({ vehicleDocuments: [created, ...documents] });
      setDocNumber('');
      setExpiryDate('');
      setNotes('');
      setPhotoDataUrl('');
      setAddModalOpen(false);
      showToast({ type: 'success', title: 'Document saved', message: `${docType} synced to MySQL.` });
    } catch (err) {
      showToast({
        type: 'error',
        title: 'Save failed',
        message: err instanceof Error ? err.message : 'Unable to save document.',
      });
    } finally {
      setIsSaving(false);
    }
  }

  async function handleConfirmDelete() {
    if (!pendingDelete) return;
    setIsSaving(true);
    try {
      const next = documents.filter((d) => d.id !== pendingDelete.id);
      await saveRiderMetadata({ vehicleDocuments: next });
      showToast({ type: 'info', title: 'Document removed', message: pendingDelete.docType });
      setPendingDelete(null);
    } catch (err) {
      showToast({
        type: 'error',
        title: 'Delete failed',
        message: err instanceof Error ? err.message : 'Could not delete document.',
      });
    } finally {
      setIsSaving(false);
    }
  }

  return (
    <div className="space-y-6">
      <PageHeader
        kicker="Digital Glovebox"
        title="Bike Documents Vault"
        description="Store Registration Certificate, Insurance Policy, PUC, and Driving License expiry alerts and digital copies synchronized across devices."
        actions={
          <Button
            variant="primary"
            size="sm"
            leftIcon={<Plus className="w-3.5 h-3.5" />}
            onClick={() => setAddModalOpen(true)}
          >
            Add Document
          </Button>
        }
      />

      {documents.length === 0 ? (
        <EmptyState
          icon={<FileText className="w-5 h-5" />}
          title="No vehicle documents stored yet"
          description="Add your RC, Insurance, PUC, or Driving License so MotoBuddy alerts you 30 days before expiry."
          action={
            <Button variant="primary" size="sm" onClick={() => setAddModalOpen(true)}>
              Add First Document
            </Button>
          }
        />
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-3 gap-4">
          {documents.map((doc) => {
            const expiry = computeDocumentExpiry(doc.expiryDate);
            const resolvedImg = resolveMediaUrl(doc.photoUri);
            const isAndroidLocalUri =
              Boolean(doc.photoUri) &&
              (doc.photoUri.startsWith('content://') || doc.photoUri.startsWith('file://'));

            return (
              <Card
                key={doc.id}
                accent={
                  expiry.status === 'EXPIRED'
                    ? 'danger'
                    : expiry.status === 'EXPIRING_SOON'
                      ? 'warning'
                      : 'none'
                }
                className="flex flex-col justify-between gap-4"
              >
                <div className="space-y-2.5">
                  <div className="flex items-start justify-between gap-2">
                    <div>
                      <p className="text-sm font-extrabold text-ink-primary">{doc.docType}</p>
                      <p className="text-xs font-mono text-cyan mt-0.5">{doc.docNumber}</p>
                    </div>
                    <Badge tone={badgeToneForStatus(expiry.status)}>
                      {expiry.status === 'VALID' && expiry.daysLeft !== null
                        ? `${expiry.daysLeft}d left`
                        : expiry.status === 'EXPIRING_SOON'
                          ? `Soon (${expiry.daysLeft}d)`
                          : expiry.status === 'EXPIRED'
                            ? 'Expired'
                            : 'No Expiry'}
                    </Badge>
                  </div>

                  {doc.expiryDate && (
                    <p className="text-xs text-ink-secondary">Expires: {doc.expiryDate}</p>
                  )}
                  {doc.notes && <p className="text-xs text-ink-muted">{doc.notes}</p>}

                  {resolvedImg && (
                    <button
                      type="button"
                      onClick={() => setPreviewDoc(doc)}
                      className="w-full rounded-xl overflow-hidden border border-divider bg-carbon cursor-pointer group relative"
                    >
                      <img
                        src={resolvedImg}
                        alt={doc.docType}
                        className="w-full h-32 object-cover group-hover:opacity-85 transition-opacity"
                      />
                    </button>
                  )}
                  {isAndroidLocalUri && !resolvedImg && (
                    <p className="text-[11px] text-ink-muted rounded-lg border border-subtle bg-graphite px-2.5 py-1.5">
                      Scan stored locally on Android device storage.
                    </p>
                  )}
                </div>

                <div className="flex items-center justify-between pt-3 border-t border-subtle">
                  {resolvedImg ? (
                    <Button
                      variant="ghost"
                      size="sm"
                      leftIcon={<Eye className="w-3.5 h-3.5" />}
                      onClick={() => setPreviewDoc(doc)}
                    >
                      View Scan
                    </Button>
                  ) : (
                    <span className="text-[11px] text-ink-muted">No scan attached</span>
                  )}
                  <button
                    type="button"
                    onClick={() => setPendingDelete(doc)}
                    aria-label={`Delete ${doc.docType}`}
                    className="rounded-lg p-1.5 text-ink-muted hover:text-status-danger hover:bg-surface-danger transition-colors cursor-pointer"
                  >
                    <Trash2 className="w-4 h-4" />
                  </button>
                </div>
              </Card>
            );
          })}
        </div>
      )}

      {/* Add Document Modal */}
      <Modal
        isOpen={addModalOpen}
        onClose={() => setAddModalOpen(false)}
        title="Add Vehicle Document"
        subtitle="Syncs via /user/rider_data.php"
        footer={
          <div className="flex items-center justify-end gap-2">
            <Button variant="ghost" onClick={() => setAddModalOpen(false)}>
              Cancel
            </Button>
            <Button variant="primary" type="submit" form="add-doc-form" isLoading={isSaving}>
              Save Document
            </Button>
          </div>
        }
      >
        <form id="add-doc-form" onSubmit={handleSaveDocument} className="space-y-4">
          <div>
            <label className="block text-xs font-semibold uppercase tracking-wider text-ink-secondary mb-1.5">
              Document Type
            </label>
            <select
              value={docType}
              onChange={(e) => setDocType(e.target.value)}
              className="w-full h-11 rounded-xl border border-divider bg-graphite px-3.5 text-sm text-ink-primary focus:outline-none focus:border-brand"
            >
              {DOC_TYPES.map((type) => (
                <option key={type} value={type}>
                  {type}
                </option>
              ))}
            </select>
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <Input
              label="Document Number / Policy ID"
              placeholder="e.g. KA01AB1234"
              value={docNumber}
              onChange={(e) => setDocNumber(e.target.value)}
              required
            />
            <Input
              label="Expiry Date (optional)"
              type="date"
              value={expiryDate}
              onChange={(e) => setExpiryDate(e.target.value)}
            />
          </div>
          <Input
            label="Notes (optional)"
            placeholder="Insurer helpline or RTO details"
            value={notes}
            onChange={(e) => setNotes(e.target.value)}
          />
          <div>
            <label className="block text-xs font-semibold uppercase tracking-wider text-ink-secondary mb-1.5">
              Attach Photo / Scan (optional)
            </label>
            <label className="flex items-center justify-center gap-2 rounded-xl border border-dashed border-divider bg-graphite hover:border-brand/60 px-4 py-3 text-xs text-ink-secondary cursor-pointer transition-colors">
              <Upload className="w-4 h-4 text-brand" />
              <span>{photoDataUrl ? 'Photo attached (click to replace)' : 'Choose JPEG / PNG image'}</span>
              <input type="file" accept="image/*" className="sr-only" onChange={handleFileSelect} />
            </label>
          </div>
        </form>
      </Modal>

      {/* Preview Modal */}
      <Modal
        isOpen={Boolean(previewDoc)}
        onClose={() => setPreviewDoc(null)}
        title={previewDoc?.docType || 'Document Preview'}
        subtitle={previewDoc?.docNumber}
        size="lg"
      >
        {previewDoc && resolveMediaUrl(previewDoc.photoUri) && (
          <img
            src={resolveMediaUrl(previewDoc.photoUri) ?? undefined}
            alt={previewDoc.docType}
            className="w-full max-h-[65vh] object-contain rounded-xl bg-carbon"
          />
        )}
      </Modal>

      {/* Delete Confirm Modal */}
      <Modal
        isOpen={Boolean(pendingDelete)}
        onClose={() => setPendingDelete(null)}
        title="Remove document?"
        size="sm"
        footer={
          <div className="flex items-center justify-end gap-2">
            <Button variant="ghost" onClick={() => setPendingDelete(null)}>
              Cancel
            </Button>
            <Button variant="danger" isLoading={isSaving} onClick={() => void handleConfirmDelete()}>
              Delete
            </Button>
          </div>
        }
      >
        <p className="text-sm text-ink-secondary">
          Remove <span className="font-semibold text-ink-primary">{pendingDelete?.docType}</span>{' '}
          ({pendingDelete?.docNumber}) from your vault?
        </p>
      </Modal>
    </div>
  );
}
