package com.example.motobuddy.ui.screens.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.motobuddy.R
import com.example.motobuddy.data.repository.MotoRepository
import com.example.motobuddy.ui.components.MotoCard
import com.example.motobuddy.ui.components.MotoPhotoBanner
import com.example.motobuddy.ui.components.MotoSectionHeader
import com.example.motobuddy.ui.components.MotoTopBar
import com.example.motobuddy.ui.components.moto3DEntrance
import com.example.motobuddy.ui.components.moto3DFloatSpin
import com.example.motobuddy.ui.theme.*

data class RiderBadge(
    val title: String,
    val description: String,
    val progressText: String,
    val isUnlocked: Boolean,
    val iconColor: Color
)

@Composable
fun AchievementsScreen(navController: NavController) {
    val context = LocalContext.current
    val repository = remember { MotoRepository(context) }

    val moto = remember { repository.getMotorcycle() }
    val maintenance = remember { repository.getMaintenanceRecords() }
    val trips = remember { repository.getSavedTrips() }
    val fuelLogs = remember { repository.getFuelEntries() }
    val contacts = remember { repository.getEmergencyContacts() }
    val docs = remember { repository.getVehicleDocuments() }
    val prefs = remember { repository.getPreferences() }

    val totalTripDistKm = remember(trips) { trips.sumOf { it.distanceKm } }

    val badges = remember(moto, maintenance, trips, fuelLogs, contacts, docs, prefs) {
        val odo10kUnlocked = moto.odometerKm >= 10000
        val maintStarter = maintenance.isNotEmpty()
        val diyMech = maintenance.size >= 5
        val fuelPro = fuelLogs.size >= 3
        val roadTourer = trips.size >= 2 || totalTripDistKm >= 100.0
        val safetyReady = contacts.isNotEmpty() && docs.isNotEmpty()

        listOf(
            RiderBadge(
                title = "FIRST WRENCH",
                description = "Logged at least 1 bike maintenance record",
                progressText = "${maintenance.size}/1 logs",
                isUnlocked = maintStarter,
                iconColor = if (maintStarter) VibrantOrange else MutedText
            ),
            RiderBadge(
                title = "DIY MECHANIC",
                description = "Recorded 5+ garage service & repair logs",
                progressText = "${maintenance.size}/5 logs",
                isUnlocked = diyMech,
                iconColor = if (diyMech) ElectricCyan else MutedText
            ),
            RiderBadge(
                title = "FUEL TRACKER PRO",
                description = "Logged 3+ tank refills for mileage analytics",
                progressText = "${fuelLogs.size}/3 refuels",
                isUnlocked = fuelPro,
                iconColor = if (fuelPro) SuccessGreen else MutedText
            ),
            RiderBadge(
                title = "ROUTE EXPLORER",
                description = "Planned 2+ trips or ${prefs.formatDistance(100.0, 0)} touring",
                progressText = "${trips.size} trips · ${prefs.formatDistance(totalTripDistKm, 0)}",
                isUnlocked = roadTourer,
                iconColor = if (roadTourer) VibrantOrange else MutedText
            ),
            RiderBadge(
                title = "10K MILESTONE",
                description = "Odometer crossed ${prefs.formatOdometer(10000)}",
                progressText = prefs.formatOdometer(moto.odometerKm),
                isUnlocked = odo10kUnlocked,
                iconColor = if (odo10kUnlocked) ElectricCyan else MutedText
            ),
            RiderBadge(
                title = "SAFETY PREPARED",
                description = "Added ICE emergency contact & digital bike docs",
                progressText = "${contacts.size} ICE · ${docs.size} docs",
                isUnlocked = safetyReady,
                iconColor = if (safetyReady) SuccessGreen else MutedText
            )
        )
    }

    val unlockedCount = badges.count { it.isUnlocked }
    val rankTitle = when {
        unlockedCount >= 6 -> "Apex Rider"
        unlockedCount >= 4 -> "Master Tourer"
        unlockedCount >= 2 -> "Highway Explorer"
        else -> "Rookie Rider"
    }

    Scaffold(
        containerColor = MidnightNavy,
        topBar = {
            MotoTopBar(
                title = "Badges & Achievements",
                subtitle = "$rankTitle · $unlockedCount/${badges.size} Unlocked",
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
            Spacer(modifier = Modifier.height(10.dp))

            MotoPhotoBanner(
                imageRes = R.drawable.img_profile_rider,
                badgeText = "$unlockedCount of ${badges.size} Badges Unlocked",
                title = rankTitle,
                subtitle = "${moto.make} ${moto.model} · ${prefs.formatOdometer(moto.odometerKm)}",
                height = 150.dp,
                badgeIcon = Icons.Default.EmojiEvents
            )

            Spacer(modifier = Modifier.height(20.dp))
            MotoSectionHeader(title = "Live Achievement Progress")
            Spacer(modifier = Modifier.height(12.dp))

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                itemsIndexed(badges) { idx, badge ->
                    MotoCard(
                        borderColor = if (badge.isUnlocked) badge.iconColor.copy(alpha = 0.55f) else SubtleBorderColor,
                        modifier = Modifier
                            .height(180.dp)
                            .moto3DEntrance(delayMillis = (idx.coerceAtMost(6) * 60), initialRotationX = 12f)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .then(
                                        if (badge.isUnlocked) Modifier.moto3DFloatSpin(maxTiltY = 8f, maxTiltX = 4f)
                                        else Modifier
                                    )
                                    .clip(CircleShape)
                                    .background(DarkGraphite)
                                    .border(
                                        1.2.dp,
                                        badge.iconColor.copy(alpha = if (badge.isUnlocked) 0.75f else 0.35f),
                                        CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (badge.isUnlocked) Icons.Default.MilitaryTech else Icons.Default.Star,
                                    contentDescription = badge.title,
                                    tint = badge.iconColor,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(badge.title, color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(badge.progressText, color = TextSecondary, fontSize = 10.sp, textAlign = TextAlign.Center)
                            Spacer(modifier = Modifier.height(6.dp))
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (badge.isUnlocked) SuccessSurfaceBg else DarkGraphite,
                                border = BorderStroke(
                                    1.dp,
                                    if (badge.isUnlocked) SuccessGreen.copy(alpha = 0.5f) else SubtleBorderColor
                                )
                            ) {
                                Text(
                                    text = if (badge.isUnlocked) "UNLOCKED ✓" else "IN PROGRESS",
                                    color = if (badge.isUnlocked) SuccessGreen else MutedText,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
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
