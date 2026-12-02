package com.example.motobuddy.ui.screens.tripplanning

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Landscape
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Route
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.motobuddy.R
import com.example.motobuddy.data.model.Trip
import com.example.motobuddy.data.repository.MotoRepository
import com.example.motobuddy.mapping.LocationHelper
import com.example.motobuddy.mapping.OsmRouteProvider
import com.example.motobuddy.mapping.RoutePoint
import com.example.motobuddy.mapping.RouteStep
import com.example.motobuddy.navigation.Screen
import com.example.motobuddy.ui.components.MotoCard
import com.example.motobuddy.ui.components.MotoPhotoBanner
import com.example.motobuddy.ui.components.MotoPrimaryButton
import com.example.motobuddy.ui.components.MotoSecondaryButton
import com.example.motobuddy.ui.components.MotoStatTile
import com.example.motobuddy.ui.components.MotoTopBar
import com.example.motobuddy.ui.theme.*
import java.util.Locale

@Composable
fun RouteDetailsScreen(navController: NavController) {
    val context = LocalContext.current
    val repository = remember { MotoRepository(context) }
    val riderPrefs = remember { repository.getPreferences() }
    val avgMileage = remember { repository.getAverageMileageKmL() }
    val fuelPrice = remember { repository.getLatestFuelPrice() }

    val previousEntry = navController.previousBackStackEntry
    val prefillTitle = remember(previousEntry) {
        previousEntry?.savedStateHandle?.get<String>("prefill_title").orEmpty()
    }
    val prefillOrigin = remember(previousEntry) {
        previousEntry?.savedStateHandle?.get<String>("prefill_origin").orEmpty()
    }
    val prefillDest = remember(previousEntry) {
        previousEntry?.savedStateHandle?.get<String>("prefill_dest").orEmpty()
    }

    var routeTitle by remember { mutableStateOf(prefillTitle.ifBlank { "Scenic Rider Route" }) }
    var origin by remember { mutableStateOf(prefillOrigin.ifBlank { "My Current Location" }) }
    var destination by remember { mutableStateOf(prefillDest) }
    var distanceKm by remember { mutableStateOf(0.0) }
    var durationMins by remember { mutableStateOf(0.0) }
    var routePoints by remember { mutableStateOf<List<RoutePoint>>(emptyList()) }
    var routeSteps by remember { mutableStateOf<List<RouteStep>>(emptyList()) }
    var isRoutingCalculated by remember { mutableStateOf(false) }
    var isSaved by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (destination.isBlank()) return@LaunchedEffect
        var startLat: Double? = null
        var startLon: Double? = null
        if (prefillOrigin.isBlank() && LocationHelper.hasLocationPermission(context)) {
            val loc = LocationHelper.getCurrentLocation(context)
            if (loc != null) {
                startLat = loc.latitude
                startLon = loc.longitude
                origin = LocationHelper.getPlaceName(context, loc.latitude, loc.longitude)
            }
        }
        val routeResult = OsmRouteProvider.calculateRouteWithCoords(startLat, startLon, origin, destination)
        distanceKm = routeResult.distanceKm
        durationMins = routeResult.estimatedDurationMinutes
        routePoints = routeResult.points
        routeSteps = routeResult.steps
        isRoutingCalculated = routeResult.isRealTimeRouting
    }

    fun launchNavigation(dest: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=${Uri.encode(dest)}"))
        context.startActivity(Intent.createChooser(intent, "Navigate with:"))
    }

    Scaffold(
        containerColor = MidnightNavy,
        topBar = {
            MotoTopBar(
                title = "Route Specifications",
                subtitle = "$origin → $destination",
                onBackClick = { navController.popBackStack() }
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

            MotoPhotoBanner(
                imageRes = R.drawable.img_explore_mountain_pass,
                badgeText = "OpenStreetMap Route",
                title = routeTitle,
                subtitle = "$origin → $destination",
                height = 190.dp,
                badgeIcon = Icons.Default.Landscape
            )

            Spacer(modifier = Modifier.height(16.dp))

            MotoCard(borderColor = VibrantOrange.copy(alpha = 0.4f)) {
                Text(
                    text = "LIVE TELEMETRY SPECIFICATIONS",
                    color = TextSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.1.sp
                )
                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val estCost = repository.estimateTripFuelCost(distanceKm, avgMileage, fuelPrice)
                    MotoStatTile(
                        label = "Distance",
                        value = if (distanceKm > 0) riderPrefs.formatDistance(distanceKm, decimals = 1) else "...",
                        modifier = Modifier.weight(1f)
                    )
                    MotoStatTile(
                        label = "Duration",
                        value = if (durationMins > 0) "${(durationMins / 60.0).toInt()}h ${(durationMins % 60).toInt()}m" else "...",
                        valueColor = ElectricCyan,
                        modifier = Modifier.weight(1f)
                    )
                    MotoStatTile(
                        label = "Est. Fuel",
                        value = when {
                            distanceKm <= 0 -> "..."
                            fuelPrice > 0.0 -> String.format(Locale.US, "₹%.0f", estCost)
                            else -> "Set Fuel"
                        },
                        valueColor = VibrantOrange,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    if (fuelPrice > 0.0) {
                        String.format(Locale.US, "Fuel estimate uses %.1f km/L bike average @ ₹%.1f/L", avgMileage, fuelPrice)
                    } else {
                        String.format(Locale.US, "Log a refuel entry to price fuel (bike spec: %.1f km/L)", avgMileage)
                    },
                    color = MutedText,
                    fontSize = 11.sp
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            MotoCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = Icons.Default.Route, contentDescription = "Engine", tint = ElectricCyan, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = if (isRoutingCalculated) "Distance & Travel Duration calculated live via OSRM Routing Engine" else "Querying OSRM routing engine...",
                        color = TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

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
                    Text("✓ Route saved to your Saved Trips & MySQL database!", color = SuccessGreen, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }

            MotoPrimaryButton(
                text = "Save Route to My Account",
                icon = Icons.Default.BookmarkAdd,
                enabled = distanceKm > 0,
                onClick = {
                    if (distanceKm > 0) {
                        val trip = Trip(
                            title = routeTitle,
                            startLocation = origin,
                            destination = destination,
                            distanceKm = distanceKm,
                            estDurationHours = durationMins / 60.0,
                            fuelCostEst = repository.estimateTripFuelCost(distanceKm, avgMileage, fuelPrice),
                            date = "Curated Route"
                        )
                        repository.addTrip(trip)
                        isSaved = true
                    }
                }
            )

            Spacer(modifier = Modifier.height(12.dp))

            MotoSecondaryButton(
                text = if (routePoints.size >= 2) "Start In-App Navigation" else "Plan Route on Map",
                icon = Icons.Default.Navigation,
                accentColor = ElectricCyan,
                onClick = {
                    if (routePoints.size >= 2) {
                        val pointsString = routePoints.joinToString(";") { "${it.latitude},${it.longitude}" }
                        val stepsString = routeSteps.joinToString("~") {
                            "${it.instruction.replace("|", "/")}|${it.distanceMeters}|${it.maneuverType}|${it.latitude}|${it.longitude}"
                        }
                        navController.currentBackStackEntry?.savedStateHandle?.set("route_origin", origin)
                        navController.currentBackStackEntry?.savedStateHandle?.set("route_destination", destination)
                        navController.currentBackStackEntry?.savedStateHandle?.set("route_points_raw", pointsString)
                        navController.currentBackStackEntry?.savedStateHandle?.set("route_steps_raw", stepsString)
                        navController.navigate(Screen.LiveNavigation.route)
                    } else {
                        navController.currentBackStackEntry?.savedStateHandle?.set("prefill_dest", destination)
                        navController.navigate(Screen.RouteSelection.route)
                    }
                }
            )

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}
