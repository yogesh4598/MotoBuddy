package com.example.motobuddy.ui.screens.maintenance

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.motobuddy.R
import com.example.motobuddy.data.mechanic.WearInspectionEngine
import com.example.motobuddy.data.mechanic.WearInspectionResult
import com.example.motobuddy.data.mechanic.WearTarget
import com.example.motobuddy.data.model.MaintenanceRecord
import com.example.motobuddy.data.repository.MotoRepository
import com.example.motobuddy.ui.components.AcousticScannerDialog
import com.example.motobuddy.ui.components.BikeSpecsModalDialog
import com.example.motobuddy.ui.components.MotoMechanicRobot
import com.example.motobuddy.ui.components.MotoSectionHeader
import com.example.motobuddy.ui.components.MotoSlideDeck
import com.example.motobuddy.ui.components.MotoSlideItem
import com.example.motobuddy.ui.components.MotoTopBar
import com.example.motobuddy.ui.components.RobotMood
import com.example.motobuddy.ui.components.VisualInspectionResultDialog
import com.example.motobuddy.ui.components.VisualScanningDialog
import com.example.motobuddy.ui.components.VisualTargetPickerDialog
import com.example.motobuddy.ui.theme.*
import com.example.motobuddy.ui.viewmodel.MechanicViewModel
import kotlinx.coroutines.launch

@Composable
fun MechanicAssistantScreen(
    navController: NavController,
    viewModel: MechanicViewModel = viewModel()
) {
    val context = LocalContext.current
    val repository = remember { MotoRepository(context) }
    val coroutineScope = rememberCoroutineScope()
    var inputMessage by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val messages by viewModel.messages.collectAsState()
    val isSending by viewModel.isSending.collectAsState()
    val motorcycle = viewModel.motorcycle
    val bikeSpec = remember(motorcycle) { viewModel.bikeSpec }
    val maintenanceWarnings = remember(motorcycle) { viewModel.maintenanceWarnings }
    val fuelAnomaly = remember(motorcycle) { viewModel.fuelAnomaly }

    var showHistoryDropdown by remember { mutableStateOf(false) }
    var showAcousticScanner by remember { mutableStateOf(false) }
    var showSpecsDialog by remember { mutableStateOf(false) }
    var showVisualTargetDialog by remember { mutableStateOf(false) }
    var pendingVisualTarget by remember { mutableStateOf(WearTarget.SPARK_PLUG) }
    var isScanningVisual by remember { mutableStateOf(false) }
    var visualResult by remember { mutableStateOf<WearInspectionResult?>(null) }

    val isLoadingHistory by viewModel.isLoadingHistory.collectAsState()
    val sessions by viewModel.sessions.collectAsState()

    val visualPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                isScanningVisual = true
                val res = WearInspectionEngine.inspectPhoto(
                    context = context,
                    uri = uri,
                    target = pendingVisualTarget,
                    motoModel = motorcycle.displayTitle()
                )
                isScanningVisual = false
                visualResult = res
            }
        }
    }

    LaunchedEffect(Unit) {
        val prevHandle = navController.previousBackStackEntry?.savedStateHandle
        val pendingPrompt = prevHandle?.remove<String>("pending_mechanic_prompt")
        if (!pendingPrompt.isNullOrBlank()) {
            viewModel.submitIncomingPrompt(pendingPrompt)
        }
    }

    val quickSymptoms = remember(motorcycle, maintenanceWarnings, fuelAnomaly) {
        buildList {
            add(Triple("Specs & Torque", "oil grade chain slack tyre pressure spark plug torque specs", false))
            if (fuelAnomaly.hasAnomaly) {
                add(Triple("Mileage Drop (-${fuelAnomaly.dropPercent}%)", fuelAnomaly.suggestedSymptomPrompt, true))
            }
            maintenanceWarnings.take(1).forEach { w ->
                val hp = w.healthPercent ?: 0
                add(Triple("${w.componentName} ($hp%)", "${w.componentName.lowercase()} inspection overdue at ${motorcycle.odometerKm} km", true))
            }
            add(Triple("Won't Start / Clicking", "starter relay clicking sound when pressing self start", false))
            add(Triple("Brake Noise", "metal grinding and squealing noise when braking", false))
            add(Triple("Engine Overheating", "engine overheating warning light and boiling coolant", true))
            add(Triple("Chain Maintenance", "drive chain is loose and slapping swingarm", false))
            add(Triple("Clutch Slipping", "clutch is slipping and rpm shoots up without acceleration", false))
            add(Triple("Misfire / Stalling", "engine misfiring sputtering and stalling at idle", false))
            add(Triple("Tyre / Wobble", "handlebar wobbling at speed and tyre losing air", true))
            add(Triple("Battery / Charging", "new battery keeps dying after riding no charging", false))
        }
    }

    LaunchedEffect(messages.size, isSending) {
        val targetIndex = if (isSending) messages.size else messages.size - 1
        if (targetIndex >= 0 && !isLoadingHistory) {
            listState.animateScrollToItem(targetIndex)
        }
    }

    Scaffold(
        containerColor = MidnightNavy,
        topBar = {
            MotoTopBar(
                title = "AI Mechanic Assistant",
                subtitle = "16-Domain ML + ONNX Vision · ${motorcycle.displayTitle()}",
                onBackClick = { navController.popBackStack() },
                actions = {
                    IconButton(
                        onClick = { showSpecsDialog = true },
                        enabled = !isSending
                    ) {
                        Icon(
                            imageVector = Icons.Default.Build,
                            contentDescription = "Bike Specs & Torque",
                            tint = if (isSending) MutedText else VibrantOrange
                        )
                    }
                    IconButton(
                        onClick = { showVisualTargetDialog = true },
                        enabled = !isSending
                    ) {
                        Icon(
                            imageVector = Icons.Default.CameraAlt,
                            contentDescription = "Visual Part Scan",
                            tint = if (isSending) MutedText else SuccessGreen
                        )
                    }
                    IconButton(
                        onClick = { showAcousticScanner = true },
                        enabled = !isSending
                    ) {
                        Icon(
                            imageVector = Icons.Default.GraphicEq,
                            contentDescription = "Acoustic Engine Scan",
                            tint = if (isSending) MutedText else ElectricCyan
                        )
                    }
                    Box {
                        IconButton(
                            onClick = { showHistoryDropdown = true },
                            enabled = !isSending
                        ) {
                            Icon(
                                imageVector = Icons.Default.Menu,
                                contentDescription = "History",
                                tint = if (isSending) MutedText else TextPrimary
                            )
                        }
                        DropdownMenu(
                            expanded = showHistoryDropdown,
                            onDismissRequest = { showHistoryDropdown = false },
                            modifier = Modifier.background(CardBackground)
                        ) {
                            DropdownMenuItem(
                                text = { Text("Start New Session", color = VibrantOrange, fontWeight = FontWeight.Bold) },
                                onClick = {
                                    viewModel.startNewSession()
                                    showHistoryDropdown = false
                                }
                            )
                            if (sessions.isNotEmpty()) {
                                HorizontalDivider(color = DividerBorderColor)
                                sessions.forEach { session ->
                                    DropdownMenuItem(
                                        text = { Text(session.title, color = TextPrimary, fontSize = 13.sp) },
                                        onClick = {
                                            viewModel.loadSessionMessages(session.id)
                                            showHistoryDropdown = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                color = DarkGraphite,
                shadowElevation = 10.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    HorizontalDivider(color = DividerBorderColor, thickness = 1.dp)
                    Row(
                        modifier = Modifier
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .navigationBarsPadding()
                            .imePadding(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = inputMessage,
                            onValueChange = { inputMessage = it },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            placeholder = { Text("Describe symptoms (engine, clutch, brakes, misfire...)", color = MutedText, fontSize = 12.sp) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = VibrantOrange,
                                unfocusedBorderColor = DividerBorderColor,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary,
                                focusedContainerColor = CardBackground,
                                unfocusedContainerColor = CardBackground,
                                cursorColor = VibrantOrange
                            ),
                            shape = RoundedCornerShape(24.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        IconButton(
                            onClick = {
                                viewModel.sendMessage(inputMessage)
                                inputMessage = ""
                            },
                            enabled = !isSending,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(if (isSending) ElevatedCardBackground else VibrantOrange)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send",
                                tint = if (isSending) MutedText else MidnightNavy
                            )
                        }
                    }
                }
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(10.dp))

            val lastAiReply = remember(messages) {
                messages.lastOrNull { it.sender != "USER" && it.sender != "SYSTEM" }
            }
            val robotMood = when {
                isSending -> RobotMood.THINKING
                lastAiReply?.isWarning == true -> RobotMood.WARNING
                lastAiReply != null -> RobotMood.SOLVED
                else -> RobotMood.IDLE
            }
            val roboStatusText = when (robotMood) {
                RobotMood.THINKING -> "Analyzing 16 fault domains & bike specs..."
                RobotMood.WARNING -> "Safety Alert — Inspect Highlighted Steps"
                RobotMood.SOLVED -> "Diagnosis Ready · Tap Symptoms or Type Next"
                RobotMood.IDLE -> "16-Domain AI Knowledge Base Ready"
            }
            val roboStatusColor = when (robotMood) {
                RobotMood.THINKING -> VibrantOrange
                RobotMood.WARNING -> ErrorRed
                RobotMood.SOLVED -> SuccessGreen
                RobotMood.IDLE -> ElectricCyan
            }

            // Robo Workshop Header Strip with animated 3D Mascot
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(84.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.dp, roboStatusColor.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_ai_mechanic_engine),
                    contentDescription = "Engine Diagnostics",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    MidnightNavy.copy(alpha = 0.94f),
                                    MidnightNavy.copy(alpha = 0.78f),
                                    MidnightNavy.copy(alpha = 0.40f)
                                )
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MotoMechanicRobot(mood = robotMood, size = 56.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "${motorcycle.make} ${motorcycle.model} · ${motorcycle.odometerKm} KM".uppercase(),
                            color = TextPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.8.sp
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(roboStatusColor)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = roboStatusText,
                                color = roboStatusColor,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            MotoSectionHeader(title = "Quick Diagnostic Symptoms")
            Spacer(modifier = Modifier.height(8.dp))

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(quickSymptoms) { (label, prompt, isCritical) ->
                    AssistChip(
                        onClick = { viewModel.sendMessage(prompt) },
                        label = {
                            Text(
                                text = label,
                                fontSize = 11.sp,
                                color = if (isCritical) ErrorRed else TextPrimary,
                                fontWeight = if (isCritical) FontWeight.SemiBold else FontWeight.Medium
                            )
                        },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = if (isCritical) ErrorSurfaceBg else CardBackground
                        ),
                        border = BorderStroke(
                            1.dp,
                            if (isCritical) ErrorRed.copy(alpha = 0.5f) else DividerBorderColor
                        ),
                        enabled = !isSending
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (messages.size <= 2) {
                    item {
                        val roboSlides = remember(motorcycle, maintenanceWarnings) {
                            buildList {
                                maintenanceWarnings.firstOrNull()?.let { warn ->
                                    add(
                                        MotoSlideItem(
                                            badge = "BILL ALERT",
                                            title = "${warn.componentName} Attention Needed",
                                            subtitle = warn.basisDescription,
                                            metricValue = "${warn.healthPercent ?: 0}% LEFT",
                                            accentColor = WarningYellow,
                                            icon = Icons.Default.Warning,
                                            actionLabel = "Ask AI",
                                            onClick = { viewModel.sendMessage("${warn.componentName} service check") }
                                        )
                                    )
                                }
                                add(
                                    MotoSlideItem(
                                        badge = "ACOUSTIC FFT",
                                        title = "Engine Sound Scanner",
                                        subtitle = "Record knock, timing chain rattle, valve tick, or exhaust leak frequencies",
                                        metricValue = "LIVE FFT",
                                        accentColor = ElectricCyan,
                                        icon = Icons.Default.GraphicEq,
                                        actionLabel = "Open Mic",
                                        onClick = { showAcousticScanner = true }
                                    )
                                )
                                add(
                                    MotoSlideItem(
                                        badge = "VISION CHECK",
                                        title = "Tyre, Chain & Pad Wear Scan",
                                        subtitle = "Inspect tread, sprockets, spark plug carbon & rotor wear from a photo",
                                        metricValue = "AI VISION",
                                        accentColor = VibrantOrange,
                                        icon = Icons.Default.CameraAlt,
                                        actionLabel = "Scan Part",
                                        onClick = { showVisualTargetDialog = true }
                                    )
                                )
                                add(
                                    MotoSlideItem(
                                        badge = "FACTORY DATA",
                                        title = "${motorcycle.displayTitle()} Torque & Fluid Sheet",
                                        subtitle = "Oil ${bikeSpec.engineOilGrade} · Cold PSI ${bikeSpec.coldTyrePsiFront}/${bikeSpec.coldTyrePsiRear} · Slack ${bikeSpec.chainSlackMm}",
                                        metricValue = "CATALOG",
                                        accentColor = ElectricCyan,
                                        icon = Icons.Default.Build,
                                        actionLabel = "View Specs",
                                        onClick = { showSpecsDialog = true }
                                    )
                                )
                            }
                        }
                        MotoSlideDeck(slides = roboSlides, autoAdvanceMs = 5200L)
                    }
                }
                items(messages) { msg ->
                    if (msg.sender == "USER") {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.End
                        ) {
                            Surface(
                                shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 4.dp),
                                color = VibrantOrange.copy(alpha = 0.18f),
                                border = BorderStroke(1.2.dp, VibrantOrange.copy(alpha = 0.85f)),
                                shadowElevation = 6.dp,
                                modifier = Modifier.widthIn(max = 300.dp)
                            ) {
                                Text(
                                    text = msg.text,
                                    color = TextPrimary,
                                    fontSize = 14.sp,
                                    lineHeight = 19.sp,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    } else if (msg.sender == "SYSTEM") {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(imageVector = Icons.Default.Warning, contentDescription = "Info", tint = WarningYellow, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("DIAGNOSTIC MODE", color = WarningYellow, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(WarningSurfaceBg)
                                    .border(1.dp, WarningYellow.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                                    .padding(10.dp)
                            ) {
                                Text(
                                    text = msg.text,
                                    color = WarningYellow,
                                    fontSize = 11.sp,
                                    lineHeight = 16.sp
                                )
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.Start
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(imageVector = Icons.Default.SmartToy, contentDescription = "AI", tint = ElectricCyan, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("MOTOBUDDY AI MECHANIC", color = ElectricCyan, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                                }
                                if (msg.isOffline) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = DarkGraphite,
                                        border = BorderStroke(1.dp, VibrantOrange.copy(alpha = 0.5f))
                                    ) {
                                        Text(
                                            text = "OFFLINE KB",
                                            color = VibrantOrange,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                if (msg.isWarning) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = ErrorSurfaceBg,
                                        border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.7f))
                                    ) {
                                        Text(
                                            text = "SAFETY ALERT",
                                            color = ErrorRed,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(5.dp))
                            Surface(
                                shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 4.dp),
                                color = if (msg.isWarning) ErrorSurfaceBg else CardBackground,
                                border = BorderStroke(
                                    1.2.dp,
                                    if (msg.isWarning) ErrorRed.copy(alpha = 0.88f) else ElectricCyan.copy(alpha = 0.45f)
                                ),
                                shadowElevation = 8.dp,
                                modifier = Modifier.widthIn(max = 330.dp)
                            ) {
                                Text(
                                    text = msg.text,
                                    color = TextPrimary,
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    }
                }

                if (isSending) {
                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.Start
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(imageVector = Icons.Default.SmartToy, contentDescription = "AI", tint = ElectricCyan, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("MOTOBUDDY AI MECHANIC", color = ElectricCyan, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 4.dp))
                                    .background(CardBackground)
                                    .border(1.dp, ElectricCyan.copy(alpha = 0.4f), RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 4.dp))
                                    .padding(14.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        color = ElectricCyan,
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "Running 16-domain fault analysis...",
                                        color = TextSecondary,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    if (showAcousticScanner) {
        AcousticScannerDialog(
            motoModel = "${motorcycle.make} ${motorcycle.model}",
            onDismiss = { showAcousticScanner = false },
            onSendToMechanic = { res ->
                showAcousticScanner = false
                viewModel.sendMessage(res.toMechanicPrompt())
            }
        )
    }

    if (showVisualTargetDialog) {
        VisualTargetPickerDialog(
            onSelectTarget = { target ->
                pendingVisualTarget = target
                showVisualTargetDialog = false
                visualPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onDismiss = { showVisualTargetDialog = false }
        )
    }

    if (isScanningVisual) {
        VisualScanningDialog()
    }

    visualResult?.let { res ->
        VisualInspectionResultDialog(
            result = res,
            primaryActionLabel = "Send to AI Mechanic",
            onPrimaryAction = {
                viewModel.recordVisualInspectionInChat(res)
                visualResult = null
            },
            secondaryActionLabel = "Log to Garage",
            onSecondaryAction = {
                repository.addMaintenanceRecord(
                    MaintenanceRecord(
                        title = "AI ${res.target.label} Check (${res.conditionLabel})",
                        category = res.target.maintenanceCategory,
                        date = "Today",
                        odometerKm = motorcycle.odometerKm,
                        notes = "Score ${res.healthScore}% · ${res.recommendedAction.take(70)}"
                    )
                )
                visualResult = null
            },
            onDismiss = { visualResult = null }
        )
    }

    if (showSpecsDialog) {
        BikeSpecsModalDialog(
            spec = bikeSpec,
            onAskMechanic = {
                showSpecsDialog = false
                viewModel.sendMessage("oil grade chain slack tyre pressure spark plug torque specs")
            },
            onDismiss = { showSpecsDialog = false }
        )
    }
}
