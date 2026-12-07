import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  AlertTriangle,
  Download,
  Flag,
  Gauge,
  Image as ImageIcon,
  Pause,
  Play,
  RotateCcw,
  Save,
  Volume2,
  VolumeX,
} from 'lucide-react';
import { useSearchParams } from 'react-router-dom';
import {
  Badge,
  Button,
  Card,
  PageHeader,
  SectionHeader,
  StatTile,
} from '../../components';
import { MotoMapView } from '../../components/maps';
import { publicGeoWeatherService } from '../../services';
import { useRiderData, useToast } from '../../store';
import type { CalculatedRoute } from '../../types';
import { findBikeEconomy } from '../../utilities/bikeSpecsCatalog';
import {
  analyzeUpcomingCurve,
  bearingDeg,
  buildRideTelemetrySummary,
  buildSpokenCurveWarning,
  downloadGpxFile,
  downloadRideSummaryCardPng,
  formatElapsedTime,
  haversineKm,
  shouldRecordTrackPoint,
  type TrackPoint,
  type UpcomingCurveAlert,
} from '../../utilities/rideTrack';
import { displayBikeTitle, formatDistanceUnit } from '../../utilities/smartGarage';

export function LiveRidePage() {
  const [searchParams] = useSearchParams();
  const { activeBike, preferences, addTrip } = useRiderData();
  const { showToast } = useToast();

  const [plannedRoute, setPlannedRoute] = useState<CalculatedRoute | null>(null);
  const [isTracking, setIsTracking] = useState(false);
  const [isPaused, setIsPaused] = useState(false);
  const [elapsedSeconds, setElapsedSeconds] = useState(0);
  const [distanceKm, setDistanceKm] = useState(0);
  const [currentSpeedKmH, setCurrentSpeedKmH] = useState(0);
  const [maxSpeedKmH, setMaxSpeedKmH] = useState(0);
  const [trackPoints, setTrackPoints] = useState<TrackPoint[]>([]);
  const [riderPos, setRiderPos] = useState<{ lat: number; lon: number; bearingDeg: number } | null>(null);
  const [gpsAccuracyM, setGpsAccuracyM] = useState<number | null>(null);
  const [followCamera, setFollowCamera] = useState(true);
  const [curveAlert, setCurveAlert] = useState<UpcomingCurveAlert | null>(null);
  const [voiceCoachEnabled, setVoiceCoachEnabled] = useState(true);
  const [isSavingTrip, setIsSavingTrip] = useState(false);
  const [geoError, setGeoError] = useState<string | null>(null);

  const watchIdRef = useRef<number | null>(null);
  const lastSpokenCurveIdRef = useRef<string | null>(null);
  const lastRecordedRef = useRef<TrackPoint | undefined>(undefined);
  const isPausedRef = useRef(isPaused);
  isPausedRef.current = isPaused;
  const voiceCoachRef = useRef(voiceCoachEnabled);
  voiceCoachRef.current = voiceCoachEnabled;

  // Load optional route from query params for Corner Coach & map overlay
  useEffect(() => {
    const origin = searchParams.get('origin');
    const dest = searchParams.get('destination');
    if (origin && dest) {
      void publicGeoWeatherService
        .calculateOsrmRoute(origin, dest)
        .then((route) => setPlannedRoute(route))
        .catch(() => {
          // Non-fatal; free-ride tracking still works without planned route
        });
    }
  }, [searchParams]);

  // Stopwatch ticker while actively tracking
  useEffect(() => {
    if (!isTracking || isPaused) return;
    const id = window.setInterval(() => {
      setElapsedSeconds((prev) => prev + 1);
    }, 1000);
    return () => window.clearInterval(id);
  }, [isTracking, isPaused]);

  const stopWatch = useCallback(() => {
    if (watchIdRef.current !== null && 'geolocation' in navigator) {
      navigator.geolocation.clearWatch(watchIdRef.current);
      watchIdRef.current = null;
    }
  }, []);

  useEffect(() => () => stopWatch(), [stopWatch]);

  const evaluateCornerCoach = useCallback(
    (lat: number, lon: number, speedKmH: number) => {
      if (!plannedRoute || plannedRoute.points.length < 4) return;
      if (!(preferences.cornerCoachAlerts ?? true)) return;

      let closestIdx = 0;
      let bestDist = Number.POSITIVE_INFINITY;
      for (let i = 0; i < plannedRoute.points.length; i++) {
        const d = haversineKm(lat, lon, plannedRoute.points[i].lat, plannedRoute.points[i].lon);
        if (d < bestDist) {
          bestDist = d;
          closestIdx = i;
        }
      }
      const alert = analyzeUpcomingCurve(lat, lon, speedKmH, closestIdx, plannedRoute.points);
      setCurveAlert(alert);

      if (alert && alert.id !== lastSpokenCurveIdRef.current && voiceCoachRef.current) {
        lastSpokenCurveIdRef.current = alert.id;
        if ('speechSynthesis' in window) {
          const utterance = new SpeechSynthesisUtterance(
            buildSpokenCurveWarning(alert, preferences.useKm)
          );
          window.speechSynthesis.cancel();
          window.speechSynthesis.speak(utterance);
        }
      }
    },
    [plannedRoute, preferences.cornerCoachAlerts, preferences.useKm]
  );

  function startRide() {
    if (!('geolocation' in navigator)) {
      setGeoError('Browser Geolocation API is unavailable in this environment.');
      return;
    }
    setGeoError(null);
    setIsTracking(true);
    setIsPaused(false);

    stopWatch();
    watchIdRef.current = navigator.geolocation.watchPosition(
      (pos) => {
        const lat = pos.coords.latitude;
        const lon = pos.coords.longitude;
        const accuracy = Number.isFinite(pos.coords.accuracy) ? pos.coords.accuracy : null;
        setGpsAccuracyM(accuracy);

        // Reject severely degraded indoor/cell-tower GPS jumps (> 65m radius)
        if (accuracy !== null && accuracy > 65) {
          setGeoError(`Weak GPS fix (±${Math.round(accuracy)} m). Move outdoors for accurate track telemetry.`);
          return;
        }
        setGeoError(null);

        const rawSpeedKmh =
          pos.coords.speed != null && Number.isFinite(pos.coords.speed)
            ? Math.max(0, Math.round(pos.coords.speed * 3.6))
            : 0;
        const prev = lastRecordedRef.current;
        const computedBearing =
          pos.coords.heading != null && Number.isFinite(pos.coords.heading)
            ? pos.coords.heading
            : prev
              ? bearingDeg(prev.latitude, prev.longitude, lat, lon)
              : 0;

        setRiderPos({ lat, lon, bearingDeg: computedBearing });
        setCurrentSpeedKmH(rawSpeedKmh);
        setMaxSpeedKmH((m) => Math.max(m, rawSpeedKmh));
        evaluateCornerCoach(lat, lon, rawSpeedKmh);

        if (isPausedRef.current) return;
        const now = Date.now();
        if (shouldRecordTrackPoint(prev, lat, lon, now)) {
          if (prev) {
            const deltaKm = haversineKm(prev.latitude, prev.longitude, lat, lon);
            if (deltaKm < 1.5) {
              setDistanceKm((d) => d + deltaKm);
            }
          }
          const point: TrackPoint = {
            latitude: lat,
            longitude: lon,
            altitudeMeters: pos.coords.altitude ?? 0,
            speedKmH: rawSpeedKmh,
            bearingDeg: computedBearing,
            leanAngleDeg: 0,
            timestampMs: now,
          };
          lastRecordedRef.current = point;
          setTrackPoints((arr) => [...arr, point]);
        }
      },
      (err) => {
        setGeoError(err.message || 'Location permission denied or GPS signal lost.');
      },
      { enableHighAccuracy: true, maximumAge: 2000, timeout: 10000 }
    );
  }

  function resetRide() {
    stopWatch();
    setIsTracking(false);
    setIsPaused(false);
    setElapsedSeconds(0);
    setDistanceKm(0);
    setCurrentSpeedKmH(0);
    setMaxSpeedKmH(0);
    setTrackPoints([]);
    setCurveAlert(null);
    setGpsAccuracyM(null);
    lastRecordedRef.current = undefined;
    lastSpokenCurveIdRef.current = null;
  }

  const telemetrySummary = useMemo(
    () => buildRideTelemetrySummary(trackPoints, elapsedSeconds / 60, distanceKm, maxSpeedKmH),
    [trackPoints, elapsedSeconds, distanceKm, maxSpeedKmH]
  );

  function handleExportGpx() {
    if (trackPoints.length === 0) {
      showToast({
        type: 'warning',
        title: 'No GPS track points yet',
        message: 'Start tracking and capture at least 1 GPS point before exporting GPX.',
      });
      return;
    }
    const title =
      plannedRoute?.destination
        ? `Ride to ${plannedRoute.destination}`
        : `MotoBuddy Live Ride ${new Date().toISOString().slice(0, 10)}`;
    const fileName = downloadGpxFile(title, displayBikeTitle(activeBike), telemetrySummary);
    showToast({ type: 'success', title: 'GPX downloaded', message: fileName });
  }

  async function handleExportPngCard() {
    if (elapsedSeconds === 0 && distanceKm === 0 && trackPoints.length === 0) {
      showToast({
        type: 'warning',
        title: 'No ride telemetry yet',
        message: 'Start tracking or cover distance before exporting a PNG summary card.',
      });
      return;
    }
    const title =
      plannedRoute?.destination
        ? `Ride to ${plannedRoute.destination.split(',')[0]}`
        : `MotoBuddy Live Ride`;
    try {
      const fileName = await downloadRideSummaryCardPng({
        tripTitle: title,
        bikeName: displayBikeTitle(activeBike),
        distanceKm,
        elapsedSeconds,
        summary: telemetrySummary,
        useKm: preferences.useKm,
      });
      showToast({ type: 'success', title: 'PNG ride card saved', message: fileName });
    } catch (err) {
      showToast({
        type: 'error',
        title: 'Card export failed',
        message: err instanceof Error ? err.message : 'Unable to generate PNG ride card.',
      });
    }
  }

  async function handleFinishAndSave() {
    stopWatch();
    setIsTracking(false);
    setIsPaused(false);

    if (distanceKm < 0.05 && elapsedSeconds < 10) {
      showToast({
        type: 'info',
        title: 'Ride discarded',
        message: 'Very short session was not saved.',
      });
      return;
    }

    setIsSavingTrip(true);
    try {
      const econ = findBikeEconomy(activeBike?.make ?? '', activeBike?.model ?? '');
      const fuelEst = Math.round((distanceKm / Math.max(1, econ.kmPerLiter)) * 103);
      await addTrip({
        title:
          plannedRoute?.destination
            ? `Live Ride to ${plannedRoute.destination.split(',')[0]}`
            : `Live Track (${new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })})`,
        startLocation: plannedRoute?.origin || 'Live GPS Origin',
        destination: plannedRoute?.destination || 'Live GPS Track',
        distanceKm: Number(distanceKm.toFixed(1)),
        estDurationHours: Number((elapsedSeconds / 3600).toFixed(2)),
        fuelCostEst: fuelEst,
        date: new Date().toISOString().slice(0, 10),
        notes: `Avg ${telemetrySummary.avgSpeedKmH} km/h · Top ${telemetrySummary.maxSpeedKmH} km/h · ${trackPoints.length} GPX points`,
      });
      showToast({
        type: 'success',
        title: 'Live ride saved',
        message: 'Synchronized to your MotoBuddy Trip History.',
      });
    } catch (err) {
      showToast({
        type: 'error',
        title: 'Save ride failed',
        message: err instanceof Error ? err.message : 'Unable to save ride summary.',
      });
    } finally {
      setIsSavingTrip(false);
    }
  }

  const displayedRoutePoints = useMemo(() => {
    if (trackPoints.length >= 2) {
      return trackPoints.map((pt) => ({ lat: pt.latitude, lon: pt.longitude }));
    }
    return plannedRoute?.points ?? [];
  }, [trackPoints, plannedRoute]);

  const displayedSpeed = preferences.useKm
    ? `${currentSpeedKmH} km/h`
    : `${Math.round(currentSpeedKmH * 0.621371)} mph`;

  return (
    <div className="space-y-6">
      <PageHeader
        kicker="Live Cockpit & GPX Telemetry"
        title="Live GPS Ride Tracker"
        description="Real-time browser Geolocation speedometer, Aprilia map marker tracking, OSRM Corner Coach voice warnings, and GPX 1.1 export."
        actions={
          <div className="flex flex-wrap items-center gap-2">
            {gpsAccuracyM !== null && (
              <Badge tone={gpsAccuracyM <= 20 ? 'success' : gpsAccuracyM <= 45 ? 'cyan' : 'warning'}>
                GPS ±{Math.round(gpsAccuracyM)}m
              </Badge>
            )}
            <Button
              variant={followCamera ? 'cyan' : 'secondary'}
              size="sm"
              onClick={() => setFollowCamera((f) => !f)}
            >
              {followCamera ? 'Auto-Follow ON' : 'Free Pan'}
            </Button>
            <Button
              variant="secondary"
              size="sm"
              onClick={() => setVoiceCoachEnabled((v) => !v)}
              leftIcon={voiceCoachEnabled ? <Volume2 className="w-3.5 h-3.5 text-cyan" /> : <VolumeX className="w-3.5 h-3.5" />}
            >
              {voiceCoachEnabled ? 'Corner Voice ON' : 'Corner Voice OFF'}
            </Button>
          </div>
        }
      />

      {geoError && (
        <Card accent="warning" className="flex items-start gap-3">
          <AlertTriangle className="w-5 h-5 text-status-warning shrink-0 mt-0.5" />
          <div className="text-xs text-ink-secondary">
            <p className="font-bold text-ink-primary">GPS Notice</p>
            <p className="mt-0.5">{geoError}</p>
          </div>
        </Card>
      )}

      {curveAlert && (
        <Card accent={curveAlert.isOverspeed ? 'danger' : 'warning'}>
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div className="flex items-center gap-3">
              <Badge tone={curveAlert.isOverspeed ? 'danger' : 'warning'}>
                {curveAlert.severity} {curveAlert.direction}
              </Badge>
              <span className="text-sm font-bold text-ink-primary">
                In {curveAlert.distanceMeters} m · Recommended {curveAlert.recommendedSpeedKmH} km/h
              </span>
            </div>
            <span className="text-xs text-ink-secondary">
              Radius ~{curveAlert.curveRadiusMeters}m ({curveAlert.turnAngleDeg}° sweep)
            </span>
          </div>
        </Card>
      )}

      <div className="grid grid-cols-2 lg:grid-cols-4 gap-4">
        <StatTile label="Live Speed" value={displayedSpeed} tone="cyan" icon={<Gauge className="w-4 h-4" />} />
        <StatTile
          label="Distance Covered"
          value={formatDistanceUnit(distanceKm, preferences, 2)}
          tone="orange"
        />
        <StatTile label="Elapsed Time" value={formatElapsedTime(elapsedSeconds)} tone="neutral" />
        <StatTile
          label="Avg / Top Speed"
          value={`${telemetrySummary.avgSpeedKmH} / ${telemetrySummary.maxSpeedKmH} km/h`}
          helper={`${trackPoints.length} track points`}
          tone="success"
        />
      </div>

      <MotoMapView
        routePoints={displayedRoutePoints}
        riderPosition={riderPos}
        followRider={Boolean(riderPos && isTracking && followCamera)}
        className="h-[400px]"
      />

      <Card>
        <SectionHeader
          title="Ride Controls"
          subtitle="Desktop browsers provide GPS speed/coordinates only; mobile gyro lean angle telemetry requires native Android sensors."
        />
        <div className="mt-4 flex flex-wrap items-center gap-3">
          {!isTracking ? (
            <Button variant="primary" leftIcon={<Play className="w-4 h-4" />} onClick={startRide}>
              Start GPS Ride
            </Button>
          ) : (
            <>
              <Button
                variant="secondary"
                leftIcon={isPaused ? <Play className="w-4 h-4" /> : <Pause className="w-4 h-4" />}
                onClick={() => setIsPaused((p) => !p)}
              >
                {isPaused ? 'Resume Ride' : 'Pause'}
              </Button>
              <Button
                variant="primary"
                leftIcon={<Flag className="w-4 h-4" />}
                isLoading={isSavingTrip}
                onClick={() => void handleFinishAndSave()}
              >
                Finish &amp; Save Trip
              </Button>
            </>
          )}

          {!isTracking && trackPoints.length > 0 && (
            <Button
              variant="primary"
              leftIcon={<Save className="w-4 h-4" />}
              isLoading={isSavingTrip}
              onClick={() => void handleFinishAndSave()}
            >
              Save Track Summary
            </Button>
          )}

          <Button
            variant="cyan"
            leftIcon={<Download className="w-4 h-4" />}
            onClick={handleExportGpx}
            disabled={trackPoints.length === 0}
          >
            Export GPX ({trackPoints.length})
          </Button>

          <Button
            variant="secondary"
            leftIcon={<ImageIcon className="w-4 h-4" />}
            onClick={() => void handleExportPngCard()}
            disabled={elapsedSeconds === 0 && distanceKm === 0 && trackPoints.length === 0}
          >
            Save Ride Card (PNG)
          </Button>

          <Button
            variant="ghost"
            leftIcon={<RotateCcw className="w-4 h-4" />}
            onClick={resetRide}
            disabled={!isTracking && elapsedSeconds === 0 && trackPoints.length === 0}
          >
            Reset
          </Button>
        </div>
      </Card>
    </div>
  );
}
