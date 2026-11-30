MotoBuddy route-rendering source patch

WHAT THIS PATCH FIXES
1. The Plan Custom Route screen was calculating a route into routePointsList but did not pass routePointsList into MapLibreNativeMapView. MapLibre therefore always received an empty route list and could only show the base map.
2. Route lookup was automatically triggered every time either location text field changed. The revised implementation waits for an explicit Calculate Route tap, avoiding per-keystroke geocoding requests.
3. The previous OSRM provider could turn missing geometry into a two-point straight line and still label it a real route. The revised provider rejects missing/invalid OSRM road geometry; there is no straight-line fallback.
4. MapLibre route source and line layer are now checked/created independently, endpoint markers are added, and the camera fits the route bounds.
5. MapView lifecycle is initialized before getMapAsync and synchronized with the current Compose lifecycle state.
6. Routing errors and successful geometry state are displayed on the Plan Custom Route screen.
7. The Live Navigation screen now uses the origin/destination selected on the previous screen instead of hardcoding Chennai -> Pune. It is labelled as a route preview; it does NOT claim turn-by-turn GPS guidance is implemented.
8. Nominatim requests are serialized and spaced 1.1 seconds apart within this app process, and geocoded locations are cached in memory.

HOW TO APPLY
1. Make a backup copy of your current MotoBuddy2 project.
2. Close the running app. Keep Android Studio open or close it while copying.
3. Extract this ZIP directly into the root of your existing MotoBuddy2 project folder.
   The ZIP paths begin with app/ so the files will land in the matching source folders.
4. Allow Windows to overwrite the five existing Kotlin files.
5. Reopen Android Studio (if closed), click File > Sync Project with Gradle Files.
6. Build > Rebuild Project.
7. Click Run and install the build on your physical phone.
8. Open Plan Custom Route, enter:
      Start: Pune, Maharashtra, India
      Destination: Mahabaleshwar, Maharashtra, India
   Tap Calculate Route. Wait for the route request. The map should draw the cyan road geometry, add start/end markers, and zoom to fit the route.

IMPORTANT LIMITATIONS
- This is a source-code patch, not a compiled APK.
- I could inspect and revise the Kotlin source, but this environment does not include the Android SDK and cannot run your Android Gradle build. Android Studio must perform the final compile/install test.
- Public Nominatim and OSRM endpoints are best-effort services, not a production SLA. Nominatim's public service has strict application-wide usage rules; a per-device throttle is only suitable for development/small-scale use. Before public release, use a geocoding provider or a controlled backend/proxy with caching and application-wide rate limiting, and choose a production routing service or host OSRM.
- The current task delivers route preview and rendering, not turn-by-turn navigation, spoken instructions, live speed, speed limits, or continuous GPS tracking.
