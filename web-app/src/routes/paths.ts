export const ROUTE_PATHS = {
  // Public Authentication Routes
  login: '/login',
  register: '/register',
  forgotPassword: '/forgot-password',

  // Primary Rider Workspace Routes
  dashboard: '/',
  garage: '/garage',
  serviceHistory: '/service-history',
  trips: '/trips',
  tripPlan: '/trips/plan',
  tripLive: '/trips/live',
  tripHistory: '/trips/history',
  fuel: '/fuel',
  weather: '/weather',
  nearby: '/nearby',
  search: '/search',

  // AI & Diagnostics Routes
  aiHub: '/ai-hub',
  mechanic: '/mechanic',
  diagnostics: '/diagnostics',

  // Safety, Alerts & Profile Routes
  safety: '/safety',
  documents: '/documents',
  contacts: '/contacts',
  notifications: '/notifications',
  profile: '/profile',
  achievements: '/achievements',
  preferences: '/preferences',
  about: '/about',
} as const;
