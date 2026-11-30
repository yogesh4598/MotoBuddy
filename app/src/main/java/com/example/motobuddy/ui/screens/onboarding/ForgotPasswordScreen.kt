package com.example.motobuddy.ui.screens.onboarding

import android.util.Patterns
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.motobuddy.ui.components.MotoCard
import com.example.motobuddy.ui.components.MotoPrimaryButton
import com.example.motobuddy.ui.components.MotoTextField
import com.example.motobuddy.ui.components.MotoTopBar
import com.example.motobuddy.ui.theme.*

@Composable
fun ForgotPasswordScreen(navController: NavController) {
    var emailInput by remember { mutableStateOf("") }
    var successMsg by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf("") }

    Scaffold(
        containerColor = MidnightNavy,
        topBar = {
            MotoTopBar(
                title = "Reset Password",
                subtitle = "Account Recovery",
                onBackClick = { navController.popBackStack() }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .imePadding()
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(20.dp))

            MotoCard {
                Text(
                    text = "Reset Your Rider Account Password",
                    color = TextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Enter your registered email address below. We'll send a password reset code to recover your account.",
                    color = TextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )

                Spacer(modifier = Modifier.height(22.dp))

                MotoTextField(
                    value = emailInput,
                    onValueChange = { emailInput = it },
                    label = "Registered Email Address",
                    leadingIcon = Icons.Default.Email
                )

                Spacer(modifier = Modifier.height(20.dp))

                if (successMsg.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 14.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(SuccessSurfaceBg)
                            .border(1.dp, SuccessGreen.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                            .padding(12.dp)
                    ) {
                        Text("✓ $successMsg", color = SuccessGreen, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }

                if (errorMsg.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 14.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(ErrorSurfaceBg)
                            .border(1.dp, ErrorRed.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                            .padding(12.dp)
                    ) {
                        Text(errorMsg, color = ErrorRed, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }

                MotoPrimaryButton(
                    text = "Send Reset Link",
                    icon = Icons.Default.LockReset,
                    onClick = {
                        val trimmed = emailInput.trim()
                        if (trimmed.isBlank() || !Patterns.EMAIL_ADDRESS.matcher(trimmed).matches()) {
                            errorMsg = "Please enter a valid email address."
                            successMsg = ""
                        } else {
                            errorMsg = ""
                            successMsg = "Password reset instructions sent to $trimmed!"
                        }
                    }
                )
            }
        }
    }
}
