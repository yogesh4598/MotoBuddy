export interface TrackPoint {
  latitude: number;
  longitude: number;
  altitudeMeters: number;
  speedKmH: number;
  bearingDeg: number;
  leanAngleDeg: number;
  timestampMs: number;
}

export interface RideTelemetrySummary {
  maxLeftLeanDeg: number;
  maxRightLeanDeg: number;
  elevationGainMeters: number;
  minAltitudeMeters: number;
  maxAltitudeMeters: number;
  avgSpeedKmH: number;
  maxSpeedKmH: number;
  trackPoints: TrackPoint[];
}

export type CurveSeverity = 'MODERATE' | 'SHARP' | 'HAIRPIN';
export type CurveDirection = 'LEFT' | 'RIGHT';

export interface UpcomingCurveAlert {
  id: string;
  severity: CurveSeverity;
  direction: CurveDirection;
  distanceMeters: number;
  recommendedSpeedKmH: number;
  curveRadiusMeters: number;
  turnAngleDeg: number;
  apexLat: number;
  apexLon: number;
  isOverspeed: boolean;
}

export function haversineKm(lat1: number, lon1: number, lat2: number, lon2: number): number {
  const toRad = (deg: number) => (deg * Math.PI) / 180;
  const r = 6371;
  const dLat = toRad(lat2 - lat1);
  const dLon = toRad(lon2 - lon1);
  const a =
    Math.sin(dLat / 2) ** 2 +
    Math.cos(toRad(lat1)) * Math.cos(toRad(lat2)) * Math.sin(dLon / 2) ** 2;
  return r * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
}

export function shouldRecordTrackPoint(
  lastPoint: TrackPoint | undefined,
  lat: number,
  lon: number,
  nowMs: number
): boolean {
  if (!lastPoint) return true;
  const movedMeters = haversineKm(lastPoint.latitude, lastPoint.longitude, lat, lon) * 1000;
  const elapsedMs = nowMs - lastPoint.timestampMs;
  return movedMeters >= 12 || elapsedMs >= 5000;
}

export function formatElapsedTime(totalSeconds: number): string {
  const safe = Math.max(0, Math.floor(totalSeconds));
  const hours = Math.floor(safe / 3600);
  const mins = Math.floor((safe % 3600) / 60);
  const secs = safe % 60;
  const pad = (n: number) => String(n).padStart(2, '0');
  return hours > 0 ? `${hours}:${pad(mins)}:${pad(secs)}` : `${pad(mins)}:${pad(secs)}`;
}

export function buildRideTelemetrySummary(
  points: TrackPoint[],
  durationMins: number,
  distanceKm: number,
  fallbackMaxSpeedKmH = 0
): RideTelemetrySummary {
  if (points.length === 0) {
    const avg = durationMins > 0 ? Math.round(distanceKm / (durationMins / 60)) : 0;
    return {
      maxLeftLeanDeg: 0,
      maxRightLeanDeg: 0,
      elevationGainMeters: 0,
      minAltitudeMeters: 0,
      maxAltitudeMeters: 0,
      avgSpeedKmH: avg,
      maxSpeedKmH: fallbackMaxSpeedKmH,
      trackPoints: [],
    };
  }

  let minAlt = Number.POSITIVE_INFINITY;
  let maxAlt = Number.NEGATIVE_INFINITY;
  let elevGain = 0;
  let maxSpeed = fallbackMaxSpeedKmH;
  let speedSum = 0;
  let speedCount = 0;
  let maxLeft = 0;
  let maxRight = 0;
  let prevAlt: number | null = null;

  for (const pt of points) {
    if (pt.altitudeMeters !== 0) {
      minAlt = Math.min(minAlt, pt.altitudeMeters);
      maxAlt = Math.max(maxAlt, pt.altitudeMeters);
      if (prevAlt !== null) {
        const climb = pt.altitudeMeters - prevAlt;
        if (climb > 1.5 && climb < 60) elevGain += climb;
      }
      prevAlt = pt.altitudeMeters;
    }
    if (pt.speedKmH > maxSpeed) maxSpeed = pt.speedKmH;
    if (pt.speedKmH >= 2) {
      speedSum += pt.speedKmH;
      speedCount++;
    }
    if (pt.leanAngleDeg < 0) maxLeft = Math.max(maxLeft, Math.abs(pt.leanAngleDeg));
    else if (pt.leanAngleDeg > 0) maxRight = Math.max(maxRight, pt.leanAngleDeg);
  }

  const computedAvg =
    durationMins > 0.05 && distanceKm > 0.05
      ? Math.round(distanceKm / (durationMins / 60))
      : speedCount > 0
        ? Math.round(speedSum / speedCount)
        : 0;

  return {
    maxLeftLeanDeg: Math.round(maxLeft * 10) / 10,
    maxRightLeanDeg: Math.round(maxRight * 10) / 10,
    elevationGainMeters: Math.round(elevGain),
    minAltitudeMeters: Number.isFinite(minAlt) ? Math.round(minAlt) : 0,
    maxAltitudeMeters: Number.isFinite(maxAlt) ? Math.round(maxAlt) : 0,
    avgSpeedKmH: computedAvg,
    maxSpeedKmH: Math.round(maxSpeed),
    trackPoints: points,
  };
}

function escapeXml(raw: string): string {
  return raw
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&apos;');
}

export function buildGpxXml(
  tripTitle: string,
  bikeName: string,
  summary: RideTelemetrySummary
): string {
  const firstTs = summary.trackPoints[0]?.timestampMs ?? Date.now();
  const lines: string[] = [
    '<?xml version="1.0" encoding="UTF-8"?>',
    '<gpx version="1.1" creator="MotoBuddy Web" xmlns="http://www.topografix.com/GPX/1/1">',
    '  <metadata>',
    `    <name>${escapeXml(tripTitle)}</name>`,
    `    <desc>${escapeXml(
      `Bike: ${bikeName} | Max Left: ${summary.maxLeftLeanDeg} deg | Max Right: ${summary.maxRightLeanDeg} deg | Elev Gain: +${summary.elevationGainMeters} m`
    )}</desc>`,
    `    <time>${new Date(firstTs).toISOString()}</time>`,
    '  </metadata>',
    '  <trk>',
    `    <name>${escapeXml(tripTitle)}</name>`,
    '    <trkseg>',
  ];

  for (const pt of summary.trackPoints) {
    lines.push(
      `      <trkpt lat="${pt.latitude.toFixed(6)}" lon="${pt.longitude.toFixed(6)}">`,
      `        <ele>${pt.altitudeMeters.toFixed(1)}</ele>`,
      `        <time>${new Date(pt.timestampMs).toISOString()}</time>`,
      `        <extensions><speed_kmh>${pt.speedKmH.toFixed(1)}</speed_kmh><lean_deg>${pt.leanAngleDeg.toFixed(1)}</lean_deg></extensions>`,
      '      </trkpt>'
    );
  }

  lines.push('    </trkseg>', '  </trk>', '</gpx>');
  return lines.join('\n');
}

export function downloadGpxFile(
  tripTitle: string,
  bikeName: string,
  summary: RideTelemetrySummary
): string {
  const xml = buildGpxXml(tripTitle, bikeName, summary);
  const safeSlug =
    tripTitle
      .toLowerCase()
      .replace(/[^a-z0-9]+/g, '-')
      .replace(/(^-|-$)/g, '') || 'motobuddy-ride';
  const fileName = `${safeSlug}-${new Date().toISOString().slice(0, 10)}.gpx`;
  const blob = new Blob([xml], { type: 'application/gpx+xml' });
  const url = URL.createObjectURL(blob);
  const anchor = document.createElement('a');
  anchor.href = url;
  anchor.download = fileName;
  document.body.appendChild(anchor);
  anchor.click();
  document.body.removeChild(anchor);
  URL.revokeObjectURL(url);
  return fileName;
}

// Corner Coach curvature evaluation along OSRM route points (CornerCoachEngine.kt port)
const toRad = (d: number) => (d * Math.PI) / 180;
const toDeg = (r: number) => (r * 180) / Math.PI;

export function bearingDeg(lat1: number, lon1: number, lat2: number, lon2: number): number {
  const phi1 = toRad(lat1);
  const phi2 = toRad(lat2);
  const dLon = toRad(lon2 - lon1);
  const y = Math.sin(dLon) * Math.cos(phi2);
  const x = Math.cos(phi1) * Math.sin(phi2) - Math.sin(phi1) * Math.cos(phi2) * Math.cos(dLon);
  return (toDeg(Math.atan2(y, x)) + 360) % 360;
}

function normalizeSignedAngle(angleDeg: number): number {
  let a = angleDeg % 360;
  if (a > 180) a -= 360;
  if (a <= -180) a += 360;
  return a;
}

function findIndexAtOffset(cumDist: number[], centerIdx: number, deltaM: number): number | null {
  const target = cumDist[centerIdx] + deltaM;
  if (deltaM < 0) {
    if (centerIdx === 0) return null;
    let idx = centerIdx - 1;
    while (idx > 0 && cumDist[idx] > target) idx--;
    return idx;
  }
  if (centerIdx >= cumDist.length - 1) return null;
  let idx = centerIdx + 1;
  while (idx < cumDist.length - 1 && cumDist[idx] < target) idx++;
  return idx;
}

function mengerCurvatureRadiusMeters(
  a: { lat: number; lon: number },
  b: { lat: number; lon: number },
  c: { lat: number; lon: number }
): number {
  const mPerDegLat = 111132;
  const mPerDegLon = 111320 * Math.max(0.1, Math.cos(toRad(b.lat)));
  const ax = (a.lon - b.lon) * mPerDegLon;
  const ay = (a.lat - b.lat) * mPerDegLat;
  const cx = (c.lon - b.lon) * mPerDegLon;
  const cy = (c.lat - b.lat) * mPerDegLat;
  const lenAB = Math.hypot(ax, ay);
  const lenBC = Math.hypot(cx, cy);
  const lenAC = Math.hypot(cx - ax, cy - ay);
  const cross = Math.abs(ax * cy - ay * cx);
  if (cross < 1e-3 || lenAB < 5 || lenBC < 5 || lenAC < 5) return Number.POSITIVE_INFINITY;
  return (lenAB * lenBC * lenAC) / (2 * cross);
}

export function analyzeUpcomingCurve(
  riderLat: number,
  riderLon: number,
  currentSpeedKmH: number,
  riderPolyIndex: number,
  routePoints: { lat: number; lon: number }[]
): UpcomingCurveAlert | null {
  if (routePoints.length < 4) return null;
  const safeIdx = Math.max(0, Math.min(riderPolyIndex, routePoints.length - 2));
  const cumDist = new Array<number>(routePoints.length).fill(0);
  for (let i = 1; i < routePoints.length; i++) {
    cumDist[i] =
      cumDist[i - 1] +
      haversineKm(
        routePoints[i - 1].lat,
        routePoints[i - 1].lon,
        routePoints[i].lat,
        routePoints[i].lon
      ) *
        1000;
  }

  const riderOffsetM = cumDist[safeIdx];
  const distToStartM =
    haversineKm(riderLat, riderLon, routePoints[safeIdx].lat, routePoints[safeIdx].lon) * 1000;

  let best: UpcomingCurveAlert | null = null;
  let bestScore = Number.NEGATIVE_INFINITY;

  for (let i = safeIdx + 1; i < routePoints.length - 1; i++) {
    const distAheadM = cumDist[i] - riderOffsetM + distToStartM;
    if (distAheadM < 18) continue;
    if (distAheadM > 400) break;

    const prevIdx = findIndexAtOffset(cumDist, i, -28);
    const nextIdx = findIndexAtOffset(cumDist, i, 28);
    if (prevIdx === null || nextIdx === null) continue;

    const prevAnchor = routePoints[prevIdx];
    const nextAnchor = routePoints[nextIdx];
    const apex = routePoints[i];
    const inB = bearingDeg(prevAnchor.lat, prevAnchor.lon, apex.lat, apex.lon);
    const outB = bearingDeg(apex.lat, apex.lon, nextAnchor.lat, nextAnchor.lon);
    const signedTurn = normalizeSignedAngle(outB - inB);
    const absTurn = Math.abs(signedTurn);

    const wStart = findIndexAtOffset(cumDist, i, -55) ?? prevIdx;
    const wEnd = findIndexAtOffset(cumDist, i, 55) ?? nextIdx;
    let prevBearing: number | null = null;
    let cumSweep = 0;
    for (let k = wStart; k < wEnd; k++) {
      const d = haversineKm(routePoints[k].lat, routePoints[k].lon, routePoints[k + 1].lat, routePoints[k + 1].lon) * 1000;
      if (d < 1.5) continue;
      const b = bearingDeg(routePoints[k].lat, routePoints[k].lon, routePoints[k + 1].lat, routePoints[k + 1].lon);
      if (prevBearing !== null) cumSweep += normalizeSignedAngle(b - prevBearing);
      prevBearing = b;
    }

    const sweep = Math.max(absTurn, Math.abs(cumSweep));
    if (sweep < 40) continue;

    const radiusM = mengerCurvatureRadiusMeters(prevAnchor, apex, nextAnchor);
    if (!Number.isFinite(radiusM) || radiusM > 145) continue;

    const direction: CurveDirection =
      (Math.abs(cumSweep) >= absTurn && Math.abs(cumSweep) > 1 ? cumSweep : signedTurn) >= 0
        ? 'RIGHT'
        : 'LEFT';

    const severity: CurveSeverity =
      sweep >= 115 || (radiusM <= 34 && sweep >= 78)
        ? 'HAIRPIN'
        : sweep >= 68 || (radiusM <= 72 && sweep >= 48)
          ? 'SHARP'
          : 'MODERATE';

    const physicsKmH = 3.6 * Math.sqrt(0.36 * 9.81 * Math.max(10, radiusM));
    const capKmH = severity === 'HAIRPIN' ? 35 : severity === 'SHARP' ? 55 : 75;
    const rec = Math.min(75, Math.max(20, Math.round(Math.min(capKmH, Math.max(22, physicsKmH)) / 5) * 5));

    const weight = severity === 'HAIRPIN' ? 3 : severity === 'SHARP' ? 2 : 1;
    const score = weight * 100 - distAheadM * 0.45;
    if (score > bestScore) {
      bestScore = score;
      best = {
        id: `${severity}_${apex.lat.toFixed(4)}_${apex.lon.toFixed(4)}`,
        severity,
        direction,
        distanceMeters: Math.max(10, Math.round(distAheadM / 10) * 10),
        recommendedSpeedKmH: rec,
        curveRadiusMeters: Math.round(radiusM),
        turnAngleDeg: Math.round(sweep),
        apexLat: apex.lat,
        apexLon: apex.lon,
        isOverspeed: currentSpeedKmH > rec + 5,
      };
    }
  }
  return best;
}

export function buildSpokenCurveWarning(alert: UpcomingCurveAlert, useKm = true): string {
  const dir = alert.direction.toLowerCase();
  const kind =
    alert.severity === 'HAIRPIN'
      ? `Sharp hairpin ${dir}`
      : alert.severity === 'SHARP'
        ? `Tight ${dir} bend`
        : `Sharp curve ${dir}`;
  const distStr = useKm
    ? `${alert.distanceMeters} meters`
    : `${Math.max(50, Math.round((alert.distanceMeters * 3.28084) / 50) * 50)} feet`;
  const speedStr = useKm
    ? `${alert.recommendedSpeedKmH} kilometers per hour`
    : `${Math.max(15, Math.round((alert.recommendedSpeedKmH * 0.621371) / 5) * 5)} miles per hour`;
  return `${alert.isOverspeed ? 'Slow down. ' : ''}${kind} in ${distStr}. Recommended speed ${speedStr}.`;
}

export interface RideCardMetrics {
  title: string;
  bikeName: string;
  dateLabel: string;
  distanceLabel: string;
  durationLabel: string;
  topSpeedLabel: string;
  avgSpeedLabel: string;
  elevationGainLabel: string;
  gpsPointsLabel: string;
}

export function buildRideCardMetrics(params: {
  tripTitle: string;
  bikeName: string;
  distanceKm: number;
  elapsedSeconds: number;
  summary: RideTelemetrySummary;
  useKm?: boolean;
  dateLabel?: string;
}): RideCardMetrics {
  const { tripTitle, bikeName, distanceKm, elapsedSeconds, summary, useKm = true, dateLabel } = params;
  const distFactor = useKm ? 1 : 0.621371;
  const distUnit = useKm ? 'km' : 'mi';
  const speedUnit = useKm ? 'km/h' : 'mph';
  const safeDist = Math.max(0, distanceKm) * distFactor;
  const safeAvg = Math.round(summary.avgSpeedKmH * distFactor);
  const safeMax = Math.round(summary.maxSpeedKmH * distFactor);

  return {
    title: tripTitle.trim() || 'MotoBuddy Live Ride',
    bikeName: bikeName.trim() || 'MotoBuddy Motorcycle',
    dateLabel: dateLabel || new Date().toISOString().slice(0, 10),
    distanceLabel: `${safeDist.toFixed(1)} ${distUnit}`,
    durationLabel: formatElapsedTime(elapsedSeconds),
    topSpeedLabel: `${safeMax} ${speedUnit}`,
    avgSpeedLabel: `${safeAvg} ${speedUnit}`,
    elevationGainLabel: `+${summary.elevationGainMeters} m`,
    gpsPointsLabel: `${summary.trackPoints.length}`,
  };
}

function drawRoundedRect(
  ctx: CanvasRenderingContext2D,
  x: number,
  y: number,
  w: number,
  h: number,
  r: number
) {
  ctx.beginPath();
  ctx.moveTo(x + r, y);
  ctx.lineTo(x + w - r, y);
  ctx.quadraticCurveTo(x + w, y, x + w, y + r);
  ctx.lineTo(x + w, y + h - r);
  ctx.quadraticCurveTo(x + w, y + h, x + w - r, y + h);
  ctx.lineTo(x + r, y + h);
  ctx.quadraticCurveTo(x, y + h, x, y + h - r);
  ctx.lineTo(x, y + r);
  ctx.quadraticCurveTo(x, y, x + r, y);
  ctx.closePath();
}

export async function downloadRideSummaryCardPng(params: {
  tripTitle: string;
  bikeName: string;
  distanceKm: number;
  elapsedSeconds: number;
  summary: RideTelemetrySummary;
  useKm?: boolean;
}): Promise<string> {
  const metrics = buildRideCardMetrics(params);
  const canvas = document.createElement('canvas');
  canvas.width = 1080;
  canvas.height = 720;
  const ctx = canvas.getContext('2d');
  if (!ctx) {
    throw new Error('2D canvas unavailable in this browser.');
  }

  // Deep obsidian telemetry backdrop
  ctx.fillStyle = '#080A0E';
  ctx.fillRect(0, 0, canvas.width, canvas.height);

  // Corner glow accents
  const orangeGlow = ctx.createRadialGradient(960, 80, 10, 960, 80, 420);
  orangeGlow.addColorStop(0, 'rgba(255, 107, 0, 0.22)');
  orangeGlow.addColorStop(1, 'rgba(255, 107, 0, 0)');
  ctx.fillStyle = orangeGlow;
  ctx.fillRect(0, 0, canvas.width, canvas.height);

  const cyanGlow = ctx.createRadialGradient(140, 620, 10, 140, 620, 420);
  cyanGlow.addColorStop(0, 'rgba(0, 212, 255, 0.16)');
  cyanGlow.addColorStop(1, 'rgba(0, 212, 255, 0)');
  ctx.fillStyle = cyanGlow;
  ctx.fillRect(0, 0, canvas.width, canvas.height);

  // Outer frame border
  ctx.strokeStyle = '#263042';
  ctx.lineWidth = 2;
  drawRoundedRect(ctx, 24, 24, canvas.width - 48, canvas.height - 48, 24);
  ctx.stroke();

  // Header brand badge
  ctx.fillStyle = 'rgba(255, 107, 0, 0.18)';
  drawRoundedRect(ctx, 56, 54, 268, 36, 10);
  ctx.fill();
  ctx.strokeStyle = 'rgba(255, 107, 0, 0.6)';
  ctx.lineWidth = 1.2;
  ctx.stroke();

  ctx.fillStyle = '#FF6B00';
  ctx.font = '700 15px system-ui, -apple-system, sans-serif';
  ctx.fillText('MOTOBUDDY // RIDE SUMMARY', 74, 77);

  ctx.fillStyle = '#9BA3B4';
  ctx.font = '600 16px system-ui, -apple-system, sans-serif';
  ctx.textAlign = 'right';
  ctx.fillText(`${metrics.bikeName}  |  ${metrics.dateLabel}`, 1024, 77);
  ctx.textAlign = 'left';

  // Route title
  ctx.fillStyle = '#F5F7FA';
  ctx.font = '800 32px system-ui, -apple-system, sans-serif';
  ctx.fillText(metrics.title.slice(0, 44), 56, 134);

  // Left box: GPS polyline preview
  const mapX = 56;
  const mapY = 164;
  const mapW = 510;
  const mapH = 440;
  ctx.fillStyle = '#0D1119';
  drawRoundedRect(ctx, mapX, mapY, mapW, mapH, 18);
  ctx.fill();
  ctx.strokeStyle = '#1E2736';
  ctx.lineWidth = 1.5;
  ctx.stroke();

  // Subtle coordinate grid inside trace card
  ctx.strokeStyle = 'rgba(255, 255, 255, 0.04)';
  ctx.lineWidth = 1;
  for (let gx = mapX + 48; gx < mapX + mapW; gx += 48) {
    ctx.beginPath();
    ctx.moveTo(gx, mapY);
    ctx.lineTo(gx, mapY + mapH);
    ctx.stroke();
  }
  for (let gy = mapY + 48; gy < mapY + mapH; gy += 48) {
    ctx.beginPath();
    ctx.moveTo(mapX, gy);
    ctx.lineTo(mapX + mapW, gy);
    ctx.stroke();
  }

  const pts = params.summary.trackPoints;
  if (pts.length >= 2) {
    let minLat = Infinity;
    let maxLat = -Infinity;
    let minLon = Infinity;
    let maxLon = -Infinity;
    for (const pt of pts) {
      if (pt.latitude < minLat) minLat = pt.latitude;
      if (pt.latitude > maxLat) maxLat = pt.latitude;
      if (pt.longitude < minLon) minLon = pt.longitude;
      if (pt.longitude > maxLon) maxLon = pt.longitude;
    }
    const latSpan = Math.max(0.0005, maxLat - minLat);
    const lonSpan = Math.max(0.0005, maxLon - minLon);
    const pad = 48;
    const innerW = mapW - pad * 2;
    const innerH = mapH - pad * 2;
    const scale = Math.min(innerW / lonSpan, innerH / latSpan);
    const offsetX = mapX + pad + (innerW - lonSpan * scale) / 2;
    const bottomPad = pad + (innerH - latSpan * scale) / 2;

    const project = (pt: TrackPoint) => ({
      x: offsetX + (pt.longitude - minLon) * scale,
      y: mapY + mapH - (bottomPad + (pt.latitude - minLat) * scale),
    });

    const gradient = ctx.createLinearGradient(mapX, mapY + mapH, mapX + mapW, mapY);
    gradient.addColorStop(0, '#00D4FF');
    gradient.addColorStop(1, '#FF6B00');

    ctx.lineCap = 'round';
    ctx.lineJoin = 'round';
    ctx.strokeStyle = 'rgba(0, 212, 255, 0.28)';
    ctx.lineWidth = 10;
    ctx.beginPath();
    pts.forEach((pt, idx) => {
      const p = project(pt);
      if (idx === 0) ctx.moveTo(p.x, p.y);
      else ctx.lineTo(p.x, p.y);
    });
    ctx.stroke();

    ctx.strokeStyle = gradient;
    ctx.lineWidth = 4.5;
    ctx.stroke();

    const startP = project(pts[0]);
    const endP = project(pts[pts.length - 1]);
    ctx.fillStyle = '#2ED573';
    ctx.beginPath();
    ctx.arc(startP.x, startP.y, 7, 0, Math.PI * 2);
    ctx.fill();

    ctx.fillStyle = '#FF6B00';
    ctx.beginPath();
    ctx.arc(endP.x, endP.y, 8, 0, Math.PI * 2);
    ctx.fill();
    ctx.strokeStyle = '#FFFFFF';
    ctx.lineWidth = 2;
    ctx.stroke();
  } else {
    ctx.fillStyle = '#6D7688';
    ctx.font = '600 18px system-ui, -apple-system, sans-serif';
    ctx.textAlign = 'center';
    ctx.fillText('GPS Track Trace Unavailable', mapX + mapW / 2, mapY + mapH / 2);
    ctx.textAlign = 'left';
  }

  // Right column 2x3 metric tiles
  const cards = [
    { label: 'DISTANCE', value: metrics.distanceLabel, color: '#FF6B00' },
    { label: 'DURATION', value: metrics.durationLabel, color: '#F5F7FA' },
    { label: 'TOP SPEED', value: metrics.topSpeedLabel, color: '#00D4FF' },
    { label: 'AVG SPEED', value: metrics.avgSpeedLabel, color: '#2ED573' },
    { label: 'ELEVATION GAIN', value: metrics.elevationGainLabel, color: '#FFB020' },
    { label: 'GPS SAMPLES', value: metrics.gpsPointsLabel, color: '#9BA3B4' },
  ];

  const tileStartX = 594;
  const tileW = 206;
  const tileH = 132;
  const gap = 18;
  cards.forEach((card, i) => {
    const col = i % 2;
    const row = Math.floor(i / 2);
    const tx = tileStartX + col * (tileW + gap);
    const ty = mapY + row * (tileH + gap);

    ctx.fillStyle = '#131720';
    drawRoundedRect(ctx, tx, ty, tileW, tileH, 16);
    ctx.fill();
    ctx.strokeStyle = '#242C3D';
    ctx.lineWidth = 1.2;
    ctx.stroke();

    ctx.fillStyle = '#8B93A4';
    ctx.font = '700 13px system-ui, -apple-system, sans-serif';
    ctx.fillText(card.label, tx + 20, ty + 36);

    ctx.fillStyle = card.color;
    ctx.font = '800 32px system-ui, -apple-system, sans-serif';
    ctx.fillText(card.value, tx + 20, ty + 88);
  });

  // Footer strip
  ctx.fillStyle = '#6D7688';
  ctx.font = '600 14px system-ui, -apple-system, sans-serif';
  ctx.fillText('Generated locally via MotoBuddy Web Telemetry Canvas', 56, 656);
  ctx.textAlign = 'right';
  ctx.fillStyle = '#00D4FF';
  ctx.fillText('GPX + MySQL Sync Ready', 1024, 656);
  ctx.textAlign = 'left';

  const safeSlug =
    metrics.title
      .toLowerCase()
      .replace(/[^a-z0-9]+/g, '-')
      .replace(/(^-|-$)/g, '') || 'motobuddy-ride';
  const fileName = `${safeSlug}-${metrics.dateLabel}.png`;

  const blob = await new Promise<Blob | null>((resolve) =>
    canvas.toBlob((result) => resolve(result), 'image/png')
  );
  const url = blob ? URL.createObjectURL(blob) : canvas.toDataURL('image/png');
  const anchor = document.createElement('a');
  anchor.href = url;
  anchor.download = fileName;
  document.body.appendChild(anchor);
  anchor.click();
  document.body.removeChild(anchor);
  if (blob) {
    URL.revokeObjectURL(url);
  }
  return fileName;
}
