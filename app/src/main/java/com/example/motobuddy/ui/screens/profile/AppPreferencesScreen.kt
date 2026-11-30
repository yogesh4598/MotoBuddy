package com.example.motobuddy.ui.screens.profile

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.motobuddy.data.model.RiderPreferences
import com.example.motobuddy.data.remote.ApiConstants
import com.example.motobuddy.data.repository.MotoRepository
import com.example.motobuddy.ui.components.MotoCard
import com.example.motobuddy.ui.components.MotoPrimaryButton
import com.example.motobuddy.ui.components.MotoSecondaryButton
import com.example.motobuddy.ui.components.MotoSectionHeader
import com.example.motobuddy.ui.components.MotoTextField
import com.example.motobuddy.ui.components.MotoTopBar
import com.example.motobuddy.ui.theme.*
import kotlinx.coroutines.launch

@Composable
fun AppPreferencesScreen(navController: NavController) {
    val context = LocalContext.current
    val repository = remember { MotoRepository(context) }
    val coroutineScope = rememberCoroutineScope()
    var prefs by remember { mutableStateOf(repository.getPreferences()) }
    var serverHostInput by remember { mutableStateOf("") }
    var activeHostLabel by remember { mutableStateOf(ApiConstants.getConfiguredHostDisplay(context)) }
    var syncStatus by remember { mutableStateOf<String?>(null) }
    var isSyncing by remember { mutableStateOf(false) }

    fun updatePrefs(next: RiderPreferences) {
        prefs = next
        repository.savePreferences(next)
    }

    Scaffold(
        containerColor = MidnightNavy,
        topBar = {
            MotoTopBar(
                title = "App Preferences",
                subtitle = "Units, Maps & Alerts",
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Spacer(modifier = Modifier.height(6.dp))

            MotoSectionHeader(title = "Units & Display")

            MotoCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Distance Units", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            if (prefs.useKm) "Kilometers (km)" else "Miles (mi)",
                            color = ElectricCyan,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Switch(
                        checked = prefs.useKm,
                        onCheckedChange = { updatePrefs(prefs.copy(useKm = it)) },
                        colors = SwitchDefaults.colors(checkedThumbColor = MidnightNavy, checkedTrackColor = VibrantOrange)
                    )
                }
            }

            MotoSectionHeader(title = "Maps & Offline Data")

            MotoCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Offline OpenStreetMap Caching", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text("Retain local route tiles for low-signal mountain rides", color = TextSecondary, fontSize = 12.sp)
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Switch(
                        checked = prefs.offlineMapCache,
                        onCheckedChange = { updatePrefs(prefs.copy(offlineMapCache = it)) },
                        colors = SwitchDefaults.colors(checkedThumbColor = MidnightNavy, checkedTrackColor = VibrantOrange)
                    )
                }
            }

            MotoSectionHeader(title = "Alerts & Notifications")

            MotoCard {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Severe Weather & Wet Road Alerts", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Spacer(modifier = Modifier.height(2.dp))
                            Text("Show live rain, wind & low-visibility warnings", color = TextSecondary, fontSize = 12.sp)
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Switch(
                            checked = prefs.weatherAlerts,
                            onCheckedChange = { updatePrefs(prefs.copy(weatherAlerts = it)) },
                            colors = SwitchDefaults.colors(checkedThumbColor = MidnightNavy, checkedTrackColor = VibrantOrange)
                        )
                    }

                    HorizontalDivider(color = DividerBorderColor)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Service & Document Expiry Alerts", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Spacer(modifier = Modifier.height(2.dp))
                            Text("Warn when chain lube, oil, RC, insurance or PUC is due", color = TextSecondary, fontSize = 12.sp)
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Switch(
                            checked = prefs.maintenanceAlerts,
                            onCheckedChange = { updatePrefs(prefs.copy(maintenanceAlerts = it)) },
                            colors = SwitchDefaults.colors(checkedThumbColor = MidnightNavy, checkedTrackColor = VibrantOrange)
                        )
                    }

                    HorizontalDivider(color = DividerBorderColor)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Curve-Ahead Corner Coach", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Spacer(modifier = Modifier.height(2.dp))
                            Text("Warn visually & via TTS before tight bends and blind hairpins", color = TextSecondary, fontSize = 12.sp)
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Switch(
                            checked = prefs.cornerCoachAlerts,
                            onCheckedChange = { updatePrefs(prefs.copy(cornerCoachAlerts = it)) },
                            colors = SwitchDefaults.colors(checkedThumbColor = MidnightNavy, checkedTrackColor = VibrantOrange)
                        )
                    }
                }
            }

            MotoSectionHeader(title = "Backend Server & Cloud Sync")

            MotoCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (ApiConstants.isRunningOnEmulator()) {
                            "Device Mode: Android Emulator (Auto 10.0.2.2)"
                        } else {
                            "Device Mode: Physical Device (LAN Host)"
                        },
                        color = ElectricCyan,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Active URL: ${ApiConstants.BASE_URL}",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                    MotoTextField(
                        value = serverHostInput,
                        onValueChange = { serverHostInput = it },
                        label = "Custom Server IP / URL (optional)",
                        placeholder = activeHostLabel
                    )
                    MotoPrimaryButton(
                        text = if (isSyncing) "Syncing..." else "Save Host & Sync Cloud",
                        enabled = !isSyncing,
                        onClick = {
                            coroutineScope.launch {
                                isSyncing = true
                                syncStatus = null
                                if (serverHostInput.isNotBlank()) {
                                    ApiConstants.setCustomHost(context, serverHostInput.trim())
                                }
                                activeHostLabel = ApiConstants.getConfiguredHostDisplay(context)
                                val ok = repository.syncRiderBundleRemote() || repository.fetchRiderBundleRemote()
                                syncStatus = if (ok) {
                                    "✓ Connected & synced rider data with backend!"
                                } else {
                                    "Host saved (${ApiConstants.BASE_URL}). Server unreachable right now — offline mode active."
                                }
                                isSyncing = false
                            }
                        }
                    )
                    MotoSecondaryButton(
                        text = "Reset to Auto Host",
                        accentColor = ElectricCyan,
                        onClick = {
                            ApiConstants.setCustomHost(context, null)
                            serverHostInput = ""
                            activeHostLabel = ApiConstants.getConfiguredHostDisplay(context)
                            syncStatus = "Reset to auto-detected host: ${ApiConstants.BASE_URL}"
                        }
                    )
                    syncStatus?.let { msg ->
                        Text(
                            text = msg,
                            color = if (msg.startsWith("✓")) SuccessGreen else WarningYellow,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            Text(
                text = "All preferences are saved automatically across restarts.",
                color = SuccessGreen,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}
