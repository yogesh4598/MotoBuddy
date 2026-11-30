package com.example.motobuddy.ui.screens.profile

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.motobuddy.R
import com.example.motobuddy.data.mechanic.BikeDetectionResult
import com.example.motobuddy.data.mechanic.BikePhotoRecognizer
import com.example.motobuddy.data.mechanic.ParsedServiceBill
import com.example.motobuddy.data.mechanic.ServiceBillOcrParser
import com.example.motobuddy.data.mechanic.SmartGarageIntelligence
import com.example.motobuddy.data.mechanic.WearInspectionEngine
import com.example.motobuddy.data.mechanic.WearInspectionResult
import com.example.motobuddy.data.mechanic.WearTarget
import com.example.motobuddy.data.model.MaintenanceRecord
import com.example.motobuddy.data.repository.MotoRepository
import com.example.motobuddy.navigation.Screen
import com.example.motobuddy.ui.components.MotoCard
import com.example.motobuddy.ui.components.MotoSectionHeader
import com.example.motobuddy.ui.components.MotoStatTile
import com.example.motobuddy.ui.components.MotoTextField
import com.example.motobuddy.ui.components.MotoTopBar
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

    val forecasts = remember(motorcycle, maintenanceLogs) {
        SmartGarageIntelligence.forecastComponentHealth(motorcycle, maintenanceLogs)
    }
    val hasWearWarning = remember(forecasts) { forecasts.any { it.isWarning } }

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
                    motoModel = "${motorcycle.make} ${motorcycle.model}".trim()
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
                subtitle = "${motorcycle.make} ${motorcycle.model}",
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
                                    contentDescription = "${motorcycle.make} ${motorcycle.model}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Image(
                                    painter = painterResource(id = R.drawable.img_garage_motorcycle),
                                    contentDescription = "${motorcycle.make} ${motorcycle.model}",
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
                                    .clip(RoundedCornerShape(50))
                                    .background(MidnightNavy.copy(alpha = 0.85f))
                                    .border(1.dp, VibrantOrange.copy(alpha = 0.6f), RoundedCornerShape(50))
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.AutoMirrored.Filled.DirectionsBike, contentDescription = null, tint = VibrantOrange, modifier = Modifier.size(13.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("MY MOTORCYCLE", color = TextPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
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
                                Text(text = "${motorcycle.make} ${motorcycle.model}", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                                Text(text = "Model Year: ${motorcycle.year} · Owner: ${motorcycle.ownerName}", color = TextSecondary, fontSize = 12.sp)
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
                                value = "${motorcycle.odometerKm} km",
                                icon = Icons.Default.Speed,
                                accentColor = ElectricCyan,
                                valueColor = ElectricCyan,
                                modifier = Modifier.weight(1f)
                            )
                            MotoStatTile(
                                label = "Service Status",
                                value = if (hasWearWarning) "ATTENTION" else "UP TO DATE",
                                accentColor = if (hasWearWarning) WarningYellow else SuccessGreen,
                                valueColor = if (hasWearWarning) WarningYellow else SuccessGreen,
                                modifier = Modifier.weight(1f)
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
                Spacer(modifier = Modifier.height(4.dp))
                MotoSectionHeader(
                    title = "AI Predictive Component Lifespan",
                    actionText = "Scan Parts",
                    onActionClick = { showWearTargetDialog = true }
                )
                Spacer(modifier = Modifier.height(8.dp))
                MotoCard {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        forecasts.forEach { item ->
                            val barColor = when {
                                item.healthPercent <= 15 -> ErrorRed
                                item.healthPercent <= 35 -> WarningYellow
                                item.healthPercent <= 65 -> ElectricCyan
                                else -> SuccessGreen
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(item.componentName, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "${item.healthPercent}% · ${item.remainingKm} km (~${item.estimatedDaysLeft}d)",
                                        color = barColor,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { (item.healthPercent / 100f).coerceIn(0.03f, 1f) },
                                    color = barColor,
                                    trackColor = DarkGraphite,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(50))
                                )
                            }
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(4.dp))
                MotoSectionHeader(
                    title = "Service & Repair Logs",
                    actionText = "${maintenanceLogs.size} Records",
                    onActionClick = { showAddLogDialog = true }
                )
            }

            items(maintenanceLogs) { log ->
                MotoCard {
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
                                    .border(1.dp, VibrantOrange.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(imageVector = Icons.Default.Build, contentDescription = "Log", tint = VibrantOrange, modifier = Modifier.size(20.dp))
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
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
                                Text("Scan Tyre / Chain Wear (AI)", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text("Inspect tread groove wear or chain rust from photo", color = TextSecondary, fontSize = 11.sp)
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
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = DarkGraphite,
                        border = BorderStroke(1.dp, VibrantOrange.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "AI DETECTED (${(detection.confidence * 100).toInt()}% MATCH)",
                                color = VibrantOrange,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${detection.make} ${detection.model}",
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

                    if (detection.alternatives.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "OR PICK CLOSE MATCH:",
                                color = TextSecondary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            )
                            detection.alternatives.forEach { alt ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = DarkGraphite,
                                    border = BorderStroke(1.dp, DividerBorderColor),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            val updated = motorcycle.copy(make = alt.make, model = alt.model)
                                            repository.saveMotorcycle(updated)
                                            motorcycle = updated
                                            bikePhotoUri = detection.localPhotoUri
                                            prefs.edit().putString("bike_photo_uri", detection.localPhotoUri.toString()).apply()
                                            detectedBikeResult = null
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

                    Text(
                        text = "Is the primary match right, or tap a close match above?",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val updated = motorcycle.copy(make = detection.make, model = detection.model)
                        repository.saveMotorcycle(updated)
                        motorcycle = updated
                        bikePhotoUri = detection.localPhotoUri
                        prefs.edit().putString("bike_photo_uri", detection.localPhotoUri.toString()).apply()
                        detectedBikeResult = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.Check, contentDescription = "Yes", tint = MidnightNavy, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Yes, Confirm", color = MidnightNavy, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = {
                        bikePhotoUri = detection.localPhotoUri
                        prefs.edit().putString("bike_photo_uri", detection.localPhotoUri.toString()).apply()
                        prefillMake = detection.make
                        prefillModel = detection.model
                        detectedBikeResult = null
                        showEditBikeDialog = true
                    },
                    border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.Close, contentDescription = "No", tint = ErrorRed, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("No, Edit", color = ErrorRed, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (showEditBikeDialog) {
        var makeInput by remember(prefillMake, motorcycle.make) { mutableStateOf(prefillMake ?: motorcycle.make) }
        var modelInput by remember(prefillModel, motorcycle.model) { mutableStateOf(prefillModel ?: motorcycle.model) }
        var odoInput by remember(motorcycle.odometerKm) { mutableStateOf(motorcycle.odometerKm.toString()) }

        AlertDialog(
            onDismissRequest = { showEditBikeDialog = false },
            containerColor = CardBackground,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Update Motorcycle Details", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    MotoTextField(value = makeInput, onValueChange = { makeInput = it }, label = "Make")
                    MotoTextField(value = modelInput, onValueChange = { modelInput = it }, label = "Model")
                    MotoTextField(
                        value = odoInput,
                        onValueChange = { odoInput = it },
                        label = "Odometer (km)",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val newOdo = odoInput.toIntOrNull() ?: motorcycle.odometerKm
                        val updated = motorcycle.copy(make = makeInput, model = modelInput, odometerKm = newOdo)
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

        AlertDialog(
            onDismissRequest = { showAddLogDialog = false },
            containerColor = CardBackground,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Record Service / Repair", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    MotoTextField(
                        value = logTitle,
                        onValueChange = { logTitle = it },
                        label = "Service Description",
                        placeholder = "e.g. Changed Brake Fluid"
                    )
                    MotoTextField(value = logCategory, onValueChange = { logCategory = it }, label = "Category")
                    MotoTextField(value = logNotes, onValueChange = { logNotes = it }, label = "Notes / Oil Grade")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (logTitle.isNotBlank()) {
                            val newRecord = MaintenanceRecord(
                                title = logTitle,
                                category = logCategory,
                                date = "Today",
                                odometerKm = motorcycle.odometerKm,
                                notes = logNotes
                            )
                            repository.addMaintenanceRecord(newRecord)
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

    // Choose Tyre or Chain before launching Wear CV Scanner
    if (showWearTargetDialog) {
        AlertDialog(
            onDismissRequest = { showWearTargetDialog = false },
            containerColor = CardBackground,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Select Component to Scan", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Upload or pick a crisp close-up photo of the part in good lighting:", color = TextSecondary, fontSize = 12.sp)
                    WearTarget.entries.forEach { target ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = DarkGraphite,
                            border = BorderStroke(1.dp, VibrantOrange.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    pendingWearTarget = target
                                    showWearTargetDialog = false
                                    wearPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                }
                        ) {
                            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Search, contentDescription = null, tint = VibrantOrange, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(target.label, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showWearTargetDialog = false }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }

    if (isScanningWear || isScanningBill) {
        AlertDialog(
            onDismissRequest = {},
            containerColor = CardBackground,
            shape = RoundedCornerShape(20.dp),
            title = { Text(if (isScanningWear) "AI Inspecting Wear..." else "Reading Service Invoice...", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(color = VibrantOrange, modifier = Modifier.size(28.dp))
                    Spacer(modifier = Modifier.width(14.dp))
                    Text(
                        text = if (isScanningWear) "Analyzing Sobel tread gradients & oxidation hues..." else "Extracting workshop parts, odometer & bill total with ML Kit OCR...",
                        color = TextSecondary,
                        fontSize = 13.sp
                    )
                }
            },
            confirmButton = {}
        )
    }

    // Wear Inspection Result Dialog
    wearResult?.let { res ->
        val badgeColor = if (res.isWarning) ErrorRed else if (res.healthScore < 72) WarningYellow else SuccessGreen
        AlertDialog(
            onDismissRequest = { wearResult = null },
            containerColor = CardBackground,
            shape = RoundedCornerShape(20.dp),
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (res.isWarning) Icons.Default.Warning else Icons.Default.SmartToy, null, tint = badgeColor)
                    Spacer(Modifier.width(8.dp))
                    Text("AI ${res.target.label} Scan", color = TextPrimary, fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = DarkGraphite,
                        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.65f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("${res.conditionLabel} · HEALTH ${res.healthScore}%", color = badgeColor, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                            Spacer(modifier = Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { res.healthScore / 100f },
                                color = badgeColor,
                                trackColor = CardBackground,
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50))
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(res.findings, color = TextPrimary, fontSize = 12.sp)
                        }
                    }
                    Text("Recommended Action:", color = VibrantOrange, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text(res.recommendedAction, color = TextSecondary, fontSize = 12.sp)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val rec = MaintenanceRecord(
                            title = "AI ${res.target.label} Check (${res.conditionLabel})",
                            category = if (res.target == WearTarget.TYRE) "Tyres" else "Chain Lube",
                            date = "Today",
                            odometerKm = motorcycle.odometerKm,
                            notes = "Score ${res.healthScore}% · ${res.recommendedAction.take(65)}"
                        )
                        repository.addMaintenanceRecord(rec)
                        maintenanceLogs = repository.getMaintenanceRecords()
                        wearResult = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = VibrantOrange, contentColor = MidnightNavy),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Log Inspection", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { wearResult = null }) { Text("Close", color = TextSecondary) }
            }
        )
    }

    // OCR Bill Review & Save Dialog
    scannedBill?.let { bill ->
        var bTitle by remember(bill) { mutableStateOf(bill.title) }
        var bCategory by remember(bill) { mutableStateOf(bill.category) }
        var bDate by remember(bill) { mutableStateOf(bill.date) }
        var bOdo by remember(bill) { mutableStateOf(bill.odometerKm.toString()) }
        var bNotes by remember(bill) { mutableStateOf(bill.notes) }

        AlertDialog(
            onDismissRequest = { scannedBill = null },
            containerColor = CardBackground,
            shape = RoundedCornerShape(20.dp),
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.ReceiptLong, null, tint = WarningYellow)
                    Spacer(Modifier.width(8.dp))
                    Text("Verify Scanned Bill", color = TextPrimary, fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    MotoTextField(value = bTitle, onValueChange = { bTitle = it }, label = "Service Title")
                    MotoTextField(value = bCategory, onValueChange = { bCategory = it }, label = "Category")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MotoTextField(value = bDate, onValueChange = { bDate = it }, label = "Date", modifier = Modifier.weight(1f))
                        MotoTextField(
                            value = bOdo,
                            onValueChange = { bOdo = it },
                            label = "Odometer (km)",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    MotoTextField(value = bNotes, onValueChange = { bNotes = it }, label = "Parts & Total Cost")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val odoVal = bOdo.toIntOrNull() ?: motorcycle.odometerKm
                        val rec = MaintenanceRecord(
                            title = bTitle.ifBlank { "Workshop Service" },
                            category = bCategory.ifBlank { "General Service" },
                            date = bDate.ifBlank { "Today" },
                            odometerKm = odoVal,
                            notes = bNotes
                        )
                        repository.addMaintenanceRecord(rec)
                        if (odoVal > motorcycle.odometerKm) {
                            val updatedBike = motorcycle.copy(odometerKm = odoVal)
                            repository.saveMotorcycle(updatedBike)
                            motorcycle = updatedBike
                        }
                        maintenanceLogs = repository.getMaintenanceRecords()
                        scannedBill = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen, contentColor = MidnightNavy),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Save Service Log", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { scannedBill = null }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }
}
