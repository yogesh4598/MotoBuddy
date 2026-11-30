package com.example.motobuddy.ui.screens.safety

import android.Manifest
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.motobuddy.data.repository.MotoRepository
import com.example.motobuddy.mapping.LocationHelper
import com.example.motobuddy.navigation.Screen
import com.example.motobuddy.ui.components.MotoCard
import com.example.motobuddy.ui.components.MotoPrimaryButton
import com.example.motobuddy.ui.components.MotoSecondaryButton
import com.example.motobuddy.ui.components.MotoTopBar
import com.example.motobuddy.ui.theme.*
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun EmergencySOSScreen(navController: NavController) {
    val context = LocalContext.current
    val repository = remember { MotoRepository(context) }
    val motorcycle = remember { repository.getMotorcycle() }
    val contacts = remember { repository.getEmergencyContacts() }
    val coroutineScope = rememberCoroutineScope()

    var isSosTriggered by remember { mutableStateOf(false) }
    var gpsLat by remember { mutableStateOf<Double?>(null) }
    var gpsLon by remember { mutableStateOf<Double?>(null) }
    var placeName by remember { mutableStateOf("Fetching live location...") }

    fun refreshLocation() {
        coroutineScope.launch {
            val loc = LocationHelper.getCurrentLocation(context)
            if (loc != null) {
                gpsLat = loc.latitude
                gpsLon = loc.longitude
                placeName = LocationHelper.getPlaceName(context, loc.latitude, loc.longitude)
            } else {
                placeName = "GPS fix unavailable — enable Location"
            }
        }
    }

    val locPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) refreshLocation()
        else placeName = "Location permission denied"
    }

    LaunchedEffect(Unit) {
        if (LocationHelper.hasLocationPermission(context)) {
            refreshLocation()
        } else {
            locPermLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    fun triggerEmergencyCall(phone: String = "112") {
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))
        context.startActivity(intent)
    }

    fun sendLiveLocationSms() {
        val recipients = contacts.joinToString(";") { it.phone }
        val coordsText = if (gpsLat != null && gpsLon != null) {
            String.format(Locale.US, "https://maps.google.com/?q=%.5f,%.5f", gpsLat, gpsLon)
        } else {
            "GPS pending"
        }
        val body = "EMERGENCY SOS from ${motorcycle.ownerName} (${motorcycle.make} ${motorcycle.model})! Current location: $placeName ($coordsText)"
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$recipients")).apply {
            putExtra("sms_body", body)
        }
        context.startActivity(intent)
    }

    Scaffold(
        containerColor = MidnightNavy,
        topBar = {
            MotoTopBar(
                title = "Emergency SOS Beacon",
                subtitle = "Live GPS Dispatch",
                onBackClick = { navController.popBackStack() }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Spacer(modifier = Modifier.height(6.dp))

            // Live Rider GPS Card
            MotoCard(borderColor = ElectricCyan.copy(alpha = 0.45f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.LocationOn, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("CURRENT SOS LOCATION", color = ElectricCyan, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(placeName, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        if (gpsLat != null && gpsLon != null) {
                            Text(
                                text = String.format(Locale.US, "%.5f, %.5f", gpsLat, gpsLon),
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("EMERGENCY RESPONSE", color = ErrorRed, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "Tap the beacon to dial 112, or send your live GPS coordinates to your saved ICE emergency contacts.",
                    color = TextSecondary,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 19.sp
                )
            }

            // Multi-ring SOS Beacon
            Box(
                modifier = Modifier
                    .size(205.dp)
                    .clip(CircleShape)
                    .background(ErrorRed.copy(alpha = 0.08f))
                    .border(1.dp, ErrorRed.copy(alpha = 0.35f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(164.dp)
                        .clip(CircleShape)
                        .background(if (isSosTriggered) ErrorRed else ErrorSurfaceBg)
                        .border(3.5.dp, ErrorRed, CircleShape)
                        .clickable {
                            isSosTriggered = true
                            triggerEmergencyCall("112")
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(imageVector = Icons.Default.Warning, contentDescription = "SOS", tint = TextPrimary, modifier = Modifier.size(42.dp))
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("SOS", color = TextPrimary, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
                        Text("TAP FOR 112", color = TextPrimary.copy(alpha = 0.85f), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    }
                }
            }

            if (isSosTriggered) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ErrorSurfaceBg,
                    border = BorderStroke(1.dp, ErrorRed),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "✓ SOS Beacon Activated - Opening Emergency Dialer (112)",
                        color = ErrorRed,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            if (contacts.isNotEmpty()) {
                MotoPrimaryButton(
                    text = "Send Live GPS SMS (${contacts.size} Contact${if (contacts.size > 1) "s" else ""})",
                    icon = Icons.Default.Sms,
                    containerColor = VibrantOrange,
                    contentColor = MidnightNavy,
                    onClick = {
                        isSosTriggered = true
                        sendLiveLocationSms()
                    }
                )
                val primary = contacts.first()
                MotoSecondaryButton(
                    text = "Call ${primary.name} (${primary.relationship})",
                    icon = Icons.Default.Person,
                    accentColor = ElectricCyan,
                    onClick = { triggerEmergencyCall(primary.phone) }
                )
            } else {
                MotoSecondaryButton(
                    text = "Add ICE Emergency Contacts",
                    icon = Icons.Default.Person,
                    accentColor = VibrantOrange,
                    onClick = { navController.navigate(Screen.EmergencyContacts.route) }
                )
            }

            MotoPrimaryButton(
                text = "Direct Call 112 Dispatch",
                icon = Icons.Default.Call,
                containerColor = ErrorRed,
                contentColor = TextPrimary,
                onClick = { triggerEmergencyCall("112") }
            )

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
