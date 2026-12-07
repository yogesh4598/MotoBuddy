package com.example.motobuddy.ui.screens.safety

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.motobuddy.R
import com.example.motobuddy.ui.components.MotoCard
import com.example.motobuddy.ui.components.MotoPhotoBanner
import com.example.motobuddy.ui.components.MotoPrimaryButton
import com.example.motobuddy.ui.components.MotoSecondaryButton
import com.example.motobuddy.ui.components.MotoSectionHeader
import com.example.motobuddy.ui.components.MotoSlideDeck
import com.example.motobuddy.ui.components.MotoSlideItem
import com.example.motobuddy.ui.components.MotoTopBar
import com.example.motobuddy.ui.theme.*

@Composable
fun SafetyScreen(navController: NavController) {
    val context = LocalContext.current

    fun dialNumber(phone: String) {
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))
        context.startActivity(intent)
    }

    fun launchHospitalSearch() {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=hospital+emergency"))
        context.startActivity(intent)
    }

    Scaffold(
        containerColor = MidnightNavy,
        topBar = {
            MotoTopBar(
                title = "Safety & Emergency SOS",
                subtitle = "Rider Protection & Quick Dispatch",
                onBackClick = { navController.popBackStack() }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            MotoPhotoBanner(
                imageRes = R.drawable.img_safety_gear,
                badgeText = "ATGATT · Rider Safety",
                title = "Gear Up. Ride Protected.",
                subtitle = "Emergency SOS, trauma center locator & pre-ride checks",
                height = 165.dp,
                badgeIcon = Icons.Default.Security
            )

            Spacer(modifier = Modifier.height(14.dp))

            MotoSlideDeck(
                slides = listOf(
                    MotoSlideItem(
                        badge = "Emergency Dispatch",
                        title = "Live GPS SOS Beacon",
                        subtitle = "Share exact coordinates & one-tap SOS message to emergency contacts.",
                        metricValue = "112 / 108",
                        icon = Icons.Default.Warning,
                        accentColor = ErrorRed,
                        actionLabel = "Open SOS",
                        onClick = { navController.navigate(com.example.motobuddy.navigation.Screen.EmergencySOS.route) }
                    ),
                    MotoSlideItem(
                        badge = "Trusted Family",
                        title = "ICE Emergency Contacts",
                        subtitle = "Quick-access riders & family numbers ready during emergencies.",
                        metricValue = "ICE List",
                        icon = Icons.Default.Contacts,
                        accentColor = VibrantOrange,
                        actionLabel = "Contacts",
                        onClick = { navController.navigate(com.example.motobuddy.navigation.Screen.EmergencyContacts.route) }
                    ),
                    MotoSlideItem(
                        badge = "Digital Vault",
                        title = "RC, Insurance & PUC",
                        subtitle = "Keep valid motorcycle papers & expiry reminders on hand.",
                        metricValue = "Docs Vault",
                        icon = Icons.Default.Description,
                        accentColor = ElectricCyan,
                        actionLabel = "View Docs",
                        onClick = { navController.navigate(com.example.motobuddy.navigation.Screen.BikeDocuments.route) }
                    )
                )
            )

            Spacer(modifier = Modifier.height(16.dp))

            // SOS Emergency Card
            MotoCard(
                containerColor = ErrorSurfaceBg,
                borderColor = ErrorRed.copy(alpha = 0.8f)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .background(ErrorRed),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(imageVector = Icons.Default.Warning, contentDescription = "SOS", tint = TextPrimary, modifier = Modifier.size(30.dp))
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text("EMERGENCY ASSISTANCE", color = ErrorRed, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("National Helpline / Medical SOS", color = TextPrimary, fontSize = 19.sp, fontWeight = FontWeight.Bold)

                    Spacer(modifier = Modifier.height(18.dp))

                    MotoPrimaryButton(
                        text = "Call National Emergency (112)",
                        icon = Icons.Default.Phone,
                        containerColor = ErrorRed,
                        contentColor = TextPrimary,
                        onClick = { dialNumber("112") }
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    MotoSecondaryButton(
                        text = "Call Ambulance (108)",
                        accentColor = ErrorRed,
                        onClick = { dialNumber("108") }
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            com.example.motobuddy.ui.components.MotoSectionHeader(title = "SOS, Contacts & Documents")
            Spacer(modifier = Modifier.height(10.dp))

            MotoCard {
                val safetyTools = listOf(
                    Triple(
                        "Live GPS SOS Beacon",
                        "Broadcast live coordinates & SOS alert",
                        Triple(Icons.Default.MyLocation, ErrorRed, com.example.motobuddy.navigation.Screen.EmergencySOS.route)
                    ),
                    Triple(
                        "ICE Emergency Contacts",
                        "Add & alert trusted emergency contacts",
                        Triple(Icons.Default.Contacts, com.example.motobuddy.ui.theme.VibrantOrange, com.example.motobuddy.navigation.Screen.EmergencyContacts.route)
                    ),
                    Triple(
                        "Digital Vehicle Documents",
                        "RC, insurance, PUC & driving license vault",
                        Triple(Icons.Default.Description, ElectricCyan, com.example.motobuddy.navigation.Screen.BikeDocuments.route)
                    ),
                    Triple(
                        "Accident Assistance Guide",
                        "Step-by-step post-crash safety checklist",
                        Triple(Icons.Default.MedicalServices, com.example.motobuddy.ui.theme.WarningYellow, com.example.motobuddy.navigation.Screen.AccidentAssistance.route)
                    ),
                    Triple(
                        "Trauma & Hospital Directory",
                        "Browse nearby hospitals inside MotoBuddy",
                        Triple(Icons.Default.LocalHospital, ElectricCyan, com.example.motobuddy.navigation.Screen.NearbyHospitals.route)
                    )
                )
                Column {
                    safetyTools.forEachIndexed { index, (title, subtitle, meta) ->
                        val (icon, tint, route) = meta
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { navController.navigate(route) }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(tint.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    color = com.example.motobuddy.ui.theme.TextPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = subtitle,
                                    color = com.example.motobuddy.ui.theme.TextSecondary,
                                    fontSize = 12.sp
                                )
                            }
                            Icon(
                                Icons.Default.ChevronRight,
                                contentDescription = null,
                                tint = com.example.motobuddy.ui.theme.TextSecondary
                            )
                        }
                        if (index < safetyTools.lastIndex) {
                            HorizontalDivider(color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.08f))
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Nearby Emergency Hospitals
            MotoCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(DarkGraphite)
                                .border(1.dp, ElectricCyan.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(imageVector = Icons.Default.LocalHospital, contentDescription = "Hospital", tint = ElectricCyan, modifier = Modifier.size(22.dp))
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("Nearby Hospitals", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            Text("Locate emergency trauma centres", color = TextSecondary, fontSize = 12.sp)
                        }
                    }
                    Button(
                        onClick = { launchHospitalSearch() },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Locate", color = MidnightNavy, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            MotoSectionHeader(title = "Pre-Ride Safety Checklist")
            Spacer(modifier = Modifier.height(12.dp))

            MotoCard {
                SafetyCheckItem("Helmet & Visor: ECE/DOT certified, securely buckled.")
                SafetyCheckItem("Tyre Pressure & Tread: Inspect cold pressure and sidewalls.")
                SafetyCheckItem("Brakes & Clutch: Check lever resistance and fluid levels.")
                SafetyCheckItem("Lights & Horn: Verify brake light and turn indicators.")
                SafetyCheckItem("Chain Slack: Clean and lubricated with 25-35mm play.")
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
fun SafetyCheckItem(text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(SuccessSurfaceBg)
                .border(1.dp, SuccessGreen.copy(alpha = 0.5f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = Icons.Default.Security, contentDescription = "Check", tint = SuccessGreen, modifier = Modifier.size(13.dp))
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(text = text, color = TextPrimary, fontSize = 13.sp, lineHeight = 18.sp)
    }
}
