package com.example.motobuddy.ui.screens.tripplanning

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AltRoute
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.motobuddy.data.model.Trip
import com.example.motobuddy.data.repository.MotoRepository
import com.example.motobuddy.navigation.Screen
import com.example.motobuddy.ui.components.MotoCard
import com.example.motobuddy.ui.components.MotoPrimaryButton
import com.example.motobuddy.ui.components.MotoSectionHeader
import com.example.motobuddy.ui.components.MotoStatTile
import com.example.motobuddy.ui.components.MotoStatusCard
import com.example.motobuddy.ui.components.MotoTopBar
import com.example.motobuddy.ui.theme.*
import kotlinx.coroutines.launch

@Composable
fun TripHistoryScreen(navController: NavController) {
    val context = LocalContext.current
    val repository = remember { MotoRepository(context) }
    val riderPrefs = remember { repository.getPreferences() }
    val coroutineScope = rememberCoroutineScope()
    val trips = remember { mutableStateListOf<Trip>() }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        coroutineScope.launch {
            val remoteResult = repository.fetchSavedTripsRemote()
            trips.clear()
            trips.addAll(remoteResult.getOrDefault(repository.getSavedTrips()))
            isLoading = false
        }
    }

    Scaffold(
        containerColor = MidnightNavy,
        topBar = {
            MotoTopBar(
                title = "Saved Trips & History",
                subtitle = "${trips.size} Recorded Routes",
                onBackClick = { navController.popBackStack() }
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Spacer(modifier = Modifier.height(6.dp))
                MotoSectionHeader(title = "Your Saved Routes")
            }

            if (isLoading) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = VibrantOrange)
                    }
                }
            } else if (trips.isEmpty()) {
                item {
                    MotoStatusCard(
                        icon = Icons.AutoMirrored.Filled.AltRoute,
                        title = "No Saved Trips",
                        message = "Use 'Plan Custom Route' to calculate and save new trips to your account.",
                        actionLabel = "Plan a Route",
                        onActionClick = { navController.navigate(Screen.RouteSelection.route) }
                    )
                }
            } else {
                items(trips) { trip ->
                    val savedTrack = remember(trip.id) { repository.getTripTrack(trip.id) }
                    MotoCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = trip.title, color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(text = "${trip.startLocation} → ${trip.destination}", color = ElectricCyan, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                if (savedTrack != null && savedTrack.trackPoints.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "GPX TRACK · ${savedTrack.trackPoints.size} pts · Elev +${savedTrack.elevationGainMeters}m · Peak Lean ${savedTrack.peakLeanDeg()}°",
                                        color = VibrantOrange,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            IconButton(onClick = {
                                repository.deleteTrip(trip.id)
                                trips.remove(trip)
                            }) {
                                Icon(imageVector = Icons.Default.Delete, contentDescription = "Delete", tint = MutedText)
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MotoStatTile(
                                label = "Distance",
                                value = riderPrefs.formatDistance(trip.distanceKm, decimals = 0),
                                modifier = Modifier.weight(1f)
                            )
                            MotoStatTile(
                                label = "Fuel Cost",
                                value = "₹${trip.fuelCostEst.toInt()}",
                                valueColor = VibrantOrange,
                                modifier = Modifier.weight(1f)
                            )
                            MotoStatTile(
                                label = "Duration",
                                value = "${trip.estDurationHours} hrs",
                                valueColor = ElectricCyan,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        val hasTrack = savedTrack != null && savedTrack.trackPoints.isNotEmpty()
                        MotoPrimaryButton(
                            text = if (hasTrack) "Replay Track & Export GPX" else "View Trip Details",
                            icon = Icons.Default.Navigation,
                            modifier = Modifier.height(44.dp),
                            onClick = {
                                navController.currentBackStackEntry?.savedStateHandle?.set("summary_trip_id", trip.id)
                                navController.currentBackStackEntry?.savedStateHandle?.set("summary_origin", trip.startLocation)
                                navController.currentBackStackEntry?.savedStateHandle?.set("summary_dest", trip.destination)
                                navController.currentBackStackEntry?.savedStateHandle?.set("summary_dist_km", trip.distanceKm)
                                navController.currentBackStackEntry?.savedStateHandle?.set("summary_duration_mins", trip.estDurationHours * 60.0)

                                var spd = 0
                                try {
                                    val match = Regex("Max Speed: (\\d+) km/h").find(trip.notes)
                                    if (match != null) {
                                        spd = match.groupValues[1].toInt()
                                    }
                                } catch (e: Exception) {}

                                navController.currentBackStackEntry?.savedStateHandle?.set("summary_max_speed", spd)
                                navController.currentBackStackEntry?.savedStateHandle?.set("summary_is_history", true)
                                navController.currentBackStackEntry?.savedStateHandle?.set("summary_date", trip.date)
                                navController.navigate(Screen.TripSummary.route)
                            }
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(32.dp)) }
        }
    }
}
