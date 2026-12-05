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
import com.example.motobuddy.data.mechanic.BikeSpecsCatalog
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
    val spec = remember(motorcycle) { BikeSpecsCatalog.findSpec(motorcycle.make, motorcycle.model) }
    val economy = remember(motorcycle) { BikeSpecsCatalog.findEconomy(motorcycle.make, motorcycle.model) }
    val chainForecast = forecasts.firstOrNull { it.componentName.contains("Chain") }
    val oilForecast = forecasts.firstOrNull { it.componentName.contains("Oil") }
    val brakeForecast = forecasts.firstOrNull { it.componentName.contains("Brake") }
    val airForecast = forecasts.firstOrNull { it.componentName.contains("Air") }

    val chainRemainingKm = chainForecast?.remainingKm
    val isChainDueSoon = chainForecast?.isWarning == true
    val oilRemainingKm = oilForecast?.remainingKm
    val isOilDueSoon = oilForecast?.isWarning == true
    val airFilterRemainingKm = airForecast?.remainingKm
    val brakeFluidRemainingKm = brakeForecast?.remainingKm
    val hasAnyBillForecast = forecasts.any { it.hasBillBasis }

    val dueCount = listOf(isChainDueSoon, isOilDueSoon).count { it }
    val overallStatusText = when {
        !hasAnyBillForecast -> "Odometer: $odo km · UPLOAD SERVICE BILL IN GARAGE"
        dueCount == 0 -> "Odometer: $odo km · BILL-TRACKED INTERVALS HEALTHY"
        else -> "Odometer: $odo km · $dueCount SERVICE ITEM(S) DUE SOON"
    }

    val lastLog = maintenanceRecords.firstOrNull()

    Scaffold(
        containerColor = MidnightNavy,
        topBar = {
            MotoTopBar(
                title = "Vehicle Health & Diagnostics",
                subtitle = motorcycle.displayTitle(),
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
                badgeText = when {
                    !hasAnyBillForecast -> "Awaiting Bill"
                    dueCount == 0 -> "System Health OK"
                    else -> "Service Attention"
                },
                title = motorcycle.displayTitle(),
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
                detail = if (chainRemainingKm != null) {
                    "Slack ${spec.chainSlackMm} · Next service in $chainRemainingKm km"
                } else {
                    "Slack ${spec.chainSlackMm} · Upload bill in Garage to track"
                },
                status = when {
                    chainRemainingKm == null -> "NO BILL"
                    isChainDueSoon -> "DUE SOON"
                    else -> "OK"
                },
                statusColor = when {
                    chainRemainingKm == null -> TextSecondary
                    isChainDueSoon -> WarningYellow
                    else -> SuccessGreen
                },
                iconTint = VibrantOrange
            )
            Spacer(modifier = Modifier.height(10.dp))

            DiagnosticMetricRow(
                icon = Icons.Default.OilBarrel,
                title = "Engine Oil & Filter",
                detail = if (oilRemainingKm != null) {
                    "${spec.engineOilGrade.substringBefore(" JASO")} (${spec.oilIntervalKm} km cycle) · Next in $oilRemainingKm km"
                } else {
                    "${spec.engineOilGrade.substringBefore(" JASO")} (${spec.oilIntervalKm} km cycle) · Upload bill to track"
                },
                status = when {
                    oilRemainingKm == null -> "NO BILL"
                    isOilDueSoon -> "DUE SOON"
                    else -> "OPTIMAL"
                },
                statusColor = when {
                    oilRemainingKm == null -> TextSecondary
                    isOilDueSoon -> ErrorRed
                    else -> SuccessGreen
                },
                iconTint = ElectricCyan
            )
            Spacer(modifier = Modifier.height(10.dp))

            val mileageStr = if (avgMileage > 0.0) {
                String.format(Locale.US, "Avg %.1f km/L (%d refuels)", avgMileage, fuelEntries.size)
            } else {
                String.format(Locale.US, "Spec ~%.0f km/L (log 2+ refuels)", economy.first)
            }
            val airStr = if (airFilterRemainingKm != null) {
                "Air filter due in $airFilterRemainingKm km"
            } else {
                "Upload air filter bill"
            }
            val intakeGood = fuelEntries.size < 2 || avgMileage >= economy.first * 0.8
            DiagnosticMetricRow(
                icon = Icons.Default.LocalGasStation,
                title = "Fuel & Air Intake Efficiency",
                detail = "$mileageStr · $airStr",
                status = when {
                    fuelEntries.size < 2 -> "SPEC EST"
                    intakeGood -> "GOOD"
                    else -> "CHECK AIR"
                },
                statusColor = if (intakeGood) SuccessGreen else WarningYellow,
                iconTint = VibrantOrange
            )
            Spacer(modifier = Modifier.height(10.dp))

            DiagnosticMetricRow(
                icon = Icons.Default.BatteryChargingFull,
                title = "Brakes, Hydraulics & Electricals",
                detail = if (brakeFluidRemainingKm != null) {
                    "${spec.brakeFluidType} · Service in $brakeFluidRemainingKm km · 12.6V static / 14.2V charge"
                } else {
                    "${spec.brakeFluidType} · Upload brake bill · 12.6V static / 14.2V charge"
                },
                status = if (brakeFluidRemainingKm != null) "TRACKED" else "NO BILL",
                statusColor = if (brakeFluidRemainingKm != null) ElectricCyan else TextSecondary,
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
            onSendToMechanic = { res ->
                showAcousticScanner = false
                navController.currentBackStackEntry?.savedStateHandle?.set(
                    "pending_mechanic_prompt",
                    res.toMechanicPrompt()
                )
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
