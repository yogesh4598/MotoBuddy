import { useEffect, useRef, useState } from 'react';
import {
  LngLatBounds,
  Map as MapLibreMap,
  Marker,
  NavigationControl,
  Popup,
  type GeoJSONSource,
  type MapMouseEvent,
} from 'maplibre-gl';
import { LocateFixed, RefreshCw } from 'lucide-react';
import 'maplibre-gl/dist/maplibre-gl.css';

export interface MapMarkerPin {
  id: string;
  lat: number;
  lon: number;
  title: string;
  subtitle?: string;
  color?: string;
}

interface MotoMapViewProps {
  center?: { lat: number; lon: number };
  zoom?: number;
  routePoints?: { lat: number; lon: number }[];
  riderPosition?: { lat: number; lon: number; bearingDeg?: number } | null;
  followRider?: boolean;
  markers?: MapMarkerPin[];
  focusedMarkerId?: string | null;
  className?: string;
  onMapClick?: (coords: { lat: number; lon: number }) => void;
}

const STYLE_URL = 'https://tiles.openfreemap.org/styles/liberty';
const ROUTE_SOURCE_ID = 'motobuddy-route-source';
const ROUTE_CASING_LAYER_ID = 'motobuddy-route-casing';
const ROUTE_LINE_LAYER_ID = 'motobuddy-route-line';

function buildSafePopupElement(title: string, subtitle?: string): HTMLElement {
  const wrap = document.createElement('div');
  wrap.style.fontFamily = 'Inter, sans-serif';
  wrap.style.color = '#080A0E';
  wrap.style.fontSize = '12px';
  wrap.style.maxWidth = '210px';
  const strong = document.createElement('strong');
  strong.textContent = title;
  wrap.appendChild(strong);
  if (subtitle) {
    const sub = document.createElement('div');
    sub.style.fontSize = '11px';
    sub.style.opacity = '0.78';
    sub.style.marginTop = '2px';
    sub.textContent = subtitle;
    wrap.appendChild(sub);
  }
  return wrap;
}

export function MotoMapView({
  center = { lat: 12.9716, lon: 77.5946 },
  zoom = 11,
  routePoints = [],
  riderPosition = null,
  followRider = false,
  markers = [],
  focusedMarkerId = null,
  className = 'h-[360px]',
  onMapClick,
}: MotoMapViewProps) {
  const containerRef = useRef<HTMLDivElement | null>(null);
  const mapRef = useRef<MapLibreMap | null>(null);
  const riderMarkerRef = useRef<Marker | null>(null);
  const pinMarkersMapRef = useRef<globalThis.Map<string, Marker>>(new globalThis.Map());
  const styleLoadedRef = useRef(false);
  const onMapClickRef = useRef(onMapClick);
  onMapClickRef.current = onMapClick;

  const [isStyleLoading, setIsStyleLoading] = useState(true);
  const [mapError, setMapError] = useState<string | null>(null);
  const [reloadNonce, setReloadNonce] = useState(0);

  // Initialize MapLibre instance cleanly once (or on explicit style retry)
  useEffect(() => {
    const el = containerRef.current;
    if (!el) return;

    setIsStyleLoading(true);
    setMapError(null);
    styleLoadedRef.current = false;

    const map = new MapLibreMap({
      container: el,
      style: STYLE_URL,
      center: [center.lon, center.lat],
      zoom,
      attributionControl: { compact: true },
    });
    map.addControl(new NavigationControl({ visualizePitch: true }), 'top-right');

    const handleLoad = () => {
      styleLoadedRef.current = true;
      setIsStyleLoading(false);
      setMapError(null);
      if (!map.getSource(ROUTE_SOURCE_ID)) {
        map.addSource(ROUTE_SOURCE_ID, {
          type: 'geojson',
          data: {
            type: 'Feature',
            properties: {},
            geometry: {
              type: 'LineString',
              coordinates: routePoints.map((p) => [p.lon, p.lat]),
            },
          },
        });
        map.addLayer({
          id: ROUTE_CASING_LAYER_ID,
          type: 'line',
          source: ROUTE_SOURCE_ID,
          layout: { 'line-join': 'round', 'line-cap': 'round' },
          paint: { 'line-color': '#080A0E', 'line-width': 8, 'line-opacity': 0.72 },
        });
        map.addLayer({
          id: ROUTE_LINE_LAYER_ID,
          type: 'line',
          source: ROUTE_SOURCE_ID,
          layout: { 'line-join': 'round', 'line-cap': 'round' },
          paint: { 'line-color': '#FF6B00', 'line-width': 4.5, 'line-opacity': 0.96 },
        });
      }
    };

    map.on('load', handleLoad);
    map.on('error', () => {
      if (!styleLoadedRef.current) {
        setIsStyleLoading(false);
        setMapError('Unable to load map vector tiles cleanly. Check network connectivity and retry.');
      }
    });
    map.on('click', (evt: MapMouseEvent) => {
      onMapClickRef.current?.({ lat: evt.lngLat.lat, lon: evt.lngLat.lng });
    });

    mapRef.current = map;
    return () => {
      styleLoadedRef.current = false;
      riderMarkerRef.current?.remove();
      riderMarkerRef.current = null;
      pinMarkersMapRef.current.forEach((m) => m.remove());
      pinMarkersMapRef.current.clear();
      map.remove();
      mapRef.current = null;
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [reloadNonce]);

  function handleRecenter() {
    const map = mapRef.current;
    if (!map) return;
    if (routePoints.length >= 2) {
      const bounds = new LngLatBounds();
      routePoints.forEach((p) => bounds.extend([p.lon, p.lat]));
      map.fitBounds(bounds, { padding: 48, duration: 500, maxZoom: 14 });
      return;
    }
    if (riderPosition) {
      map.easeTo({
        center: [riderPosition.lon, riderPosition.lat],
        zoom: 15.5,
        duration: 450,
      });
      return;
    }
    if (markers.length >= 2) {
      const bounds = new LngLatBounds();
      markers.forEach((m) => bounds.extend([m.lon, m.lat]));
      map.fitBounds(bounds, { padding: 52, duration: 500, maxZoom: 14 });
      return;
    }
    map.easeTo({ center: [center.lon, center.lat], zoom, duration: 450 });
  }

  // Update route polyline and auto-fit bounds when route changes
  useEffect(() => {
    const map = mapRef.current;
    if (!map) return;

    const applyRoute = () => {
      const source = map.getSource(ROUTE_SOURCE_ID) as GeoJSONSource | undefined;
      if (!source) return;
      source.setData({
        type: 'Feature',
        properties: {},
        geometry: {
          type: 'LineString',
          coordinates: routePoints.map((p) => [p.lon, p.lat]),
        },
      });
      if (routePoints.length >= 2 && !followRider) {
        const bounds = new LngLatBounds();
        routePoints.forEach((p) => bounds.extend([p.lon, p.lat]));
        map.fitBounds(bounds, { padding: 48, duration: 550, maxZoom: 14 });
      }
    };

    if (styleLoadedRef.current) {
      applyRoute();
    } else {
      map.once('load', applyRoute);
    }
  }, [routePoints, followRider]);

  // Update rider Aprilia sprite marker & follow camera
  useEffect(() => {
    const map = mapRef.current;
    if (!map) return;

    if (!riderPosition) {
      riderMarkerRef.current?.remove();
      riderMarkerRef.current = null;
      return;
    }

    if (!riderMarkerRef.current) {
      const wrap = document.createElement('div');
      wrap.className = 'relative flex items-center justify-center w-12 h-12 pointer-events-none';
      const img = document.createElement('img');
      img.src = '/ic_aprilia_marker.png';
      img.alt = 'Rider Marker';
      img.className = 'w-11 h-11 object-contain drop-shadow-[0_3px_8px_rgba(0,0,0,0.85)]';
      wrap.appendChild(img);

      riderMarkerRef.current = new Marker({
        element: wrap,
        anchor: 'center',
        rotationAlignment: 'map',
      })
        .setLngLat([riderPosition.lon, riderPosition.lat])
        .setRotation(riderPosition.bearingDeg ?? 0)
        .addTo(map);
    } else {
      riderMarkerRef.current
        .setLngLat([riderPosition.lon, riderPosition.lat])
        .setRotation(riderPosition.bearingDeg ?? 0);
    }

    if (followRider) {
      map.easeTo({
        center: [riderPosition.lon, riderPosition.lat],
        zoom: Math.max(map.getZoom(), 15),
        duration: 450,
      });
    }
  }, [riderPosition, followRider]);

  // Update center when not following live rider or fitting polyline
  useEffect(() => {
    const map = mapRef.current;
    if (!map || followRider || routePoints.length >= 2) return;
    map.easeTo({ center: [center.lon, center.lat], zoom, duration: 400 });
  }, [center.lat, center.lon, zoom, followRider, routePoints.length]);

  // Update POI markers safely (XSS-safe DOM popup) & fit when multiple POIs exist without route
  useEffect(() => {
    const map = mapRef.current;
    if (!map) return;

    pinMarkersMapRef.current.forEach((m) => m.remove());
    pinMarkersMapRef.current.clear();

    const validPins = markers.filter(
      (pin) =>
        Number.isFinite(pin.lat) &&
        Number.isFinite(pin.lon) &&
        Math.abs(pin.lat) <= 90 &&
        Math.abs(pin.lon) <= 180
    );

    validPins.forEach((pin) => {
      const el = document.createElement('div');
      const isFocused = focusedMarkerId != null && pin.id === focusedMarkerId;
      el.className = isFocused
        ? 'w-5 h-5 rounded-full border-2 border-white shadow-lg cursor-pointer transition-transform scale-110'
        : 'w-3.5 h-3.5 rounded-full border-2 border-midnight shadow-md cursor-pointer';
      el.style.backgroundColor = pin.color || '#00D4FF';

      const popup = new Popup({ offset: 12, closeButton: false }).setDOMContent(
        buildSafePopupElement(pin.title, pin.subtitle)
      );
      const marker = new Marker({ element: el })
        .setLngLat([pin.lon, pin.lat])
        .setPopup(popup)
        .addTo(map);
      if (isFocused) {
        marker.togglePopup();
      }
      pinMarkersMapRef.current.set(pin.id, marker);
    });

    if (focusedMarkerId) {
      const target = validPins.find((p) => p.id === focusedMarkerId);
      if (target) {
        map.easeTo({ center: [target.lon, target.lat], zoom: Math.max(map.getZoom(), 14), duration: 450 });
        return;
      }
    }

    if (validPins.length >= 2 && routePoints.length < 2 && !followRider) {
      const bounds = new LngLatBounds();
      validPins.forEach((p) => bounds.extend([p.lon, p.lat]));
      map.fitBounds(bounds, { padding: 52, duration: 500, maxZoom: 14 });
    }
  }, [markers, focusedMarkerId, routePoints.length, followRider]);

  return (
    <div
      className={[
        'relative w-full overflow-hidden rounded-2xl border border-divider bg-carbon',
        onMapClick ? 'cursor-crosshair' : '',
        className,
      ].join(' ')}
    >
      <div ref={containerRef} className="w-full h-full" />

      {(routePoints.length >= 2 || markers.length > 0 || riderPosition) && (
        <button
          type="button"
          onClick={handleRecenter}
          title="Fit Route / Recenter Map"
          className="absolute top-3 left-3 z-10 inline-flex items-center gap-1.5 rounded-xl border border-divider bg-midnight/90 backdrop-blur px-2.5 py-1.5 text-[11px] font-bold text-ink-primary hover:border-cyan/60 transition-colors cursor-pointer shadow-md"
        >
          <LocateFixed className="w-3.5 h-3.5 text-cyan" />
          <span>Recenter</span>
        </button>
      )}

      {isStyleLoading && !mapError && (
        <div className="absolute inset-0 z-10 flex items-center justify-center bg-midnight/65 backdrop-blur-[1px] pointer-events-none">
          <span className="rounded-xl border border-divider bg-carbon px-3 py-1.5 text-xs font-semibold text-cyan">
            Loading OpenFreeMap tiles...
          </span>
        </div>
      )}

      {mapError && (
        <div className="absolute inset-0 z-20 flex flex-col items-center justify-center gap-2 bg-midnight/85 p-4 text-center">
          <p className="text-xs font-semibold text-ink-secondary max-w-xs">{mapError}</p>
          <button
            type="button"
            onClick={() => setReloadNonce((n) => n + 1)}
            className="inline-flex items-center gap-1.5 rounded-xl border border-cyan/50 bg-cyan/15 px-3 py-1.5 text-xs font-bold text-cyan hover:bg-cyan/25 cursor-pointer"
          >
            <RefreshCw className="w-3.5 h-3.5" />
            Retry Map Tiles
          </button>
        </div>
      )}
    </div>
  );
}
