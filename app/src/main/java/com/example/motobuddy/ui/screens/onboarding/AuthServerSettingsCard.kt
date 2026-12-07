package com.example.motobuddy.ui.screens.onboarding

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.motobuddy.data.remote.ApiConstants
import com.example.motobuddy.ui.components.MotoTextField
import com.example.motobuddy.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun AuthServerSettingsCard(
    hasConnectionError: Boolean = false
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var expanded by remember(hasConnectionError) { mutableStateOf(hasConnectionError) }
    var hostInput by remember {
        mutableStateOf(ApiConstants.getConfiguredHostDisplay(context))
    }
    var activeUrl by remember {
        mutableStateOf(
            run {
                ApiConstants.init(context)
                ApiConstants.BASE_URL
            }
        )
    }
    var isReachable by remember { mutableStateOf<Boolean?>(null) }
    var isTesting by remember { mutableStateOf(false) }
    var statusNote by remember { mutableStateOf("") }

    fun testActiveHost() {
        scope.launch {
            isTesting = true
            val ok = withContext(Dispatchers.IO) {
                ApiConstants.isUrlReachable(activeUrl, timeoutMs = 2000)
            }
            isReachable = ok
            statusNote = if (ok) {
                "Connected cleanly to XAMPP"
            } else {
                "Unreachable — tap Auto-Find or ensure phone & PC share Wi-Fi"
            }
            isTesting = false
        }
    }

    LaunchedEffect(activeUrl) {
        testActiveHost()
    }

    LaunchedEffect(hasConnectionError) {
        if (hasConnectionError) expanded = true
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = CardBackground,
        border = BorderStroke(
            1.dp,
            when {
                hasConnectionError -> VibrantOrange.copy(alpha = 0.65f)
                isReachable == true -> SuccessGreen.copy(alpha = 0.45f)
                else -> DividerBorderColor
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Dns,
                        contentDescription = null,
                        tint = if (isReachable == true) SuccessGreen else ElectricCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "XAMPP Server",
                                color = TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            val pillColor = when {
                                isTesting -> ElectricCyan
                                isReachable == true -> SuccessGreen
                                isReachable == false -> WarningYellow
                                else -> TextSecondary
                            }
                            Text(
                                text = when {
                                    isTesting -> "CHECKING"
                                    isReachable == true -> "ONLINE"
                                    isReachable == false -> "OFFLINE"
                                    else -> "..."
                                },
                                color = pillColor,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(pillColor.copy(alpha = 0.16f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = activeUrl,
                            color = TextSecondary,
                            fontSize = 10.sp
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = "Toggle server settings",
                    tint = TextSecondary
                )
            }

            if (expanded) {
                Spacer(modifier = Modifier.height(10.dp))
                MotoTextField(
                    value = hostInput,
                    onValueChange = { hostInput = it },
                    label = "PC IP or Host",
                    placeholder = "e.g. ${ApiConstants.PC_IPV4_ADDRESS}"
                )
                if (statusNote.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = statusNote,
                        color = if (isReachable == true) SuccessGreen else WarningYellow,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            val clean = hostInput.trim()
                                .replace(" (Auto Emulator)", "")
                                .replace(" (Default LAN)", "")
                            ApiConstants.setCustomHost(context, clean)
                            activeUrl = ApiConstants.BASE_URL
                            testActiveHost()
                        },
                        enabled = !isTesting,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricCyan,
                            contentColor = MidnightNavy
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Apply Host", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                isTesting = true
                                val working = withContext(Dispatchers.IO) {
                                    ApiConstants.discoverWorkingBaseUrl(context)
                                }
                                if (working != null) {
                                    if (working.equals(ApiConstants.PHYSICAL_DEVICE_BASE_URL, ignoreCase = true) ||
                                        working.equals(ApiConstants.EMULATOR_BASE_URL, ignoreCase = true)
                                    ) {
                                        ApiConstants.setCustomHost(context, null)
                                    } else {
                                        ApiConstants.setCustomHost(context, working)
                                    }
                                    hostInput = ApiConstants.getConfiguredHostDisplay(context)
                                    activeUrl = ApiConstants.BASE_URL
                                    isReachable = true
                                    statusNote = "Found working XAMPP at $activeUrl"
                                } else {
                                    isReachable = false
                                    statusNote = "No host responded. Verify Apache & same Wi-Fi, then enter PC IPv4."
                                }
                                isTesting = false
                            }
                        },
                        enabled = !isTesting,
                        border = BorderStroke(1.dp, VibrantOrange.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Auto-Find", color = VibrantOrange, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                TextButton(
                    onClick = {
                        ApiConstants.setCustomHost(context, null)
                        hostInput = ApiConstants.getConfiguredHostDisplay(context)
                        activeUrl = ApiConstants.BASE_URL
                        testActiveHost()
                    },
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text("Reset to Auto (${ApiConstants.PC_IPV4_ADDRESS})", color = TextSecondary, fontSize = 11.sp)
                }
            }
        }
    }
}
