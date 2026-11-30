package com.example.motobuddy.ui.screens.maintenance

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.navigation.NavController
import com.example.motobuddy.R
import com.example.motobuddy.ai.VoiceAssistantFab
import com.example.motobuddy.ai.VoiceResult
import com.example.motobuddy.ai.VoiceRidingAssistant
import com.example.motobuddy.data.mechanic.ParsedServiceBill
import com.example.motobuddy.data.mechanic.ServiceBillOcrParser
import com.example.motobuddy.data.mechanic.SmartGarageIntelligence
import com.example.motobuddy.data.mechanic.WearInspectionEngine
import com.example.motobuddy.data.mechanic.WearInspectionResult
import com.example.motobuddy.data.mechanic.WearTarget
import com.example.motobuddy.data.model.MaintenanceRecord
import com.example.motobuddy.data.repository.MotoRepository
import com.example.motobuddy.navigation.Screen
import com.example.motobuddy.ui.components.AcousticScannerDialog
import com.example.motobuddy.ui.components.MotoCard
import com.example.motobuddy.ui.components.MotoPhotoBanner
import com.example.motobuddy.ui.components.MotoSectionHeader
import com.example.motobuddy.ui.components.MotoTextField
import com.example.motobuddy.ui.components.MotoTopBar
import com.example.motobuddy.ui.theme.*
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun AiFeaturesHubScreen(navController: NavController) {
    val context = LocalContext.current
    val repository = remember { MotoRepository(context) }
    val coroutineScope = rememberCoroutineScope()

    var motorcycle by remember { mutableStateOf(repository.getMotorcycle()) }
    var maintenanceLogs by remember { mutableStateOf(repository.getMaintenanceRecords()) }
    val fuelLogs = remember { repository.getFuelEntries() }

    val forecasts = remember(motorcycle, maintenanceLogs) {
        SmartGarageIntelligence.forecastComponentHealth(motorcycle, maintenanceLogs)
    }
    val lowestForecast = remember(forecasts) { forecasts.minByOrNull { it.healthPercent } }
    val fuelAnomaly = remember(fuelLogs, motorcycle) {
        SmartGarageIntelligence.analyzeFuelEconomy(fuelLogs, motorcycle)
    }

    // Acoustic Scanner state
    var showAcousticDialog by remember { mutableStateOf(false) }

    // Tyre & Chain Wear Scanner state
    var showWearTargetDialog by remember { mutableStateOf(false) }
    var pendingWearTarget by remember { mutableStateOf(WearTarget.TYRE) }
    var isScanningWear by remember { mutableStateOf(false) }
    var wearResult by remember { mutableStateOf<WearInspectionResult?>(null) }

    // Bill OCR Scanner state
    var isScanningBill by remember { mutableStateOf(false) }
    var scannedBill by remember { mutableStateOf<ParsedServiceBill?>(null) }

    // Dedicated Hands-Free Voice Assistant Modal state
    var showVoiceModal by remember { mutableStateOf(false) }
    var isListeningVoice by remember { mutableStateOf(false) }
    var isProcessingVoice by remember { mutableStateOf(false) }
    var voiceTranscript by remember { mutableStateOf("") }
    var voiceResult by remember { mutableStateOf<VoiceResult?>(null) }
    var voiceError by remember { mutableStateOf<String?>(null) }
    var hasAudioPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }

    var ttsEngine by remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(Unit) {
        val tts = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) ttsEngine?.language = Locale.US
        }
        ttsEngine = tts
        onDispose { tts.stop(); tts.shutdown() }
    }

    var speechRecognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }
    DisposableEffect(Unit) {
        onDispose { speechRecognizer?.destroy() }
    }

    fun executeVoiceTranscript(spokenText: String) {
        voiceTranscript = spokenText
        isProcessingVoice = true
        voiceError = null
        coroutineScope.launch {
            val res = VoiceRidingAssistant.process(context, spokenText)
            voiceResult = res
            isProcessingVoice = false
            ttsEngine?.speak(res.spoken, TextToSpeech.QUEUE_FLUSH, null, "hub_voice")
            if (res.navRoute != null) {
                showVoiceModal = false
                navController.navigate(res.navRoute)
            }
        }
    }

    fun startVoiceRecognition() {
        voiceError = null
        voiceResult = null
        voiceTranscript = ""
        isListeningVoice = true
        val sr = SpeechRecognizer.createSpeechRecognizer(context)
        speechRecognizer?.destroy()
        speechRecognizer = sr
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { isListeningVoice = false }
            override fun onError(error: Int) {
                isListeningVoice = false
                voiceError = "Couldn't hear clearly (code $error). Tap mic or use a quick command chip below."
            }
            override fun onResults(results: Bundle?) {
                isListeningVoice = false
                val match = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if (match.isNotBlank()) executeVoiceTranscript(match)
                else voiceError = "No speech matched. Try again or tap a command below."
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val p = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!p.isNullOrBlank()) voiceTranscript = p
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        sr.startListening(intent)
    }

    val audioPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasAudioPerm = granted
        if (granted) startVoiceRecognition()
    }

    val wearPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                isScanningWear = true
                val res = WearInspectionEngine.inspectPhoto(
                    context = context,
                    uri = uri,
                    target = pendingWearTarget,
                    motoModel = "${motorcycle.make} ${motorcycle.model}".trim()
                )
                isScanningWear = false
                wearResult = res
            }
        }
    }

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

    Scaffold(
        containerColor = MidnightNavy,
        topBar = {
            MotoTopBar(
                title = "MotoBuddy AI Suite",
                subtitle = "${motorcycle.make} ${motorcycle.model} · Next-Gen Rider Tools",
                onBackClick = { navController.popBackStack() }
            )
        },
        floatingActionButton = {
            VoiceAssistantFab(navController = navController)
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

            MotoPhotoBanner(
                imageRes = R.drawable.img_ai_features_hub,
                badgeText = "MOTOBUDDY AI SUITE",
                title = "Smart Riding Intelligence",
                subtitle = "Hands-free voice, acoustic FFT, wear vision & bill OCR",
                height = 185.dp,
                badgeIcon = Icons.Default.SmartToy,
                accentColor = VibrantOrange
            )

            MotoSectionHeader(title = "Interactive AI Tools")

            AiFeatureTile(
                icon = Icons.Default.Mic,
                badge = "HANDS-FREE VOICE",
                title = "AI Voice Riding Assistant",
                description = "Speak commands for nearby fuel, live riding weather, bike telemetry, mechanic advice, or SOS.",
                accentColor = VibrantOrange,
                onClick = {
                    showVoiceModal = true
                    if (hasAudioPerm) startVoiceRecognition()
                }
            )

            AiFeatureTile(
                icon = Icons.Default.GraphicEq,
                badge = "AUDIO SPECTRAL FFT",
                title = "Acoustic Engine Noise Analyzer",
                description = "Record 4s of engine idle to detect valve tappet tick, cam chain rattle, clutch whine, or exhaust leak.",
                accentColor = ElectricCyan,
                onClick = { showAcousticDialog = true }
            )

            AiFeatureTile(
                icon = Icons.Default.Search,
                badge = "COMPUTER VISION",
                title = "Tyre Tread & Chain Wear Scanner",
                description = "Analyze close-up tyre grooves or drive chain rust & lubrication directly from your camera or gallery.",
                accentColor = SuccessGreen,
                onClick = { showWearTargetDialog = true }
            )

            AiFeatureTile(
                icon = Icons.AutoMirrored.Filled.ReceiptLong,
                badge = "ML KIT OCR",
                title = "Service Bill & Invoice Auto-Logger",
                description = "Photograph a workshop invoice to auto-extract parts, odometer reading, date & total into your Garage log.",
                accentColor = WarningYellow,
                onClick = {
                    billPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
            )

            AiFeatureTile(
                icon = Icons.Default.SmartToy,
                badge = "16-DOMAIN ML",
                title = "AI Mechanic Diagnostic Chat",
                description = "Full conversational fault diagnostics covering starting, brakes, clutch, charging, fuel & suspension.",
                accentColor = ElectricCyan,
                onClick = { navController.navigate(Screen.MechanicAssistant.route) }
            )

            Spacer(modifier = Modifier.height(4.dp))
            MotoSectionHeader(title = "Predictive Telemetry Intelligence")

            // Predictive Lifespan Summary Card -> opens Garage
            MotoCard(
                borderColor = if (lowestForecast?.isWarning == true) WarningYellow.copy(alpha = 0.6f) else DividerBorderColor,
                onClick = { navController.navigate(Screen.MyBike.route) }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(DarkGraphite)
                            .border(1.dp, VibrantOrange.copy(alpha = 0.5f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Speed, null, tint = VibrantOrange, modifier = Modifier.size(22.dp))
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("COMPONENT LIFESPAN FORECASTER", color = VibrantOrange, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        Spacer(modifier = Modifier.height(2.dp))
                        val msg = lowestForecast?.let {
                            "Lowest: ${it.componentName} (${it.healthPercent}% · ${it.remainingKm} km left)"
                        } ?: "All components tracked in Garage"
                        Text(msg, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = TextSecondary)
                }
            }

            // Fuel Economy Anomaly Monitor Card -> opens Fuel Cost Tracker
            val fuelAccent = if (fuelAnomaly.hasAnomaly) ErrorRed else SuccessGreen
            MotoCard(
                borderColor = fuelAccent.copy(alpha = 0.55f),
                onClick = { navController.navigate(Screen.FuelCostCalculator.route) }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(DarkGraphite)
                            .border(1.dp, fuelAccent.copy(alpha = 0.55f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (fuelAnomaly.hasAnomaly) Icons.Default.Warning else Icons.Default.LocalGasStation,
                            contentDescription = null,
                            tint = fuelAccent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (fuelAnomaly.hasAnomaly) "FUEL ANOMALY (-${fuelAnomaly.dropPercent}%)" else "FUEL ECONOMY AI MONITOR",
                            color = fuelAccent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(fuelAnomaly.summary, color = TextPrimary, fontSize = 12.sp, lineHeight = 17.sp)
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = TextSecondary)
                }
            }

            Spacer(modifier = Modifier.height(80.dp))
        }
    }

    // Voice Assistant Interactive Dialog
    if (showVoiceModal) {
        AlertDialog(
            onDismissRequest = {
                speechRecognizer?.destroy()
                ttsEngine?.stop()
                isListeningVoice = false
                showVoiceModal = false
            },
            containerColor = CardBackground,
            shape = RoundedCornerShape(22.dp),
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Mic, null, tint = VibrantOrange)
                    Spacer(Modifier.width(8.dp))
                    Text("Hands-Free Voice AI", color = TextPrimary, fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (isListeningVoice) {
                        Text("Listening... Speak a riding command or symptom.", color = VibrantOrange, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    } else if (isProcessingVoice) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(color = ElectricCyan, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(10.dp))
                            Text("Analyzing command...", color = ElectricCyan, fontSize = 13.sp)
                        }
                    }

                    if (voiceTranscript.isNotBlank()) {
                        Text("You said: \"$voiceTranscript\"", color = TextSecondary, fontSize = 12.sp)
                    }
                    voiceError?.let { Text(it, color = ErrorRed, fontSize = 12.sp) }
                    voiceResult?.let { res ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = DarkGraphite,
                            border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(res.intent.badge, color = ElectricCyan, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                Text(res.spoken, color = TextPrimary, fontSize = 13.sp)
                            }
                        }
                    }

                    Text("QUICK VOICE COMMANDS", color = TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            "Check live weather",
                            "Bike status and health",
                            "Nearest petrol pump",
                            "Engine overheating warning"
                        ).forEach { cmd ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = DarkGraphite,
                                border = BorderStroke(1.dp, DividerBorderColor),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { executeVoiceTranscript(cmd) }
                            ) {
                                Text("\"$cmd\"", color = TextPrimary, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (hasAudioPerm) startVoiceRecognition()
                        else audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = VibrantOrange, contentColor = MidnightNavy),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.Mic, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Speak Now", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    speechRecognizer?.destroy()
                    ttsEngine?.stop()
                    isListeningVoice = false
                    showVoiceModal = false
                }) {
                    Text("Close", color = TextSecondary)
                }
            }
        )
    }

    if (showAcousticDialog) {
        AcousticScannerDialog(
            motoModel = "${motorcycle.make} ${motorcycle.model}",
            onDismiss = { showAcousticDialog = false },
            onSendToMechanic = {
                showAcousticDialog = false
                navController.navigate(Screen.MechanicAssistant.route)
            }
        )
    }

    if (showWearTargetDialog) {
        AlertDialog(
            onDismissRequest = { showWearTargetDialog = false },
            containerColor = CardBackground,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Select Component to Scan", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Pick a clear close-up photo of the part in good lighting:", color = TextSecondary, fontSize = 12.sp)
                    WearTarget.entries.forEach { target ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = DarkGraphite,
                            border = BorderStroke(1.dp, VibrantOrange.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    pendingWearTarget = target
                                    showWearTargetDialog = false
                                    wearPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                }
                        ) {
                            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Search, null, tint = VibrantOrange, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(10.dp))
                                Text(target.label, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { showWearTargetDialog = false }) { Text("Cancel", color = TextSecondary) } }
        )
    }

    if (isScanningWear || isScanningBill) {
        AlertDialog(
            onDismissRequest = {},
            containerColor = CardBackground,
            shape = RoundedCornerShape(20.dp),
            title = { Text(if (isScanningWear) "AI Inspecting Wear..." else "Reading Service Invoice...", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(color = VibrantOrange, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.width(14.dp))
                    Text(
                        if (isScanningWear) "Analyzing Sobel tread gradients & oxidation hues..."
                        else "Extracting parts, odometer & bill total with ML Kit OCR...",
                        color = TextSecondary,
                        fontSize = 13.sp
                    )
                }
            },
            confirmButton = {}
        )
    }

    wearResult?.let { res ->
        val badgeColor = if (res.isWarning) ErrorRed else if (res.healthScore < 72) WarningYellow else SuccessGreen
        AlertDialog(
            onDismissRequest = { wearResult = null },
            containerColor = CardBackground,
            shape = RoundedCornerShape(20.dp),
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (res.isWarning) Icons.Default.Warning else Icons.Default.SmartToy, null, tint = badgeColor)
                    Spacer(Modifier.width(8.dp))
                    Text("AI ${res.target.label} Scan", color = TextPrimary, fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = DarkGraphite,
                        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.65f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("${res.conditionLabel} · HEALTH ${res.healthScore}%", color = badgeColor, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                            Spacer(Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { res.healthScore / 100f },
                                color = badgeColor,
                                trackColor = CardBackground,
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50))
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(res.findings, color = TextPrimary, fontSize = 12.sp)
                        }
                    }
                    Text("Recommended Action:", color = VibrantOrange, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text(res.recommendedAction, color = TextSecondary, fontSize = 12.sp)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        repository.addMaintenanceRecord(
                            MaintenanceRecord(
                                title = "AI ${res.target.label} Check (${res.conditionLabel})",
                                category = if (res.target == WearTarget.TYRE) "Tyres" else "Chain Lube",
                                date = "Today",
                                odometerKm = motorcycle.odometerKm,
                                notes = "Score ${res.healthScore}% · ${res.recommendedAction.take(65)}"
                            )
                        )
                        maintenanceLogs = repository.getMaintenanceRecords()
                        wearResult = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = VibrantOrange, contentColor = MidnightNavy),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Log Inspection", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton(onClick = { wearResult = null }) { Text("Close", color = TextSecondary) } }
        )
    }

    scannedBill?.let { bill ->
        var bTitle by remember(bill) { mutableStateOf(bill.title) }
        var bCategory by remember(bill) { mutableStateOf(bill.category) }
        var bDate by remember(bill) { mutableStateOf(bill.date) }
        var bOdo by remember(bill) { mutableStateOf(bill.odometerKm.toString()) }
        var bNotes by remember(bill) { mutableStateOf(bill.notes) }

        AlertDialog(
            onDismissRequest = { scannedBill = null },
            containerColor = CardBackground,
            shape = RoundedCornerShape(20.dp),
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.AutoMirrored.Filled.ReceiptLong, null, tint = WarningYellow)
                    Spacer(Modifier.width(8.dp))
                    Text("Verify Scanned Bill", color = TextPrimary, fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    MotoTextField(value = bTitle, onValueChange = { bTitle = it }, label = "Service Title")
                    MotoTextField(value = bCategory, onValueChange = { bCategory = it }, label = "Category")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MotoTextField(value = bDate, onValueChange = { bDate = it }, label = "Date", modifier = Modifier.weight(1f))
                        MotoTextField(
                            value = bOdo,
                            onValueChange = { bOdo = it },
                            label = "Odometer (km)",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    MotoTextField(value = bNotes, onValueChange = { bNotes = it }, label = "Parts & Total Cost")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val odoVal = bOdo.toIntOrNull() ?: motorcycle.odometerKm
                        repository.addMaintenanceRecord(
                            MaintenanceRecord(
                                title = bTitle.ifBlank { "Workshop Service" },
                                category = bCategory.ifBlank { "General Service" },
                                date = bDate.ifBlank { "Today" },
                                odometerKm = odoVal,
                                notes = bNotes
                            )
                        )
                        if (odoVal > motorcycle.odometerKm) {
                            val updatedBike = motorcycle.copy(odometerKm = odoVal)
                            repository.saveMotorcycle(updatedBike)
                            motorcycle = updatedBike
                        }
                        maintenanceLogs = repository.getMaintenanceRecords()
                        scannedBill = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen, contentColor = MidnightNavy),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Save Service Log", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton(onClick = { scannedBill = null }) { Text("Cancel", color = TextSecondary) } }
        )
    }
}

@Composable
private fun AiFeatureTile(
    icon: ImageVector,
    badge: String,
    title: String,
    description: String,
    accentColor: Color,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = CardBackground,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.4f)),
        shadowElevation = 3.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(accentColor.copy(alpha = 0.1f), Color.Transparent)
                    )
                )
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(DarkGraphite)
                    .border(1.dp, accentColor.copy(alpha = 0.5f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = accentColor, modifier = Modifier.size(24.dp))
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = badge,
                    color = accentColor,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(title, color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(3.dp))
                Text(description, color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
            }
            Spacer(modifier = Modifier.width(8.dp))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Open", tint = accentColor)
        }
    }
}
