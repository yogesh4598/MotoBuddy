package com.example.motobuddy.ui.screens.tripplanning

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsBike
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Landscape
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.motobuddy.R
import com.example.motobuddy.data.repository.MotoRepository
import com.example.motobuddy.mapping.LocationHelper
import com.example.motobuddy.mapping.OsmRouteProvider
import com.example.motobuddy.mapping.PlaceSearchResult
import com.example.motobuddy.navigation.Screen
import com.example.motobuddy.ui.components.MotoPrimaryButton
import com.example.motobuddy.ui.components.MotoSecondaryButton
import com.example.motobuddy.ui.components.MotoSectionHeader
import com.example.motobuddy.ui.components.MotoSlideDeck
import com.example.motobuddy.ui.components.MotoSlideItem
import com.example.motobuddy.ui.components.moto3DEntrance
import com.example.motobuddy.ui.components.moto3DPressTilt
import com.example.motobuddy.ui.theme.*

@Composable
fun TripPlanningScreen(navController: NavController) {
    val context = LocalContext.current
    val riderPrefs = remember { MotoRepository(context).getPreferences() }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Scenic") }
    var gpsAreaName by remember { mutableStateOf("Nearby OpenStreetMap") }
    var isFetchingNearby by remember { mutableStateOf(false) }
    val discoveredRoutes = remember { mutableStateListOf<PlaceSearchResult>() }

    LaunchedEffect(selectedCategory) {
        isFetchingNearby = true
        try {
            val queryTerm = when (selectedCategory) {
                "Twisties" -> "scenic mountain pass"
                "Cafes" -> "cafe"
                "Off-road" -> "off-road trail"
                else -> "viewpoint"
            }
            val loc = if (LocationHelper.hasLocationPermission(context)) {
                LocationHelper.getCurrentLocation(context)
            } else null
            val results = if (loc != null) {
                gpsAreaName = LocationHelper.getPlaceName(context, loc.latitude, loc.longitude)
                OsmRouteProvider.searchNearbyPlacesWithCoords(queryTerm, null, loc.latitude, loc.longitude)
            } else {
                emptyList()
            }
            discoveredRoutes.clear()
            discoveredRoutes.addAll(results.take(4))
        } catch (_: Exception) {
            discoveredRoutes.clear()
        } finally {
            isFetchingNearby = false
        }
    }

    Scaffold(
        containerColor = MidnightNavy,
        topBar = {
            Column(modifier = Modifier.background(MidnightNavy)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(CardBackground)
                                .border(1.dp, VibrantOrange.copy(alpha = 0.5f), RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Explore,
                                contentDescription = "Explore",
                                tint = VibrantOrange,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Explore Routes",
                                color = TextPrimary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "DISCOVER & PLAN RIDES",
                                color = ElectricCyan,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.3.sp
                            )
                        }
                    }
                }
                HorizontalDivider(color = SubtleBorderColor, thickness = 1.dp)
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
        ) {
            Spacer(modifier = Modifier.height(14.dp))

            // Search Bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Search places, routes, cafes...", color = MutedText, fontSize = 13.sp) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            navController.currentBackStackEntry?.savedStateHandle?.set("prefill_query", searchQuery.trim())
                            navController.navigate(Screen.Search.route)
                        }
                    ),
                    leadingIcon = {
                        IconButton(
                            onClick = {
                                navController.currentBackStackEntry?.savedStateHandle?.set("prefill_query", searchQuery.trim())
                                navController.navigate(Screen.Search.route)
                            }
                        ) {
                            Icon(Icons.Default.Search, contentDescription = "Search", tint = VibrantOrange)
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
                    shape = RoundedCornerShape(16.dp)
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                MotoSectionHeader(title = "Categories")
            }
            Spacer(modifier = Modifier.height(12.dp))

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    CategoryChip(Icons.Default.Landscape, "Scenic", isSelected = selectedCategory == "Scenic") {
                        selectedCategory = "Scenic"
                    }
                }
                item {
                    CategoryChip(Icons.AutoMirrored.Filled.DirectionsBike, "Twisties", isSelected = selectedCategory == "Twisties") {
                        selectedCategory = "Twisties"
                    }
                }
                item {
                    CategoryChip(Icons.Default.Restaurant, "Cafes", isSelected = selectedCategory == "Cafes") {
                        selectedCategory = "Cafes"
                    }
                }
                item {
                    CategoryChip(Icons.Default.LocationOn, "Off-road", isSelected = selectedCategory == "Off-road") {
                        selectedCategory = "Off-road"
                    }
                }
            }

            Spacer(modifier = Modifier.height(26.dp))

            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                MotoSectionHeader(
                    title = "Nearby $selectedCategory Spots",
                    actionText = "See all",
                    onActionClick = { navController.navigate(Screen.ScenicRoutes.route) }
                )
            }
            Spacer(modifier = Modifier.height(14.dp))

            val fallbackImgs = remember {
                listOf(
                    R.drawable.img_explore_mountain_pass,
                    R.drawable.img_explore_coastal_ghats,
                    R.drawable.img_explore_viewpoint
                )
            }

            if (isFetchingNearby) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = VibrantOrange)
                }
            } else if (discoveredRoutes.isNotEmpty()) {
                val exploreSlides = discoveredRoutes.mapIndexed { idx, place ->
                    val approxRoad = ((place.distanceKm ?: 20.0) * 1.25).coerceAtLeast(1.0)
                    MotoSlideItem(
                        badge = selectedCategory.uppercase(),
                        title = place.name,
                        subtitle = "$gpsAreaName · ${place.address}",
                        metricValue = riderPrefs.formatDistance(approxRoad, 1),
                        accentColor = if (idx % 2 == 0) VibrantOrange else ElectricCyan,
                        icon = Icons.Default.Landscape,
                        actionLabel = "Route Details",
                        onClick = {
                            navController.currentBackStackEntry?.savedStateHandle?.set("prefill_title", place.name)
                            navController.currentBackStackEntry?.savedStateHandle?.set("prefill_origin", gpsAreaName)
                            navController.currentBackStackEntry?.savedStateHandle?.set("prefill_dest", place.name)
                            navController.navigate(Screen.RouteDetails.route)
                        }
                    )
                }
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    MotoSlideDeck(slides = exploreSlides, autoAdvanceMs = 4600L)
                }
                Spacer(modifier = Modifier.height(14.dp))
                discoveredRoutes.forEachIndexed { idx, place ->
                    val approxRoad = ((place.distanceKm ?: 20.0) * 1.25).coerceAtLeast(1.0)
                    RouteCard(
                        title = place.name,
                        subtitle = "$gpsAreaName · ${riderPrefs.formatDistance(approxRoad, 1)} · ${place.address}",
                        tag = selectedCategory.uppercase(),
                        imageRes = fallbackImgs[idx % fallbackImgs.size],
                        onClick = {
                            navController.currentBackStackEntry?.savedStateHandle?.set("prefill_title", place.name)
                            navController.currentBackStackEntry?.savedStateHandle?.set("prefill_origin", gpsAreaName)
                            navController.currentBackStackEntry?.savedStateHandle?.set("prefill_dest", place.name)
                            navController.navigate(Screen.RouteDetails.route)
                        }
                    )
                    if (idx < discoveredRoutes.lastIndex) {
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            } else {
                RouteCard(
                    title = "Discover Nearby Scenic Passes",
                    subtitle = "Open live OpenStreetMap passes & viewpoints search",
                    tag = "EXPLORE NEARBY",
                    imageRes = R.drawable.img_explore_mountain_pass,
                    onClick = { navController.navigate(Screen.ScenicRoutes.route) }
                )

                Spacer(modifier = Modifier.height(16.dp))

                RouteCard(
                    title = "Search Any Destination",
                    subtitle = "Find petrol pumps, cafes, ghats & pit stops",
                    tag = "LIVE SEARCH",
                    imageRes = R.drawable.img_explore_coastal_ghats,
                    onClick = { navController.navigate(Screen.Search.route) }
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MotoPrimaryButton(
                    text = "Plan New Trip",
                    onClick = { navController.navigate(Screen.RouteSelection.route) },
                    modifier = Modifier.weight(1f)
                )
                MotoSecondaryButton(
                    text = "Viewpoints",
                    icon = Icons.Default.Place,
                    accentColor = ElectricCyan,
                    onClick = { navController.navigate(Screen.TouristPlaces.route) },
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MotoSecondaryButton(
                    text = "Saved Trips",
                    onClick = { navController.navigate(Screen.TripHistory.route) },
                    modifier = Modifier.weight(1f)
                )
                MotoSecondaryButton(
                    text = "Track Ride (GPX)",
                    accentColor = ElectricCyan,
                    onClick = {
                        navController.currentBackStackEntry?.savedStateHandle?.set("free_track_mode", true)
                        navController.navigate(Screen.LiveNavigation.route)
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                MotoSecondaryButton(
                    text = "Live Place Search",
                    icon = Icons.Default.Search,
                    onClick = { navController.navigate(Screen.Search.route) }
                )
            }

            Spacer(modifier = Modifier.height(36.dp))
        }
    }
}

@Composable
fun CategoryChip(
    icon: ImageVector,
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit = {}
) {
    val backgroundColor = if (isSelected) VibrantOrange else CardBackground
    val contentColor = if (isSelected) MidnightNavy else TextPrimary
    val borderColor = if (isSelected) OrangeLight else DividerBorderColor
    val chipInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }

    Surface(
        shape = RoundedCornerShape(50),
        color = backgroundColor,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = if (isSelected) 6.dp else 2.dp,
        modifier = Modifier
            .moto3DPressTilt(interactionSource = chipInteraction, maxTiltDeg = 6f)
            .clip(RoundedCornerShape(50))
            .clickable(
                interactionSource = chipInteraction,
                indication = androidx.compose.foundation.LocalIndication.current
            ) { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                color = contentColor,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun RouteCard(
    title: String,
    subtitle: String,
    imageRes: Int,
    tag: String = "FEATURED ROUTE",
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Surface(
        shape = shape,
        color = CardBackground,
        border = BorderStroke(1.dp, DividerBorderColor),
        shadowElevation = 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .moto3DEntrance(initialRotationX = 12f)
            .moto3DPressTilt(interactionSource = interactionSource, maxTiltDeg = 5f)
            .clip(shape)
            .clickable(interactionSource = interactionSource, indication = androidx.compose.foundation.LocalIndication.current) { onClick() }
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(165.dp)
            ) {
                Image(
                    painter = painterResource(id = imageRes),
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    MidnightNavy.copy(alpha = 0.78f)
                                )
                            )
                        )
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MidnightNavy.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, VibrantOrange.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp)
                ) {
                    Text(
                        text = tag,
                        color = VibrantOrange,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.1.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        color = TextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = subtitle,
                        color = TextSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(DarkGraphite)
                        .border(1.dp, DividerBorderColor, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = "Go",
                        tint = VibrantOrange,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
