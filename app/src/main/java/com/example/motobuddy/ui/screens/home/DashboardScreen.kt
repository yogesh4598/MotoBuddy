package com.example.motobuddy.ui.screens.home

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AltRoute
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Landscape
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import com.example.motobuddy.R
import com.example.motobuddy.data.mechanic.BikeSpecsCatalog
import com.example.motobuddy.data.mechanic.SmartGarageIntelligence
import com.example.motobuddy.data.repository.MotoRepository
import com.example.motobuddy.navigation.Screen
import com.example.motobuddy.ui.components.AnimatedMetricText
import com.example.motobuddy.ui.components.MotoCard
import com.example.motobuddy.ui.components.moto3DCarouselItem
import com.example.motobuddy.ui.components.moto3DEntrance
import com.example.motobuddy.ui.components.moto3DFloatSpin
import com.example.motobuddy.ui.components.moto3DPressTilt
import com.example.motobuddy.ui.components.MotoPrimaryButton
import com.example.motobuddy.ui.components.MotoSecondaryButton
import com.example.motobuddy.ui.components.MotoSectionHeader
import com.example.motobuddy.ui.components.MotoStatTile
import com.example.motobuddy.ai.VoiceAssistantFab
import com.example.motobuddy.ui.theme.*
import kotlinx.coroutines.delay
data class CarouselSlide(
    val kicker: String,
    val title: String,
    val subtitle: String,
    val imageRes: Int,
    val icon: ImageVector,
    val route: String
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DashboardScreen(navController: NavController) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val repository = remember { MotoRepository(context) }
    var motorcycle by remember { mutableStateOf(repository.getMotorcycle()) }
    var maintenanceLogs by remember { mutableStateOf(repository.getMaintenanceRecords()) }
    var recentTrip by remember { mutableStateOf(repository.getSavedTrips().firstOrNull()) }
    var riderPrefs by remember { mutableStateOf(repository.getPreferences()) }

    val bikeSpec = remember(motorcycle) {
        BikeSpecsCatalog.findSpec(motorcycle.make, motorcycle.model)
    }
    val billSummary = remember(motorcycle, maintenanceLogs) {
        val billed = SmartGarageIntelligence.forecastComponentHealth(motorcycle, maintenanceLogs)
            .filter { it.hasBillBasis }
        val lowest = billed.minByOrNull { it.healthPercent ?: 100 }
        when {
            billed.isEmpty() -> "No service bills yet"
            lowest?.isWarning == true -> "${lowest.componentName} due (${lowest.remainingKm} km)"
            lowest != null -> "${lowest.componentName}: ${lowest.healthPercent}% left"
            else -> "Tracked from bills"
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                motorcycle = repository.getMotorcycle()
                maintenanceLogs = repository.getMaintenanceRecords()
                recentTrip = repository.getSavedTrips().firstOrNull()
                riderPrefs = repository.getPreferences()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(
        containerColor = MidnightNavy,
        floatingActionButton = {
            VoiceAssistantFab(
                navController = navController,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        },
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
                                .size(38.dp)
                                .moto3DFloatSpin(maxTiltY = 7f, maxTiltX = 4f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(OrangeLight, VibrantOrange)
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.TwoWheeler,
                                contentDescription = "MotoBuddy",
                                tint = MidnightNavy,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "MotoBuddy",
                                color = TextPrimary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "RIDER COCKPIT",
                                color = VibrantOrange,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.4.sp
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(CardBackground)
                            .border(1.dp, DividerBorderColor, CircleShape)
                            .clickable { navController.navigate(Screen.Notification.route) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.NotificationsNone,
                            contentDescription = "Notifications",
                            tint = TextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(9.dp)
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(VibrantOrange)
                        )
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
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Spacer(modifier = Modifier.height(14.dp))

            // Rider & Garage Telemetry Strip
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = CardBackground,
                border = BorderStroke(1.dp, DividerBorderColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { navController.navigate(Screen.MyProfile.route) }
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .moto3DFloatSpin(maxTiltY = 5f, maxTiltX = 3f)
                            .clip(CircleShape)
                            .background(DarkGraphite)
                            .border(1.5.dp, VibrantOrange, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.TwoWheeler,
                            contentDescription = "Active Motorcycle",
                            tint = VibrantOrange,
                            modifier = Modifier.size(23.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "RIDER · ${motorcycle.ownerName.uppercase()}",
                            color = TextSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = motorcycle.displayTitle(),
                            color = TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${bikeSpec.engineOilGrade.substringBefore(" JASO")} · ${bikeSpec.coldTyrePsiFront}/${bikeSpec.coldTyrePsiRear} PSI · $billSummary",
                            color = ElectricCyan,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = DarkGraphite,
                        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Speed,
                                contentDescription = null,
                                tint = ElectricCyan,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            val odoTarget = if (motorcycle.odometerKm > 0) {
                                if (riderPrefs.useKm) motorcycle.odometerKm.toFloat()
                                else (motorcycle.odometerKm * 0.621371f)
                            } else 0f
                            AnimatedMetricText(
                                targetValue = odoTarget,
                                decimals = 0,
                                suffix = " ${riderPrefs.distanceUnit()}",
                                zeroFallback = "Set Odo",
                                color = ElectricCyan,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Auto-Sliding Full-Bleed Real-Life Photography Hero Carousel
            val slides = listOf(
                CarouselSlide(
                    kicker = "MOTOBUDDY AI SUITE",
                    title = "Smart AI Rider Hub.",
                    subtitle = "Voice cockpit, engine audio, tyre vision & bill OCR",
                    imageRes = R.drawable.img_ai_features_hub,
                    icon = Icons.Default.SmartToy,
                    route = Screen.AiFeaturesHub.route
                ),
                CarouselSlide(
                    kicker = "SMART PLANNING",
                    title = "Plan Your Dream Ride",
                    subtitle = "Routes, weather & fuel cost estimation",
                    imageRes = R.drawable.img_fuel_refuel,
                    icon = Icons.Default.LocalGasStation,
                    route = Screen.FuelCostCalculator.route
                ),
                CarouselSlide(
                    kicker = "AI MECHANIC",
                    title = "Troubleshoot on the go",
                    subtitle = "Instant AI mechanical diagnostics & tips",
                    imageRes = R.drawable.img_ai_mechanic_engine,
                    icon = Icons.Default.SmartToy,
                    route = Screen.MechanicAssistant.route
                )
            )
            val pagerState = rememberPagerState(pageCount = { slides.size })

            LaunchedEffect(Unit) {
                while (true) {
                    delay(4200)
                    val nextPage = (pagerState.currentPage + 1) % slides.size
                    pagerState.animateScrollToPage(nextPage)
                }
            }

            Column {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxWidth()
                ) { page ->
                    val slide = slides[page]
                    val carouselInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .moto3DCarouselItem(pagerState = pagerState, page = page, maxRotationY = 18f, minScale = 0.90f)
                            .moto3DPressTilt(interactionSource = carouselInteraction, maxTiltDeg = 4.5f)
                            .clip(RoundedCornerShape(22.dp))
                            .border(1.dp, DividerBorderColor, RoundedCornerShape(22.dp))
                            .clickable(interactionSource = carouselInteraction, indication = LocalIndication.current) {
                                navController.navigate(slide.route)
                            }
                    ) {
                        Image(
                            painter = painterResource(id = slide.imageRes),
                            contentDescription = slide.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            MidnightNavy.copy(alpha = 0.2f),
                                            MidnightNavy.copy(alpha = 0.52f),
                                            MidnightNavy.copy(alpha = 0.94f)
                                        )
                                    )
                                )
                        )

                        Row(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(14.dp)
                                .clip(RoundedCornerShape(50))
                                .background(MidnightNavy.copy(alpha = 0.85f))
                                .border(1.dp, VibrantOrange.copy(alpha = 0.65f), RoundedCornerShape(50))
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = slide.icon,
                                contentDescription = null,
                                tint = VibrantOrange,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = slide.kicker,
                                color = TextPrimary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.1.sp
                            )
                        }

                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = slide.title,
                                    color = TextPrimary,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    lineHeight = 26.sp
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = slide.subtitle,
                                    color = TextSecondary,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(VibrantOrange),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = "Open",
                                    tint = MidnightNavy,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(slides.size) { iteration ->
                        val isSelected = pagerState.currentPage == iteration
                        val pillW by animateDpAsState(
                            targetValue = if (isSelected) 24.dp else 6.dp,
                            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                            label = "hero_pill"
                        )
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .height(6.dp)
                                .width(pillW)
                                .clip(RoundedCornerShape(50))
                                .background(if (isSelected) VibrantOrange else DividerBorderColor)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Ride Telemetry Track Button
            MotoSecondaryButton(
                text = "Start Ride Track (Lean · Elev · GPX)",
                icon = Icons.Default.Speed,
                accentColor = ElectricCyan,
                onClick = {
                    navController.currentBackStackEntry?.savedStateHandle?.set("free_track_mode", true)
                    navController.navigate(Screen.LiveNavigation.route)
                }
            )

            Spacer(modifier = Modifier.height(16.dp))

            MotoSectionHeader(title = "Quick Access Dashboard")
            Spacer(modifier = Modifier.height(10.dp))

            // Quick Access Grid
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickAccessItem(
                    icon = Icons.Default.SmartToy,
                    label = "AI Mechanic",
                    desc = "Troubleshoot",
                    accentColor = ElectricCyan,
                    modifier = Modifier.weight(1f)
                ) { navController.navigate(Screen.MechanicAssistant.route) }

                QuickAccessItem(
                    icon = Icons.Default.Build,
                    label = "Garage",
                    desc = "Service log",
                    accentColor = VibrantOrange,
                    modifier = Modifier.weight(1f)
                ) { navController.navigate(Screen.MyBike.route) }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickAccessItem(
                    icon = Icons.Default.WbSunny,
                    label = "Weather",
                    desc = "Road status",
                    accentColor = ElectricCyan,
                    modifier = Modifier.weight(1f)
                ) { navController.navigate(Screen.WeatherRoadConditions.route) }

                QuickAccessItem(
                    icon = Icons.Default.LocationOn,
                    label = "Petrol Pumps",
                    desc = "Fuel search",
                    accentColor = VibrantOrange,
                    modifier = Modifier.weight(1f)
                ) { navController.navigate(Screen.NearbyPetrolPumps.route) }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickAccessItem(
                    icon = Icons.Default.Security,
                    label = "Safety SOS",
                    desc = "Emergency",
                    accentColor = ErrorRed,
                    modifier = Modifier.weight(1f)
                ) { navController.navigate(Screen.Safety.route) }
                QuickAccessItem(
                    icon = Icons.Default.AutoAwesome,
                    label = "AI Suite",
                    desc = "Voice & Scanners",
                    accentColor = VibrantOrange,
                    modifier = Modifier.weight(1f)
                ) { navController.navigate(Screen.AiFeaturesHub.route) }
            }

            Spacer(modifier = Modifier.height(22.dp))

    val recentTripVal = recentTrip
            // Recent Planned Trip Summary
            if (recentTripVal != null) {
                MotoSectionHeader(
                    title = "Pick up where you left off",
                    actionText = "View trips",
                    onActionClick = { navController.navigate(Screen.TripHistory.route) }
                )
                Spacer(modifier = Modifier.height(14.dp))

                MotoCard(borderColor = VibrantOrange.copy(alpha = 0.4f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "SAVED ROUTE · ${recentTripVal.date.uppercase()}",
                            color = VibrantOrange,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        Icon(
                            imageVector = Icons.Outlined.BookmarkBorder,
                            contentDescription = null,
                            tint = TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "${recentTripVal.startLocation} → ${recentTripVal.destination}",
                        color = TextPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MotoStatTile(
                            label = "Distance",
                            value = riderPrefs.formatDistance(recentTripVal.distanceKm, 0),
                            modifier = Modifier.weight(1f)
                        )
                        MotoStatTile(
                            label = "Fuel Est.",
                            value = "₹${recentTripVal.fuelCostEst.toInt()}",
                            valueColor = VibrantOrange,
                            modifier = Modifier.weight(1f)
                        )
                        MotoStatTile(
                            label = "Duration",
                            value = "${recentTripVal.estDurationHours} hrs",
                            valueColor = ElectricCyan,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    MotoSecondaryButton(
                        text = "Open Trip Planner",
                        icon = Icons.Outlined.BookmarkBorder,
                        onClick = { navController.navigate(Screen.TripPlanning.route) }
                    )
                }
                Spacer(modifier = Modifier.height(20.dp))
            }

            // Trip Planner & Fuel Cost moved to bottom
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MotoPrimaryButton(
                    text = "Plan a Ride",
                    icon = Icons.AutoMirrored.Filled.AltRoute,
                    onClick = { navController.navigate(Screen.TripPlanning.route) },
                    modifier = Modifier.weight(1f)
                )
                MotoSecondaryButton(
                    text = "Fuel Cost",
                    icon = Icons.Default.LocalGasStation,
                    onClick = { navController.navigate(Screen.FuelCostCalculator.route) },
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(28.dp))
        }
    }
}

@Composable
fun QuickAccessItem(
    icon: ImageVector,
    label: String,
    desc: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressProgress by animateFloatAsState(
        targetValue = if (isPressed) 1f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "qa_push"
    )
    val shape = RoundedCornerShape(18.dp)
    val baseLip = lerp(accentColor, Color.Black, 0.72f)

    Box(
        modifier = modifier
            .moto3DEntrance(initialRotationX = 12f)
            .moto3DPressTilt(interactionSource = interactionSource, maxTiltDeg = 5.5f, scaleDown = 0.965f)
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(top = 4.dp)
                .clip(shape)
                .background(baseLip)
        )
        Surface(
            shape = shape,
            color = CardBackground,
            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.42f)),
            shadowElevation = 4.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 4.dp)
                .offset { IntOffset(0, (3.5.dp.toPx() * pressProgress).roundToInt()) }
                .clip(shape)
                .clickable(interactionSource = interactionSource, indication = LocalIndication.current) { onClick() }
        ) {
            Row(
                modifier = Modifier
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                accentColor.copy(alpha = 0.14f),
                                Color.Transparent
                            )
                        )
                    )
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(DarkGraphite)
                        .border(1.dp, accentColor.copy(alpha = 0.55f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = label,
                        color = TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = desc,
                        color = TextSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun DashboardScreenPreview() {
    MotoBuddyTheme {
        DashboardScreen(navController = rememberNavController())
    }
}
