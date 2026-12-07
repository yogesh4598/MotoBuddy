package com.example.motobuddy.ui.screens.safety

import android.Manifest
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.motobuddy.mapping.LocationHelper
import com.example.motobuddy.mapping.OsmRouteProvider
import com.example.motobuddy.mapping.PlaceSearchResult
import com.example.motobuddy.ui.components.MotoCard
import com.example.motobuddy.ui.components.MotoSecondaryButton
import com.example.motobuddy.ui.components.MotoStatusCard
import com.example.motobuddy.ui.components.MotoTopBar
import com.example.motobuddy.ui.theme.*
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun NearbyHospitalsScreen(navController: NavController) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val hospitalList = remember { mutableStateListOf<PlaceSearchResult>() }
    var isLoading by remember { mutableStateOf(true) }
    var isError by remember { mutableStateOf(false) }
    var manualLocationQuery by remember { mutableStateOf("") }
    var locationStatusText by remember { mutableStateOf("Querying OpenStreetMap Nearby...") }

    fun fetchHospitals(customLocation: String? = null) {
        coroutineScope.launch {
            isLoading = true
            isError = false
            try {
                val userLoc = LocationHelper.getCurrentLocation(context)
                val results = if (userLoc != null && customLocation.isNullOrBlank()) {
                    val placeName = LocationHelper.getPlaceName(context, userLoc.latitude, userLoc.longitude)
                    locationStatusText = "Near $placeName"
                    OsmRouteProvider.searchNearbyPlacesWithCoords("hospital", null, userLoc.latitude, userLoc.longitude)
                } else if (!customLocation.isNullOrBlank()) {
                    locationStatusText = "Search Location: $customLocation"
                    OsmRouteProvider.searchNearbyPlacesWithCoords("hospital", customLocation, null, null)
                } else {
                    locationStatusText = "Location Permission / GPS Required for Nearby Auto-Search"
                    emptyList()
                }
                hospitalList.clear()
                hospitalList.addAll(results)
            } catch (e: Exception) {
                isError = true
            } finally {
                isLoading = false
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            fetchHospitals()
        }
    }

    LaunchedEffect(Unit) {
        if (LocationHelper.hasLocationPermission(context)) {
            fetchHospitals()
        } else {
            isLoading = false
        }
    }

    fun navigateToHospital(hospital: PlaceSearchResult) {
        val uri = if (hospital.latitude != null && hospital.longitude != null) {
            Uri.parse(
                String.format(
                    Locale.US,
                    "geo:%.6f,%.6f?q=%.6f,%.6f(%s)",
                    hospital.latitude,
                    hospital.longitude,
                    hospital.latitude,
                    hospital.longitude,
                    Uri.encode(hospital.name)
                )
            )
        } else {
            Uri.parse("geo:0,0?q=${Uri.encode(hospital.address)}")
        }
        val intent = Intent(Intent.ACTION_VIEW, uri)
        context.startActivity(Intent.createChooser(intent, "Navigate to Hospital:"))
    }

    Scaffold(
        containerColor = MidnightNavy,
        topBar = {
            MotoTopBar(
                title = "Nearby Hospitals",
                subtitle = "OpenStreetMap Medical Locator",
                onBackClick = { navController.popBackStack() },
                actions = {
                    IconButton(onClick = { fetchHospitals(manualLocationQuery.ifBlank { null }) }) {
                        Icon(imageVector = Icons.Default.Refresh, contentDescription = "Refresh", tint = VibrantOrange)
                    }
                }
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Spacer(modifier = Modifier.height(6.dp))

                MotoCard(
                    containerColor = ErrorSurfaceBg,
                    borderColor = ErrorRed.copy(alpha = 0.6f)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(imageVector = Icons.Default.LocalHospital, contentDescription = "Hospital", tint = ErrorRed, modifier = Modifier.size(24.dp))
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("OPEN-SOURCE HOSPITAL LOCATOR", color = ErrorRed, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                            Text(locationStatusText, color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = manualLocationQuery,
                        onValueChange = { manualLocationQuery = it },
                        singleLine = true,
                        placeholder = { Text("Enter city or area name...", color = MutedText, fontSize = 12.sp) },
                        modifier = Modifier.weight(1f),
                        trailingIcon = {
                            IconButton(onClick = { fetchHospitals(manualLocationQuery) }) {
                                Icon(imageVector = Icons.Default.Search, contentDescription = "Search", tint = VibrantOrange)
                            }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = VibrantOrange,
                            unfocusedBorderColor = DividerBorderColor,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedContainerColor = CardBackground,
                            unfocusedContainerColor = CardBackground
                        ),
                        shape = RoundedCornerShape(14.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = CardBackground,
                        border = BorderStroke(1.dp, DividerBorderColor)
                    ) {
                        IconButton(
                            onClick = {
                                if (LocationHelper.hasLocationPermission(context)) {
                                    fetchHospitals()
                                } else {
                                    permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                                }
                            },
                            modifier = Modifier.size(52.dp)
                        ) {
                            Icon(imageVector = Icons.Default.MyLocation, contentDescription = "GPS", tint = ElectricCyan)
                        }
                    }
                }
            }

            if (isLoading) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = VibrantOrange)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Querying OpenStreetMap Overpass/Nominatim API...", color = TextSecondary, fontSize = 12.sp)
                        }
                    }
                }
            } else if (isError) {
                item {
                    MotoStatusCard(
                        icon = Icons.Default.Warning,
                        title = "Unable to Fetch Hospitals",
                        message = "Network or service error occurred while querying OpenStreetMap.",
                        accentColor = ErrorRed,
                        actionLabel = "Retry OpenStreetMap Query",
                        onActionClick = { fetchHospitals(manualLocationQuery.ifBlank { null }) }
                    )
                }
            } else if (hospitalList.isEmpty()) {
                item {
                    MotoStatusCard(
                        icon = Icons.Default.LocalHospital,
                        title = "No Hospitals Found",
                        message = "No hospital records returned by OpenStreetMap for this search area. Use GPS or enter a city name above."
                    )
                }
            } else {
                items(hospitalList) { hospital ->
                    MotoCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(hospital.name, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            if (hospital.distanceKm != null) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = DarkGraphite,
                                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.5f))
                                ) {
                                    Text(
                                        String.format(Locale.US, "%.1f km", hospital.distanceKm),
                                        color = ElectricCyan,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        Text(hospital.address, color = TextSecondary, fontSize = 12.sp, maxLines = 2)
                        Spacer(modifier = Modifier.height(14.dp))

                        MotoSecondaryButton(
                            text = "Navigate to Hospital",
                            icon = Icons.Default.Navigation,
                            accentColor = ElectricCyan,
                            modifier = Modifier.height(44.dp),
                            onClick = { navigateToHospital(hospital) }
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(32.dp)) }
        }
    }
}
