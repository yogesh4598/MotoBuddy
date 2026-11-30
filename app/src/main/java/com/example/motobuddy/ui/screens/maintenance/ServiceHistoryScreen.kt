package com.example.motobuddy.ui.screens.maintenance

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
import com.example.motobuddy.data.model.MaintenanceRecord
import com.example.motobuddy.data.repository.MotoRepository
import com.example.motobuddy.ui.components.MotoCard
import com.example.motobuddy.ui.components.MotoPhotoBanner
import com.example.motobuddy.ui.components.MotoSectionHeader
import com.example.motobuddy.ui.components.MotoTextField
import com.example.motobuddy.ui.components.MotoTopBar
import com.example.motobuddy.ui.theme.*
import kotlinx.coroutines.launch

@Composable
fun ServiceHistoryScreen(navController: NavController) {
    val context = LocalContext.current
    val repository = remember { MotoRepository(context) }
    val coroutineScope = rememberCoroutineScope()

    val maintenanceLogs = remember { mutableStateListOf<MaintenanceRecord>() }
    var showAddLogDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        coroutineScope.launch {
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
                MotoSectionHeader(title = "Maintenance & Repair Records")
            }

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
                                    .border(1.dp, VibrantOrange.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(imageVector = Icons.Default.Build, contentDescription = "Log", tint = VibrantOrange, modifier = Modifier.size(20.dp))
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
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

            item { Spacer(modifier = Modifier.height(72.dp)) }
        }
    }

    if (showAddLogDialog) {
        var logTitle by remember { mutableStateOf("") }
        var logCategory by remember { mutableStateOf("Engine Oil") }
        var logNotes by remember { mutableStateOf("") }
        var logOdometer by remember { mutableStateOf("14250") }

        AlertDialog(
            onDismissRequest = { showAddLogDialog = false },
            containerColor = CardBackground,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Record Service / Repair", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    MotoTextField(
                        value = logTitle,
                        onValueChange = { logTitle = it },
                        label = "Service Description",
                        placeholder = "e.g. Engine Oil & Filter Replacement"
                    )
                    MotoTextField(
                        value = logCategory,
                        onValueChange = { logCategory = it },
                        label = "Category"
                    )
                    MotoTextField(
                        value = logOdometer,
                        onValueChange = { logOdometer = it },
                        label = "Odometer Reading (km)",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    MotoTextField(
                        value = logNotes,
                        onValueChange = { logNotes = it },
                        label = "Notes / Oil Grade"
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (logTitle.isNotBlank()) {
                            val odo = logOdometer.toIntOrNull() ?: 14250
                            val newRecord = MaintenanceRecord(
                                title = logTitle,
                                category = logCategory,
                                date = "Today",
                                odometerKm = odo,
                                notes = logNotes
                            )
                            repository.addMaintenanceRecord(newRecord)
                            maintenanceLogs.add(0, newRecord)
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
}
