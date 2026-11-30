package com.example.motobuddy.ui.screens.safety

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.motobuddy.ui.components.MotoCard
import com.example.motobuddy.ui.components.MotoPrimaryButton
import com.example.motobuddy.ui.components.MotoSectionHeader
import com.example.motobuddy.ui.components.MotoTopBar
import com.example.motobuddy.ui.theme.*

@Composable
fun AccidentAssistanceScreen(navController: NavController) {
    val context = LocalContext.current

    fun dialNumber(num: String) {
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$num"))
        context.startActivity(intent)
    }

    Scaffold(
        containerColor = MidnightNavy,
        topBar = {
            MotoTopBar(
                title = "Accident Assistance Guide",
                subtitle = "Emergency Protocol",
                onBackClick = { navController.popBackStack() }
            )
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

            MotoCard(
                containerColor = ErrorSurfaceBg,
                borderColor = ErrorRed
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = Icons.Default.Warning, contentDescription = "Alert", tint = ErrorRed, modifier = Modifier.size(22.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("EMERGENCY PROTOCOL ACTIVE", color = ErrorRed, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    "In case of serious injury or collision, dial emergency response immediately.",
                    color = TextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )

                Spacer(modifier = Modifier.height(16.dp))

                MotoPrimaryButton(
                    text = "Call 112 National Emergency",
                    icon = Icons.Default.Call,
                    containerColor = ErrorRed,
                    contentColor = TextPrimary,
                    onClick = { dialNumber("112") }
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            MotoSectionHeader(title = "Step-by-Step Checklist")
            Spacer(modifier = Modifier.height(12.dp))

            val steps = listOf(
                "1. Move to Safety" to "If conscious and able, move out of active road lanes. Turn on hazard lights.",
                "2. Check Injuries" to "Check yourself and fellow riders for bleeding or head impacts. Keep helmet on if neck injury is suspected.",
                "3. Call Ambulance / Police" to "Dial 112 or 108 for medical ambulance assistance.",
                "4. Document Scene" to "Photograph damage, license plates, road conditions, and collision location.",
                "5. Notify Emergency Contact" to "Inform your designated MotoBuddy emergency contact and insurance provider."
            )

            steps.forEach { (step, desc) ->
                MotoCard {
                    Text(step, color = VibrantOrange, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(desc, color = TextPrimary, fontSize = 13.sp, lineHeight = 18.sp)
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
