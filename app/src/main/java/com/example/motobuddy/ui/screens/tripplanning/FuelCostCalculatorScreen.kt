package com.example.motobuddy.ui.screens.tripplanning

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.motobuddy.R
import com.example.motobuddy.data.mechanic.SmartGarageIntelligence
import com.example.motobuddy.data.model.FuelEntry
import com.example.motobuddy.data.repository.MotoRepository
import com.example.motobuddy.navigation.Screen
import com.example.motobuddy.ui.components.MotoCard
import com.example.motobuddy.ui.components.MotoPhotoBanner
import com.example.motobuddy.ui.components.MotoSectionHeader
import com.example.motobuddy.ui.components.MotoStatTile
import com.example.motobuddy.ui.components.MotoStatusCard
import com.example.motobuddy.ui.components.MotoTextField
import com.example.motobuddy.ui.components.MotoTopBar
import com.example.motobuddy.ui.theme.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun FuelCostCalculatorScreen(navController: NavController) {
    val context = LocalContext.current
    val repository = remember { MotoRepository(context) }
    val coroutineScope = rememberCoroutineScope()

    val motorcycle = remember { repository.getMotorcycle() }
    var distance by remember { mutableStateOf("") }
    var mileage by remember(motorcycle) {
        mutableStateOf(String.format(Locale.US, "%.1f", repository.getAverageMileageKmL()))
    }
    var fuelPrice by remember {
        val latest = repository.getLatestFuelPrice()
        mutableStateOf(if (latest > 0.0) String.format(Locale.US, "%.1f", latest) else "")
    }
    var isRoundTrip by remember { mutableStateOf(false) }

    val fuelLogs = remember { mutableStateListOf<FuelEntry>() }
    var showAddFuelDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        coroutineScope.launch {
            val remoteResult = repository.fetchFuelEntriesRemote()
            fuelLogs.clear()
            fuelLogs.addAll(remoteResult.getOrDefault(repository.getFuelEntries()))
        }
    }

    val effectiveDistance = remember(distance, isRoundTrip) {
        val d = distance.toDoubleOrNull() ?: 0.0
        if (isRoundTrip) d * 2 else d
    }

    val fuelLitersRequired = remember(effectiveDistance, mileage) {
        val m = mileage.toDoubleOrNull() ?: 0.0
        if (m > 0) effectiveDistance / m else 0.0
    }

    val estimatedCost = remember(fuelLitersRequired, fuelPrice) {
        val p = fuelPrice.toDoubleOrNull() ?: 0.0
        fuelLitersRequired * p
    }

    val averageMileage = remember(fuelLogs.toList()) {
        repository.calculateAverageMileage(fuelLogs)
    }

    val totalSpent = remember(fuelLogs.toList()) {
        fuelLogs.sumOf { it.totalCost }
    }

    val anomalyReport = remember(fuelLogs.toList(), motorcycle) {
        SmartGarageIntelligence.analyzeFuelEconomy(fuelLogs, motorcycle)
    }

    Scaffold(
        containerColor = MidnightNavy,
        topBar = {
            MotoTopBar(
                title = "Fuel Cost & Refuel Log",
                subtitle = "${motorcycle.displayTitle()} · Economy & Expense",
                onBackClick = { navController.popBackStack() },
                actions = {
                    IconButton(onClick = { showAddFuelDialog = true }) {
                        Icon(imageVector = Icons.Default.Add, contentDescription = "Add Log", tint = VibrantOrange)
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .imePadding()
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            MotoPhotoBanner(
                imageRes = R.drawable.img_fuel_refuel,
                badgeText = "Fuel Management",
                title = "Fuel & Mileage Tracker",
                subtitle = "Calculate trip fuel budgets & log every tank refill",
                height = 160.dp,
                badgeIcon = Icons.Default.LocalGasStation
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Quick Refuel Stats Summary
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MotoStatTile(
                    label = "Avg Mileage",
                    value = if (averageMileage > 0.0) String.format(Locale.US, "%.1f km/L", averageMileage) else "-- km/L",
                    icon = Icons.Default.Speed,
                    accentColor = ElectricCyan,
                    valueColor = TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                MotoStatTile(
                    label = "Total Spent",
                    value = String.format(Locale.US, "₹%.0f", totalSpent),
                    icon = Icons.Default.LocalGasStation,
                    accentColor = VibrantOrange,
                    valueColor = VibrantOrange,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // AI Fuel Economy Anomaly Monitor Card
            val anomalyColor = if (anomalyReport.hasAnomaly) ErrorRed else SuccessGreen
            MotoCard(borderColor = anomalyColor.copy(alpha = 0.55f)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (anomalyReport.hasAnomaly) Icons.Default.Warning else Icons.Default.CheckCircle,
                            contentDescription = "Fuel AI",
                            tint = anomalyColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (anomalyReport.hasAnomaly) "AI MILEAGE ANOMALY DETECTED (-${anomalyReport.dropPercent}%)" else "AI FUEL ECONOMY MONITOR",
                            color = anomalyColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.8.sp
                        )
                    }
                    Text(
                        text = anomalyReport.summary,
                        color = TextPrimary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                    if (anomalyReport.hasAnomaly) {
                        OutlinedButton(
                            onClick = {
                                if (anomalyReport.suggestedSymptomPrompt.isNotBlank()) {
                                    navController.currentBackStackEntry?.savedStateHandle?.set(
                                        "pending_mechanic_prompt",
                                        anomalyReport.suggestedSymptomPrompt
                                    )
                                }
                                navController.navigate(Screen.MechanicAssistant.route)
                            },
                            border = BorderStroke(1.dp, VibrantOrange),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.SmartToy, null, tint = VibrantOrange, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Troubleshoot Drop in AI Mechanic", color = VibrantOrange, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            MotoCard {
                MotoSectionHeader(title = "Trip Fuel Estimator")
                Spacer(modifier = Modifier.height(14.dp))

                MotoTextField(
                    value = distance,
                    onValueChange = { distance = it },
                    label = "One-Way Distance (km)",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                Spacer(modifier = Modifier.height(12.dp))
                MotoTextField(
                    value = mileage,
                    onValueChange = { mileage = it },
                    label = "Motorcycle Mileage (km/L)",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                Spacer(modifier = Modifier.height(12.dp))
                MotoTextField(
                    value = fuelPrice,
                    onValueChange = { fuelPrice = it },
                    label = "Fuel Price (per Liter in ₹)",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(DarkGraphite)
                        .border(1.dp, SubtleBorderColor, RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Round Trip (Return)", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text("Doubles the effective distance", color = TextSecondary, fontSize = 11.sp)
                    }
                    Switch(
                        checked = isRoundTrip,
                        onCheckedChange = { isRoundTrip = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = MidnightNavy, checkedTrackColor = VibrantOrange)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Result Card
            MotoCard(borderColor = VibrantOrange.copy(alpha = 0.5f)) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(imageVector = Icons.Default.LocalGasStation, contentDescription = "Fuel", tint = VibrantOrange, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("ESTIMATED TRIP EXPENSE", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MotoStatTile(
                            label = "Total Distance",
                            value = "${effectiveDistance.toInt()} km",
                            modifier = Modifier.weight(1f)
                        )
                        MotoStatTile(
                            label = "Liters Needed",
                            value = String.format(Locale.US, "%.1f L", fuelLitersRequired),
                            valueColor = ElectricCyan,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider(color = DividerBorderColor)
                    Spacer(modifier = Modifier.height(14.dp))

                    Text("Total Fuel Expense", color = TextSecondary, fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = String.format(Locale.US, "₹%.2f", estimatedCost),
                        color = VibrantOrange,
                        fontSize = 34.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            MotoSectionHeader(
                title = "Refuel Log History",
                actionText = "+ Add Refuel Log",
                onActionClick = { showAddFuelDialog = true }
            )

            Spacer(modifier = Modifier.height(12.dp))

            if (fuelLogs.isEmpty()) {
                MotoStatusCard(
                    icon = Icons.Default.LocalGasStation,
                    title = "No Refuel Logs Yet",
                    message = "Tap '+ Add Refuel Log' to start tracking your fuel economy and spending.",
                    actionLabel = "Add Refuel Log",
                    onActionClick = { showAddFuelDialog = true }
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    fuelLogs.forEach { entry ->
                        MotoCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${entry.liters} Liters @ ₹${entry.pricePerLiter}/L", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text("Odometer: ${entry.odometerKm} km · ${entry.date}", color = TextSecondary, fontSize = 12.sp)
                                    if (entry.notes.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Text(entry.notes, color = ElectricCyan, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("₹${entry.totalCost.toInt()}", color = VibrantOrange, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    IconButton(
                                        onClick = {
                                            repository.deleteFuelEntry(entry.id)
                                            fuelLogs.remove(entry)
                                        },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(imageVector = Icons.Default.Delete, contentDescription = "Delete", tint = MutedText, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }

    if (showAddFuelDialog) {
        var logOdometer by remember(motorcycle.odometerKm) {
            mutableStateOf(if (motorcycle.odometerKm > 0) motorcycle.odometerKm.toString() else "")
        }
        var logLiters by remember { mutableStateOf("") }
        var logPrice by remember {
            val latest = repository.getLatestFuelPrice()
            mutableStateOf(if (latest > 0.0) String.format(Locale.US, "%.1f", latest) else "")
        }
        var logNotes by remember { mutableStateOf("Full tank") }

        AlertDialog(
            onDismissRequest = { showAddFuelDialog = false },
            containerColor = CardBackground,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Log Refuel Entry", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    MotoTextField(
                        value = logOdometer,
                        onValueChange = { logOdometer = it.filter { ch -> ch.isDigit() } },
                        label = "Odometer (km)",
                        placeholder = "e.g. 4500",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    MotoTextField(
                        value = logLiters,
                        onValueChange = { logLiters = it },
                        label = "Liters Refueled",
                        placeholder = "e.g. 9.5",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    MotoTextField(
                        value = logPrice,
                        onValueChange = { logPrice = it },
                        label = "Price per Liter (₹)",
                        placeholder = "e.g. 104.5",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    MotoTextField(
                        value = logNotes,
                        onValueChange = { logNotes = it },
                        label = "Notes / Location"
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val odo = logOdometer.toIntOrNull() ?: motorcycle.odometerKm
                        val lit = logLiters.toDoubleOrNull() ?: 0.0
                        val pr = logPrice.toDoubleOrNull() ?: 0.0
                        if (lit > 0.0 && pr > 0.0) {
                            val total = lit * pr
                            val dateStr = SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date())

                            val entry = FuelEntry(
                                date = dateStr,
                                odometerKm = odo,
                                liters = lit,
                                pricePerLiter = pr,
                                totalCost = total,
                                notes = logNotes
                            )
                            repository.addFuelEntry(entry)
                            fuelLogs.add(0, entry)
                            showAddFuelDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = VibrantOrange),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Save Log", color = MidnightNavy, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddFuelDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}
