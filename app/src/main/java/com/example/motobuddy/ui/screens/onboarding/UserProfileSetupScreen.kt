package com.example.motobuddy.ui.screens.onboarding

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsBike
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.example.motobuddy.R
import com.example.motobuddy.data.model.Motorcycle
import com.example.motobuddy.data.repository.MotoRepository
import com.example.motobuddy.navigation.Screen
import com.example.motobuddy.ui.components.MotoCard
import com.example.motobuddy.ui.components.MotoPhotoBanner
import com.example.motobuddy.ui.components.MotoPrimaryButton
import com.example.motobuddy.ui.components.MotoTextField
import com.example.motobuddy.ui.components.MotoTopBar
import com.example.motobuddy.ui.theme.*

@Composable
fun UserProfileSetupScreen(navController: NavController) {
    val context = LocalContext.current
    val repository = remember { MotoRepository(context) }

    var makeInput by remember { mutableStateOf("Royal Enfield") }
    var modelInput by remember { mutableStateOf("Himalayan 411") }
    var yearInput by remember { mutableStateOf("2022") }
    var odoInput by remember { mutableStateOf("14250") }

    Scaffold(
        containerColor = MidnightNavy,
        topBar = {
            MotoTopBar(
                title = "Initial Motorcycle Setup",
                subtitle = "Configure Your Garage",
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
            Spacer(modifier = Modifier.height(14.dp))

            MotoPhotoBanner(
                imageRes = R.drawable.img_garage_motorcycle,
                badgeText = "Garage Setup",
                title = "Setup Your Primary Bike",
                subtitle = "Personalize fuel estimates, service alerts & diagnostics",
                height = 160.dp,
                badgeIcon = Icons.AutoMirrored.Filled.DirectionsBike
            )

            Spacer(modifier = Modifier.height(18.dp))

            MotoCard {
                MotoTextField(
                    value = makeInput,
                    onValueChange = { makeInput = it },
                    label = "Manufacturer / Make"
                )
                Spacer(modifier = Modifier.height(14.dp))
                MotoTextField(
                    value = modelInput,
                    onValueChange = { modelInput = it },
                    label = "Model Name"
                )
                Spacer(modifier = Modifier.height(14.dp))
                MotoTextField(
                    value = yearInput,
                    onValueChange = { yearInput = it },
                    label = "Model Year",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                Spacer(modifier = Modifier.height(14.dp))
                MotoTextField(
                    value = odoInput,
                    onValueChange = { odoInput = it },
                    label = "Current Odometer Reading (km)",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )

                Spacer(modifier = Modifier.height(22.dp))

                MotoPrimaryButton(
                    text = "Complete Setup & Enter App",
                    icon = Icons.Default.Check,
                    onClick = {
                        val year = yearInput.toIntOrNull() ?: 2022
                        val odo = odoInput.toIntOrNull() ?: 14250
                        val moto = Motorcycle(
                            make = if (makeInput.isNotBlank()) makeInput.trim() else "Royal Enfield",
                            model = if (modelInput.isNotBlank()) modelInput.trim() else "Himalayan 411",
                            year = year,
                            odometerKm = odo
                        )
                        repository.saveMotorcycle(moto)
                        navController.navigate(Screen.MainHost.route) {
                            popUpTo(0) { inclusive = true }
                        }
                    }
                )
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}
