import { Suspense, lazy } from 'react';
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { CardSkeleton } from '../components';
import { AppLayout, AuthLayout } from '../layouts';
import { ROUTE_PATHS } from './paths';
import { ProtectedRoute, PublicOnlyRoute } from './ProtectedRoute';

const LoginPage = lazy(() =>
  import('../pages/auth/LoginPage').then((m) => ({ default: m.LoginPage }))
);
const RegisterPage = lazy(() =>
  import('../pages/auth/RegisterPage').then((m) => ({ default: m.RegisterPage }))
);
const ForgotPasswordPage = lazy(() =>
  import('../pages/auth/ForgotPasswordPage').then((m) => ({ default: m.ForgotPasswordPage }))
);

const DashboardPage = lazy(() =>
  import('../pages/DashboardPage').then((m) => ({ default: m.DashboardPage }))
);
const GaragePage = lazy(() =>
  import('../pages/garage/GaragePage').then((m) => ({ default: m.GaragePage }))
);
const ServiceHistoryPage = lazy(() =>
  import('../pages/garage/ServiceHistoryPage').then((m) => ({ default: m.ServiceHistoryPage }))
);
const TripsExplorePage = lazy(() =>
  import('../pages/touring/TripsExplorePage').then((m) => ({ default: m.TripsExplorePage }))
);
const RoutePlannerPage = lazy(() =>
  import('../pages/touring/RoutePlannerPage').then((m) => ({ default: m.RoutePlannerPage }))
);
const LiveRidePage = lazy(() =>
  import('../pages/touring/LiveRidePage').then((m) => ({ default: m.LiveRidePage }))
);
const TripHistoryPage = lazy(() =>
  import('../pages/touring/TripHistoryPage').then((m) => ({ default: m.TripHistoryPage }))
);
const FuelPage = lazy(() =>
  import('../pages/touring/FuelPage').then((m) => ({ default: m.FuelPage }))
);
const WeatherPage = lazy(() =>
  import('../pages/touring/WeatherPage').then((m) => ({ default: m.WeatherPage }))
);
const NearbyServicesPage = lazy(() =>
  import('../pages/touring/NearbyServicesPage').then((m) => ({ default: m.NearbyServicesPage }))
);
const SearchPage = lazy(() =>
  import('../pages/touring/SearchPage').then((m) => ({ default: m.SearchPage }))
);
const AiHubPage = lazy(() =>
  import('../pages/ai/AiHubPage').then((m) => ({ default: m.AiHubPage }))
);
const MechanicPage = lazy(() =>
  import('../pages/ai/MechanicPage').then((m) => ({ default: m.MechanicPage }))
);
const DiagnosticsPage = lazy(() =>
  import('../pages/ai/DiagnosticsPage').then((m) => ({ default: m.DiagnosticsPage }))
);
const SafetyPage = lazy(() =>
  import('../pages/safety/SafetyPage').then((m) => ({ default: m.SafetyPage }))
);
const DocumentsPage = lazy(() =>
  import('../pages/safety/DocumentsPage').then((m) => ({ default: m.DocumentsPage }))
);
const ContactsPage = lazy(() =>
  import('../pages/safety/ContactsPage').then((m) => ({ default: m.ContactsPage }))
);
const NotificationsPage = lazy(() =>
  import('../pages/profile/NotificationsPage').then((m) => ({ default: m.NotificationsPage }))
);
const ProfilePage = lazy(() =>
  import('../pages/profile/ProfilePage').then((m) => ({ default: m.ProfilePage }))
);
const AchievementsPage = lazy(() =>
  import('../pages/profile/AchievementsPage').then((m) => ({ default: m.AchievementsPage }))
);
const PreferencesPage = lazy(() =>
  import('../pages/profile/PreferencesPage').then((m) => ({ default: m.PreferencesPage }))
);
const AboutPage = lazy(() =>
  import('../pages/profile/AboutPage').then((m) => ({ default: m.AboutPage }))
);

function RouteLoadingFallback() {
  return (
    <div className="space-y-4">
      <CardSkeleton lines={2} />
      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
        <CardSkeleton lines={3} />
        <CardSkeleton lines={3} />
      </div>
    </div>
  );
}

export function AppRouter() {
  return (
    <BrowserRouter>
      <Suspense fallback={<RouteLoadingFallback />}>
        <Routes>
          {/* Public-Only Authentication Routes */}
          <Route element={<PublicOnlyRoute />}>
            <Route element={<AuthLayout />}>
              <Route path={ROUTE_PATHS.login} element={<LoginPage />} />
              <Route path={ROUTE_PATHS.register} element={<RegisterPage />} />
              <Route path={ROUTE_PATHS.forgotPassword} element={<ForgotPasswordPage />} />
            </Route>
          </Route>

          {/* Protected Rider Application Routes */}
          <Route element={<ProtectedRoute />}>
            <Route element={<AppLayout />}>
              <Route path={ROUTE_PATHS.dashboard} element={<DashboardPage />} />

              {/* Garage & Maintenance */}
              <Route path={ROUTE_PATHS.garage} element={<GaragePage />} />
              <Route path={ROUTE_PATHS.serviceHistory} element={<ServiceHistoryPage />} />

              {/* Touring & Maps */}
              <Route path={ROUTE_PATHS.trips} element={<TripsExplorePage />} />
              <Route path={ROUTE_PATHS.tripPlan} element={<RoutePlannerPage />} />
              <Route path={ROUTE_PATHS.tripLive} element={<LiveRidePage />} />
              <Route path={ROUTE_PATHS.tripHistory} element={<TripHistoryPage />} />
              <Route path={ROUTE_PATHS.fuel} element={<FuelPage />} />
              <Route path={ROUTE_PATHS.weather} element={<WeatherPage />} />
              <Route path={ROUTE_PATHS.nearby} element={<NearbyServicesPage />} />
              <Route path={ROUTE_PATHS.search} element={<SearchPage />} />

              {/* AI Diagnostics & Mechanic */}
              <Route path={ROUTE_PATHS.aiHub} element={<AiHubPage />} />
              <Route path={ROUTE_PATHS.mechanic} element={<MechanicPage />} />
              <Route path={ROUTE_PATHS.diagnostics} element={<DiagnosticsPage />} />

              {/* Safety, Profile & Settings */}
              <Route path={ROUTE_PATHS.safety} element={<SafetyPage />} />
              <Route path={ROUTE_PATHS.documents} element={<DocumentsPage />} />
              <Route path={ROUTE_PATHS.contacts} element={<ContactsPage />} />
              <Route path={ROUTE_PATHS.notifications} element={<NotificationsPage />} />
              <Route path={ROUTE_PATHS.profile} element={<ProfilePage />} />
              <Route path={ROUTE_PATHS.achievements} element={<AchievementsPage />} />
              <Route path={ROUTE_PATHS.preferences} element={<PreferencesPage />} />
              <Route path={ROUTE_PATHS.about} element={<AboutPage />} />
            </Route>
          </Route>

          <Route path="*" element={<Navigate to={ROUTE_PATHS.dashboard} replace />} />
        </Routes>
      </Suspense>
    </BrowserRouter>
  );
}
