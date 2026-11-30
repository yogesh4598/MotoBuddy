package com.example.motobuddy.ui.screens.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.motobuddy.data.local.AuthManager
import com.example.motobuddy.data.repository.MotoRepository
import com.example.motobuddy.ui.components.MotoCard
import com.example.motobuddy.ui.components.MotoPrimaryButton
import com.example.motobuddy.ui.components.MotoTextField
import com.example.motobuddy.ui.components.MotoTopBar
import com.example.motobuddy.ui.theme.*
import kotlinx.coroutines.launch

@Composable
fun EditProfileScreen(navController: NavController) {
    val context = LocalContext.current
    val authManager = remember { AuthManager(context) }
    val repository = remember { MotoRepository(context) }
    val coroutineScope = rememberCoroutineScope()

    var nameInput by remember { mutableStateOf(authManager.getUserName() ?: "") }
    var emailInput by remember { mutableStateOf(authManager.getUserEmail() ?: "") }

    var isLoading by remember { mutableStateOf(false) }
    var statusMsg by remember { mutableStateOf("") }

    Scaffold(
        containerColor = MidnightNavy,
        topBar = {
            MotoTopBar(
                title = "Edit Rider Profile",
                subtitle = "Account Identity",
                onBackClick = { navController.popBackStack() }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .imePadding()
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            MotoCard {
                MotoTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = "Rider Display Name",
                    leadingIcon = Icons.Default.Person
                )

                Spacer(modifier = Modifier.height(14.dp))

                MotoTextField(
                    value = emailInput,
                    onValueChange = { emailInput = it },
                    enabled = false,
                    label = "Registered Email (Primary Key)",
                    leadingIcon = Icons.Default.Email
                )

                Spacer(modifier = Modifier.height(22.dp))

                if (statusMsg.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 14.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(SuccessSurfaceBg)
                            .border(1.dp, SuccessGreen.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                            .padding(12.dp)
                    ) {
                        Text(statusMsg, color = SuccessGreen, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }

                MotoPrimaryButton(
                    text = "Save Changes",
                    icon = Icons.Default.Save,
                    isLoading = isLoading,
                    onClick = {
                        if (nameInput.isNotBlank()) {
                            coroutineScope.launch {
                                isLoading = true
                                statusMsg = ""
                                try {
                                    val newName = nameInput.trim()
                                    authManager.saveUserName(newName)
                                    val bike = repository.getMotorcycle()
                                    repository.saveMotorcycle(bike.copy(ownerName = newName))
                                    val synced = repository.updateUserProfileRemote(newName)
                                    statusMsg = if (synced) "✓ Profile updated & synced with server!" else "✓ Profile name updated locally!"
                                } catch (e: Exception) {
                                    statusMsg = "Profile updated locally!"
                                } finally {
                                    isLoading = false
                                }
                            }
                        }
                    }
                )
            }
        }
    }
}
