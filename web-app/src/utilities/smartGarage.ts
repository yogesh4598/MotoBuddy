import type {
  DocExpiryStatus,
  EmergencyContact,
  FuelEntry,
  MaintenanceRecord,
  Motorcycle,
  RiderPreferences,
  Trip,
  VehicleDocument,
} from '../types';
import { ROUTE_PATHS } from '../routes/paths';
import { findBikeEconomy, findBikeSpec } from './bikeSpecsCatalog';

const ESTIMATED_DAILY_KM = 25;

export interface ComponentHealthForecast {
  componentName: string;
  healthPercent: number | null;
  remainingKm: number | null;
  estimatedDaysLeft: number | null;
  statusLabel: string;
  isWarning: boolean;
  specHint: string;
  hasBillBasis: boolean;
  basisDescription: string;
}

export interface FuelAnomalyReport {
  hasAnomaly: boolean;
  baselineKmPerL: number;
  latestKmPerL: number;
  dropPercent: number;
  summary: string;
  suggestedSymptomPrompt: string;
  segmentSeries: { label: string; kmPerL: number }[];
}

export interface RiderBadge {
  title: string;
  description: string;
  progressText: string;
  isUnlocked: boolean;
  tone: 'orange' | 'cyan' | 'success';
}

export function displayBikeTitle(moto: Motorcycle | null | undefined): string {
  if (!moto) return 'No Motorcycle Added';
  const combined = `${moto.make ?? ''} ${moto.model ?? ''}`.trim();
  return combined || 'No Motorcycle Added';
}

export function formatDistanceUnit(
  km: number,
  prefs?: RiderPreferences | null,
  decimals = 1
): string {
  const useKm = prefs?.useKm ?? true;
  const val = useKm ? km : km * 0.621371;
  return `${val.toFixed(decimals)} ${useKm ? 'km' : 'mi'}`;
}

export function formatOdometerUnit(km: number, prefs?: RiderPreferences | null): string {
  const useKm = prefs?.useKm ?? true;
  const val = useKm ? km : Math.round(km * 0.621371);
  return `${val.toLocaleString()} ${useKm ? 'km' : 'mi'}`;
}

function statusForHealth(health: number): { status: string; warn: boolean } {
  if (health <= 15) return { status: 'Due Immediately', warn: true };
  if (health <= 30) return { status: 'Service Soon', warn: true };
  if (health <= 60) return { status: 'Moderate Wear', warn: false };
  return { status: 'Optimal', warn: false };
}

/**
 * Predictive component lifespan strictly from logged previous (`isCompleted=true`)
 * or upcoming (`isCompleted=false`) service bills, matching SmartGarageIntelligence.kt.
 */
export function forecastComponentHealth(
  motorcycle: Motorcycle | null,
  records: MaintenanceRecord[]
): ComponentHealthForecast[] {
  const currentOdo = Math.max(0, motorcycle?.odometerKm ?? 0);
  const spec = findBikeSpec(motorcycle?.make ?? '', motorcycle?.model ?? '');

  function buildForecast(
    name: string,
    intervalKm: number,
    keywords: string[],
    specHint: string
  ): ComponentHealthForecast {
    const matching = records.filter((rec) => {
      const hay = `${rec.category} ${rec.title} ${rec.notes ?? ''}`.toLowerCase();
      return (
        keywords.some((kw) => hay.includes(kw)) ||
        rec.category.toLowerCase() === 'general service' ||
        rec.title.toLowerCase().includes('multi-point') ||
        rec.title.toLowerCase().includes('periodic service')
      );
    });

    const previousRec = matching
      .filter((r) => r.isCompleted && r.odometerKm >= 0)
      .sort((a, b) => b.odometerKm - a.odometerKm)[0];

    const prevOdoLimit = previousRec ? previousRec.odometerKm : -1;
    const upcomingRec = matching
      .filter((r) => !r.isCompleted && r.odometerKm > 0 && r.odometerKm > prevOdoLimit)
      .sort((a, b) => a.odometerKm - b.odometerKm)[0];

    if (upcomingRec) {
      const remaining = Math.max(0, upcomingRec.odometerKm - currentOdo);
      const health = Math.min(100, Math.max(0, Math.round((remaining / intervalKm) * 100)));
      const daysLeft = remaining === 0 ? 0 : Math.max(1, Math.floor(remaining / ESTIMATED_DAILY_KM));
      const { status, warn } = statusForHealth(health);
      return {
        componentName: name,
        healthPercent: health,
        remainingKm: remaining,
        estimatedDaysLeft: daysLeft,
        statusLabel: status,
        isWarning: warn,
        specHint,
        hasBillBasis: true,
        basisDescription: `Upcoming bill @ ${upcomingRec.odometerKm} km`,
      };
    }

    if (previousRec) {
      const kmUsed = Math.max(0, currentOdo - previousRec.odometerKm);
      const remaining = Math.max(0, intervalKm - kmUsed);
      const health = Math.min(
        100,
        Math.max(0, Math.round(((intervalKm - kmUsed) / intervalKm) * 100))
      );
      const daysLeft = remaining === 0 ? 0 : Math.max(1, Math.floor(remaining / ESTIMATED_DAILY_KM));
      const { status, warn } = statusForHealth(health);
      return {
        componentName: name,
        healthPercent: health,
        remainingKm: remaining,
        estimatedDaysLeft: daysLeft,
        statusLabel: status,
        isWarning: warn,
        specHint,
        hasBillBasis: true,
        basisDescription: `Previous bill @ ${previousRec.odometerKm} km`,
      };
    }

    return {
      componentName: name,
      healthPercent: null,
      remainingKm: null,
      estimatedDaysLeft: null,
      statusLabel: 'No Bill Yet',
      isWarning: false,
      specHint,
      hasBillBasis: false,
      basisDescription: 'Upload previous or upcoming service bill',
    };
  }

  return [
    buildForecast(
      'Engine Oil & Filter',
      spec.oilIntervalKm,
      ['oil', 'engine', 'filter', 'motul', '15w50', '10w40', '10w50', '10w30'],
      `${spec.engineOilGrade} · ${spec.engineOilCapacity}`
    ),
    buildForecast(
      'Drive Chain & Sprocket',
      spec.chainIntervalKm,
      ['chain', 'lube', 'sprocket'],
      `Slack ${spec.chainSlackMm} · Axle ${spec.torqueSpecs[0]?.torqueNm ?? 'check manual'}`
    ),
    buildForecast(
      'Brake Pads & Fluid',
      spec.brakeIntervalKm,
      ['brake', 'pad', 'caliper', 'dot 4', 'dot4', 'rotor'],
      `${spec.brakeFluidType} · Min pad > 1.5 mm`
    ),
    buildForecast(
      'Air Filter & Spark Plug',
      spec.airFilterSparkIntervalKm,
      ['air filter', 'spark', 'intake', 'plug'],
      spec.sparkPlugSpec
    ),
    buildForecast(
      'Tyres & Tread Life',
      spec.tyreIntervalKm,
      ['tyre', 'tire', 'tread', 'wheel'],
      `Cold PSI: ${spec.coldTyrePsiFront}F / ${spec.coldTyrePsiRear}R`
    ),
  ];
}

export function calculateAverageMileage(fuelLogs: FuelEntry[]): number {
  const valid = [...fuelLogs]
    .filter((f) => f.liters > 0.2 && f.odometerKm > 0)
    .sort((a, b) => a.odometerKm - b.odometerKm);
  if (valid.length < 2) return 0;

  let totalDist = 0;
  let totalLiters = 0;
  for (let i = 1; i < valid.length; i++) {
    const d = valid[i].odometerKm - valid[i - 1].odometerKm;
    if (d >= 15 && d <= 1500) {
      totalDist += d;
      totalLiters += valid[i].liters;
    }
  }
  return totalLiters > 0 ? totalDist / totalLiters : 0;
}

export function analyzeFuelEconomy(
  fuelLogs: FuelEntry[],
  motorcycle: Motorcycle | null
): FuelAnomalyReport {
  const valid = [...fuelLogs]
    .filter((f) => f.liters > 0.2 && f.odometerKm > 0)
    .sort((a, b) => a.odometerKm - b.odometerKm);

  const bikeTitle = displayBikeTitle(motorcycle);
  const econ = findBikeEconomy(motorcycle?.make ?? '', motorcycle?.model ?? '');

  if (valid.length < 2) {
    return {
      hasAnomaly: false,
      baselineKmPerL: 0,
      latestKmPerL: 0,
      dropPercent: 0,
      summary: `Not enough refuel history for ${bikeTitle} (spec ~${econ.kmPerLiter} km/L · ${econ.tankLiters}L tank). Log 2+ odometer-spaced refills to monitor real mileage.`,
      suggestedSymptomPrompt: '',
      segmentSeries: [],
    };
  }

  const segments: { label: string; kmPerL: number }[] = [];
  for (let i = 1; i < valid.length; i++) {
    const deltaKm = valid[i].odometerKm - valid[i - 1].odometerKm;
    if (deltaKm >= 15 && deltaKm <= 1500 && valid[i].liters > 0.2) {
      segments.push({
        label: valid[i].date || `${valid[i].odometerKm} km`,
        kmPerL: deltaKm / valid[i].liters,
      });
    }
  }

  if (segments.length < 2) {
    const single = segments[0]?.kmPerL ?? 0;
    return {
      hasAnomaly: false,
      baselineKmPerL: single,
      latestKmPerL: single,
      dropPercent: 0,
      summary:
        single > 0
          ? `Current baseline is ${single.toFixed(1)} km/L. Add one more refuel log to detect efficiency trends.`
          : 'Add odometer-spaced refuel logs so AI can compare consecutive tank efficiency.',
      suggestedSymptomPrompt: '',
      segmentSeries: segments,
    };
  }

  const latest = segments[segments.length - 1].kmPerL;
  const earlier = segments.slice(0, -1);
  const baseline = earlier.reduce((sum, s) => sum + s.kmPerL, 0) / earlier.length;

  if (baseline <= 0) {
    return {
      hasAnomaly: false,
      baselineKmPerL: 0,
      latestKmPerL: latest,
      dropPercent: 0,
      summary: 'Monitoring refuel baseline.',
      suggestedSymptomPrompt: '',
      segmentSeries: segments,
    };
  }

  const dropPct = Math.round(((baseline - latest) / baseline) * 100);
  const spec = findBikeSpec(motorcycle?.make ?? '', motorcycle?.model ?? '');

  if (dropPct >= 15) {
    return {
      hasAnomaly: true,
      baselineKmPerL: baseline,
      latestKmPerL: latest,
      dropPercent: dropPct,
      summary: `Mileage dropped ${dropPct}% (${latest.toFixed(1)} vs ${baseline.toFixed(1)} km/L baseline). Check cold PSI (${spec.coldTyrePsiFront}F/${spec.coldTyrePsiRear}R PSI), chain slack (${spec.chainSlackMm}), air filter, or dragging brake pads.`,
      suggestedSymptomPrompt: `mileage dropped suddenly from ${baseline.toFixed(1)} to ${latest.toFixed(1)} km/L and bike feels choked`,
      segmentSeries: segments,
    };
  }

  return {
    hasAnomaly: false,
    baselineKmPerL: baseline,
    latestKmPerL: latest,
    dropPercent: Math.max(0, dropPct),
    summary: `Fuel efficiency is consistent at ${latest.toFixed(1)} km/L (baseline ${baseline.toFixed(1)} km/L). Combustion & drivetrain drag look normal.`,
    suggestedSymptomPrompt: '',
    segmentSeries: segments,
  };
}

export function computeDocumentExpiry(expiryDate: string): {
  status: DocExpiryStatus;
  daysLeft: number | null;
} {
  const raw = expiryDate.trim();
  if (!raw) return { status: 'NO_DATE', daysLeft: null };

  const parsed = new Date(raw);
  if (Number.isNaN(parsed.getTime())) {
    // Support dd/MM/yyyy or dd-MM-yyyy
    const m = raw.match(/^(\d{1,2})[/-](\d{1,2})[/-](\d{4})$/);
    if (!m) return { status: 'NO_DATE', daysLeft: null };
    const alt = new Date(Number(m[3]), Number(m[2]) - 1, Number(m[1]));
    if (Number.isNaN(alt.getTime())) return { status: 'NO_DATE', daysLeft: null };
    const diff = Math.floor((alt.getTime() - Date.now()) / (1000 * 60 * 60 * 24));
    if (diff < 0) return { status: 'EXPIRED', daysLeft: diff };
    if (diff <= 30) return { status: 'EXPIRING_SOON', daysLeft: diff };
    return { status: 'VALID', daysLeft: diff };
  }

  const diffDays = Math.floor((parsed.getTime() - Date.now()) / (1000 * 60 * 60 * 24));
  if (diffDays < 0) return { status: 'EXPIRED', daysLeft: diffDays };
  if (diffDays <= 30) return { status: 'EXPIRING_SOON', daysLeft: diffDays };
  return { status: 'VALID', daysLeft: diffDays };
}

export function computeRiderBadges(params: {
  motorcycle: Motorcycle | null;
  maintenance: MaintenanceRecord[];
  trips: Trip[];
  fuelLogs: FuelEntry[];
  contacts: EmergencyContact[];
  documents: VehicleDocument[];
  prefs: RiderPreferences;
}): RiderBadge[] {
  const { motorcycle, maintenance, trips, fuelLogs, contacts, documents, prefs } = params;
  const totalTripDistKm = trips.reduce((acc, t) => acc + (t.distanceKm || 0), 0);
  const odoKm = motorcycle?.odometerKm ?? 0;

  return [
    {
      title: 'FIRST WRENCH',
      description: 'Logged at least 1 bike maintenance record',
      progressText: `${maintenance.length}/1 logs`,
      isUnlocked: maintenance.length >= 1,
      tone: 'orange',
    },
    {
      title: 'DIY MECHANIC',
      description: 'Recorded 5+ garage service & repair logs',
      progressText: `${maintenance.length}/5 logs`,
      isUnlocked: maintenance.length >= 5,
      tone: 'cyan',
    },
    {
      title: 'FUEL TRACKER PRO',
      description: 'Logged 3+ tank refills for mileage analytics',
      progressText: `${fuelLogs.length}/3 refuels`,
      isUnlocked: fuelLogs.length >= 3,
      tone: 'success',
    },
    {
      title: 'ROUTE EXPLORER',
      description: `Planned 2+ trips or ${formatDistanceUnit(100, prefs, 0)} touring`,
      progressText: `${trips.length} trips · ${formatDistanceUnit(totalTripDistKm, prefs, 0)}`,
      isUnlocked: trips.length >= 2 || totalTripDistKm >= 100,
      tone: 'orange',
    },
    {
      title: '10K MILESTONE',
      description: `Odometer crossed ${formatOdometerUnit(10000, prefs)}`,
      progressText: formatOdometerUnit(odoKm, prefs),
      isUnlocked: odoKm >= 10000,
      tone: 'cyan',
    },
    {
      title: 'SAFETY PREPARED',
      description: 'Added ICE emergency contact & digital bike docs',
      progressText: `${contacts.length} ICE · ${documents.length} docs`,
      isUnlocked: contacts.length > 0 && documents.length > 0,
      tone: 'success',
    },
  ];
}

export function countActiveRiderAlerts(params: {
  motorcycle: Motorcycle | null;
  maintenance: MaintenanceRecord[];
  fuelLogs: FuelEntry[];
  documents: VehicleDocument[];
  contacts: EmergencyContact[];
}): number {
  const { motorcycle, maintenance, fuelLogs, documents, contacts } = params;
  let count = 0;
  if (!motorcycle) count++;
  count += forecastComponentHealth(motorcycle, maintenance).filter((f) => f.isWarning).length;
  count += maintenance.filter((m) => !m.isCompleted).length;
  if (analyzeFuelEconomy(fuelLogs, motorcycle).hasAnomaly) count++;
  count += documents.filter((d) => {
    const s = computeDocumentExpiry(d.expiryDate).status;
    return s === 'EXPIRED' || s === 'EXPIRING_SOON';
  }).length;
  if (contacts.length === 0) count++;
  return count;
}

export interface PreRideReadinessCheck {
  label: string;
  status: 'pass' | 'warn' | 'fail';
  detail: string;
  targetRoute: string;
}

export interface PreRideReadinessReport {
  scorePercent: number;
  gradeLabel: string;
  checks: PreRideReadinessCheck[];
}

export function computePreRideReadiness(params: {
  motorcycle: Motorcycle | null;
  maintenance: MaintenanceRecord[];
  fuelLogs: FuelEntry[];
  documents: VehicleDocument[];
  contacts: EmergencyContact[];
}): PreRideReadinessReport {
  const { motorcycle, maintenance, fuelLogs, documents, contacts } = params;
  const spec = findBikeSpec(motorcycle?.make ?? '', motorcycle?.model ?? '');
  const forecasts = forecastComponentHealth(motorcycle, maintenance);
  const duePartsCount = forecasts.filter((f) => f.isWarning).length;
  const upcomingCount = maintenance.filter((m) => !m.isCompleted).length;
  const fuelReport = analyzeFuelEconomy(fuelLogs, motorcycle);

  const expiredDocs = documents.filter(
    (doc) => computeDocumentExpiry(doc.expiryDate).status === 'EXPIRED'
  ).length;
  const expiringDocs = documents.filter(
    (doc) => computeDocumentExpiry(doc.expiryDate).status === 'EXPIRING_SOON'
  ).length;

  const checks: PreRideReadinessCheck[] = [
    motorcycle
      ? {
          label: 'Active Bike & Cold PSI',
          status: 'pass',
          detail: `${displayBikeTitle(motorcycle)} · ${spec.coldTyrePsiFront}/${spec.coldTyrePsiRear} PSI`,
          targetRoute: ROUTE_PATHS.garage,
        }
      : {
          label: 'Active Bike & Cold PSI',
          status: 'fail',
          detail: 'Add your motorcycle to unlock torque & PSI specs',
          targetRoute: ROUTE_PATHS.garage,
        },
    duePartsCount > 0 || upcomingCount > 0
      ? {
          label: 'Wear & Scheduled Service',
          status: 'warn',
          detail: `${duePartsCount} wear alert(s) · ${upcomingCount} upcoming bill(s)`,
          targetRoute: ROUTE_PATHS.serviceHistory,
        }
      : maintenance.length === 0
        ? {
            label: 'Wear & Scheduled Service',
            status: 'warn',
            detail: 'Log a baseline service bill to calibrate part wear',
            targetRoute: ROUTE_PATHS.serviceHistory,
          }
        : {
            label: 'Wear & Scheduled Service',
            status: 'pass',
            detail: 'All tracked components clear within service intervals',
            targetRoute: ROUTE_PATHS.garage,
          },
    fuelReport.hasAnomaly
      ? {
          label: 'Fuel Economy Trend',
          status: 'warn',
          detail: `-${fuelReport.dropPercent}% efficiency drop (${fuelReport.latestKmPerL.toFixed(1)} km/L)`,
          targetRoute: ROUTE_PATHS.fuel,
        }
      : fuelLogs.length >= 2
        ? {
            label: 'Fuel Economy Trend',
            status: 'pass',
            detail:
              fuelReport.latestKmPerL > 0
                ? `${fuelReport.latestKmPerL.toFixed(1)} km/L latest · no drop anomaly`
                : 'Tank logs synced · awaiting distance spacing',
            targetRoute: ROUTE_PATHS.fuel,
          }
        : {
            label: 'Fuel Economy Trend',
            status: 'warn',
            detail: 'Log 2+ odometer refills to track real km/L trends',
            targetRoute: ROUTE_PATHS.fuel,
          },
    documents.length === 0
      ? {
          label: 'RC, Insurance & PUC Docs',
          status: 'fail',
          detail: 'No vehicle documents stored yet',
          targetRoute: ROUTE_PATHS.documents,
        }
      : expiredDocs > 0
        ? {
            label: 'RC, Insurance & PUC Docs',
            status: 'fail',
            detail: `${expiredDocs} expired document(s) require renewal`,
            targetRoute: ROUTE_PATHS.documents,
          }
        : expiringDocs > 0
          ? {
              label: 'RC, Insurance & PUC Docs',
              status: 'warn',
              detail: `${expiringDocs} document(s) expiring within 30 days`,
              targetRoute: ROUTE_PATHS.documents,
            }
          : {
              label: 'RC, Insurance & PUC Docs',
              status: 'pass',
              detail: `${documents.length} document(s) valid`,
              targetRoute: ROUTE_PATHS.documents,
            },
    contacts.length > 0
      ? {
          label: 'Emergency ICE Contacts',
          status: 'pass',
          detail: `${contacts.length} ICE contact(s) synced for SOS`,
          targetRoute: ROUTE_PATHS.safety,
        }
      : {
          label: 'Emergency ICE Contacts',
          status: 'fail',
          detail: 'Add at least 1 ICE contact before touring',
          targetRoute: ROUTE_PATHS.safety,
        },
  ];

  const totalPoints = checks.reduce(
    (sum, item) => sum + (item.status === 'pass' ? 20 : item.status === 'warn' ? 10 : 0),
    0
  );
  const gradeLabel =
    totalPoints >= 85
      ? 'Track & Tour Ready'
      : totalPoints >= 60
        ? 'Needs Attention'
        : 'Incomplete Prep';

  return {
    scorePercent: totalPoints,
    gradeLabel,
    checks,
  };
}
