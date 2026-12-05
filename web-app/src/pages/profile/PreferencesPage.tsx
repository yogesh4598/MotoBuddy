import { useState } from 'react';
import { RotateCcw, Save, Server } from 'lucide-react';
import { Button, Card, Input, PageHeader, SectionHeader } from '../../components';
import { useRiderData, useToast } from '../../store';
import type { RiderPreferences } from '../../types';
import { getActiveApiBaseUrl } from '../../utilities/media';
import { sessionStorageUtil } from '../../utilities/storage';

interface ToggleRowProps {
  title: string;
  description: string;
  checked: boolean;
  onChange: (next: boolean) => void;
  disabled?: boolean;
}

function ToggleRow({ title, description, checked, onChange, disabled }: ToggleRowProps) {
  return (
    <div className="flex items-center justify-between gap-4 rounded-xl border border-subtle bg-graphite p-4">
      <div>
        <p className="text-sm font-bold text-ink-primary">{title}</p>
        <p className="text-xs text-ink-muted mt-0.5">{description}</p>
      </div>
      <button
        type="button"
        role="switch"
        aria-checked={checked}
        disabled={disabled}
        onClick={() => onChange(!checked)}
        className={[
          'relative inline-flex h-6 w-11 shrink-0 rounded-full border-2 border-transparent transition-colors cursor-pointer disabled:opacity-50',
          checked ? 'bg-brand' : 'bg-elevated',
        ].join(' ')}
      >
        <span
          className={[
            'pointer-events-none inline-block h-5 w-5 transform rounded-full bg-midnight shadow transition-transform',
            checked ? 'translate-x-5' : 'translate-x-0',
          ].join(' ')}
        />
      </button>
    </div>
  );
}

export function PreferencesPage() {
  const { preferences, saveRiderMetadata, reloadAll } = useRiderData();
  const { showToast } = useToast();

  const [isSavingPrefs, setIsSavingPrefs] = useState(false);
  const [hostInput, setHostInput] = useState(() => sessionStorageUtil.getCustomApiBaseUrl() ?? '');

  async function updatePref<K extends keyof RiderPreferences>(key: K, val: RiderPreferences[K]) {
    setIsSavingPrefs(true);
    try {
      await saveRiderMetadata({
        preferences: { ...preferences, [key]: val },
      });
      showToast({ type: 'success', title: 'Preferences saved', message: 'Synced with MySQL.' });
    } catch (err) {
      showToast({
        type: 'error',
        title: 'Save failed',
        message: err instanceof Error ? err.message : 'Unable to save preferences.',
      });
    } finally {
      setIsSavingPrefs(false);
    }
  }

  function handleSaveServerOverride(e: React.FormEvent) {
    e.preventDefault();
    const trimmed = hostInput.trim();
    sessionStorageUtil.setCustomApiBaseUrl(trimmed || null);
    showToast({
      type: 'info',
      title: 'API Base URL Updated',
      message: `Active endpoint: ${getActiveApiBaseUrl()}`,
    });
    void reloadAll();
  }

  function handleResetServerOverride() {
    sessionStorageUtil.setCustomApiBaseUrl(null);
    setHostInput('');
    showToast({
      type: 'info',
      title: 'Reset to default API host',
      message: `Active endpoint: ${getActiveApiBaseUrl()}`,
    });
    void reloadAll();
  }

  return (
    <div className="space-y-6">
      <PageHeader
        kicker="Configuration & Units"
        title="App Preferences"
        description="Configure unit systems, Corner Coach voice coaching, alert toggles, and optional custom PHP backend server host."
      />

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        <Card className="lg:col-span-7 space-y-3">
          <SectionHeader title="Telemetry & Alert Settings" subtitle="Synced across Android & Web via rider_data.php" />

          <ToggleRow
            title="Metric Units (Kilometers / km/h)"
            description="Toggle off to display distances in miles and speeds in mph."
            checked={preferences.useKm}
            onChange={(val) => void updatePref('useKm', val)}
            disabled={isSavingPrefs}
          />
          <ToggleRow
            title="Corner Coach Voice Alerts"
            description="Spoken Web Speech warnings ahead of tight curves & hairpins during Live GPS Rides."
            checked={preferences.cornerCoachAlerts ?? true}
            onChange={(val) => void updatePref('cornerCoachAlerts', val)}
            disabled={isSavingPrefs}
          />
          <ToggleRow
            title="Maintenance Due Alerts"
            description="Surface due oil/chain/tyre alerts in Notifications & Dashboard."
            checked={preferences.maintenanceAlerts}
            onChange={(val) => void updatePref('maintenanceAlerts', val)}
            disabled={isSavingPrefs}
          />
          <ToggleRow
            title="Weather & Wet Tarmac Caution Alerts"
            description="Highlight rain, low visibility, and high crosswind conditions before rides."
            checked={preferences.weatherAlerts}
            onChange={(val) => void updatePref('weatherAlerts', val)}
            disabled={isSavingPrefs}
          />
          <ToggleRow
            title="Prefer Route Caching Preference"
            description="Matches Android offlineMapCache preference key inside rider_metadata."
            checked={preferences.offlineMapCache}
            onChange={(val) => void updatePref('offlineMapCache', val)}
            disabled={isSavingPrefs}
          />
        </Card>

        <Card className="lg:col-span-5 space-y-4">
          <SectionHeader
            title="Backend API Host Override"
            subtitle={`Current base: ${getActiveApiBaseUrl()}`}
            action={<Server className="w-4 h-4 text-cyan" />}
          />
          <form onSubmit={handleSaveServerOverride} className="space-y-4">
            <Input
              label="Custom PHP API Base URL (optional)"
              placeholder="/motobuddy_api or http://192.168.1.10/motobuddy_api"
              value={hostInput}
              onChange={(e) => setHostInput(e.target.value)}
              helperText="Leave blank to use Vite dev proxy / VITE_API_BASE_URL. Useful for LAN testing."
            />
            <div className="flex flex-wrap items-center gap-2">
              <Button type="submit" variant="primary" size="sm" leftIcon={<Save className="w-3.5 h-3.5" />}>
                Apply Server URL
              </Button>
              <Button
                type="button"
                variant="secondary"
                size="sm"
                leftIcon={<RotateCcw className="w-3.5 h-3.5" />}
                onClick={handleResetServerOverride}
              >
                Reset Default
              </Button>
            </div>
          </form>
        </Card>
      </div>
    </div>
  );
}
