import { useCallback, useEffect, useMemo, useState } from 'react';
import {
  AlertTriangle,
  Bike,
  Bot,
  CheckCircle2,
  CloudRain,
  Compass,
  Droplets,
  Fuel,
  Gauge,
  MapPin,
  Navigation,
  RefreshCw,
  ShieldAlert,
  ShieldCheck,
  Sparkles,
  Sun,
  Wind,
  Wrench,
} from 'lucide-react';
import { Link } from 'react-router-dom';
import {
  Badge,
  Button,
  Card,
  CardSkeleton,
  DataTable,
  PageHeader,
  SectionHeader,
  StatTile,
} from '../components';
import type { DataColumn } from '../components';
import { ROUTE_PATHS } from '../routes/paths';
import { publicGeoWeatherService } from '../services';
import { useAuth, useRiderData } from '../store';
import type { LiveWeatherReport, Trip } from '../types';
import { findBikeEconomy, findBikeSpec } from '../utilities/bikeSpecsCatalog';
import {
  analyzeFuelEconomy,
  calculateAverageMileage,
  computeDocumentExpiry,
  computePreRideReadiness,
  displayBikeTitle,
  forecastComponentHealth,
  formatDistanceUnit,
  formatOdometerUnit,
} from '../utilities/smartGarage';

const DEFAULT_WEATHER_COORDS = {
  lat: 12.9716,
  lon: 77.5946,
  label: 'Bengaluru (Default)',
};

export function DashboardPage() {
  const { user } = useAuth();
  const {
    activeBike,
    maintenance,
    trips,
    fuelEntries,
    contacts,
    documents,
    preferences,
    isLoading,
    loadError,
    reloadAll,
  } = useRiderData();

  const [weather, setWeather] = useState<LiveWeatherReport | null>(null);
  const [weatherLoading, setWeatherLoading] = useState(false);
  const [weatherError, setWeatherError] = useState<string | null>(null);

  const loadWeather = useCallback(async (useGps: boolean) => {
    setWeatherLoading(true);
    setWeatherError(null);
    try {
      if (useGps && typeof navigator !== 'undefined' && 'geolocation' in navigator) {
        const pos = await new Promise<GeolocationPosition>((resolve, reject) => {
          navigator.geolocation.getCurrentPosition(resolve, reject, {
            enableHighAccuracy: false,
            timeout: 6000,
            maximumAge: 180000,
          });
        });
        const report = await publicGeoWeatherService.fetchLiveWeather(
          pos.coords.latitude,
          pos.coords.longitude,
          'Current GPS Location'
        );
        setWeather(report);
      } else {
        const report = await publicGeoWeatherService.fetchLiveWeather(
          DEFAULT_WEATHER_COORDS.lat,
          DEFAULT_WEATHER_COORDS.lon,
          DEFAULT_WEATHER_COORDS.label
        );
        setWeather(report);
      }
    } catch {
      try {
        const fallback = await publicGeoWeatherService.fetchLiveWeather(
          DEFAULT_WEATHER_COORDS.lat,
          DEFAULT_WEATHER_COORDS.lon,
          DEFAULT_WEATHER_COORDS.label
        );
        setWeather(fallback);
      } catch (err) {
        setWeatherError(
          err instanceof Error ? err.message : 'Unable to reach Open-Meteo weather feed.'
        );
      }
    } finally {
      setWeatherLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadWeather(false);
  }, [loadWeather]);

  const bikeTitle = displayBikeTitle(activeBike);
  const bikeSpec = useMemo(
    () => findBikeSpec(activeBike?.make ?? '', activeBike?.model ?? ''),
    [activeBike]
  );
  const bikeEcon = useMemo(
    () => findBikeEconomy(activeBike?.make ?? '', activeBike?.model ?? ''),
    [activeBike]
  );

  const healthForecasts = useMemo(
    () => forecastComponentHealth(activeBike, maintenance),
    [activeBike, maintenance]
  );
  const fuelReport = useMemo(
    () => analyzeFuelEconomy(fuelEntries, activeBike),
    [fuelEntries, activeBike]
  );
  const avgMileage = useMemo(() => calculateAverageMileage(fuelEntries), [fuelEntries]);

  const totalTripDistanceKm = useMemo(
    () => trips.reduce((sum, trip) => sum + (Number(trip.distanceKm) || 0), 0),
    [trips]
  );
  const warningPartsCount = useMemo(
    () => healthForecasts.filter((f) => f.isWarning).length,
    [healthForecasts]
  );
  const upcomingBillsCount = useMemo(
    () => maintenance.filter((m) => !m.isCompleted).length,
    [maintenance]
  );
  const expiredOrSoonDocs = useMemo(
    () =>
      documents.filter((doc) => {
        const { status } = computeDocumentExpiry(doc.expiryDate);
        return status === 'EXPIRED' || status === 'EXPIRING_SOON';
      }).length,
    [documents]
  );

  const recentTrips = useMemo(() => trips.slice(0, 5), [trips]);

  const preRideReadiness = useMemo(
    () =>
      computePreRideReadiness({
        motorcycle: activeBike,
        maintenance,
        fuelLogs: fuelEntries,
        documents,
        contacts,
      }),
    [activeBike, maintenance, fuelEntries, documents, contacts]
  );

  const tripColumns: DataColumn<Trip>[] = [
    {
      key: 'title',
      header: 'Route',
      render: (trip) => (
        <div className="min-w-0">
          <p className="font-semibold text-ink-primary truncate">{trip.title}</p>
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
        <span className="font-semibold tabular-nums text-ink-primary">
          {formatDistanceUnit(trip.distanceKm, preferences, 1)}
        </span>
      ),
    },
    {
      key: 'duration',
      header: 'Est. Time',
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
        <span className="tabular-nums text-brand font-semibold">
          Rs {Math.round(Number(trip.fuelCostEst) || 0)}
        </span>
      ),
    },
    {
      key: 'date',
      header: 'Date',
      render: (trip) => <span className="text-xs text-ink-secondary">{trip.date || '--'}</span>,
    },
  ];

  const seriesMax = Math.max(
    1,
    ...fuelReport.segmentSeries.map((s) => s.kmPerL),
    bikeEcon.kmPerLiter
  );

  const riderFirstName = (user?.name || user?.email?.split('@')[0] || 'Rider').split(' ')[0];

  return (
    <div className="space-y-6">
      <PageHeader
        kicker="Telemetry Overview"
        title={`Welcome back, ${riderFirstName}`}
        description={
          activeBike
            ? `${bikeTitle} (${activeBike.year}) · ${formatOdometerUnit(activeBike.odometerKm, preferences)} · Spec Tank ${bikeEcon.tankLiters}L`
            : 'Connect or add your motorcycle in My Garage to unlock torque specs, bill lifespans, and fuel forecasts.'
        }
        actions={
          <>
            <Button
              variant="secondary"
              size="sm"
              leftIcon={<RefreshCw className={['w-3.5 h-3.5', isLoading ? 'animate-spin' : ''].join(' ')} />}
              onClick={() => void reloadAll()}
              disabled={isLoading}
            >
              Sync Data
            </Button>
            <Link to={ROUTE_PATHS.tripLive}>
              <Button variant="primary" size="sm" leftIcon={<Navigation className="w-3.5 h-3.5" />}>
                Start Live Ride
              </Button>
            </Link>
          </>
        }
      />

      {loadError && (
        <Card accent="danger" className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
          <div className="flex items-start gap-3">
            <AlertTriangle className="w-5 h-5 text-status-danger shrink-0 mt-0.5" />
            <div>
              <p className="text-sm font-bold text-ink-primary">Unable to sync MotoBuddy API</p>
              <p className="text-xs text-ink-secondary mt-0.5">{loadError}</p>
            </div>
          </div>
          <Button variant="danger" size="sm" onClick={() => void reloadAll()}>
            Retry Sync
          </Button>
        </Card>
      )}

      {/* Top Telemetry KPI Strip */}
      {isLoading && !activeBike && maintenance.length === 0 ? (
        <div className="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-4 gap-4">
          <CardSkeleton lines={2} />
          <CardSkeleton lines={2} />
          <CardSkeleton lines={2} />
          <CardSkeleton lines={2} />
        </div>
      ) : (
        <div className="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-4 gap-4">
          <StatTile
            label="Active Motorcycle"
            value={activeBike ? formatOdometerUnit(activeBike.odometerKm, preferences) : 'No Bike'}
            helper={
              activeBike
                ? `${bikeTitle} · Oil ${bikeSpec.engineOilGrade}`
                : 'Add motorcycle in My Garage'
            }
            tone="orange"
            icon={<Bike className="w-4 h-4" />}
          />
          <StatTile
            label="Measured Economy"
            value={avgMileage > 0 ? `${avgMileage.toFixed(1)} km/L` : `~${bikeEcon.kmPerLiter} km/L`}
            helper={
              avgMileage > 0
                ? fuelReport.hasAnomaly
                  ? `Drop alert (-${fuelReport.dropPercent}% vs baseline)`
                  : `${fuelEntries.length} refuels logged`
                : `Catalog estimate (${fuelEntries.length} refills logged)`
            }
            tone={fuelReport.hasAnomaly ? 'warning' : 'cyan'}
            icon={<Fuel className="w-4 h-4" />}
          />
          <StatTile
            label="Saved Touring Distance"
            value={formatDistanceUnit(totalTripDistanceKm, preferences, 1)}
            helper={`${trips.length} synced route${trips.length === 1 ? '' : 's'}`}
            tone="neutral"
            icon={<Compass className="w-4 h-4" />}
          />
          <StatTile
            label="Service & Alerts"
            value={
              warningPartsCount > 0
                ? `${warningPartsCount} Due Soon`
                : upcomingBillsCount > 0
                  ? `${upcomingBillsCount} Scheduled`
                  : 'All Clear'
            }
            helper={
              expiredOrSoonDocs > 0
                ? `${expiredOrSoonDocs} document(s) expiring/expired`
                : `${maintenance.length} total workshop record(s)`
            }
            tone={warningPartsCount > 0 || expiredOrSoonDocs > 0 ? 'warning' : 'success'}
            icon={<Wrench className="w-4 h-4" />}
          />
        </div>
      )}

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        {/* Left Column: Component Lifespan + Fuel Trend */}
        <div className="lg:col-span-7 space-y-6">
          <Card>
            <SectionHeader
              title="Predictive Component Lifespan"
              subtitle="Calculated from logged completed or upcoming service bills"
              action={
                <Link to={ROUTE_PATHS.serviceHistory}>
                  <Button variant="secondary" size="sm">
                    Service Logbook
                  </Button>
                </Link>
              }
            />

            <div className="mt-4 space-y-3">
              {healthForecasts.map((item) => {
                const barTone = !item.hasBillBasis
                  ? 'bg-divider'
                  : (item.healthPercent ?? 0) <= 15
                    ? 'bg-status-danger'
                    : (item.healthPercent ?? 0) <= 30
                      ? 'bg-status-warning'
                      : (item.healthPercent ?? 0) <= 60
                        ? 'bg-cyan'
                        : 'bg-status-success';

                const badgeTone = !item.hasBillBasis
                  ? 'neutral'
                  : (item.healthPercent ?? 0) <= 15
                    ? 'danger'
                    : (item.healthPercent ?? 0) <= 30
                      ? 'warning'
                      : 'success';

                return (
                  <div
                    key={item.componentName}
                    className="rounded-xl border border-subtle bg-graphite p-3.5 space-y-2"
                  >
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <div>
                        <p className="text-sm font-bold text-ink-primary">{item.componentName}</p>
                        <p className="text-xs text-ink-muted">{item.specHint}</p>
                      </div>
                      <div className="flex items-center gap-2">
                        {item.hasBillBasis && item.remainingKm !== null && (
                          <span className="text-xs font-semibold tabular-nums text-ink-secondary">
                            {formatDistanceUnit(item.remainingKm, preferences, 0)} left (~
                            {item.estimatedDaysLeft}d)
                          </span>
                        )}
                        <Badge tone={badgeTone}>
                          {item.hasBillBasis ? `${item.healthPercent}% · ${item.statusLabel}` : item.statusLabel}
                        </Badge>
                      </div>
                    </div>

                    <div className="h-2 w-full rounded-full bg-carbon overflow-hidden">
                      <div
                        className={['h-full rounded-full transition-all duration-300', barTone].join(' ')}
                        style={{ width: `${item.hasBillBasis ? Math.max(4, item.healthPercent ?? 0) : 0}%` }}
                      />
                    </div>
                    <p className="text-[11px] text-ink-muted">{item.basisDescription}</p>
                  </div>
                );
              })}
            </div>
          </Card>

          <Card accent={fuelReport.hasAnomaly ? 'warning' : 'none'}>
            <SectionHeader
              title="Fuel Efficiency & Anomaly Monitor"
              subtitle={`Catalog baseline: ${bikeEcon.kmPerLiter} km/L (${bikeEcon.tankLiters}L tank)`}
              action={
                <Link to={ROUTE_PATHS.fuel}>
                  <Button variant="secondary" size="sm">
                    Fuel Log
                  </Button>
                </Link>
              }
            />

            <p className="mt-3 text-sm text-ink-secondary leading-relaxed">{fuelReport.summary}</p>

            {fuelReport.hasAnomaly && fuelReport.suggestedSymptomPrompt && (
              <div className="mt-3 rounded-xl border border-status-warning/45 bg-surface-warning p-3 flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
                <div className="flex items-start gap-2.5">
                  <AlertTriangle className="w-4 h-4 text-status-warning shrink-0 mt-0.5" />
                  <p className="text-xs text-ink-primary">
                    Mileage dropped {fuelReport.dropPercent}% vs earlier refills. Run AI Mechanic root-cause diagnostics.
                  </p>
                </div>
                <Link
                  to={`${ROUTE_PATHS.mechanic}?prompt=${encodeURIComponent(fuelReport.suggestedSymptomPrompt)}`}
                >
                  <Button variant="primary" size="sm" leftIcon={<Bot className="w-3.5 h-3.5" />}>
                    Ask AI Mechanic
                  </Button>
                </Link>
              </div>
            )}

            {fuelReport.segmentSeries.length > 0 ? (
              <div className="mt-4 pt-3 border-t border-subtle">
                <div className="flex items-end gap-2 h-28">
                  {fuelReport.segmentSeries.slice(-10).map((seg, idx) => {
                    const heightPct = Math.min(100, Math.max(12, Math.round((seg.kmPerL / seriesMax) * 100)));
                    const isLatestDrop =
                      fuelReport.hasAnomaly && idx === fuelReport.segmentSeries.slice(-10).length - 1;
                    return (
                      <div key={`${seg.label}-${idx}`} className="flex-1 flex flex-col items-center gap-1 min-w-0">
                        <span className="text-[10px] font-bold tabular-nums text-ink-secondary">
                          {seg.kmPerL.toFixed(1)}
                        </span>
                        <div className="w-full h-16 flex items-end justify-center bg-graphite rounded-md px-1 pb-1">
                          <div
                            className={[
                              'w-full rounded-sm transition-all',
                              isLatestDrop ? 'bg-status-warning' : 'bg-cyan',
                            ].join(' ')}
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
                Log at least 2 odometer-spaced refills (15-1500 km apart) to plot your km/L tank trend chart.
              </div>
            )}
          </Card>
        </div>

        {/* Right Column: Pre-Ride Readiness + Live Weather + Quick Operations */}
        <div className="lg:col-span-5 space-y-6">
          <Card
            accent={
              preRideReadiness.scorePercent >= 85
                ? 'success'
                : preRideReadiness.scorePercent >= 60
                  ? 'warning'
                  : 'danger'
            }
          >
            <SectionHeader
              title="Pre-Ride Readiness"
              subtitle={preRideReadiness.gradeLabel}
              action={
                <Badge
                  tone={
                    preRideReadiness.scorePercent >= 85
                      ? 'success'
                      : preRideReadiness.scorePercent >= 60
                        ? 'warning'
                        : 'danger'
                  }
                >
                  {preRideReadiness.scorePercent}%
                </Badge>
              }
            />
            <div className="mt-3 h-2 w-full rounded-full bg-graphite overflow-hidden border border-subtle">
              <div
                className={[
                  'h-full rounded-full transition-all',
                  preRideReadiness.scorePercent >= 85
                    ? 'bg-status-success'
                    : preRideReadiness.scorePercent >= 60
                      ? 'bg-status-warning'
                      : 'bg-status-danger',
                ].join(' ')}
                style={{ width: `${preRideReadiness.scorePercent}%` }}
              />
            </div>
            <div className="mt-4 space-y-2">
              {preRideReadiness.checks.map((chk) => (
                <Link
                  key={chk.label}
                  to={chk.targetRoute}
                  className="flex items-start justify-between gap-2.5 rounded-xl border border-subtle bg-graphite hover:border-brand/50 p-2.5 transition-colors"
                >
                  <div className="flex items-start gap-2">
                    {chk.status === 'pass' ? (
                      <CheckCircle2 className="w-4 h-4 text-status-success shrink-0 mt-0.5" />
                    ) : chk.status === 'warn' ? (
                      <AlertTriangle className="w-4 h-4 text-status-warning shrink-0 mt-0.5" />
                    ) : (
                      <ShieldCheck className="w-4 h-4 text-status-danger shrink-0 mt-0.5" />
                    )}
                    <div>
                      <p className="text-xs font-bold text-ink-primary">{chk.label}</p>
                      <p className="text-[11px] text-ink-muted">{chk.detail}</p>
                    </div>
                  </div>
                  <Badge
                    tone={
                      chk.status === 'pass'
                        ? 'success'
                        : chk.status === 'warn'
                          ? 'warning'
                          : 'danger'
                    }
                  >
                    {chk.status === 'pass' ? 'OK' : chk.status === 'warn' ? 'Check' : 'Fix'}
                  </Badge>
                </Link>
              ))}
            </div>
          </Card>

          <Card accent={weather?.isWetRoadCaution ? 'warning' : 'cyan'}>
            <SectionHeader
              title="Weather & Road Grip"
              subtitle={weather?.locationName || 'Open-Meteo live telemetry'}
              action={
                <Button
                  variant="ghost"
                  size="sm"
                  onClick={() => void loadWeather(true)}
                  disabled={weatherLoading}
                  leftIcon={<MapPin className="w-3.5 h-3.5 text-cyan" />}
                >
                  Use GPS
                </Button>
              }
            />

            {weatherLoading && !weather ? (
              <div className="mt-4 space-y-2.5">
                <div className="h-10 rounded-xl bg-graphite animate-pulse" />
                <div className="h-16 rounded-xl bg-graphite animate-pulse" />
              </div>
            ) : weatherError && !weather ? (
              <div className="mt-4 rounded-xl border border-divider bg-graphite p-4 text-xs text-ink-secondary space-y-2">
                <p>{weatherError}</p>
                <Button variant="secondary" size="sm" onClick={() => void loadWeather(false)}>
                  Retry Weather
                </Button>
              </div>
            ) : weather ? (
              <div className="mt-4 space-y-3">
                <div className="flex items-center justify-between rounded-xl border border-subtle bg-graphite p-4">
                  <div>
                    <p className="text-3xl font-extrabold tabular-nums text-ink-primary">
                      {Math.round(weather.temperature)}°C
                    </p>
                    <p className="text-xs font-semibold text-ink-secondary mt-0.5">
                      {weather.conditionText}
                    </p>
                  </div>
                  <div className="h-11 w-11 rounded-2xl bg-cyan/15 text-cyan flex items-center justify-center">
                    {weather.isWetRoadCaution ? (
                      <CloudRain className="w-6 h-6 text-status-warning" />
                    ) : (
                      <Sun className="w-6 h-6" />
                    )}
                  </div>
                </div>

                <div className="grid grid-cols-3 gap-2.5 text-center">
                  <div className="rounded-xl border border-subtle bg-graphite p-2.5">
                    <Wind className="w-3.5 h-3.5 text-cyan mx-auto mb-1" />
                    <p className="text-xs font-bold tabular-nums text-ink-primary">
                      {Math.round(weather.windSpeed)} km/h
                    </p>
                    <p className="text-[10px] text-ink-muted">Wind</p>
                  </div>
                  <div className="rounded-xl border border-subtle bg-graphite p-2.5">
                    <Droplets className="w-3.5 h-3.5 text-cyan mx-auto mb-1" />
                    <p className="text-xs font-bold tabular-nums text-ink-primary">
                      {weather.rainProbPercentage !== null ? `${weather.rainProbPercentage}%` : `${weather.humidity}% RH`}
                    </p>
                    <p className="text-[10px] text-ink-muted">
                      {weather.rainProbPercentage !== null ? 'Rain Prob' : 'Humidity'}
                    </p>
                  </div>
                  <div className="rounded-xl border border-subtle bg-graphite p-2.5">
                    <Gauge className="w-3.5 h-3.5 text-cyan mx-auto mb-1" />
                    <p className="text-xs font-bold tabular-nums text-ink-primary">
                      {weather.visibilityKm !== null ? `${weather.visibilityKm.toFixed(1)} km` : 'Clear'}
                    </p>
                    <p className="text-[10px] text-ink-muted">Visibility</p>
                  </div>
                </div>

                <Link to={ROUTE_PATHS.weather} className="block">
                  <Button variant="secondary" size="sm" fullWidth>
                    Full Riding Weather Advisories
                  </Button>
                </Link>
              </div>
            ) : null}
          </Card>

          <Card>
            <SectionHeader title="Quick Rider Controls" subtitle="Jump straight into daily tools" />
            <div className="mt-4 grid grid-cols-2 gap-2.5">
              <Link
                to={ROUTE_PATHS.mechanic}
                className="rounded-xl border border-cyan/35 bg-cyan/10 hover:bg-cyan/15 p-3 transition-colors"
              >
                <Bot className="w-4 h-4 text-cyan mb-2" />
                <p className="text-xs font-bold text-ink-primary">AI Mechanic</p>
                <p className="text-[11px] text-ink-muted">16-domain RAG chat</p>
              </Link>
              <Link
                to={ROUTE_PATHS.diagnostics}
                className="rounded-xl border border-brand/35 bg-brand/10 hover:bg-brand/15 p-3 transition-colors"
              >
                <Sparkles className="w-4 h-4 text-brand mb-2" />
                <p className="text-xs font-bold text-ink-primary">AI Diagnostics</p>
                <p className="text-[11px] text-ink-muted">Wear, audio &amp; bills</p>
              </Link>
              <Link
                to={ROUTE_PATHS.tripPlan}
                className="rounded-xl border border-divider bg-graphite hover:bg-elevated p-3 transition-colors"
              >
                <Compass className="w-4 h-4 text-ink-primary mb-2" />
                <p className="text-xs font-bold text-ink-primary">Plan Route</p>
                <p className="text-[11px] text-ink-muted">MapLibre + OSRM</p>
              </Link>
              <Link
                to={ROUTE_PATHS.garage}
                className="rounded-xl border border-divider bg-graphite hover:bg-elevated p-3 transition-colors"
              >
                <Bike className="w-4 h-4 text-brand mb-2" />
                <p className="text-xs font-bold text-ink-primary">My Garage</p>
                <p className="text-[11px] text-ink-muted">40-bike factory specs</p>
              </Link>
              <Link
                to={ROUTE_PATHS.documents}
                className="rounded-xl border border-divider bg-graphite hover:bg-elevated p-3 transition-colors"
              >
                <ShieldAlert className="w-4 h-4 text-status-warning mb-2" />
                <p className="text-xs font-bold text-ink-primary">Documents Vault</p>
                <p className="text-[11px] text-ink-muted">RC, Insurance, PUC</p>
              </Link>
              <Link
                to={ROUTE_PATHS.safety}
                className="rounded-xl border border-status-danger/45 bg-surface-danger/60 hover:bg-surface-danger p-3 transition-colors"
              >
                <ShieldAlert className="w-4 h-4 text-status-danger mb-2" />
                <p className="text-xs font-bold text-ink-primary">Safety &amp; SOS</p>
                <p className="text-[11px] text-ink-muted">112 / 108 &amp; ICE</p>
              </Link>
            </div>
          </Card>
        </div>
      </div>

      {/* Saved Trips Table */}
      <Card>
        <SectionHeader
          title="Recent Synced Trips"
          subtitle="Live routes saved across Android & Web to MySQL"
          action={
            <div className="flex items-center gap-2">
              <Link to={ROUTE_PATHS.tripPlan}>
                <Button variant="primary" size="sm">
                  Plan New Route
                </Button>
              </Link>
              <Link to={ROUTE_PATHS.tripHistory}>
                <Button variant="secondary" size="sm">
                  View All ({trips.length})
                </Button>
              </Link>
            </div>
          }
        />

        <div className="mt-4">
          <DataTable
            columns={tripColumns}
            data={recentTrips}
            rowKey={(trip) => trip.id || `${trip.title}-${trip.date}`}
            isLoading={isLoading && trips.length === 0}
            emptyTitle="No saved trips yet"
            emptyDescription="Plan a route with OSRM or track a live GPS ride to synchronize trips with your MotoBuddy account."
            emptyAction={
              <Link to={ROUTE_PATHS.tripPlan}>
                <Button variant="primary" size="sm">
                  Plan First Route
                </Button>
              </Link>
            }
          />
        </div>
      </Card>
    </div>
  );
}
