import { useEffect, useMemo, useState } from 'react';
import { Bike, Compass, MapPin, Search, Wrench } from 'lucide-react';
import { Link } from 'react-router-dom';
import {
  Badge,
  Button,
  Card,
  EmptyState,
  Input,
  PageHeader,
  SectionHeader,
} from '../../components';
import { useDebounce } from '../../hooks';
import { ROUTE_PATHS } from '../../routes/paths';
import { publicGeoWeatherService } from '../../services';
import { useRiderData } from '../../store';
import type { GeoPlaceResult } from '../../types';
import { BIKE_SPECS_CATALOG } from '../../utilities/bikeSpecsCatalog';
import { formatDistanceUnit } from '../../utilities/smartGarage';

export function SearchPage() {
  const { trips, maintenance, preferences } = useRiderData();
  const [query, setQuery] = useState('');
  const debouncedQuery = useDebounce(query, 350);

  const [geoPlaces, setGeoPlaces] = useState<GeoPlaceResult[]>([]);
  const [geoLoading, setGeoLoading] = useState(false);

  const matchedBikes = useMemo(() => {
    const q = debouncedQuery.trim().toLowerCase();
    if (!q) return BIKE_SPECS_CATALOG.slice(0, 6);
    return BIKE_SPECS_CATALOG.filter(
      (b) =>
        `${b.make} ${b.model}`.toLowerCase().includes(q) ||
        b.aliases.some((a) => a.toLowerCase().includes(q))
    ).slice(0, 8);
  }, [debouncedQuery]);

  const matchedTrips = useMemo(() => {
    const q = debouncedQuery.trim().toLowerCase();
    if (!q) return trips.slice(0, 5);
    return trips.filter((t) =>
      `${t.title} ${t.startLocation} ${t.destination}`.toLowerCase().includes(q)
    );
  }, [debouncedQuery, trips]);

  const matchedMaintenance = useMemo(() => {
    const q = debouncedQuery.trim().toLowerCase();
    if (!q) return maintenance.slice(0, 5);
    return maintenance.filter((m) =>
      `${m.title} ${m.category} ${m.notes ?? ''}`.toLowerCase().includes(q)
    );
  }, [debouncedQuery, maintenance]);

  useEffect(() => {
    const q = debouncedQuery.trim();
    if (q.length < 3) {
      setGeoPlaces([]);
      return;
    }
    let active = true;
    setGeoLoading(true);
    void publicGeoWeatherService
      .searchPlaces(q)
      .then((res) => {
        if (active) setGeoPlaces(res.slice(0, 6));
      })
      .catch(() => {
        if (active) setGeoPlaces([]);
      })
      .finally(() => {
        if (active) setGeoLoading(false);
      });
    return () => {
      active = false;
    };
  }, [debouncedQuery]);

  return (
    <div className="space-y-6">
      <PageHeader
        kicker="Global Search"
        title="Search Bikes, Logs, Routes & Places"
        description="Unified instant search across the 40-model factory specs catalog, your synced MySQL trips/service bills, and live OpenStreetMap places."
      />

      <Card>
        <Input
          placeholder="Search e.g. Hero Splendor, Nandi Hills, Engine Oil, Ladakh..."
          value={query}
          onChange={(e) => setQuery(e.target.value)}
          leftIcon={<Search className="w-4 h-4 text-brand" />}
          autoFocus
        />
      </Card>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <Card>
          <SectionHeader
            title={`Factory Specs Matches (${matchedBikes.length})`}
            action={<Bike className="w-4 h-4 text-brand" />}
          />
          <div className="mt-4 space-y-2.5">
            {matchedBikes.length === 0 ? (
              <p className="text-xs text-ink-muted">No catalog motorcycles match "{debouncedQuery}".</p>
            ) : (
              matchedBikes.map((b) => (
                <Link
                  key={`${b.make}-${b.model}`}
                  to={ROUTE_PATHS.garage}
                  className="block rounded-xl border border-subtle bg-graphite hover:border-brand/50 p-3 transition-colors"
                >
                  <div className="flex items-center justify-between gap-2">
                    <p className="text-sm font-bold text-ink-primary">
                      {b.make} {b.model}
                    </p>
                    <Badge tone="neutral">{b.engineOilGrade.split(' ')[0]}</Badge>
                  </div>
                  <p className="text-xs text-ink-muted mt-1">
                    PSI {b.coldTyrePsiFront}/{b.coldTyrePsiRear} · Chain {b.chainSlackMm}
                  </p>
                </Link>
              ))
            )}
          </div>
        </Card>

        <Card>
          <SectionHeader
            title={`OpenStreetMap Places (${geoLoading ? '...' : geoPlaces.length})`}
            action={<MapPin className="w-4 h-4 text-cyan" />}
          />
          <div className="mt-4 space-y-2.5">
            {debouncedQuery.trim().length < 3 ? (
              <EmptyState
                icon={<MapPin className="w-5 h-5" />}
                title="Type 3+ characters to search places"
                description="Live Nominatim geocoding results will appear here so you can launch Route Planner in one click."
              />
            ) : geoPlaces.length === 0 && !geoLoading ? (
              <p className="text-xs text-ink-muted">No OpenStreetMap places matched "{debouncedQuery}".</p>
            ) : (
              geoPlaces.map((p) => (
                <div
                  key={p.id}
                  className="rounded-xl border border-subtle bg-graphite p-3 flex items-center justify-between gap-3"
                >
                  <div className="min-w-0">
                    <p className="text-sm font-bold text-ink-primary truncate">{p.name}</p>
                    <p className="text-xs text-ink-muted truncate">{p.address}</p>
                  </div>
                  <Link
                    to={`${ROUTE_PATHS.tripPlan}?destination=${encodeURIComponent(p.name)}`}
                  >
                    <Button variant="secondary" size="sm">
                      Plan
                    </Button>
                  </Link>
                </div>
              ))
            )}
          </div>
        </Card>

        <Card>
          <SectionHeader
            title={`Saved Trips (${matchedTrips.length})`}
            action={<Compass className="w-4 h-4 text-brand" />}
          />
          <div className="mt-4 space-y-2.5">
            {matchedTrips.length === 0 ? (
              <p className="text-xs text-ink-muted">No matching trips in history.</p>
            ) : (
              matchedTrips.map((trip) => (
                <Link
                  key={trip.id || trip.title}
                  to={ROUTE_PATHS.tripHistory}
                  className="block rounded-xl border border-subtle bg-graphite hover:border-brand/50 p-3 transition-colors"
                >
                  <div className="flex items-center justify-between gap-2">
                    <p className="text-sm font-bold text-ink-primary">{trip.title}</p>
                    <span className="text-xs font-bold text-brand">
                      {formatDistanceUnit(trip.distanceKm, preferences, 1)}
                    </span>
                  </div>
                  <p className="text-xs text-ink-muted mt-0.5">
                    {trip.startLocation} -&gt; {trip.destination}
                  </p>
                </Link>
              ))
            )}
          </div>
        </Card>

        <Card>
          <SectionHeader
            title={`Service Logs (${matchedMaintenance.length})`}
            action={<Wrench className="w-4 h-4 text-status-success" />}
          />
          <div className="mt-4 space-y-2.5">
            {matchedMaintenance.length === 0 ? (
              <p className="text-xs text-ink-muted">No matching maintenance records.</p>
            ) : (
              matchedMaintenance.map((rec) => (
                <Link
                  key={rec.id || rec.title}
                  to={ROUTE_PATHS.serviceHistory}
                  className="block rounded-xl border border-subtle bg-graphite hover:border-brand/50 p-3 transition-colors"
                >
                  <div className="flex items-center justify-between gap-2">
                    <p className="text-sm font-bold text-ink-primary">{rec.title}</p>
                    <Badge tone={rec.isCompleted ? 'success' : 'warning'}>{rec.category}</Badge>
                  </div>
                  <p className="text-xs text-ink-muted mt-0.5">
                    {rec.odometerKm} km · {rec.date}
                  </p>
                </Link>
              ))
            )}
          </div>
        </Card>
      </div>
    </div>
  );
}
