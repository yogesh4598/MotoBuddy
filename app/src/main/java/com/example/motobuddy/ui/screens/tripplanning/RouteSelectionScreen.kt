package com.example.motobuddy.ui.screens.tripplanning

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsBike
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.motobuddy.data.model.Trip
import com.example.motobuddy.data.repository.MotoRepository
import com.example.motobuddy.mapping.LocationHelper
import com.example.motobuddy.mapping.MapLibreConstants
import com.example.motobuddy.mapping.MapLibreNativeMapView
import com.example.motobuddy.mapping.OsmRouteProvider
import com.example.motobuddy.mapping.RoutePoint
import com.example.motobuddy.mapping.RouteStep
import com.example.motobuddy.navigation.Screen
import com.example.motobuddy.ui.components.MotoCard
import com.example.motobuddy.ui.components.MotoPrimaryButton
import com.example.motobuddy.ui.components.MotoSectionHeader
import com.example.motobuddy.ui.components.MotoStatTile
import com.example.motobuddy.ui.components.MotoTextField
import com.example.motobuddy.ui.components.MotoTopBar
import com.example.motobuddy.ui.theme.*
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun RouteSelectionScreen(navController: NavController) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val repository = remember { MotoRepository(context) }
    val riderPrefs = remember { repository.getPreferences() }
    val motorcycle = remember { repository.getMotorcycle() }
    val fuelLogs = remember { repository.getFuelEntries() }
    val avgMileage = remember { repository.calculateAverageMileage(fuelLogs) }
    val latestFuelPrice = remember { repository.getLatestFuelPrice() }

    val previousEntry = navController.previousBackStackEntry
    val prefillOrigin = remember(previousEntry) {
        previousEntry?.savedStateHandle?.get<String>("prefill_origin").orEmpty()
    }
    val prefillDest = remember(previousEntry) {
        previousEntry?.savedStateHandle?.get<String>("prefill_dest").orEmpty()
    }
    val prefillDestLat = remember(previousEntry) {
        previousEntry?.savedStateHandle?.get<Double>("prefill_dest_lat")
    }
    val prefillDestLon = remember(previousEntry) {
        previousEntry?.savedStateHandle?.get<Double>("prefill_dest_lon")
    }

    var startLoc by remember { mutableStateOf(prefillOrigin.ifBlank { "My Current Location" }) }
    var startLat by remember { mutableStateOf<Double?>(null) }
    var startLon by remember { mutableStateOf<Double?>(null) }
    var isLocatingStart by remember { mutableStateOf(false) }

    var destLoc by remember { mutableStateOf(prefillDest) }
    var destLat by remember { mutableStateOf(prefillDestLat) }
    var destLon by remember { mutableStateOf(prefillDestLon) }
    var customMileageInput by remember { mutableStateOf(String.format(Locale.US, "%.1f", avgMileage)) }
    var customFuelPriceInput by remember { mutableStateOf(String.format(Locale.US, "%.1f", latestFuelPrice)) }
    var tripSavedSuccess by remember { mutableStateOf(false) }

    var isCalculating by remember { mutableStateOf(false) }
    var calculatedDistKm by remember { mutableStateOf(0.0) }
    var calculatedDurationMins by remember { mutableStateOf(0.0) }
    var routePointsList by remember { mutableStateOf<List<RoutePoint>>(emptyList()) }
    var routeStepsList by remember { mutableStateOf<List<RouteStep>>(emptyList()) }
    var isOsmRoute by remember { mutableStateOf(false) }
    var routingErrorMsg by remember { mutableStateOf<String?>(null) }

    fun calculateSelectedRoute() {
        if (startLoc.isNotBlank() && destLoc.isNotBlank()) {
            isCalculating = true
            routingErrorMsg = null
            coroutineScope.launch {
                val route = OsmRouteProvider.calculateRouteWithCoords(
                    startLat = startLat,
                    startLon = startLon,
                    origin = startLoc.trim(),
                    destination = destLoc.trim(),
                    destLat = destLat,
                    destLon = destLon
                )
                if (route.isRealTimeRouting && route.distanceKm > 0.0 && route.points.size >= 2) {
                    calculatedDistKm = route.distanceKm
                    calculatedDurationMins = route.estimatedDurationMinutes
                    routePointsList = route.points
                    routeStepsList = route.steps
                    isOsmRoute = true
                } else {
                    isOsmRoute = false
                    calculatedDistKm = 0.0
                    calculatedDurationMins = 0.0
                    routePointsList = emptyList()
                    routeStepsList = emptyList()
                    routingErrorMsg = route.errorMessage ?: "Unable to find route for '$startLoc' → '$destLoc'. Please verify location names."
                }
                isCalculating = false
            }
        }
    }

    fun handleUseCurrentLocation() {
        coroutineScope.launch {
            isLocatingStart = true
            routingErrorMsg = null
            val loc = LocationHelper.getCurrentLocation(context)
            if (loc != null) {
                startLat = loc.latitude
                startLon = loc.longitude
                startLoc = LocationHelper.getPlaceName(context, loc.latitude, loc.longitude)
                calculateSelectedRoute()
            } else {
                routingErrorMsg = "GPS location unavailable. Ensure Location/GPS services are enabled on device."
            }
            isLocatingStart = false
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            handleUseCurrentLocation()
        } else {
            routingErrorMsg = "Location permission denied. You can manually enter a starting location."
        }
    }

    LaunchedEffect(Unit) {
        if (prefillOrigin.isBlank() && LocationHelper.hasLocationPermission(context)) {
            val initLoc = LocationHelper.getCurrentLocation(context)
            if (initLoc != null) {
                startLat = initLoc.latitude
                startLon = initLoc.longitude
                startLoc = LocationHelper.getPlaceName(context, initLoc.latitude, initLoc.longitude)
            }
        }
        if (destLoc.isNotBlank()) {
            calculateSelectedRoute()
        }
    }

    val parsedMileage = remember(customMileageInput) { customMileageInput.toDoubleOrNull() ?: avgMileage }
    val parsedFuelPrice = remember(customFuelPriceInput) { customFuelPriceInput.toDoubleOrNull() ?: 104.5 }

    val distanceKm = calculatedDistKm
    val estHours = remember(calculatedDurationMins) { String.format(Locale.US, "%.1f", calculatedDurationMins / 60.0).toDoubleOrNull() ?: 0.0 }
    val fuelLiters = remember(distanceKm, parsedMileage) { if (parsedMileage > 0) distanceKm / parsedMileage else 0.0 }
    val fuelCostEst = remember(fuelLiters, parsedFuelPrice) { fuelLiters * parsedFuelPrice }

    Scaffold(
        containerColor = MidnightNavy,
        topBar = {
            MotoTopBar(
                title = "Plan Custom Route",
                subtitle = "MapLibre + OSRM Live Routing",
                onBackClick = { navController.popBackStack() }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .imePadding()
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            // Native MapLibre OpenFreeMap Vector Map Container
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = CardBackground,
                border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.45f)),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(230.dp)
            ) {
                MapLibreNativeMapView(
                    modifier = Modifier.fillMaxSize(),
                    styleUrl = MapLibreConstants.OPENFREEMAP_LIBERTY_STYLE_URL,
                    centerLatLng = MapLibreConstants.CHENNAI_LAT_LNG,
                    zoomLevel = MapLibreConstants.DEFAULT_ZOOM,
                    routePoints = routePointsList,
                    originName = startLoc,
                    destName = destLoc
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Routing Status Strip
            Surface(
                color = DarkGraphite,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, if (routingErrorMsg != null) ErrorRed.copy(alpha = 0.5f) else DividerBorderColor),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Navigation,
                        contentDescription = "OSM",
                        tint = if (routingErrorMsg != null) ErrorRed else ElectricCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text("MapLibre Native + OpenFreeMap Liberty", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Text(
                            text = if (isCalculating) "Calculating OSRM route geometry..." else if (isOsmRoute) "Live route polyline & ${routeStepsList.size} turn steps" else routingErrorMsg ?: "Enter locations to query OSRM",
                            color = if (routingErrorMsg != null) ErrorRed else ElectricCyan,
                            fontSize = 11.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Route Waypoints Card
            MotoCard {
                MotoSectionHeader(title = "Route Waypoints")
                Spacer(modifier = Modifier.height(12.dp))

                MotoTextField(
                    value = startLoc,
                    onValueChange = {
                        startLoc = it
                        startLat = null
                        startLon = null
                    },
                    label = "Start Location",
                    leadingIcon = Icons.Default.MyLocation,
                    accentColor = ElectricCyan,
                    trailingIcon = {
                        if (isLocatingStart) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = ElectricCyan, strokeWidth = 2.dp)
                        }
                    }
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(DarkGraphite)
                        .clickable {
                            if (LocationHelper.hasLocationPermission(context)) {
                                handleUseCurrentLocation()
                            } else {
                                permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                            }
                        }
                        .padding(vertical = 8.dp, horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(imageVector = Icons.Default.MyLocation, contentDescription = "GPS", tint = ElectricCyan, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isLocatingStart) "Acquiring GPS location..." else "Use My Current Location",
                        color = ElectricCyan,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                MotoTextField(
                    value = destLoc,
                    onValueChange = {
                        destLoc = it
                        destLat = null
                        destLon = null
                    },
                    label = "Destination",
                    leadingIcon = Icons.Default.LocationOn
                )

                Spacer(modifier = Modifier.height(16.dp))

                MotoPrimaryButton(
                    text = if (isCalculating) "Finding real road route…" else "Calculate Route",
                    icon = Icons.Default.Navigation,
                    onClick = { calculateSelectedRoute() },
                    isLoading = isCalculating,
                    containerColor = ElectricCyan
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Motorcycle & Fuel Configuration Card
            MotoCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = Icons.AutoMirrored.Filled.DirectionsBike, contentDescription = "Bike", tint = VibrantOrange, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("GARAGE MOTORCYCLE & FUEL PARAMS", color = TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text("${motorcycle.make} ${motorcycle.model}", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MotoTextField(
                        value = customMileageInput,
                        onValueChange = { customMileageInput = it },
                        label = "Mileage (km/L)",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    MotoTextField(
                        value = customFuelPriceInput,
                        onValueChange = { customFuelPriceInput = it },
                        label = "Fuel Price (₹/L)",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Route Calculation Result Card
            MotoCard(borderColor = VibrantOrange.copy(alpha = 0.45f)) {
                Text("OSRM ROUTE SUMMARY", color = VibrantOrange, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
                Spacer(modifier = Modifier.height(6.dp))
                Text("$startLoc → $destLoc", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MotoStatTile(
                        label = "Distance",
                        value = if (distanceKm > 0) riderPrefs.formatDistance(distanceKm, decimals = 1) else "N/A",
                        modifier = Modifier.weight(1f)
                    )
                    MotoStatTile(
                        label = "Duration",
                        value = if (distanceKm > 0) "$estHours hrs" else "N/A",
                        valueColor = ElectricCyan,
                        modifier = Modifier.weight(1f)
                    )
                    MotoStatTile(
                        label = "Fuel Cost",
                        value = if (distanceKm > 0) String.format(Locale.US, "₹%.0f", fuelCostEst) else "N/A",
                        valueColor = VibrantOrange,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (distanceKm > 0) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Est. ${String.format(Locale.US, "%.1f", fuelLiters)} Liters fuel @ ₹$parsedFuelPrice/L for $parsedMileage km/L",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (tripSavedSuccess) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(SuccessSurfaceBg)
                        .border(1.dp, SuccessGreen.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                        .padding(12.dp)
                ) {
                    Text("✓ Trip saved to your Saved Trips & MySQL database!", color = SuccessGreen, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }

            MotoPrimaryButton(
                text = "Save Trip to My Account",
                icon = Icons.Default.BookmarkAdd,
                enabled = distanceKm > 0,
                containerColor = ElectricCyan,
                onClick = {
                    if (destLoc.isNotBlank() && distanceKm > 0) {
                        val newTrip = Trip(
                            title = "$startLoc to $destLoc Route",
                            startLocation = startLoc,
                            destination = destLoc,
                            distanceKm = distanceKm,
                            estDurationHours = estHours,
                            fuelCostEst = fuelCostEst,
                            date = "Planned"
                        )
                        repository.addTrip(newTrip)
                        tripSavedSuccess = true
                    }
                }
            )

            Spacer(modifier = Modifier.height(12.dp))

            MotoPrimaryButton(
                text = "Start In-App Live Navigation",
                icon = Icons.Default.Navigation,
                enabled = isOsmRoute && routePointsList.size >= 2,
                containerColor = VibrantOrange,
                onClick = {
                    val pointsString = routePointsList.joinToString(";") { "${it.latitude},${it.longitude}" }
                    val stepsString = routeStepsList.joinToString("~") {
                        "${it.instruction.replace("|", "/")}|${it.distanceMeters}|${it.maneuverType}|${it.latitude}|${it.longitude}"
                    }
                    navController.currentBackStackEntry?.savedStateHandle?.set("route_origin", startLoc.trim())
                    navController.currentBackStackEntry?.savedStateHandle?.set("route_destination", destLoc.trim())
                    navController.currentBackStackEntry?.savedStateHandle?.set("route_points_raw", pointsString)
                    navController.currentBackStackEntry?.savedStateHandle?.set("route_steps_raw", stepsString)
                    navController.navigate(Screen.LiveNavigation.route)
                }
            )

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}
