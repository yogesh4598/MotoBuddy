package com.example.motobuddy.ui.screens.profile

import android.content.Context
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DirectionsBike
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.motobuddy.R
import com.example.motobuddy.data.local.AuthManager
import com.example.motobuddy.data.repository.MotoRepository
import com.example.motobuddy.navigation.Screen
import com.example.motobuddy.ui.components.AnimatedMetricText
import com.example.motobuddy.ui.components.MotoCard
import com.example.motobuddy.ui.components.MotoSlideDeck
import com.example.motobuddy.ui.components.MotoSlideItem
import com.example.motobuddy.ui.components.MotoStatTile
import com.example.motobuddy.ui.components.moto3DFloatSpin
import com.example.motobuddy.ui.components.moto3DPressTilt
import com.example.motobuddy.ui.state.UiState
import com.example.motobuddy.ui.theme.*
import com.example.motobuddy.ui.viewmodel.AuthViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

@Composable
fun MyProfileScreen(
    navController: NavController,
    authViewModel: AuthViewModel = viewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val authManager = remember { AuthManager(context) }
    val repository = remember { MotoRepository(context) }
    val sharedPreferences = remember { context.getSharedPreferences("MotoBuddyPrefs", Context.MODE_PRIVATE) }

    var motorcycle by remember { mutableStateOf(repository.getMotorcycle()) }
    var trips by remember { mutableStateOf(repository.getSavedTrips()) }
    var maintenanceLogs by remember { mutableStateOf(repository.getMaintenanceRecords()) }
    var fuelLogs by remember { mutableStateOf(repository.getFuelEntries()) }
    var docs by remember { mutableStateOf(repository.getVehicleDocuments()) }
    var contacts by remember { mutableStateOf(repository.getEmergencyContacts()) }
    var riderPrefs by remember { mutableStateOf(repository.getPreferences()) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                motorcycle = repository.getMotorcycle()
                trips = repository.getSavedTrips()
                maintenanceLogs = repository.getMaintenanceRecords()
                fuelLogs = repository.getFuelEntries()
                docs = repository.getVehicleDocuments()
                contacts = repository.getEmergencyContacts()
                riderPrefs = repository.getPreferences()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val userEmail = remember { authManager.getUserEmail() ?: "rider@motobuddy.com" }
    val userName = remember { authManager.getUserName() ?: userEmail.substringBefore("@").replace(".", " ").replaceFirstChar { it.uppercase() } }

    var showLogoutDialog by remember { mutableStateOf(false) }
    val logoutState by authViewModel.logoutState.collectAsState()

    LaunchedEffect(logoutState) {
        if (logoutState is UiState.Success) {
            authViewModel.resetLogoutState()
            navController.navigate(Screen.Login.route) {
                popUpTo(0) { inclusive = true }
            }
        }
    }

    var profileImageUri by remember {
        val savedUri = sharedPreferences.getString("profile_image_uri", null)
        mutableStateOf(savedUri?.let { Uri.parse(it) })
    }

    val coroutineScope = rememberCoroutineScope()

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch(Dispatchers.IO) {
                try {
                    val inputStream = context.contentResolver.openInputStream(uri)
                    val file = File(context.filesDir, "profile_pic.jpg")
                    val outputStream = FileOutputStream(file)
                    inputStream?.copyTo(outputStream)
                    inputStream?.close()
                    outputStream.close()

                    val localUri = Uri.fromFile(file)
                    withContext(Dispatchers.Main) {
                        profileImageUri = localUri
                        sharedPreferences.edit().putString("profile_image_uri", localUri.toString()).apply()
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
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
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "RIDER PROFILE",
                        color = TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.4.sp
                    )
                }
                HorizontalDivider(color = SubtleBorderColor, thickness = 1.dp)
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Rider Hero Cover + Overlapping Avatar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_profile_rider),
                    contentDescription = "Rider Backdrop",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(155.dp)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(155.dp)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    MidnightNavy.copy(alpha = 0.25f),
                                    MidnightNavy.copy(alpha = 0.95f)
                                )
                            )
                        )
                )

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .size(116.dp)
                        .moto3DFloatSpin(maxTiltY = 7f, maxTiltX = 4f)
                        .clip(CircleShape)
                        .background(CardBackground)
                        .border(2.5.dp, VibrantOrange, CircleShape)
                        .clickable {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    val bitmap = rememberBitmapFromUri(uri = profileImageUri)
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap,
                            contentDescription = "Profile Picture",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = "Default Avatar",
                            tint = VibrantOrange,
                            modifier = Modifier.size(56.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(text = userName, color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(modifier = Modifier.height(2.dp))
            Text(text = userEmail, color = TextSecondary, fontSize = 13.sp)

            Spacer(modifier = Modifier.height(10.dp))

            Surface(
                shape = RoundedCornerShape(50),
                color = CardBackground,
                border = BorderStroke(1.dp, DividerBorderColor),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = "Change Profile Photo", color = ElectricCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Real Ride Statistics Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MotoCard(
                    modifier = Modifier.weight(1f),
                    borderColor = VibrantOrange.copy(alpha = 0.35f),
                    onClick = { navController.navigate(Screen.MyBike.route) }
                ) {
                    Column {
                        Text("ODOMETER", color = TextSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.9.sp)
                        Spacer(modifier = Modifier.height(4.dp))
                        val odoVal = if (motorcycle.odometerKm > 0) {
                            if (riderPrefs.useKm) motorcycle.odometerKm.toFloat() else motorcycle.odometerKm * 0.621371f
                        } else 0f
                        AnimatedMetricText(
                            targetValue = odoVal,
                            decimals = 0,
                            suffix = " ${riderPrefs.distanceUnit()}",
                            zeroFallback = "Set Odo",
                            color = VibrantOrange,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
                MotoCard(
                    modifier = Modifier.weight(1f),
                    borderColor = ElectricCyan.copy(alpha = 0.35f),
                    onClick = { navController.navigate(Screen.TripHistory.route) }
                ) {
                    Column {
                        Text("TRIPS", color = TextSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.9.sp)
                        Spacer(modifier = Modifier.height(4.dp))
                        AnimatedMetricText(
                            targetValue = trips.size.toFloat(),
                            decimals = 0,
                            suffix = " Rides",
                            zeroFallback = "0 Rides",
                            color = ElectricCyan,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
                MotoCard(
                    modifier = Modifier.weight(1f),
                    borderColor = SuccessGreen.copy(alpha = 0.35f),
                    onClick = { navController.navigate(Screen.Achievements.route) }
                ) {
                    Column {
                        Text("GARAGE LOGS", color = TextSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.9.sp)
                        Spacer(modifier = Modifier.height(4.dp))
                        AnimatedMetricText(
                            targetValue = (maintenanceLogs.size + fuelLogs.size).toFloat(),
                            decimals = 0,
                            suffix = " Logs",
                            zeroFallback = "0 Logs",
                            color = SuccessGreen,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 3D Identity & Motorcycle Collection Slide Deck
            val unlockedBadgesCount = remember(motorcycle, maintenanceLogs, trips, fuelLogs, docs, contacts) {
                var count = 0
                if (maintenanceLogs.isNotEmpty()) count++
                if (maintenanceLogs.size >= 5) count++
                if (fuelLogs.size >= 3) count++
                if (trips.size >= 2 || trips.sumOf { it.distanceKm } >= 100.0) count++
                if (motorcycle.odometerKm >= 10000) count++
                if (contacts.isNotEmpty() && docs.isNotEmpty()) count++
                count
            }
            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                MotoSlideDeck(
                    slides = listOf(
                        MotoSlideItem(
                            badge = "MY COLLECTION",
                            title = motorcycle.displayTitle(),
                            subtitle = "Year ${motorcycle.year} · ${riderPrefs.formatOdometer(motorcycle.odometerKm)} · Inspect bills & torque sheet",
                            metricValue = "${maintenanceLogs.size} BILLS",
                            accentColor = VibrantOrange,
                            icon = Icons.Default.DirectionsBike,
                            actionLabel = "Open Garage",
                            onClick = { navController.navigate(Screen.MyBike.route) }
                        ),
                        MotoSlideItem(
                            badge = "BADGES",
                            title = "$unlockedBadgesCount / 6 Milestones Unlocked",
                            subtitle = "Real progress earned from logged services, fuel entries, synced routes & safety vault",
                            metricValue = "${(unlockedBadgesCount * 100) / 6}%",
                            accentColor = ElectricCyan,
                            icon = Icons.Default.Star,
                            actionLabel = "View Badges",
                            onClick = { navController.navigate(Screen.Achievements.route) }
                        ),
                        MotoSlideItem(
                            badge = "SAFETY VAULT",
                            title = "${docs.size} Docs · ${contacts.size} ICE Contacts",
                            subtitle = "Keep RC, Insurance, PUC & emergency contacts ready on every tour",
                            metricValue = if (docs.isNotEmpty() && contacts.isNotEmpty()) "READY" else "SETUP",
                            accentColor = SuccessGreen,
                            icon = Icons.Default.Description,
                            actionLabel = "Open Docs",
                            onClick = { navController.navigate(Screen.BikeDocuments.route) }
                        )
                    ),
                    autoAdvanceMs = 5000L
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Grouped Menu Card
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = CardBackground,
                border = BorderStroke(1.dp, DividerBorderColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Column {
                    ProfileMenuItem(
                        icon = Icons.Default.Edit,
                        title = "Edit Rider Profile",
                        subtitle = "Update name, blood group, bike & odometer",
                        iconTint = ElectricCyan,
                        onClick = { navController.navigate(Screen.EditProfile.route) }
                    )
                    ProfileMenuItem(
                        icon = Icons.Default.DirectionsBike,
                        title = "My Motorcycles",
                        subtitle = "Manage bikes, wear scanner & bill OCR",
                        iconTint = VibrantOrange,
                        onClick = { navController.navigate(Screen.MyBike.route) }
                    )
                    ProfileMenuItem(
                        icon = Icons.Default.AutoAwesome,
                        title = "AI Suite & Voice Tools",
                        subtitle = "Voice pilot, engine analyzer & smart garage",
                        iconTint = VibrantOrange,
                        onClick = { navController.navigate(Screen.AiFeaturesHub.route) }
                    )
                    ProfileMenuItem(
                        icon = Icons.Default.Star,
                        title = "Badges & Achievements",
                        subtitle = "View riding milestones & unlocked badges",
                        iconTint = VibrantOrange,
                        onClick = { navController.navigate(Screen.Achievements.route) }
                    )
                    ProfileMenuItem(
                        icon = Icons.Default.EventNote,
                        title = "Service Schedule",
                        subtitle = "Track upcoming bike maintenance",
                        iconTint = ElectricCyan,
                        onClick = { navController.navigate(Screen.MaintenanceSchedule.route) }
                    )
                    ProfileMenuItem(
                        icon = Icons.Default.Description,
                        title = "Digital Vehicle Documents",
                        subtitle = "RC, insurance, PUC & driving license",
                        iconTint = ElectricCyan,
                        onClick = { navController.navigate(Screen.BikeDocuments.route) }
                    )
                    ProfileMenuItem(
                        icon = Icons.Default.Contacts,
                        title = "ICE Emergency Contacts",
                        subtitle = "Manage SOS alert contacts",
                        iconTint = ErrorRed,
                        onClick = { navController.navigate(Screen.EmergencyContacts.route) }
                    )
                    ProfileMenuItem(
                        icon = Icons.Default.History,
                        title = "Ride History",
                        subtitle = "View past trips",
                        iconTint = ElectricCyan,
                        onClick = { navController.navigate(Screen.TripHistory.route) }
                    )
                    ProfileMenuItem(
                        icon = Icons.Default.Tune,
                        title = "App Preferences",
                        subtitle = "Units, service reminders & alerts",
                        iconTint = ElectricCyan,
                        onClick = { navController.navigate(Screen.AppPreferences.route) }
                    )
                    ProfileMenuItem(
                        icon = Icons.Default.Settings,
                        title = "Settings",
                        subtitle = "Account & safety links",
                        iconTint = ElectricCyan,
                        onClick = { navController.navigate(Screen.Settings.route) }
                    )
                    ProfileMenuItem(
                        icon = Icons.Default.Info,
                        title = "About MotoBuddy",
                        subtitle = "App version 1.0",
                        iconTint = ElectricCyan,
                        onClick = { navController.navigate(Screen.About.route) }
                    )
                    ProfileMenuItem(
                        icon = Icons.AutoMirrored.Filled.ExitToApp,
                        title = "Log Out",
                        subtitle = "Sign out of your MotoBuddy account",
                        iconTint = ErrorRed,
                        titleColor = ErrorRed,
                        onClick = { showLogoutDialog = true },
                        showDivider = false
                    )
                }
            }

            Spacer(modifier = Modifier.height(40.dp))
        }
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            containerColor = CardBackground,
            shape = RoundedCornerShape(20.dp),
            title = { Text(text = "Log out?", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = "Are you sure you want to log out of your MotoBuddy account?",
                    color = TextSecondary,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutDialog = false
                        authViewModel.performLogout()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    if (logoutState is UiState.Loading) {
                        CircularProgressIndicator(color = TextPrimary, modifier = Modifier.size(18.dp))
                    } else {
                        Text(text = "Log Out", color = TextPrimary, fontWeight = FontWeight.Bold)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text(text = "Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
fun ProfileMenuItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    iconTint: Color = VibrantOrange,
    titleColor: Color = TextPrimary,
    showDivider: Boolean = true
) {
    val itemInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .moto3DPressTilt(interactionSource = itemInteraction, maxTiltDeg = 4f)
            .clickable(
                interactionSource = itemInteraction,
                indication = androidx.compose.foundation.LocalIndication.current
            ) { onClick() }
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(DarkGraphite)
                    .border(1.dp, iconTint.copy(alpha = 0.4f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = title, tint = iconTint, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, color = titleColor, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(2.dp))
                Text(text = subtitle, color = TextSecondary, fontSize = 12.sp)
            }
            Icon(imageVector = Icons.Default.ChevronRight, contentDescription = "Go", tint = MutedText)
        }
        if (showDivider) {
            HorizontalDivider(color = SubtleBorderColor, thickness = 1.dp)
        }
    }
}

@Composable
fun rememberBitmapFromUri(uri: Uri?): ImageBitmap? {
    val context = LocalContext.current
    var bitmap by remember(uri) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(uri) {
        if (uri != null) {
            withContext(Dispatchers.IO) {
                try {
                    val resolvedBitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        val source = ImageDecoder.createSource(context.contentResolver, uri)
                        ImageDecoder.decodeBitmap(source)
                    } else {
                        @Suppress("DEPRECATION")
                        MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                    }
                    bitmap = resolvedBitmap.asImageBitmap()
                } catch (e: Exception) {
                    e.printStackTrace()
                    bitmap = null
                }
            }
        } else {
            bitmap = null
        }
    }
    return bitmap
}
