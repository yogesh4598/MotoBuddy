import { useState } from 'react';
import { Award, Bike, FileCheck2, Info, Settings, ShieldAlert, User } from 'lucide-react';
import { Link } from 'react-router-dom';
import {
  Badge,
  Button,
  Card,
  Input,
  Modal,
  PageHeader,
  SectionHeader,
  StatTile,
} from '../../components';
import { ROUTE_PATHS } from '../../routes/paths';
import { userService } from '../../services';
import { useAuth, useRiderData, useToast } from '../../store';
import { displayBikeTitle, formatOdometerUnit } from '../../utilities/smartGarage';

export function ProfilePage() {
  const { user, updateLocalUser } = useAuth();
  const { activeBike, maintenance, trips, fuelEntries, documents, contacts, preferences } =
    useRiderData();
  const { showToast } = useToast();

  const [editModalOpen, setEditModalOpen] = useState(false);
  const [nameInput, setNameInput] = useState(user?.name || '');
  const [isSaving, setIsSaving] = useState(false);

  async function handleSaveName(e: React.FormEvent) {
    e.preventDefault();
    if (!nameInput.trim()) {
      showToast({ type: 'warning', title: 'Name required', message: 'Enter your display name.' });
      return;
    }
    setIsSaving(true);
    try {
      const updated = await userService.updateProfile({ name: nameInput.trim() });
      updateLocalUser(
        updated ?? {
          id: user?.id ?? '1',
          name: nameInput.trim(),
          email: user?.email ?? '',
        }
      );
      setEditModalOpen(false);
      showToast({ type: 'success', title: 'Profile updated', message: nameInput.trim() });
    } catch (err) {
      showToast({
        type: 'error',
        title: 'Update failed',
        message: err instanceof Error ? err.message : 'Unable to save profile name.',
      });
    } finally {
      setIsSaving(false);
    }
  }

  return (
    <div className="space-y-6">
      <PageHeader
        kicker="Rider Identity & Account"
        title={user?.name || 'Rider Account'}
        description={user?.email || 'Authenticated MotoBuddy Rider Session'}
        actions={
          <Button
            variant="primary"
            size="sm"
            leftIcon={<User className="w-3.5 h-3.5" />}
            onClick={() => {
              setNameInput(user?.name || '');
              setEditModalOpen(true);
            }}
          >
            Edit Profile
          </Button>
        }
      />

      <div className="grid grid-cols-2 lg:grid-cols-4 gap-4">
        <StatTile
          label="Active Bike"
          value={activeBike ? `${activeBike.make} ${activeBike.model}` : 'Not Set'}
          helper={activeBike ? formatOdometerUnit(activeBike.odometerKm, preferences) : undefined}
          tone="orange"
          icon={<Bike className="w-4 h-4" />}
        />
        <StatTile label="Service Logs" value={String(maintenance.length)} tone="success" />
        <StatTile label="Saved Trips" value={String(trips.length)} tone="cyan" />
        <StatTile label="Fuel Refills" value={String(fuelEntries.length)} tone="neutral" />
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        <Card className="lg:col-span-6 space-y-4">
          <SectionHeader title="Account Synchronization" />
          <div className="rounded-xl border border-subtle bg-graphite p-4 space-y-2 text-xs">
            <div className="flex items-center justify-between">
              <span className="text-ink-muted">Rider ID</span>
              <span className="font-mono text-ink-primary">{user?.id || '--'}</span>
            </div>
            <div className="flex items-center justify-between">
              <span className="text-ink-muted">Email</span>
              <span className="font-semibold text-ink-primary">{user?.email || '--'}</span>
            </div>
            <div className="flex items-center justify-between">
              <span className="text-ink-muted">Garage Machine</span>
              <Badge tone={activeBike ? 'success' : 'warning'}>{displayBikeTitle(activeBike)}</Badge>
            </div>
            <div className="flex items-center justify-between">
              <span className="text-ink-muted">Distance Preference</span>
              <span className="font-semibold text-cyan">
                {preferences.useKm ? 'Metric (km / km/h)' : 'Imperial (mi / mph)'}
              </span>
            </div>
          </div>
        </Card>

        <Card className="lg:col-span-6">
          <SectionHeader title="Profile & App Shortcuts" />
          <div className="mt-4 grid grid-cols-1 sm:grid-cols-2 gap-3">
            <Link
              to={ROUTE_PATHS.achievements}
              className="rounded-xl border border-divider bg-graphite hover:border-brand/50 p-3.5 transition-colors flex items-center gap-3"
            >
              <Award className="w-5 h-5 text-brand shrink-0" />
              <div>
                <p className="text-sm font-bold text-ink-primary">Achievements</p>
                <p className="text-xs text-ink-muted">6 rider milestone badges</p>
              </div>
            </Link>
            <Link
              to={ROUTE_PATHS.preferences}
              className="rounded-xl border border-divider bg-graphite hover:border-brand/50 p-3.5 transition-colors flex items-center gap-3"
            >
              <Settings className="w-5 h-5 text-cyan shrink-0" />
              <div>
                <p className="text-sm font-bold text-ink-primary">App Preferences</p>
                <p className="text-xs text-ink-muted">Units, alerts &amp; server host</p>
              </div>
            </Link>
            <Link
              to={ROUTE_PATHS.documents}
              className="rounded-xl border border-divider bg-graphite hover:border-brand/50 p-3.5 transition-colors flex items-center gap-3"
            >
              <FileCheck2 className="w-5 h-5 text-status-success shrink-0" />
              <div>
                <p className="text-sm font-bold text-ink-primary">Documents Vault</p>
                <p className="text-xs text-ink-muted">{documents.length} stored document(s)</p>
              </div>
            </Link>
            <Link
              to={ROUTE_PATHS.contacts}
              className="rounded-xl border border-divider bg-graphite hover:border-brand/50 p-3.5 transition-colors flex items-center gap-3"
            >
              <ShieldAlert className="w-5 h-5 text-status-danger shrink-0" />
              <div>
                <p className="text-sm font-bold text-ink-primary">ICE Contacts</p>
                <p className="text-xs text-ink-muted">{contacts.length} emergency contact(s)</p>
              </div>
            </Link>
            <Link
              to={ROUTE_PATHS.about}
              className="sm:col-span-2 rounded-xl border border-divider bg-graphite hover:border-brand/50 p-3.5 transition-colors flex items-center gap-3"
            >
              <Info className="w-5 h-5 text-ink-secondary shrink-0" />
              <div>
                <p className="text-sm font-bold text-ink-primary">About MotoBuddy Web &amp; Parity Guide</p>
                <p className="text-xs text-ink-muted">API stack, OpenStreetMap attribution &amp; browser sensors</p>
              </div>
            </Link>
          </div>
        </Card>
      </div>

      <Modal
        isOpen={editModalOpen}
        onClose={() => setEditModalOpen(false)}
        title="Edit Rider Profile"
        subtitle="Syncs via /user/profile.php"
        size="sm"
        footer={
          <div className="flex items-center justify-end gap-2">
            <Button variant="ghost" onClick={() => setEditModalOpen(false)}>
              Cancel
            </Button>
            <Button variant="primary" type="submit" form="edit-profile-form" isLoading={isSaving}>
              Save Changes
            </Button>
          </div>
        }
      >
        <form id="edit-profile-form" onSubmit={handleSaveName} className="space-y-4">
          <Input
            label="Full Display Name"
            value={nameInput}
            onChange={(e) => setNameInput(e.target.value)}
            required
          />
          <Input label="Account Email" value={user?.email || ''} disabled />
        </form>
      </Modal>
    </div>
  );
}
