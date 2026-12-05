import { useMemo, useState } from 'react';
import { Bell, Bike, Bot, LogOut, Menu, Search, User } from 'lucide-react';
import { Link, useNavigate } from 'react-router-dom';
import { Button, Modal } from '../components';
import { ROUTE_PATHS } from '../routes/paths';
import { useAuth } from '../store/authStore';
import { useRiderData } from '../store/riderDataStore';
import { useToast } from '../store/toastStore';
import {
  countActiveRiderAlerts,
  displayBikeTitle,
  formatOdometerUnit,
} from '../utilities/smartGarage';

interface NavbarProps {
  onOpenMobileMenu: () => void;
}

export function Navbar({ onOpenMobileMenu }: NavbarProps) {
  const { user, logout } = useAuth();
  const { activeBike, maintenance, fuelEntries, documents, contacts, preferences } =
    useRiderData();
  const { showToast } = useToast();

  const alertCount = useMemo(
    () =>
      countActiveRiderAlerts({
        motorcycle: activeBike,
        maintenance,
        fuelLogs: fuelEntries,
        documents,
        contacts,
      }),
    [activeBike, maintenance, fuelEntries, documents, contacts]
  );
  const navigate = useNavigate();
  const [confirmLogout, setConfirmLogout] = useState(false);
  const [isLoggingOut, setIsLoggingOut] = useState(false);

  async function handleConfirmLogout() {
    setIsLoggingOut(true);
    await logout();
    setIsLoggingOut(false);
    setConfirmLogout(false);
    showToast({ type: 'info', title: 'Signed out', message: 'Your rider session has ended.' });
    navigate(ROUTE_PATHS.login, { replace: true });
  }

  const displayName = user?.name || user?.email?.split('@')[0] || 'Rider Account';

  return (
    <>
      <header className="sticky top-0 z-30 h-16 border-b border-subtle bg-midnight/95 backdrop-blur-sm px-4 sm:px-6 flex items-center justify-between gap-4">
        <div className="flex items-center gap-3 min-w-0">
          <button
            type="button"
            onClick={onOpenMobileMenu}
            aria-label="Open navigation menu"
            className="lg:hidden rounded-xl border border-divider bg-graphite p-2 text-ink-primary hover:bg-elevated cursor-pointer"
          >
            <Menu className="w-5 h-5" />
          </button>

          <Link
            to={ROUTE_PATHS.search}
            className="hidden sm:flex items-center gap-2.5 h-9 w-64 md:w-80 rounded-xl border border-divider bg-graphite px-3.5 text-xs text-ink-muted hover:border-highlight hover:text-ink-secondary transition-colors"
          >
            <Search className="w-4 h-4 text-brand shrink-0" />
            <span className="truncate">Search routes, petrol pumps, services...</span>
          </Link>
        </div>

        <div className="flex items-center gap-2 sm:gap-3">
          <Link
            to={ROUTE_PATHS.search}
            aria-label="Search"
            className="sm:hidden rounded-xl border border-divider bg-graphite p-2 text-ink-secondary hover:text-ink-primary hover:bg-elevated transition-colors"
          >
            <Search className="w-4 h-4" />
          </Link>

          {activeBike && (
            <Link
              to={ROUTE_PATHS.garage}
              className="hidden xl:inline-flex items-center gap-1.5 rounded-xl border border-divider bg-graphite px-3 py-1.5 text-xs font-semibold text-ink-primary hover:border-brand/60 transition-colors max-w-[230px]"
              title="Active Motorcycle"
            >
              <Bike className="w-3.5 h-3.5 text-brand shrink-0" />
              <span className="truncate">{displayBikeTitle(activeBike)}</span>
              <span className="text-ink-muted tabular-nums shrink-0">
                · {formatOdometerUnit(activeBike.odometerKm, preferences)}
              </span>
            </Link>
          )}

          <Link
            to={ROUTE_PATHS.mechanic}
            className="hidden sm:inline-flex items-center gap-1.5 rounded-xl border border-cyan/40 bg-cyan/10 px-3 py-1.5 text-xs font-semibold text-cyan hover:bg-cyan/20 transition-colors"
          >
            <Bot className="w-4 h-4" />
            <span>AI Mechanic</span>
          </Link>

          <Link
            to={ROUTE_PATHS.notifications}
            aria-label={alertCount > 0 ? `${alertCount} notifications` : 'Notifications'}
            className="relative rounded-xl border border-divider bg-graphite p-2 text-ink-secondary hover:text-ink-primary hover:bg-elevated transition-colors"
          >
            <Bell className="w-4 h-4" />
            {alertCount > 0 && (
              <span className="absolute -top-1 -right-1 min-w-[17px] h-[17px] px-1 rounded-full bg-brand text-[10px] font-extrabold text-midnight flex items-center justify-center tabular-nums">
                {alertCount > 9 ? '9+' : alertCount}
              </span>
            )}
          </Link>

          <Link
            to={ROUTE_PATHS.profile}
            className="flex items-center gap-2 rounded-xl border border-divider bg-graphite pl-2 pr-3 py-1.5 text-xs font-semibold text-ink-primary hover:bg-elevated transition-colors max-w-[180px]"
          >
            <span className="h-6 w-6 rounded-lg bg-brand/20 text-brand flex items-center justify-center shrink-0">
              <User className="w-3.5 h-3.5" />
            </span>
            <span className="hidden md:inline truncate">{displayName}</span>
          </Link>

          <button
            type="button"
            onClick={() => setConfirmLogout(true)}
            title="Sign Out"
            aria-label="Sign Out"
            className="rounded-xl border border-divider bg-graphite p-2 text-ink-secondary hover:text-status-danger hover:border-status-danger/50 hover:bg-surface-danger transition-colors cursor-pointer"
          >
            <LogOut className="w-4 h-4" />
          </button>
        </div>
      </header>

      <Modal
        isOpen={confirmLogout}
        onClose={() => setConfirmLogout(false)}
        title="Sign Out of MotoBuddy 2?"
        subtitle="Clears your local authentication session"
        size="sm"
        footer={
          <>
            <Button variant="ghost" onClick={() => setConfirmLogout(false)} disabled={isLoggingOut}>
              Cancel
            </Button>
            <Button variant="danger" isLoading={isLoggingOut} onClick={handleConfirmLogout}>
              Sign Out
            </Button>
          </>
        }
      >
        <p className="text-sm text-ink-secondary">
          Your bikes, trips, fuel logs, and service bills remain safely saved in your MySQL account.
        </p>
      </Modal>
    </>
  );
}
