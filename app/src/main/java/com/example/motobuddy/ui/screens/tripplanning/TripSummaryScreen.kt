package com.example.motobuddy.ui.screens.tripplanning

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.motobuddy.R
import com.example.motobuddy.data.model.RideTelemetrySummary
import com.example.motobuddy.data.model.Trip
import com.example.motobuddy.data.repository.MotoRepository
import com.example.motobuddy.mapping.MapLibreConstants
import com.example.motobuddy.mapping.MapLibreNativeMapView
import com.example.motobuddy.mapping.RoutePoint
import com.example.motobuddy.navigation.Screen
import com.example.motobuddy.tracking.RideTrackEngine
import com.example.motobuddy.ui.components.MotoCard
import com.example.motobuddy.ui.components.MotoPhotoBanner
import com.example.motobuddy.ui.components.MotoPrimaryButton
import com.example.motobuddy.ui.components.MotoSecondaryButton
import com.example.motobuddy.ui.components.MotoStatTile
import com.example.motobuddy.ui.components.MotoTopBar
import com.example.motobuddy.ui.theme.*
import kotlinx.coroutines.delay
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun TripSummaryScreen(navController: NavController) {
    val context = LocalContext.current
    val repository = remember { MotoRepository(context) }
    val riderPrefs = remember { repository.getPreferences() }
    val activeBike = remember { repository.getMotorcycle() }
    val avgMileage = remember { repository.getAverageMileageKmL() }
    val fuelPrice = remember { repository.getLatestFuelPrice() }

    val previousEntry = navController.previousBackStackEntry
    val tripIdArg = remember { previousEntry?.savedStateHandle?.get<String>("summary_trip_id").orEmpty() }
    val hasTelemetryArg = remember { previousEntry?.savedStateHandle?.get<Boolean>("summary_has_telemetry") ?: false }
    val origin = remember { previousEntry?.savedStateHandle?.get<String>("summary_origin") ?: "Unknown" }
    val dest = remember { previousEntry?.savedStateHandle?.get<String>("summary_dest") ?: "Unknown" }
    val distKm = remember { previousEntry?.savedStateHandle?.get<Double>("summary_dist_km") ?: 0.0 }
    val durationMins = remember { previousEntry?.savedStateHandle?.get<Double>("summary_duration_mins") ?: 0.0 }
    val durationSecs = remember {
        previousEntry?.savedStateHandle?.get<Long>("summary_duration_secs")
            ?: (durationMins * 60.0).roundToInt().toLong().coerceAtLeast(0L)
    }
    val maxSpeed = remember { previousEntry?.savedStateHandle?.get<Int>("summary_max_speed") ?: 0 }
    val fallbackLat = remember { previousEntry?.savedStateHandle?.get<Double>("summary_fallback_lat") }
    val fallbackLon = remember { previousEntry?.savedStateHandle?.get<Double>("summary_fallback_lon") }
    val isHistoryView = remember { previousEntry?.savedStateHandle?.get<Boolean>("summary_is_history") ?: false }
    val avgSpeed = remember { if (durationSecs > 0L) ((distKm / (durationSecs / 3600.0))).roundToInt() else 0 }

    val telemetrySummary: RideTelemetrySummary? = remember(tripIdArg, hasTelemetryArg, isHistoryView) {
        when {
            isHistoryView && tripIdArg.isNotBlank() -> repository.getTripTrack(tripIdArg)
            hasTelemetryArg -> repository.peekPendingTelemetry()
            else -> null
        }
    }
    val trackPoints = telemetrySummary?.trackPoints.orEmpty()
    val trackRoutePoints = remember(trackPoints) {
        trackPoints.map { RoutePoint(it.latitude, it.longitude, "") }
    }
    val heroMapRoutePoints = remember(trackRoutePoints, fallbackLat, fallbackLon, origin) {
        when {
            trackRoutePoints.isNotEmpty() -> trackRoutePoints
            fallbackLat != null && fallbackLon != null &&
                fallbackLat.isFinite() && fallbackLon.isFinite() -> listOf(RoutePoint(fallbackLat, fallbackLon, origin))
            else -> emptyList()
        }
    }
    var replayIndex by remember { mutableStateOf(0) }
    var isReplayPlaying by remember { mutableStateOf(false) }
    var replaySpeedMultiplier by remember { mutableStateOf(1) }
    var gpxExportMsg by remember { mutableStateOf<String?>(null) }
    var mapShareMsg by remember { mutableStateOf<String?>(null) }
    var isCapturingMapCard by remember { mutableStateOf(false) }
    var fitRouteCounter by remember { mutableStateOf(0) }
    var activeSummaryMap by remember { mutableStateOf<MapLibreMap?>(null) }

    val distDecimals = if (distKm < 10.0) 2 else 1
    val distDisplay = remember(distKm, riderPrefs.useKm) { riderPrefs.formatDistance(distKm, decimals = distDecimals) }
    val timeDisplay = remember(durationSecs) { RideTrackEngine.formatElapsedTime(durationSecs) }
    val speedUnit = if (riderPrefs.useKm) "km/h" else "mph"
    val avgSpeedDisplay = if (riderPrefs.useKm) avgSpeed else (avgSpeed * 0.621371).roundToInt()
    val maxSpeedDisplay = if (riderPrefs.useKm) maxSpeed else (maxSpeed * 0.621371).roundToInt()

    LaunchedEffect(isReplayPlaying, replaySpeedMultiplier, trackPoints.size) {
        if (isReplayPlaying && trackPoints.size >= 2) {
            while (isReplayPlaying) {
                delay((350L / replaySpeedMultiplier).coerceAtLeast(60L))
                if (replayIndex < trackPoints.lastIndex) {
                    replayIndex++
                } else {
                    isReplayPlaying = false
                }
            }
        }
    }

    val estimatedFuelCost = remember(distKm) { repository.estimateTripFuelCost(distKm, avgMileage, fuelPrice) }
    val roundedRideKm = remember(distKm) { distKm.roundToInt().coerceAtLeast(if (distKm >= 0.3) 1 else 0) }
    var updateBikeOdo by remember { mutableStateOf(roundedRideKm > 0 && !isHistoryView) }
    var updatedOdoValue by remember { mutableStateOf<Int?>(null) }

    var isSaved by remember { mutableStateOf(isHistoryView) }
    val todayDate = remember { SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date()) }
    val displayDate = remember { previousEntry?.savedStateHandle?.get<String>("summary_date")?.ifBlank { todayDate } ?: todayDate }

    fun captureAndShareRideCard() {
        val map = activeSummaryMap
        if (map == null) {
            mapShareMsg = "Map is still loading. Wait a moment and try again."
            return
        }
        if (isCapturingMapCard) return
        isCapturingMapCard = true
        mapShareMsg = "Capturing Strava-style ride map snapshot..."
        map.snapshot { bitmap ->
            val res = RideTrackEngine.exportAndShareRideMapCard(
                context = context,
                mapBitmap = bitmap,
                tripTitle = "$origin to $dest",
                bikeName = "${activeBike.make} ${activeBike.model}",
                displayDate = displayDate,
                distanceText = distDisplay,
                timeText = timeDisplay,
                topSpeedText = "$maxSpeedDisplay $speedUnit",
                maxLeftLeanDeg = telemetrySummary?.maxLeftLeanDeg ?: 0f,
                maxRightLeanDeg = telemetrySummary?.maxRightLeanDeg ?: 0f
            )
            isCapturingMapCard = false
            mapShareMsg = if (res.success) "✓ ${res.message}" else res.message
        }
    }

    Scaffold(
        containerColor = MidnightNavy,
        topBar = {
            MotoTopBar(
                title = "Trip Summary",
                subtitle = displayDate
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            val stravaOrange = Color(0xFFFC4C02)
            val safeIdx = replayIndex.coerceIn(0, (trackPoints.size - 1).coerceAtLeast(0))
            val cursorPt = trackPoints.getOrNull(safeIdx)

            if (heroMapRoutePoints.isNotEmpty()) {
                val showReplayBike = (isReplayPlaying || replayIndex > 0) && trackPoints.size >= 2 && cursorPt != null
                val mapCenter = heroMapRoutePoints.first().let { LatLng(it.latitude, it.longitude) }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = DarkGraphite,
                    border = BorderStroke(1.5.dp, stravaOrange.copy(alpha = 0.65f)),
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(286.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(20.dp))
                    ) {
                        MapLibreNativeMapView(
                            modifier = Modifier.fillMaxSize(),
                            styleUrl = MapLibreConstants.OPENFREEMAP_LIBERTY_STYLE_URL,
                            centerLatLng = mapCenter,
                            zoomLevel = 15.0,
                            userLat = if (showReplayBike) cursorPt?.latitude else null,
                            userLon = if (showReplayBike) cursorPt?.longitude else null,
                            recenterTrigger = fitRouteCounter,
                            routePoints = heroMapRoutePoints,
                            originName = origin,
                            destName = dest,
                            routeColorHex = "#FC4C02",
                            routeCasingColorHex = "#FFFFFF",
                            useStartFinishPins = true,
                            useTextureMode = true,
                            bottomCameraPaddingPx = 225,
                            onMapReady = { map -> activeSummaryMap = map }
                        )

                        // Top-left status pill
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(12.dp)
                                .clip(RoundedCornerShape(50))
                                .background(MidnightNavy.copy(alpha = 0.86f))
                                .border(1.dp, stravaOrange.copy(alpha = 0.7f), RoundedCornerShape(50))
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = SuccessGreen,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (heroMapRoutePoints.size >= 2) "DISTANCE COVERED MAP" else "GPS POSITION MAP",
                                color = TextPrimary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.9.sp
                            )
                        }

                        // Top-right Fit Route & Snapshot Picture buttons
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MidnightNavy.copy(alpha = 0.86f),
                                border = BorderStroke(1.dp, DividerBorderColor),
                                modifier = Modifier.size(36.dp),
                                onClick = { fitRouteCounter++ }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.MyLocation,
                                        contentDescription = "Fit Route",
                                        tint = ElectricCyan,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Surface(
                                shape = CircleShape,
                                color = MidnightNavy.copy(alpha = 0.86f),
                                border = BorderStroke(1.dp, stravaOrange.copy(alpha = 0.8f)),
                                modifier = Modifier.size(36.dp),
                                onClick = { captureAndShareRideCard() }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.CameraAlt,
                                        contentDescription = "Share Map Picture",
                                        tint = stravaOrange,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        // Bottom Strava-inspired gradient overlay showing Distance Covered & Route
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            MidnightNavy.copy(alpha = 0.78f),
                                            MidnightNavy.copy(alpha = 0.96f)
                                        )
                                    )
                                )
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "$origin → $dest",
                                    color = TextPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "$displayDate · ${activeBike.make} ${activeBike.model}",
                                    color = TextSecondary,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = "DISTANCE COVERED",
                                            color = stravaOrange,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.9.sp
                                        )
                                        Text(
                                            text = distDisplay,
                                            color = TextPrimary,
                                            fontSize = 20.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = "TIME",
                                            color = TextSecondary,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.8.sp
                                        )
                                        Text(
                                            text = timeDisplay,
                                            color = ElectricCyan,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "TOP SPEED",
                                            color = TextSecondary,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.8.sp
                                        )
                                        Text(
                                            text = "$maxSpeedDisplay $speedUnit",
                                            color = VibrantOrange,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (trackPoints.size >= 2) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = DarkGraphite,
                        border = BorderStroke(1.dp, DividerBorderColor),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                IconButton(
                                    onClick = {
                                        if (replayIndex >= trackPoints.lastIndex) replayIndex = 0
                                        isReplayPlaying = !isReplayPlaying
                                    },
                                    colors = IconButtonDefaults.iconButtonColors(
                                        containerColor = stravaOrange,
                                        contentColor = TextPrimary
                                    ),
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isReplayPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                        contentDescription = "Replay Track"
                                    )
                                }
                                Slider(
                                    value = safeIdx.toFloat(),
                                    onValueChange = {
                                        isReplayPlaying = false
                                        replayIndex = it.roundToInt().coerceIn(0, trackPoints.lastIndex)
                                    },
                                    valueRange = 0f..trackPoints.lastIndex.toFloat().coerceAtLeast(1f),
                                    colors = SliderDefaults.colors(
                                        thumbColor = stravaOrange,
                                        activeTrackColor = ElectricCyan,
                                        inactiveTrackColor = DividerBorderColor
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = { replaySpeedMultiplier = if (replaySpeedMultiplier == 1) 4 else 1 },
                                    contentPadding = PaddingValues(horizontal = 6.dp)
                                ) {
                                    Text("${replaySpeedMultiplier}x", color = ElectricCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }
                            cursorPt?.let { pt ->
                                val cursorLeanDir = when {
                                    pt.leanAngleDeg < -1.5f -> "L"
                                    pt.leanAngleDeg > 1.5f -> "R"
                                    else -> ""
                                }
                                val ptSpeed = if (riderPrefs.useKm) "${pt.speedKmH.roundToInt()} km/h" else "${(pt.speedKmH * 0.621371).roundToInt()} mph"
                                Text(
                                    text = "Replay ${safeIdx + 1}/${trackPoints.size} · Speed $ptSpeed · Alt ${pt.altitudeMeters.roundToInt()}m · Lean ${abs(pt.leanAngleDeg).roundToInt()}°$cursorLeanDir",
                                    color = TextSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Green dot marks start pin · Ride farther (>12m) to trace a multi-point path line.",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                }
            } else {
                MotoPhotoBanner(
                    imageRes = R.drawable.img_trip_highway,
                    badgeText = if (isHistoryView) "Recorded Ride" else "Trip Completed",
                    title = "$origin → $dest",
                    subtitle = "Completed on $displayDate",
                    height = 175.dp,
                    badgeIcon = Icons.Default.CheckCircle,
                    accentColor = SuccessGreen
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            MotoCard(borderColor = ElectricCyan.copy(alpha = 0.45f)) {
                Text(
                    text = "ACTUAL RIDE STATISTICS",
                    color = ElectricCyan,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp
                )
                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MotoStatTile(
                        label = "Distance",
                        value = distDisplay,
                        modifier = Modifier.weight(1f)
                    )
                    MotoStatTile(
                        label = "Time Taken",
                        value = timeDisplay,
                        valueColor = ElectricCyan,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MotoStatTile(
                        label = "Top Speed (GPS)",
                        value = "$maxSpeedDisplay $speedUnit",
                        icon = Icons.Default.Speed,
                        accentColor = ErrorRed,
                        valueColor = ErrorRed,
                        modifier = Modifier.weight(1f)
                    )
                    MotoStatTile(
                        label = "Avg Speed",
                        value = "$avgSpeedDisplay $speedUnit",
                        icon = Icons.Default.Speed,
                        accentColor = VibrantOrange,
                        valueColor = VibrantOrange,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (telemetrySummary != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MotoStatTile(
                            label = "Max Left Lean",
                            value = "${telemetrySummary.maxLeftLeanDeg}°",
                            valueColor = ElectricCyan,
                            modifier = Modifier.weight(1f)
                        )
                        MotoStatTile(
                            label = "Max Right Lean",
                            value = "${telemetrySummary.maxRightLeanDeg}°",
                            valueColor = VibrantOrange,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = if (fuelPrice > 0.0) {
                        String.format(
                            Locale.US,
                            "Est. Fuel Cost: ₹%.0f (using %.1f km/L avg @ ₹%.1f/L)",
                            estimatedFuelCost,
                            avgMileage,
                            fuelPrice
                        )
                    } else {
                        String.format(
                            Locale.US,
                            "Log a refuel entry to calculate ₹ cost (bike est: %.1f km/L)",
                            avgMileage
                        )
                    },
                    color = ElectricCyan,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (telemetrySummary != null) {
                Spacer(modifier = Modifier.height(14.dp))

                MotoCard(borderColor = VibrantOrange.copy(alpha = 0.45f)) {
                    Text(
                        text = "ELEVATION & SPEED TELEMETRY",
                        color = VibrantOrange,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MotoStatTile(
                            label = "Elev Gain",
                            value = "+${telemetrySummary.elevationGainMeters}m",
                            valueColor = SuccessGreen,
                            modifier = Modifier.weight(1f)
                        )
                        MotoStatTile(
                            label = "Min Alt",
                            value = "${telemetrySummary.minAltitudeMeters}m",
                            valueColor = ElectricCyan,
                            modifier = Modifier.weight(1f)
                        )
                        MotoStatTile(
                            label = "Max Alt",
                            value = "${telemetrySummary.maxAltitudeMeters}m",
                            valueColor = VibrantOrange,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (trackPoints.size >= 2) {
                        Spacer(modifier = Modifier.height(12.dp))

                        // Elevation (Cyan) & Speed (Orange) Telemetry Chart synced with hero map scrubber
                        val altitudes = remember(trackPoints) { trackPoints.map { it.altitudeMeters.toFloat() } }
                        val speeds = remember(trackPoints) { trackPoints.map { it.speedKmH.toFloat() } }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(72.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(DarkGraphite)
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val minAlt = altitudes.minOrNull() ?: 0f
                                val maxAlt = (altitudes.maxOrNull() ?: 1f).let { if (it - minAlt < 1f) minAlt + 10f else it }
                                val maxSpd = (speeds.maxOrNull() ?: 1f).coerceAtLeast(10f)
                                val count = trackPoints.size

                                val elevPath = Path()
                                val spdPath = Path()
                                for (i in 0 until count) {
                                    val x = (i.toFloat() / (count - 1).coerceAtLeast(1)) * size.width
                                    val yAlt = size.height - ((altitudes[i] - minAlt) / (maxAlt - minAlt)) * (size.height - 8f) - 4f
                                    val ySpd = size.height - (speeds[i] / maxSpd) * (size.height - 8f) - 4f
                                    if (i == 0) {
                                        elevPath.moveTo(x, yAlt)
                                        spdPath.moveTo(x, ySpd)
                                    } else {
                                        elevPath.lineTo(x, yAlt)
                                        spdPath.lineTo(x, ySpd)
                                    }
                                }
                                drawPath(elevPath, color = ElectricCyan, style = Stroke(width = 3f, cap = StrokeCap.Round))
                                drawPath(spdPath, color = VibrantOrange.copy(alpha = 0.75f), style = Stroke(width = 2.2f, cap = StrokeCap.Round))

                                val cursorX = (safeIdx.toFloat() / (count - 1).coerceAtLeast(1)) * size.width
                                drawLine(
                                    color = Color.White.copy(alpha = 0.85f),
                                    start = Offset(cursorX, 0f),
                                    end = Offset(cursorX, size.height),
                                    strokeWidth = 2f
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Cyan: Altitude (${telemetrySummary.minAltitudeMeters}–${telemetrySummary.maxAltitudeMeters}m)", color = ElectricCyan, fontSize = 10.sp)
                            Text("Orange: Speed Trace", color = VibrantOrange, fontSize = 10.sp)
                        }
                    }

                    if (heroMapRoutePoints.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(14.dp))
                        MotoSecondaryButton(
                            text = if (isCapturingMapCard) "Generating Ride Map Picture..." else "Share Ride Map Card (.PNG)",
                            icon = Icons.Default.CameraAlt,
                            accentColor = Color(0xFFFC4C02),
                            onClick = { captureAndShareRideCard() }
                        )
                        mapShareMsg?.let { msg ->
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = msg,
                                color = if (msg.startsWith("✓")) SuccessGreen else if (msg.startsWith("Capturing")) ElectricCyan else ErrorRed,
                                fontSize = 11.sp,
                                lineHeight = 16.sp
                            )
                        }
                    }

                    if (trackPoints.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        MotoSecondaryButton(
                            text = "Export & Share .GPX Track",
                            icon = Icons.Default.Share,
                            accentColor = ElectricCyan,
                            onClick = {
                                val res = RideTrackEngine.exportAndShareGpx(
                                    context = context,
                                    tripTitle = "$origin to $dest",
                                    bikeName = "${activeBike.make} ${activeBike.model}",
                                    summary = telemetrySummary
                                )
                                gpxExportMsg = if (res.success) {
                                    "✓ ${res.message}\nSaved: ${res.savedPath}"
                                } else {
                                    res.message
                                }
                            }
                        )
                        gpxExportMsg?.let { msg ->
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = msg,
                                color = if (msg.startsWith("✓")) SuccessGreen else ErrorRed,
                                fontSize = 11.sp,
                                lineHeight = 16.sp
                            )
                        }
                    }
                }
            }

            if (roundedRideKm > 0 && !isSaved && !isHistoryView) {
                Spacer(modifier = Modifier.height(14.dp))
                MotoCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Auto-Update Bike Odometer",
                                color = TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${activeBike.make} ${activeBike.model}: ${riderPrefs.formatOdometer(activeBike.odometerKm)} → ${riderPrefs.formatOdometer(activeBike.odometerKm + roundedRideKm)}",
                                color = VibrantOrange,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Switch(
                            checked = updateBikeOdo,
                            onCheckedChange = { updateBikeOdo = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = MidnightNavy, checkedTrackColor = VibrantOrange)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            if (isSaved) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(SuccessSurfaceBg)
                        .border(1.dp, SuccessGreen.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                        .padding(12.dp)
                ) {
                    val odoMsg = updatedOdoValue?.let { " & odometer updated to ${riderPrefs.formatOdometer(it)}!" } ?: "!"
                    Text("✓ Trip saved to History$odoMsg", color = SuccessGreen, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }

            if (!isHistoryView) {
                MotoPrimaryButton(
                    text = "Save to Ride History",
                    icon = Icons.Default.BookmarkAdd,
                    enabled = !isSaved,
                    onClick = {
                        val extraTelemetry = telemetrySummary?.let {
                            " • Elev +${it.elevationGainMeters}m • Lean ${it.maxLeftLeanDeg}°L/${it.maxRightLeanDeg}°R"
                        }.orEmpty()
                        val trip = Trip(
                            title = "$origin to $dest",
                            startLocation = origin,
                            destination = dest,
                            distanceKm = distKm,
                            estDurationHours = durationMins / 60.0,
                            fuelCostEst = estimatedFuelCost,
                            date = displayDate,
                            notes = "Completed Trip • Max Speed: $maxSpeed km/h • Avg Speed: $avgSpeed km/h$extraTelemetry"
                        )
                        repository.addTrip(trip)
                        if (telemetrySummary != null) {
                            repository.saveTripTrack(trip.id, telemetrySummary)
                            repository.clearPendingTelemetry()
                        }
                        if (updateBikeOdo && roundedRideKm > 0) {
                            val updatedBike = repository.incrementMotorcycleOdometer(roundedRideKm)
                            updatedOdoValue = updatedBike.odometerKm
                        }
                        isSaved = true
                    }
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            MotoSecondaryButton(
                text = if (isHistoryView) "Back to Saved Trips" else if (isSaved) "Return to Dashboard" else "Discard Trip",
                icon = Icons.Default.Cancel,
                accentColor = if (isSaved) ElectricCyan else ErrorRed,
                onClick = {
                    if (!isHistoryView && !isSaved) {
                        repository.clearPendingTelemetry()
                    }
                    if (isHistoryView) navController.popBackStack()
                    else navController.popBackStack(Screen.Dashboard.route, inclusive = false)
                }
            )

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}
