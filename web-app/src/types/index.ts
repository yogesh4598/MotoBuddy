export interface ApiEnvelope<T> {
  success: boolean;
  message?: string | null;
  data?: T | null;
}

export interface ApiErrorShape {
  status: number | null;
  message: string;
  isNetworkError: boolean;
  isUnauthorized: boolean;
  requiresVerification?: boolean;
  verificationEmail?: string;
  mailDelivered?: boolean;
}

// Auth & User Profile (matches AuthDtos.kt + login.php/register.php/verify_otp.php)
export interface RiderUser {
  id: string;
  name: string;
  email: string;
}

export interface LoginPayload {
  email: string;
  password: string;
}

export interface RegisterPayload {
  name: string;
  email: string;
  password: string;
}

export interface VerifyOtpPayload {
  email: string;
  code: string;
}

export interface ResendOtpPayload {
  email: string;
}

export interface AuthResponseData {
  token: string | null;
  user: RiderUser | null;
  requiresVerification?: boolean;
  email?: string;
  mailDelivered?: boolean;
}

export interface UpdateProfilePayload {
  name: string;
}

// Rider Metadata Bundle (matches user/rider_data.php + RiderDataModels.kt)
export interface EmergencyContact {
  id: string;
  name: string;
  relationship: string;
  phone: string;
}

export type DocExpiryStatus = 'VALID' | 'EXPIRING_SOON' | 'EXPIRED' | 'NO_DATE';

export interface VehicleDocument {
  id: string;
  docType: string;
  docNumber: string;
  expiryDate: string;
  photoUri: string;
  notes: string;
}

export interface RiderPreferences {
  useKm: boolean;
  offlineMapCache: boolean;
  weatherAlerts: boolean;
  maintenanceAlerts: boolean;
  cornerCoachAlerts?: boolean;
}

export interface RiderDataBundle {
  emergencyContacts: EmergencyContact[];
  vehicleDocuments: VehicleDocument[];
  preferences: RiderPreferences | null;
}

// Motorcycles, Maintenance, Trips & Fuel (matches PHP CRUD index.php + DTOs)
export interface Motorcycle {
  id?: string | null;
  make: string;
  model: string;
  year: number;
  odometerKm: number;
  ownerName?: string | null;
}

export interface MaintenanceRecord {
  id?: string | null;
  title: string;
  category: string;
  date: string;
  odometerKm: number;
  notes?: string | null;
  isCompleted: boolean;
}

export interface Trip {
  id?: string | null;
  title: string;
  startLocation: string;
  destination: string;
  distanceKm: number;
  estDurationHours: number;
  fuelCostEst: number;
  date: string;
  notes?: string | null;
}

export interface FuelEntry {
  id?: string | null;
  date: string;
  odometerKm: number;
  liters: number;
  pricePerLiter: number;
  totalCost: number;
  notes?: string | null;
}

// AI Mechanic Sessions & Chat (matches mechanic/sessions.php, messages.php, chat.php)
export interface MechanicSession {
  id: string;
  title: string;
  updatedAt?: string;
}

export interface MechanicMessage {
  id: string;
  sessionId: string;
  senderRole: 'USER' | 'AI' | 'SYSTEM';
  content: string;
  timestamp?: string;
  isWarning?: boolean;
  isOffline?: boolean;
}

export interface ChatRequestPayload {
  message: string;
  motorcycleModel?: string | null;
  sessionId?: string | null;
  odometerKm?: number | null;
}

export interface ChatResponseData {
  sessionId: string | null;
  reply: string;
  isWarning: boolean;
}

// AI Vision, OCR, Audio & Voice (matches mechanic/*.php endpoints)
export interface IdentifyBikePayload {
  imageBase64: string;
  filename?: string;
  ocrText?: string;
  visualFeatures?: Record<string, number>;
}

export interface BikeAlternative {
  make: string;
  model: string;
  confidence: number;
}

export interface IdentifyBikeResult {
  make: string;
  model: string;
  confidence: number;
  source: string;
  matchReason?: string;
  alternatives?: BikeAlternative[];
}

export type WearTarget =
  | 'TYRE'
  | 'CHAIN'
  | 'SPARK_PLUG'
  | 'BRAKE_DISC_PAD'
  | 'FORK_SEAL'
  | 'DASHBOARD_LIGHT';

export interface InspectWearPayload {
  target: WearTarget;
  edgeDensity: number;
  darkRatio: number;
  rustRatio: number;
  centerEdgeDensity: number;
  shoulderEdgeDensity: number;
  lumaStdDev?: number;
  motorcycleModel?: string;
  imageBase64?: string;
}

export interface InspectWearResult {
  target: string;
  conditionLabel: string;
  healthScore: number;
  isWarning: boolean;
  findings: string;
  recommendedAction: string;
  source: string;
}

export interface ParseBillPayload {
  ocrText: string;
  currentOdometer: number;
}

export interface ParsedServiceBill {
  title: string;
  category: string;
  matchedCategories: string[];
  isUpcomingService: boolean;
  date: string;
  odometerKm: number;
  nextDueOdometerKm: number | null;
  totalCost: string;
  notes: string;
  hasExtractableSignals?: boolean;
}

export interface AnalyzeAudioPayload {
  audioBase64: string;
  motorcycleModel?: string;
}

export interface AcousticAnalysisResult {
  condition: string;
  displayName: string;
  severity: 'OPTIMAL' | 'ADVISORY' | 'CAUTION' | 'CRITICAL' | string;
  confidence: number;
  peakFreqHz: number;
  spectralCentroidHz: number;
  impulseScore: number;
  summary: string;
  recommendedChecks: string[];
}

export type VoiceIntentType =
  | 'NEAREST_PETROL'
  | 'NEAREST_REPAIR'
  | 'NEAREST_HOSPITAL'
  | 'WEATHER_CHECK'
  | 'BIKE_STATUS'
  | 'SPECS_LOOKUP'
  | 'FUEL_RANGE'
  | 'SERVICE_HISTORY'
  | 'AI_DIAGNOSTICS'
  | 'LIVE_RIDE'
  | 'TRIP_HISTORY'
  | 'ICE_CONTACTS'
  | 'SCENIC_ROUTES'
  | 'TOURIST_PLACES'
  | 'DOCUMENTS'
  | 'TRIP_PLANNING'
  | 'FUEL_LOG'
  | 'EMERGENCY_SOS'
  | 'MECHANIC_DIAGNOSIS'
  | 'UNKNOWN';

export interface VoiceIntentPayload {
  text: string;
  motorcycleModel?: string;
  odometerKm?: number;
}

export interface VoiceIntentResult {
  intent: VoiceIntentType;
  confidence: number;
  spokenAdvice?: string | null;
}

// Public Geocoding, Routing & Weather (Nominatim / OSRM / Overpass / Open-Meteo)
export interface GeoPlaceResult {
  id: string;
  name: string;
  address: string;
  lat: number;
  lon: number;
  category?: string;
  distanceKm?: number;
}

export interface RouteStepItem {
  instruction: string;
  distanceMeters: number;
  maneuverType: string;
  maneuverModifier: string;
  lat: number;
  lon: number;
}

export interface CalculatedRoute {
  origin: string;
  destination: string;
  distanceKm: number;
  estimatedDurationMinutes: number;
  points: { lat: number; lon: number }[];
  steps: RouteStepItem[];
}

export interface LiveWeatherReport {
  locationName: string;
  temperature: number;
  apparentTemp: number;
  humidity: number;
  windSpeed: number;
  rainProbPercentage: number | null;
  visibilityKm: number | null;
  conditionText: string;
  isWetRoadCaution: boolean;
}
