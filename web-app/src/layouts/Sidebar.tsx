import {
  Activity,
  Award,
  Bell,
  Bike,
  Bot,
  CloudSun,
  Compass,
  FileText,
  Fuel,
  History,
  Info,
  LayoutDashboard,
  MapPin,
  Navigation,
  PhoneCall,
  Route,
  Settings,
  ShieldAlert,
  Sparkles,
  User,
  Wrench,
  X,
} from 'lucide-react';
import { NavLink } from 'react-router-dom';
import { ROUTE_PATHS } from '../routes/paths';

interface NavGroup {
  label: string;
  items: {
    to: string;
    label: string;
    icon: typeof LayoutDashboard;
    end?: boolean;
  }[];
}

const NAV_GROUPS: NavGroup[] = [
  {
    label: 'Cockpit & Touring',
    items: [
      { to: ROUTE_PATHS.dashboard, label: 'Dashboard', icon: LayoutDashboard, end: true },
      { to: ROUTE_PATHS.trips, label: 'Explore Trips', icon: Compass, end: true },
      { to: ROUTE_PATHS.tripPlan, label: 'Route Planner', icon: Route },
      { to: ROUTE_PATHS.tripLive, label: 'Live GPS Ride', icon: Navigation },
      { to: ROUTE_PATHS.tripHistory, label: 'Trip History', icon: History },
      { to: ROUTE_PATHS.fuel, label: 'Fuel & Mileage', icon: Fuel },
      { to: ROUTE_PATHS.weather, label: 'Weather & Roads', icon: CloudSun },
      { to: ROUTE_PATHS.nearby, label: 'Nearby Services', icon: MapPin },
    ],
  },
  {
    label: 'Garage & AI Suite',
    items: [
      { to: ROUTE_PATHS.garage, label: 'My Bike & Specs', icon: Bike },
      { to: ROUTE_PATHS.serviceHistory, label: 'Service Bills & Log', icon: Wrench },
      { to: ROUTE_PATHS.aiHub, label: 'AI Features Hub', icon: Sparkles },
      { to: ROUTE_PATHS.mechanic, label: 'AI Mechanic Chat', icon: Bot },
      { to: ROUTE_PATHS.diagnostics, label: 'Diagnostics', icon: Activity },
    ],
  },
  {
    label: 'Safety & Rider',
    items: [
      { to: ROUTE_PATHS.safety, label: 'Safety & SOS', icon: ShieldAlert },
      { to: ROUTE_PATHS.documents, label: 'Vehicle Docs', icon: FileText },
      { to: ROUTE_PATHS.contacts, label: 'ICE Contacts', icon: PhoneCall },
      { to: ROUTE_PATHS.notifications, label: 'Notifications', icon: Bell },
      { to: ROUTE_PATHS.profile, label: 'Rider Profile', icon: User },
      { to: ROUTE_PATHS.achievements, label: 'Achievements', icon: Award },
      { to: ROUTE_PATHS.preferences, label: 'App Preferences', icon: Settings },
      { to: ROUTE_PATHS.about, label: 'About MotoBuddy', icon: Info },
    ],
  },
];

interface SidebarProps {
  isMobileOpen: boolean;
  onCloseMobile: () => void;
}

export function Sidebar({ isMobileOpen, onCloseMobile }: SidebarProps) {
  const navContent = (
    <div className="flex h-full flex-col glass-rail border-r border-divider">
      {/* Brand Header */}
      <div className="flex items-center justify-between px-5 h-16 border-b border-subtle shrink-0">
        <NavLink to={ROUTE_PATHS.dashboard} onClick={onCloseMobile} className="flex items-center gap-3 group">
          <div className="h-9 w-9 rounded-xl bg-gradient-to-br from-brand-light via-brand to-brand-deep text-midnight flex items-center justify-center shadow-[0_6px_18px_-4px_rgba(255,107,0,0.75)] group-hover:scale-105 transition-transform">
            <Bike className="w-5 h-5" />
          </div>
          <div>
            <span className="block text-sm font-extrabold tracking-tight text-ink-primary">
              MotoBuddy 2
            </span>
            <span className="block text-[10px] font-bold uppercase tracking-[0.14em] text-brand">
              Telemetry OS
            </span>
          </div>
        </NavLink>

        <button
          type="button"
          onClick={onCloseMobile}
          aria-label="Close navigation menu"
          className="lg:hidden rounded-lg p-1.5 text-ink-muted hover:text-ink-primary hover:bg-elevated cursor-pointer"
        >
          <X className="w-5 h-5" />
        </button>
      </div>

      {/* Scrollable Nav Groups */}
      <nav aria-label="Primary Navigation" className="flex-1 overflow-y-auto px-3 py-4 space-y-6">
        {NAV_GROUPS.map((group) => (
          <div key={group.label}>
            <p className="px-3 mb-2 text-[10px] font-bold uppercase tracking-[0.14em] text-ink-muted">
              {group.label}
            </p>
            <ul className="space-y-1">
              {group.items.map((item) => {
                const Icon = item.icon;
                return (
                  <li key={item.to}>
                    <NavLink
                      to={item.to}
                      end={item.end}
                      onClick={onCloseMobile}
                      className={({ isActive }) =>
                        [
                          'group relative flex items-center gap-3 rounded-xl px-3 py-2 text-sm font-medium transition-all duration-300 ease-[cubic-bezier(0.34,1.56,0.64,1)]',
                          isActive
                            ? 'bg-gradient-to-r from-brand/22 to-brand/8 text-brand border border-brand/45 font-semibold shadow-[0_4px_0_-1px_#592500,0_10px_22px_-8px_rgba(255,107,0,0.65)] translate-x-1 scale-[1.03]'
                            : 'text-ink-secondary hover:text-ink-primary hover:bg-elevated/70 hover:translate-x-0.5 border border-transparent',
                        ].join(' ')
                      }
                    >
                      {({ isActive }) => (
                        <>
                          <Icon
                            className={[
                              'w-4 h-4 shrink-0 transition-transform duration-300 ease-[cubic-bezier(0.34,1.56,0.64,1)]',
                              isActive ? 'scale-125 -rotate-6 text-brand' : 'group-hover:scale-110',
                            ].join(' ')}
                          />
                          <span className="truncate">{item.label}</span>
                        </>
                      )}
                    </NavLink>
                  </li>
                );
              })}
            </ul>
          </div>
        ))}
      </nav>

      {/* Bottom Quick SOS Link */}
      <div className="p-3 border-t border-subtle shrink-0">
        <NavLink
          to={ROUTE_PATHS.safety}
          onClick={onCloseMobile}
          className="flex items-center justify-between rounded-xl border border-status-danger/50 bg-surface-danger px-3.5 py-2.5 text-xs font-bold text-status-danger hover:bg-status-danger/20 transition-colors"
        >
          <span className="flex items-center gap-2">
            <ShieldAlert className="w-4 h-4 shrink-0" />
            Emergency SOS Beacon
          </span>
          <span className="rounded bg-status-danger/20 px-1.5 py-0.5 text-[10px]">112</span>
        </NavLink>
      </div>
    </div>
  );

  return (
    <>
      {/* Desktop Persistent Sidebar */}
      <aside className="hidden lg:block lg:w-64 lg:shrink-0 lg:sticky lg:top-0 lg:h-screen">
        {navContent}
      </aside>

      {/* Mobile & Tablet Drawer */}
      {isMobileOpen && (
        <div className="fixed inset-0 z-40 lg:hidden flex">
          <div
            className="fixed inset-0 bg-carbon/80 backdrop-blur-xs"
            onClick={onCloseMobile}
            aria-hidden="true"
          />
          <aside className="relative z-10 w-72 max-w-[85vw] h-full animate-fade-slide">
            {navContent}
          </aside>
        </div>
      )}
    </>
  );
}
