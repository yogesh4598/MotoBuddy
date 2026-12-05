# MotoBuddy 2 — Web Application (`web-app/`)

Modern React + TypeScript + Vite web portal built as a browser companion to the existing **MotoBuddy 2 Android application** without modifying the Android codebase (`app/`), PHP backend (`backend/`), or MySQL database (`backend/schema.sql`).

---

## 1. Platform Architecture

Both clients share the exact same REST gateway, FastAPI AI service, and MySQL database:

```text
+--------------------------+       +---------------------------+
| MotoBuddy 2 Android App  |       | MotoBuddy 2 Web App       |
| (Kotlin / Compose)       |       | (React 19 / TS / Vite)    |
+------------+-------------+       +-------------+-------------+
             |                                   |
             |      HTTP + Bearer Token          |  Vite Proxy (/motobuddy_api)
             +-----------------+-----------------+
                               |
                               v
         +-------------------------------------------+
         | PHP REST API Gateway (backend/api/v1/)    |
         | auth · user · motorcycles · trips ·       |
         | maintenance · fuel · mechanic             |
         +---------------------+---------------------+
                               |
            +------------------+------------------+
            |                                     |
            v                                     v
+------------------------+          +-------------------------------+
| MySQL (motobuddy)      |          | Python FastAPI AI Service     |
| 8 shared user tables   |          | (backend/ai_service/app.py)   |
|                        |          | /predict · /identify-bike     |
+------------------------+          | /inspect-wear · /voice-intent |
                                    | /analyze-engine-audio         |
                                    | /parse-service-bill           |
                                    +-------------------------------+
```

- **External Open Map & Weather APIs (browser direct):**
  - **Map Tiles:** MapLibre GL JS + OpenFreeMap Liberty (`https://tiles.openfreemap.org/styles/liberty`)
  - **Geocoding & Reverse Geocoding:** OpenStreetMap Nominatim + Photon fallback
  - **Routing & Curves:** OSRM Driving API (`router.project-osrm.org`) + Corner Coach Menger curvature warnings
  - **POI Locator:** Overpass API (`overpass-api.de`) for petrol pumps, workshops, hospitals, and viewpoints
  - **Live Weather:** Open-Meteo Forecast API (`api.open-meteo.com`)

---

## 2. Tech Stack

- **Framework & Build:** React 19, TypeScript 7, Vite 8, Tailwind CSS v4
- **Routing & State:** React Router v7 (`React.lazy` route code-splitting + `<Suspense>`), `AuthProvider`, `RiderDataProvider`, `ToastProvider`
- **Networking:** Axios (`apiClient.ts`) with Bearer interceptor, `FormData` upload handling, `parseLooseEnvelope` JSON recovery, and `401` session expiry listener
- **Maps & Telemetry:** `maplibre-gl`, HTML5 Geolocation API, GPX 1.1 export (`rideTrack.ts`), Web Audio API WAV recorder & Goertzel DSP (`acousticWav.ts`), HTML5 Canvas Sobel/HSV wear feature extractor (`media.ts`), Web Speech Recognition/Synthesis
- **Testing:** Vitest (`src/__tests__/`)

---

## 3. Folder Structure

```text
web-app/
├── public/
│   └── ic_aprilia_marker.png        # Top-down rider GPS map sprite
├── src/
│   ├── __tests__/                   # Vitest unit suites (specs, AI KB, telemetry)
│   ├── components/
│   │   ├── ai/                      # AcousticScannerModal, WearInspectorModal,
│   │   │                            # BikeIdentifierModal, BillParserModal, VoiceAssistantButton
│   │   ├── maps/                    # MotoMapView (MapLibre GL JS wrapper)
│   │   └── ui/                      # Button, Input, Card, DataTable, Modal,
│   │                                # Skeleton, EmptyState, Toast, ErrorBoundary
│   ├── hooks/                       # useDebounce
│   ├── layouts/                     # AppLayout, AuthLayout, Navbar, Sidebar
│   ├── pages/
│   │   ├── auth/                    # LoginPage, RegisterPage, ForgotPasswordPage
│   │   ├── garage/                  # GaragePage, ServiceHistoryPage
│   │   ├── touring/                 # TripsExplorePage, RoutePlannerPage, LiveRidePage,
│   │   │                            # TripHistoryPage, FuelPage, WeatherPage,
│   │   │                            # NearbyServicesPage, SearchPage
│   │   ├── ai/                      # AiHubPage, MechanicPage, DiagnosticsPage
│   │   ├── safety/                  # SafetyPage, DocumentsPage, ContactsPage
│   │   ├── profile/                 # ProfilePage, AchievementsPage,
│   │   │                            # PreferencesPage, AboutPage, NotificationsPage
│   │   └── DashboardPage.tsx
│   ├── routes/                      # AppRouter.tsx, ProtectedRoute.tsx, paths.ts
│   ├── services/                    # apiClient.ts & modular PHP/OSRM/Weather services
│   ├── store/                       # authStore.tsx, riderDataStore.tsx, toastStore.tsx
│   ├── types/                       # Shared API & telemetry TypeScript interfaces
│   └── utilities/                   # bikeSpecsCatalog.ts (40 bikes), smartGarage.ts,
│                                    # mechanicKnowledgeBase.ts, billParserLocal.ts,
│                                    # acousticWav.ts, rideTrack.ts, media.ts, storage.ts
├── .env
├── .env.example
├── package.json
└── vite.config.ts
```

---

## 4. Environment Configuration

Inspect `.env.example` and configure `.env` inside `web-app/`:

```env
# Base path used by Axios (defaults to Vite dev proxy '/motobuddy_api')
VITE_API_BASE_URL=/motobuddy_api

# Dev-server proxy target for /motobuddy_api requests (XAMPP Apache default)
VITE_DEV_PROXY_TARGET=http://127.0.0.1

# Optional: set 'true' when running PHP built-in server directly on backend/ without /motobuddy_api prefix
# VITE_DEV_PROXY_STRIP_PREFIX=true
```

---

## 5. Prerequisites & Running Locally

### Required Services
1. **Node.js LTS** (`v20+`, verified on Node `v26.14.0` / `npm 11.21.3`)
2. **XAMPP Apache + MySQL** hosting `motobuddy_api` (`backend/`) against database `motobuddy` (`backend/schema.sql`)
3. **Python FastAPI AI Service** (`backend/ai_service`):
   ```powershell
   cd backend/ai_service
   uvicorn app:app --host 127.0.0.1 --port 8000
   ```

### Start the Web App (Development)
```powershell
cd web-app
npm install
npm run dev
```
Open **http://localhost:5173**. Sign in with any existing MotoBuddy Android account or register a new rider account.

### Alternative: Direct PHP CLI Server (without Apache Alias)
```powershell
# Terminal 1 (from repo root)
C:\xampp\php\php.exe -S 127.0.0.1:8091 -t backend

# Terminal 2 (inside web-app/)
$env:VITE_DEV_PROXY_TARGET="http://127.0.0.1:8091"
$env:VITE_DEV_PROXY_STRIP_PREFIX="true"
npm run dev
```

---

## 6. Build, Preview & Tests

```powershell
cd web-app

# Run TypeScript business logic & AI fallback tests
npm test

# Type-check & generate optimized production bundle (dist/)
npm run build

# Serve production dist/ locally for smoke testing
npm run preview
```

---

## 7. Route Map

| Path | Page | Capability |
| --- | --- | --- |
| `/login` | `LoginPage` | Bearer token sign-in (`/auth/login.php`) |
| `/register` | `RegisterPage` | Account creation (`/auth/register.php`) |
| `/forgot-password` | `ForgotPasswordPage` | Transparent notice (no PHP email reset endpoint exists) |
| `/` | `DashboardPage` | Telemetry KPIs, 5-part bill lifespans, fuel chart, Open-Meteo weather, recent trips |
| `/garage` | `GaragePage` | Active bike CRUD, 40-bike specs & torques browser, bill lifespans |
| `/service-history` | `ServiceHistoryPage` | Completed bills & upcoming schedule CRUD (`/maintenance/index.php`) |
| `/trips` | `TripsExplorePage` | Curated corridors & live Overpass scenic viewpoints map |
| `/trips/plan` | `RoutePlannerPage` | Geocoder + OSRM route geometry + fuel cost + Save Trip |
| `/trips/live` | `LiveRidePage` | Geolocation speedometer, Aprilia marker, Corner Coach speech alerts, GPX export |
| `/trips/history` | `TripHistoryPage` | Searchable synced trips table + delete confirm modal |
| `/fuel` | `FuelPage` | Trip fuel calculator, refuel CRUD (`/fuel/index.php`), >=15% mileage drop detector |
| `/weather` | `WeatherPage` | GPS/city live riding weather & road grip advisories |
| `/nearby` | `NearbyServicesPage` | Overpass petrol pumps, bike repair workshops, hospitals, viewpoints |
| `/search` | `SearchPage` | Unified search across 40 bikes, trips, service logs & Nominatim places |
| `/ai-hub` | `AiHubPage` | Launcher hub for AI Mechanic, Acoustic, Wear, Bike ID & Bill Parser |
| `/mechanic` | `MechanicPage` | Multi-session AI Mechanic chat (`/mechanic/chat.php` + 16-domain offline KB) |
| `/diagnostics` | `DiagnosticsPage` | Subsystem health, fuel efficiency check, acoustic/wear/bill/bike scanners |
| `/safety` | `SafetyPage` | National helplines (`112`/`108`/`1033`), live GPS SOS composer, ICE quick actions |
| `/documents` | `DocumentsPage` | RC/Insurance/PUC/DL CRUD + image upload + expiry status |
| `/contacts` | `ContactsPage` | ICE contacts CRUD synced via `rider_data.php` |
| `/notifications` | `NotificationsPage` | Live alerts aggregated from overdue bills, fuel drops, expiring docs & ICE |
| `/profile` | `ProfilePage` | Profile update (`/user/profile.php`) & shortcuts |
| `/achievements` | `AchievementsPage` | 6 dynamic rider milestone badges |
| `/preferences` | `PreferencesPage` | Metric/Imperial toggle, Corner Coach & alert toggles, custom API host override |
| `/about` | `AboutPage` | Platform architecture & browser vs Android parity reference |

---

## 8. Web vs Native Android Hardware Limitations

1. **Gyroscope Lean Angle Telemetry:** Desktop browsers do not possess motorcycle banking hardware (`Sensor.TYPE_ROTATION_VECTOR`), so `LiveRidePage` tracks browser GPS coordinates, speed (`km/h`), elevation, Aprilia map bearing, Corner Coach speech alerts, and GPX 1.1 export with `0°` lean angle recorded on desktop.
2. **On-Device ML Kit OCR & MobileCLIP ONNX:** Android runs Google ML Kit text recognition and `.onnx` MobileCLIP locally offline. On the web, **Visual Wear Inspector** extracts real Sobel edge + HSV rust metrics on an HTML5 Canvas and sends them to `mechanic/inspect_wear.php`; **Service Bill Parser** supports photo preview alongside workshop invoice text extraction via `mechanic/parse_bill.php` (plus local regex fallback).
3. **Password Reset:** `backend/api/v1/auth/` does not include an email password-reset endpoint, so `/forgot-password` clearly guides riders accordingly rather than simulating fake emails.
4. **Device-Local Android Document URIs:** Documents uploaded on Android as `content://` or `file://` device paths are flagged cleanly on the web as Android device-only media; scans uploaded on the web are resized JPEG data URLs viewable across browsers.

---

## 9. Verification Status Summary

- **Vitest (`npm test`):** Verified 2 test files / 9 unit tests passing across the 40-bike catalog, bill-backed wear lifespan logic, fuel anomaly detection, 16-domain offline mechanic KB, local bill parser, GPX 1.1 export, and Corner Coach bend evaluation.
- **Production Bundle (`npm run build`):** Verified `tsc -b && vite build` clean with `React.lazy` code splitting (`index` entry ~`453 kB` JS / `143 kB` gzip; `maps` MapLibre chunk loaded on demand).
- **Python FastAPI (`backend/ai_service`):** Verified `test_predict.py` (`91/91 Passed`) and live HTTP responses on `/health`, `/predict`, `/identify-bike`, `/inspect-wear`, `/voice-intent`, `/parse-service-bill`, and `/analyze-engine-audio`.
- **PHP Gateway Proxy:** Verified Vite proxy against `php -S` returning `204` on `OPTIONS` preflight, `401` on unauthenticated `mechanic/sessions.php`, and `200` on `user/profile.php` (noting local MySQL `3306` / Apache `80` were stopped on the workstation during verification, so full MySQL write CRUD requires starting XAMPP Apache + MySQL).
