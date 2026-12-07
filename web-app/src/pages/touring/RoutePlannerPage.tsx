import { useCallback, useEffect, useMemo, useState } from 'react';
import {
  ArrowUpDown,
  BookmarkPlus,
  Compass,
  Fuel,
  LocateFixed,
  Navigation,
  Route as RouteIcon,
} from 'lucide-react';
import { Link, useSearchParams } from 'react-router-dom';
import {
  Badge,
  Button,
  Card,
  Input,
  PageHeader,
  SectionHeader,
  StatTile,
} from '../../components';
import { MotoMapView } from '../../components/maps';
import { ROUTE_PATHS } from '../../routes/paths';
import { publicGeoWeatherService } from '../../services';
import { useRiderData, useToast } from '../../store';
import type { CalculatedRoute } from '../../types';
import { findBikeEconomy } from '../../utilities/bikeSpecsCatalog';
import { calculateAverageMileage, formatDistanceUnit } from '../../utilities/smartGarage';

export function RoutePlannerPage() {
  const [searchParams] = useSearchParams();
  const { activeBike, fuelEntries, preferences, addTrip } = useRiderData();
  const { showToast } = useToast();

  const [origin, setOrigin] = useState(searchParams.get('origin') || 'Bengaluru, Karnataka');
  const [destination, setDestination] = useState(
    searchParams.get('destination') || 'Nandi Hills, Karnataka'
  );
  const [tripTitle, setTripTitle] = useState(searchParams.get('title') || '');
  const [fuelPricePerLiter, setFuelPricePerLiter] = useState('103');
  const [originCoords, setOriginCoords] = useState<{ lat: number; lon: number } | null>(null);
  const [destCoords, setDestCoords] = useState<{ lat: number; lon: number } | null>(() => {
    const lat = Number(searchParams.get('destLat'));
    const lon = Number(searchParams.get('destLon'));
    return Number.isFinite(lat) && Number.isFinite(lon) && Math.abs(lat) > 0.0001
      ? { lat, lon }
      : null;
  });

  const [calculatedRoute, setCalculatedRoute] = useState<CalculatedRoute | null>(null);
  const [isCalculating, setIsCalculating] = useState(false);
  const [isSaving, setIsSaving] = useState(false);

  const bikeEcon = useMemo(
    () => findBikeEconomy(activeBike?.make ?? '', activeBike?.model ?? ''),
    [activeBike]
  );
  const measuredMileage = useMemo(() => calculateAverageMileage(fuelEntries), [fuelEntries]);
  const effectiveMileage = measuredMileage > 0 ? measuredMileage : bikeEcon.kmPerLiter;

  const estimatedFuelCost = useMemo(() => {
    if (!calculatedRoute) return 0;
    const price = Math.max(0, Number(fuelPricePerLiter) || 103);
    return (calculatedRoute.distanceKm / Math.max(1, effectiveMileage)) * price;
  }, [calculatedRoute, effectiveMileage, fuelPricePerLiter]);

  const handleCalculateRoute = useCallback(
    async (
      customOrigin?: string,
      customDest?: string,
      gpsCoords?: { lat: number; lon: number } | null,
      overrideDestCoords?: { lat: number; lon: number } | null
    ) => {
      const startText = (customOrigin ?? origin).trim();
      const endText = (customDest ?? destination).trim();
      if (!startText || !endText) {
        showToast({
          type: 'warning',
          title: 'Missing waypoints',
          message: 'Enter both an origin and destination.',
        });
        return;
      }

      setIsCalculating(true);
      try {
        const result = await publicGeoWeatherService.calculateOsrmRoute(
          startText,
          endText,
          gpsCoords ?? originCoords,
          overrideDestCoords !== undefined ? overrideDestCoords : destCoords
        );
        setCalculatedRoute(result);
        showToast({
          type: 'success',
          title: 'Route calculated',
          message: `${result.distanceKm.toFixed(1)} km · ~${Math.round(result.estimatedDurationMinutes)} mins`,
        });
      } catch (err) {
        showToast({
          type: 'error',
          title: 'Route calculation failed',
          message: err instanceof Error ? err.message : 'Unable to reach OSRM/Nominatim.',
        });
      } finally {
        setIsCalculating(false);
      }
    },
    [origin, destination, originCoords, destCoords, showToast]
  );

  // Auto-calculate when navigated with URL query params
  useEffect(() => {
    const paramDest = searchParams.get('destination');
    if (paramDest) {
      const paramOrigin = searchParams.get('origin') || origin;
      void handleCalculateRoute(paramOrigin, paramDest, null, destCoords);
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  function handleSwapWaypoints() {
    setOrigin(destination);
    setDestination(origin);
    setOriginCoords(destCoords);
    setDestCoords(originCoords);
  }

  async function handleMapDestinationPick(coords: { lat: number; lon: number }) {
    setDestCoords(coords);
    const label = await publicGeoWeatherService.reverseGeocode(coords.lat, coords.lon);
    setDestination(label);
    if (origin.trim()) {
      void handleCalculateRoute(origin, label, originCoords, coords);
    }
  }

  async function handleUseMyLocation() {
    if (!('geolocation' in navigator)) {
      showToast({ type: 'warning', title: 'GPS unavailable', message: 'Geolocation not supported.' });
      return;
    }
    try {
      const pos = await new Promise<GeolocationPosition>((resolve, reject) => {
        navigator.geolocation.getCurrentPosition(resolve, reject, {
          enableHighAccuracy: true,
          timeout: 8000,
        });
      });
      const coords = { lat: pos.coords.latitude, lon: pos.coords.longitude };
      setOriginCoords(coords);
      const label = await publicGeoWeatherService.reverseGeocode(coords.lat, coords.lon);
      setOrigin(label);
      showToast({ type: 'success', title: 'Origin locked', message: label });
    } catch {
      showToast({
        type: 'error',
        title: 'Location denied',
        message: 'Allow browser location permission or type a starting city manually.',
      });
    }
  }

  async function handleSaveTrip() {
    if (!calculatedRoute) return;
    setIsSaving(true);
    try {
      await addTrip({
        title:
          tripTitle.trim() ||
          `${calculatedRoute.origin.split(',')[0]} to ${calculatedRoute.destination.split(',')[0]}`,
        startLocation: calculatedRoute.origin,
        destination: calculatedRoute.destination,
        distanceKm: Number(calculatedRoute.distanceKm.toFixed(1)),
        estDurationHours: Number((calculatedRoute.estimatedDurationMinutes / 60).toFixed(2)),
        fuelCostEst: Math.round(estimatedFuelCost),
        date: new Date().toISOString().slice(0, 10),
        notes: `Planned on Web via OSRM (${effectiveMileage.toFixed(1)} km/L)`,
      });
      showToast({
        type: 'success',
        title: 'Trip saved to MySQL',
        message: 'Accessible across both MotoBuddy Web & Android.',
      });
    } catch (err) {
      showToast({
        type: 'error',
        title: 'Save trip failed',
        message: err instanceof Error ? err.message : 'Unable to save trip.',
      });
    } finally {
      setIsSaving(false);
    }
  }

  const mapMarkers = useMemo(() => {
    if (!calculatedRoute || calculatedRoute.points.length < 2) return [];
    const first = calculatedRoute.points[0];
    const last = calculatedRoute.points[calculatedRoute.points.length - 1];
    return [
      { id: 'origin', lat: first.lat, lon: first.lon, title: 'Start', subtitle: calculatedRoute.origin, color: '#2ED573' },
      { id: 'dest', lat: last.lat, lon: last.lon, title: 'Destination', subtitle: calculatedRoute.destination, color: '#FF6B00' },
    ];
  }, [calculatedRoute]);

  return (
    <div className="space-y-6">
      <PageHeader
        kicker="MapLibre + OSRM Routing"
        title="Motorcycle Route Planner"
        description="Geocode start and destination points, inspect live OSRM road geometry, calculate exact fuel budgets from your bike telemetry, and sync trips to MySQL."
        actions={
          calculatedRoute && (
            <Link
              to={`${ROUTE_PATHS.tripLive}?origin=${encodeURIComponent(
                calculatedRoute.origin
              )}&destination=${encodeURIComponent(calculatedRoute.destination)}`}
            >
              <Button variant="cyan" size="sm" leftIcon={<Navigation className="w-3.5 h-3.5" />}>
                Launch in Live Ride Tracker
              </Button>
            </Link>
          )
        }
      />

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        {/* Left: Form + Route Summary */}
        <div className="lg:col-span-5 space-y-6">
          <Card>
            <SectionHeader title="Waypoints & Fuel Assumptions" />
            <form
              onSubmit={(e) => {
                e.preventDefault();
                void handleCalculateRoute();
              }}
              className="mt-4 space-y-3.5"
            >
              <div>
                <div className="flex items-center justify-between mb-1.5">
                  <label className="text-xs font-semibold uppercase tracking-wider text-ink-secondary">
                    Origin
                  </label>
                  <button
                    type="button"
                    onClick={() => void handleUseMyLocation()}
                    className="inline-flex items-center gap-1 text-xs font-semibold text-cyan hover:underline cursor-pointer"
                  >
                    <LocateFixed className="w-3.5 h-3.5" />
                    Use GPS
                  </button>
                </div>
                <Input
                  placeholder="City or street address"
                  value={origin}
                  onChange={(e) => {
                    setOrigin(e.target.value);
                    setOriginCoords(null);
                  }}
                  required
                />
              </div>

                <div className="flex items-center justify-between">
                  <label className="text-xs font-semibold uppercase tracking-wider text-ink-secondary">
                    Destination
                  </label>
                  <button
                    type="button"
                    onClick={handleSwapWaypoints}
                    className="inline-flex items-center gap-1 text-xs font-semibold text-ink-muted hover:text-cyan cursor-pointer"
                  >
                    <ArrowUpDown className="w-3.5 h-3.5" />
                    Swap
                  </button>
                </div>
                <Input
                  placeholder="City, mountain pass, or click on map"
                  value={destination}
                  onChange={(e) => {
                    setDestination(e.target.value);
                    setDestCoords(null);
                  }}
                  required
                />

              <div className="grid grid-cols-2 gap-3">
                <Input
                  label="Trip Name (optional)"
                  placeholder="Sunday Dawn Run"
                  value={tripTitle}
                  onChange={(e) => setTripTitle(e.target.value)}
                />
                <Input
                  label="Fuel Price (Rs/L)"
                  type="number"
                  min={1}
                  step="0.5"
                  value={fuelPricePerLiter}
                  onChange={(e) => setFuelPricePerLiter(e.target.value)}
                />
              </div>

              <div className="flex flex-wrap items-center gap-2 pt-1">
                <Button
                  type="submit"
                  variant="primary"
                  isLoading={isCalculating}
                  leftIcon={<Compass className="w-4 h-4" />}
                  fullWidth
                >
                  Calculate Driving Route
                </Button>
                {calculatedRoute && (
                  <Button
                    type="button"
                    variant="secondary"
                    isLoading={isSaving}
                    onClick={() => void handleSaveTrip()}
                    leftIcon={<BookmarkPlus className="w-4 h-4" />}
                    fullWidth
                  >
                    Save Trip to History
                  </Button>
                )}
              </div>
            </form>
          </Card>

          {calculatedRoute && (
            <div className="grid grid-cols-1 sm:grid-cols-3 lg:grid-cols-1 xl:grid-cols-3 gap-3">
              <StatTile
                label="Distance"
                value={formatDistanceUnit(calculatedRoute.distanceKm, preferences, 1)}
                tone="orange"
                icon={<RouteIcon className="w-4 h-4" />}
              />
              <StatTile
                label="Ride Time"
                value={`${Math.round(calculatedRoute.estimatedDurationMinutes)} min`}
                helper={`${(calculatedRoute.estimatedDurationMinutes / 60).toFixed(1)} hrs`}
                tone="cyan"
              />
              <StatTile
                label="Fuel Budget"
                value={`Rs ${Math.round(estimatedFuelCost)}`}
                helper={`@ ${effectiveMileage.toFixed(1)} km/L`}
                tone="success"
                icon={<Fuel className="w-4 h-4" />}
              />
            </div>
          )}
        </div>

        {/* Right: Interactive MapLibre Vector Map + Steps */}
        <div className="lg:col-span-7 space-y-6">
          <div className="space-y-1.5">
            <MotoMapView
              routePoints={calculatedRoute?.points ?? []}
              markers={mapMarkers}
              onMapClick={(coords) => void handleMapDestinationPick(coords)}
              className="h-[380px] lg:h-[430px]"
            />
            <p className="text-[11px] text-ink-muted">
              Tip: Click anywhere on the map to drop a destination pin and calculate its OSRM route.
            </p>
          </div>

          {calculatedRoute && calculatedRoute.steps.length > 0 && (
            <Card>
              <SectionHeader
                title="Turn-by-Turn Directions"
                subtitle={`${calculatedRoute.steps.length} route maneuvers`}
              />
              <div className="mt-3 max-h-[260px] overflow-y-auto divide-y divide-subtle pr-1">
                {calculatedRoute.steps.map((step, idx) => (
                  <div
                    key={`${step.instruction}-${idx}`}
                    className="py-2.5 flex items-center justify-between gap-3 text-xs"
                  >
                    <div className="flex items-center gap-2.5 min-w-0">
                      <Badge tone="neutral">{idx + 1}</Badge>
                      <span className="font-medium text-ink-primary capitalize truncate">
                        {step.instruction}
                      </span>
                    </div>
                    <span className="tabular-nums text-ink-muted shrink-0">
                      {step.distanceMeters >= 1000
                        ? formatDistanceUnit(step.distanceMeters / 1000, preferences, 1)
                        : `${Math.round(step.distanceMeters)} m`}
                    </span>
                  </div>
                ))}
              </div>
            </Card>
          )}
        </div>
      </div>
    </div>
  );
}
