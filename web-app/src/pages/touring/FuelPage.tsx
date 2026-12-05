import { useMemo, useState } from 'react';
import { AlertTriangle, Bot, Calculator, Download, Fuel, Plus, Trash2 } from 'lucide-react';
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
import { ROUTE_PATHS } from '../../routes/paths';
import { useRiderData, useToast } from '../../store';
import type { FuelEntry } from '../../types';
import { findBikeEconomy } from '../../utilities/bikeSpecsCatalog';
import { downloadCsvFile } from '../../utilities/exportCsv';
import {
  analyzeFuelEconomy,
  calculateAverageMileage,
  formatOdometerUnit,
} from '../../utilities/smartGarage';

export function FuelPage() {
  const {
    activeBike,
    fuelEntries,
    preferences,
    isLoading,
    addFuelEntry,
    deleteFuelEntry,
  } = useRiderData();
  const { showToast } = useToast();

  const bikeEcon = useMemo(
    () => findBikeEconomy(activeBike?.make ?? '', activeBike?.model ?? ''),
    [activeBike]
  );
  const measuredAvg = useMemo(() => calculateAverageMileage(fuelEntries), [fuelEntries]);
  const anomalyReport = useMemo(
    () => analyzeFuelEconomy(fuelEntries, activeBike),
    [fuelEntries, activeBike]
  );

  // Calculator state
  const [calcDistanceKm, setCalcDistanceKm] = useState('250');
  const [calcMileage, setCalcMileage] = useState(
    String(measuredAvg > 0 ? measuredAvg.toFixed(1) : bikeEcon.kmPerLiter)
  );
  const [calcFuelPrice, setCalcFuelPrice] = useState('103');

  // Add refill modal state
  const [addModalOpen, setAddModalOpen] = useState(false);
  const [date, setDate] = useState(new Date().toISOString().slice(0, 10));
  const [odometerKm, setOdometerKm] = useState(String(activeBike?.odometerKm ?? 0));
  const [liters, setLiters] = useState('8.5');
  const [pricePerLiter, setPricePerLiter] = useState('103');
  const [notes, setNotes] = useState('');
  const [isSubmitting, setIsSubmitting] = useState(false);

  const [pendingDelete, setPendingDelete] = useState<FuelEntry | null>(null);
  const [isDeleting, setIsDeleting] = useState(false);

  const calcResult = useMemo(() => {
    const dist = Math.max(0, Number(calcDistanceKm) || 0);
    const kml = Math.max(1, Number(calcMileage) || bikeEcon.kmPerLiter);
    const price = Math.max(0, Number(calcFuelPrice) || 0);
    const litersNeeded = dist / kml;
    const totalCost = litersNeeded * price;
    const tankRange = kml * bikeEcon.tankLiters;
    const stopsNeeded = tankRange > 0 ? Math.max(0, Math.floor(dist / (tankRange * 0.85))) : 0;
    return { litersNeeded, totalCost, tankRange, stopsNeeded };
  }, [calcDistanceKm, calcMileage, calcFuelPrice, bikeEcon]);

  async function handleAddFuel(e: React.FormEvent) {
    e.preventDefault();
    const numOdo = Number(odometerKm);
    const numLiters = Number(liters);
    const numPrice = Number(pricePerLiter);

    if (!Number.isFinite(numOdo) || numOdo <= 0) {
      showToast({ type: 'warning', title: 'Invalid odometer', message: 'Enter odometer km > 0.' });
      return;
    }
    if (!Number.isFinite(numLiters) || numLiters <= 0) {
      showToast({ type: 'warning', title: 'Invalid quantity', message: 'Enter liters filled > 0.' });
      return;
    }
    if (!Number.isFinite(numPrice) || numPrice <= 0) {
      showToast({ type: 'warning', title: 'Invalid price', message: 'Enter price per liter > 0.' });
      return;
    }

    setIsSubmitting(true);
    try {
      await addFuelEntry({
        date: date.trim() || new Date().toISOString().slice(0, 10),
        odometerKm: Math.round(numOdo),
        liters: Number(numLiters.toFixed(2)),
        pricePerLiter: Number(numPrice.toFixed(2)),
        totalCost: Number((numLiters * numPrice).toFixed(2)),
        notes: notes.trim() || null,
      });
      setNotes('');
      setAddModalOpen(false);
      showToast({ type: 'success', title: 'Refuel entry logged', message: 'Mileage monitor updated.' });
    } catch (err) {
      showToast({
        type: 'error',
        title: 'Save failed',
        message: err instanceof Error ? err.message : 'Unable to save fuel log.',
      });
    } finally {
      setIsSubmitting(false);
    }
  }

  async function handleConfirmDelete() {
    if (!pendingDelete?.id) return;
    setIsDeleting(true);
    try {
      await deleteFuelEntry(pendingDelete.id);
      showToast({ type: 'info', title: 'Refuel entry deleted', message: pendingDelete.date });
      setPendingDelete(null);
    } catch (err) {
      showToast({
        type: 'error',
        title: 'Delete failed',
        message: err instanceof Error ? err.message : 'Could not delete fuel log.',
      });
    } finally {
      setIsDeleting(false);
    }
  }

  const columns: DataColumn<FuelEntry>[] = [
    {
      key: 'date',
      header: 'Date',
      render: (row) => <span className="font-semibold text-ink-primary">{row.date || '--'}</span>,
    },
    {
      key: 'odo',
      header: 'Odometer',
      align: 'right',
      render: (row) => (
        <span className="tabular-nums text-ink-primary">
          {formatOdometerUnit(row.odometerKm, preferences)}
        </span>
      ),
    },
    {
      key: 'liters',
      header: 'Volume',
      align: 'right',
      render: (row) => <span className="tabular-nums text-cyan">{row.liters.toFixed(2)} L</span>,
    },
    {
      key: 'cost',
      header: 'Total Paid',
      align: 'right',
      render: (row) => (
        <span className="font-bold tabular-nums text-brand">Rs {Math.round(row.totalCost)}</span>
      ),
    },
    {
      key: 'notes',
      header: 'Notes',
      render: (row) => <span className="text-xs text-ink-muted">{row.notes || '--'}</span>,
    },
    {
      key: 'actions',
      header: '',
      align: 'right',
      render: (row) => (
        <button
          type="button"
          onClick={() => setPendingDelete(row)}
          disabled={!row.id}
          aria-label={`Delete fuel log ${row.date}`}
          className="rounded-lg p-1.5 text-ink-muted hover:text-status-danger hover:bg-surface-danger transition-colors cursor-pointer disabled:opacity-40"
        >
          <Trash2 className="w-4 h-4" />
        </button>
      ),
    },
  ];

  const totalSpent = useMemo(
    () => fuelEntries.reduce((sum, e) => sum + (Number(e.totalCost) || 0), 0),
    [fuelEntries]
  );

  const runningCostStats = useMemo(() => {
    const valid = [...fuelEntries]
      .filter((e) => e.odometerKm > 0)
      .sort((a, b) => a.odometerKm - b.odometerKm);
    if (valid.length < 2) {
      return { spanKm: 0, costPerKm: null as number | null };
    }
    const spanKm = valid[valid.length - 1].odometerKm - valid[0].odometerKm;
    const postBaselineCost = valid.slice(1).reduce((s, e) => s + (Number(e.totalCost) || 0), 0);
    return {
      spanKm,
      costPerKm: spanKm > 0 ? postBaselineCost / spanKm : null,
    };
  }, [fuelEntries]);

  const seriesMax = Math.max(
    1,
    ...anomalyReport.segmentSeries.map((s) => s.kmPerL),
    bikeEcon.kmPerLiter
  );

  function handleExportCsv() {
    if (fuelEntries.length === 0) return;
    const sorted = [...fuelEntries].sort((a, b) => (b.odometerKm || 0) - (a.odometerKm || 0));
    const fileName = downloadCsvFile(
      `motobuddy-fuel-log-${new Date().toISOString().slice(0, 10)}.csv`,
      ['Date', 'Odometer (km)', 'Liters', 'Price Per Liter (Rs)', 'Total Cost (Rs)', 'Notes'],
      sorted.map((row) => [
        row.date,
        row.odometerKm,
        row.liters.toFixed(2),
        row.pricePerLiter.toFixed(2),
        row.totalCost.toFixed(2),
        row.notes ?? '',
      ])
    );
    showToast({ type: 'success', title: 'Fuel CSV exported', message: fileName });
  }

  return (
    <div className="space-y-6">
      <PageHeader
        kicker="Fuel Economy & Calculator"
        title="Fuel Cost Calculator & Refuel Log"
        description="Estimate touring fuel budgets from real odometer refills or bike factory specs, and track sudden mileage drops."
        actions={
          <div className="flex flex-wrap items-center gap-2">
            <Button
              variant="secondary"
              size="sm"
              leftIcon={<Download className="w-3.5 h-3.5" />}
              onClick={handleExportCsv}
              disabled={fuelEntries.length === 0}
            >
              Export CSV
            </Button>
            <Button
              variant="primary"
              size="sm"
              leftIcon={<Plus className="w-3.5 h-3.5" />}
              onClick={() => {
                setOdometerKm(String(activeBike?.odometerKm ?? 0));
                setAddModalOpen(true);
              }}
            >
              Log Refill
            </Button>
          </div>
        }
      />

      <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
        <StatTile
          label="Measured Economy"
          value={measuredAvg > 0 ? `${measuredAvg.toFixed(1)} km/L` : `~${bikeEcon.kmPerLiter} km/L`}
          helper={measuredAvg > 0 ? 'Tank-to-tank average' : 'Catalog estimate'}
          tone={anomalyReport.hasAnomaly ? 'warning' : 'cyan'}
          icon={<Fuel className="w-4 h-4" />}
        />
        <StatTile
          label="Reserve Tank Range"
          value={`${Math.round((measuredAvg > 0 ? measuredAvg : bikeEcon.kmPerLiter) * bikeEcon.tankLiters)} km`}
          helper={`${bikeEcon.tankLiters}L tank capacity`}
          tone="orange"
        />
        <StatTile
          label="Cumulative Fuel Spend"
          value={`Rs ${Math.round(totalSpent).toLocaleString()}`}
          helper={`${fuelEntries.length} logged refills`}
          tone="success"
        />
      </div>

      {anomalyReport.hasAnomaly && (
        <Card accent="warning" className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
          <div className="flex items-start gap-3">
            <AlertTriangle className="w-5 h-5 text-status-warning shrink-0 mt-0.5" />
            <div>
              <p className="text-sm font-bold text-ink-primary">
                Fuel Economy Drop Detected (-{anomalyReport.dropPercent}%)
              </p>
              <p className="text-xs text-ink-secondary mt-0.5">{anomalyReport.summary}</p>
            </div>
          </div>
          <Link
            to={`${ROUTE_PATHS.mechanic}?prompt=${encodeURIComponent(
              anomalyReport.suggestedSymptomPrompt
            )}`}
          >
            <Button variant="primary" size="sm" leftIcon={<Bot className="w-3.5 h-3.5" />}>
              Diagnose in AI Mechanic
            </Button>
          </Link>
        </Card>
      )}

      <Card>
        <SectionHeader
          title="Tank-to-Tank Economy Trend & Running Cost"
          subtitle={
            runningCostStats.costPerKm !== null
              ? `Measured Rs ${runningCostStats.costPerKm.toFixed(2)}/km across ${runningCostStats.spanKm.toLocaleString()} km`
              : `Catalog benchmark ~${bikeEcon.kmPerLiter} km/L · Log 2+ spaced refills for real Rs/km`
          }
          action={
            <Badge tone="cyan">
              {runningCostStats.costPerKm !== null
                ? `Rs ${runningCostStats.costPerKm.toFixed(2)}/km`
                : `~${bikeEcon.kmPerLiter} km/L spec`}
            </Badge>
          }
        />
        {anomalyReport.segmentSeries.length > 0 ? (
          <div className="mt-4 pt-3 border-t border-subtle">
            <div className="grid grid-cols-2 sm:grid-cols-4 md:grid-cols-6 gap-3 items-end">
              {anomalyReport.segmentSeries.slice(-6).map((seg, idx) => {
                const heightPct = Math.max(14, Math.min(100, Math.round((seg.kmPerL / seriesMax) * 100)));
                return (
                  <div key={`${seg.label}-${idx}`} className="flex flex-col items-center gap-1.5">
                    <span className="text-[11px] font-bold tabular-nums text-cyan">
                      {seg.kmPerL.toFixed(1)}
                    </span>
                    <div className="w-full h-24 rounded-lg bg-graphite border border-subtle flex items-end p-1">
                      <div
                        className="w-full rounded bg-gradient-to-t from-cyan to-brand transition-all"
                        style={{ height: `${heightPct}%` }}
                      />
                    </div>
                    <span className="text-[10px] text-ink-muted truncate w-full text-center">
                      {seg.label}
                    </span>
                  </div>
                );
              })}
            </div>
          </div>
        ) : (
          <div className="mt-4 rounded-xl border border-dashed border-divider bg-graphite p-4 text-xs text-ink-muted">
            Log at least 2 odometer-spaced refills (15-1500 km apart) to plot tank-by-tank km/L bars and cost per km.
          </div>
        )}
      </Card>

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        <Card className="lg:col-span-5">
          <SectionHeader
            title="Trip Fuel Calculator"
            subtitle="Pre-filled from your active bike efficiency"
            action={<Calculator className="w-4 h-4 text-brand" />}
          />
          <div className="mt-4 space-y-3.5">
            <Input
              label="Planned Distance (km)"
              type="number"
              min={1}
              value={calcDistanceKm}
              onChange={(e) => setCalcDistanceKm(e.target.value)}
            />
            <div className="grid grid-cols-2 gap-3">
              <Input
                label="Economy (km/L)"
                type="number"
                min={5}
                step="0.5"
                value={calcMileage}
                onChange={(e) => setCalcMileage(e.target.value)}
              />
              <Input
                label="Fuel Price (Rs/L)"
                type="number"
                min={1}
                step="0.5"
                value={calcFuelPrice}
                onChange={(e) => setCalcFuelPrice(e.target.value)}
              />
            </div>

            <div className="rounded-xl border border-brand/40 bg-graphite p-4 space-y-2">
              <div className="flex items-center justify-between text-xs">
                <span className="text-ink-secondary">Fuel Required</span>
                <span className="font-bold tabular-nums text-cyan">
                  {calcResult.litersNeeded.toFixed(1)} Liters
                </span>
              </div>
              <div className="flex items-center justify-between text-xs">
                <span className="text-ink-secondary">Recommended Fuel Stops</span>
                <span className="font-bold tabular-nums text-ink-primary">
                  {calcResult.stopsNeeded} stop{calcResult.stopsNeeded === 1 ? '' : 's'}
                </span>
              </div>
              <div className="flex items-center justify-between pt-2 border-t border-subtle">
                <span className="text-xs font-bold uppercase tracking-wider text-ink-secondary">
                  Estimated Trip Budget
                </span>
                <span className="text-lg font-extrabold tabular-nums text-brand">
                  Rs {Math.round(calcResult.totalCost).toLocaleString()}
                </span>
              </div>
            </div>
          </div>
        </Card>

        <Card className="lg:col-span-7">
          <SectionHeader
            title="Synced Refuel History"
            subtitle={anomalyReport.summary}
            action={<Badge tone="neutral">{fuelEntries.length} Logs</Badge>}
          />
          <div className="mt-4">
            <DataTable
              columns={columns}
              data={[...fuelEntries].sort((a, b) => (b.odometerKm || 0) - (a.odometerKm || 0))}
              rowKey={(row) => row.id || `${row.date}-${row.odometerKm}`}
              isLoading={isLoading && fuelEntries.length === 0}
              emptyTitle="No refills logged yet"
              emptyDescription="Log consecutive tank refills with odometer readings to unlock tank-to-tank mileage & drop anomaly detection."
              emptyAction={
                <Button variant="primary" size="sm" onClick={() => setAddModalOpen(true)}>
                  Log First Refill
                </Button>
              }
            />
          </div>
        </Card>
      </div>

      <Modal
        isOpen={addModalOpen}
        onClose={() => setAddModalOpen(false)}
        title="Log Tank Refill"
        subtitle="Syncs with MySQL /fuel/index.php"
        footer={
          <div className="flex items-center justify-end gap-2">
            <Button variant="ghost" onClick={() => setAddModalOpen(false)}>
              Cancel
            </Button>
            <Button variant="primary" type="submit" form="add-fuel-form" isLoading={isSubmitting}>
              Save Refill
            </Button>
          </div>
        }
      >
        <form id="add-fuel-form" onSubmit={handleAddFuel} className="space-y-4">
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <Input
              label="Date"
              type="date"
              value={date}
              onChange={(e) => setDate(e.target.value)}
            />
            <Input
              label="Odometer (km)"
              type="number"
              min={1}
              value={odometerKm}
              onChange={(e) => setOdometerKm(e.target.value)}
              required
            />
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <Input
              label="Fuel Quantity (Liters)"
              type="number"
              min={0.5}
              step="0.01"
              value={liters}
              onChange={(e) => setLiters(e.target.value)}
              required
            />
            <Input
              label="Price per Liter (Rs)"
              type="number"
              min={1}
              step="0.1"
              value={pricePerLiter}
              onChange={(e) => setPricePerLiter(e.target.value)}
              required
            />
          </div>
          <Input
            label="Pump / Notes (optional)"
            placeholder="e.g. IndianOil XP95 Full Tank"
            value={notes}
            onChange={(e) => setNotes(e.target.value)}
          />
        </form>
      </Modal>

      <Modal
        isOpen={Boolean(pendingDelete)}
        onClose={() => setPendingDelete(null)}
        title="Delete refuel entry?"
        size="sm"
        footer={
          <div className="flex items-center justify-end gap-2">
            <Button variant="ghost" onClick={() => setPendingDelete(null)}>
              Cancel
            </Button>
            <Button variant="danger" isLoading={isDeleting} onClick={() => void handleConfirmDelete()}>
              Delete Entry
            </Button>
          </div>
        }
      >
        <p className="text-sm text-ink-secondary">
          Delete the refuel log from{' '}
          <span className="font-semibold text-ink-primary">{pendingDelete?.date}</span>?
        </p>
      </Modal>
    </div>
  );
}
