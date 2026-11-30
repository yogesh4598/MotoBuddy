package com.example.motobuddy.ui.screens.home

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.motobuddy.navigation.Screen
import com.example.motobuddy.ui.components.MotoCard
import com.example.motobuddy.ui.components.MotoPrimaryButton
import com.example.motobuddy.ui.components.MotoSecondaryButton
import com.example.motobuddy.ui.components.MotoSectionHeader
import com.example.motobuddy.ui.components.MotoTopBar
import com.example.motobuddy.ui.state.UiState
import com.example.motobuddy.ui.theme.*
import com.example.motobuddy.ui.viewmodel.AuthViewModel

@Composable
fun SettingsScreen(
    navController: NavController,
    authViewModel: AuthViewModel = viewModel()
) {
    var showLogoutDialog by remember { mutableStateOf(false) }
    val logoutState by authViewModel.logoutState.collectAsState()

    LaunchedEffect(logoutState) {
        if (logoutState is UiState.Success) {
            authViewModel.resetLogoutState()
            navController.navigate(Screen.Login.route) {
                popUpTo(0) { inclusive = true }
            }
        }
    }

    Scaffold(
        containerColor = MidnightNavy,
        topBar = {
            MotoTopBar(
                title = "Settings & Preferences",
                subtitle = "Account & App Controls",
                onBackClick = { navController.popBackStack() }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                MotoCard {
                    MotoSectionHeader(title = "Rider & App Preferences")
                    Spacer(modifier = Modifier.height(12.dp))
                    MotoSecondaryButton(
                        text = "App Preferences (Units & Alerts)",
                        accentColor = ElectricCyan,
                        onClick = { navController.navigate(Screen.AppPreferences.route) }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    MotoSecondaryButton(
                        text = "Edit Rider Profile & Bike",
                        accentColor = VibrantOrange,
                        onClick = { navController.navigate(Screen.EditProfile.route) }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    MotoSecondaryButton(
                        text = "Badges & Achievements",
                        accentColor = VibrantOrange,
                        onClick = { navController.navigate(Screen.Achievements.route) }
                    )
                }

                MotoCard {
                    MotoSectionHeader(title = "Safety & Documents")
                    Spacer(modifier = Modifier.height(12.dp))
                    MotoSecondaryButton(
                        text = "ICE Emergency Contacts",
                        accentColor = ErrorRed,
                        onClick = { navController.navigate(Screen.EmergencyContacts.route) }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    MotoSecondaryButton(
                        text = "Digital Vehicle Documents",
                        accentColor = ElectricCyan,
                        onClick = { navController.navigate(Screen.BikeDocuments.route) }
                    )
                }

                MotoCard {
                    MotoSectionHeader(title = "Account & Security")
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Signed-in session is synced with your MotoBuddy rider garage, saved trips, and AI mechanic history.",
                        color = TextSecondary,
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    MotoPrimaryButton(
                        text = "Log Out of Account",
                        icon = Icons.AutoMirrored.Filled.ExitToApp,
                        onClick = { showLogoutDialog = true },
                        containerColor = ErrorRed,
                        contentColor = TextPrimary
                    )
                }
            }
        }
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            containerColor = CardBackground,
            shape = RoundedCornerShape(20.dp),
            title = { Text(text = "Log out?", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = "Are you sure you want to log out of your MotoBuddy account?",
                    color = TextSecondary,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutDialog = false
                        authViewModel.performLogout()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    if (logoutState is UiState.Loading) {
                        CircularProgressIndicator(color = TextPrimary, modifier = Modifier.size(18.dp))
                    } else {
                        Text(text = "Log Out", color = TextPrimary, fontWeight = FontWeight.Bold)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text(text = "Cancel", color = TextSecondary)
                }
            }
        )
    }
}
