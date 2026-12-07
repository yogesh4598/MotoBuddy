import axios from 'axios';
import type {
  CalculatedRoute,
  GeoPlaceResult,
  LiveWeatherReport,
  RouteStepItem,
} from '../types';

const NOMINATIM_BASE = 'https://nominatim.openstreetmap.org';
const PHOTON_BASE = 'https://photon.komoot.io';
const OSRM_BASE = 'https://router.project-osrm.org';
const OVERPASS_BASE = 'https://overpass-api.de/api/interpreter';
const OPEN_METEO_BASE = 'https://api.open-meteo.com/v1/forecast';

const publicClient = axios.create({ timeout: 20000 });
const geocodeCache = new Map<string, { lat: number; lon: number }>();
let lastNominatimRequestAt = 0;

function isValidCoord(lat: number, lon: number): boolean {
  return (
    Number.isFinite(lat) &&
    Number.isFinite(lon) &&
    lat >= -90 &&
    lat <= 90 &&
    lon >= -180 &&
    lon <= 180 &&
    !(Math.abs(lat) < 0.0001 && Math.abs(lon) < 0.0001)
  );
}

async function waitNominatimRateWindow(): Promise<void> {
  const now = Date.now();
  const waitMs = 1100 - (now - lastNominatimRequestAt);
  if (waitMs > 0) {
    await new Promise((resolve) => setTimeout(resolve, waitMs));
  }
  lastNominatimRequestAt = Date.now();
}

function haversineKm(lat1: number, lon1: number, lat2: number, lon2: number): number {
  const toRad = (deg: number) => (deg * Math.PI) / 180;
  const r = 6371;
  const dLat = toRad(lat2 - lat1);
  const dLon = toRad(lon2 - lon1);
  const a =
    Math.sin(dLat / 2) ** 2 +
    Math.cos(toRad(lat1)) * Math.cos(toRad(lat2)) * Math.sin(dLon / 2) ** 2;
  return r * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
}

export const publicGeoWeatherService = {
  async fetchLiveWeather(lat: number, lon: number, locationName: string): Promise<LiveWeatherReport> {
    const { data } = await publicClient.get(OPEN_METEO_BASE, {
      params: {
        latitude: lat.toFixed(4),
        longitude: lon.toFixed(4),
        current:
          'temperature_2m,relative_humidity_2m,apparent_temperature,precipitation,rain,weather_code,wind_speed_10m,visibility',
        hourly: 'precipitation_probability',
        forecast_days: 1,
      },
    });

    const cur = data?.current ?? {};
    const hourly = data?.hourly;
    const temp = Number(cur.temperature_2m ?? 0);
    const appTemp = Number(cur.apparent_temperature ?? temp);
    const humidity = Number(cur.relative_humidity_2m ?? 0);
    const wind = Number(cur.wind_speed_10m ?? 0);
    const rain = Number(cur.rain ?? 0);
    const code = Number(cur.weather_code ?? 0);
    const visMeters = cur.visibility !== undefined ? Number(cur.visibility) : NaN;

    let rainProb: number | null = null;
    if (hourly?.time && hourly?.precipitation_probability) {
      const prefix = String(cur.time ?? '').slice(0, 13);
      const idx = Math.max(
        0,
        (hourly.time as string[]).findIndex((t) => t.startsWith(prefix))
      );
      const p = Number(hourly.precipitation_probability[idx]);
      if (!Number.isNaN(p)) rainProb = p;
    }

    const isWet = rain > 0.1 || (code >= 51 && code <= 67);
    const conditionText = isWet
      ? 'Rain / Wet Road Conditions'
      : code >= 1 && code <= 3
        ? 'Partly Cloudy · Normal Visibility'
        : 'Clear & Dry Riding Weather';

    return {
      locationName,
      temperature: temp,
      apparentTemp: appTemp,
      humidity,
      windSpeed: wind,
      rainProbPercentage: rainProb,
      visibilityKm: Number.isNaN(visMeters) ? null : visMeters / 1000,
      conditionText,
      isWetRoadCaution: isWet,
    };
  },

  async reverseGeocode(lat: number, lon: number): Promise<string> {
    if (!isValidCoord(lat, lon)) return `${lat.toFixed(4)}, ${lon.toFixed(4)}`;
    try {
      await waitNominatimRateWindow();
      const { data } = await publicClient.get(`${NOMINATIM_BASE}/reverse`, {
        params: { format: 'json', lat, lon, zoom: 14, addressdetails: 1 },
      });
      const addr = data?.address;
      if (addr) {
        const area = addr.suburb || addr.neighbourhood || addr.road || '';
        const city =
          addr.city || addr.town || addr.village || addr.state_district || addr.state || '';
        const parts = [area, city].filter(Boolean);
        if (parts.length > 0) return Array.from(new Set(parts)).join(', ');
      }
      if (data?.display_name) {
        return String(data.display_name).split(',').slice(0, 2).map((s) => s.trim()).join(', ');
      }
    } catch {
      // Fallback to coordinate label
    }
    return `${lat.toFixed(4)}, ${lon.toFixed(4)}`;
  },

  async geocodeLocation(query: string): Promise<{ lat: number; lon: number } | null> {
    const clean = query.trim();
    if (!clean) return null;
    const cacheKey = clean.toLowerCase();
    const cached = geocodeCache.get(cacheKey);
    if (cached) return cached;

    try {
      await waitNominatimRateWindow();
      const { data } = await publicClient.get(`${NOMINATIM_BASE}/search`, {
        params: { q: clean, format: 'json', limit: 1 },
      });
      if (Array.isArray(data) && data.length > 0) {
        const coord = { lat: Number(data[0].lat), lon: Number(data[0].lon) };
        if (isValidCoord(coord.lat, coord.lon)) {
          geocodeCache.set(cacheKey, coord);
          return coord;
        }
      }
    } catch {
      // Fall through to Photon
    }
    try {
      const { data } = await publicClient.get(`${PHOTON_BASE}/api/`, {
        params: { q: clean, limit: 1 },
      });
      const feat = data?.features?.[0];
      const coords = feat?.geometry?.coordinates;
      if (Array.isArray(coords) && coords.length >= 2) {
        const coord = { lat: Number(coords[1]), lon: Number(coords[0]) };
        if (isValidCoord(coord.lat, coord.lon)) {
          geocodeCache.set(cacheKey, coord);
          return coord;
        }
      }
    } catch {
      // Ignore fallback errors
    }
    return null;
  },

  async searchPlaces(
    query: string,
    userLat?: number | null,
    userLon?: number | null
  ): Promise<GeoPlaceResult[]> {
    const { data } = await publicClient.get(`${NOMINATIM_BASE}/search`, {
      params: {
        q: query,
        format: 'json',
        addressdetails: 1,
        limit: 12,
        ...(userLat != null && userLon != null
          ? {
              viewbox: `${userLon - 0.5},${userLat + 0.5},${userLon + 0.5},${userLat - 0.5}`,
            }
          : {}),
      },
    });
    if (!Array.isArray(data)) return [];
    return data.map((item: Record<string, unknown>, idx: number) => {
      const lat = Number(item.lat ?? 0);
      const lon = Number(item.lon ?? 0);
      const display = String(item.display_name ?? query);
      const name = display.split(',')[0]?.trim() || query;
      return {
        id: String(item.place_id ?? idx),
        name,
        address: display,
        lat,
        lon,
        category: String(item.type ?? 'place'),
        distanceKm:
          userLat != null && userLon != null ? haversineKm(userLat, userLon, lat, lon) : undefined,
      };
    });
  },

  async searchNearbyOverpass(
    category: 'fuel' | 'repair' | 'hospital' | 'viewpoint',
    lat: number,
    lon: number,
    radiusMeters = 8000
  ): Promise<GeoPlaceResult[]> {
    const tagFilter =
      category === 'fuel'
        ? `node["amenity"="fuel"](around:${radiusMeters},${lat},${lon});way["amenity"="fuel"](around:${radiusMeters},${lat},${lon});`
        : category === 'repair'
          ? `node["shop"="motorcycle_repair"](around:${radiusMeters},${lat},${lon});node["shop"="motorcycle"](around:${radiusMeters},${lat},${lon});node["amenity"="car_repair"](around:${radiusMeters},${lat},${lon});`
          : category === 'hospital'
            ? `node["amenity"~"hospital|clinic"](around:${radiusMeters},${lat},${lon});way["amenity"~"hospital|clinic"](around:${radiusMeters},${lat},${lon});`
            : `node["tourism"~"viewpoint|attraction"](around:${radiusMeters * 2},${lat},${lon});`;

    const ql = `[out:json][timeout:15];(${tagFilter});out center 25;`;
    const { data } = await publicClient.get(OVERPASS_BASE, { params: { data: ql } });
    if (typeof data?.remark === 'string' && data.remark.toLowerCase().includes('error')) {
      throw new Error(`Overpass API returned busy status: ${data.remark}`);
    }
    const elements = Array.isArray(data?.elements) ? data.elements : [];
    const seen = new Set<string>();
    const results: GeoPlaceResult[] = [];
    for (const el of elements as Record<string, unknown>[]) {
      const pLat = Number(el.lat ?? (el.center as { lat?: number } | undefined)?.lat ?? 0);
      const pLon = Number(el.lon ?? (el.center as { lon?: number } | undefined)?.lon ?? 0);
      if (!isValidCoord(pLat, pLon)) continue;
      const tags = (el.tags as Record<string, string> | undefined) ?? {};
      const name = tags.name || tags.brand || tags.operator || `${category.toUpperCase()} POI`;
      const dedupeKey = `${name.toLowerCase()}_${pLat.toFixed(3)}_${pLon.toFixed(3)}`;
      if (seen.has(dedupeKey)) continue;
      seen.add(dedupeKey);
      const address = [tags['addr:street'], tags['addr:city'], tags.phone]
        .filter(Boolean)
        .join(' · ') || `${pLat.toFixed(4)}, ${pLon.toFixed(4)}`;
      results.push({
        id: String(el.id ?? `${pLat}-${pLon}`),
        name,
        address,
        lat: pLat,
        lon: pLon,
        category,
        distanceKm: haversineKm(lat, lon, pLat, pLon),
      });
    }
    return results.sort((a, b) => (a.distanceKm ?? 0) - (b.distanceKm ?? 0));
  },

  async calculateOsrmRoute(
    originName: string,
    destName: string,
    originCoords?: { lat: number; lon: number } | null,
    destCoords?: { lat: number; lon: number } | null
  ): Promise<CalculatedRoute> {
    const start =
      originCoords && isValidCoord(originCoords.lat, originCoords.lon)
        ? originCoords
        : await this.geocodeLocation(originName);
    if (!start) throw new Error(`Could not locate starting point "${originName}".`);

    const end =
      destCoords && isValidCoord(destCoords.lat, destCoords.lon)
        ? destCoords
        : await this.geocodeLocation(destName);
    if (!end) throw new Error(`Could not locate destination "${destName}".`);

    if (haversineKm(start.lat, start.lon, end.lat, end.lon) < 0.03) {
      throw new Error('Origin and destination are practically identical (< 30m apart).');
    }

    const url = `${OSRM_BASE}/route/v1/driving/${start.lon.toFixed(6)},${start.lat.toFixed(6)};${end.lon.toFixed(6)},${end.lat.toFixed(6)}`;
    const { data } = await publicClient.get(url, {
      params: { overview: 'full', geometries: 'geojson', steps: 'true' },
    });

    if (data?.code !== 'Ok' || !Array.isArray(data?.routes) || data.routes.length === 0) {
      throw new Error(data?.message || 'OSRM could not find a drivable route between those locations.');
    }

    const route = data.routes[0];
    const coords: [number, number][] = route.geometry?.coordinates ?? [];
    const points = coords.map(([lon, lat]) => ({ lat, lon }));

    const rawSteps = route.legs?.[0]?.steps ?? [];
    const steps: RouteStepItem[] = rawSteps.map((s: Record<string, unknown>) => {
      const m = (s.maneuver as Record<string, unknown> | undefined) ?? {};
      const loc = Array.isArray(m.location) ? m.location : [0, 0];
      const street = String(s.name ?? '');
      const type = String(m.type ?? 'turn');
      const mod = String(m.modifier ?? '');
      const instruction =
        type === 'arrive'
          ? `Arrive at ${destName}`
          : type === 'depart'
            ? `Head ${mod || 'forward'}${street ? ` onto ${street}` : ''}`
            : `${type} ${mod}${street ? ` onto ${street}` : ''}`.trim();
      return {
        instruction,
        distanceMeters: Number(s.distance ?? 0),
        maneuverType: type,
        maneuverModifier: mod,
        lat: Number(loc[1] ?? 0),
        lon: Number(loc[0] ?? 0),
      };
    });

    return {
      origin: originName,
      destination: destName,
      distanceKm: Number(route.distance ?? 0) / 1000,
      estimatedDurationMinutes: Number(route.duration ?? 0) / 60,
      points,
      steps,
    };
  },
};
