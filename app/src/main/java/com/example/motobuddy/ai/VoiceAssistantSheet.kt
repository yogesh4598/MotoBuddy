package com.example.motobuddy.ai

import android.Manifest
import android.content.Intent
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.os.Bundle
import android.speech.RecognitionListener
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.SmartToy
import com.example.motobuddy.data.repository.MotoRepository
import com.example.motobuddy.ui.components.MotoTextField
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.motobuddy.ui.theme.CardBackground
import com.example.motobuddy.ui.theme.DividerBorderColor
import com.example.motobuddy.ui.theme.ElectricCyan
import com.example.motobuddy.ui.theme.ErrorRed
import com.example.motobuddy.ui.theme.MidnightNavy
import com.example.motobuddy.ui.theme.MutedText
import com.example.motobuddy.ui.theme.TextPrimary
import com.example.motobuddy.ui.theme.TextSecondary
import com.example.motobuddy.ui.theme.VibrantOrange
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun VoiceAssistantFab(
    navController: NavController,
    modifier: Modifier = Modifier
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { MotoRepository(ctx) }

    var showPanel by remember { mutableStateOf(false) }
    var isListening by remember { mutableStateOf(false) }
    var isProcessing by remember { mutableStateOf(false) }
    var isVoiceMuted by remember { mutableStateOf(repo.getVoiceMuted()) }
    var transcript by remember { mutableStateOf("") }
    var manualPrompt by remember { mutableStateOf("") }
    var commandHistory by remember { mutableStateOf(listOf<String>()) }
    var showCommandGuide by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<VoiceResult?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var hasAudioPerm by remember {
        mutableStateOf(ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED)
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasAudioPerm = granted }

    var ttsEngine by remember { mutableStateOf<TextToSpeech?>(null) }
    var isTtsReady by remember { mutableStateOf(false) }
    var pendingSpeech by remember { mutableStateOf<String?>(null) }

    fun speakOut(text: String) {
        if (isVoiceMuted || text.isBlank()) return
        val engine = ttsEngine
        if (engine != null && isTtsReady) {
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "motobuddy_voice")
        } else {
            pendingSpeech = text
        }
    }

    DisposableEffect(ctx) {
        var holder: TextToSpeech? = null
        holder = TextToSpeech(ctx) { status ->
            if (status == TextToSpeech.SUCCESS) {
                holder?.language = Locale.US
                ttsEngine = holder
                isTtsReady = true
                pendingSpeech?.let { msg ->
                    pendingSpeech = null
                    if (!isVoiceMuted) {
                        holder?.speak(msg, TextToSpeech.QUEUE_FLUSH, null, "motobuddy_voice")
                    }
                }
            }
        }
        onDispose {
            isTtsReady = false
            pendingSpeech = null
            holder?.stop()
            holder?.shutdown()
            ttsEngine = null
        }
    }

    fun navigateWithVoiceExtras(route: String, res: VoiceResult) {
        res.pendingMechanicPrompt?.let { prompt ->
            navController.currentBackStackEntry?.savedStateHandle?.set("pending_mechanic_prompt", prompt)
        }
        if (res.setFreeTrackMode) {
            navController.currentBackStackEntry?.savedStateHandle?.set("free_track_mode", true)
        }
        navController.navigate(route)
        showPanel = false
    }

    fun runCommand(text: String) {
        val cleaned = text.trim()
        if (cleaned.isBlank()) return
        isListening = false
        errorMsg = null
        transcript = cleaned
        manualPrompt = ""
        showCommandGuide = false
        commandHistory = (listOf(cleaned) + commandHistory.filterNot { it.equals(cleaned, ignoreCase = true) }).take(4)
        isProcessing = true
        scope.launch {
            val r = VoiceRidingAssistant.process(ctx, cleaned)
            result = r
            isProcessing = false
            speakOut(r.spoken)
            if (r.navRoute != null) {
                navigateWithVoiceExtras(r.navRoute, r)
            }
        }
    }

    var recognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }
    DisposableEffect(Unit) {
        onDispose { recognizer?.destroy() }
    }

    fun startListening() {
        if (!hasAudioPerm) {
            permLauncher.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(ctx)) {
            isListening = false
            errorMsg = "Speech recognition service is unavailable on this device."
            return
        }
        errorMsg = null
        result = null
        transcript = ""
        isListening = true

        val sr = SpeechRecognizer.createSpeechRecognizer(ctx)
        recognizer?.destroy()
        recognizer = sr
        val listenIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }

        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(p: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(v: Float) {}
            override fun onBufferReceived(buf: ByteArray?) {}
            override fun onEndOfSpeech() { isListening = false }
            override fun onError(code: Int) {
                isListening = false
                errorMsg = when (code) {
                    SpeechRecognizer.ERROR_NO_MATCH -> "No speech detected. Tap mic and try again."
                    SpeechRecognizer.ERROR_AUDIO -> "Microphone error."
                    else -> "Speech recognition error ($code)."
                }
            }
            override fun onResults(b: Bundle?) {
                isListening = false
                val matches = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val best = matches?.firstOrNull().orEmpty()
                if (best.isBlank()) {
                    errorMsg = "Could not understand. Try again."
                    return
                }
                transcript = best
                runCommand(best)
            }
            override fun onPartialResults(b: Bundle?) {
                val partial = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!partial.isNullOrBlank()) transcript = partial
            }
            override fun onEvent(type: Int, p: Bundle?) {}
        })
        sr.startListening(listenIntent)
    }

    val pulseScale by animateFloatAsState(
        targetValue = if (isListening) 1.15f else 1f,
        animationSpec = tween(600),
        label = "pulse"
    )

    // FAB button
    FloatingActionButton(
        onClick = {
            if (!showPanel) {
                showPanel = true
                startListening()
            } else if (!isListening && !isProcessing) {
                startListening()
            }
        },
        containerColor = if (isListening) ElectricCyan else VibrantOrange,
        contentColor = MidnightNavy,
        shape = CircleShape,
        modifier = modifier.scale(pulseScale)
    ) {
        Icon(
            imageVector = if (isListening) Icons.Default.Mic else Icons.Default.SmartToy,
            contentDescription = "Voice Assistant"
        )
    }

    // Bottom result panel
    if (showPanel) {
        Surface(
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            color = CardBackground,
            border = BorderStroke(1.dp, DividerBorderColor),
            shadowElevation = 16.dp,
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Status badge, Command Guide toggle & Voice Mute toggle
                val badge = result?.intent?.badge ?: if (isListening) "LISTENING" else if (isProcessing) "PROCESSING" else "VOICE CO-PILOT"
                val badgeColor = when {
                    result?.intent == VoiceIntent.EMERGENCY_SOS -> ErrorRed
                    result != null -> ElectricCyan
                    isListening -> VibrantOrange
                    else -> MutedText
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    androidx.compose.material3.IconButton(
                        onClick = { showCommandGuide = !showCommandGuide },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                            contentDescription = "All Voice Commands",
                            tint = if (showCommandGuide) VibrantOrange else MutedText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = badgeColor.copy(alpha = 0.15f),
                        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = badge,
                            color = badgeColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                    androidx.compose.material3.IconButton(
                        onClick = {
                            isVoiceMuted = !isVoiceMuted
                            repo.setVoiceMuted(isVoiceMuted)
                            if (isVoiceMuted) {
                                ttsEngine?.stop()
                            } else {
                                result?.spoken?.let { speakOut(it) }
                            }
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = if (isVoiceMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = if (isVoiceMuted) "Unmute Voice Reply" else "Mute Voice Reply",
                            tint = if (isVoiceMuted) MutedText else ElectricCyan,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Mic indicator or progress
                if (isListening) {
                    val sonar by rememberInfiniteTransition(label = "sonar").animateFloat(
                        initialValue = 0.92f,
                        targetValue = 1.18f,
                        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
                        label = "sonarScale"
                    )
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .scale(sonar)
                            .clip(CircleShape)
                            .background(VibrantOrange.copy(alpha = 0.14f))
                            .border(2.dp, VibrantOrange, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Mic, "Listening", tint = VibrantOrange, modifier = Modifier.size(32.dp))
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Listening... speak naturally", color = VibrantOrange, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                } else if (isProcessing) {
                    CircularProgressIndicator(color = ElectricCyan, strokeWidth = 3.dp, modifier = Modifier.size(48.dp))
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Thinking...", color = ElectricCyan, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }

                // Transcript
                if (transcript.isNotBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("\"$transcript\"", color = TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }

                // Error
                errorMsg?.let {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(it, color = ErrorRed, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                // Result
                val r = result
                if (r != null && !isProcessing) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(r.spoken, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium, lineHeight = 20.sp)

                    if (r.btnRoute != null && r.btnLabel != null) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = { navigateWithVoiceExtras(r.btnRoute, r) },
                            colors = ButtonDefaults.buttonColors(containerColor = VibrantOrange, contentColor = MidnightNavy),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(r.btnLabel, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Spacer(Modifier.width(4.dp))
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(18.dp))
                        }
                    }
                }

                if (showCommandGuide) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MidnightNavy,
                        border = BorderStroke(1.dp, DividerBorderColor),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("VOICE COMMANDS YOU CAN SAY", color = VibrantOrange, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                            Text("• Specs: \"Tyre pressure\", \"Which oil grade\", \"Chain slack\", \"Torque spec\"", color = TextSecondary, fontSize = 11.sp)
                            Text("• Status & Range: \"Bike health\", \"Full tank range\", \"Service history\"", color = TextSecondary, fontSize = 11.sp)
                            Text("• Maps & Ride: \"Nearest petrol\", \"Workshop\", \"Hospital\", \"Weather\", \"Start ride\", \"Plan trip\"", color = TextSecondary, fontSize = 11.sp)
                            Text("• AI & Safety: \"Engine ticking noise\", \"Scan wear\", \"Emergency SOS\", \"ICE contacts\", \"Documents\"", color = TextSecondary, fontSize = 11.sp)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Quick Rider Co-Pilot Chips
                val quickPrompts = remember {
                    listOf(
                        "Tyre PSI",
                        "Oil grade",
                        "Tank range",
                        "Bike health",
                        "Nearest petrol",
                        "Workshop",
                        "Weather",
                        "Start ride",
                        "Service bills",
                        "Emergency SOS"
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    quickPrompts.forEach { label ->
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MidnightNavy,
                            border = BorderStroke(1.dp, DividerBorderColor),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable(enabled = !isProcessing) { runCommand(label) }
                        ) {
                            Text(
                                text = label,
                                color = ElectricCyan,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                if (commandHistory.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Recent:", color = MutedText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        commandHistory.forEach { cmd ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MidnightNavy,
                                border = BorderStroke(1.dp, DividerBorderColor),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(enabled = !isProcessing) { runCommand(cmd) }
                            ) {
                                Text(
                                    text = cmd,
                                    color = TextSecondary,
                                    fontSize = 10.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Fallback text prompt when riding in wind or noise
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        MotoTextField(
                            value = manualPrompt,
                            onValueChange = { manualPrompt = it },
                            label = "Ask Co-Pilot",
                            placeholder = "Oil grade, PSI, nearest pump, symptom..."
                        )
                    }
                    androidx.compose.material3.IconButton(
                        onClick = { runCommand(manualPrompt) },
                        enabled = manualPrompt.isNotBlank() && !isProcessing,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(ElectricCyan.copy(alpha = 0.16f))
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send command",
                            tint = ElectricCyan
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Bottom row: re-listen & dismiss
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (!isListening && !isProcessing) {
                        Button(
                            onClick = { startListening() },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan.copy(alpha = 0.15f), contentColor = ElectricCyan),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Mic, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Listen Again", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Button(
                        onClick = {
                            recognizer?.destroy()
                            recognizer = null
                            ttsEngine?.stop()
                            showPanel = false
                            result = null
                            transcript = ""
                            isListening = false
                            isProcessing = false
                            errorMsg = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MutedText.copy(alpha = 0.15f), contentColor = TextSecondary),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.MicOff, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Dismiss", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
