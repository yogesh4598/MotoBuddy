package com.example.motobuddy.ui.screens.tripplanning

import android.Manifest
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.motobuddy.R
import com.example.motobuddy.data.repository.MotoRepository
import com.example.motobuddy.mapping.LocationHelper
import com.example.motobuddy.mapping.OsmRouteProvider
import com.example.motobuddy.mapping.PlaceSearchResult
import com.example.motobuddy.navigation.Screen
import com.example.motobuddy.ui.components.MotoCard
import com.example.motobuddy.ui.components.MotoPhotoBanner
import com.example.motobuddy.ui.components.MotoPrimaryButton
import com.example.motobuddy.ui.components.MotoSecondaryButton
import com.example.motobuddy.ui.components.MotoSectionHeader
import com.example.motobuddy.ui.components.MotoStatusCard
import com.example.motobuddy.ui.components.MotoTopBar
import com.example.motobuddy.ui.theme.*
import kotlinx.coroutines.launch

@Composable
fun TouristPlacesScreen(navController: NavController) {
    val context = LocalContext.current
    val riderPrefs = remember { MotoRepository(context).getPreferences() }
    val coroutineScope = rememberCoroutineScope()

    val spotTypes = listOf(
        "Viewpoints" to "viewpoint",
        "Waterfalls & Lakes" to "waterfall lake",
        "Forts & Landmarks" to "fort attraction",
        "Rider Cafes" to "cafe"
    )
    var selectedTypeIdx by remember { mutableStateOf(0) }
    var manualCity by remember { mutableStateOf("") }
    var areaLabel by remember { mutableStateOf("Your Area") }
    var hasPermission by remember { mutableStateOf(LocationHelper.hasLocationPermission(context)) }
    var isLoading by remember { mutableStateOf(true) }
    val spots = remember { mutableStateListOf<PlaceSearchResult>() }

    fun loadNearbySpots(cityOverride: String? = null) {
        coroutineScope.launch {
            isLoading = true
            try {
                val query = spotTypes[selectedTypeIdx].second
                val cleanCity = cityOverride?.trim().orEmpty()
                val res = if (cleanCity.isNotEmpty()) {
                    areaLabel = cleanCity
                    OsmRouteProvider.searchNearbyPlacesWithCoords(query, cleanCity, null, null)
                } else {
                    val loc = if (LocationHelper.hasLocationPermission(context)) {
                        LocationHelper.getCurrentLocation(context)
                    } else null
                    if (loc != null) {
                        areaLabel = LocationHelper.getPlaceName(context, loc.latitude, loc.longitude)
                        OsmRouteProvider.searchNearbyPlacesWithCoords(query, null, loc.latitude, loc.longitude)
                    } else {
                        emptyList()
                    }
                }
                spots.clear()
                spots.addAll(res)
            } catch (_: Exception) {
                spots.clear()
            } finally {
                isLoading = false
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
        if (granted) loadNearbySpots()
    }

    LaunchedEffect(selectedTypeIdx) {
        if (manualCity.isNotBlank()) {
            loadNearbySpots(manualCity)
        } else if (LocationHelper.hasLocationPermission(context)) {
            hasPermission = true
            loadNearbySpots()
        } else {
            isLoading = false
        }
    }

    fun openExternalMaps(place: PlaceSearchResult) {
        val uri = if (place.latitude != 0.0 && place.longitude != 0.0) {
            Uri.parse("geo:${place.latitude},${place.longitude}?q=${Uri.encode(place.name)}")
        } else {
            Uri.parse("geo:0,0?q=${Uri.encode("${place.name} ${place.address}")}")
        }
        val intent = Intent(Intent.ACTION_VIEW, uri)
        context.startActivity(Intent.createChooser(intent, "Navigate with:"))
    }

    Scaffold(
        containerColor = MidnightNavy,
        topBar = {
            MotoTopBar(
                title = "Points of Interest",
                subtitle = "Nearby Viewpoints & Pit Stops · $areaLabel",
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
                MotoPhotoBanner(
                    imageRes = R.drawable.img_explore_viewpoint,
                    badgeText = "Live OpenStreetMap",
                    title = "Scenic Pit Stops",
                    subtitle = "Discover viewpoints, waterfalls, forts & rider cafes near $areaLabel",
                    height = 150.dp,
                    badgeIcon = Icons.Default.Place
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = manualCity,
                        onValueChange = { manualCity = it },
                        singleLine = true,
                        placeholder = { Text("Search city or use GPS...", color = MutedText, fontSize = 12.sp) },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { loadNearbySpots(manualCity) }),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = VibrantOrange,
                            unfocusedBorderColor = DividerBorderColor,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedContainerColor = CardBackground,
                            unfocusedContainerColor = CardBackground
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { loadNearbySpots(manualCity) },
                        colors = IconButtonDefaults.iconButtonColors(containerColor = VibrantOrange, contentColor = MidnightNavy)
                    ) {
                        Icon(Icons.Default.Search, contentDescription = "Search City")
                    }
                    IconButton(
                        onClick = {
                            manualCity = ""
                            if (LocationHelper.hasLocationPermission(context)) loadNearbySpots()
                            else permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                        },
                        colors = IconButtonDefaults.iconButtonColors(containerColor = CardBackground, contentColor = ElectricCyan)
                    ) {
                        Icon(Icons.Default.MyLocation, contentDescription = "Use GPS")
                    }
                }
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(spotTypes) { idx, (label, _) ->
                        val selected = idx == selectedTypeIdx
                        FilterChip(
                            selected = selected,
                            onClick = { selectedTypeIdx = idx },
                            label = { Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElectricCyan,
                                selectedLabelColor = MidnightNavy,
                                containerColor = CardBackground,
                                labelColor = TextPrimary
                            ),
                            border = BorderStroke(1.dp, if (selected) ElectricCyan else DividerBorderColor)
                        )
                    }
                }
            }

            if (isLoading) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().height(150.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = ElectricCyan)
                            Spacer(modifier = Modifier.height(10.dp))
                            Text("Finding rider viewpoints near $areaLabel...", color = TextSecondary, fontSize = 12.sp)
                        }
                    }
                }
            } else if (!hasPermission && manualCity.isBlank() && spots.isEmpty()) {
                item {
                    MotoStatusCard(
                        icon = Icons.Default.MyLocation,
                        title = "Enable Location or Search a City",
                        message = "Grant GPS permission to load viewpoints, falls, and rider stops around you.",
                        actionLabel = "Enable GPS",
                        onActionClick = { permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION) }
                    )
                }
            } else if (spots.isEmpty()) {
                item {
                    MotoStatusCard(
                        icon = Icons.Default.Place,
                        title = "No Viewpoints Found Nearby",
                        message = "Try switching categories or searching a nearby town/hill station.",
                        actionLabel = "Retry Query",
                        onActionClick = { loadNearbySpots(manualCity.ifBlank { null }) }
                    )
                }
            } else {
                item {
                    MotoSectionHeader(title = "${spots.size} Nearby Rider Pit Stops")
                }

                items(spots) { place ->
                    MotoCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(place.name, color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            place.distanceKm?.let { dist ->
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = DarkGraphite,
                                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.5f))
                                ) {
                                    Text(
                                        text = riderPrefs.formatDistance(dist, decimals = 1),
                                        color = ElectricCyan,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(imageVector = Icons.Default.LocationOn, contentDescription = "Loc", tint = VibrantOrange, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(place.address, color = TextSecondary, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            MotoPrimaryButton(
                                text = "Plan Ride Here",
                                icon = Icons.Default.Navigation,
                                onClick = {
                                    navController.currentBackStackEntry?.savedStateHandle?.set("prefill_origin", areaLabel)
                                    navController.currentBackStackEntry?.savedStateHandle?.set("prefill_dest", place.name)
                                    navController.navigate(Screen.RouteSelection.route)
                                },
                                modifier = Modifier.weight(1f).height(44.dp)
                            )
                            MotoSecondaryButton(
                                text = "External Map",
                                accentColor = ElectricCyan,
                                onClick = { openExternalMaps(place) },
                                modifier = Modifier.weight(0.8f).height(44.dp)
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(32.dp)) }
        }
    }
}
