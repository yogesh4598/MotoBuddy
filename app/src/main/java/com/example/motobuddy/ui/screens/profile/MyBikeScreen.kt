package com.example.motobuddy.ui.screens.profile

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsBike
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.example.motobuddy.ui.components.moto3DEntrance
import com.example.motobuddy.ui.components.moto3DFloatSpin
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.navigation.NavController
import com.example.motobuddy.R
import com.example.motobuddy.data.mechanic.BikeDetectionResult
import com.example.motobuddy.data.mechanic.BikePhotoRecognizer
import com.example.motobuddy.data.mechanic.BikeSpecsCatalog
import com.example.motobuddy.data.mechanic.ParsedServiceBill
import com.example.motobuddy.data.mechanic.ServiceBillOcrParser
import com.example.motobuddy.data.mechanic.SmartGarageIntelligence
import com.example.motobuddy.data.mechanic.WearInspectionEngine
import com.example.motobuddy.data.mechanic.WearInspectionResult
import com.example.motobuddy.data.mechanic.WearTarget
import com.example.motobuddy.data.model.MaintenanceRecord
import com.example.motobuddy.data.repository.MotoRepository
import com.example.motobuddy.navigation.Screen
import com.example.motobuddy.ui.components.BikeSpecsModalDialog
import com.example.motobuddy.ui.components.BikeSpecsSummaryContent
import com.example.motobuddy.ui.components.MotoCard
import com.example.motobuddy.ui.components.MotoSectionHeader
import com.example.motobuddy.ui.components.MotoSlideDeck
import com.example.motobuddy.ui.components.MotoSlideItem
import com.example.motobuddy.ui.components.MotoStatTile
import com.example.motobuddy.ui.components.MotoTextField
import com.example.motobuddy.ui.components.MotoTopBar
import com.example.motobuddy.ui.components.VerifyScannedBillDialog
import com.example.motobuddy.ui.components.VisualInspectionResultDialog
import com.example.motobuddy.ui.components.VisualScanningDialog
import com.example.motobuddy.ui.components.VisualTargetPickerDialog
import com.example.motobuddy.ui.theme.*
import kotlinx.coroutines.launch

@Composable
fun MyBikeScreen(navController: NavController) {
    val context = LocalContext.current
    val repository = remember { MotoRepository(context) }
    val prefs = remember { context.getSharedPreferences("MotoBuddyPrefs", Context.MODE_PRIVATE) }
    val coroutineScope = rememberCoroutineScope()

    var motorcycle by remember { mutableStateOf(repository.getMotorcycle()) }
    var maintenanceLogs by remember { mutableStateOf(repository.getMaintenanceRecords()) }
    var bikePhotoUri by remember {
        val saved = prefs.getString("bike_photo_uri", null)
        mutableStateOf(saved?.let { Uri.parse(it) })
    }

    var showFabMenuDialog by remember { mutableStateOf(false) }
    var showEditBikeDialog by remember { mutableStateOf(false) }
    var showAddLogDialog by remember { mutableStateOf(false) }

    var isDetectingBike by remember { mutableStateOf(false) }
    var detectedBikeResult by remember { mutableStateOf<BikeDetectionResult?>(null) }
    var prefillMake by remember { mutableStateOf<String?>(null) }
    var prefillModel by remember { mutableStateOf<String?>(null) }

    var showWearTargetDialog by remember { mutableStateOf(false) }
    var pendingWearTarget by remember { mutableStateOf(WearTarget.TYRE) }
    var isScanningWear by remember { mutableStateOf(false) }
    var wearResult by remember { mutableStateOf<WearInspectionResult?>(null) }

    var isScanningBill by remember { mutableStateOf(false) }
    var scannedBill by remember { mutableStateOf<ParsedServiceBill?>(null) }
    var showSpecsDialog by remember { mutableStateOf(false) }

    val bikeSpec = remember(motorcycle) {
        BikeSpecsCatalog.findSpec(motorcycle.make, motorcycle.model)
    }
    val forecasts = remember(motorcycle, maintenanceLogs) {
        SmartGarageIntelligence.forecastComponentHealth(motorcycle, maintenanceLogs)
    }
    val hasBillForecasts = remember(forecasts) { forecasts.any { it.hasBillBasis } }
    val hasWearWarning = remember(forecasts) { forecasts.any { it.isWarning && it.hasBillBasis } }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                motorcycle = repository.getMotorcycle()
                maintenanceLogs = repository.getMaintenanceRecords()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val bikePhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                isDetectingBike = true
                val result = BikePhotoRecognizer.detectBikeFromUri(context, uri)
                isDetectingBike = false
                detectedBikeResult = result
            }
        }
    }

    val wearPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                isScanningWear = true
                val res = WearInspectionEngine.inspectPhoto(
                    context = context,
                    uri = uri,
                    target = pendingWearTarget,
                    motoModel = motorcycle.displayTitle()
                )
                isScanningWear = false
                wearResult = res
            }
        }
    }

    val billPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                isScanningBill = true
                val parsed = ServiceBillOcrParser.extractBillFromUri(
                    context = context,
                    uri = uri,
                    currentOdometer = motorcycle.odometerKm
                )
                isScanningBill = false
                scannedBill = parsed
            }
        }
    }

    Scaffold(
        containerColor = MidnightNavy,
        topBar = {
            MotoTopBar(
                title = "Garage & Maintenance",
                subtitle = motorcycle.displayTitle(),
                onBackClick = { navController.popBackStack() }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showFabMenuDialog = true },
                containerColor = VibrantOrange,
                contentColor = MidnightNavy,
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(imageVector = Icons.Default.Add, contentDescription = "Add")
            }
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

                // Real-Life Garage Motorcycle Showcase Card
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = CardBackground,
                    border = BorderStroke(1.dp, DividerBorderColor),
                    shadowElevation = 6.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(185.dp)
                        ) {
                            val customBikeBitmap = rememberBitmapFromUri(uri = bikePhotoUri)
                            if (customBikeBitmap != null) {
                                Image(
                                    bitmap = customBikeBitmap,
                                    contentDescription = motorcycle.displayTitle(),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Image(
                                    painter = painterResource(id = R.drawable.img_garage_motorcycle),
                                    contentDescription = motorcycle.displayTitle(),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                MidnightNavy.copy(alpha = 0.2f),
                                                MidnightNavy.copy(alpha = 0.92f)
                                            )
                                        )
                                    )
                            )

                            Row(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(14.dp)
                                    .moto3DFloatSpin(maxTiltY = 7f, maxTiltX = 4f)
                                    .clip(RoundedCornerShape(50))
                                    .background(MidnightNavy.copy(alpha = 0.88f))
                                    .border(1.2.dp, VibrantOrange.copy(alpha = 0.75f), RoundedCornerShape(50))
                                    .padding(horizontal = 11.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.AutoMirrored.Filled.DirectionsBike, contentDescription = null, tint = VibrantOrange, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("3D GARAGE SHOWCASE", color = TextPrimary, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
                            }

                            IconButton(
                                onClick = {
                                    prefillMake = null
                                    prefillModel = null
                                    showEditBikeDialog = true
                                },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(10.dp)
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(MidnightNavy.copy(alpha = 0.85f))
                                    .border(1.dp, DividerBorderColor, CircleShape)
                            ) {
                                Icon(imageVector = Icons.Default.Edit, contentDescription = "Edit", tint = ElectricCyan, modifier = Modifier.size(18.dp))
                            }

                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(16.dp)
                            ) {
                                Text(text = motorcycle.displayTitle(), color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                                val subMeta = if (motorcycle.make.isNotBlank() || motorcycle.model.isNotBlank()) {
                                    "Model Year: ${motorcycle.year} · Owner: ${motorcycle.ownerName}"
                                } else {
                                    "Tap Edit or '+' -> Add Bike Photo (AI Detect)"
                                }
                                Text(text = subMeta, color = TextSecondary, fontSize = 12.sp)
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MotoStatTile(
                                label = "Odometer",
                                value = if (motorcycle.odometerKm > 0) "${motorcycle.odometerKm} km" else "Set Odo",
                                icon = Icons.Default.Speed,
                                accentColor = ElectricCyan,
                                valueColor = ElectricCyan,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        prefillMake = null
                                        prefillModel = null
                                        showEditBikeDialog = true
                                    }
                            )
                            val serviceStatusLabel = when {
                                !hasBillForecasts -> "NO BILLS"
                                hasWearWarning -> "ATTENTION"
                                else -> "UP TO DATE"
                            }
                            val serviceStatusColor = when {
                                !hasBillForecasts -> TextSecondary
                                hasWearWarning -> WarningYellow
                                else -> SuccessGreen
                            }
                            MotoStatTile(
                                label = "Service Status",
                                value = serviceStatusLabel,
                                accentColor = serviceStatusColor,
                                valueColor = serviceStatusColor,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        billPhotoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    }
                            )
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { navController.navigate(Screen.MaintenanceSchedule.route) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.55f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ElectricCyan)
                    ) {
                        Icon(Icons.Default.EventNote, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Schedule", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                    OutlinedButton(
                        onClick = { navController.navigate(Screen.BikeDiagnostics.route) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, com.example.motobuddy.ui.theme.VibrantOrange.copy(alpha = 0.55f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = com.example.motobuddy.ui.theme.VibrantOrange)
                    ) {
                        Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Acoustic AI", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                }
            }

            item {
                val (econKmPerL, econTankL) = remember(motorcycle) { BikeSpecsCatalog.findEconomy(motorcycle.make, motorcycle.model) }
                MotoSectionHeader(
                    title = "Interactive Bike Spec Slides",
                    actionText = "All Specs",
                    onActionClick = { showSpecsDialog = true }
                )
                Spacer(modifier = Modifier.height(8.dp))
                MotoSlideDeck(
                    slides = listOf(
                        MotoSlideItem(
                            badge = "Engine & Lubrication",
                            title = bikeSpec.engineOilGrade,
                            subtitle = "Capacity ${bikeSpec.engineOilCapacity} · Replace every ${bikeSpec.oilIntervalKm} km.",
                            metricValue = "${bikeSpec.oilIntervalKm} km",
                            icon = Icons.Default.Build,
                            accentColor = VibrantOrange,
                            actionLabel = "Specs",
                            onClick = { showSpecsDialog = true }
                        ),
                        MotoSlideItem(
                            badge = "Tyres & Drivetrain",
                            title = "${bikeSpec.coldTyrePsiFront}F / ${bikeSpec.coldTyrePsiRear}R PSI Cold",
                            subtitle = "Chain slack: ${bikeSpec.chainSlackMm} · Lube every ${bikeSpec.chainIntervalKm} km.",
                            metricValue = "${econKmPerL.toInt()} km/L",
                            icon = Icons.Default.Build,
                            accentColor = ElectricCyan,
                            actionLabel = "Specs",
                            onClick = { showSpecsDialog = true }
                        ),
                        MotoSlideItem(
                            badge = "Torque Wrench Sheet",
                            title = bikeSpec.torqueSpecs.firstOrNull()?.let { "${it.component}: ${it.torqueNm}" } ?: "Factory Fasteners",
                            subtitle = bikeSpec.torqueSpecs.drop(1).joinToString(" · ") { "${it.component} ${it.torqueNm}" },
                            metricValue = "${bikeSpec.torqueSpecs.size} Bolts",
                            icon = Icons.Default.Build,
                            accentColor = WarningYellow,
                            actionLabel = "Full Sheet",
                            onClick = { showSpecsDialog = true }
                        ),
                        MotoSlideItem(
                            badge = "Ignition, Brakes & Battery",
                            title = bikeSpec.sparkPlugSpec,
                            subtitle = "${bikeSpec.brakeFluidType} · ${bikeSpec.coolantSpec} · ${bikeSpec.batterySpec}",
                            metricValue = "${econTankL}L Tank",
                            icon = Icons.Default.Build,
                            accentColor = SuccessGreen,
                            actionLabel = "Specs",
                            onClick = { showSpecsDialog = true }
                        )
                    )
                )
            }

            item {
                MotoSectionHeader(
                    title = "Factory Specs & Torque Lookup",
                    actionText = "Full Table",
                    onActionClick = { showSpecsDialog = true }
                )
                Spacer(modifier = Modifier.height(8.dp))
                MotoCard(
                    borderColor = ElectricCyan.copy(alpha = 0.4f),
                    onClick = { showSpecsDialog = true }
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MotoStatTile(
                                label = "Engine Oil",
                                value = bikeSpec.engineOilGrade.substringBefore(" JASO"),
                                accentColor = VibrantOrange,
                                valueColor = VibrantOrange,
                                modifier = Modifier.weight(1f)
                            )
                            MotoStatTile(
                                label = "Chain Slack",
                                value = bikeSpec.chainSlackMm.substringBefore(" ("),
                                accentColor = ElectricCyan,
                                valueColor = ElectricCyan,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MotoStatTile(
                                label = "Cold PSI (F/R)",
                                value = "${bikeSpec.coldTyrePsiFront} / ${bikeSpec.coldTyrePsiRear} PSI",
                                accentColor = SuccessGreen,
                                valueColor = SuccessGreen,
                                modifier = Modifier.weight(1f)
                            )
                            MotoStatTile(
                                label = "Rear Axle Torque",
                                value = bikeSpec.torqueSpecs.firstOrNull()?.torqueNm ?: "Check Manual",
                                accentColor = WarningYellow,
                                valueColor = WarningYellow,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Text(
                            text = "Spark Plug: ${bikeSpec.sparkPlugSpec} · Brake: ${bikeSpec.brakeFluidType}",
                            color = TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(4.dp))
                MotoSectionHeader(
                    title = "AI Predictive Component Lifespan",
                    actionText = "Scan Parts",
                    onActionClick = { showWearTargetDialog = true }
                )
                Spacer(modifier = Modifier.height(8.dp))
                MotoCard {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (!hasBillForecasts) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = DarkGraphite,
                                border = BorderStroke(1.dp, VibrantOrange.copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        billPhotoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.ReceiptLong, contentDescription = null, tint = WarningYellow, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "No Service Bills Uploaded Yet",
                                            color = TextPrimary,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Tap to scan a previous or upcoming service bill — lifespans calculate from real bills only.",
                                            color = TextSecondary,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Calculated from uploaded service bills",
                                    color = TextSecondary,
                                    fontSize = 11.sp
                                )
                                Text(
                                    text = "+ Upload Bill",
                                    color = VibrantOrange,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            billPhotoPicker.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        }
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        forecasts.forEach { item ->
                            val hp = item.healthPercent
                            if (!item.hasBillBasis || hp == null) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            billPhotoPicker.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(item.componentName, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                        Text(item.statusLabel, color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                    LinearProgressIndicator(
                                        progress = { 0f },
                                        color = DividerBorderColor,
                                        trackColor = DarkGraphite,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(50))
                                    )
                                    Text(
                                        text = item.basisDescription.ifBlank { "Upload previous or upcoming service bill to calculate" },
                                        color = VibrantOrange,
                                        fontSize = 10.sp
                                    )
                                    if (item.specHint.isNotBlank()) {
                                        Text(item.specHint, color = TextSecondary, fontSize = 10.sp)
                                    }
                                }
                            } else {
                                val barColor = when {
                                    hp <= 15 -> ErrorRed
                                    hp <= 35 -> WarningYellow
                                    hp <= 65 -> ElectricCyan
                                    else -> SuccessGreen
                                }
                                val remText = item.remainingKm?.let { "$it km" } ?: ""
                                val daysText = item.estimatedDaysLeft?.let { " (~${it}d)" } ?: ""
                                val targetFraction = (hp / 100f).coerceIn(0.03f, 1f)
                                val animatedFraction by animateFloatAsState(
                                    targetValue = targetFraction,
                                    animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing),
                                    label = "bar_${item.componentName}"
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(item.componentName, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                        Text(
                                            text = "$hp% · $remText$daysText".trim(),
                                            color = barColor,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { animatedFraction },
                                        color = barColor,
                                        trackColor = DarkGraphite,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(8.dp)
                                            .clip(RoundedCornerShape(50))
                                    )
                                    if (item.basisDescription.isNotBlank()) {
                                        Text(item.basisDescription, color = ElectricCyan, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                                    }
                                    if (item.specHint.isNotBlank()) {
                                        Text(item.specHint, color = TextSecondary, fontSize = 10.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(4.dp))
                MotoSectionHeader(
                    title = "Service & Repair Logs",
                    actionText = if (maintenanceLogs.isEmpty()) "Upload Bill" else "${maintenanceLogs.size} Records",
                    onActionClick = {
                        if (maintenanceLogs.isEmpty()) {
                            billPhotoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        } else {
                            showAddLogDialog = true
                        }
                    }
                )
            }

            if (maintenanceLogs.isEmpty()) {
                item {
                    MotoCard(borderColor = DividerBorderColor) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "No real service records logged yet",
                                color = TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Upload a photo of your past workshop invoice OR your upcoming scheduled service slip. Component wear will be tracked automatically.",
                                color = TextSecondary,
                                fontSize = 12.sp
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        billPhotoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, WarningYellow.copy(alpha = 0.7f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = WarningYellow)
                                ) {
                                    Text("Upload Bill", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = { showAddLogDialog = true },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.6f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ElectricCyan)
                                ) {
                                    Text("Add Manually", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            itemsIndexed(maintenanceLogs) { idx, log ->
                var expanded by remember(log.id) { mutableStateOf(false) }
                MotoCard(
                    onClick = { expanded = !expanded },
                    borderColor = if (expanded) ElectricCyan.copy(alpha = 0.6f) else DividerBorderColor,
                    modifier = Modifier.moto3DEntrance(delayMillis = (idx.coerceAtMost(6) * 55), initialRotationX = 10f)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(DarkGraphite)
                                        .border(
                                            1.dp,
                                            if (log.isCompleted) VibrantOrange.copy(alpha = 0.45f) else WarningYellow.copy(alpha = 0.65f),
                                            RoundedCornerShape(12.dp)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Build,
                                        contentDescription = "Log",
                                        tint = if (log.isCompleted) VibrantOrange else WarningYellow,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = if (log.isCompleted) "COMPLETED BILL" else "UPCOMING DUE",
                                        color = if (log.isCompleted) SuccessGreen else WarningYellow,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.8.sp
                                    )
                                    Text(text = log.title, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(text = "${log.category} · ${log.date} · ${log.odometerKm} km", color = TextSecondary, fontSize = 12.sp)
                                    if (log.notes.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(text = log.notes, color = ElectricCyan, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                    }
                                }
                            }
                            IconButton(onClick = {
                                repository.deleteMaintenanceRecord(log.id)
                                maintenanceLogs = repository.getMaintenanceRecords()
                            }) {
                                Icon(imageVector = Icons.Default.Delete, contentDescription = "Delete", tint = MutedText)
                            }
                        }
                        if (expanded) {
                            HorizontalDivider(color = DividerBorderColor)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Service Odo: ${log.odometerKm} km",
                                    color = TextSecondary,
                                    fontSize = 11.sp
                                )
                                Text(
                                    text = "Ask AI Mechanic ->",
                                    color = ElectricCyan,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { navController.navigate(Screen.MechanicAssistant.route) }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(72.dp)) }
        }
    }

    // "+" FAB Action Menu Dialog: Add Bike Photo (AI Auto-Detect) OR Record Service / Repair
    if (showFabMenuDialog) {
        AlertDialog(
            onDismissRequest = { showFabMenuDialog = false },
            containerColor = CardBackground,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Garage Actions", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = DarkGraphite,
                        border = BorderStroke(1.dp, VibrantOrange.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                showFabMenuDialog = false
                                bikePhotoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(VibrantOrange.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.CameraAlt, contentDescription = "Add Bike Photo", tint = VibrantOrange)
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text("Add Bike Photo (AI Detect)", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text("Auto-detect bike make & model from photo", color = TextSecondary, fontSize = 11.sp)
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = DarkGraphite,
                        border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                showFabMenuDialog = false
                                showWearTargetDialog = true
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(SuccessGreen.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Search, contentDescription = "Scan Tyre or Chain", tint = SuccessGreen)
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text("Visual Part Inspection (ONNX)", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text("Tyre, Chain, Spark Plug, Brakes, Fork Seal & Dash", color = TextSecondary, fontSize = 11.sp)
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = DarkGraphite,
                        border = BorderStroke(1.dp, WarningYellow.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                showFabMenuDialog = false
                                billPhotoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(WarningYellow.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.ReceiptLong, contentDescription = "Scan Bill", tint = WarningYellow)
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text("Scan Service Bill (AI OCR)", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text("Auto-extract parts, odometer & cost into log", color = TextSecondary, fontSize = 11.sp)
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = DarkGraphite,
                        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                showFabMenuDialog = false
                                showAddLogDialog = true
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(ElectricCyan.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Build, contentDescription = "Record Service", tint = ElectricCyan)
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text("Record Service / Repair", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text("Log oil change, chain lube, or repair", color = TextSecondary, fontSize = 11.sp)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showFabMenuDialog = false }) {
                    Text("Close", color = TextSecondary)
                }
            }
        )
    }

    // Analyzing Bike Photo Loading Dialog
    if (isDetectingBike) {
        AlertDialog(
            onDismissRequest = {},
            containerColor = CardBackground,
            shape = RoundedCornerShape(20.dp),
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.SmartToy, contentDescription = null, tint = ElectricCyan)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("AI Detecting Bike...", color = TextPrimary, fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 8.dp)) {
                    CircularProgressIndicator(color = VibrantOrange, modifier = Modifier.size(28.dp))
                    Spacer(modifier = Modifier.width(16.dp))
                    Text("Analyzing motorcycle photo for make & model...", color = TextSecondary, fontSize = 13.sp)
                }
            },
            confirmButton = {}
        )
    }

    // AI Bike Detection Yes/No Confirmation Dialog
    detectedBikeResult?.let { detection ->
        var selectedMake by remember(detection) { mutableStateOf(detection.make) }
        var selectedModel by remember(detection) { mutableStateOf(detection.model) }
        var selectedConfidence by remember(detection) { mutableStateOf(detection.confidence) }

        val hasExistingLogs = remember(maintenanceLogs) {
            maintenanceLogs.isNotEmpty() || repository.getFuelEntries().isNotEmpty()
        }
        val bikeChanged = remember(selectedMake, selectedModel, motorcycle) {
            !motorcycle.make.equals(selectedMake, ignoreCase = true) ||
                !motorcycle.model.equals(selectedModel, ignoreCase = true)
        }
        var odoInput by remember(detection) {
            mutableStateOf(if (motorcycle.odometerKm > 0) motorcycle.odometerKm.toString() else "")
        }
        var resetOldLogs by remember(selectedMake, selectedModel, hasExistingLogs) {
            mutableStateOf(bikeChanged && hasExistingLogs)
        }

        fun confirmDetectedBike(chosenMake: String, chosenModel: String) {
            val parsedOdo = odoInput.toIntOrNull()
            val finalOdo = when {
                parsedOdo != null && parsedOdo >= 0 -> parsedOdo
                bikeChanged -> 0
                else -> motorcycle.odometerKm
            }
            if (resetOldLogs) {
                repository.resetGarageLogsForNewBike()
                maintenanceLogs = emptyList()
            }
            val updated = motorcycle.copy(
                make = chosenMake,
                model = chosenModel,
                odometerKm = finalOdo
            )
            repository.saveMotorcycle(updated)
            motorcycle = updated
            bikePhotoUri = detection.localPhotoUri
            prefs.edit().putString("bike_photo_uri", detection.localPhotoUri.toString()).apply()
            detectedBikeResult = null
            showSpecsDialog = true
        }

        AlertDialog(
            onDismissRequest = { detectedBikeResult = null },
            containerColor = CardBackground,
            shape = RoundedCornerShape(20.dp),
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.SmartToy, contentDescription = null, tint = ElectricCyan)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Confirm Detected Bike", color = TextPrimary, fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val previewBitmap = rememberBitmapFromUri(uri = detection.localPhotoUri)
                    if (previewBitmap != null) {
                        Image(
                            bitmap = previewBitmap,
                            contentDescription = "Detected Bike Photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(145.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(1.dp, DividerBorderColor, RoundedCornerShape(14.dp))
                        )
                    }

                    val isUnidentified = detection.make == "Unidentified" ||
                        detection.confidence <= 0f ||
                        detection.source == "insufficient_evidence"
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = DarkGraphite,
                        border = BorderStroke(
                            1.dp,
                            (if (isUnidentified) WarningYellow else VibrantOrange).copy(alpha = 0.55f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = if (isUnidentified) {
                                    "LOW VISUAL CONFIDENCE — NOT ASSIGNED"
                                } else {
                                    "AI DETECTED (${(selectedConfidence * 100).toInt()}% MATCH)"
                                },
                                color = if (isUnidentified) WarningYellow else VibrantOrange,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (isUnidentified) "Unconfirmed Motorcycle" else "$selectedMake $selectedModel",
                                color = TextPrimary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            if (detection.matchReason.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = detection.matchReason,
                                    color = ElectricCyan,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }

                    if (!isUnidentified) {
                        val previewSpec = remember(selectedMake, selectedModel) {
                            BikeSpecsCatalog.findSpec(selectedMake, selectedModel)
                        }
                        Text(
                            text = "FULL FACTORY SPECS (${previewSpec.make} ${previewSpec.model})",
                            color = ElectricCyan,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        BikeSpecsSummaryContent(spec = previewSpec)
                    }

                    if (detection.alternatives.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "OR PICK CLOSE MATCH TO PREVIEW SPECS:",
                                color = TextSecondary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            )
                            if (!isUnidentified) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = DarkGraphite,
                                    border = BorderStroke(
                                        1.dp,
                                        if (selectedMake == detection.make && selectedModel == detection.model) VibrantOrange else DividerBorderColor
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            selectedMake = detection.make
                                            selectedModel = detection.model
                                            selectedConfidence = detection.confidence
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("${detection.make} ${detection.model}", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                        Text("${(detection.confidence * 100).toInt()}%", color = VibrantOrange, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            detection.alternatives.forEach { alt ->
                                val isAltSelected = selectedMake == alt.make && selectedModel == alt.model
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = DarkGraphite,
                                    border = BorderStroke(1.dp, if (isAltSelected) VibrantOrange else DividerBorderColor),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            selectedMake = alt.make
                                            selectedModel = alt.model
                                            selectedConfidence = alt.confidence
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("${alt.make} ${alt.model}", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                        Text("${(alt.confidence * 100).toInt()}%", color = ElectricCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    MotoTextField(
                        value = odoInput,
                        onValueChange = { odoInput = it.filter { ch -> ch.isDigit() } },
                        label = "Current Bike Odometer (km)",
                        placeholder = "Enter real odometer (e.g. 4200)",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )

                    if (hasExistingLogs) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { resetOldLogs = !resetOldLogs }
                        ) {
                            Checkbox(
                                checked = resetOldLogs,
                                onCheckedChange = { resetOldLogs = it },
                                colors = CheckboxDefaults.colors(checkedColor = VibrantOrange, uncheckedColor = TextSecondary)
                            )
                            Text(
                                text = "Reset previous bike's service & fuel logs for this bike",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }

                    Text(
                        text = "Confirm specs, fuel average & diagnostics for this bike, or tap Edit:",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                }
            },
            confirmButton = {
                val isUnidentified = detection.make == "Unidentified" ||
                    detection.confidence <= 0f ||
                    detection.source == "insufficient_evidence"
                if (!isUnidentified) {
                    Button(
                        onClick = { confirmDetectedBike(selectedMake, selectedModel) },
                        colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Check, contentDescription = "Yes", tint = MidnightNavy, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Yes, Confirm", color = MidnightNavy, fontWeight = FontWeight.Bold)
                    }
                }
            },
            dismissButton = {
                val isUnidentified = detection.make == "Unidentified" ||
                    detection.confidence <= 0f ||
                    detection.source == "insufficient_evidence"
                OutlinedButton(
                    onClick = {
                        bikePhotoUri = detection.localPhotoUri
                        prefs.edit().putString("bike_photo_uri", detection.localPhotoUri.toString()).apply()
                        prefillMake = if (isUnidentified) motorcycle.make else detection.make
                        prefillModel = if (isUnidentified) motorcycle.model else detection.model
                        detectedBikeResult = null
                        showEditBikeDialog = true
                    },
                    border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Edit", tint = ErrorRed, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (isUnidentified) "Pick Manually" else "No, Edit", color = ErrorRed, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (showEditBikeDialog) {
        var makeInput by remember(prefillMake, motorcycle.make) { mutableStateOf(prefillMake ?: motorcycle.make) }
        var modelInput by remember(prefillModel, motorcycle.model) { mutableStateOf(prefillModel ?: motorcycle.model) }
        var odoInput by remember(motorcycle.odometerKm) {
            mutableStateOf(if (motorcycle.odometerKm > 0) motorcycle.odometerKm.toString() else "")
        }

        AlertDialog(
            onDismissRequest = { showEditBikeDialog = false },
            containerColor = CardBackground,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Update Motorcycle Details", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    MotoTextField(value = makeInput, onValueChange = { makeInput = it }, label = "Make", placeholder = "e.g. Royal Enfield")
                    MotoTextField(value = modelInput, onValueChange = { modelInput = it }, label = "Model", placeholder = "e.g. Continental GT 650")
                    MotoTextField(
                        value = odoInput,
                        onValueChange = { odoInput = it.filter { ch -> ch.isDigit() } },
                        label = "Odometer (km)",
                        placeholder = "e.g. 4200",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val newOdo = odoInput.toIntOrNull() ?: 0
                        val updated = motorcycle.copy(
                            make = makeInput.trim(),
                            model = modelInput.trim(),
                            odometerKm = newOdo
                        )
                        repository.saveMotorcycle(updated)
                        motorcycle = updated
                        prefillMake = null
                        prefillModel = null
                        showEditBikeDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = VibrantOrange),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Save", color = MidnightNavy, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditBikeDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }

    if (showAddLogDialog) {
        var logTitle by remember { mutableStateOf("") }
        var logCategory by remember { mutableStateOf("Engine Oil") }
        var logNotes by remember { mutableStateOf("") }
        var isCompleted by remember { mutableStateOf(true) }
        var logOdo by remember(motorcycle.odometerKm) {
            mutableStateOf(if (motorcycle.odometerKm > 0) motorcycle.odometerKm.toString() else "")
        }

        AlertDialog(
            onDismissRequest = { showAddLogDialog = false },
            containerColor = CardBackground,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Record Service / Bill", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = isCompleted,
                            onClick = { isCompleted = true },
                            label = { Text("Previous Bill", fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SuccessGreen.copy(alpha = 0.2f),
                                selectedLabelColor = SuccessGreen
                            )
                        )
                        FilterChip(
                            selected = !isCompleted,
                            onClick = { isCompleted = false },
                            label = { Text("Upcoming Due", fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = WarningYellow.copy(alpha = 0.2f),
                                selectedLabelColor = WarningYellow
                            )
                        )
                    }
                    MotoTextField(
                        value = logTitle,
                        onValueChange = { logTitle = it },
                        label = "Service Description",
                        placeholder = "e.g. Changed Engine Oil & Filter"
                    )
                    MotoTextField(
                        value = logCategory,
                        onValueChange = { logCategory = it },
                        label = "Category (Oil / Chain / Brakes / Tyres)"
                    )
                    MotoTextField(
                        value = logOdo,
                        onValueChange = { logOdo = it.filter { ch -> ch.isDigit() } },
                        label = if (isCompleted) "Bill Odometer (km)" else "Next Due Odometer (km)",
                        placeholder = if (isCompleted) "Odo when serviced" else "Odo when next service is due",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    MotoTextField(value = logNotes, onValueChange = { logNotes = it }, label = "Notes / Parts / Cost")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (logTitle.isNotBlank()) {
                            val odoVal = logOdo.toIntOrNull() ?: motorcycle.odometerKm
                            val newRecord = MaintenanceRecord(
                                title = logTitle.trim(),
                                category = logCategory.ifBlank { "General Service" },
                                date = if (isCompleted) "Today" else "Scheduled",
                                odometerKm = odoVal,
                                notes = logNotes.trim(),
                                isCompleted = isCompleted
                            )
                            repository.addMaintenanceRecord(newRecord)
                            if (isCompleted && odoVal > motorcycle.odometerKm) {
                                val updatedBike = motorcycle.copy(odometerKm = odoVal)
                                repository.saveMotorcycle(updatedBike)
                                motorcycle = updatedBike
                            }
                            maintenanceLogs = repository.getMaintenanceRecords()
                        }
                        showAddLogDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = VibrantOrange),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Add Record", color = MidnightNavy, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddLogDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }

    // Shared MobileCLIP ONNX Visual Part Diagnostic Dialogs
    if (showWearTargetDialog) {
        VisualTargetPickerDialog(
            onSelectTarget = { target ->
                pendingWearTarget = target
                showWearTargetDialog = false
                wearPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onDismiss = { showWearTargetDialog = false }
        )
    }

    if (isScanningWear) {
        VisualScanningDialog()
    } else if (isScanningBill) {
        AlertDialog(
            onDismissRequest = {},
            containerColor = CardBackground,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Reading Service Invoice...", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(color = VibrantOrange, modifier = Modifier.size(28.dp))
                    Spacer(modifier = Modifier.width(14.dp))
                    Text("Extracting workshop parts, odometer & bill total with ML Kit OCR...", color = TextSecondary, fontSize = 13.sp)
                }
            },
            confirmButton = {}
        )
    }

    wearResult?.let { res ->
        VisualInspectionResultDialog(
            result = res,
            primaryActionLabel = "Log Inspection",
            onPrimaryAction = {
                val rec = MaintenanceRecord(
                    title = "AI ${res.target.label} Check (${res.conditionLabel})",
                    category = res.target.maintenanceCategory,
                    date = "Today",
                    odometerKm = motorcycle.odometerKm,
                    notes = "Score ${res.healthScore}% · ${res.recommendedAction.take(70)}"
                )
                repository.addMaintenanceRecord(rec)
                maintenanceLogs = repository.getMaintenanceRecords()
                wearResult = null
            },
            secondaryActionLabel = "Ask AI Mechanic",
            onSecondaryAction = {
                val prompt = res.suggestedChatPrompt.ifBlank {
                    "visual ${res.target.label.lowercase()} scan showed ${res.conditionLabel} (${res.healthScore}%) - ${res.findings}"
                }
                wearResult = null
                navController.currentBackStackEntry?.savedStateHandle?.set("pending_mechanic_prompt", prompt)
                navController.navigate(Screen.MechanicAssistant.route)
            },
            onDismiss = { wearResult = null }
        )
    }

    if (showSpecsDialog) {
        BikeSpecsModalDialog(
            spec = bikeSpec,
            onAskMechanic = {
                showSpecsDialog = false
                navController.currentBackStackEntry?.savedStateHandle?.set(
                    "pending_mechanic_prompt",
                    "oil grade chain slack tyre pressure spark plug torque specs"
                )
                navController.navigate(Screen.MechanicAssistant.route)
            },
            onDismiss = { showSpecsDialog = false }
        )
    }

    // OCR Bill Review & Save Dialog (supports Previous Completed & Upcoming Due bills + multi-component tracking)
    scannedBill?.let { bill ->
        VerifyScannedBillDialog(
            bill = bill,
            currentBikeOdometer = motorcycle.odometerKm,
            onSaveRecords = { recordsToAdd, newBikeOdo ->
                repository.addMaintenanceRecords(recordsToAdd)
                if (newBikeOdo != null && newBikeOdo > motorcycle.odometerKm) {
                    val updatedBike = motorcycle.copy(odometerKm = newBikeOdo)
                    repository.saveMotorcycle(updatedBike)
                    motorcycle = updatedBike
                }
                maintenanceLogs = repository.getMaintenanceRecords()
                scannedBill = null
            },
            onDismiss = { scannedBill = null }
        )
    }
}
