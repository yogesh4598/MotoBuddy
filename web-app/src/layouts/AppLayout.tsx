import { useState } from 'react';
import { Bot, Compass, LayoutDashboard, User } from 'lucide-react';
import { NavLink, Outlet, useLocation } from 'react-router-dom';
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
  const location = useLocation();

  return (
    <div className="min-h-screen bg-midnight text-ink-primary flex">
      <Sidebar
        isMobileOpen={isMobileSidebarOpen}
        onCloseMobile={() => setIsMobileSidebarOpen(false)}
      />

      <div className="flex-1 min-w-0 flex flex-col">
        <Navbar onOpenMobileMenu={() => setIsMobileSidebarOpen(true)} />

        <main className="flex-1 w-full max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-6 pb-24 lg:pb-8">
          <div key={location.pathname} className="animate-fade-slide">
            <Outlet />
          </div>
        </main>
      </div>

      {/* Compact Mobile Bottom Bar mirroring Android 4-tab cockpit */}
      <nav
        aria-label="Mobile Quick Navigation"
        className="fixed bottom-0 inset-x-0 z-30 lg:hidden border-t border-divider glass-rail"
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
                    'flex flex-col items-center justify-center gap-0.5 text-[11px] font-medium transition-all duration-300 ease-[cubic-bezier(0.34,1.56,0.64,1)]',
                    isActive ? 'text-brand font-bold' : 'text-ink-secondary hover:text-ink-primary',
                  ].join(' ')
                }
              >
                {({ isActive }) => (
                  <>
                    <span
                      className={[
                        'inline-flex items-center justify-center rounded-xl transition-all duration-300 ease-[cubic-bezier(0.34,1.56,0.64,1)]',
                        isActive
                          ? 'bg-brand text-midnight px-3 py-1 -translate-y-1.5 scale-110 shadow-[0_3px_0_#A64300,0_8px_18px_-4px_rgba(255,107,0,0.7)]'
                          : 'p-1',
                      ].join(' ')}
                    >
                      <Icon className="w-4 h-4" />
                    </span>
                    <span className={isActive ? '-translate-y-0.5' : ''}>{item.label}</span>
                  </>
                )}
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
