package com.example.motobuddy.ui.screens.safety

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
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
import com.example.motobuddy.data.model.EmergencyContact
import com.example.motobuddy.data.repository.MotoRepository
import com.example.motobuddy.ui.components.MotoCard
import com.example.motobuddy.ui.components.MotoPrimaryButton
import com.example.motobuddy.ui.components.MotoSectionHeader
import com.example.motobuddy.ui.components.MotoStatusCard
import com.example.motobuddy.ui.components.MotoTextField
import com.example.motobuddy.ui.components.MotoTopBar
import com.example.motobuddy.ui.theme.*

@Composable
fun EmergencyContactsScreen(navController: NavController) {
    val context = LocalContext.current
    val repository = remember { MotoRepository(context) }

    var contacts by remember { mutableStateOf(repository.getEmergencyContacts()) }
    var editingContact by remember { mutableStateOf<EmergencyContact?>(null) }
    var showDialog by remember { mutableStateOf(false) }

    fun dialContact(phone: String) {
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))
        context.startActivity(intent)
    }

    Scaffold(
        containerColor = MidnightNavy,
        topBar = {
            MotoTopBar(
                title = "ICE Emergency Contacts",
                subtitle = "${contacts.size} Saved Contact(s)",
                onBackClick = { navController.popBackStack() },
                actions = {
                    IconButton(onClick = {
                        editingContact = null
                        showDialog = true
                    }) {
                        Icon(Icons.Default.Add, contentDescription = "Add Contact", tint = VibrantOrange)
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingContact = null
                    showDialog = true
                },
                containerColor = VibrantOrange,
                contentColor = MidnightNavy,
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add ICE Contact")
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
            Spacer(modifier = Modifier.height(14.dp))

            MotoSectionHeader(
                title = "In Case of Emergency (ICE)",
                actionText = "+ Add",
                onActionClick = {
                    editingContact = null
                    showDialog = true
                }
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                "Saved contacts receive your live GPS location when you trigger an Emergency SOS alert.",
                color = TextSecondary,
                fontSize = 13.sp,
                lineHeight = 19.sp
            )

            Spacer(modifier = Modifier.height(18.dp))

            if (contacts.isEmpty()) {
                MotoStatusCard(
                    icon = Icons.Default.Person,
                    title = "No Emergency Contacts Added",
                    message = "Add family members, riding buddies, or roadside assistance numbers so SOS alerts can reach them instantly.",
                    accentColor = VibrantOrange,
                    actionLabel = "Add Emergency Contact",
                    onActionClick = {
                        editingContact = null
                        showDialog = true
                    }
                )
            } else {
                contacts.forEach { contact ->
                    MotoCard(borderColor = ElectricCyan.copy(alpha = 0.35f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(DarkGraphite)
                                        .border(1.dp, VibrantOrange.copy(alpha = 0.5f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Person, contentDescription = contact.name, tint = VibrantOrange, modifier = Modifier.size(22.dp))
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(contact.relationship.uppercase(), color = VibrantOrange, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(contact.name, color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                    Text(contact.phone, color = ElectricCyan, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                            Row {
                                IconButton(onClick = {
                                    editingContact = contact
                                    showDialog = true
                                }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit", tint = ElectricCyan, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = {
                                    repository.deleteEmergencyContact(contact.id)
                                    contacts = repository.getEmergencyContacts()
                                }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MutedText, modifier = Modifier.size(18.dp))
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        MotoPrimaryButton(
                            text = "Call ${contact.name}",
                            icon = Icons.Default.Call,
                            modifier = Modifier.height(44.dp),
                            onClick = { dialContact(contact.phone) }
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                }
            }

            Spacer(modifier = Modifier.height(76.dp))
        }
    }

    if (showDialog) {
        val current = editingContact
        var name by remember(current) { mutableStateOf(current?.name.orEmpty()) }
        var relationship by remember(current) { mutableStateOf(current?.relationship ?: "Family") }
        var phone by remember(current) { mutableStateOf(current?.phone.orEmpty()) }

        AlertDialog(
            onDismissRequest = { showDialog = false },
            containerColor = CardBackground,
            shape = RoundedCornerShape(20.dp),
            title = {
                Text(
                    text = if (current == null) "Add Emergency Contact" else "Edit Contact",
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    MotoTextField(value = name, onValueChange = { name = it }, label = "Full Name", placeholder = "e.g. Rohan Sharma")
                    MotoTextField(value = relationship, onValueChange = { relationship = it }, label = "Relationship", placeholder = "e.g. Family / Riding Buddy")
                    MotoTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = "Phone Number",
                        placeholder = "e.g. +91 98765 43210",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank() && phone.isNotBlank()) {
                            val updated = (current ?: EmergencyContact()).copy(
                                name = name.trim(),
                                relationship = relationship.trim().ifBlank { "Emergency" },
                                phone = phone.trim()
                            )
                            repository.saveEmergencyContact(updated)
                            contacts = repository.getEmergencyContacts()
                            showDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = VibrantOrange, contentColor = MidnightNavy),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Save Contact", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}
