import { useMemo, useState } from 'react';
import { Compass, Navigation, Search, Trash2 } from 'lucide-react';
import { Link } from 'react-router-dom';
import {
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
import type { Trip } from '../../types';
import { formatDistanceUnit } from '../../utilities/smartGarage';

export function TripHistoryPage() {
  const { trips, preferences, isLoading, deleteTrip } = useRiderData();
  const { showToast } = useToast();

  const [searchQuery, setSearchQuery] = useState('');
  const debouncedQuery = useDebounce(searchQuery, 200);
  const [pendingDelete, setPendingDelete] = useState<Trip | null>(null);
  const [isDeleting, setIsDeleting] = useState(false);

  const filteredTrips = useMemo(() => {
    const q = debouncedQuery.trim().toLowerCase();
    if (!q) return trips;
    return trips.filter((t) =>
      `${t.title} ${t.startLocation} ${t.destination} ${t.date} ${t.notes ?? ''}`
        .toLowerCase()
        .includes(q)
    );
  }, [trips, debouncedQuery]);

  const totalDistanceKm = useMemo(
    () => trips.reduce((acc, t) => acc + (Number(t.distanceKm) || 0), 0),
    [trips]
  );
  const totalFuelEst = useMemo(
    () => trips.reduce((acc, t) => acc + (Number(t.fuelCostEst) || 0), 0),
    [trips]
  );

  async function handleConfirmDelete() {
    if (!pendingDelete?.id) return;
    setIsDeleting(true);
    try {
      await deleteTrip(pendingDelete.id);
      showToast({ type: 'info', title: 'Trip deleted', message: pendingDelete.title });
      setPendingDelete(null);
    } catch (err) {
      showToast({
        type: 'error',
        title: 'Delete failed',
        message: err instanceof Error ? err.message : 'Unable to delete trip.',
      });
    } finally {
      setIsDeleting(false);
    }
  }

  const columns: DataColumn<Trip>[] = [
    {
      key: 'title',
      header: 'Trip Title & Route',
      render: (trip) => (
        <div className="min-w-0">
          <p className="font-semibold text-ink-primary">{trip.title}</p>
          <p className="text-xs text-ink-muted truncate">
            {trip.startLocation} -&gt; {trip.destination}
          </p>
        </div>
      ),
    },
    {
      key: 'distance',
      header: 'Distance',
      align: 'right',
      render: (trip) => (
        <span className="font-bold tabular-nums text-ink-primary">
          {formatDistanceUnit(trip.distanceKm, preferences, 1)}
        </span>
      ),
    },
    {
      key: 'duration',
      header: 'Duration',
      align: 'right',
      render: (trip) => (
        <span className="tabular-nums text-ink-secondary">
          {(Number(trip.estDurationHours) || 0).toFixed(1)} hrs
        </span>
      ),
    },
    {
      key: 'fuel',
      header: 'Est. Fuel',
      align: 'right',
      render: (trip) => (
        <span className="font-semibold tabular-nums text-brand">
          Rs {Math.round(Number(trip.fuelCostEst) || 0)}
        </span>
      ),
    },
    {
      key: 'date',
      header: 'Date',
      render: (trip) => <span className="text-xs text-ink-secondary">{trip.date || '--'}</span>,
    },
    {
      key: 'actions',
      header: '',
      align: 'right',
      render: (trip) => (
        <div className="flex items-center justify-end gap-1.5">
          <Link
            to={`${ROUTE_PATHS.tripPlan}?origin=${encodeURIComponent(
              trip.startLocation
            )}&destination=${encodeURIComponent(trip.destination)}&title=${encodeURIComponent(
              trip.title
            )}`}
            title="Re-open in Route Planner"
          >
            <Button variant="ghost" size="sm">
              Map
            </Button>
          </Link>
          <button
            type="button"
            onClick={() => setPendingDelete(trip)}
            disabled={!trip.id}
            aria-label={`Delete ${trip.title}`}
            className="rounded-lg p-1.5 text-ink-muted hover:text-status-danger hover:bg-surface-danger transition-colors cursor-pointer disabled:opacity-40"
          >
            <Trash2 className="w-4 h-4" />
          </button>
        </div>
      ),
    },
  ];

  return (
    <div className="space-y-6">
      <PageHeader
        kicker="Touring Logbook"
        title="Saved Trips & Ride History"
        description="Synchronized planned routes and live GPS ride summaries stored in your MotoBuddy account."
        actions={
          <>
            <Link to={ROUTE_PATHS.tripPlan}>
              <Button variant="secondary" size="sm" leftIcon={<Compass className="w-3.5 h-3.5" />}>
                Plan Route
              </Button>
            </Link>
            <Link to={ROUTE_PATHS.tripLive}>
              <Button variant="primary" size="sm" leftIcon={<Navigation className="w-3.5 h-3.5" />}>
                Start Live Ride
              </Button>
            </Link>
          </>
        }
      />

      <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
        <StatTile label="Total Saved Trips" value={String(trips.length)} tone="orange" />
        <StatTile
          label="Cumulative Distance"
          value={formatDistanceUnit(totalDistanceKm, preferences, 1)}
          tone="cyan"
        />
        <StatTile
          label="Estimated Fuel Total"
          value={`Rs ${Math.round(totalFuelEst).toLocaleString()}`}
          tone="success"
        />
      </div>

      <Card>
        <SectionHeader title="All Trips" />
        <div className="mt-4 mb-4 max-w-md">
          <Input
            placeholder="Search routes, destinations, dates..."
            value={searchQuery}
            onChange={(e) => setSearchQuery(e.target.value)}
            leftIcon={<Search className="w-4 h-4" />}
          />
        </div>
        <DataTable
          columns={columns}
          data={filteredTrips}
          rowKey={(t) => t.id || `${t.title}-${t.date}-${t.distanceKm}`}
          isLoading={isLoading && trips.length === 0}
          emptyTitle="No trips saved yet"
          emptyDescription="Plan a route using OSRM or record a live GPS ride to track distance and estimated fuel budgets."
          emptyAction={
            <Link to={ROUTE_PATHS.tripPlan}>
              <Button variant="primary" size="sm">
                Plan First Trip
              </Button>
            </Link>
          }
        />
      </Card>

      <Modal
        isOpen={Boolean(pendingDelete)}
        onClose={() => setPendingDelete(null)}
        title="Delete saved trip?"
        size="sm"
        footer={
          <div className="flex items-center justify-end gap-2">
            <Button variant="ghost" onClick={() => setPendingDelete(null)}>
              Cancel
            </Button>
            <Button variant="danger" isLoading={isDeleting} onClick={() => void handleConfirmDelete()}>
              Delete Trip
            </Button>
          </div>
        }
      >
        <p className="text-sm text-ink-secondary">
          Remove <span className="font-semibold text-ink-primary">{pendingDelete?.title}</span> from
          your trip history?
        </p>
      </Modal>
    </div>
  );
}
