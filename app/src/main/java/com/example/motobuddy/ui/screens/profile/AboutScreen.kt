package com.example.motobuddy.ui.screens.profile

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsBike
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.motobuddy.R
import com.example.motobuddy.ui.components.MotoCard
import com.example.motobuddy.ui.components.MotoPhotoBanner
import com.example.motobuddy.ui.components.MotoSectionHeader
import com.example.motobuddy.ui.components.MotoTopBar
import com.example.motobuddy.ui.theme.*

@Composable
fun AboutScreen(navController: NavController) {
    Scaffold(
        containerColor = MidnightNavy,
        topBar = {
            MotoTopBar(
                title = "About MotoBuddy",
                subtitle = "Version 1.0",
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
                imageRes = R.drawable.img_hero_adventure_ride,
                badgeText = "Version 1.0",
                title = "MotoBuddy",
                subtitle = "Your Ultimate Motorcycle Companion",
                height = 175.dp,
                badgeIcon = Icons.AutoMirrored.Filled.DirectionsBike
            )

            Spacer(modifier = Modifier.height(20.dp))

            MotoCard {
                MotoSectionHeader(title = "Tech Stack & Architecture")
                Spacer(modifier = Modifier.height(14.dp))
                val items = listOf(
                    "Kotlin & Jetpack Compose UI",
                    "MVVM Architecture + Retrofit 2",
                    "OpenStreetMap & OSRM Routing Engine",
                    "PHP REST API + MySQL Database",
                    "AI Diagnostic Mechanic Engine"
                )
                items.forEach { line ->
                    Row(
                        modifier = Modifier.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("•", color = VibrantOrange, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(line, color = TextPrimary, fontSize = 13.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "Built for passionate motorcyclists to plan rides, calculate fuel, track maintenance, and ride safely together.",
                color = TextSecondary,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}
