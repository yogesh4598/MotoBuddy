import { useCallback, useEffect, useState } from 'react';
import { ExternalLink, Fuel, Hospital, LocateFixed, Mountain, Search, Wrench } from 'lucide-react';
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
import { MotoMapView } from '../../components/maps';
import { ROUTE_PATHS } from '../../routes/paths';
import { publicGeoWeatherService } from '../../services';
import { useRiderData, useToast } from '../../store';
import type { GeoPlaceResult } from '../../types';
import { formatDistanceUnit } from '../../utilities/smartGarage';

type ServiceCategory = 'fuel' | 'repair' | 'hospital' | 'viewpoint';

const CATEGORIES: { key: ServiceCategory; label: string; color: string }[] = [
  { key: 'fuel', label: 'Petrol Pumps', color: '#FF6B00' },
  { key: 'repair', label: 'Bike Workshops', color: '#00D4FF' },
  { key: 'hospital', label: 'Hospitals', color: '#FF4D57' },
  { key: 'viewpoint', label: 'Scenic Stops', color: '#2ED573' },
];

export function NearbyServicesPage() {
  const { preferences } = useRiderData();
  const { showToast } = useToast();

  const [category, setCategory] = useState<ServiceCategory>('fuel');
  const [cityQuery, setCityQuery] = useState('Bengaluru, Karnataka');
  const [center, setCenter] = useState({ lat: 12.9716, lon: 77.5946 });
  const [places, setPlaces] = useState<GeoPlaceResult[]>([]);
  const [isLoading, setIsLoading] = useState(false);

  const searchCategory = useCallback(
    async (cat: ServiceCategory, coords: { lat: number; lon: number }) => {
      setIsLoading(true);
      try {
        const res = await publicGeoWeatherService.searchNearbyOverpass(
          cat,
          coords.lat,
          coords.lon,
          8000
        );
        setPlaces(res);
      } catch (err) {
        showToast({
          type: 'error',
          title: 'Overpass search failed',
          message: err instanceof Error ? err.message : 'Unable to fetch nearby POIs.',
        });
      } finally {
        setIsLoading(false);
      }
    },
    [showToast]
  );

  useEffect(() => {
    void searchCategory(category, center);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [category]);

  async function handleCitySearch(e: React.FormEvent) {
    e.preventDefault();
    if (!cityQuery.trim()) return;
    setIsLoading(true);
    try {
      const geo = await publicGeoWeatherService.geocodeLocation(cityQuery.trim());
      if (!geo) {
        showToast({ type: 'warning', title: 'Location not found', message: cityQuery });
        setIsLoading(false);
        return;
      }
      setCenter(geo);
      await searchCategory(category, geo);
    } finally {
      setIsLoading(false);
    }
  }

  async function handleUseGps() {
    if (!('geolocation' in navigator)) return;
    setIsLoading(true);
    try {
      const pos = await new Promise<GeolocationPosition>((resolve, reject) => {
        navigator.geolocation.getCurrentPosition(resolve, reject, {
          enableHighAccuracy: true,
          timeout: 8000,
        });
      });
      const coords = { lat: pos.coords.latitude, lon: pos.coords.longitude };
      setCenter(coords);
      const label = await publicGeoWeatherService.reverseGeocode(coords.lat, coords.lon);
      setCityQuery(label);
      await searchCategory(category, coords);
    } catch {
      showToast({ type: 'error', title: 'GPS denied', message: 'Allow browser location or enter a city.' });
      setIsLoading(false);
    }
  }

  const activeColor = CATEGORIES.find((c) => c.key === category)?.color ?? '#00D4FF';

  return (
    <div className="space-y-6">
      <PageHeader
        kicker="Overpass API Live Locator"
        title="Nearby Rider Services"
        description="Locate nearby petrol bunks, motorcycle repair workshops, hospitals, and scenic viewpoints around your live GPS or chosen city."
        actions={
          <Button
            variant="cyan"
            size="sm"
            leftIcon={<LocateFixed className="w-3.5 h-3.5" />}
            onClick={() => void handleUseGps()}
            isLoading={isLoading}
          >
            Locate Near Me
          </Button>
        }
      />

      <Card>
        <div className="flex flex-wrap items-center gap-2 mb-4">
          {CATEGORIES.map((item) => {
            const Icon =
              item.key === 'fuel'
                ? Fuel
                : item.key === 'repair'
                  ? Wrench
                  : item.key === 'hospital'
                    ? Hospital
                    : Mountain;
            return (
              <Button
                key={item.key}
                variant={category === item.key ? 'primary' : 'secondary'}
                size="sm"
                leftIcon={<Icon className="w-3.5 h-3.5" />}
                onClick={() => setCategory(item.key)}
              >
                {item.label}
              </Button>
            );
          })}
        </div>

        <form onSubmit={(e) => void handleCitySearch(e)} className="flex flex-col sm:flex-row gap-2.5">
          <div className="flex-1">
            <Input
              placeholder="Search around city or highway town..."
              value={cityQuery}
              onChange={(e) => setCityQuery(e.target.value)}
              leftIcon={<Search className="w-4 h-4" />}
            />
          </div>
          <Button type="submit" variant="primary" isLoading={isLoading}>
            Scan Radius
          </Button>
        </form>
      </Card>

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        <div className="lg:col-span-7">
          <MotoMapView
            center={center}
            zoom={12}
            className="h-[440px]"
            markers={places.map((p) => ({
              id: p.id,
              lat: p.lat,
              lon: p.lon,
              title: p.name,
              subtitle: p.address,
              color: activeColor,
            }))}
          />
        </div>

        <Card className="lg:col-span-5">
          <SectionHeader
            title={`Nearby Results (${places.length})`}
            subtitle="Sorted by nearest straight-line distance"
          />
          <div className="mt-4 space-y-2.5 max-h-[380px] overflow-y-auto pr-1">
            {places.length === 0 ? (
              <EmptyState
                icon={<Search className="w-5 h-5" />}
                title="No places found in 8 km"
                description="Try switching category or searching a nearby town center."
              />
            ) : (
              places.map((place) => (
                <div
                  key={place.id}
                  className="rounded-xl border border-subtle bg-graphite p-3.5 space-y-2"
                >
                  <div className="flex items-start justify-between gap-2">
                    <div className="min-w-0">
                      <p className="text-sm font-bold text-ink-primary truncate">{place.name}</p>
                      <p className="text-xs text-ink-muted truncate">{place.address}</p>
                    </div>
                    {place.distanceKm !== undefined && (
                      <Badge tone="cyan">
                        {formatDistanceUnit(place.distanceKm, preferences, 1)}
                      </Badge>
                    )}
                  </div>
                  <div className="flex items-center justify-between gap-2 pt-1">
                    <a
                      href={`https://www.openstreetmap.org/?mlat=${place.lat}&mlon=${place.lon}#map=16/${place.lat}/${place.lon}`}
                      target="_blank"
                      rel="noreferrer"
                      className="inline-flex items-center gap-1 text-xs font-semibold text-cyan hover:underline"
                    >
                      Open Map Pin
                      <ExternalLink className="w-3 h-3" />
                    </a>
                    <Link
                      to={`${ROUTE_PATHS.tripPlan}?destination=${encodeURIComponent(place.name)}`}
                    >
                      <Button variant="secondary" size="sm">
                        Route Here
                      </Button>
                    </Link>
                  </div>
                </div>
              ))
            )}
          </div>
        </Card>
      </div>
    </div>
  );
}
