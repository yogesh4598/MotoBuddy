package com.example.motobuddy.ui.screens.maintenance

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.example.motobuddy.ui.components.MotoTopBar
import com.example.motobuddy.ui.theme.*

@Composable
fun RepairShopDetailsScreen(navController: NavController) {
    val context = LocalContext.current

    fun callShop(phone: String) {
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))
        context.startActivity(intent)
    }

    fun navigateToShop(address: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=${Uri.encode(address)}"))
        context.startActivity(Intent.createChooser(intent, "Navigate to Repair Shop with:"))
    }

    Scaffold(
        containerColor = MidnightNavy,
        topBar = {
            MotoTopBar(
                title = "Service Shop Details",
                subtitle = "Authorized Motorcycle Workshop",
                onBackClick = { navController.popBackStack() }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            MotoPhotoBanner(
                imageRes = R.drawable.img_repair_workshop,
                badgeText = "4.8 ★ (124 Reviews)",
                title = "Apex Pro Motorcycle Service Center",
                subtitle = "Open Mon-Sat: 09:00 AM - 08:00 PM · 2.4 km away",
                height = 185.dp,
                badgeIcon = Icons.Default.Star,
                accentColor = WarningYellow
            )

            Spacer(modifier = Modifier.height(16.dp))

            MotoCard(borderColor = DividerBorderColor) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = Icons.Default.LocationOn, contentDescription = "Address", tint = ElectricCyan, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text("LOCATION", color = TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        Text("Shop #12, Highway Service Road, Kothrud, Pune", color = TextPrimary, fontSize = 13.sp)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = SubtleBorderColor)
                Spacer(modifier = Modifier.height(14.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = Icons.Default.Call, contentDescription = "Phone", tint = VibrantOrange, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text("CONTACT PHONE", color = TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        Text("+91 98765 43210", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
            MotoSectionHeader(title = "Services Available")
            Spacer(modifier = Modifier.height(12.dp))

            val services = listOf(
                "Synthetic Engine Oil & Filter Replacement",
                "Chain Lube, Cleaning & Slack Adjustment",
                "Brake Pad Flush & Disc Alignment",
                "Full Carburetor / Fuel Injector Cleaning",
                "Emergency Roadside Breakdown Pickup"
            )

            MotoCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    services.forEach { service ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(imageVector = Icons.Default.Build, contentDescription = "Service", tint = VibrantOrange, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(service, color = TextPrimary, fontSize = 13.sp)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            MotoPrimaryButton(
                text = "Call Service Shop Now",
                icon = Icons.Default.Call,
                onClick = { callShop("+919876543210") }
            )

            Spacer(modifier = Modifier.height(12.dp))

            MotoSecondaryButton(
                text = "Navigate To Shop",
                icon = Icons.Default.Navigation,
                accentColor = ElectricCyan,
                onClick = { navigateToShop("Kothrud Pune") }
            )

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}
