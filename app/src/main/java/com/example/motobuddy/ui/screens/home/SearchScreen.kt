package com.example.motobuddy.ui.screens.home

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.motobuddy.data.repository.MotoRepository
import com.example.motobuddy.mapping.LocationHelper
import com.example.motobuddy.mapping.OsmRouteProvider
import com.example.motobuddy.mapping.PlaceSearchResult
import com.example.motobuddy.navigation.Screen
import com.example.motobuddy.ui.components.MotoCard
import com.example.motobuddy.ui.components.MotoSectionHeader
import com.example.motobuddy.ui.components.MotoTopBar
import com.example.motobuddy.ui.theme.*
import kotlinx.coroutines.launch

@Composable
fun SearchScreen(navController: NavController) {
    val context = LocalContext.current
    val riderPrefs = remember { MotoRepository(context).getPreferences() }
    val coroutineScope = rememberCoroutineScope()

    val prefillQuery = remember(navController.previousBackStackEntry) {
        navController.previousBackStackEntry?.savedStateHandle?.get<String>("prefill_query").orEmpty()
    }

    var searchQuery by remember { mutableStateOf(prefillQuery) }
    val searchResults = remember { mutableStateListOf<PlaceSearchResult>() }
    var isSearching by remember { mutableStateOf(false) }

    var gpsLat by remember { mutableStateOf<Double?>(null) }
    var gpsLon by remember { mutableStateOf<Double?>(null) }
    var anchorPlaceName by remember { mutableStateOf("Resolving location...") }
    var hasPermission by remember { mutableStateOf(LocationHelper.hasLocationPermission(context)) }

    suspend fun ensureAnchorCoordinates() {
        if (gpsLat == null && LocationHelper.hasLocationPermission(context)) {
            val loc = LocationHelper.getCurrentLocation(context)
            if (loc != null) {
                gpsLat = loc.latitude
                gpsLon = loc.longitude
                anchorPlaceName = LocationHelper.getPlaceName(context, loc.latitude, loc.longitude)
            } else {
                anchorPlaceName = "Global OpenStreetMap"
            }
        } else if (!LocationHelper.hasLocationPermission(context)) {
            anchorPlaceName = "Grant GPS for local bias"
        }
    }

    fun performSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return
        coroutineScope.launch {
            isSearching = true
            ensureAnchorCoordinates()
            val results = OsmRouteProvider.searchNearbyPlacesWithCoords(
                query = trimmed,
                location = if (gpsLat == null) "India" else null,
                userLat = gpsLat,
                userLon = gpsLon
            )
            searchResults.clear()
            searchResults.addAll(results)
            isSearching = false
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
        if (granted) {
            coroutineScope.launch {
                ensureAnchorCoordinates()
                if (searchQuery.isNotBlank()) performSearch(searchQuery)
            }
        }
    }

    LaunchedEffect(Unit) {
        ensureAnchorCoordinates()
        if (prefillQuery.isNotBlank()) {
            performSearch(prefillQuery)
        }
    }

    Scaffold(
        containerColor = MidnightNavy,
        topBar = {
            MotoTopBar(
                title = "Search Routes & Services",
                subtitle = "Near $anchorPlaceName · OpenStreetMap",
                onBackClick = { navController.popBackStack() }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    singleLine = true,
                    placeholder = {
                        Text(
                            "Search petrol pumps, passes, viewpoints, cafes...",
                            color = MutedText,
                            fontSize = 13.sp
                        )
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { performSearch(searchQuery) }),
                    trailingIcon = {
                        IconButton(onClick = { performSearch(searchQuery) }) {
                            Icon(imageVector = Icons.Default.Search, contentDescription = "Search", tint = VibrantOrange)
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = VibrantOrange,
                        unfocusedBorderColor = DividerBorderColor,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        focusedContainerColor = CardBackground,
                        unfocusedContainerColor = CardBackground,
                        cursorColor = VibrantOrange
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = { permLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION) },
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = CardBackground,
                        contentColor = if (hasPermission) ElectricCyan else VibrantOrange
                    )
                ) {
                    Icon(imageVector = Icons.Default.MyLocation, contentDescription = "GPS Lock")
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            if (isSearching) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = VibrantOrange)
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Searching OpenStreetMap near $anchorPlaceName...", color = TextSecondary, fontSize = 12.sp)
                    }
                }
            } else if (searchResults.isEmpty()) {
                MotoSectionHeader(title = "Quick Live Searches")
                Spacer(modifier = Modifier.height(12.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AssistChip(
                        onClick = {
                            searchQuery = "Petrol Pump"
                            performSearch("Petrol Pump")
                        },
                        label = { Text("Petrol Pumps", fontSize = 12.sp, color = TextPrimary, fontWeight = FontWeight.SemiBold) },
                        colors = AssistChipDefaults.assistChipColors(containerColor = CardBackground),
                        border = BorderStroke(1.dp, DividerBorderColor)
                    )
                    AssistChip(
                        onClick = {
                            searchQuery = "Motorcycle Repair"
                            performSearch("Motorcycle Repair")
                        },
                        label = { Text("Repair Shops", fontSize = 12.sp, color = TextPrimary, fontWeight = FontWeight.SemiBold) },
                        colors = AssistChipDefaults.assistChipColors(containerColor = CardBackground),
                        border = BorderStroke(1.dp, DividerBorderColor)
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AssistChip(
                        onClick = {
                            searchQuery = "Scenic Mountain Pass"
                            performSearch("Scenic Mountain Pass")
                        },
                        label = { Text("Scenic Passes", fontSize = 12.sp, color = ElectricCyan, fontWeight = FontWeight.SemiBold) },
                        colors = AssistChipDefaults.assistChipColors(containerColor = CardBackground),
                        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.4f))
                    )
                    AssistChip(
                        onClick = {
                            searchQuery = "Hospital"
                            performSearch("Hospital")
                        },
                        label = { Text("Emergency Hospitals", fontSize = 12.sp, color = ErrorRed, fontWeight = FontWeight.SemiBold) },
                        colors = AssistChipDefaults.assistChipColors(containerColor = CardBackground),
                        border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.4f))
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AssistChip(
                        onClick = {
                            searchQuery = "Viewpoint"
                            performSearch("Viewpoint")
                        },
                        label = { Text("Viewpoints", fontSize = 12.sp, color = VibrantOrange, fontWeight = FontWeight.SemiBold) },
                        colors = AssistChipDefaults.assistChipColors(containerColor = CardBackground),
                        border = BorderStroke(1.dp, VibrantOrange.copy(alpha = 0.4f))
                    )
                    AssistChip(
                        onClick = {
                            searchQuery = "Rider Cafe"
                            performSearch("Cafe")
                        },
                        label = { Text("Rider Cafes", fontSize = 12.sp, color = TextPrimary, fontWeight = FontWeight.SemiBold) },
                        colors = AssistChipDefaults.assistChipColors(containerColor = CardBackground),
                        border = BorderStroke(1.dp, DividerBorderColor)
                    )
                }
            } else {
                MotoSectionHeader(
                    title = "Search Results (${searchResults.size})",
                    actionText = "Clear",
                    onActionClick = { searchResults.clear(); searchQuery = "" }
                )
                Spacer(modifier = Modifier.height(12.dp))

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(searchResults) { result ->
                        MotoCard(
                            onClick = {
                                if (gpsLat != null && anchorPlaceName.isNotBlank() && !anchorPlaceName.startsWith("Grant")) {
                                    navController.currentBackStackEntry?.savedStateHandle?.set("prefill_origin", anchorPlaceName)
                                }
                                navController.currentBackStackEntry?.savedStateHandle?.set("prefill_dest", result.name)
                                navController.navigate(Screen.RouteSelection.route)
                            }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(DarkGraphite)
                                        .border(1.dp, VibrantOrange.copy(alpha = 0.45f), RoundedCornerShape(10.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.LocationOn,
                                        contentDescription = "Place",
                                        tint = VibrantOrange,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = result.name,
                                        color = TextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    val distSuffix = result.distanceKm?.let { " · ${riderPrefs.formatDistance(it, 1)}" } ?: ""
                                    Text(
                                        text = "${result.address}$distSuffix",
                                        color = TextSecondary,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Default.ChevronRight,
                                    contentDescription = "Plan Ride",
                                    tint = MutedText
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
