package com.example.motobuddy.ui.screens.maintenance

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.motobuddy.R
import com.example.motobuddy.data.mechanic.ParsedServiceBill
import com.example.motobuddy.data.mechanic.ServiceBillOcrParser
import com.example.motobuddy.data.model.MaintenanceRecord
import com.example.motobuddy.data.repository.MotoRepository
import com.example.motobuddy.ui.components.MotoCard
import com.example.motobuddy.ui.components.MotoPhotoBanner
import com.example.motobuddy.ui.components.MotoSectionHeader
import com.example.motobuddy.ui.components.MotoStatusCard
import com.example.motobuddy.ui.components.MotoTextField
import com.example.motobuddy.ui.components.MotoTopBar
import com.example.motobuddy.ui.components.VerifyScannedBillDialog
import com.example.motobuddy.ui.theme.*
import kotlinx.coroutines.launch

@Composable
fun ServiceHistoryScreen(navController: NavController) {
    val context = LocalContext.current
    val repository = remember { MotoRepository(context) }
    val coroutineScope = rememberCoroutineScope()

    var motorcycle by remember { mutableStateOf(repository.getMotorcycle()) }
    val maintenanceLogs = remember { mutableStateListOf<MaintenanceRecord>() }
    var showAddLogDialog by remember { mutableStateOf(false) }
    var isScanningBill by remember { mutableStateOf(false) }
    var scannedBill by remember { mutableStateOf<ParsedServiceBill?>(null) }

    val billPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                isScanningBill = true
                val parsed = ServiceBillOcrParser.extractBillFromUri(
                    context = context,
                    uri = uri,
                    currentOdometer = motorcycle.odometerKm
                )
                isScanningBill = false
                scannedBill = parsed
            }
        }
    }

    LaunchedEffect(Unit) {
        coroutineScope.launch {
            motorcycle = repository.getMotorcycle()
            val remoteResult = repository.fetchMaintenanceRecordsRemote()
            maintenanceLogs.clear()
            maintenanceLogs.addAll(remoteResult.getOrDefault(repository.getMaintenanceRecords()))
        }
    }

    Scaffold(
        containerColor = MidnightNavy,
        topBar = {
            MotoTopBar(
                title = "Service History Log",
                subtitle = "${maintenanceLogs.size} Maintenance Records",
                onBackClick = { navController.popBackStack() },
                actions = {
                    IconButton(onClick = {
                        billPhotoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }) {
                        Icon(imageVector = Icons.Default.ReceiptLong, contentDescription = "Scan Bill", tint = WarningYellow)
                    }
                    IconButton(onClick = { showAddLogDialog = true }) {
                        Icon(imageVector = Icons.Default.Add, contentDescription = "Add Log", tint = VibrantOrange)
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddLogDialog = true },
                containerColor = VibrantOrange,
                contentColor = MidnightNavy,
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(imageVector = Icons.Default.Add, contentDescription = "Add Service Log")
            }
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
                    badgeText = "Service Logbook",
                    title = "Maintenance & Repairs",
                    subtitle = "Complete mechanical service history for your motorcycle",
                    height = 155.dp,
                    badgeIcon = Icons.Default.Build
                )
                Spacer(modifier = Modifier.height(16.dp))
                MotoSectionHeader(
                    title = "Maintenance & Repair Records",
                    actionText = "Upload Bill",
                    onActionClick = {
                        billPhotoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                )
            }

            if (maintenanceLogs.isEmpty()) {
                item {
                    MotoStatusCard(
                        icon = Icons.Default.ReceiptLong,
                        title = "No Service Bills Yet",
                        message = "Upload a photo of a previous workshop bill or upcoming due service slip to calculate real component lifespans for ${motorcycle.displayTitle()}.",
                        actionLabel = "Upload Service Bill",
                        onActionClick = {
                            billPhotoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    )
                }
            } else {
                items(maintenanceLogs) { log ->
                    MotoCard {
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
                                        .border(
                                            1.dp,
                                            if (log.isCompleted) VibrantOrange.copy(alpha = 0.45f) else WarningYellow.copy(alpha = 0.65f),
                                            RoundedCornerShape(12.dp)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Build,
                                        contentDescription = "Log",
                                        tint = if (log.isCompleted) VibrantOrange else WarningYellow,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = if (log.isCompleted) "COMPLETED BILL" else "UPCOMING DUE",
                                        color = if (log.isCompleted) SuccessGreen else WarningYellow,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.8.sp
                                    )
                                    Text(text = log.title, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(text = "${log.category} · ${log.date} · ${log.odometerKm} km", color = TextSecondary, fontSize = 12.sp)
                                    if (log.notes.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(text = log.notes, color = ElectricCyan, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                    }
                                }
                            }
                            IconButton(onClick = {
                                repository.deleteMaintenanceRecord(log.id)
                                maintenanceLogs.remove(log)
                            }) {
                                Icon(imageVector = Icons.Default.Delete, contentDescription = "Delete", tint = MutedText)
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(72.dp)) }
        }
    }

    if (showAddLogDialog) {
        var logTitle by remember { mutableStateOf("") }
        var logCategory by remember { mutableStateOf("Engine Oil") }
        var logNotes by remember { mutableStateOf("") }
        var isCompleted by remember { mutableStateOf(true) }
        var logOdometer by remember(motorcycle.odometerKm) {
            mutableStateOf(if (motorcycle.odometerKm > 0) motorcycle.odometerKm.toString() else "")
        }

        AlertDialog(
            onDismissRequest = { showAddLogDialog = false },
            containerColor = CardBackground,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Record Service / Bill", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = isCompleted,
                            onClick = { isCompleted = true },
                            label = { Text("Previous Bill", fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SuccessGreen.copy(alpha = 0.2f),
                                selectedLabelColor = SuccessGreen
                            )
                        )
                        FilterChip(
                            selected = !isCompleted,
                            onClick = { isCompleted = false },
                            label = { Text("Upcoming Due", fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = WarningYellow.copy(alpha = 0.2f),
                                selectedLabelColor = WarningYellow
                            )
                        )
                    }
                    MotoTextField(
                        value = logTitle,
                        onValueChange = { logTitle = it },
                        label = "Service Description",
                        placeholder = "e.g. Engine Oil & Filter Replacement"
                    )
                    MotoTextField(
                        value = logCategory,
                        onValueChange = { logCategory = it },
                        label = "Category (Oil / Chain / Brakes / Tyres)"
                    )
                    MotoTextField(
                        value = logOdometer,
                        onValueChange = { logOdometer = it.filter { ch -> ch.isDigit() } },
                        label = if (isCompleted) "Bill Odometer (km)" else "Next Due Odometer (km)",
                        placeholder = if (isCompleted) "Odo when serviced" else "Due at odometer km",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    MotoTextField(
                        value = logNotes,
                        onValueChange = { logNotes = it },
                        label = "Notes / Oil Grade / Total Cost"
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (logTitle.isNotBlank()) {
                            val odo = logOdometer.toIntOrNull() ?: motorcycle.odometerKm
                            val newRecord = MaintenanceRecord(
                                title = logTitle.trim(),
                                category = logCategory.ifBlank { "General Service" },
                                date = if (isCompleted) "Today" else "Scheduled",
                                odometerKm = odo,
                                notes = logNotes.trim(),
                                isCompleted = isCompleted
                            )
                            repository.addMaintenanceRecord(newRecord)
                            if (isCompleted && odo > motorcycle.odometerKm) {
                                val updatedBike = motorcycle.copy(odometerKm = odo)
                                repository.saveMotorcycle(updatedBike)
                                motorcycle = updatedBike
                            }
                            maintenanceLogs.clear()
                            maintenanceLogs.addAll(repository.getMaintenanceRecords())
                        }
                        showAddLogDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = VibrantOrange),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Add Record", color = MidnightNavy, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddLogDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }

    if (isScanningBill) {
        AlertDialog(
            onDismissRequest = {},
            containerColor = CardBackground,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Reading Service Invoice...", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(color = VibrantOrange, modifier = Modifier.size(28.dp))
                    Spacer(modifier = Modifier.width(14.dp))
                    Text("Extracting workshop parts, odometer & bill type with ML Kit OCR...", color = TextSecondary, fontSize = 13.sp)
                }
            },
            confirmButton = {}
        )
    }

    scannedBill?.let { bill ->
        VerifyScannedBillDialog(
            bill = bill,
            currentBikeOdometer = motorcycle.odometerKm,
            onSaveRecords = { recordsToAdd, newBikeOdo ->
                repository.addMaintenanceRecords(recordsToAdd)
                if (newBikeOdo != null && newBikeOdo > motorcycle.odometerKm) {
                    val updated = motorcycle.copy(odometerKm = newBikeOdo)
                    repository.saveMotorcycle(updated)
                    motorcycle = updated
                }
                maintenanceLogs.clear()
                maintenanceLogs.addAll(repository.getMaintenanceRecords())
                scannedBill = null
            },
            onDismiss = { scannedBill = null }
        )
    }
}
