import { useCallback, useEffect, useState } from 'react';
import {
  CloudRain,
  Droplets,
  Eye,
  LocateFixed,
  Search,
  ShieldCheck,
  Sun,
  Thermometer,
  Wind,
} from 'lucide-react';
import {
  Badge,
  Button,
  Card,
  Input,
  PageHeader,
  SectionHeader,
  StatTile,
} from '../../components';
import { publicGeoWeatherService } from '../../services';
import { useToast } from '../../store';
import type { LiveWeatherReport } from '../../types';

export function WeatherPage() {
  const { showToast } = useToast();
  const [cityInput, setCityInput] = useState('Bengaluru, Karnataka');
  const [weather, setWeather] = useState<LiveWeatherReport | null>(null);
  const [isLoading, setIsLoading] = useState(false);

  const loadForCity = useCallback(
    async (query: string) => {
      if (!query.trim()) return;
      setIsLoading(true);
      try {
        const coords = await publicGeoWeatherService.geocodeLocation(query.trim());
        if (!coords) {
          showToast({ type: 'warning', title: 'City not found', message: `Could not locate "${query}".` });
          setIsLoading(false);
          return;
        }
        const report = await publicGeoWeatherService.fetchLiveWeather(
          coords.lat,
          coords.lon,
          query.trim()
        );
        setWeather(report);
      } catch (err) {
        showToast({
          type: 'error',
          title: 'Weather lookup failed',
          message: err instanceof Error ? err.message : 'Unable to reach Open-Meteo.',
        });
      } finally {
        setIsLoading(false);
      }
    },
    [showToast]
  );

  async function handleUseGps() {
    if (!('geolocation' in navigator)) {
      showToast({ type: 'warning', title: 'GPS unavailable', message: 'Browser geolocation missing.' });
      return;
    }
    setIsLoading(true);
    try {
      const pos = await new Promise<GeolocationPosition>((resolve, reject) => {
        navigator.geolocation.getCurrentPosition(resolve, reject, {
          enableHighAccuracy: false,
          timeout: 8000,
        });
      });
      const label = await publicGeoWeatherService.reverseGeocode(
        pos.coords.latitude,
        pos.coords.longitude
      );
      setCityInput(label);
      const report = await publicGeoWeatherService.fetchLiveWeather(
        pos.coords.latitude,
        pos.coords.longitude,
        label
      );
      setWeather(report);
    } catch {
      showToast({ type: 'error', title: 'Location error', message: 'Allow GPS or search by city name.' });
    } finally {
      setIsLoading(false);
    }
  }

  useEffect(() => {
    void loadForCity('Bengaluru, Karnataka');
  }, [loadForCity]);

  const windWarning = (weather?.windSpeed ?? 0) >= 35;
  const lowVis = (weather?.visibilityKm ?? 10) < 3;

  return (
    <div className="space-y-6">
      <PageHeader
        kicker="Open-Meteo Telemetry"
        title="Weather & Road Conditions"
        description="Real-time temperature, crosswind speeds, precipitation probability, visibility, and two-wheeler grip advisories."
        actions={
          <Button
            variant="cyan"
            size="sm"
            leftIcon={<LocateFixed className="w-3.5 h-3.5" />}
            onClick={() => void handleUseGps()}
            isLoading={isLoading}
          >
            Use My GPS
          </Button>
        }
      />

      <Card>
        <form
          onSubmit={(e) => {
            e.preventDefault();
            void loadForCity(cityInput);
          }}
          className="flex flex-col sm:flex-row gap-2.5"
        >
          <div className="flex-1">
            <Input
              placeholder="Enter destination city or mountain pass..."
              value={cityInput}
              onChange={(e) => setCityInput(e.target.value)}
              leftIcon={<Search className="w-4 h-4" />}
            />
          </div>
          <Button type="submit" variant="primary" isLoading={isLoading}>
            Check Riding Weather
          </Button>
        </form>
      </Card>

      {weather && (
        <>
          <Card accent={weather.isWetRoadCaution ? 'warning' : 'cyan'}>
            <div className="flex flex-wrap items-center justify-between gap-4">
              <div className="flex items-center gap-4">
                <div className="h-14 w-14 rounded-2xl bg-cyan/15 text-cyan flex items-center justify-center">
                  {weather.isWetRoadCaution ? (
                    <CloudRain className="w-8 h-8 text-status-warning" />
                  ) : (
                    <Sun className="w-8 h-8" />
                  )}
                </div>
                <div>
                  <Badge tone={weather.isWetRoadCaution ? 'warning' : 'success'}>
                    {weather.isWetRoadCaution ? 'Wet Tarmac Caution' : 'Good Riding Window'}
                  </Badge>
                  <h2 className="text-xl font-extrabold text-ink-primary mt-1">
                    {weather.locationName}
                  </h2>
                  <p className="text-sm text-ink-secondary">{weather.conditionText}</p>
                </div>
              </div>
              <div className="text-right">
                <p className="text-4xl font-extrabold tabular-nums text-ink-primary">
                  {Math.round(weather.temperature)}°C
                </p>
                <p className="text-xs text-ink-muted">
                  Feels like {Math.round(weather.apparentTemp)}°C
                </p>
              </div>
            </div>
          </Card>

          <div className="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-4 gap-4">
            <StatTile
              label="Crosswind Speed"
              value={`${Math.round(weather.windSpeed)} km/h`}
              helper={windWarning ? 'Strong gusts — steady fairing grip' : 'Calm crosswinds'}
              tone={windWarning ? 'warning' : 'cyan'}
              icon={<Wind className="w-4 h-4" />}
            />
            <StatTile
              label="Rain Probability"
              value={
                weather.rainProbPercentage !== null ? `${weather.rainProbPercentage}%` : 'Live Clear'
              }
              helper="Hourly Open-Meteo window"
              tone={weather.isWetRoadCaution ? 'warning' : 'neutral'}
              icon={<Droplets className="w-4 h-4" />}
            />
            <StatTile
              label="Visibility"
              value={weather.visibilityKm !== null ? `${weather.visibilityKm.toFixed(1)} km` : '10+ km'}
              helper={lowVis ? 'Low visibility — fog/high-vis vest' : 'Clear horizon'}
              tone={lowVis ? 'warning' : 'success'}
              icon={<Eye className="w-4 h-4" />}
            />
            <StatTile
              label="Humidity"
              value={`${weather.humidity}% RH`}
              helper="Visor anti-fog consideration"
              tone="neutral"
              icon={<Thermometer className="w-4 h-4" />}
            />
          </div>

          <Card>
            <SectionHeader title="Two-Wheeler Gear & Safety Advisory" />
            <div className="mt-4 grid grid-cols-1 md:grid-cols-3 gap-3 text-xs">
              <div className="rounded-xl border border-subtle bg-graphite p-3.5 space-y-1">
                <p className="font-bold text-ink-primary flex items-center gap-1.5">
                  <ShieldCheck className="w-4 h-4 text-brand" />
                  Braking &amp; Lean Angle
                </p>
                <p className="text-ink-secondary leading-relaxed">
                  {weather.isWetRoadCaution
                    ? 'Increase following distance by 2x, reduce lean angles on white lane paint, and pre-load rear brake gently before corners.'
                    : 'Dry surface grip looks nominal. Verify cold tyre PSI before spirited riding.'}
                </p>
              </div>
              <div className="rounded-xl border border-subtle bg-graphite p-3.5 space-y-1">
                <p className="font-bold text-ink-primary flex items-center gap-1.5">
                  <Wind className="w-4 h-4 text-cyan" />
                  Wind &amp; Bridge Crossings
                </p>
                <p className="text-ink-secondary leading-relaxed">
                  {windWarning
                    ? 'Elevated crosswinds detected. Relax shoulder grip on handlebars and anticipate buffeting past heavy trucks.'
                    : 'Wind speeds are mild; standard highway touring stability expected.'}
                </p>
              </div>
              <div className="rounded-xl border border-subtle bg-graphite p-3.5 space-y-1">
                <p className="font-bold text-ink-primary flex items-center gap-1.5">
                  <Droplets className="w-4 h-4 text-status-success" />
                  Rider Hydration &amp; Gear
                </p>
                <p className="text-ink-secondary leading-relaxed">
                  {weather.temperature >= 32
                    ? 'High ambient heat inside helmet/jacket. Carry water and use perforated mesh vents.'
                    : weather.temperature <= 14
                      ? 'Cool air chill at highway speed. Use thermal base layers and windproof gloves.'
                      : 'Comfortable thermal window for ventilated riding jackets.'}
                </p>
              </div>
            </div>
          </Card>
        </>
      )}
    </div>
  );
}
