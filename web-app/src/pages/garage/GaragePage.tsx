import { useMemo, useState } from 'react';
import {
  BatteryCharging,
  Bike,
  BookOpen,
  Check,
  Copy,
  Droplets,
  Gauge,
  Pencil,
  Plus,
  Search,
  Sparkles,
  Trash2,
  Wrench,
} from 'lucide-react';
import { Link } from 'react-router-dom';
import {
  Badge,
  Button,
  Card,
  DataTable,
  Input,
  Modal,
  PageHeader,
  SectionHeader,
  StatTile,
} from '../../components';
import type { DataColumn } from '../../components';
import { useDebounce } from '../../hooks';
import { ROUTE_PATHS } from '../../routes/paths';
import { useRiderData, useToast } from '../../store';
import type { Motorcycle } from '../../types';
import {
  BIKE_SPECS_CATALOG,
  type BikeMaintenanceSpec,
  type TorqueSpecItem,
  findBikeEconomy,
  findBikeSpec,
} from '../../utilities/bikeSpecsCatalog';
import {
  displayBikeTitle,
  forecastComponentHealth,
  formatDistanceUnit,
  formatOdometerUnit,
} from '../../utilities/smartGarage';

export function GaragePage() {
  const {
    motorcycles,
    activeBike,
    maintenance,
    preferences,
    selectActiveBike,
    saveActiveBike,
    deleteBike,
    isLoading,
  } = useRiderData();
  const { showToast } = useToast();

  const [editModalOpen, setEditModalOpen] = useState(false);
  const [bikeModalMode, setBikeModalMode] = useState<'edit' | 'add'>('edit');
  const [deleteTargetBike, setDeleteTargetBike] = useState<Motorcycle | null>(null);
  const [isDeletingBike, setIsDeletingBike] = useState(false);
  const [copiedTorque, setCopiedTorque] = useState(false);
  const [catalogModalOpen, setCatalogModalOpen] = useState(false);
  const [catalogSearch, setCatalogSearch] = useState('');
  const debouncedCatalogSearch = useDebounce(catalogSearch, 200);
  const [selectedCatalogSpec, setSelectedCatalogSpec] = useState<BikeMaintenanceSpec | null>(null);

  const [make, setMake] = useState('');
  const [model, setModel] = useState('');
  const [year, setYear] = useState(String(new Date().getFullYear()));
  const [odometerKm, setOdometerKm] = useState('0');
  const [isSavingBike, setIsSavingBike] = useState(false);

  const activeSpec = useMemo(
    () => findBikeSpec(activeBike?.make ?? '', activeBike?.model ?? ''),
    [activeBike]
  );
  const displayedSpec = selectedCatalogSpec ?? activeSpec;
  const displayedEcon = useMemo(
    () => findBikeEconomy(displayedSpec.make, displayedSpec.model),
    [displayedSpec]
  );
  const healthForecasts = useMemo(
    () => forecastComponentHealth(activeBike, maintenance),
    [activeBike, maintenance]
  );

  const filteredCatalog = useMemo(() => {
    const q = debouncedCatalogSearch.trim().toLowerCase();
    if (!q) return BIKE_SPECS_CATALOG;
    return BIKE_SPECS_CATALOG.filter(
      (item) =>
        `${item.make} ${item.model}`.toLowerCase().includes(q) ||
        item.aliases.some((alias) => alias.toLowerCase().includes(q))
    );
  }, [debouncedCatalogSearch]);

  function openBikeModal(mode: 'edit' | 'add', prefill?: { make: string; model: string }) {
    setBikeModalMode(mode);
    if (mode === 'add') {
      setMake(prefill?.make ?? 'Royal Enfield');
      setModel(prefill?.model ?? 'Himalayan 450');
      setYear(String(new Date().getFullYear()));
      setOdometerKm('0');
    } else {
      setMake(prefill?.make ?? activeBike?.make ?? 'Aprilia');
      setModel(prefill?.model ?? activeBike?.model ?? 'RS 457');
      setYear(String(activeBike?.year ?? new Date().getFullYear()));
      setOdometerKm(String(activeBike?.odometerKm ?? 0));
    }
    setEditModalOpen(true);
  }

  async function handleCopyTorqueSheet() {
    const lines = [
      `${displayedSpec.make} ${displayedSpec.model} — Factory Maintenance & Torque Sheet`,
      `Oil: ${displayedSpec.engineOilCapacity} (${displayedSpec.engineOilGrade}) | Interval: ${displayedSpec.oilIntervalKm} km`,
      `Cold Tyre PSI (F/R): ${displayedSpec.coldTyrePsiFront} / ${displayedSpec.coldTyrePsiRear} PSI | Chain Slack: ${displayedSpec.chainSlackMm}`,
      `Spark Plug: ${displayedSpec.sparkPlugSpec} | Brake Fluid: ${displayedSpec.brakeFluidType}`,
      '',
      'Torque Specs:',
      ...displayedSpec.torqueSpecs.map((item) => `- ${item.component}: ${item.torqueNm}`),
    ];
    try {
      await navigator.clipboard.writeText(lines.join('\n'));
      setCopiedTorque(true);
      setTimeout(() => setCopiedTorque(false), 1800);
      showToast({
        type: 'success',
        title: 'Torque sheet copied',
        message: `${displayedSpec.make} ${displayedSpec.model} fastener specs copied to clipboard.`,
      });
    } catch {
      showToast({
        type: 'error',
        title: 'Clipboard blocked',
        message: 'Could not copy torque specs automatically.',
      });
    }
  }

  async function handleDeleteConfirmed() {
    if (!deleteTargetBike?.id) return;
    setIsDeletingBike(true);
    try {
      await deleteBike(String(deleteTargetBike.id));
      showToast({
        type: 'success',
        title: 'Motorcycle removed',
        message: `${deleteTargetBike.make} ${deleteTargetBike.model} removed from your garage.`,
      });
      setDeleteTargetBike(null);
    } catch (err) {
      showToast({
        type: 'error',
        title: 'Delete failed',
        message: err instanceof Error ? err.message : 'Unable to delete motorcycle.',
      });
    } finally {
      setIsDeletingBike(false);
    }
  }

  async function handleSaveBike(e: React.FormEvent) {
    e.preventDefault();
    const cleanMake = make.trim();
    const cleanModel = model.trim();
    const numYear = Number(year);
    const numOdo = Number(odometerKm);
    if (!cleanMake || !cleanModel) {
      showToast({ type: 'warning', title: 'Missing fields', message: 'Enter both motorcycle make and model.' });
      return;
    }
    if (!Number.isFinite(numYear) || numYear < 1970 || numYear > new Date().getFullYear() + 1) {
      showToast({ type: 'warning', title: 'Invalid year', message: 'Enter a valid manufacturing year.' });
      return;
    }
    if (!Number.isFinite(numOdo) || numOdo < 0) {
      showToast({ type: 'warning', title: 'Invalid odometer', message: 'Odometer reading cannot be negative.' });
      return;
    }

    setIsSavingBike(true);
    try {
      const payload: Motorcycle = {
        id: bikeModalMode === 'edit' ? activeBike?.id : undefined,
        make: cleanMake,
        model: cleanModel,
        year: Math.round(numYear),
        odometerKm: Math.round(numOdo),
      };
      await saveActiveBike(payload);
      setSelectedCatalogSpec(null);
      setEditModalOpen(false);
      showToast({
        type: 'success',
        title: 'Motorcycle synced',
        message: `${cleanMake} ${cleanModel} saved to your garage.`,
      });
    } catch (err) {
      showToast({
        type: 'error',
        title: 'Save failed',
        message: err instanceof Error ? err.message : 'Unable to save motorcycle.',
      });
    } finally {
      setIsSavingBike(false);
    }
  }

  const torqueColumns: DataColumn<TorqueSpecItem>[] = [
    {
      key: 'component',
      header: 'Fastener / Assembly',
      render: (row) => <span className="font-semibold text-ink-primary">{row.component}</span>,
    },
    {
      key: 'torqueNm',
      header: 'Recommended Torque',
      align: 'right',
      render: (row) => (
        <span className="font-bold tabular-nums text-cyan">{row.torqueNm}</span>
      ),
    },
  ];

  return (
    <div className="space-y-6">
      <PageHeader
        kicker="Garage & Factory Database"
        title={activeBike ? displayBikeTitle(activeBike) : 'My Garage'}
        description="Manage your primary motorcycle odometer, browse 40 factory maintenance & torque sheets (including Indian commuter and sport bikes), and track bill-verified part lifespans."
        actions={
          <>
            <Button
              variant="secondary"
              size="sm"
              leftIcon={<BookOpen className="w-3.5 h-3.5" />}
              onClick={() => setCatalogModalOpen(true)}
            >
              Browse 40-Bike Specs
            </Button>
            <Button
              variant="secondary"
              size="sm"
              leftIcon={<Plus className="w-3.5 h-3.5" />}
              onClick={() => openBikeModal('add')}
              disabled={isLoading}
            >
              Add Bike
            </Button>
            <Button
              variant="primary"
              size="sm"
              leftIcon={activeBike ? <Pencil className="w-3.5 h-3.5" /> : <Plus className="w-3.5 h-3.5" />}
              onClick={() => openBikeModal(activeBike ? 'edit' : 'add')}
              disabled={isLoading}
            >
              {activeBike ? 'Edit Active Bike' : 'Add Motorcycle'}
            </Button>
          </>
        }
      />

      {motorcycles.length > 0 && (
        <div className="rounded-2xl border border-subtle bg-carbon p-3.5 flex flex-wrap items-center justify-between gap-3">
          <div className="flex flex-wrap items-center gap-2">
            <span className="text-[11px] font-bold uppercase tracking-wider text-ink-muted mr-1">
              Garage ({motorcycles.length})
            </span>
            {motorcycles.map((bike, idx) => {
              const bikeKey = bike.id ? String(bike.id) : `${bike.make}-${bike.model}-${idx}`;
              const isSelected = activeBike
                ? bike.id && activeBike.id
                  ? String(bike.id) === String(activeBike.id)
                  : bike === activeBike
                : idx === 0;
              return (
                <button
                  key={bikeKey}
                  type="button"
                  onClick={() => {
                    if (bike.id) {
                      selectActiveBike(String(bike.id));
                      setSelectedCatalogSpec(null);
                    }
                  }}
                  className={[
                    'px-3 py-1.5 rounded-xl border text-left transition-colors cursor-pointer flex items-center gap-2',
                    isSelected
                      ? 'border-brand bg-brand/15 text-ink-primary'
                      : 'border-divider bg-graphite text-ink-secondary hover:border-brand/50 hover:text-ink-primary',
                  ].join(' ')}
                >
                  <span className="text-xs font-bold">
                    {bike.make} {bike.model}
                  </span>
                  <span className="text-[11px] text-ink-muted tabular-nums">
                    {formatOdometerUnit(bike.odometerKm, preferences)}
                  </span>
                </button>
              );
            })}
          </div>
          {activeBike?.id && (
            <Button
              variant="danger"
              size="sm"
              leftIcon={<Trash2 className="w-3.5 h-3.5" />}
              onClick={() => setDeleteTargetBike(activeBike)}
            >
              Delete Active Bike
            </Button>
          )}
        </div>
      )}

      {/* Active Motorcycle Overview Strip */}
      <div className="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-4 gap-4">
        <StatTile
          label="Active Motorcycle"
          value={activeBike ? `${activeBike.make} ${activeBike.model}` : 'Not Set'}
          helper={activeBike ? `Model Year ${activeBike.year}` : 'Click Add Motorcycle'}
          tone="orange"
          icon={<Bike className="w-4 h-4" />}
        />
        <StatTile
          label="Current Odometer"
          value={activeBike ? formatOdometerUnit(activeBike.odometerKm, preferences) : '--'}
          helper="Used for predictive wear"
          tone="neutral"
          icon={<Gauge className="w-4 h-4" />}
        />
        <StatTile
          label="Engine Oil & Tank"
          value={displayedSpec.engineOilCapacity}
          helper={`${displayedSpec.engineOilGrade} · ${displayedEcon.tankLiters}L tank`}
          tone="cyan"
          icon={<Droplets className="w-4 h-4" />}
        />
        <StatTile
          label="Cold Tyre PSI (F / R)"
          value={`${displayedSpec.coldTyrePsiFront} / ${displayedSpec.coldTyrePsiRear} PSI`}
          helper={`Chain slack: ${displayedSpec.chainSlackMm}`}
          tone="success"
          icon={<Wrench className="w-4 h-4" />}
        />
      </div>

      {/* Main Grid */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        {/* Left: Specs + Torques */}
        <div className="lg:col-span-7 space-y-6">
          <Card accent={selectedCatalogSpec ? 'cyan' : 'none'}>
            <SectionHeader
              title={
                selectedCatalogSpec
                  ? `Catalog Preview: ${displayedSpec.make} ${displayedSpec.model}`
                  : `Factory Maintenance Sheet: ${displayedSpec.make} ${displayedSpec.model}`
              }
              subtitle={displayedSpec.quickCareNote}
              action={
                <div className="flex flex-wrap items-center gap-2">
                  <Button
                    variant="secondary"
                    size="sm"
                    leftIcon={copiedTorque ? <Check className="w-3.5 h-3.5 text-status-success" /> : <Copy className="w-3.5 h-3.5" />}
                    onClick={handleCopyTorqueSheet}
                  >
                    {copiedTorque ? 'Copied' : 'Copy Sheet'}
                  </Button>
                  {selectedCatalogSpec ? (
                    <>
                      <Button
                        variant="primary"
                        size="sm"
                        onClick={() =>
                          openBikeModal(activeBike ? 'edit' : 'add', {
                            make: selectedCatalogSpec.make,
                            model: selectedCatalogSpec.model,
                          })
                        }
                      >
                        Set as Active Bike
                      </Button>
                      <Button
                        variant="ghost"
                        size="sm"
                        onClick={() => setSelectedCatalogSpec(null)}
                      >
                        Reset
                      </Button>
                    </>
                  ) : (
                    <Link to={ROUTE_PATHS.diagnostics}>
                      <Button variant="cyan" size="sm" leftIcon={<Sparkles className="w-3.5 h-3.5" />}>
                        Identify Photo
                      </Button>
                    </Link>
                  )}
                </div>
              }
            />

            <div className="mt-4 grid grid-cols-1 sm:grid-cols-2 gap-3 text-xs">
              <div className="rounded-xl border border-subtle bg-graphite p-3">
                <p className="text-ink-muted uppercase font-bold tracking-wider">Spark Plug</p>
                <p className="mt-1 text-sm font-semibold text-ink-primary">{displayedSpec.sparkPlugSpec}</p>
              </div>
              <div className="rounded-xl border border-subtle bg-graphite p-3">
                <p className="text-ink-muted uppercase font-bold tracking-wider">Brake Fluid</p>
                <p className="mt-1 text-sm font-semibold text-ink-primary">{displayedSpec.brakeFluidType}</p>
              </div>
              <div className="rounded-xl border border-subtle bg-graphite p-3">
                <p className="text-ink-muted uppercase font-bold tracking-wider">Cooling &amp; Oil Interval</p>
                <p className="mt-1 text-sm font-semibold text-ink-primary">
                  {displayedSpec.coolantSpec} · Oil every {formatDistanceUnit(displayedSpec.oilIntervalKm, preferences, 0)}
                </p>
              </div>
              <div className="rounded-xl border border-subtle bg-graphite p-3">
                <p className="text-ink-muted uppercase font-bold tracking-wider flex items-center gap-1">
                  <BatteryCharging className="w-3.5 h-3.5 text-cyan" />
                  Battery &amp; Economy Est.
                </p>
                <p className="mt-1 text-sm font-semibold text-ink-primary">
                  {displayedSpec.batterySpec} · ~{displayedEcon.kmPerLiter} km/L
                </p>
              </div>
            </div>

            <div className="mt-5">
              <DataTable
                columns={torqueColumns}
                data={displayedSpec.torqueSpecs}
                rowKey={(row) => row.component}
              />
            </div>
          </Card>
        </div>

        {/* Right: Component Lifespans from Bills */}
        <div className="lg:col-span-5 space-y-6">
          <Card>
            <SectionHeader
              title="Bill-Backed Part Health"
              subtitle="Verified against completed & upcoming bills"
              action={
                <Link to={ROUTE_PATHS.serviceHistory}>
                  <Button variant="secondary" size="sm">
                    Manage Bills
                  </Button>
                </Link>
              }
            />
            <div className="mt-4 space-y-3">
              {healthForecasts.map((item) => (
                <div
                  key={item.componentName}
                  className="rounded-xl border border-subtle bg-graphite p-3.5 space-y-1.5"
                >
                  <div className="flex items-center justify-between gap-2">
                    <span className="text-sm font-bold text-ink-primary">{item.componentName}</span>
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
                      {item.hasBillBasis ? `${item.healthPercent}%` : item.statusLabel}
                    </Badge>
                  </div>
                  <p className="text-xs text-ink-secondary">{item.basisDescription}</p>
                  <p className="text-[11px] text-ink-muted">{item.specHint}</p>
                </div>
              ))}
            </div>
          </Card>
        </div>
      </div>

      {/* Edit / Add Motorcycle Modal */}
      <Modal
        isOpen={editModalOpen}
        onClose={() => setEditModalOpen(false)}
        title={
          bikeModalMode === 'add'
            ? 'Add New Motorcycle to Garage'
            : activeBike
              ? 'Update Active Motorcycle'
              : 'Add Motorcycle to Garage'
        }
        subtitle="Syncs directly with MotoBuddy MySQL (/motorcycles/index.php)"
        footer={
          <div className="flex items-center justify-end gap-2">
            <Button variant="ghost" onClick={() => setEditModalOpen(false)}>
              Cancel
            </Button>
            <Button
              variant="primary"
              isLoading={isSavingBike}
              type="submit"
              form="garage-bike-form"
            >
              Save Motorcycle
            </Button>
          </div>
        }
      >
        <form id="garage-bike-form" onSubmit={handleSaveBike} className="space-y-4">
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <Input
              label="Make / Brand"
              placeholder="e.g. Royal Enfield"
              value={make}
              onChange={(e) => setMake(e.target.value)}
              required
            />
            <Input
              label="Model Name"
              placeholder="e.g. Himalayan 450"
              value={model}
              onChange={(e) => setModel(e.target.value)}
              required
            />
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <Input
              label="Manufacturing Year"
              type="number"
              min={1970}
              max={new Date().getFullYear() + 1}
              value={year}
              onChange={(e) => setYear(e.target.value)}
              required
            />
            <Input
              label="Current Odometer (km)"
              type="number"
              min={0}
              value={odometerKm}
              onChange={(e) => setOdometerKm(e.target.value)}
              helperText="Stored in km in MySQL and converted to miles automatically if preferred."
              required
            />
          </div>
        </form>
      </Modal>

      {/* Confirm Delete Motorcycle Modal */}
      <Modal
        isOpen={Boolean(deleteTargetBike)}
        onClose={() => setDeleteTargetBike(null)}
        title="Remove Motorcycle from Garage"
        subtitle={
          deleteTargetBike
            ? `${deleteTargetBike.make} ${deleteTargetBike.model} (${deleteTargetBike.year})`
            : undefined
        }
        footer={
          <div className="flex items-center justify-end gap-2">
            <Button variant="ghost" onClick={() => setDeleteTargetBike(null)}>
              Cancel
            </Button>
            <Button
              variant="danger"
              isLoading={isDeletingBike}
              onClick={handleDeleteConfirmed}
            >
              Delete Motorcycle
            </Button>
          </div>
        }
      >
        <p className="text-sm text-ink-secondary">
          Are you sure you want to remove this motorcycle from your MotoBuddy garage? Service logs
          and trips remain preserved in your account history.
        </p>
      </Modal>

      {/* 40-Bike Specs Browser Modal */}
      <Modal
        isOpen={catalogModalOpen}
        onClose={() => setCatalogModalOpen(false)}
        title={`Motorcycle Specs Catalog (${BIKE_SPECS_CATALOG.length} Models)`}
        subtitle="Select any model to preview torque specs or assign it to your garage"
        size="lg"
      >
        <div className="space-y-4">
          <Input
            placeholder="Search by make, model, Hero Splendor, Activa, Pulsar, Duke, RS 457..."
            value={catalogSearch}
            onChange={(e) => setCatalogSearch(e.target.value)}
            leftIcon={<Search className="w-4 h-4" />}
          />
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-2.5 max-h-[420px] overflow-y-auto pr-1">
            {filteredCatalog.map((item) => (
              <button
                key={`${item.make}-${item.model}`}
                type="button"
                onClick={() => {
                  setSelectedCatalogSpec(item);
                  setCatalogModalOpen(false);
                }}
                className="text-left rounded-xl border border-divider bg-graphite hover:border-brand/60 hover:bg-elevated p-3 transition-colors cursor-pointer"
              >
                <p className="text-xs font-bold uppercase tracking-wider text-brand">{item.make}</p>
                <p className="text-sm font-extrabold text-ink-primary">{item.model}</p>
                <p className="text-[11px] text-ink-muted mt-1">
                  {item.engineOilGrade} · Cold PSI {item.coldTyrePsiFront}/{item.coldTyrePsiRear}
                </p>
              </button>
            ))}
          </div>
        </div>
      </Modal>
    </div>
  );
}
