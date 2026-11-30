package com.example.motobuddy.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.motobuddy.data.mechanic.BikeMaintenanceSpec
import com.example.motobuddy.data.mechanic.WearInspectionResult
import com.example.motobuddy.data.mechanic.WearTarget
import com.example.motobuddy.ui.theme.*

@Composable
fun VisualTargetPickerDialog(
    onSelectTarget: (WearTarget) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardBackground,
        shape = RoundedCornerShape(20.dp),
        title = {
            Column {
                Text("AI Visual Diagnostics (ONNX)", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text("Select part photo to inspect with MobileCLIP", color = ElectricCyan, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 390.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WearTarget.entries.forEach { target ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = DarkGraphite,
                        border = BorderStroke(1.dp, VibrantOrange.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectTarget(target) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Search, contentDescription = null, tint = VibrantOrange, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(target.label, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Text(target.subtitle, color = TextSecondary, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        }
    )
}

@Composable
fun VisualScanningDialog() {
    AlertDialog(
        onDismissRequest = {},
        containerColor = CardBackground,
        shape = RoundedCornerShape(20.dp),
        title = { Text("MobileCLIP AI Inspecting...", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(color = VibrantOrange, modifier = Modifier.size(28.dp))
                Spacer(modifier = Modifier.width(14.dp))
                Text(
                    text = "Running on-device ONNX neural vision & wear/deposit surface analysis...",
                    color = TextSecondary,
                    fontSize = 13.sp
                )
            }
        },
        confirmButton = {}
    )
}

@Composable
fun VisualInspectionResultDialog(
    result: WearInspectionResult,
    primaryActionLabel: String = "Log Inspection",
    onPrimaryAction: (WearInspectionResult) -> Unit,
    secondaryActionLabel: String? = "Ask AI Mechanic",
    onSecondaryAction: ((WearInspectionResult) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val badgeColor = if (result.isWarning) ErrorRed else if (result.healthScore < 72) WarningYellow else SuccessGreen
    val sourceTag = when (result.source) {
        "mobileclip_onnx" -> "MobileCLIP ONNX${if (result.confidencePercent > 0) " · ${result.confidencePercent}%" else ""}"
        "gemini_vision" -> "Cloud Vision AI"
        else -> "On-Device CV"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardBackground,
        shape = RoundedCornerShape(20.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(if (result.isWarning) Icons.Default.Warning else Icons.Default.SmartToy, null, tint = badgeColor)
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("AI ${result.target.label} Scan", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(sourceTag, color = ElectricCyan, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = DarkGraphite,
                    border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.65f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "${result.conditionLabel} · HEALTH ${result.healthScore}%",
                            color = badgeColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { (result.healthScore / 100f).coerceIn(0.05f, 1f) },
                            color = badgeColor,
                            trackColor = CardBackground,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50))
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(result.findings, color = TextPrimary, fontSize = 12.sp, lineHeight = 17.sp)
                    }
                }
                Text("Recommended Action:", color = VibrantOrange, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(result.recommendedAction, color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
                if (secondaryActionLabel != null && onSecondaryAction != null) {
                    OutlinedButton(
                        onClick = { onSecondaryAction(result) },
                        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.SmartToy, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(secondaryActionLabel, color = ElectricCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onPrimaryAction(result) },
                colors = ButtonDefaults.buttonColors(containerColor = VibrantOrange, contentColor = MidnightNavy),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(primaryActionLabel, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = TextSecondary) }
        }
    )
}

@Composable
fun BikeSpecsModalDialog(
    spec: BikeMaintenanceSpec,
    onAskMechanic: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardBackground,
        shape = RoundedCornerShape(20.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Build, contentDescription = null, tint = ElectricCyan)
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("${spec.make} ${spec.model}", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text("Factory Fluids, Pressures & Torque", color = VibrantOrange, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SpecRowItem("Engine Oil", "${spec.engineOilGrade} (${spec.engineOilCapacity})")
                SpecRowItem("Oil Interval", "Every ${spec.oilIntervalKm} km")
                SpecRowItem("Chain Slack", "${spec.chainSlackMm} (lube / ${spec.chainIntervalKm} km)")
                SpecRowItem("Cold Tyre PSI", "${spec.coldTyrePsiFront} PSI Front / ${spec.coldTyrePsiRear} PSI Rear")
                SpecRowItem("Brake Fluid", spec.brakeFluidType)
                SpecRowItem("Spark Plug", spec.sparkPlugSpec)
                SpecRowItem("Cooling", spec.coolantSpec)
                SpecRowItem("Battery", spec.batterySpec)

                Spacer(Modifier.height(4.dp))
                Text("FASTENER TORQUE SPECS", color = ElectricCyan, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = DarkGraphite,
                    border = BorderStroke(1.dp, DividerBorderColor),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        spec.torqueSpecs.forEach { t ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(t.component, color = TextSecondary, fontSize = 12.sp)
                                Text(t.torqueNm, color = VibrantOrange, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                Text(spec.quickCareNote, color = TextSecondary, fontSize = 11.sp, lineHeight = 16.sp)
            }
        },
        confirmButton = {
            if (onAskMechanic != null) {
                Button(
                    onClick = onAskMechanic,
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = MidnightNavy),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Send to Chat", fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = TextSecondary) }
        }
    )
}

@Composable
private fun SpecRowItem(label: String, value: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(DarkGraphite)
            .padding(horizontal = 10.dp, vertical = 7.dp)
    ) {
        Text(label.uppercase(), color = TextSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
        Text(value, color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}
