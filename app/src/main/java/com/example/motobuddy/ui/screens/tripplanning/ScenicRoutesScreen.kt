package com.example.motobuddy.ui.screens.tripplanning

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Landscape
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.motobuddy.R
import com.example.motobuddy.data.model.Trip
import com.example.motobuddy.data.repository.MotoRepository
import com.example.motobuddy.mapping.LocationHelper
import com.example.motobuddy.mapping.OsmRouteProvider
import com.example.motobuddy.mapping.PlaceSearchResult
import com.example.motobuddy.navigation.Screen
import com.example.motobuddy.ui.components.AnimatedMetricText
import com.example.motobuddy.ui.components.MotoCard
import com.example.motobuddy.ui.components.MotoPrimaryButton
import com.example.motobuddy.ui.components.MotoSecondaryButton
import com.example.motobuddy.ui.components.MotoSectionHeader
import com.example.motobuddy.ui.components.MotoSlideDeck
import com.example.motobuddy.ui.components.MotoSlideItem
import com.example.motobuddy.ui.components.MotoStatusCard
import com.example.motobuddy.ui.components.MotoTopBar
import com.example.motobuddy.ui.components.moto3DEntrance
import com.example.motobuddy.ui.theme.*
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun ScenicRoutesScreen(navController: NavController) {
    val context = LocalContext.current
    val repository = remember { MotoRepository(context) }
    val riderPrefs = remember { repository.getPreferences() }
    val coroutineScope = rememberCoroutineScope()

    val categories = listOf(
        "Passes & Ghats" to "scenic mountain pass",
        "Viewpoints" to "viewpoint",
        "Lakes & Falls" to "waterfall lake",
        "Off-Road Trails" to "off-road trail"
    )
    var selectedCategoryIdx by remember { mutableStateOf(0) }
    var customCityQuery by remember { mutableStateOf("") }
    var originLabel by remember { mutableStateOf("My Location") }
    var isLoading by remember { mutableStateOf(true) }
    var hasPermission by remember { mutableStateOf(LocationHelper.hasLocationPermission(context)) }
    val places = remember { mutableStateListOf<PlaceSearchResult>() }

    val scenicImages = remember {
        listOf(
            R.drawable.img_explore_mountain_pass,
            R.drawable.img_explore_viewpoint,
            R.drawable.img_explore_coastal_ghats
        )
    }

    fun loadScenicPlaces(cityOverride: String? = null) {
        coroutineScope.launch {
            isLoading = true
            try {
                val query = categories[selectedCategoryIdx].second
                val cleanCity = cityOverride?.trim().orEmpty()
                val results = if (cleanCity.isNotEmpty()) {
                    originLabel = cleanCity
                    OsmRouteProvider.searchNearbyPlacesWithCoords(query, cleanCity, null, null)
                } else {
                    val loc = if (LocationHelper.hasLocationPermission(context)) {
                        LocationHelper.getCurrentLocation(context)
                    } else null
                    if (loc != null) {
                        originLabel = LocationHelper.getPlaceName(context, loc.latitude, loc.longitude)
                        OsmRouteProvider.searchNearbyPlacesWithCoords(query, null, loc.latitude, loc.longitude)
                    } else {
                        emptyList()
                    }
                }
                places.clear()
                places.addAll(results)
            } catch (_: Exception) {
                places.clear()
            } finally {
                isLoading = false
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
        if (granted) loadScenicPlaces()
    }

    LaunchedEffect(selectedCategoryIdx) {
        if (customCityQuery.isNotBlank()) {
            loadScenicPlaces(customCityQuery)
        } else if (LocationHelper.hasLocationPermission(context)) {
            hasPermission = true
            loadScenicPlaces()
        } else {
            isLoading = false
        }
    }

    Scaffold(
        containerColor = MidnightNavy,
        topBar = {
            MotoTopBar(
                title = "Scenic Rider Routes",
                subtitle = if (places.isNotEmpty()) "Near $originLabel · OpenStreetMap" else "Discover Passes & Twisties",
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = customCityQuery,
                        onValueChange = { customCityQuery = it },
                        singleLine = true,
                        placeholder = { Text("Enter region/city or use GPS...", color = MutedText, fontSize = 12.sp) },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { loadScenicPlaces(customCityQuery) }),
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
                        onClick = { loadScenicPlaces(customCityQuery) },
                        colors = IconButtonDefaults.iconButtonColors(containerColor = VibrantOrange, contentColor = MidnightNavy)
                    ) {
                        Icon(Icons.Default.Search, contentDescription = "Search Region")
                    }
                    IconButton(
                        onClick = {
                            customCityQuery = ""
                            if (LocationHelper.hasLocationPermission(context)) loadScenicPlaces()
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
                    itemsIndexed(categories) { idx, (label, _) ->
                        val selected = idx == selectedCategoryIdx
                        FilterChip(
                            selected = selected,
                            onClick = { selectedCategoryIdx = idx },
                            label = { Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = VibrantOrange,
                                selectedLabelColor = MidnightNavy,
                                containerColor = CardBackground,
                                labelColor = TextPrimary
                            ),
                            border = BorderStroke(1.dp, if (selected) VibrantOrange else DividerBorderColor)
                        )
                    }
                }
            }

            if (isLoading) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = VibrantOrange)
                            Spacer(modifier = Modifier.height(10.dp))
                            Text("Discovering scenic passes & twisties near you...", color = TextSecondary, fontSize = 12.sp)
                        }
                    }
                }
            } else if (!hasPermission && customCityQuery.isBlank() && places.isEmpty()) {
                item {
                    MotoStatusCard(
                        icon = Icons.Default.MyLocation,
                        title = "Enable Location or Search a City",
                        message = "Grant GPS permission to discover scenic mountain passes, viewpoints, and twisty roads near your location.",
                        actionLabel = "Grant GPS Access",
                        onActionClick = { permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION) }
                    )
                }
            } else if (places.isEmpty()) {
                item {
                    MotoStatusCard(
                        icon = Icons.Default.Landscape,
                        title = "No Scenic Routes Found Nearby",
                        message = "No matching OpenStreetMap passes/viewpoints found in this radius. Try another category or enter a nearby hill region.",
                        actionLabel = "Retry Search",
                        onActionClick = { loadScenicPlaces(customCityQuery.ifBlank { null }) }
                    )
                }
            } else {
                item {
                    val scenicSlides = remember(places.toList(), originLabel) {
                        places.take(5).map { spot ->
                            val approxKm = ((spot.distanceKm ?: 25.0) * 1.25).coerceAtLeast(1.0)
                            MotoSlideItem(
                                badge = "3D SCENIC ROUTE",
                                title = spot.name,
                                subtitle = "$originLabel → ${spot.name} · Est. ${riderPrefs.formatDistance(approxKm, decimals = 1)}",
                                metricValue = riderPrefs.formatDistance(approxKm, decimals = 1),
                                accentColor = VibrantOrange,
                                icon = Icons.Default.Landscape,
                                actionLabel = "Open Planner",
                                onClick = {
                                    navController.currentBackStackEntry?.savedStateHandle?.set("prefill_origin", originLabel)
                                    navController.currentBackStackEntry?.savedStateHandle?.set("prefill_dest", spot.name)
                                    navController.navigate(Screen.RouteSelection.route)
                                }
                            )
                        }
                    }
                    if (scenicSlides.isNotEmpty()) {
                        MotoSlideDeck(slides = scenicSlides, autoAdvanceMs = 4800L)
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                    MotoSectionHeader(
                        title = "${places.size} Discovered Scenic Destinations",
                        actionText = "Refresh",
                        onActionClick = { loadScenicPlaces(customCityQuery.ifBlank { null }) }
                    )
                }

                itemsIndexed(places) { idx, item ->
                    val approxRoadKm = ((item.distanceKm ?: 25.0) * 1.25).coerceAtLeast(1.0)
                    val estFuelCost = repository.estimateTripFuelCost(approxRoadKm)
                    val imageRes = scenicImages[idx % scenicImages.size]

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = CardBackground,
                        border = BorderStroke(1.dp, DividerBorderColor),
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .moto3DEntrance(delayMillis = (idx.coerceAtMost(6) * 55))
                    ) {
                        Column {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(148.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = imageRes),
                                    contentDescription = item.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(Color.Transparent, MidnightNavy.copy(alpha = 0.86f))
                                            )
                                        )
                                )
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MidnightNavy.copy(alpha = 0.85f),
                                    border = BorderStroke(1.dp, VibrantOrange.copy(alpha = 0.6f)),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.Landscape, contentDescription = null, tint = VibrantOrange, modifier = Modifier.size(13.dp))
                                        Spacer(modifier = Modifier.width(5.dp))
                                        AnimatedMetricText(
                                            targetValue = riderPrefs.convertDistance(approxRoadKm).toFloat(),
                                            decimals = 1,
                                            suffix = " ${riderPrefs.distanceUnit()}",
                                            color = TextPrimary,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(text = item.name, color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "$originLabel → ${item.name} · Est. ${String.format(Locale.US, "₹%.0f", estFuelCost)} fuel",
                                    color = ElectricCyan,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(text = item.address, color = TextSecondary, fontSize = 12.sp, lineHeight = 18.sp)

                                Spacer(modifier = Modifier.height(14.dp))

                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    MotoPrimaryButton(
                                        text = "Plan Ride",
                                        icon = Icons.Default.Navigation,
                                        onClick = {
                                            navController.currentBackStackEntry?.savedStateHandle?.set("prefill_origin", originLabel)
                                            navController.currentBackStackEntry?.savedStateHandle?.set("prefill_dest", item.name)
                                            navController.navigate(Screen.RouteSelection.route)
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                    MotoSecondaryButton(
                                        text = "Save",
                                        icon = Icons.Default.BookmarkAdd,
                                        accentColor = ElectricCyan,
                                        onClick = {
                                            val trip = Trip(
                                                title = "${categories[selectedCategoryIdx].first}: ${item.name}",
                                                startLocation = originLabel,
                                                destination = item.name,
                                                distanceKm = approxRoadKm,
                                                estDurationHours = approxRoadKm / 40.0,
                                                fuelCostEst = estFuelCost,
                                                date = "Saved Route"
                                            )
                                            repository.addTrip(trip)
                                            navController.navigate(Screen.TripHistory.route)
                                        },
                                        modifier = Modifier.weight(0.75f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(32.dp)) }
        }
    }
}
