package com.example.motobuddy.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.SmartToy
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
import androidx.core.content.ContextCompat
import com.example.motobuddy.data.mechanic.AcousticAnalysisResult
import com.example.motobuddy.data.mechanic.AcousticEngineAnalyzer
import com.example.motobuddy.ui.theme.*
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Interactive Acoustic Engine Noise Analyzer Dialog.
 * Captures 4 seconds of engine idle audio, renders live audio waveform bars,
 * and runs spectral FFT & impulse diagnostics.
 */
@Composable
fun AcousticScannerDialog(
    motoModel: String,
    onDismiss: () -> Unit,
    onSendToMechanic: ((AcousticAnalysisResult) -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var hasAudioPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }
    var isRecording by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(0f) }
    val waveBars = remember { mutableStateListOf<Float>().apply { repeat(20) { add(0.12f) } } }
    var result by remember { mutableStateOf<AcousticAnalysisResult?>(null) }

    fun beginScan() {
        isRecording = true
        result = null
        progress = 0f
        scope.launch {
            val analysis = AcousticEngineAnalyzer.recordAndAnalyze(
                context = context,
                motoModel = motoModel,
                onAmplitudeSample = { amp ->
                    if (waveBars.size >= 20) waveBars.removeAt(0)
                    waveBars.add(amp)
                },
                onProgress = { pct -> progress = pct }
            )
            isRecording = false
            result = analysis
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasAudioPerm = granted
        if (granted) beginScan()
    }

    AlertDialog(
        onDismissRequest = { if (!isRecording) onDismiss() },
        containerColor = CardBackground,
        shape = RoundedCornerShape(22.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.GraphicEq, contentDescription = null, tint = VibrantOrange)
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text("Acoustic Engine Analyzer", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text("Spectral FFT · $motoModel", color = TextSecondary, fontSize = 11.sp)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (isRecording) {
                    Text(
                        text = "Hold phone ~30 cm from engine block (${(progress * 4f).roundToInt()}/4s)",
                        color = ElectricCyan,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(64.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(DarkGraphite)
                            .border(1.dp, ElectricCyan.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        waveBars.forEach { level ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(level.coerceIn(0.1f, 1f))
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(VibrantOrange)
                            )
                        }
                    }

                    LinearProgressIndicator(
                        progress = { progress },
                        color = VibrantOrange,
                        trackColor = DarkGraphite,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(50))
                    )
                } else {
                    val res = result
                    if (res == null) {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(VibrantOrange.copy(alpha = 0.14f))
                                .border(1.5.dp, VibrantOrange, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Mic, contentDescription = "Scan", tint = VibrantOrange, modifier = Modifier.size(32.dp))
                        }
                        Text(
                            text = "Start your engine at steady idle, then record 4 seconds. AI analyzes frequency spikes for valve tick, cam chain rattle, bearing whine, or exhaust leak.",
                            color = TextSecondary,
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                    } else {
                        val badgeColor = when (res.severity) {
                            "CRITICAL" -> ErrorRed
                            "CAUTION" -> WarningYellow
                            "ADVISORY" -> ElectricCyan
                            else -> SuccessGreen
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = DarkGraphite,
                            border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.65f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = if (res.severity == "OPTIMAL") Icons.Default.CheckCircle else Icons.Default.Warning,
                                            contentDescription = null,
                                            tint = badgeColor,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = res.severity,
                                            color = badgeColor,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            letterSpacing = 1.sp
                                        )
                                    }
                                    Text(
                                        text = "${(res.confidence * 100).roundToInt()}% CONF",
                                        color = ElectricCyan,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(res.displayName, color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                                Text(
                                    text = "Peak: ${res.peakFreqHz.roundToInt()} Hz · Centroid: ${res.spectralCentroidHz.roundToInt()} Hz · Impulse: ${res.impulseScore}",
                                    color = ElectricCyan,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(res.summary, color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
                            }
                        }

                        if (res.recommendedChecks.isNotEmpty()) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text("RECOMMENDED CHECKS", color = VibrantOrange, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                                res.recommendedChecks.forEach { chk ->
                                    Text("• $chk", color = TextPrimary, fontSize = 11.sp, lineHeight = 16.sp)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (!isRecording) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val res = result
                    val isValidScan = res != null &&
                        res.confidence > 0f &&
                        res.condition !in setOf("INSUFFICIENT_AUDIO", "SIGNAL_TOO_QUIET", "AUDIO_CLIPPED", "MIC_ERROR")
                    if (isValidScan && res != null && onSendToMechanic != null) {
                        OutlinedButton(
                            onClick = { onSendToMechanic(res) },
                            border = BorderStroke(1.dp, ElectricCyan),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.SmartToy, null, tint = ElectricCyan, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Ask AI", color = ElectricCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                    Button(
                        onClick = {
                            if (hasAudioPerm) beginScan()
                            else permLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = VibrantOrange, contentColor = MidnightNavy),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Mic, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (result == null) "Record 4s" else "Re-Scan", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        },
        dismissButton = {
            if (!isRecording) {
                TextButton(onClick = onDismiss) {
                    Text("Close", color = TextSecondary)
                }
            }
        }
    )
}
