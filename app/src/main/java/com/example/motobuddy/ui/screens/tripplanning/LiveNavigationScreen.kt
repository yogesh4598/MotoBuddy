package com.example.motobuddy.ui.screens.tripplanning

import android.Manifest
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.motobuddy.mapping.LocationHelper
import com.example.motobuddy.mapping.MapLibreConstants
import com.example.motobuddy.mapping.MapLibreNativeMapView
import com.example.motobuddy.mapping.OsmRouteProvider
import com.example.motobuddy.mapping.RoutePoint
import com.example.motobuddy.mapping.RouteStep
import com.example.motobuddy.navigation.Screen
import com.example.motobuddy.ui.components.MotoPrimaryButton
import com.example.motobuddy.ui.components.MotoTopBar
import com.example.motobuddy.ai.VoiceAssistantFab
import com.example.motobuddy.data.model.RideTrackPoint
import com.example.motobuddy.data.repository.MotoRepository
import com.example.motobuddy.tracking.CornerCoachEngine
import com.example.motobuddy.tracking.CurveDirection
import com.example.motobuddy.tracking.CurveSeverity
import com.example.motobuddy.tracking.RideTrackEngine
import com.example.motobuddy.tracking.UpcomingCurveAlert
import com.example.motobuddy.ui.theme.*
import kotlin.math.abs
import kotlin.math.roundToInt
import com.google.android.gms.location.LocationCallback
import org.maplibre.android.geometry.LatLng
import java.util.Locale

@Composable
fun LiveNavigationScreen(navController: NavController) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val riderRepo = remember { MotoRepository(context) }
    val riderPrefs = remember { riderRepo.getPreferences() }

    val previousEntry = navController.previousBackStackEntry
    val isFreeTrackExplicit = remember(previousEntry) {
        previousEntry?.savedStateHandle?.get<Boolean>("free_track_mode") == true
    }
    val routeOrigin = remember(previousEntry) {
        previousEntry?.savedStateHandle?.get<String>("route_origin").orEmpty()
    }
    val routeDestination = remember(previousEntry) {
        previousEntry?.savedStateHandle?.get<String>("route_destination").orEmpty()
    }
    val routePointsRaw = remember(previousEntry) {
        previousEntry?.savedStateHandle?.get<String>("route_points_raw").orEmpty()
    }
    val routeStepsRaw = remember(previousEntry) {
        previousEntry?.savedStateHandle?.get<String>("route_steps_raw").orEmpty()
    }

    val precalculatedPoints = remember(routePointsRaw) {
        if (routePointsRaw.isNotBlank()) {
            routePointsRaw.split(";").mapNotNull { ptStr ->
                val parts = ptStr.split(",")
                if (parts.size == 2) {
                    val lat = parts[0].toDoubleOrNull()
                    val lon = parts[1].toDoubleOrNull()
                    if (lat != null && lon != null) RoutePoint(lat, lon, "") else null
                } else null
            }
        } else emptyList()
    }

    val precalculatedSteps = remember(routeStepsRaw) {
        if (routeStepsRaw.isNotBlank()) {
            routeStepsRaw.split("~").mapNotNull { stepStr ->
                val parts = stepStr.split("|")
                if (parts.size >= 5) {
                    val inst = parts[0]
                    val dist = parts[1].toDoubleOrNull() ?: 0.0
                    val mType = parts[2]
                    val mMod = if (parts.size >= 6) parts[3] else ""
                    val lat = parts[if (parts.size >= 6) 4 else 3].toDoubleOrNull() ?: 0.0
                    val lon = parts[if (parts.size >= 6) 5 else 4].toDoubleOrNull() ?: 0.0
                    RouteStep(inst, dist, mType, mMod, lat, lon)
                } else null
            }
        } else emptyList()
    }

    var ttsEngine by remember { mutableStateOf<TextToSpeech?>(null) }
    var isVoiceMuted by remember { mutableStateOf(false) }

    var startTimeMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    var elapsedTrackSeconds by remember { mutableStateOf(0L) }
    var isTrackRecording by remember(isFreeTrackExplicit, precalculatedPoints, routeOrigin, routeDestination) {
        val startsAsFreeTrack = isFreeTrackExplicit || (precalculatedPoints.isEmpty() && routeOrigin.isBlank() && routeDestination.isBlank())
        mutableStateOf(!startsAsFreeTrack)
    }
    var actualDistanceMeters by remember { mutableStateOf(0.0) }
    var currentSpeedKmH by remember { mutableStateOf(0) }
    var maxSpeedKmH by remember { mutableStateOf(0) }
    var lastRecordedLocation by remember { mutableStateOf<Location?>(null) }
    var lastLocationTimestampMs by remember { mutableStateOf(0L) }
    var startTrackPlaceName by remember { mutableStateOf("") }

    // Lean Angle & Track Telemetry Recorder State
    var smoothedRawRollDeg by remember { mutableStateOf(0f) }
    var leanZeroOffsetDeg by remember { mutableStateOf(0f) }
    var currentLeanDeg by remember { mutableStateOf(0f) }
    var peakLeftLeanDeg by remember { mutableStateOf(0f) }
    var peakRightLeanDeg by remember { mutableStateOf(0f) }
    var currentAltitudeM by remember { mutableStateOf(0) }
    val recordedTrackPoints = remember { mutableStateListOf<RideTrackPoint>() }
    val currentIsTrackRecording by rememberUpdatedState(isTrackRecording)

    LaunchedEffect(isTrackRecording) {
        if (isTrackRecording) {
            while (true) {
                kotlinx.coroutines.delay(1000L)
                elapsedTrackSeconds++
            }
        }
    }

    DisposableEffect(context) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val activeSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val raw = RideTrackEngine.computeRawRollDeg(event.values, event.sensor.type) ?: return
                val filtered = smoothedRawRollDeg * 0.72f + raw * 0.28f
                smoothedRawRollDeg = filtered
                val calibrated = (filtered - leanZeroOffsetDeg).coerceIn(-65f, 65f)
                currentLeanDeg = calibrated
                if (currentIsTrackRecording) {
                    if (calibrated < 0f) {
                        val left = abs(calibrated)
                        if (left > peakLeftLeanDeg) peakLeftLeanDeg = left
                    } else if (calibrated > peakRightLeanDeg) {
                        peakRightLeanDeg = calibrated
                    }
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        if (activeSensor != null) {
            sensorManager?.registerListener(listener, activeSensor, SensorManager.SENSOR_DELAY_UI)
        }
        onDispose {
            sensorManager?.unregisterListener(listener)
        }
    }

    DisposableEffect(context) {
        var tts: TextToSpeech? = null
        tts = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale.US
                ttsEngine = tts
            }
        }
        onDispose {
            tts?.stop()
            tts?.shutdown()
            ttsEngine = null
        }
    }

    var liveLocation by remember { mutableStateOf<Location?>(null) }
    var liveLocationName by remember { mutableStateOf("Current Location") }
    var lastGeocodedLocation by remember { mutableStateOf<Location?>(null) }
    var centerLatLng by remember { mutableStateOf(MapLibreConstants.CHENNAI_LAT_LNG) }
    var recenterCounter by remember { mutableStateOf(0) }
    var zoomInCounter by remember { mutableStateOf(0) }
    var zoomOutCounter by remember { mutableStateOf(0) }

    var routePointsList by remember { mutableStateOf<List<RoutePoint>>(precalculatedPoints) }
    var routeStepsList by remember { mutableStateOf<List<RouteStep>>(precalculatedSteps) }
    var routeDistanceKm by remember { mutableStateOf(0.0) }
    var routeDurationMinutes by remember { mutableStateOf(0.0) }
    var isLoadingRoute by remember { mutableStateOf(false) }
    var isRecalculatingRoute by remember { mutableStateOf(false) }
    var routeError by remember { mutableStateOf<String?>(null) }

    var activeStepIndex by remember { mutableStateOf(0) }
    var lastSpokenStepIndex by remember { mutableStateOf(-1) }
    var isDestinationArrived by remember { mutableStateOf(false) }

    var cornerCoachEnabled by remember { mutableStateOf(riderPrefs.cornerCoachAlerts) }
    var upcomingCurveAlert by remember { mutableStateOf<UpcomingCurveAlert?>(null) }
    var lastSpokenCurveId by remember { mutableStateOf<String?>(null) }
    var lastSpokenOverspeedCurveId by remember { mutableStateOf<String?>(null) }

    var hasPermission by remember { mutableStateOf(LocationHelper.hasLocationPermission(context)) }
    var isGpsActive by remember { mutableStateOf(LocationHelper.isGpsEnabled(context)) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
    }

    DisposableEffect(hasPermission, lifecycleOwner) {
        var callback: LocationCallback? = null
        if (hasPermission) {
            callback = LocationHelper.requestLocationUpdates(context) { loc ->
                liveLocation = loc
                centerLatLng = LatLng(loc.latitude, loc.longitude)
                isGpsActive = true
            }
        }
        onDispose {
            LocationHelper.removeLocationUpdates(context, callback)
        }
    }

    LaunchedEffect(routeOrigin, routeDestination, routePointsRaw, routeStepsRaw) {
        if (LocationHelper.hasLocationPermission(context)) {
            val initLoc = LocationHelper.getCurrentLocation(context)
            if (initLoc != null) {
                liveLocation = initLoc
                centerLatLng = LatLng(initLoc.latitude, initLoc.longitude)
            }
        }

        if (precalculatedPoints.size >= 2) {
            routePointsList = precalculatedPoints
            if (precalculatedSteps.isNotEmpty()) {
                routeStepsList = precalculatedSteps
                isLoadingRoute = false
                routeError = null
                return@LaunchedEffect
            }
        }

        if (routeOrigin.isNotBlank() && routeDestination.isNotBlank()) {
            isLoadingRoute = true
            routeError = null
            val route = OsmRouteProvider.calculateRoute(routeOrigin, routeDestination)
            if (route.isRealTimeRouting && route.distanceKm > 0.0 && route.points.size >= 2) {
                routePointsList = route.points
                routeStepsList = route.steps
                routeDistanceKm = route.distanceKm
                routeDurationMinutes = route.estimatedDurationMinutes
            } else if (precalculatedPoints.size >= 2) {
                routePointsList = precalculatedPoints
            } else {
                routeError = route.errorMessage ?: "No OSRM road route found. Return to route planning."
            }
            isLoadingRoute = false
        } else if (isFreeTrackExplicit) {
            isLoadingRoute = false
            routeError = null
        } else if (precalculatedPoints.isEmpty()) {
            routeError = null
        }
    }

    fun findClosestPointIndex(lat: Double, lon: Double, points: List<RoutePoint>): Int {
        if (points.isEmpty()) return 0
        var minIndex = 0
        var minDist = Double.MAX_VALUE
        for (i in points.indices) {
            val d = OsmRouteProvider.haversineKm(lat, lon, points[i].latitude, points[i].longitude)
            if (d < minDist) {
                minDist = d
                minIndex = i
            }
        }
        return minIndex
    }

    val stepPolylineIndices = remember(routeStepsList, routePointsList) {
        if (routeStepsList.isNotEmpty() && routePointsList.isNotEmpty()) {
            routeStepsList.map { step ->
                findClosestPointIndex(step.latitude, step.longitude, routePointsList)
            }
        } else emptyList()
    }

    LaunchedEffect(liveLocation, routeStepsList, routePointsList, isVoiceMuted, cornerCoachEnabled) {
        val loc = liveLocation ?: return@LaunchedEffect
        val steps = routeStepsList
        val points = routePointsList
        val liveSpeedKmH = if (loc.hasSpeed() && loc.speed >= 0f) (loc.speed * 3.6f).toInt() else 0

        if (points.size >= 2 && steps.isNotEmpty()) {
            val riderPolyIndex = findClosestPointIndex(loc.latitude, loc.longitude, points)
            val distToRouteKm = OsmRouteProvider.haversineKm(loc.latitude, loc.longitude, points[riderPolyIndex].latitude, points[riderPolyIndex].longitude)

            if (distToRouteKm > 0.120 && routeDestination.isNotBlank() && !isRecalculatingRoute && !isDestinationArrived) {
                isRecalculatingRoute = true
                if (!isVoiceMuted) {
                    ttsEngine?.speak("Off route detected. Recalculating route from current position", TextToSpeech.QUEUE_FLUSH, null, "recalc")
                }
                val newRoute = OsmRouteProvider.calculateRouteWithCoords(loc.latitude, loc.longitude, "Current Location", routeDestination)
                if (newRoute.isRealTimeRouting && newRoute.points.size >= 2) {
                    routePointsList = newRoute.points
                    routeStepsList = newRoute.steps
                    routeDistanceKm = newRoute.distanceKm
                    routeDurationMinutes = newRoute.estimatedDurationMinutes
                    activeStepIndex = 0
                    lastSpokenStepIndex = -1
                }
                isRecalculatingRoute = false
            } else if (distToRouteKm <= 0.120) {
                var nextStepIdx = activeStepIndex
                for (sIdx in steps.indices) {
                    val stepPolyIdx = stepPolylineIndices.getOrNull(sIdx) ?: 0
                    if (sIdx == 0 && steps[0].maneuverType == "depart" && steps.size > 1) continue
                    if (stepPolyIdx >= riderPolyIndex - 1) {
                        nextStepIdx = sIdx
                        break
                    }
                }
                if (nextStepIdx != activeStepIndex) {
                    activeStepIndex = nextStepIdx
                }

                val currentStep = steps.getOrNull(activeStepIndex)
                if (currentStep != null) {
                    val stepDistMeters = OsmRouteProvider.haversineKm(loc.latitude, loc.longitude, currentStep.latitude, currentStep.longitude) * 1000.0
                    if (stepDistMeters <= 150.0 && activeStepIndex != lastSpokenStepIndex) {
                        if (!isVoiceMuted) {
                            ttsEngine?.speak(currentStep.instruction, TextToSpeech.QUEUE_FLUSH, null, "step_$activeStepIndex")
                        }
                        lastSpokenStepIndex = activeStepIndex
                    }
                }
            }
        }

        if (points.isNotEmpty()) {
            val destPt = points.last()
            val distToDestMeters = OsmRouteProvider.haversineKm(loc.latitude, loc.longitude, destPt.latitude, destPt.longitude) * 1000.0
            if (distToDestMeters < 35.0 && !isDestinationArrived) {
                isDestinationArrived = true
                if (!isVoiceMuted) {
                    ttsEngine?.speak("You have arrived at your destination!", TextToSpeech.QUEUE_FLUSH, null, "arrival")
                }
            }
        }

        if (cornerCoachEnabled && points.size >= 4 && !isDestinationArrived) {
            val riderPolyIdx = findClosestPointIndex(loc.latitude, loc.longitude, points)
            val curve = CornerCoachEngine.analyzeUpcomingCurve(
                riderLat = loc.latitude,
                riderLon = loc.longitude,
                currentSpeedKmH = liveSpeedKmH,
                riderPolyIndex = riderPolyIdx,
                routePoints = points
            )
            upcomingCurveAlert = curve

            if (curve != null && curve.distanceMeters <= 320 && !isVoiceMuted) {
                if (curve.isOverspeed && lastSpokenOverspeedCurveId != curve.id) {
                    ttsEngine?.speak(
                        CornerCoachEngine.buildSpokenWarning(curve, riderPrefs.useKm),
                        TextToSpeech.QUEUE_FLUSH,
                        null,
                        "curve_over_${curve.id}"
                    )
                    lastSpokenOverspeedCurveId = curve.id
                    lastSpokenCurveId = curve.id
                } else if (lastSpokenCurveId != curve.id) {
                    ttsEngine?.speak(
                        CornerCoachEngine.buildSpokenWarning(curve, riderPrefs.useKm),
                        TextToSpeech.QUEUE_ADD,
                        null,
                        "curve_${curve.id}"
                    )
                    lastSpokenCurveId = curve.id
                }
            }
        } else {
            upcomingCurveAlert = null
        }
    }

    LaunchedEffect(liveLocation, isTrackRecording) {
        val loc = liveLocation ?: return@LaunchedEffect
        val nowMs = System.currentTimeMillis()
        val altM = if (loc.hasAltitude()) loc.altitude else 0.0
        if (altM != 0.0) {
            currentAltitudeM = altM.roundToInt()
        }

        // Compute instantaneous GPS speed (using Doppler speed, with delta distance/time fallback)
        var instantSpeedKmH = if (loc.hasSpeed() && loc.speed >= 0f) (loc.speed * 3.6f).roundToInt() else -1
        val prevLoc = lastRecordedLocation
        val deltaMeters = if (prevLoc != null) {
            OsmRouteProvider.haversineKm(prevLoc.latitude, prevLoc.longitude, loc.latitude, loc.longitude) * 1000.0
        } else 0.0

        if (instantSpeedKmH < 0 && prevLoc != null && lastLocationTimestampMs > 0L) {
            val dtSec = (nowMs - lastLocationTimestampMs) / 1000.0
            instantSpeedKmH = if (dtSec in 0.5..15.0 && deltaMeters >= 2.0) {
                ((deltaMeters / dtSec) * 3.6).roundToInt().coerceIn(0, 260)
            } else 0
        }
        val safeInstantSpeed = instantSpeedKmH.coerceAtLeast(0)
        currentSpeedKmH = safeInstantSpeed

        if (isTrackRecording) {
            if (safeInstantSpeed > maxSpeedKmH) {
                maxSpeedKmH = safeInstantSpeed
            }
            if (prevLoc != null && (deltaMeters >= 1.5 || (loc.hasSpeed() && loc.speed >= 0.4f))) {
                actualDistanceMeters += deltaMeters
            }
            lastRecordedLocation = loc
            lastLocationTimestampMs = nowMs

            if (RideTrackEngine.shouldRecordPoint(recordedTrackPoints.lastOrNull(), loc.latitude, loc.longitude, nowMs)) {
                recordedTrackPoints.add(
                    RideTrackPoint(
                        latitude = loc.latitude,
                        longitude = loc.longitude,
                        altitudeMeters = altM,
                        speedKmH = safeInstantSpeed.toDouble(),
                        leanAngleDeg = (currentLeanDeg * 10f).roundToInt() / 10f,
                        timestampMs = nowMs
                    )
                )
            }
        } else {
            lastRecordedLocation = loc
            lastLocationTimestampMs = nowMs
        }

        val prevGeo = lastGeocodedLocation
        val movedMeters = if (prevGeo != null) {
            OsmRouteProvider.haversineKm(prevGeo.latitude, prevGeo.longitude, loc.latitude, loc.longitude) * 1000.0
        } else Double.MAX_VALUE
        if (movedMeters >= 300.0) {
            lastGeocodedLocation = loc
            val resolvedName = LocationHelper.getPlaceName(context, loc.latitude, loc.longitude)
            liveLocationName = resolvedName
            if (startTrackPlaceName.isBlank()) {
                startTrackPlaceName = resolvedName
            }
        }
    }

    val currentBearing = remember(liveLocation) {
        val loc = liveLocation
        if (loc != null && loc.hasBearing() && loc.bearing >= 0f) loc.bearing else null
    }

    val activeStep = remember(routeStepsList, activeStepIndex) {
        routeStepsList.getOrNull(activeStepIndex)
    }

    val distToActiveStepMeters = remember(liveLocation, activeStep) {
        val loc = liveLocation
        val step = activeStep
        if (loc != null && step != null && step.latitude != 0.0) {
            (OsmRouteProvider.haversineKm(loc.latitude, loc.longitude, step.latitude, step.longitude) * 1000.0).toInt()
        } else null
    }

    val maneuverRotationAngle = remember(activeStep, isDestinationArrived) {
        if (isDestinationArrived) return@remember 0f
        val step = activeStep ?: return@remember 0f
        val mod = step.maneuverModifier.lowercase(Locale.ROOT)
        val inst = step.instruction.lowercase(Locale.ROOT)

        when {
            mod.contains("sharp right") -> 135f
            mod.contains("slight right") -> 45f
            mod.contains("right") || inst.contains("turn right") -> 90f
            mod.contains("sharp left") -> -135f
            mod.contains("slight left") -> -45f
            mod.contains("left") || inst.contains("turn left") -> -90f
            mod.contains("uturn") || inst.contains("u-turn") -> 180f
            else -> 0f
        }
    }

    val hasRoute = routePointsList.size >= 2
    val isTrackingMode = isFreeTrackExplicit || !hasRoute
    val liveTrackRoutePoints = remember(recordedTrackPoints.size) {
        recordedTrackPoints.map { RoutePoint(it.latitude, it.longitude, "") }
    }
    val mapDisplayPoints = if (hasRoute) routePointsList else liveTrackRoutePoints
    val routeTitle = when {
        hasRoute && routeOrigin.isNotBlank() && routeDestination.isNotBlank() -> "$routeOrigin → $routeDestination"
        hasRoute -> "Active OSRM Route"
        else -> "Free Ride Telemetry (${recordedTrackPoints.size} pts)"
    }

    Scaffold(
        containerColor = MidnightNavy,
        topBar = {
            MotoTopBar(
                title = if (hasRoute) "Turn-By-Turn Navigation" else "Ride Track Cockpit",
                subtitle = if (hasRoute) routeTitle else "Lean · Elevation · GPX Recorder",
                onBackClick = { navController.popBackStack() },
                actions = {
                    IconButton(onClick = { isVoiceMuted = !isVoiceMuted }) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(CardBackground)
                                .border(1.dp, DividerBorderColor, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isVoiceMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = "Voice Guidance",
                                tint = if (isVoiceMuted) ErrorRed else VibrantOrange,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            MapLibreNativeMapView(
                modifier = Modifier.fillMaxSize(),
                styleUrl = MapLibreConstants.OPENFREEMAP_LIBERTY_STYLE_URL,
                centerLatLng = centerLatLng,
                zoomLevel = MapLibreConstants.DEFAULT_ZOOM,
                userLat = liveLocation?.latitude,
                userLon = liveLocation?.longitude,
                userBearing = currentBearing,
                recenterTrigger = recenterCounter,
                zoomInTrigger = zoomInCounter,
                zoomOutTrigger = zoomOutCounter,
                routePoints = mapDisplayPoints,
                curveWarningLat = upcomingCurveAlert?.apexLat,
                curveWarningLon = upcomingCurveAlert?.apexLon,
                isCurveOverspeed = upcomingCurveAlert?.isOverspeed == true,
                originName = routeOrigin.ifBlank { startTrackPlaceName.ifBlank { "Track Start" } },
                destName = routeDestination.ifBlank { liveLocationName.ifBlank { "Current Position" } }
            )

            // Map Zoom Controls
            Column(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = if (upcomingCurveAlert != null) 174.dp else 98.dp, end = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SmallFloatingActionButton(
                    onClick = { zoomInCounter++ },
                    containerColor = CardBackground,
                    contentColor = TextPrimary,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(imageVector = Icons.Default.Add, contentDescription = "Zoom In")
                }
                SmallFloatingActionButton(
                    onClick = { zoomOutCounter++ },
                    containerColor = CardBackground,
                    contentColor = TextPrimary,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(imageVector = Icons.Default.Remove, contentDescription = "Zoom Out")
                }
            }

            // Top Turn-by-Turn Instruction Banner + Curve-Ahead Corner Coach Warning
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .align(Alignment.TopCenter),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (isDestinationArrived) SuccessGreen else MidnightNavy.copy(alpha = 0.94f),
                    border = BorderStroke(
                        1.5.dp,
                        if (isDestinationArrived) SuccessGreen else if (hasRoute) VibrantOrange else ElectricCyan
                    ),
                    shadowElevation = 8.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isDestinationArrived -> MidnightNavy
                                        hasRoute -> VibrantOrange
                                        else -> ElectricCyan
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isDestinationArrived) Icons.Default.CheckCircle else Icons.Default.Navigation,
                                contentDescription = "Turn Maneuver",
                                tint = if (isDestinationArrived) SuccessGreen else MidnightNavy,
                                modifier = Modifier
                                    .size(24.dp)
                                    .graphicsLayer { rotationZ = maneuverRotationAngle }
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            val elapsedLabel = RideTrackEngine.formatElapsedTime(elapsedTrackSeconds)
                            Text(
                                text = when {
                                    isDestinationArrived -> "ARRIVED AT DESTINATION"
                                    distToActiveStepMeters != null -> "IN $distToActiveStepMeters METERS"
                                    hasRoute -> "OSRM TURN-BY-TURN · $elapsedLabel"
                                    isTrackRecording -> "RECORDING TRACK · $elapsedLabel · ${recordedTrackPoints.size} PTS"
                                    else -> "TRACK READY · TAP START BELOW"
                                },
                                color = when {
                                    isDestinationArrived -> MidnightNavy
                                    hasRoute -> VibrantOrange
                                    isTrackRecording -> SuccessGreen
                                    else -> ElectricCyan
                                },
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.sp
                            )
                            Text(
                                text = when {
                                    isDestinationArrived -> "You have arrived at $routeDestination"
                                    hasRoute -> activeStep?.instruction ?: routeTitle
                                    isTrackRecording -> "Dist: ${riderPrefs.formatDistance(actualDistanceMeters / 1000.0, 2)} · Top: ${if (riderPrefs.useKm) "$maxSpeedKmH km/h" else "${(maxSpeedKmH * 0.621371).roundToInt()} mph"} · Alt ${currentAltitudeM}m"
                                    else -> "Calibrate 0° lean & tap Start Tracking when ready"
                                },
                                color = if (isDestinationArrived) MidnightNavy else TextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = upcomingCurveAlert != null && !isDestinationArrived,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    upcomingCurveAlert?.let { curve ->
                        val isOver = curve.isOverspeed
                        val curveColor = if (isOver) ErrorRed else VibrantOrange
                        val recSpeedVal = if (riderPrefs.useKm) curve.recommendedSpeedKmH else ((curve.recommendedSpeedKmH * 0.621371) / 5.0).roundToInt() * 5
                        val speedUnit = if (riderPrefs.useKm) "km/h" else "mph"
                        val distLabel = if (riderPrefs.useKm) "${curve.distanceMeters}m" else "${((curve.distanceMeters * 3.28084) / 50.0).roundToInt() * 50}ft"
                        val bendArrowRot = when (curve.direction) {
                            CurveDirection.LEFT -> if (curve.severity == CurveSeverity.HAIRPIN) -135f else -80f
                            CurveDirection.RIGHT -> if (curve.severity == CurveSeverity.HAIRPIN) 135f else 80f
                        }

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isOver) ErrorSurfaceBg.copy(alpha = 0.96f) else MidnightNavy.copy(alpha = 0.94f),
                            border = BorderStroke(1.5.dp, curveColor),
                            shadowElevation = 8.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(curveColor.copy(alpha = 0.2f))
                                        .border(1.dp, curveColor, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Navigation,
                                        contentDescription = "Curve Ahead",
                                        tint = curveColor,
                                        modifier = Modifier
                                            .size(20.dp)
                                            .graphicsLayer { rotationZ = bendArrowRot }
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        if (isOver) {
                                            Icon(Icons.Default.Warning, contentDescription = null, tint = ErrorRed, modifier = Modifier.size(14.dp))
                                        }
                                        Text(
                                            text = "${curve.severity.label} ${curve.direction.label} · $distLabel",
                                            color = curveColor,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            letterSpacing = 0.8.sp
                                        )
                                    }
                                    Text(
                                        text = if (isOver) "SLOW FOR BEND · Radius ~${curve.curveRadiusMeters}m" else "Upcoming bend · Radius ~${curve.curveRadiusMeters}m",
                                        color = TextPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = curveColor,
                                    modifier = Modifier.padding(start = 8.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = "REC",
                                            color = MidnightNavy,
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                        Text(
                                            text = "$recSpeedVal $speedUnit",
                                            color = MidnightNavy,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Recenter Camera FAB Button
            FloatingActionButton(
                onClick = {
                    val loc = liveLocation
                    if (loc != null) {
                        recenterCounter++
                    } else if (!hasPermission) {
                        permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                    }
                },
                containerColor = CardBackground,
                contentColor = ElectricCyan,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(bottom = 205.dp, end = 16.dp)
            ) {
                Icon(imageVector = Icons.Default.MyLocation, contentDescription = "Recenter GPS")
            }

            // Hands-Free Voice Assistant FAB
            VoiceAssistantFab(
                navController = navController,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(bottom = 260.dp, end = 16.dp)
            )

            // Bottom Navigation Control & Real-Time Speedometer HUD
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(16.dp)
            ) {
                if (isRecalculatingRoute) {
                    Surface(
                        color = VibrantOrange,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
                    ) {
                        Text(
                            "Off-route detected (>120m away). Recalculating OSRM route...",
                            color = MidnightNavy,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                routeError?.let { message ->
                    Surface(
                        color = ErrorSurfaceBg,
                        border = BorderStroke(1.dp, ErrorRed),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(message, color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = { navController.navigate(Screen.RouteSelection.route) },
                                colors = ButtonDefaults.buttonColors(containerColor = VibrantOrange),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Return to Route Planning", color = MidnightNavy, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                val isCurveOverspeedNow = upcomingCurveAlert?.isOverspeed == true
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MidnightNavy.copy(alpha = 0.95f),
                    border = BorderStroke(1.5.dp, if (isCurveOverspeedNow) ErrorRed else DividerBorderColor),
                    shadowElevation = 10.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Speed,
                                    contentDescription = "Speed",
                                    tint = if (isCurveOverspeedNow) ErrorRed else VibrantOrange,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                val speedDisplay = if (riderPrefs.useKm) "$currentSpeedKmH KM/H" else "${(currentSpeedKmH * 0.621371).toInt()} MPH"
                                Text(
                                    text = speedDisplay,
                                    color = if (isCurveOverspeedNow) ErrorRed else TextPrimary,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                if (isCurveOverspeedNow) {
                                    upcomingCurveAlert?.let { c ->
                                        val recDisplay = if (riderPrefs.useKm) "${c.recommendedSpeedKmH}" else "${((c.recommendedSpeedKmH * 0.621371) / 5.0).roundToInt() * 5}"
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = ErrorRed
                                        ) {
                                            Text(
                                                text = "SLOW ≤$recDisplay",
                                                color = TextPrimary,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(if (hasPermission && isGpsActive) SuccessSurfaceBg else ErrorSurfaceBg)
                                    .border(
                                        1.dp,
                                        if (hasPermission && isGpsActive) SuccessGreen.copy(alpha = 0.6f) else ErrorRed.copy(alpha = 0.6f),
                                        RoundedCornerShape(50)
                                    )
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = if (!hasPermission) "NO PERMISSION" else if (isGpsActive) "GPS LIVE" else "NO GPS",
                                    color = if (hasPermission && isGpsActive) SuccessGreen else ErrorRed,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // Lean Angle + Altitude + Calibrate Strip
                        val leanDir = when {
                            currentLeanDeg < -2f -> "L"
                            currentLeanDeg > 2f -> "R"
                            else -> ""
                        }
                        val liveLeanStr = "${abs(currentLeanDeg).roundToInt()}°$leanDir"
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(DarkGraphite)
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Lean: $liveLeanStr (Peak ${peakLeftLeanDeg.roundToInt()}°L/${peakRightLeanDeg.roundToInt()}°R) · Alt ${currentAltitudeM}m",
                                color = ElectricCyan,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = { leanZeroOffsetDeg = smoothedRawRollDeg },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.height(26.dp)
                            ) {
                                Text("0° Calibrate", color = VibrantOrange, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        if (hasRoute && routeDistanceKm > 0) {
                            Text(
                                text = "Remaining: ${riderPrefs.formatDistance(routeDistanceKm, decimals = 1)} • Elapsed: ${RideTrackEngine.formatElapsedTime(elapsedTrackSeconds)}",
                                color = ElectricCyan,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        } else if (isTrackRecording) {
                            val topSpdDisplay = if (riderPrefs.useKm) "$maxSpeedKmH km/h" else "${(maxSpeedKmH * 0.621371).roundToInt()} mph"
                            Text(
                                text = "Dist: ${riderPrefs.formatDistance(actualDistanceMeters / 1000.0, 2)} • Time: ${RideTrackEngine.formatElapsedTime(elapsedTrackSeconds)} • Top: $topSpdDisplay",
                                color = SuccessGreen,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (liveLocation != null) {
                            Text(
                                text = "Location: $liveLocationName · Track: ${recordedTrackPoints.size} pts",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        } else if (!hasPermission) {
                            Text("Location permission required for live tracking.", color = ErrorRed, fontSize = 11.sp)
                        } else {
                            Text("Acquiring GPS satellite fix...", color = ElectricCyan, fontSize = 11.sp)
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        if (isTrackingMode && !isTrackRecording) {
                            MotoPrimaryButton(
                                text = "Start Track",
                                icon = Icons.Default.PlayArrow,
                                containerColor = SuccessGreen,
                                contentColor = MidnightNavy,
                                onClick = {
                                    actualDistanceMeters = 0.0
                                    elapsedTrackSeconds = 0L
                                    startTimeMillis = System.currentTimeMillis()
                                    maxSpeedKmH = currentSpeedKmH
                                    peakLeftLeanDeg = 0f
                                    peakRightLeanDeg = 0f
                                    recordedTrackPoints.clear()
                                    val loc = liveLocation
                                    lastRecordedLocation = loc
                                    lastLocationTimestampMs = System.currentTimeMillis()
                                    if (startTrackPlaceName.isBlank() && liveLocationName != "Current Location") {
                                        startTrackPlaceName = liveLocationName
                                    }
                                    if (loc != null) {
                                        recordedTrackPoints.add(
                                            RideTrackPoint(
                                                latitude = loc.latitude,
                                                longitude = loc.longitude,
                                                altitudeMeters = if (loc.hasAltitude()) loc.altitude else 0.0,
                                                speedKmH = currentSpeedKmH.toDouble(),
                                                leanAngleDeg = (currentLeanDeg * 10f).roundToInt() / 10f,
                                                timestampMs = startTimeMillis
                                            )
                                        )
                                    }
                                    isTrackRecording = true
                                }
                            )
                        } else {
                            val btnText = when {
                                isDestinationArrived -> "Stop & View Summary"
                                isTrackingMode -> "Stop Track (${RideTrackEngine.formatElapsedTime(elapsedTrackSeconds)})"
                                else -> "Stop & View Summary"
                            }
                            val btnColor = if (isDestinationArrived) SuccessGreen else ErrorRed
                            val btnContent = if (isDestinationArrived) MidnightNavy else TextPrimary

                            MotoPrimaryButton(
                                text = btnText,
                                icon = if (isDestinationArrived) Icons.Default.CheckCircle else Icons.Default.Stop,
                                containerColor = btnColor,
                                contentColor = btnContent,
                                onClick = {
                                    isTrackRecording = false
                                    val nowMs = System.currentTimeMillis()
                                    val stopLoc = liveLocation
                                    if (stopLoc != null) {
                                        val lastPt = recordedTrackPoints.lastOrNull()
                                        val shouldAppendStop = lastPt == null ||
                                            lastPt.latitude != stopLoc.latitude ||
                                            lastPt.longitude != stopLoc.longitude ||
                                            (nowMs - lastPt.timestampMs) >= 1_000L
                                        if (shouldAppendStop) {
                                            val stopAlt = if (stopLoc.hasAltitude()) stopLoc.altitude else 0.0
                                            recordedTrackPoints.add(
                                                RideTrackPoint(
                                                    latitude = stopLoc.latitude,
                                                    longitude = stopLoc.longitude,
                                                    altitudeMeters = stopAlt,
                                                    speedKmH = currentSpeedKmH.toDouble(),
                                                    leanAngleDeg = (currentLeanDeg * 10f).roundToInt() / 10f,
                                                    timestampMs = nowMs
                                                )
                                            )
                                        }
                                    }
                                    val durationSecs = elapsedTrackSeconds.coerceAtLeast(
                                        ((nowMs - startTimeMillis) / 1000L).coerceAtLeast(0L)
                                    )
                                    val durationMins = durationSecs / 60.0
                                    val distKm = actualDistanceMeters / 1000.0
                                    val telemetrySummary = RideTrackEngine.buildSummary(
                                        points = recordedTrackPoints.toList(),
                                        durationMins = durationMins,
                                        distanceKm = distKm,
                                        fallbackMaxSpeedKmH = maxSpeedKmH,
                                        recordedPeakLeftLeanDeg = peakLeftLeanDeg,
                                        recordedPeakRightLeanDeg = peakRightLeanDeg
                                    )
                                    riderRepo.savePendingTelemetry(telemetrySummary)
                                    val startName = routeOrigin.ifBlank { startTrackPlaceName.ifBlank { liveLocationName.ifBlank { "Start" } } }
                                    val endName = routeDestination.ifBlank { liveLocationName.ifBlank { "Track Ride" } }
                                    val fallbackLat = stopLoc?.latitude ?: routePointsList.lastOrNull()?.latitude
                                    val fallbackLon = stopLoc?.longitude ?: routePointsList.lastOrNull()?.longitude
                                    navController.currentBackStackEntry?.savedStateHandle?.set("summary_origin", startName)
                                    navController.currentBackStackEntry?.savedStateHandle?.set("summary_dest", endName)
                                    navController.currentBackStackEntry?.savedStateHandle?.set("summary_dist_km", distKm)
                                    navController.currentBackStackEntry?.savedStateHandle?.set("summary_duration_mins", durationMins)
                                    navController.currentBackStackEntry?.savedStateHandle?.set("summary_duration_secs", durationSecs)
                                    navController.currentBackStackEntry?.savedStateHandle?.set("summary_max_speed", telemetrySummary.maxSpeedKmH)
                                    navController.currentBackStackEntry?.savedStateHandle?.set("summary_fallback_lat", fallbackLat)
                                    navController.currentBackStackEntry?.savedStateHandle?.set("summary_fallback_lon", fallbackLon)
                                    navController.currentBackStackEntry?.savedStateHandle?.set("summary_has_telemetry", true)
                                    navController.navigate(Screen.TripSummary.route)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
