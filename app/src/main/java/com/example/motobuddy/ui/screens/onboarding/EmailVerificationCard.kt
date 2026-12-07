package com.example.motobuddy.ui.screens.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.Password
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.motobuddy.ui.components.MotoCard
import com.example.motobuddy.ui.components.MotoPrimaryButton
import com.example.motobuddy.ui.components.MotoSecondaryButton
import com.example.motobuddy.ui.components.MotoTextField
import com.example.motobuddy.ui.state.UiState
import com.example.motobuddy.ui.theme.*

@Composable
fun EmailVerificationCard(
    email: String,
    infoMessage: String?,
    verifyState: UiState<*>,
    isResending: Boolean,
    onSubmitCode: (String) -> Unit,
    onResendCode: () -> Unit,
    onCancel: () -> Unit
) {
    var otpCode by remember(email) { mutableStateOf("") }

    MotoCard(borderColor = ElectricCyan.copy(alpha = 0.55f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(ElectricCyan.copy(alpha = 0.14f))
                    .border(1.dp, ElectricCyan.copy(alpha = 0.5f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                androidx.compose.material3.Icon(
                    imageVector = Icons.Default.MarkEmailRead,
                    contentDescription = "Verify Email",
                    tint = ElectricCyan,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Verify Your Email Inbox",
                    color = TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = email,
                    color = ElectricCyan,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        if (!infoMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(DarkGraphite)
                    .border(1.dp, ElectricCyan.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                    .padding(11.dp)
            ) {
                Text(
                    text = infoMessage,
                    color = TextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        MotoTextField(
            value = otpCode,
            onValueChange = { next ->
                otpCode = next.filter { it.isDigit() }.take(6)
            },
            label = "6-Digit Verification Code",
            placeholder = "e.g. 482910",
            leadingIcon = Icons.Default.Password,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            accentColor = ElectricCyan
        )

        Spacer(modifier = Modifier.height(14.dp))

        if (verifyState is UiState.Error) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(ErrorSurfaceBg)
                    .border(1.dp, ErrorRed.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                    .padding(12.dp)
            ) {
                Text(
                    text = verifyState.message,
                    color = ErrorRed,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        MotoPrimaryButton(
            text = "Verify Code & Sign In",
            icon = Icons.Default.MarkEmailRead,
            onClick = { onSubmitCode(otpCode) },
            isLoading = verifyState is UiState.Loading
        )

        Spacer(modifier = Modifier.height(10.dp))

        MotoSecondaryButton(
            text = if (isResending) "Sending Code..." else "Resend 6-Digit Code",
            icon = Icons.Default.Refresh,
            accentColor = ElectricCyan,
            enabled = !isResending && verifyState !is UiState.Loading,
            onClick = onResendCode
        )

        Spacer(modifier = Modifier.height(4.dp))

        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            TextButton(onClick = onCancel) {
                Text(
                    text = "Use a different email",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
