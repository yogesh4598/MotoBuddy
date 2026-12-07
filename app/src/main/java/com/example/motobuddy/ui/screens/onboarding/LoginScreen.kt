package com.example.motobuddy.ui.screens.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.motobuddy.R
import com.example.motobuddy.navigation.Screen
import com.example.motobuddy.ui.components.MotoCard
import com.example.motobuddy.ui.components.MotoPhotoBanner
import com.example.motobuddy.ui.components.MotoPrimaryButton
import com.example.motobuddy.ui.components.MotoTextField
import com.example.motobuddy.ui.state.UiState
import com.example.motobuddy.ui.theme.*
import com.example.motobuddy.ui.viewmodel.AuthViewModel

@Composable
fun LoginScreen(
    navController: NavController,
    viewModel: AuthViewModel = viewModel()
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    val loginState by viewModel.loginState.collectAsState()
    val verifyState by viewModel.verifyState.collectAsState()
    val pendingEmail by viewModel.pendingVerificationEmail.collectAsState()
    val verificationInfo by viewModel.verificationInfoMessage.collectAsState()
    val isResending by viewModel.isResendingOtp.collectAsState()

    LaunchedEffect(loginState, verifyState) {
        if (loginState is UiState.Success || verifyState is UiState.Success) {
            navController.navigate(Screen.MainHost.route) {
                popUpTo(Screen.Login.route) { inclusive = true }
            }
        }
    }

    Scaffold(containerColor = MidnightNavy) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            MotoPhotoBanner(
                imageRes = R.drawable.img_trip_highway,
                badgeText = if (pendingEmail != null) "Email Verification" else "Rider Access",
                title = if (pendingEmail != null) "Verify Account" else "MotoBuddy Login",
                subtitle = if (pendingEmail != null) "Confirm inbox ownership with your 6-digit code" else "Connect to your rider account & garage",
                height = 180.dp,
                badgeIcon = Icons.AutoMirrored.Filled.Login
            )

            Spacer(modifier = Modifier.height(20.dp))

            if (pendingEmail != null) {
                EmailVerificationCard(
                    email = pendingEmail!!,
                    infoMessage = verificationInfo,
                    verifyState = verifyState,
                    isResending = isResending,
                    onSubmitCode = { code -> viewModel.submitVerificationOtp(code) },
                    onResendCode = { viewModel.resendVerificationOtp() },
                    onCancel = { viewModel.cancelVerification() }
                )
            } else {
                MotoCard {
                    MotoTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = "Email Address",
                        placeholder = "yourname@gmail.com",
                        leadingIcon = Icons.Default.Email,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    MotoTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = "Password",
                        leadingIcon = Icons.Default.Lock,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    if (loginState is UiState.Error) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 14.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(ErrorSurfaceBg)
                                .border(1.dp, ErrorRed.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                                .padding(12.dp)
                        ) {
                            Text(
                                text = (loginState as UiState.Error).message,
                                color = ErrorRed,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    MotoPrimaryButton(
                        text = "Login to MotoBuddy",
                        icon = Icons.AutoMirrored.Filled.Login,
                        onClick = { viewModel.login(email, password) },
                        isLoading = loginState is UiState.Loading
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            AuthServerSettingsCard(
                hasConnectionError = loginState is UiState.Error
            )

            Spacer(modifier = Modifier.height(10.dp))

            TextButton(onClick = { navController.navigate(Screen.Register.route) }) {
                Text(
                    text = "Don't have an account? Register here",
                    color = VibrantOrange,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
