package com.example.motobuddy.ui.screens.maintenance

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalGasStation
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
import com.example.motobuddy.R
import com.example.motobuddy.mapping.LocationHelper
import com.example.motobuddy.mapping.MapLibreConstants
import com.example.motobuddy.mapping.MapLibreNativeMapView
import com.example.motobuddy.mapping.OsmRouteProvider
import com.example.motobuddy.mapping.PlaceSearchResult
import com.example.motobuddy.navigation.Screen
import com.example.motobuddy.ui.components.MotoCard
import com.example.motobuddy.ui.components.MotoPhotoBanner
import com.example.motobuddy.ui.components.MotoSecondaryButton
import com.example.motobuddy.ui.components.MotoStatusCard
import com.example.motobuddy.ui.components.MotoTopBar
import com.example.motobuddy.ui.theme.*
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun NearbyPetrolPumpsScreen(navController: NavController) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val pumpList = remember { mutableStateListOf<PlaceSearchResult>() }
    var isLoading by remember { mutableStateOf(true) }
    var isError by remember { mutableStateOf(false) }
    var manualLocationQuery by remember { mutableStateOf("") }
    var locationStatusText by remember { mutableStateOf("Querying OpenStreetMap Nearby...") }

    var userLat by remember { mutableStateOf<Double?>(null) }
    var userLon by remember { mutableStateOf<Double?>(null) }
    var resolvedOriginLabel by remember { mutableStateOf("") }
    var focusedPump by remember { mutableStateOf<PlaceSearchResult?>(null) }

    fun fetchFuelStations(customLocation: String? = null) {
        coroutineScope.launch {
            isLoading = true
            isError = false
            focusedPump = null
            try {
                val results = if (!customLocation.isNullOrBlank()) {
                    val cleanCity = customLocation.trim()
                    userLat = null
                    userLon = null
                    resolvedOriginLabel = cleanCity
                    locationStatusText = "Search Location: $cleanCity"
                    OsmRouteProvider.searchNearbyPlacesWithCoords("petrol pump", cleanCity, null, null)
                } else {
                    val userLoc = LocationHelper.getCurrentLocation(context)
                    if (userLoc != null) {
                        userLat = userLoc.latitude
                        userLon = userLoc.longitude
                        val placeName = LocationHelper.getPlaceName(context, userLoc.latitude, userLoc.longitude)
                        resolvedOriginLabel = placeName
                        locationStatusText = "Near $placeName"
                        OsmRouteProvider.searchNearbyPlacesWithCoords("petrol pump", null, userLoc.latitude, userLoc.longitude)
                    } else {
                        locationStatusText = "Location Permission / GPS Required for Nearby Auto-Search"
                        emptyList()
                    }
                }
                pumpList.clear()
                pumpList.addAll(results)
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
            fetchFuelStations()
        }
    }

    LaunchedEffect(Unit) {
        if (LocationHelper.hasLocationPermission(context)) {
            fetchFuelStations()
        } else {
            isLoading = false
        }
    }

    Scaffold(
        containerColor = MidnightNavy,
        topBar = {
            MotoTopBar(
                title = "Nearby Fuel Stations",
                subtitle = "OpenStreetMap Petrol Pump Locator",
                onBackClick = { navController.popBackStack() },
                actions = {
                    IconButton(onClick = { fetchFuelStations(manualLocationQuery.ifBlank { null }) }) {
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

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = CardBackground,
                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                ) {
                    MapLibreNativeMapView(
                        modifier = Modifier.fillMaxSize(),
                        styleUrl = MapLibreConstants.OPENFREEMAP_LIBERTY_STYLE_URL,
                        centerLatLng = org.maplibre.android.geometry.LatLng(userLat ?: 12.9716, userLon ?: 77.5946),
                        zoomLevel = 13.5,
                        userLat = userLat,
                        userLon = userLon,
                        poiList = pumpList.toList(),
                        focusedPoiLat = focusedPump?.latitude,
                        focusedPoiLon = focusedPump?.longitude
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                MotoPhotoBanner(
                    imageRes = R.drawable.img_fuel_station_night,
                    badgeText = "Fuel Station Search",
                    title = "Nearby Petrol Pumps",
                    subtitle = locationStatusText,
                    height = 120.dp,
                    badgeIcon = Icons.Default.LocalGasStation
                )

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
                            IconButton(onClick = { fetchFuelStations(manualLocationQuery) }) {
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
                                    fetchFuelStations()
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
                            Text("Searching OpenStreetMap for nearby fuel stations...", color = TextSecondary, fontSize = 12.sp)
                        }
                    }
                }
            } else if (isError) {
                item {
                    MotoStatusCard(
                        icon = Icons.Default.Warning,
                        title = "Unable to Fetch Fuel Stations",
                        message = "Network or service error occurred while querying OpenStreetMap.",
                        accentColor = ErrorRed,
                        actionLabel = "Retry Search",
                        onActionClick = { fetchFuelStations(manualLocationQuery.ifBlank { null }) }
                    )
                }
            } else if (pumpList.isEmpty()) {
                item {
                    MotoStatusCard(
                        icon = Icons.Default.LocalGasStation,
                        title = "No Fuel Stations Found",
                        message = "No petrol pump places returned by OpenStreetMap for this region. Use GPS or enter a location above."
                    )
                }
            } else {
                items(pumpList) { pump ->
                    val isSelected = focusedPump?.id == pump.id
                    MotoCard(
                        modifier = Modifier.clickable { focusedPump = pump },
                        borderColor = if (isSelected) ElectricCyan else DividerBorderColor
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(pump.name, color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            if (pump.distanceKm != null) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = DarkGraphite,
                                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.5f))
                                ) {
                                    Text(
                                        String.format(Locale.US, "%.1f km", pump.distanceKm),
                                        color = ElectricCyan,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        Text(pump.address, color = TextSecondary, fontSize = 12.sp, maxLines = 2)
                        Spacer(modifier = Modifier.height(14.dp))

                        MotoSecondaryButton(
                            text = "In-App Route To Fuel Station",
                            icon = Icons.Default.Navigation,
                            accentColor = VibrantOrange,
                            modifier = Modifier.height(44.dp),
                            onClick = {
                                val handle = navController.currentBackStackEntry?.savedStateHandle
                                if (resolvedOriginLabel.isNotBlank()) {
                                    handle?.set("prefill_origin", resolvedOriginLabel)
                                }
                                handle?.set("prefill_dest", pump.name)
                                pump.latitude?.let { handle?.set("prefill_dest_lat", it) }
                                pump.longitude?.let { handle?.set("prefill_dest_lon", it) }
                                navController.navigate(Screen.RouteSelection.route)
                            }
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(32.dp)) }
        }
    }
}
