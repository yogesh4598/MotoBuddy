package com.example.motobuddy.ui.screens.maintenance

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.OilBarrel
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.motobuddy.R
import com.example.motobuddy.data.mechanic.SmartGarageIntelligence
import com.example.motobuddy.data.repository.MotoRepository
import com.example.motobuddy.navigation.Screen
import com.example.motobuddy.ui.components.AcousticScannerDialog
import com.example.motobuddy.ui.components.MotoCard
import com.example.motobuddy.ui.components.MotoPhotoBanner
import com.example.motobuddy.ui.components.MotoPrimaryButton
import com.example.motobuddy.ui.components.MotoSecondaryButton
import com.example.motobuddy.ui.components.MotoSectionHeader
import com.example.motobuddy.ui.components.MotoTopBar
import com.example.motobuddy.ui.theme.*
import java.util.Locale

@Composable
fun BikeDiagnosticsScreen(navController: NavController) {
    val context = LocalContext.current
    val repository = remember { MotoRepository(context) }
    val motorcycle = remember { repository.getMotorcycle() }
    val maintenanceRecords = remember { repository.getMaintenanceRecords() }
    val fuelEntries = remember { repository.getFuelEntries() }
    val avgMileage = remember(fuelEntries) { repository.calculateAverageMileage(fuelEntries) }
    val forecasts = remember(motorcycle, maintenanceRecords) {
        SmartGarageIntelligence.forecastComponentHealth(motorcycle, maintenanceRecords)
    }
    var showAcousticScanner by remember { mutableStateOf(false) }

    val odo = motorcycle.odometerKm
    val chainForecast = forecasts.firstOrNull { it.componentName.contains("Chain") }
    val oilForecast = forecasts.firstOrNull { it.componentName.contains("Oil") }
    val brakeForecast = forecasts.firstOrNull { it.componentName.contains("Brake") }
    val airForecast = forecasts.firstOrNull { it.componentName.contains("Air") }

    val chainRemainingKm = chainForecast?.remainingKm ?: (500 - (odo % 500))
    val isChainDueSoon = chainForecast?.isWarning ?: ((odo % 500) > 400)
    val oilRemainingKm = oilForecast?.remainingKm ?: (3500 - (odo % 3500))
    val isOilDueSoon = oilForecast?.isWarning ?: ((odo % 3500) > 3100)
    val airFilterRemainingKm = airForecast?.remainingKm ?: (5000 - (odo % 5000))
    val brakeFluidRemainingKm = brakeForecast?.remainingKm ?: (6000 - (odo % 6000))

    val dueCount = listOf(isChainDueSoon, isOilDueSoon).count { it }
    val overallStatusText = if (dueCount == 0) {
        "Odometer: $odo km · ALL INTERVALS HEALTHY"
    } else {
        "Odometer: $odo km · $dueCount SERVICE ITEM(S) DUE SOON"
    }

    val lastLog = maintenanceRecords.firstOrNull()

    Scaffold(
        containerColor = MidnightNavy,
        topBar = {
            MotoTopBar(
                title = "Vehicle Health & Diagnostics",
                subtitle = "${motorcycle.make} ${motorcycle.model}",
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
                imageRes = R.drawable.img_ai_mechanic_engine,
                badgeText = if (dueCount == 0) "System Health OK" else "Service Attention",
                title = "${motorcycle.make} ${motorcycle.model}",
                subtitle = overallStatusText,
                height = 170.dp,
                badgeIcon = Icons.Default.Build,
                accentColor = if (dueCount == 0) SuccessGreen else WarningYellow
            )

            Spacer(modifier = Modifier.height(22.dp))
            MotoSectionHeader(title = "Live Computed Subsystem Diagnostics")
            Spacer(modifier = Modifier.height(12.dp))

            DiagnosticMetricRow(
                icon = Icons.Default.Build,
                title = "Drive Chain & Sprockets",
                detail = "500 km lube cycle · Next check in $chainRemainingKm km",
                status = if (isChainDueSoon) "DUE SOON" else "OK",
                statusColor = if (isChainDueSoon) WarningYellow else SuccessGreen,
                iconTint = VibrantOrange
            )
            Spacer(modifier = Modifier.height(10.dp))

            DiagnosticMetricRow(
                icon = Icons.Default.OilBarrel,
                title = "Engine Oil & Filter",
                detail = "3,000 km service cycle · Next change in $oilRemainingKm km",
                status = if (isOilDueSoon) "DUE SOON" else "OPTIMAL",
                statusColor = if (isOilDueSoon) ErrorRed else SuccessGreen,
                iconTint = ElectricCyan
            )
            Spacer(modifier = Modifier.height(10.dp))

            DiagnosticMetricRow(
                icon = Icons.Default.LocalGasStation,
                title = "Fuel & Air Intake Efficiency",
                detail = String.format(Locale.US, "Avg %.1f km/L (%d refuels) · Air filter due in %d km", avgMileage, fuelEntries.size, airFilterRemainingKm),
                status = if (avgMileage >= 25.0) "GOOD" else "CHECK AIR",
                statusColor = if (avgMileage >= 25.0) SuccessGreen else WarningYellow,
                iconTint = VibrantOrange
            )
            Spacer(modifier = Modifier.height(10.dp))

            DiagnosticMetricRow(
                icon = Icons.Default.BatteryChargingFull,
                title = "Brakes, Hydraulics & Electricals",
                detail = "Brake flush due in $brakeFluidRemainingKm km · Target 12.6V static / 14.2V charge",
                status = "TRACKED",
                statusColor = ElectricCyan,
                iconTint = ElectricCyan
            )

            if (lastLog != null) {
                Spacer(modifier = Modifier.height(16.dp))
                MotoCard {
                    Text(
                        text = "LATEST RECORDED SERVICE",
                        color = VibrantOrange,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${lastLog.title} (${lastLog.category})",
                        color = TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Logged at ${lastLog.odometerKm} km on ${lastLog.date}",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            MotoPrimaryButton(
                text = "Listen to Engine (Acoustic AI)",
                icon = Icons.Default.GraphicEq,
                onClick = { showAcousticScanner = true }
            )

            Spacer(modifier = Modifier.height(10.dp))

            MotoSecondaryButton(
                text = "Open AI Diagnostic Assistant",
                icon = Icons.Default.SmartToy,
                accentColor = VibrantOrange,
                onClick = { navController.navigate(Screen.MechanicAssistant.route) }
            )

            Spacer(modifier = Modifier.height(10.dp))

            MotoSecondaryButton(
                text = "View Full Service Schedule",
                icon = Icons.Default.Schedule,
                accentColor = ElectricCyan,
                onClick = { navController.navigate(Screen.MaintenanceSchedule.route) }
            )

            Spacer(modifier = Modifier.height(32.dp))
        }
    }

    if (showAcousticScanner) {
        AcousticScannerDialog(
            motoModel = "${motorcycle.make} ${motorcycle.model}",
            onDismiss = { showAcousticScanner = false },
            onSendToMechanic = {
                showAcousticScanner = false
                navController.navigate(Screen.MechanicAssistant.route)
            }
        )
    }
}

@Composable
private fun DiagnosticMetricRow(
    icon: ImageVector,
    title: String,
    detail: String,
    status: String,
    statusColor: Color,
    iconTint: Color
) {
    MotoCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(DarkGraphite)
                    .border(1.dp, iconTint.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = title, tint = iconTint, modifier = Modifier.size(22.dp))
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Spacer(modifier = Modifier.height(2.dp))
                Text(detail, color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(50),
                color = DarkGraphite,
                border = BorderStroke(1.dp, statusColor.copy(alpha = 0.6f))
            ) {
                Text(
                    text = status,
                    color = statusColor,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}
