# MotoBuddy Architecture Summary & Test Coverage Map

## 1. Detected Project Architecture

- **Android Mobile App (`app/`)**: Kotlin + Jetpack Compose + Material 3 + Navigation Compose (`com.example.motobuddy`, `minSdk 24`, `compileSdk 37`). Integrates Retrofit 2.11 / OkHttp 4.12, MapLibre Android SDK 11.5.1, Google Play Services Location 21.3.0, ML Kit Text Recognition 16.0.1, ONNX Runtime 1.20.0 (MobileCLIP-S0), and Lottie Compose. Features 4 primary tabs (`Home`, `Explore`, `Mechanic`, `Profile`) and 35+ screens.
- **Website SPA (`web-app/`)**: React 19 + TypeScript 7 + Vite 8 + Tailwind CSS 4 + React Router 7 + Axios + MapLibre GL 6 + Firebase Auth SDK 13 (`motobuddy-48db86b0`), tested with Vitest. Features 22 authenticated routes + 3 public auth routes and 5 AI modals.
- **PHP REST API (`backend/api/v1/`)**: Runs on XAMPP Apache/PHP against MySQL (`motobuddy` database). Endpoints cover Auth (`login`, `register`, `verify_otp`, `resend_otp`, `firebase_exchange`, `logout`), User (`profile`, `rider_data`), Core CRUD (`motorcycles`, `maintenance`, `fuel`, `trips`, `community/rides`), and Mechanic AI Gateways (`sessions`, `messages`, `chat`, `analyze_audio`, `identify_bike`, `inspect_wear`, `parse_bill`, `voice_intent`).
- **Python AI Microservice (`backend/ai_service/`)**: FastAPI + Uvicorn on `127.0.0.1:8000` with scikit-learn, pandas, Goertzel acoustic engine screening, wear CV heuristics, bill OCR parsing, and 60+ motorcycle factory maintenance/torque specs.
- **Database (`backend/schema.sql` + MySQL `motobuddy`)**: Tables `users`, `user_sessions`, `motorcycles`, `maintenance`, `fuel_entries`, `trips`, `mechanic_sessions`, `mechanic_messages`, `rider_metadata`, and `group_rides`.
- **External Integrations**: Firebase Authentication (Email/Password + Google Sign-In), OSRM Public Routing, OpenFreeMap / OpenStreetMap / Nominatim / Overpass APIs, and Open-Meteo Weather.

## 2. User Roles & Authorization Boundaries

1. **Authenticated Verified Rider (`is_verified = 1` + valid `user_sessions` Bearer token)**: Full cloud CRUD sync across MySQL, simultaneous multi-device Web & Android access, isolated per-device logout, and cloud AI gateway access.
2. **Pending Verification Account (`is_verified = 0`)**: Blocked (`403`) from all data & AI endpoints until email link (Firebase) or 6-digit OTP (`verify_otp.php`) completes.
3. **Guest Preview Rider (`isGuestOnly = true` / `token = null`)**: Local-only offline preview (`SharedPreferences` on Android, `localStorage` on Web). Blocked cleanly from writing to MySQL or invoking authenticated cloud AI gateways.

## 3. Existing Pre-Framework Tests Preserved

- Android JUnit suite (`app/src/test/java/com/example/motobuddy/`): 27 unit tests (`AuthValidatorTest`, `BikeSpecsAndVisionTest`, `ClipPrototypeBuilderTest`, `CornerCoachEngineTest`, `DiagClipPrototypeBuilderTest`, `ExampleUnitTest`, `RideTrackEngineTest`).
- Web Vitest suite (`web-app/src/__tests__/`): 18 unit tests (`authValidation.test.ts`, `bikeAndGarage.test.ts`, `aiAndTrack.test.ts`).
- Python AI suite (`backend/ai_service/test_all_ai_models.py`): 53 model/handler checks.
