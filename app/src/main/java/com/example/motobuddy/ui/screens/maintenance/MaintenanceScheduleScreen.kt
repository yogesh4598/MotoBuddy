package com.example.motobuddy.ui.screens.maintenance

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.motobuddy.R
import com.example.motobuddy.data.mechanic.SmartGarageIntelligence
import com.example.motobuddy.data.repository.MotoRepository
import com.example.motobuddy.ui.components.MotoCard
import com.example.motobuddy.ui.components.MotoPhotoBanner
import com.example.motobuddy.ui.components.MotoSectionHeader
import com.example.motobuddy.ui.components.MotoTopBar
import com.example.motobuddy.ui.theme.*

@Composable
fun MaintenanceScheduleScreen(navController: NavController) {
    val context = LocalContext.current
    val repository = remember { MotoRepository(context) }
    val motorcycle = remember { repository.getMotorcycle() }
    val records = remember { repository.getMaintenanceRecords() }
    val prefs = remember { repository.getPreferences() }

    val forecasts = remember(motorcycle, records) {
        SmartGarageIntelligence.forecastComponentHealth(motorcycle, records)
    }

    Scaffold(
        containerColor = MidnightNavy,
        topBar = {
            MotoTopBar(
                title = "Service Schedule",
                subtitle = "Active Odometer: ${prefs.formatOdometer(motorcycle.odometerKm)}",
                onBackClick = { navController.popBackStack() }
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Spacer(modifier = Modifier.height(6.dp))
                MotoPhotoBanner(
                    imageRes = R.drawable.img_maintenance_service,
                    badgeText = "Workshop Schedule",
                    title = motorcycle.displayTitle(),
                    subtitle = "Odometer: ${prefs.formatOdometer(motorcycle.odometerKm)} · ${records.size} bill(s) logged",
                    height = 160.dp,
                    badgeIcon = Icons.Default.Build
                )
                Spacer(modifier = Modifier.height(16.dp))
                MotoSectionHeader(title = "Bill-Calculated Service Intervals")
            }

            items(forecasts) { item ->
                val statusColor = when {
                    !item.hasBillBasis -> TextSecondary
                    (item.healthPercent ?: 100) <= 15 -> ErrorRed
                    item.isWarning -> WarningYellow
                    else -> SuccessGreen
                }
                MotoCard(borderColor = if (item.isWarning && item.hasBillBasis) statusColor.copy(alpha = 0.55f) else DividerBorderColor) {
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
                                    .border(1.dp, statusColor.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (item.isWarning && item.hasBillBasis) Icons.Default.Warning else Icons.Default.CheckCircle,
                                    contentDescription = "Status",
                                    tint = statusColor,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(item.componentName, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = if (item.hasBillBasis && item.healthPercent != null) {
                                        "${item.statusLabel} · ${item.healthPercent}% (${item.basisDescription})"
                                    } else {
                                        item.basisDescription
                                    },
                                    color = TextSecondary,
                                    fontSize = 12.sp
                                )
                                if (item.specHint.isNotBlank()) {
                                    Text(item.specHint, color = ElectricCyan, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (item.isWarning && item.hasBillBasis) ErrorSurfaceBg else DarkGraphite,
                            border = BorderStroke(
                                1.dp,
                                if (item.isWarning && item.hasBillBasis) statusColor.copy(alpha = 0.6f)
                                else if (item.hasBillBasis) ElectricCyan.copy(alpha = 0.45f)
                                else DividerBorderColor
                            )
                        ) {
                            val pillText = when {
                                !item.hasBillBasis || item.remainingKm == null -> "NO BILL"
                                item.remainingKm == 0 -> "DUE NOW"
                                else -> "in ${prefs.formatOdometer(item.remainingKm)}"
                            }
                            Text(
                                text = pillText,
                                color = if (!item.hasBillBasis) TextSecondary else if (item.isWarning) statusColor else ElectricCyan,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(32.dp)) }
        }
    }
}
