import { useState } from 'react';
import { Compass, MapPin, Mountain, Navigation, Search } from 'lucide-react';
import { Link } from 'react-router-dom';
import {
  Badge,
  Button,
  Card,
  EmptyState,
  Input,
  PageHeader,
  SectionHeader,
  SlideDeckCarousel,
} from '../../components';
import { MotoMapView } from '../../components/maps';
import { ROUTE_PATHS } from '../../routes/paths';
import { publicGeoWeatherService } from '../../services';
import { useRiderData, useToast } from '../../store';
import type { GeoPlaceResult } from '../../types';
import { CURATED_RIDING_ROUTES } from '../../utilities/popularRoutes';
import { formatDistanceUnit } from '../../utilities/smartGarage';

export function TripsExplorePage() {
  const { preferences } = useRiderData();
  const { showToast } = useToast();

  const [cityQuery, setCityQuery] = useState('');
  const [scenicSpots, setScenicSpots] = useState<GeoPlaceResult[]>([]);
  const [focusedSpotId, setFocusedSpotId] = useState<string | null>(null);
  const [isSearching, setIsSearching] = useState(false);
  const [mapCenter, setMapCenter] = useState({ lat: 12.9716, lon: 77.5946 });

  async function handleFindViewpoints(useGps: boolean) {
    setIsSearching(true);
    setFocusedSpotId(null);
    try {
      let coords = mapCenter;
      if (useGps && 'geolocation' in navigator) {
        const pos = await new Promise<GeolocationPosition>((resolve, reject) => {
          navigator.geolocation.getCurrentPosition(resolve, reject, {
            enableHighAccuracy: false,
            timeout: 7000,
          });
        });
        coords = { lat: pos.coords.latitude, lon: pos.coords.longitude };
      } else if (cityQuery.trim()) {
        const geo = await publicGeoWeatherService.geocodeLocation(cityQuery.trim());
        if (!geo) {
          showToast({
            type: 'warning',
            title: 'Location not found',
            message: `Could not locate "${cityQuery}". Try a nearby city name.`,
          });
          setIsSearching(false);
          return;
        }
        coords = geo;
      }

      setMapCenter(coords);
      const pois = await publicGeoWeatherService.searchNearbyOverpass(
        'viewpoint',
        coords.lat,
        coords.lon,
        15000
      );
      setScenicSpots(pois);
      if (pois.length === 0) {
        showToast({
          type: 'info',
          title: 'No viewpoints found nearby',
          message: 'Try searching a hill station or mountain region.',
        });
      }
    } catch (err) {
      showToast({
        type: 'error',
        title: 'Scenic search error',
        message: err instanceof Error ? err.message : 'Unable to query Overpass viewpoints.',
      });
    } finally {
      setIsSearching(false);
    }
  }

  return (
    <div className="space-y-6">
      <PageHeader
        kicker="Explore & Discover"
        title="Riding Routes & Scenic Stops"
        description="Browse curated Indian riding corridors or search real Overpass scenic viewpoints near any city to jump straight into turn-by-turn planning."
        actions={
          <Link to={ROUTE_PATHS.tripPlan}>
            <Button variant="primary" size="sm" leftIcon={<Navigation className="w-3.5 h-3.5" />}>
              Open Route Planner
            </Button>
          </Link>
        }
      />

      {/* Featured Corridors Slide Carousel */}
      <SlideDeckCarousel
        slides={CURATED_RIDING_ROUTES.slice(0, 4).map((route) => ({
          id: `trip-slide-${route.id}`,
          badge: `${route.difficulty} · ${route.terrain}`,
          title: `${route.title} (${route.origin} → ${route.destination})`,
          subtitle: route.highlights,
          metric: formatDistanceUnit(route.distanceKm, preferences, 0),
          tone: route.difficulty === 'Technical' ? 'warning' : route.difficulty === 'Moderate' ? 'cyan' : 'success',
          icon: <Mountain className="w-3.5 h-3.5" />,
          actionLabel: 'Load into Planner',
          to: `${ROUTE_PATHS.tripPlan}?origin=${encodeURIComponent(route.origin)}&destination=${encodeURIComponent(route.destination)}&title=${encodeURIComponent(route.title)}`,
        }))}
      />

      {/* Curated Routes Grid */}
      <section className="space-y-4">
        <SectionHeader
          title="Popular Rider Corridors"
          subtitle="One click loads origin and destination into OSRM Route Planner"
        />
        <div className="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-3 gap-4">
          {CURATED_RIDING_ROUTES.map((route) => (
            <Card key={route.id} className="flex flex-col justify-between gap-4">
              <div className="space-y-2">
                <div className="flex items-center justify-between gap-2">
                  <Badge
                    tone={
                      route.difficulty === 'Technical'
                        ? 'warning'
                        : route.difficulty === 'Moderate'
                          ? 'cyan'
                          : 'success'
                    }
                  >
                    {route.difficulty} · {route.terrain}
                  </Badge>
                  <span className="text-xs font-bold tabular-nums text-brand">
                    {formatDistanceUnit(route.distanceKm, preferences, 0)}
                  </span>
                </div>
                <h3 className="text-base font-extrabold text-ink-primary">{route.title}</h3>
                <p className="text-xs text-cyan font-semibold">{route.region}</p>
                <p className="text-xs text-ink-secondary leading-relaxed">{route.highlights}</p>
              </div>
              <div className="flex items-center justify-between gap-2 pt-3 border-t border-subtle">
                <span className="text-xs text-ink-muted">~{route.estDurationHours.toFixed(1)} hrs</span>
                <Link
                  to={`${ROUTE_PATHS.tripPlan}?origin=${encodeURIComponent(
                    route.origin
                  )}&destination=${encodeURIComponent(route.destination)}&title=${encodeURIComponent(
                    route.title
                  )}`}
                >
                  <Button variant="primary" size="sm" leftIcon={<Compass className="w-3.5 h-3.5" />}>
                    Plan Route
                  </Button>
                </Link>
              </div>
            </Card>
          ))}
        </div>
      </section>

      {/* Overpass Viewpoints Explorer */}
      <Card>
        <SectionHeader
          title="Live Overpass Viewpoints & Attractions"
          subtitle="Real OpenStreetMap scenic points within 30 km"
          action={
            <Button
              variant="cyan"
              size="sm"
              leftIcon={<MapPin className="w-3.5 h-3.5" />}
              onClick={() => void handleFindViewpoints(true)}
              isLoading={isSearching}
            >
              Near My GPS
            </Button>
          }
        />

        <form
          onSubmit={(e) => {
            e.preventDefault();
            void handleFindViewpoints(false);
          }}
          className="mt-4 flex flex-col sm:flex-row gap-2.5"
        >
          <div className="flex-1">
            <Input
              placeholder="Enter city or pass (e.g. Ooty, Lonavala, Manali, Bengaluru)"
              value={cityQuery}
              onChange={(e) => setCityQuery(e.target.value)}
              leftIcon={<Search className="w-4 h-4" />}
            />
          </div>
          <Button type="submit" variant="primary" isLoading={isSearching}>
            Search Viewpoints
          </Button>
        </form>

        <div className="mt-4 grid grid-cols-1 lg:grid-cols-12 gap-4">
          <div className="lg:col-span-7">
            <MotoMapView
              center={mapCenter}
              zoom={10}
              focusedMarkerId={focusedSpotId}
              className="h-[340px]"
              markers={scenicSpots.map((spot) => ({
                id: spot.id,
                lat: spot.lat,
                lon: spot.lon,
                title: spot.name,
                subtitle: spot.address,
                color: '#FF6B00',
              }))}
            />
          </div>
          <div className="lg:col-span-5 space-y-2.5 max-h-[340px] overflow-y-auto pr-1">
            {scenicSpots.length === 0 ? (
              <EmptyState
                icon={<Mountain className="w-5 h-5" />}
                title="Search a riding hub"
                description="Use your browser GPS or type a hill station/city to plot real viewpoints."
              />
            ) : (
              scenicSpots.map((spot) => {
                const isFocused = focusedSpotId === spot.id;
                return (
                  <div
                    key={spot.id}
                    onClick={() => setFocusedSpotId(spot.id)}
                    className={[
                      'rounded-xl border p-3 flex items-center justify-between gap-3 transition-colors cursor-pointer',
                      isFocused
                        ? 'border-brand bg-brand/10'
                        : 'border-divider bg-graphite hover:border-cyan/60',
                    ].join(' ')}
                  >
                    <div className="min-w-0">
                      <p className="text-sm font-bold text-ink-primary truncate">{spot.name}</p>
                      <p className="text-xs text-ink-muted truncate">{spot.address}</p>
                      {spot.distanceKm !== undefined && (
                        <p className="text-[11px] font-semibold text-cyan mt-0.5">
                          {formatDistanceUnit(spot.distanceKm, preferences, 1)} away
                        </p>
                      )}
                    </div>
                    <div onClick={(ev) => ev.stopPropagation()}>
                      <Link
                        to={`${ROUTE_PATHS.tripPlan}?origin=${encodeURIComponent(
                          cityQuery.trim() || 'Bengaluru, Karnataka'
                        )}&destination=${encodeURIComponent(spot.name)}&destLat=${spot.lat}&destLon=${spot.lon}`}
                      >
                        <Button variant="secondary" size="sm">
                          Route
                        </Button>
                      </Link>
                    </div>
                  </div>
                );
              })
            )}
          </div>
        </div>
      </Card>
    </div>
  );
}
