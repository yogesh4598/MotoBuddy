import { useEffect, useMemo, useState } from 'react';
import {
  Activity,
  ArrowRight,
  Bike,
  Bot,
  Compass,
  FileText,
  Fuel,
  LayoutDashboard,
  MapPin,
  Navigation,
  Route,
  Search,
  ShieldAlert,
  Sparkles,
  Wrench,
} from 'lucide-react';
import { useNavigate } from 'react-router-dom';
import { ROUTE_PATHS } from '../routes/paths';
import { BIKE_SPECS_CATALOG } from '../utilities/bikeSpecsCatalog';

interface CommandPaletteModalProps {
  isOpen: boolean;
  onClose: () => void;
}

interface PaletteItem {
  id: string;
  title: string;
  subtitle: string;
  badge: string;
  to: string;
  icon: typeof LayoutDashboard;
  accent?: 'brand' | 'cyan' | 'danger' | 'neutral';
}

const ROUTE_COMMANDS: PaletteItem[] = [
  { id: 'dash', title: 'Dashboard Telemetry', subtitle: 'KPI strip, part health forecasts & weather', badge: 'Page', to: ROUTE_PATHS.dashboard, icon: LayoutDashboard, accent: 'brand' },
  { id: 'live', title: 'Start Live GPS Ride', subtitle: 'Speedometer, lean coach & turn-by-turn tracking', badge: 'Ride', to: ROUTE_PATHS.tripLive, icon: Navigation, accent: 'brand' },
  { id: 'plan', title: 'Route Planner', subtitle: 'MapLibre + OSRM multi-stop route builder', badge: 'Maps', to: ROUTE_PATHS.tripPlan, icon: Route, accent: 'cyan' },
  { id: 'nearby', title: 'Nearby Services', subtitle: 'Find fuel stations, repair workshops & hospitals', badge: 'Maps', to: ROUTE_PATHS.nearby, icon: MapPin, accent: 'cyan' },
  { id: 'garage', title: 'My Bike & Factory Specs', subtitle: `Inspect ${BIKE_SPECS_CATALOG.length}-bike database or add by photo`, badge: 'Garage', to: ROUTE_PATHS.garage, icon: Bike, accent: 'brand' },
  { id: 'service', title: 'Service Bills & Logbook', subtitle: 'Scan receipts & calibrate component lifespans', badge: 'Garage', to: ROUTE_PATHS.serviceHistory, icon: Wrench },
  { id: 'aihub', title: 'AI Features Hub', subtitle: 'Photo ID, wear vision, acoustic FFT & bill OCR', badge: 'AI', to: ROUTE_PATHS.aiHub, icon: Sparkles, accent: 'cyan' },
  { id: 'mechanic', title: 'AI Mechanic Chat', subtitle: '16-domain fault diagnosis & Hinglish triage', badge: 'AI', to: ROUTE_PATHS.mechanic, icon: Bot, accent: 'cyan' },
  { id: 'diag', title: 'Diagnostics Console', subtitle: 'Quick wear & acoustic launchpad', badge: 'AI', to: ROUTE_PATHS.diagnostics, icon: Activity, accent: 'cyan' },
  { id: 'fuel', title: 'Fuel & Mileage Monitor', subtitle: 'Log refills & detect efficiency anomalies', badge: 'Telemetry', to: ROUTE_PATHS.fuel, icon: Fuel },
  { id: 'trips', title: 'Explore Scenic Rides', subtitle: 'Curated highway loops & elevation passes', badge: 'Explore', to: ROUTE_PATHS.trips, icon: Compass },
  { id: 'docs', title: 'Vehicle Documents Vault', subtitle: 'RC, insurance & PUC expiry tracking', badge: 'Vault', to: ROUTE_PATHS.documents, icon: FileText },
  { id: 'sos', title: 'Safety & SOS Beacon', subtitle: 'Emergency 112/108 quick dial & ICE contacts', badge: 'SOS', to: ROUTE_PATHS.safety, icon: ShieldAlert, accent: 'danger' },
  { id: 'search', title: 'Full Search Hub', subtitle: 'Search trips, maintenance records & fuel logs', badge: 'Search', to: ROUTE_PATHS.search, icon: Search },
];

export function CommandPaletteModal({ isOpen, onClose }: CommandPaletteModalProps) {
  const navigate = useNavigate();
  const [query, setQuery] = useState('');
  const [activeIndex, setActiveIndex] = useState(0);

  useEffect(() => {
    if (!isOpen) return;
    setQuery('');
    setActiveIndex(0);
  }, [isOpen]);

  const items = useMemo<PaletteItem[]>(() => {
    const q = query.trim().toLowerCase();
    const matchedRoutes = !q
      ? ROUTE_COMMANDS
      : ROUTE_COMMANDS.filter(
          (item) =>
            item.title.toLowerCase().includes(q) ||
            item.subtitle.toLowerCase().includes(q) ||
            item.badge.toLowerCase().includes(q)
        );

    const matchedBikes: PaletteItem[] = q.length >= 2
      ? BIKE_SPECS_CATALOG.filter(
          (b) =>
            `${b.make} ${b.model}`.toLowerCase().includes(q) ||
            b.aliases.some((a) => a.toLowerCase().includes(q))
        )
          .slice(0, 5)
          .map((b) => ({
            id: `bike-${b.make}-${b.model}`,
            title: `${b.make} ${b.model}`,
            subtitle: `${b.engineOilGrade} · ${b.engineOilCapacity} · Cold PSI ${b.coldTyrePsiFront}/${b.coldTyrePsiRear}`,
            badge: 'Specs',
            to: `${ROUTE_PATHS.mechanic}?prompt=${encodeURIComponent(`Factory oil grade, tyre pressure and torque specs for ${b.make} ${b.model}`)}`,
            icon: Bike,
            accent: 'brand',
          }))
      : [];

    return [...matchedRoutes, ...matchedBikes].slice(0, 10);
  }, [query]);

  useEffect(() => {
    setActiveIndex(0);
  }, [query]);

  useEffect(() => {
    if (!isOpen) return;
    function onKey(e: KeyboardEvent) {
      if (e.key === 'Escape') {
        e.preventDefault();
        onClose();
      } else if (e.key === 'ArrowDown') {
        e.preventDefault();
        setActiveIndex((prev) => (items.length ? (prev + 1) % items.length : 0));
      } else if (e.key === 'ArrowUp') {
        e.preventDefault();
        setActiveIndex((prev) => (items.length ? (prev - 1 + items.length) % items.length : 0));
      } else if (e.key === 'Enter' && items[activeIndex]) {
        e.preventDefault();
        navigate(items[activeIndex].to);
        onClose();
      }
    }
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [isOpen, items, activeIndex, navigate, onClose]);

  if (!isOpen) return null;

  return (
    <div
      className="fixed inset-0 z-50 flex items-start justify-center pt-[12vh] px-4 bg-carbon/85 backdrop-blur-md"
      role="dialog"
      aria-modal="true"
      aria-label="Quick Command Palette"
      onClick={onClose}
    >
      <div
        className="w-full max-w-xl rounded-2xl border border-divider surface-anodized shadow-[0_28px_80px_-15px_rgba(0,0,0,0.9)] overflow-hidden animate-fade-slide"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-center gap-3 px-4 py-3.5 border-b border-subtle bg-graphite/60">
          <Search className="w-4 h-4 text-brand shrink-0" />
          <input
            autoFocus
            type="text"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            placeholder="Jump to page or search 60 motorcycles (e.g. Guerrilla 450, Z900, Mechanic)..."
            className="flex-1 bg-transparent text-sm text-ink-primary placeholder:text-ink-muted focus:outline-none"
          />
          <kbd className="hidden sm:inline-flex items-center rounded-md border border-divider bg-carbon px-1.5 py-0.5 font-mono text-[10px] text-ink-muted">
            ESC
          </kbd>
        </div>

        <div className="max-h-[55vh] overflow-y-auto p-2 space-y-1">
          {items.length === 0 ? (
            <div className="py-10 text-center text-xs text-ink-muted">
              No matching pages or motorcycle specs found.
            </div>
          ) : (
            items.map((item, idx) => {
              const Icon = item.icon;
              const isSelected = idx === activeIndex;
              return (
                <button
                  key={item.id}
                  type="button"
                  onMouseEnter={() => setActiveIndex(idx)}
                  onClick={() => {
                    navigate(item.to);
                    onClose();
                  }}
                  className={[
                    'w-full flex items-center justify-between gap-3 rounded-xl px-3 py-2.5 text-left transition-all cursor-pointer',
                    isSelected
                      ? 'bg-brand/14 border border-brand/40 text-ink-primary'
                      : 'border border-transparent text-ink-secondary hover:bg-elevated/60',
                  ].join(' ')}
                >
                  <div className="flex items-center gap-3 min-w-0">
                    <div
                      className={[
                        'h-8 w-8 rounded-lg border flex items-center justify-center shrink-0',
                        item.accent === 'cyan'
                          ? 'bg-cyan/12 border-cyan/35 text-cyan'
                          : item.accent === 'danger'
                            ? 'bg-surface-danger border-status-danger/45 text-status-danger'
                            : 'bg-brand/12 border-brand/35 text-brand',
                      ].join(' ')}
                    >
                      <Icon className="w-4 h-4" />
                    </div>
                    <div className="min-w-0">
                      <p className="text-sm font-bold text-ink-primary truncate">{item.title}</p>
                      <p className="text-xs text-ink-muted truncate">{item.subtitle}</p>
                    </div>
                  </div>
                  <div className="flex items-center gap-2 shrink-0">
                    <span className="rounded-md border border-divider bg-carbon/80 px-2 py-0.5 text-[10px] font-bold uppercase tracking-wider text-ink-secondary">
                      {item.badge}
                    </span>
                    <ArrowRight className={['w-3.5 h-3.5 transition-opacity', isSelected ? 'opacity-100 text-brand' : 'opacity-0'].join(' ')} />
                  </div>
                </button>
              );
            })
          )}
        </div>

        <div className="flex items-center justify-between px-4 py-2 border-t border-subtle bg-carbon/70 text-[11px] text-ink-muted">
          <span>Use ↑ ↓ to navigate · Enter to open</span>
          <span className="font-mono">MotoBuddy Quick Launch</span>
        </div>
      </div>
    </div>
  );
}
