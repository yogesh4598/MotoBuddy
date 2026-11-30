package com.example.motobuddy.ui.screens.safety

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.motobuddy.R
import com.example.motobuddy.data.model.DocExpiryStatus
import com.example.motobuddy.data.model.VehicleDocument
import com.example.motobuddy.data.repository.MotoRepository
import com.example.motobuddy.ui.components.MotoCard
import com.example.motobuddy.ui.components.MotoPhotoBanner
import com.example.motobuddy.ui.components.MotoSectionHeader
import com.example.motobuddy.ui.components.MotoStatusCard
import com.example.motobuddy.ui.components.MotoTextField
import com.example.motobuddy.ui.components.MotoTopBar
import com.example.motobuddy.ui.theme.*
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun BikeDocumentsScreen(navController: NavController) {
    val context = LocalContext.current
    val repository = remember { MotoRepository(context) }
    val motorcycle = remember { repository.getMotorcycle() }

    var documents by remember { mutableStateOf(repository.getVehicleDocuments()) }
    var showDocDialog by remember { mutableStateOf(false) }
    var editingDoc by remember { mutableStateOf<VehicleDocument?>(null) }
    var prefillType by remember { mutableStateOf("Registration Certificate (RC)") }
    var previewPhotoUri by remember { mutableStateOf<String?>(null) }

    val quickDocTypes = listOf(
        "Registration Certificate (RC)",
        "Vehicle Insurance",
        "Pollution Under Control (PUC)",
        "Driving License (DL)"
    )

    Scaffold(
        containerColor = MidnightNavy,
        topBar = {
            MotoTopBar(
                title = "Digital Vehicle Documents",
                subtitle = "${documents.size} Stored Document(s)",
                onBackClick = { navController.popBackStack() },
                actions = {
                    IconButton(onClick = {
                        editingDoc = null
                        prefillType = "Registration Certificate (RC)"
                        showDocDialog = true
                    }) {
                        Icon(Icons.Default.Add, contentDescription = "Add Document", tint = VibrantOrange)
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingDoc = null
                    prefillType = "Registration Certificate (RC)"
                    showDocDialog = true
                },
                containerColor = VibrantOrange,
                contentColor = MidnightNavy,
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Document")
            }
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
                imageRes = R.drawable.img_garage_motorcycle,
                badgeText = "Glovebox Vault",
                title = "${motorcycle.make} ${motorcycle.model}",
                subtitle = "Owner: ${motorcycle.ownerName} · Year: ${motorcycle.year}",
                height = 155.dp,
                badgeIcon = Icons.Default.Badge
            )

            Spacer(modifier = Modifier.height(18.dp))
            MotoSectionHeader(
                title = "Your Digital Documents",
                actionText = "+ Add Doc",
                onActionClick = {
                    editingDoc = null
                    prefillType = "Registration Certificate (RC)"
                    showDocDialog = true
                }
            )
            Spacer(modifier = Modifier.height(10.dp))

            if (documents.isEmpty()) {
                MotoStatusCard(
                    icon = Icons.Default.Description,
                    title = "No Documents Added Yet",
                    message = "Store your RC, Insurance, PUC, and Driving License numbers, expiry dates & photos. Expiry reminders sync automatically to Notifications.",
                    accentColor = VibrantOrange,
                    actionLabel = "Add First Document",
                    onActionClick = {
                        editingDoc = null
                        prefillType = "Registration Certificate (RC)"
                        showDocDialog = true
                    }
                )
                Spacer(modifier = Modifier.height(12.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(quickDocTypes) { type ->
                        AssistChip(
                            onClick = {
                                editingDoc = null
                                prefillType = type
                                showDocDialog = true
                            },
                            label = { Text("+ $type", color = TextPrimary, fontSize = 11.sp) },
                            colors = AssistChipDefaults.assistChipColors(containerColor = CardBackground)
                        )
                    }
                }
            } else {
                documents.forEach { doc ->
                    val (status, daysLeft) = doc.computeExpiryStatus()
                    val statusColor = when (status) {
                        DocExpiryStatus.EXPIRED -> ErrorRed
                        DocExpiryStatus.EXPIRING_SOON -> WarningYellow
                        DocExpiryStatus.VALID, DocExpiryStatus.NO_DATE -> SuccessGreen
                    }
                    val expirySubtitle = buildString {
                        if (doc.docNumber.isNotBlank()) append("${doc.docNumber} · ")
                        if (doc.expiryDate.isNotBlank()) {
                            append("Exp: ${doc.expiryDate}")
                            if (daysLeft != null) {
                                when {
                                    daysLeft < 0 -> append(" (${-daysLeft}d overdue)")
                                    daysLeft <= 30 -> append(" ($daysLeft d left)")
                                }
                            }
                        } else {
                            append("Tap edit to add expiry date")
                        }
                    }

                    MotoCard(
                        borderColor = statusColor.copy(alpha = 0.45f),
                        onClick = if (doc.photoUri.isNotBlank()) {
                            { previewPhotoUri = doc.photoUri }
                        } else null
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(DarkGraphite)
                                    .border(1.dp, statusColor.copy(alpha = 0.5f), RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (status == DocExpiryStatus.EXPIRED || status == DocExpiryStatus.EXPIRING_SOON) {
                                        Icons.Default.Warning
                                    } else {
                                        Icons.Default.Description
                                    },
                                    contentDescription = doc.docType,
                                    tint = statusColor,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(doc.docType, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = statusColor.copy(alpha = 0.14f),
                                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.5f))
                                    ) {
                                        Text(
                                            text = status.label,
                                            color = statusColor,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(expirySubtitle, color = TextSecondary, fontSize = 11.sp)
                                if (doc.photoUri.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text("Photo attached — tap card to view", color = ElectricCyan, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                            Row {
                                IconButton(onClick = {
                                    editingDoc = doc
                                    prefillType = doc.docType
                                    showDocDialog = true
                                }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit", tint = ElectricCyan, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = {
                                    repository.deleteVehicleDocument(doc.id)
                                    documents = repository.getVehicleDocuments()
                                }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MutedText, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }
            }

            Spacer(modifier = Modifier.height(76.dp))
        }
    }

    if (showDocDialog) {
        val current = editingDoc
        var dType by remember(current, prefillType) { mutableStateOf(current?.docType ?: prefillType) }
        var dNumber by remember(current) { mutableStateOf(current?.docNumber.orEmpty()) }
        var dExpiry by remember(current) { mutableStateOf(current?.expiryDate.orEmpty()) }
        var dPhotoUri by remember(current) { mutableStateOf(current?.photoUri.orEmpty()) }
        var dNotes by remember(current) { mutableStateOf(current?.notes.orEmpty()) }

        val docPhotoPicker = rememberLauncherForActivityResult(
            ActivityResultContracts.PickVisualMedia()
        ) { uri ->
            if (uri != null) {
                dPhotoUri = copyDocImageToInternal(context, uri).orEmpty()
            }
        }

        fun presetMonths(months: Int): String {
            val cal = Calendar.getInstance()
            cal.add(Calendar.MONTH, months)
            return SimpleDateFormat("dd MMM yyyy", Locale.US).format(cal.time)
        }

        AlertDialog(
            onDismissRequest = { showDocDialog = false },
            containerColor = CardBackground,
            shape = RoundedCornerShape(20.dp),
            title = {
                Text(if (current == null) "Add Vehicle Document" else "Edit Document", color = TextPrimary, fontWeight = FontWeight.Bold)
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(quickDocTypes) { qt ->
                            FilterChip(
                                selected = dType == qt,
                                onClick = { dType = qt },
                                label = { Text(qt.substringBefore(" ("), fontSize = 11.sp) }
                            )
                        }
                    }
                    MotoTextField(value = dType, onValueChange = { dType = it }, label = "Document Type")
                    MotoTextField(value = dNumber, onValueChange = { dNumber = it }, label = "Document / Policy Number", placeholder = "e.g. KA-01-AB-1234")
                    MotoTextField(value = dExpiry, onValueChange = { dExpiry = it }, label = "Expiry Date (dd MMM yyyy)", placeholder = "e.g. 25 Nov 2027")

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(6 to "+6m PUC", 12 to "+1y Ins", 60 to "+5y").forEach { (m, label) ->
                            OutlinedButton(
                                onClick = { dExpiry = presetMonths(m) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                border = BorderStroke(1.dp, DividerBorderColor),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(label, color = ElectricCyan, fontSize = 10.sp)
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = { docPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        border = BorderStroke(1.dp, if (dPhotoUri.isNotBlank()) SuccessGreen else VibrantOrange),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = if (dPhotoUri.isNotBlank()) Icons.Default.VerifiedUser else Icons.Default.CameraAlt,
                            contentDescription = null,
                            tint = if (dPhotoUri.isNotBlank()) SuccessGreen else VibrantOrange,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (dPhotoUri.isNotBlank()) "Document Photo Attached ✓" else "Attach Document Photo",
                            color = if (dPhotoUri.isNotBlank()) SuccessGreen else VibrantOrange,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    MotoTextField(value = dNotes, onValueChange = { dNotes = it }, label = "Notes (optional)")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (dType.isNotBlank()) {
                            val updated = (current ?: VehicleDocument()).copy(
                                docType = dType.trim(),
                                docNumber = dNumber.trim(),
                                expiryDate = dExpiry.trim(),
                                photoUri = dPhotoUri,
                                notes = dNotes.trim()
                            )
                            repository.saveVehicleDocument(updated)
                            documents = repository.getVehicleDocuments()
                            showDocDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = VibrantOrange, contentColor = MidnightNavy),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Save", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDocDialog = false }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }

    previewPhotoUri?.let { uriStr ->
        val bmp = remember(uriStr) {
            try {
                context.contentResolver.openInputStream(Uri.parse(uriStr))?.use {
                    BitmapFactory.decodeStream(it)?.asImageBitmap()
                }
            } catch (_: Exception) {
                null
            }
        }
        AlertDialog(
            onDismissRequest = { previewPhotoUri = null },
            containerColor = CardBackground,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Stored Document Photo", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                if (bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = "Document Image",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                } else {
                    Text("Could not load attached photo file.", color = ErrorRed, fontSize = 13.sp)
                }
            },
            confirmButton = {
                TextButton(onClick = { previewPhotoUri = null }) { Text("Close", color = VibrantOrange) }
            }
        )
    }
}

private fun copyDocImageToInternal(context: Context, uri: Uri): String? {
    return try {
        val outFile = File(context.filesDir, "doc_${System.currentTimeMillis()}.jpg")
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(outFile).use { output -> input.copyTo(output) }
        }
        Uri.fromFile(outFile).toString()
    } catch (_: Exception) {
        null
    }
}
