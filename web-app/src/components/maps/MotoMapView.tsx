import { useEffect, useRef } from 'react';
import {
  LngLatBounds,
  Map as MapLibreMap,
  Marker,
  NavigationControl,
  Popup,
  type GeoJSONSource,
  type MapMouseEvent,
} from 'maplibre-gl';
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
  className?: string;
  onMapClick?: (coords: { lat: number; lon: number }) => void;
}

const STYLE_URL = 'https://tiles.openfreemap.org/styles/liberty';
const ROUTE_SOURCE_ID = 'motobuddy-route-source';
const ROUTE_CASING_LAYER_ID = 'motobuddy-route-casing';
const ROUTE_LINE_LAYER_ID = 'motobuddy-route-line';

export function MotoMapView({
  center = { lat: 12.9716, lon: 77.5946 },
  zoom = 11,
  routePoints = [],
  riderPosition = null,
  followRider = false,
  markers = [],
  className = 'h-[360px]',
  onMapClick,
}: MotoMapViewProps) {
  const containerRef = useRef<HTMLDivElement | null>(null);
  const mapRef = useRef<MapLibreMap | null>(null);
  const riderMarkerRef = useRef<Marker | null>(null);
  const pinMarkersRef = useRef<Marker[]>([]);
  const styleLoadedRef = useRef(false);
  const onMapClickRef = useRef(onMapClick);
  onMapClickRef.current = onMapClick;

  // Initialize MapLibre instance cleanly once
  useEffect(() => {
    const el = containerRef.current;
    if (!el) return;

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
          paint: { 'line-color': '#080A0E', 'line-width': 8, 'line-opacity': 0.7 },
        });
        map.addLayer({
          id: ROUTE_LINE_LAYER_ID,
          type: 'line',
          source: ROUTE_SOURCE_ID,
          layout: { 'line-join': 'round', 'line-cap': 'round' },
          paint: { 'line-color': '#FF6B00', 'line-width': 4.5, 'line-opacity': 0.95 },
        });
      }
    };

    map.on('load', handleLoad);
    map.on('click', (evt: MapMouseEvent) => {
      onMapClickRef.current?.({ lat: evt.lngLat.lat, lon: evt.lngLat.lng });
    });

    mapRef.current = map;
    return () => {
      styleLoadedRef.current = false;
      riderMarkerRef.current?.remove();
      riderMarkerRef.current = null;
      pinMarkersRef.current.forEach((m) => m.remove());
      pinMarkersRef.current = [];
      map.remove();
      mapRef.current = null;
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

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

  // Update POI markers
  useEffect(() => {
    const map = mapRef.current;
    if (!map) return;

    pinMarkersRef.current.forEach((m) => m.remove());
    pinMarkersRef.current = markers.map((pin) => {
      const el = document.createElement('div');
      el.className =
        'w-3.5 h-3.5 rounded-full border-2 border-midnight shadow-md cursor-pointer';
      el.style.backgroundColor = pin.color || '#00D4FF';

      const popup = new Popup({ offset: 12, closeButton: false }).setHTML(
        `<div style="font-family:Inter,sans-serif;color:#080A0E;font-size:12px;"><strong>${pin.title}</strong>${pin.subtitle ? `<div style="font-size:11px;opacity:0.75;">${pin.subtitle}</div>` : ''}</div>`
      );
      return new Marker({ element: el })
        .setLngLat([pin.lon, pin.lat])
        .setPopup(popup)
        .addTo(map);
    });
  }, [markers]);

  return (
    <div
      className={[
        'relative w-full overflow-hidden rounded-2xl border border-divider bg-carbon',
        className,
      ].join(' ')}
    >
      <div ref={containerRef} className="w-full h-full" />
    </div>
  );
}
