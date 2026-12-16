# MotoBuddy Audit Findings, Security Hardening Notes & Known Limitations

In strict adherence to project protection guidelines, the items below were discovered during testing-framework inspection without modifying application logic:

## 1. Security & Pre-Release Hardening Findings (Verified Evidence)

| Severity | Finding | Location | Recommendation |
|---|---|---|---|
| **High** | OkHttp `HttpLoggingInterceptor.Level.BODY` enabled unconditionally | `app/src/main/java/com/example/motobuddy/data/remote/RetrofitClient.kt` | Restrict HTTP body logging strictly to `BuildConfig.DEBUG` before Play Store release so Bearer tokens and passwords cannot appear in device Logcat. |
| **High** | Local XAMPP DB configuration uses `root` with blank password | `backend/config/db.php` | Create a dedicated least-privilege MySQL user (`SELECT, INSERT, UPDATE, DELETE` only) and read DB credentials from server environment variables in staging/production. |
| **Medium** | `android:usesCleartextTraffic="true"` enabled globally | `app/src/main/AndroidManifest.xml` | Restrict HTTP cleartext traffic exclusively to local LAN/emulator debug domains via `networkSecurityConfig` and require HTTPS in release builds. |
| **Medium** | Wildcard CORS `Access-Control-Allow-Origin: *` across PHP APIs | `backend/config/db.php` | Lock CORS origin allowlists to trusted deployed frontend domains in production instead of `*`. |
| **Medium** | `AuthManager` stores auth token in standard `SharedPreferences` | `app/src/main/java/com/example/motobuddy/data/local/AuthManager.kt` | Migrate `motobuddy_auth_prefs` token storage to Android Keystore-backed `EncryptedSharedPreferences` for rooted-device defense. |
| **Low** | Missing defensive HTTP headers (`X-Content-Type-Options`, `X-Frame-Options`, `CSP`) on default XAMPP Apache response | Apache HTTP responses | Configure Apache `.htaccess` / virtual host headers to emit `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, and a compatible `Content-Security-Policy`. |

## 2. Testing Environment Limitations

- **Appium Live Mobile E2E**: Full UI gesture execution (`test_mobile_appium_e2e.py`) requires a connected Android device/emulator (`adb devices`) plus an active Appium 2 (`UiAutomator2`) server. Without an attached device, `test_mobile_contract_and_apk.py` still runs manifest, Gradle, Retrofit contract, APK, and live backend checks while Appium E2E cleanly skips.
- **Firebase Live OAuth Popup & Gmail Link Click**: Interactive Google account chooser popups and real Gmail inbox verification links are documented as `Manual` / `Semi-Automated` checks in `Complete_Software_Testing_Suite.xlsx` rather than automating third-party Google sign-in pages.
- **Heavy Stress / Public Third-Party Rate Limits**: Performance scripts intentionally target only local staging services (`localhost`, `127.0.0.1`) with stepped VU profiles (`1 -> 5 -> 10 -> 25` max) and never flood external public APIs (OSRM, Nominatim, Overpass, Open-Meteo, Firebase).
