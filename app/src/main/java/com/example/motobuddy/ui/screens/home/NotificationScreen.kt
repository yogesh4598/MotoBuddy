package com.example.motobuddy.ui.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AltRoute
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.ClearAll
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WbCloudy
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.motobuddy.data.mechanic.SmartGarageIntelligence
import com.example.motobuddy.data.model.DocExpiryStatus
import com.example.motobuddy.data.repository.MotoRepository
import com.example.motobuddy.mapping.LocationHelper
import com.example.motobuddy.navigation.Screen
import com.example.motobuddy.ui.components.MotoCard
import com.example.motobuddy.ui.components.MotoStatusCard
import com.example.motobuddy.ui.components.MotoTopBar
import com.example.motobuddy.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class NotificationItem(
    val title: String,
    val message: String,
    val timestamp: String,
    val icon: ImageVector,
    val iconColor: Color,
    val route: String? = null
)

@Composable
fun NotificationScreen(navController: NavController) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val repository = remember { MotoRepository(context) }
    val client = remember { OkHttpClient() }

    val notifications = remember { mutableStateListOf<NotificationItem>() }
    var isLoading by remember { mutableStateOf(true) }

    fun loadRealtimeNotifications() {
        coroutineScope.launch {
            isLoading = true
            val itemsList = mutableListOf<NotificationItem>()
            val timeNow = SimpleDateFormat("hh:mm a", Locale.US).format(Date())
            val riderPrefs = repository.getPreferences()

            // 1. Fetch Realtime Weather via Open-Meteo if enabled in App Preferences
            if (riderPrefs.weatherAlerts) {
                try {
                val loc = if (LocationHelper.hasLocationPermission(context)) {
                    LocationHelper.getCurrentLocation(context)
                } else null
                val lat = loc?.latitude ?: 18.5204
                val lon = loc?.longitude ?: 73.8567
                val locLabel = if (loc != null) {
                    LocationHelper.getPlaceName(context, loc.latitude, loc.longitude)
                } else {
                    "Pune Region"
                }

                val weatherItems = withContext(Dispatchers.IO) {
                    val url = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,precipitation,rain,weather_code,wind_speed_10m,visibility&hourly=precipitation_probability&forecast_days=1"
                    val request = Request.Builder()
                        .url(url)
                        .header("User-Agent", "MotoBuddyAndroid/1.0 (contact@motobuddy.app)")
                        .build()

                    client.newCall(request).execute().use { response ->
                        val result = mutableListOf<NotificationItem>()
                        if (response.isSuccessful) {
                            val body = response.body?.string()
                            if (!body.isNullOrBlank()) {
                                val json = JSONObject(body)
                                val current = json.optJSONObject("current")
                                val hourly = json.optJSONObject("hourly")
                                if (current != null) {
                                    val temp = current.optDouble("temperature_2m", Double.NaN)
                                    val wind = current.optDouble("wind_speed_10m", Double.NaN)
                                    val rain = current.optDouble("rain", 0.0)
                                    val code = current.optInt("weather_code", 0)
                                    val visMeters = if (current.has("visibility")) current.optDouble("visibility", Double.NaN) else Double.NaN
                                    val currentTimeStr = current.optString("time", "")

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

                                    val isWet = rain > 0.1 || code in 51..67
                                    val tempStr = if (!temp.isNaN()) String.format(Locale.US, "%.1f°C", temp) else "--°C"
                                    val windStr = if (!wind.isNaN()) String.format(Locale.US, "%.1f km/h", wind) else "-- km/h"
                                    val rainStr = if (rainProb != null) " · Rain: $rainProb%" else ""

                                    result.add(
                                        NotificationItem(
                                            title = if (isWet) "WET ROAD WEATHER ALERT" else "LIVE RIDING WEATHER",
                                            message = "$locLabel: $tempStr, Wind $windStr$rainStr. ${if (isWet) "Ride with caution — wet tarmac detected." else "Clear conditions for riding."}",
                                            timestamp = "Live · $timeNow",
                                            icon = if (isWet) Icons.Default.WbCloudy else Icons.Default.WbSunny,
                                            iconColor = if (isWet) ErrorRed else ElectricCyan,
                                            route = Screen.WeatherRoadConditions.route
                                        )
                                    )

                                    if ((!wind.isNaN() && wind >= 25.0) || (!visMeters.isNaN() && visMeters < 4000.0) || (rainProb != null && rainProb >= 40)) {
                                        result.add(
                                            NotificationItem(
                                                title = "WEATHER CAUTION",
                                                message = "Elevated crosswinds ($windStr) or precipitation risk ($rainProb%). Check route forecast before departure.",
                                                timestamp = "Live · $timeNow",
                                                icon = Icons.Default.Warning,
                                                iconColor = WarningYellow,
                                                route = Screen.WeatherRoadConditions.route
                                            )
                                        )
                                    }
                                }
                            }
                        }
                        result
                    }
                }
                itemsList.addAll(weatherItems)
            } catch (e: Exception) {
                itemsList.add(
                    NotificationItem(
                        title = "WEATHER SYNC",
                        message = "Unable to reach live weather server. Tap to open Weather & Road Conditions.",
                        timestamp = timeNow,
                        icon = Icons.Default.WbCloudy,
                        iconColor = MutedText,
                        route = Screen.WeatherRoadConditions.route
                    )
                )
            }
            }

            // 2. Real Motorcycle Service & Digital Document Expiry Reminders
            val moto = repository.getMotorcycle()
            val odo = moto.odometerKm
            if (riderPrefs.maintenanceAlerts) {
                val records = repository.getMaintenanceRecords()
                val forecasts = SmartGarageIntelligence.forecastComponentHealth(moto, records)
                val warnings = forecasts.filter {
                    it.isWarning && it.hasBillBasis && it.remainingKm != null && it.healthPercent != null
                }
                if (warnings.isNotEmpty()) {
                    warnings.forEach { warn ->
                        val hp = warn.healthPercent ?: 0
                        val rem = warn.remainingKm ?: 0
                        itemsList.add(
                            NotificationItem(
                                title = if (rem == 0) "SERVICE DUE NOW" else "SERVICE DUE SOON",
                                message = "${moto.displayTitle()}: ${warn.componentName} ($hp% left · ${riderPrefs.formatOdometer(rem)} remaining · ${warn.basisDescription}).",
                                timestamp = "Garage AI",
                                icon = Icons.Default.Build,
                                iconColor = if (hp <= 15) ErrorRed else VibrantOrange,
                                route = Screen.MaintenanceSchedule.route
                            )
                        )
                    }
                } else {
                    val billed = forecasts.filter { it.hasBillBasis && it.remainingKm != null }
                    val nextItem = billed.minByOrNull { it.remainingKm ?: Int.MAX_VALUE }
                    val nextRem = nextItem?.remainingKm
                    val message = if (nextItem != null && nextRem != null) {
                        "${moto.displayTitle()} is healthy at ${riderPrefs.formatOdometer(odo)}. Next check: ${nextItem.componentName} in ${riderPrefs.formatOdometer(nextRem)}."
                    } else {
                        "${moto.displayTitle()} (${riderPrefs.formatOdometer(odo)}): Upload a previous or upcoming service bill in Garage to track wear alerts."
                    }
                    itemsList.add(
                        NotificationItem(
                            title = if (nextItem != null) "MAINTENANCE STATUS" else "UPLOAD SERVICE BILL",
                            message = message,
                            timestamp = "Garage",
                            icon = Icons.Default.Build,
                            iconColor = if (nextItem != null) SuccessGreen else WarningYellow,
                            route = if (nextItem != null) Screen.MaintenanceSchedule.route else Screen.MyBike.route
                        )
                    )
                }

                // Real Document Expiry Alerts (RC / Insurance / PUC / DL)
                val docs = repository.getVehicleDocuments()
                docs.forEach { doc ->
                    val (status, daysLeft) = doc.computeExpiryStatus()
                    if (status == DocExpiryStatus.EXPIRED || status == DocExpiryStatus.EXPIRING_SOON) {
                        val suffix = if (daysLeft != null && daysLeft < 0) {
                            "expired ${-daysLeft} day(s) ago on ${doc.expiryDate}."
                        } else {
                            "expiring in ${daysLeft ?: 0} day(s) (${doc.expiryDate})."
                        }
                        itemsList.add(
                            NotificationItem(
                                title = if (status == DocExpiryStatus.EXPIRED) "DOCUMENT EXPIRED" else "DOCUMENT EXPIRING SOON",
                                message = "${doc.docType} ${if (doc.docNumber.isNotBlank()) "(${doc.docNumber}) " else ""}is $suffix",
                                timestamp = "Documents",
                                icon = Icons.Default.Warning,
                                iconColor = if (status == DocExpiryStatus.EXPIRED) ErrorRed else WarningYellow,
                                route = Screen.BikeDocuments.route
                            )
                        )
                    }
                }
            }

            // 3. Real Fuel Economy, AI Anomaly & Trip Notifications from MotoRepository
            val fuelLogs = repository.fetchFuelEntriesRemote().getOrDefault(repository.getFuelEntries())
            val avgMileage = repository.calculateAverageMileage(fuelLogs)
            val fuelAnomaly = SmartGarageIntelligence.analyzeFuelEconomy(fuelLogs, moto)
            if (fuelAnomaly.hasAnomaly) {
                itemsList.add(
                    NotificationItem(
                        title = "AI FUEL ANOMALY (-${fuelAnomaly.dropPercent}%)",
                        message = fuelAnomaly.summary,
                        timestamp = "AI Monitor",
                        icon = Icons.Default.Warning,
                        iconColor = ErrorRed,
                        route = Screen.FuelCostCalculator.route
                    )
                )
            }
            itemsList.add(
                NotificationItem(
                    title = "FUEL ECONOMY",
                    message = String.format(Locale.US, "Average mileage is %.1f km/L across %d refuel log(s).", avgMileage, fuelLogs.size),
                    timestamp = "Fuel Log",
                    icon = Icons.Default.LocalGasStation,
                    iconColor = VibrantOrange,
                    route = Screen.FuelCostCalculator.route
                )
            )

            val savedTrips = repository.fetchSavedTripsRemote().getOrDefault(repository.getSavedTrips())
            savedTrips.firstOrNull()?.let { trip ->
                itemsList.add(
                    NotificationItem(
                        title = "SAVED ROUTE READY",
                        message = "${trip.startLocation} → ${trip.destination} (${trip.distanceKm.toInt()} km · Est. ₹${trip.fuelCostEst.toInt()} fuel).",
                        timestamp = trip.date,
                        icon = Icons.AutoMirrored.Filled.AltRoute,
                        iconColor = ElectricCyan,
                        route = Screen.TripHistory.route
                    )
                )
            }

            notifications.clear()
            notifications.addAll(itemsList)
            isLoading = false
        }
    }

    LaunchedEffect(Unit) {
        loadRealtimeNotifications()
    }

    Scaffold(
        containerColor = MidnightNavy,
        topBar = {
            MotoTopBar(
                title = "Notifications",
                subtitle = if (isLoading) "Syncing live alerts..." else "${notifications.size} live alerts",
                onBackClick = { navController.popBackStack() },
                actions = {
                    IconButton(onClick = { loadRealtimeNotifications() }) {
                        Icon(imageVector = Icons.Default.Refresh, contentDescription = "Refresh", tint = VibrantOrange)
                    }
                    if (notifications.isNotEmpty()) {
                        IconButton(onClick = { notifications.clear() }) {
                            Icon(imageVector = Icons.Default.ClearAll, contentDescription = "Clear All", tint = TextSecondary)
                        }
                    }
                }
            )
        }
    ) { paddingValues ->
        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = VibrantOrange)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Fetching live weather & ride alerts...", color = TextSecondary, fontSize = 13.sp)
                }
            }
        } else if (notifications.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                MotoStatusCard(
                    icon = Icons.Default.NotificationsNone,
                    title = "All Caught Up",
                    message = "No active alerts. Tap below to refresh live weather and garage notifications.",
                    accentColor = VibrantOrange,
                    actionLabel = "Refresh Live Alerts",
                    onActionClick = { loadRealtimeNotifications() }
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item { Spacer(modifier = Modifier.height(6.dp)) }

                items(notifications) { item ->
                    MotoCard(
                        borderColor = item.iconColor.copy(alpha = 0.35f),
                        onClick = item.route?.let { targetRoute ->
                            { navController.navigate(targetRoute) }
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(DarkGraphite)
                                    .border(1.dp, item.iconColor.copy(alpha = 0.5f), RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = item.title,
                                    tint = item.iconColor,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = item.title,
                                        color = item.iconColor,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp
                                    )
                                    Text(
                                        text = item.timestamp,
                                        color = MutedText,
                                        fontSize = 10.sp
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = item.message,
                                    color = TextPrimary,
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp
                                )
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(32.dp)) }
            }
        }
    }
}
