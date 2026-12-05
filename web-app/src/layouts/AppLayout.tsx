import { useState } from 'react';
import { Bot, Compass, LayoutDashboard, User } from 'lucide-react';
import { NavLink, Outlet } from 'react-router-dom';
import { ToastViewport } from '../components';
import { VoiceAssistantButton } from '../components/ai';
import { ROUTE_PATHS } from '../routes/paths';
import { Navbar } from './Navbar';
import { Sidebar } from './Sidebar';

const MOBILE_TAB_ITEMS = [
  { to: ROUTE_PATHS.dashboard, label: 'Home', icon: LayoutDashboard, end: true },
  { to: ROUTE_PATHS.trips, label: 'Explore', icon: Compass, end: false },
  { to: ROUTE_PATHS.mechanic, label: 'Mechanic', icon: Bot, end: false },
  { to: ROUTE_PATHS.profile, label: 'Profile', icon: User, end: false },
];

export function AppLayout() {
  const [isMobileSidebarOpen, setIsMobileSidebarOpen] = useState(false);

  return (
    <div className="min-h-screen bg-midnight text-ink-primary flex">
      <Sidebar
        isMobileOpen={isMobileSidebarOpen}
        onCloseMobile={() => setIsMobileSidebarOpen(false)}
      />

      <div className="flex-1 min-w-0 flex flex-col">
        <Navbar onOpenMobileMenu={() => setIsMobileSidebarOpen(true)} />

        <main className="flex-1 w-full max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-6 pb-24 lg:pb-8">
          <Outlet />
        </main>
      </div>

      {/* Compact Mobile Bottom Bar mirroring Android 4-tab cockpit */}
      <nav
        aria-label="Mobile Quick Navigation"
        className="fixed bottom-0 inset-x-0 z-30 lg:hidden border-t border-divider bg-graphite/95 backdrop-blur-sm"
      >
        <div className="grid grid-cols-4 h-16">
          {MOBILE_TAB_ITEMS.map((item) => {
            const Icon = item.icon;
            return (
              <NavLink
                key={item.to}
                to={item.to}
                end={item.end}
                className={({ isActive }) =>
                  [
                    'flex flex-col items-center justify-center gap-1 text-[11px] font-medium transition-colors',
                    isActive ? 'text-brand font-bold' : 'text-ink-secondary',
                  ].join(' ')
                }
              >
                <Icon className="w-4 h-4" />
                <span>{item.label}</span>
              </NavLink>
            );
          })}
        </div>
      </nav>

      <VoiceAssistantButton />
      <ToastViewport />
    </div>
  );
}
