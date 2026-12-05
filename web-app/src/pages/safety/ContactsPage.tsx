import { useState } from 'react';
import { PhoneCall, Plus, Trash2, Users } from 'lucide-react';
import {
  Button,
  Card,
  EmptyState,
  Input,
  Modal,
  PageHeader,
} from '../../components';
import { useRiderData, useToast } from '../../store';
import type { EmergencyContact } from '../../types';

export function ContactsPage() {
  const { contacts, saveRiderMetadata } = useRiderData();
  const { showToast } = useToast();

  const [addModalOpen, setAddModalOpen] = useState(false);
  const [name, setName] = useState('');
  const [relationship, setRelationship] = useState('Family');
  const [phone, setPhone] = useState('');
  const [isSaving, setIsSaving] = useState(false);
  const [pendingDelete, setPendingDelete] = useState<EmergencyContact | null>(null);

  async function handleSaveContact(e: React.FormEvent) {
    e.preventDefault();
    if (!name.trim() || !phone.trim()) {
      showToast({
        type: 'warning',
        title: 'Missing fields',
        message: 'Enter contact name and phone number.',
      });
      return;
    }
    setIsSaving(true);
    try {
      const next: EmergencyContact = {
        id: `ice_${Date.now()}`,
        name: name.trim(),
        relationship: relationship.trim() || 'Emergency Contact',
        phone: phone.trim(),
      };
      await saveRiderMetadata({ emergencyContacts: [next, ...contacts] });
      setName('');
      setPhone('');
      setAddModalOpen(false);
      showToast({ type: 'success', title: 'ICE contact added', message: `${next.name} synced.` });
    } catch (err) {
      showToast({
        type: 'error',
        title: 'Save failed',
        message: err instanceof Error ? err.message : 'Unable to save emergency contact.',
      });
    } finally {
      setIsSaving(false);
    }
  }

  async function handleConfirmDelete() {
    if (!pendingDelete) return;
    setIsSaving(true);
    try {
      await saveRiderMetadata({
        emergencyContacts: contacts.filter((c) => c.id !== pendingDelete.id),
      });
      showToast({ type: 'info', title: 'Contact removed', message: pendingDelete.name });
      setPendingDelete(null);
    } catch (err) {
      showToast({
        type: 'error',
        title: 'Delete failed',
        message: err instanceof Error ? err.message : 'Unable to delete contact.',
      });
    } finally {
      setIsSaving(false);
    }
  }

  return (
    <div className="space-y-6">
      <PageHeader
        kicker="ICE Safety Network"
        title="Emergency Contacts"
        description="Trusted contacts displayed on your Safety & SOS Console across both Android and Web."
        actions={
          <Button
            variant="primary"
            size="sm"
            leftIcon={<Plus className="w-3.5 h-3.5" />}
            onClick={() => setAddModalOpen(true)}
          >
            Add ICE Contact
          </Button>
        }
      />

      {contacts.length === 0 ? (
        <EmptyState
          icon={<Users className="w-5 h-5" />}
          title="No emergency contacts saved"
          description="Add family members or riding group leads so their phone number is immediately ready during emergencies."
          action={
            <Button variant="primary" size="sm" onClick={() => setAddModalOpen(true)}>
              Add First Contact
            </Button>
          }
        />
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-3 gap-4">
          {contacts.map((contact) => (
            <Card key={contact.id} className="flex flex-col justify-between gap-4">
              <div>
                <p className="text-xs font-bold uppercase tracking-wider text-cyan">
                  {contact.relationship}
                </p>
                <h3 className="text-base font-extrabold text-ink-primary mt-1">{contact.name}</h3>
                <p className="text-sm font-mono text-ink-secondary mt-1">{contact.phone}</p>
              </div>
              <div className="flex items-center justify-between pt-3 border-t border-subtle">
                <a href={`tel:${encodeURIComponent(contact.phone)}`}>
                  <Button variant="danger" size="sm" leftIcon={<PhoneCall className="w-3.5 h-3.5" />}>
                    Call Now
                  </Button>
                </a>
                <button
                  type="button"
                  onClick={() => setPendingDelete(contact)}
                  aria-label={`Delete ${contact.name}`}
                  className="rounded-lg p-1.5 text-ink-muted hover:text-status-danger hover:bg-surface-danger transition-colors cursor-pointer"
                >
                  <Trash2 className="w-4 h-4" />
                </button>
              </div>
            </Card>
          ))}
        </div>
      )}

      <Modal
        isOpen={addModalOpen}
        onClose={() => setAddModalOpen(false)}
        title="Add Emergency Contact"
        subtitle="Syncs via /user/rider_data.php"
        footer={
          <div className="flex items-center justify-end gap-2">
            <Button variant="ghost" onClick={() => setAddModalOpen(false)}>
              Cancel
            </Button>
            <Button variant="primary" type="submit" form="add-contact-form" isLoading={isSaving}>
              Save Contact
            </Button>
          </div>
        }
      >
        <form id="add-contact-form" onSubmit={handleSaveContact} className="space-y-4">
          <Input
            label="Full Name"
            placeholder="e.g. Rohan Sharma"
            value={name}
            onChange={(e) => setName(e.target.value)}
            required
          />
          <Input
            label="Relationship"
            placeholder="Family, Partner, Ride Captain"
            value={relationship}
            onChange={(e) => setRelationship(e.target.value)}
          />
          <Input
            label="Phone Number"
            type="tel"
            placeholder="+91 98765 43210"
            value={phone}
            onChange={(e) => setPhone(e.target.value)}
            required
          />
        </form>
      </Modal>

      <Modal
        isOpen={Boolean(pendingDelete)}
        onClose={() => setPendingDelete(null)}
        title="Remove emergency contact?"
        size="sm"
        footer={
          <div className="flex items-center justify-end gap-2">
            <Button variant="ghost" onClick={() => setPendingDelete(null)}>
              Cancel
            </Button>
            <Button variant="danger" isLoading={isSaving} onClick={() => void handleConfirmDelete()}>
              Remove
            </Button>
          </div>
        }
      >
        <p className="text-sm text-ink-secondary">
          Remove <span className="font-semibold text-ink-primary">{pendingDelete?.name}</span> from
          your ICE contacts?
        </p>
      </Modal>
    </div>
  );
}
