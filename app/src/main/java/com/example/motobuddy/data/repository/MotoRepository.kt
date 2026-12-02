package com.example.motobuddy.data.repository

import android.content.Context
import com.example.motobuddy.data.local.AuthManager
import com.example.motobuddy.data.mechanic.BikeSpecsCatalog
import com.example.motobuddy.data.model.EmergencyContact
import com.example.motobuddy.data.model.FuelEntry
import com.example.motobuddy.data.model.MaintenanceRecord
import com.example.motobuddy.data.model.Motorcycle
import com.example.motobuddy.data.model.RideTelemetrySummary
import com.example.motobuddy.data.model.RiderPreferences
import com.example.motobuddy.data.model.Trip
import com.example.motobuddy.data.model.VehicleDocument
import com.example.motobuddy.data.remote.RetrofitClient
import com.example.motobuddy.data.remote.dto.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class MotoRepository(private val context: Context) {
    private val prefs = context.getSharedPreferences("motobuddy_local_store", Context.MODE_PRIVATE)
    private val apiService = RetrofitClient.getApiService(context)

    init {
        migrateLegacySampleDataOnce()
    }

    private fun migrateLegacySampleDataOnce() {
        if (prefs.getBoolean("migrated_real_data_v2", false)) return
        val editor = prefs.edit()

        if (prefs.getInt("moto_odo", 0) == 14250 && !prefs.getBoolean("moto_odo_explicit", false)) {
            editor.putInt("moto_odo", 0)
        }

        prefs.getString("maintenance_list", null)?.let { raw ->
            try {
                val arr = JSONArray(raw)
                val kept = JSONArray()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val title = o.optString("title")
                    val date = o.optString("date")
                    val odo = o.optInt("odometerKm")
                    val isLegacySeed = (title == "Engine Oil & Filter Change" && date == "15 Oct 2026" && odo == 14000) ||
                        (title == "Chain Clean & Lube" && date == "22 Oct 2026" && odo == 14200) ||
                        (title == "Front Brake Pad Inspection" && date == "01 Sep 2026" && odo == 13500)
                    if (!isLegacySeed) kept.put(o)
                }
                editor.putString("maintenance_list", kept.toString())
            } catch (_: Exception) {}
        }

        prefs.getString("trips_list", null)?.let { raw ->
            try {
                val arr = JSONArray(raw)
                val kept = JSONArray()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val title = o.optString("title")
                    val date = o.optString("date")
                    val isLegacySeed = (title == "Pune to Mahabaleshwar Weekend Ride" && date == "01 Nov 2026") ||
                        (title == "Lonavala Monsoon Express" && date == "15 Oct 2026")
                    if (!isLegacySeed) kept.put(o)
                }
                editor.putString("trips_list", kept.toString())
            } catch (_: Exception) {}
        }

        prefs.getString("fuel_list", null)?.let { raw ->
            try {
                val arr = JSONArray(raw)
                val kept = JSONArray()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val date = o.optString("date")
                    val odo = o.optInt("odometerKm")
                    val notes = o.optString("notes")
                    val isLegacySeed = (date == "01 Nov 2026" && odo == 14250 && notes == "Full tank refill") ||
                        (date == "15 Oct 2026" && odo == 13900 && notes == "Highway fuel stop")
                    if (!isLegacySeed) kept.put(o)
                }
                editor.putString("fuel_list", kept.toString())
            } catch (_: Exception) {}
        }

        editor.putBoolean("migrated_real_data_v2", true).apply()
    }

    fun clearUserData() {
        prefs.edit().clear().apply()
    }

    fun resetGarageLogsForNewBike() {
        prefs.edit()
            .putString("maintenance_list", "[]")
            .putString("fuel_list", "[]")
            .apply()
    }

    // Motorcycle details
    suspend fun fetchMotorcyclesRemote(): Result<List<Motorcycle>> = withContext(Dispatchers.IO) {
        try {
            val response = apiService.getMotorcycles()
            if (response.isSuccessful && response.body()?.success == true) {
                val dtos = response.body()?.data ?: emptyList()
                val list = dtos.map { dto ->
                    Motorcycle(
                        make = dto.make,
                        model = dto.model,
                        year = dto.year,
                        odometerKm = dto.odometerKm,
                        ownerName = dto.ownerName ?: "Rider"
                    )
                }
                if (list.isNotEmpty()) {
                    saveMotorcycle(list.first())
                }
                Result.success(list)
            } else {
                Result.success(listOf(getMotorcycle()))
            }
        } catch (e: Exception) {
            Result.success(listOf(getMotorcycle()))
        }
    }

    fun getMotorcycle(): Motorcycle {
        val authManager = AuthManager(context)
        val defaultOwner = authManager.getUserName() ?: authManager.getUserEmail()?.substringBefore("@")?.replace(".", " ")?.replaceFirstChar { it.uppercase() } ?: "Rider"
        val make = prefs.getString("moto_make", "") ?: ""
        val model = prefs.getString("moto_model", "") ?: ""
        val year = prefs.getInt("moto_year", 2024)
        val odo = prefs.getInt("moto_odo", 0).coerceAtLeast(0)
        val owner = prefs.getString("moto_owner", defaultOwner) ?: defaultOwner
        return Motorcycle(make, model, year, odo, owner)
    }

    fun saveMotorcycle(moto: Motorcycle) {
        prefs.edit()
            .putString("moto_make", moto.make)
            .putString("moto_model", moto.model)
            .putInt("moto_year", moto.year)
            .putInt("moto_odo", moto.odometerKm.coerceAtLeast(0))
            .putBoolean("moto_odo_explicit", true)
            .putString("moto_owner", moto.ownerName)
            .apply()
        
        CoroutineScope(Dispatchers.IO).launch {
            try {
                apiService.addMotorcycle(
                    MotorcycleDto(
                        make = moto.make,
                        model = moto.model,
                        year = moto.year,
                        odometerKm = moto.odometerKm,
                        ownerName = moto.ownerName
                    )
                )
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun deleteMotorcycle(id: String) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                apiService.deleteMotorcycle(id)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    // Maintenance Records
    suspend fun fetchMaintenanceRecordsRemote(): Result<List<MaintenanceRecord>> = withContext(Dispatchers.IO) {
        try {
            val response = apiService.getMaintenanceRecords()
            if (response.isSuccessful && response.body()?.success == true) {
                val dtos = response.body()?.data ?: emptyList()
                val list = dtos.map { dto ->
                    MaintenanceRecord(
                        id = dto.id ?: UUID.randomUUID().toString(),
                        title = dto.title,
                        category = dto.category,
                        date = dto.date,
                        odometerKm = dto.odometerKm,
                        notes = dto.notes ?: "",
                        isCompleted = dto.isCompleted
                    )
                }
                if (list.isNotEmpty()) {
                    saveMaintenanceList(list)
                }
                Result.success(list)
            } else {
                Result.success(getMaintenanceRecords())
            }
        } catch (e: Exception) {
            Result.success(getMaintenanceRecords())
        }
    }

    fun getMaintenanceRecords(): List<MaintenanceRecord> {
        val jsonStr = prefs.getString("maintenance_list", null) ?: return emptyList()
        val list = mutableListOf<MaintenanceRecord>()
        try {
            val array = JSONArray(jsonStr)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                list.add(
                    MaintenanceRecord(
                        id = obj.getString("id"),
                        title = obj.getString("title"),
                        category = obj.getString("category"),
                        date = obj.getString("date"),
                        odometerKm = obj.getInt("odometerKm"),
                        notes = obj.optString("notes", ""),
                        isCompleted = obj.optBoolean("isCompleted", true)
                    )
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return list
    }

    fun addMaintenanceRecords(records: List<MaintenanceRecord>) {
        records.asReversed().forEach { addMaintenanceRecord(it) }
    }

    fun addMaintenanceRecord(record: MaintenanceRecord) {
        val list = getMaintenanceRecords().toMutableList()
        list.add(0, record)
        saveMaintenanceList(list)
        CoroutineScope(Dispatchers.IO).launch {
            try {
                apiService.addMaintenanceRecord(
                    MaintenanceDto(
                        id = record.id,
                        title = record.title,
                        category = record.category,
                        date = record.date,
                        odometerKm = record.odometerKm,
                        notes = record.notes,
                        isCompleted = record.isCompleted
                    )
                )
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun deleteMaintenanceRecord(id: String) {
        val list = getMaintenanceRecords().filter { it.id != id }
        saveMaintenanceList(list)
        CoroutineScope(Dispatchers.IO).launch {
            try {
                apiService.deleteMaintenanceRecord(id)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private fun saveMaintenanceList(list: List<MaintenanceRecord>) {
        val array = JSONArray()
        list.forEach { rec ->
            val obj = JSONObject().apply {
                put("id", rec.id)
                put("title", rec.title)
                put("category", rec.category)
                put("date", rec.date)
                put("odometerKm", rec.odometerKm)
                put("notes", rec.notes)
                put("isCompleted", rec.isCompleted)
            }
            array.put(obj)
        }
        prefs.edit().putString("maintenance_list", array.toString()).apply()
    }

    // Trips Persistence & Sync
    suspend fun fetchSavedTripsRemote(): Result<List<Trip>> = withContext(Dispatchers.IO) {
        try {
            val response = apiService.getTrips()
            if (response.isSuccessful && response.body()?.success == true) {
                val dtos = response.body()?.data ?: emptyList()
                val list = dtos.map { dto ->
                    Trip(
                        id = dto.id ?: UUID.randomUUID().toString(),
                        title = dto.title,
                        startLocation = dto.startLocation,
                        destination = dto.destination,
                        distanceKm = dto.distanceKm,
                        estDurationHours = dto.estDurationHours,
                        fuelCostEst = dto.fuelCostEst,
                        date = dto.date,
                        notes = dto.notes ?: ""
                    )
                }
                if (list.isNotEmpty()) {
                    saveTripList(list)
                }
                Result.success(list)
            } else {
                Result.success(getSavedTrips())
            }
        } catch (e: Exception) {
            Result.success(getSavedTrips())
        }
    }

    fun getSavedTrips(): List<Trip> {
        val jsonStr = prefs.getString("trips_list", null) ?: return emptyList()
        val list = mutableListOf<Trip>()
        try {
            val array = JSONArray(jsonStr)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                list.add(
                    Trip(
                        id = obj.getString("id"),
                        title = obj.getString("title"),
                        startLocation = obj.getString("startLocation"),
                        destination = obj.getString("destination"),
                        distanceKm = obj.getDouble("distanceKm"),
                        estDurationHours = obj.getDouble("estDurationHours"),
                        fuelCostEst = obj.getDouble("fuelCostEst"),
                        date = obj.getString("date"),
                        notes = obj.optString("notes", "")
                    )
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return list
    }

    fun addTrip(trip: Trip) {
        val list = getSavedTrips().toMutableList()
        list.add(0, trip)
        saveTripList(list)
        CoroutineScope(Dispatchers.IO).launch {
            try {
                apiService.addTrip(
                    TripDto(
                        title = trip.title,
                        startLocation = trip.startLocation,
                        destination = trip.destination,
                        distanceKm = trip.distanceKm,
                        estDurationHours = trip.estDurationHours,
                        fuelCostEst = trip.fuelCostEst,
                        date = trip.date,
                        notes = trip.notes
                    )
                )
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun deleteTrip(id: String) {
        val list = getSavedTrips().filter { it.id != id }
        saveTripList(list)
        prefs.edit().remove("trip_track_$id").apply()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                apiService.deleteTrip(id)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private fun saveTripList(list: List<Trip>) {
        val array = JSONArray()
        list.forEach { t ->
            val obj = JSONObject().apply {
                put("id", t.id)
                put("title", t.title)
                put("startLocation", t.startLocation)
                put("destination", t.destination)
                put("distanceKm", t.distanceKm)
                put("estDurationHours", t.estDurationHours)
                put("fuelCostEst", t.fuelCostEst)
                put("date", t.date)
                put("notes", t.notes)
            }
            array.put(obj)
        }
        prefs.edit().putString("trips_list", array.toString()).apply()
    }

    // Fuel Entries Persistence & Remote Sync
    suspend fun fetchFuelEntriesRemote(): Result<List<FuelEntry>> = withContext(Dispatchers.IO) {
        try {
            val response = apiService.getFuelEntries()
            if (response.isSuccessful && response.body()?.success == true) {
                val dtos = response.body()?.data ?: emptyList()
                val list = dtos.map { dto ->
                    FuelEntry(
                        id = dto.id ?: UUID.randomUUID().toString(),
                        date = dto.date,
                        odometerKm = dto.odometerKm,
                        liters = dto.liters,
                        pricePerLiter = dto.pricePerLiter,
                        totalCost = if (dto.totalCost > 0) dto.totalCost else (dto.liters * dto.pricePerLiter),
                        notes = dto.notes ?: ""
                    )
                }
                if (list.isNotEmpty()) {
                    saveFuelList(list)
                }
                Result.success(list)
            } else {
                Result.success(getFuelEntries())
            }
        } catch (e: Exception) {
            Result.success(getFuelEntries())
        }
    }

    fun getFuelEntries(): List<FuelEntry> {
        val jsonStr = prefs.getString("fuel_list", null) ?: return emptyList()
        val list = mutableListOf<FuelEntry>()
        try {
            val array = JSONArray(jsonStr)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                list.add(
                    FuelEntry(
                        id = obj.getString("id"),
                        date = obj.getString("date"),
                        odometerKm = obj.getInt("odometerKm"),
                        liters = obj.getDouble("liters"),
                        pricePerLiter = obj.getDouble("pricePerLiter"),
                        totalCost = obj.getDouble("totalCost"),
                        notes = obj.optString("notes", "")
                    )
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return list
    }

    fun addFuelEntry(entry: FuelEntry) {
        val list = getFuelEntries().toMutableList()
        list.add(0, entry)
        saveFuelList(list)
        CoroutineScope(Dispatchers.IO).launch {
            try {
                apiService.addFuelEntry(
                    FuelEntryDto(
                        date = entry.date,
                        odometerKm = entry.odometerKm,
                        liters = entry.liters,
                        pricePerLiter = entry.pricePerLiter,
                        totalCost = entry.totalCost,
                        notes = entry.notes
                    )
                )
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun deleteFuelEntry(id: String) {
        val list = getFuelEntries().filter { it.id != id }
        saveFuelList(list)
        CoroutineScope(Dispatchers.IO).launch {
            try {
                apiService.deleteFuelEntry(id)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private fun saveFuelList(list: List<FuelEntry>) {
        val array = JSONArray()
        list.forEach { f ->
            val obj = JSONObject().apply {
                put("id", f.id)
                put("date", f.date)
                put("odometerKm", f.odometerKm)
                put("liters", f.liters)
                put("pricePerLiter", f.pricePerLiter)
                put("totalCost", f.totalCost)
                put("notes", f.notes)
            }
            array.put(obj)
        }
        prefs.edit().putString("fuel_list", array.toString()).apply()
    }

    fun calculateAverageMileage(entries: List<FuelEntry>): Double {
        if (entries.size < 2) return 0.0
        val sorted = entries.sortedBy { it.odometerKm }
        val first = sorted.first()
        val last = sorted.last()
        val distance = last.odometerKm - first.odometerKm
        val totalLiters = sorted.drop(1).sumOf { it.liters }
        return if (totalLiters > 0 && distance > 0) (distance / totalLiters) else 0.0
    }

    fun getAverageMileageKmL(): Double {
        val logged = calculateAverageMileage(getFuelEntries())
        if (logged > 0.0) return logged
        val bike = getMotorcycle()
        return BikeSpecsCatalog.findEconomy(bike.make, bike.model).first
    }

    fun getLatestFuelPrice(): Double {
        val entries = getFuelEntries()
        val latestWithPrice = entries.firstOrNull { it.pricePerLiter > 0.0 }
        return latestWithPrice?.pricePerLiter ?: 0.0
    }

    fun estimateTripFuelCost(
        distanceKm: Double,
        mileageKmL: Double? = null,
        pricePerLiter: Double? = null
    ): Double {
        if (distanceKm <= 0.0) return 0.0
        val effMileage = (mileageKmL ?: getAverageMileageKmL()).coerceAtLeast(1.0)
        val effPrice = (pricePerLiter ?: getLatestFuelPrice())
        if (effPrice <= 0.0) return 0.0
        return (distanceKm / effMileage) * effPrice
    }

    fun incrementMotorcycleOdometer(addedKm: Int): Motorcycle {
        val current = getMotorcycle()
        if (addedKm <= 0) return current
        val updated = current.copy(odometerKm = current.odometerKm + addedKm)
        saveMotorcycle(updated)
        return updated
    }

    // AI Mechanic Remote Connection
    suspend fun getMechanicSessionsRemote(): Result<List<MechanicSessionDto>> = withContext(Dispatchers.IO) {
        try {
            val response = apiService.getMechanicSessions()
            if (response.isSuccessful && response.body()?.success == true) {
                Result.success(response.body()?.data ?: emptyList())
            } else {
                Result.failure(Exception(response.body()?.message ?: "Failed to get sessions"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createMechanicSessionRemote(title: String): Result<MechanicSessionDto> = withContext(Dispatchers.IO) {
        try {
            val response = apiService.createMechanicSession(mapOf("title" to title))
            if (response.isSuccessful && response.body()?.success == true && response.body()?.data != null) {
                Result.success(response.body()!!.data!!)
            } else {
                Result.failure(Exception(response.body()?.message ?: "Failed to create session"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getMechanicMessagesRemote(sessionId: String): Result<List<MechanicMessageDto>> = withContext(Dispatchers.IO) {
        try {
            val response = apiService.getMechanicMessages(sessionId)
            if (response.isSuccessful && response.body()?.success == true) {
                Result.success(response.body()?.data ?: emptyList())
            } else {
                Result.failure(Exception(response.body()?.message ?: "Failed to get messages"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun sendMechanicMessageRemote(message: String, model: String, sessionId: String?, odometerKm: Int? = null): Result<ChatResponseDto> = withContext(Dispatchers.IO) {
        try {
            val response = apiService.sendMechanicChatMessage(ChatRequestDto(message = message, motorcycleModel = model, sessionId = sessionId, odometerKm = odometerKm))
            val chatData = response.body()?.data
            if (response.isSuccessful && response.body()?.success == true && chatData != null) {
                Result.success(chatData)
            } else {
                Result.failure(Exception(response.body()?.message ?: "AI Service Error"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ICE Emergency Contacts Persistence
    fun getEmergencyContacts(): List<EmergencyContact> {
        val raw = prefs.getString("ice_contacts_list", null) ?: return emptyList()
        val list = mutableListOf<EmergencyContact>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(
                    EmergencyContact(
                        id = obj.getString("id"),
                        name = obj.getString("name"),
                        relationship = obj.optString("relationship", "Emergency"),
                        phone = obj.getString("phone")
                    )
                )
            }
        } catch (_: Exception) {
        }
        return list
    }

    fun saveEmergencyContact(contact: EmergencyContact) {
        val current = getEmergencyContacts().toMutableList()
        val idx = current.indexOfFirst { it.id == contact.id }
        if (idx >= 0) current[idx] = contact else current.add(0, contact)
        persistContacts(current)
    }

    fun deleteEmergencyContact(id: String) {
        persistContacts(getEmergencyContacts().filter { it.id != id })
    }

    private fun persistContacts(list: List<EmergencyContact>) {
        val arr = JSONArray()
        list.forEach { c ->
            arr.put(
                JSONObject().apply {
                    put("id", c.id)
                    put("name", c.name)
                    put("relationship", c.relationship)
                    put("phone", c.phone)
                }
            )
        }
        prefs.edit().putString("ice_contacts_list", arr.toString()).apply()
        syncRiderDataRemoteAsync()
    }

    // Vehicle Digital Documents Persistence
    fun getVehicleDocuments(): List<VehicleDocument> {
        val raw = prefs.getString("vehicle_documents_list", null) ?: return emptyList()
        val list = mutableListOf<VehicleDocument>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(
                    VehicleDocument(
                        id = obj.getString("id"),
                        docType = obj.getString("docType"),
                        docNumber = obj.optString("docNumber", ""),
                        expiryDate = obj.optString("expiryDate", ""),
                        photoUri = obj.optString("photoUri", ""),
                        notes = obj.optString("notes", "")
                    )
                )
            }
        } catch (_: Exception) {
        }
        return list
    }

    fun saveVehicleDocument(doc: VehicleDocument) {
        val current = getVehicleDocuments().toMutableList()
        val idx = current.indexOfFirst { it.id == doc.id }
        if (idx >= 0) current[idx] = doc else current.add(0, doc)
        persistDocuments(current)
    }

    fun deleteVehicleDocument(id: String) {
        persistDocuments(getVehicleDocuments().filter { it.id != id })
    }

    private fun persistDocuments(list: List<VehicleDocument>) {
        val arr = JSONArray()
        list.forEach { d ->
            arr.put(
                JSONObject().apply {
                    put("id", d.id)
                    put("docType", d.docType)
                    put("docNumber", d.docNumber)
                    put("expiryDate", d.expiryDate)
                    put("photoUri", d.photoUri)
                    put("notes", d.notes)
                }
            )
        }
        prefs.edit().putString("vehicle_documents_list", arr.toString()).apply()
        syncRiderDataRemoteAsync()
    }

    // Rider App Preferences Persistence
    fun getPreferences(): RiderPreferences {
        return RiderPreferences(
            useKm = prefs.getBoolean("pref_use_km", true),
            offlineMapCache = prefs.getBoolean("pref_offline_cache", true),
            weatherAlerts = prefs.getBoolean("pref_weather_alerts", true),
            maintenanceAlerts = prefs.getBoolean("pref_maint_alerts", true),
            cornerCoachAlerts = prefs.getBoolean("pref_corner_coach", true)
        )
    }

    fun savePreferences(preferences: RiderPreferences) {
        prefs.edit()
            .putBoolean("pref_use_km", preferences.useKm)
            .putBoolean("pref_offline_cache", preferences.offlineMapCache)
            .putBoolean("pref_weather_alerts", preferences.weatherAlerts)
            .putBoolean("pref_maint_alerts", preferences.maintenanceAlerts)
            .putBoolean("pref_corner_coach", preferences.cornerCoachAlerts)
            .apply()
        syncRiderDataRemoteAsync()
    }

    fun getVoiceMuted(): Boolean = prefs.getBoolean("pref_voice_muted", false)

    fun setVoiceMuted(muted: Boolean) {
        prefs.edit().putBoolean("pref_voice_muted", muted).apply()
    }

    fun savePendingTelemetry(summary: RideTelemetrySummary) {
        prefs.edit().putString("pending_ride_telemetry", summary.toJsonString()).apply()
    }

    fun peekPendingTelemetry(): RideTelemetrySummary? {
        return RideTelemetrySummary.fromJsonString(prefs.getString("pending_ride_telemetry", null))
    }

    fun clearPendingTelemetry() {
        prefs.edit().remove("pending_ride_telemetry").apply()
    }

    fun saveTripTrack(tripId: String, summary: RideTelemetrySummary) {
        prefs.edit().putString("trip_track_$tripId", summary.toJsonString()).apply()
    }

    fun getTripTrack(tripId: String): RideTelemetrySummary? {
        return RideTelemetrySummary.fromJsonString(prefs.getString("trip_track_$tripId", null))
    }

    suspend fun updateUserProfileRemote(name: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val response = apiService.updateUserProfile(UpdateProfileRequest(name = name))
            response.isSuccessful && response.body()?.success == true
        } catch (_: Exception) {
            false
        }
    }

    private fun syncRiderDataRemoteAsync() {
        CoroutineScope(Dispatchers.IO).launch {
            syncRiderBundleRemote()
        }
    }

    suspend fun syncRiderBundleRemote(): Boolean = withContext(Dispatchers.IO) {
        try {
            val contacts = getEmergencyContacts().map {
                EmergencyContactDto(id = it.id, name = it.name, relationship = it.relationship, phone = it.phone)
            }
            val docs = getVehicleDocuments().map {
                VehicleDocumentDto(
                    id = it.id,
                    docType = it.docType,
                    docNumber = it.docNumber,
                    expiryDate = it.expiryDate,
                    photoUri = it.photoUri,
                    notes = it.notes
                )
            }
            val p = getPreferences()
            val prefsDto = RiderPreferencesDto(
                useKm = p.useKm,
                offlineMapCache = p.offlineMapCache,
                weatherAlerts = p.weatherAlerts,
                maintenanceAlerts = p.maintenanceAlerts
            )
            val response = RetrofitClient.getApiService(context).saveRiderDataBundle(
                RiderDataBundleDto(
                    emergencyContacts = contacts,
                    vehicleDocuments = docs,
                    preferences = prefsDto
                )
            )
            response.isSuccessful && response.body()?.success == true
        } catch (_: Exception) {
            false
        }
    }

    suspend fun fetchRiderBundleRemote(): Boolean = withContext(Dispatchers.IO) {
        try {
            val response = RetrofitClient.getApiService(context).getRiderDataBundle()
            val data = response.body()?.data
            if (response.isSuccessful && response.body()?.success == true && data != null) {
                if (data.emergencyContacts.isNotEmpty() && getEmergencyContacts().isEmpty()) {
                    val mapped = data.emergencyContacts.map {
                        EmergencyContact(id = it.id.ifBlank { UUID.randomUUID().toString() }, name = it.name, relationship = it.relationship, phone = it.phone)
                    }
                    val arr = JSONArray()
                    mapped.forEach { c ->
                        arr.put(JSONObject().apply {
                            put("id", c.id)
                            put("name", c.name)
                            put("relationship", c.relationship)
                            put("phone", c.phone)
                        })
                    }
                    prefs.edit().putString("ice_contacts_list", arr.toString()).apply()
                }
                if (data.vehicleDocuments.isNotEmpty() && getVehicleDocuments().isEmpty()) {
                    val mapped = data.vehicleDocuments.map {
                        VehicleDocument(
                            id = it.id.ifBlank { UUID.randomUUID().toString() },
                            docType = it.docType,
                            docNumber = it.docNumber,
                            expiryDate = it.expiryDate,
                            photoUri = it.photoUri,
                            notes = it.notes
                        )
                    }
                    val arr = JSONArray()
                    mapped.forEach { d ->
                        arr.put(JSONObject().apply {
                            put("id", d.id)
                            put("docType", d.docType)
                            put("docNumber", d.docNumber)
                            put("expiryDate", d.expiryDate)
                            put("photoUri", d.photoUri)
                            put("notes", d.notes)
                        })
                    }
                    prefs.edit().putString("vehicle_documents_list", arr.toString()).apply()
                }
                data.preferences?.let { rp ->
                    prefs.edit()
                        .putBoolean("pref_use_km", rp.useKm)
                        .putBoolean("pref_offline_cache", rp.offlineMapCache)
                        .putBoolean("pref_weather_alerts", rp.weatherAlerts)
                        .putBoolean("pref_maint_alerts", rp.maintenanceAlerts)
                        .apply()
                }
                true
            } else {
                false
            }
        } catch (_: Exception) {
            false
        }
    }
}
