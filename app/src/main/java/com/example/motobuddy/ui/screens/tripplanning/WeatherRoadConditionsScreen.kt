package com.example.motobuddy.ui.screens.tripplanning

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.motobuddy.R
import com.example.motobuddy.mapping.LocationHelper
import com.example.motobuddy.ui.components.MotoSectionHeader
import com.example.motobuddy.ui.components.MotoStatTile
import com.example.motobuddy.ui.components.MotoStatusCard
import com.example.motobuddy.ui.components.MotoTopBar
import com.example.motobuddy.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.Locale

data class OpenMeteoWeatherData(
    val locationName: String,
    val temperature: Double,
    val apparentTemp: Double,
    val humidity: Int,
    val windSpeed: Double,
    val rainProbPercentage: Int?,
    val visibilityKm: Double?,
    val conditionText: String,
    val isWetRoadCaution: Boolean
)

@Composable
fun WeatherRoadConditionsScreen(navController: NavController) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val client = remember { OkHttpClient() }

    var selectedLocationName by remember { mutableStateOf("Pune (Western Ghats)") }
    var currentLat by remember { mutableStateOf(18.5204) }
    var currentLon by remember { mutableStateOf(73.8567) }

    var weatherData by remember { mutableStateOf<OpenMeteoWeatherData?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun requestGpsLocation() {
        coroutineScope.launch {
            isLoading = true
            val loc = LocationHelper.getCurrentLocation(context)
            if (loc != null) {
                currentLat = loc.latitude
                currentLon = loc.longitude
                selectedLocationName = LocationHelper.getPlaceName(context, loc.latitude, loc.longitude)
            } else {
                errorMessage = "GPS location unavailable. Ensure Location/GPS services are enabled."
                isLoading = false
            }
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            requestGpsLocation()
        } else {
            errorMessage = "Location permission denied. You can still select a region manually."
        }
    }

    fun fetchWeatherFromOpenMeteo(lat: Double, lon: Double, locName: String) {
        coroutineScope.launch {
            isLoading = true
            errorMessage = null
            try {
                val url = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,relative_humidity_2m,apparent_temperature,precipitation,rain,weather_code,wind_speed_10m,visibility&hourly=precipitation_probability&forecast_days=1"
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", "MotoBuddyAndroid/1.0 (contact@motobuddy.app)")
                    .build()

                val result = withContext(Dispatchers.IO) {
                    client.newCall(request).execute().use { response ->
                        if (response.isSuccessful) {
                            val body = response.body?.string()
                            if (!body.isNullOrBlank()) {
                                val json = JSONObject(body)
                                val current = json.optJSONObject("current")
                                val hourly = json.optJSONObject("hourly")

                                if (current != null) {
                                    val temp = current.optDouble("temperature_2m", Double.NaN)
                                    val appTemp = current.optDouble("apparent_temperature", Double.NaN)
                                    val humidity = current.optInt("relative_humidity_2m", -1)
                                    val wind = current.optDouble("wind_speed_10m", Double.NaN)
                                    val currentTimeStr = current.optString("time", "")
                                    val visibilityMeters = if (current.has("visibility")) current.optDouble("visibility", Double.NaN) else Double.NaN
                                    val rain = current.optDouble("rain", 0.0)
                                    val code = current.optInt("weather_code", 0)

                                    var rainProb: Int? = null
                                    if (hourly != null && hourly.has("precipitation_probability") && hourly.has("time")) {
                                        val timeArray = hourly.optJSONArray("time")
                                        val probsArray = hourly.optJSONArray("precipitation_probability")
                                        if (timeArray != null && probsArray != null) {
                                            var matchIdx = 0
                                            for (i in 0 until timeArray.length()) {
                                                if (timeArray.optString(i).startsWith(currentTimeStr.take(13))) {
                                                    matchIdx = i
                                                    break
                                                }
                                            }
                                            if (matchIdx < probsArray.length()) {
                                                val p = probsArray.optInt(matchIdx, -1)
                                                if (p >= 0) rainProb = p
                                            }
                                        }
                                    }

                                    val condition = when {
                                        rain > 0.1 || code in 51..67 -> "Rain / Wet Road Conditions"
                                        code in 1..3 -> "Partly Cloudy · Normal Visibility"
                                        else -> "Clear & Dry Riding Weather"
                                    }
                                    val isCaution = rain > 0.1 || code in 51..67
                                    val visKm = if (!visibilityMeters.isNaN()) visibilityMeters / 1000.0 else null

                                    OpenMeteoWeatherData(
                                        locationName = locName,
                                        temperature = temp,
                                        apparentTemp = appTemp,
                                        humidity = humidity,
                                        windSpeed = wind,
                                        rainProbPercentage = rainProb,
                                        visibilityKm = visKm,
                                        conditionText = condition,
                                        isWetRoadCaution = isCaution
                                    )
                                } else null
                            } else null
                        } else null
                    }
                }

                if (result != null) {
                    weatherData = result
                } else {
                    errorMessage = "Failed to parse Open-Meteo weather response."
                }
            } catch (e: Exception) {
                errorMessage = "Network error: Unable to connect to Open-Meteo weather service."
            } finally {
                isLoading = false
            }
        }
    }

    LaunchedEffect(currentLat, currentLon, selectedLocationName) {
        fetchWeatherFromOpenMeteo(currentLat, currentLon, selectedLocationName)
    }

    Scaffold(
        containerColor = MidnightNavy,
        topBar = {
            MotoTopBar(
                title = "Weather & Road Conditions",
                subtitle = "Open-Meteo Live Forecast",
                onBackClick = { navController.popBackStack() },
                actions = {
                    IconButton(onClick = { fetchWeatherFromOpenMeteo(currentLat, currentLon, selectedLocationName) }) {
                        Icon(imageVector = Icons.Default.Refresh, contentDescription = "Refresh", tint = VibrantOrange)
                    }
                }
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

            MotoSectionHeader(
                title = "Select Riding Region",
                actionText = "Use Device GPS",
                onActionClick = {
                    if (LocationHelper.hasLocationPermission(context)) {
                        requestGpsLocation()
                    } else {
                        locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                    }
                }
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AssistChip(
                    onClick = {
                        selectedLocationName = "Pune Ghats"
                        currentLat = 18.5204
                        currentLon = 73.8567
                    },
                    label = { Text("Pune Ghats", fontSize = 11.sp, color = TextPrimary, fontWeight = FontWeight.SemiBold) },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = if (selectedLocationName.contains("Pune")) VibrantOrange.copy(alpha = 0.2f) else CardBackground
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (selectedLocationName.contains("Pune")) VibrantOrange else DividerBorderColor
                    )
                )
                AssistChip(
                    onClick = {
                        selectedLocationName = "Mahabaleshwar Pass"
                        currentLat = 17.9237
                        currentLon = 73.6586
                    },
                    label = { Text("Mahabaleshwar", fontSize = 11.sp, color = TextPrimary, fontWeight = FontWeight.SemiBold) },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = if (selectedLocationName.contains("Mahabaleshwar")) VibrantOrange.copy(alpha = 0.2f) else CardBackground
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (selectedLocationName.contains("Mahabaleshwar")) VibrantOrange else DividerBorderColor
                    )
                )
                AssistChip(
                    onClick = {
                        selectedLocationName = "Lonavala Highway"
                        currentLat = 18.7557
                        currentLon = 73.4091
                    },
                    label = { Text("Lonavala", fontSize = 11.sp, color = TextPrimary, fontWeight = FontWeight.SemiBold) },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = if (selectedLocationName.contains("Lonavala")) VibrantOrange.copy(alpha = 0.2f) else CardBackground
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (selectedLocationName.contains("Lonavala")) VibrantOrange else DividerBorderColor
                    )
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = VibrantOrange)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("Querying live Open-Meteo weather API...", color = TextSecondary, fontSize = 12.sp)
                    }
                }
            } else if (errorMessage != null || weatherData == null) {
                MotoStatusCard(
                    icon = Icons.Default.Warning,
                    title = "Weather Connection Error",
                    message = errorMessage ?: "Unable to retrieve weather data.",
                    accentColor = ErrorRed,
                    actionLabel = "Retry Open-Meteo Query",
                    onActionClick = { fetchWeatherFromOpenMeteo(currentLat, currentLon, selectedLocationName) }
                )
            } else {
                val data = weatherData!!

                // Atmospheric Real-Life Riding Weather Hero Card
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .border(1.dp, ElectricCyan.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_weather_riding),
                        contentDescription = "Riding Weather",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        MidnightNavy.copy(alpha = 0.65f),
                                        MidnightNavy.copy(alpha = 0.92f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.MyLocation, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = data.locationName.uppercase(),
                                color = ElectricCyan,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.2.sp
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))

                        if (!data.temperature.isNaN()) {
                            Text(
                                text = String.format(Locale.US, "%.1f°C", data.temperature),
                                color = TextPrimary,
                                fontSize = 52.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        if (!data.apparentTemp.isNaN()) {
                            Text(
                                text = "Feels like ${String.format(Locale.US, "%.1f°C", data.apparentTemp)}",
                                color = TextSecondary,
                                fontSize = 13.sp
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (data.isWetRoadCaution) ErrorSurfaceBg else SuccessSurfaceBg)
                                .border(
                                    1.dp,
                                    if (data.isWetRoadCaution) ErrorRed else SuccessGreen,
                                    RoundedCornerShape(12.dp)
                                )
                                .padding(12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = data.conditionText,
                                color = if (data.isWetRoadCaution) ErrorRed else SuccessGreen,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (data.rainProbPercentage != null) {
                        MotoStatTile(
                            label = "Rain Prob.",
                            value = "${data.rainProbPercentage}%",
                            icon = Icons.Default.WaterDrop,
                            accentColor = ElectricCyan,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (!data.windSpeed.isNaN()) {
                        MotoStatTile(
                            label = "Wind Speed",
                            value = String.format(Locale.US, "%.1f km/h", data.windSpeed),
                            icon = Icons.Default.Air,
                            accentColor = VibrantOrange,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (data.humidity >= 0) {
                        MotoStatTile(
                            label = "Humidity",
                            value = "${data.humidity}%",
                            icon = Icons.Default.Thermostat,
                            accentColor = ElectricCyan,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (data.visibilityKm != null) {
                        MotoStatTile(
                            label = "Visibility",
                            value = String.format(Locale.US, "%.1f km", data.visibilityKm),
                            icon = Icons.Default.CloudQueue,
                            accentColor = SuccessGreen,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}
