package com.example.motobuddy.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.motobuddy.data.mechanic.BikeSpecsCatalog
import com.example.motobuddy.data.mechanic.MechanicKnowledgeEngine
import com.example.motobuddy.data.mechanic.SmartGarageIntelligence
import com.example.motobuddy.data.mechanic.WearInspectionResult
import com.example.motobuddy.data.remote.dto.MechanicSessionDto
import com.example.motobuddy.data.repository.MotoRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ChatMessage(
    val sender: String, // "USER", "AI", or "SYSTEM"
    val text: String,
    val isWarning: Boolean = false,
    val isError: Boolean = false,
    val isOffline: Boolean = false
)

class MechanicViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = MotoRepository(application)

    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _isSending = MutableStateFlow(false)
    val isSending: StateFlow<Boolean> = _isSending.asStateFlow()

    private val _isLoadingHistory = MutableStateFlow(false)
    val isLoadingHistory: StateFlow<Boolean> = _isLoadingHistory.asStateFlow()

    private val _sessions = MutableStateFlow<List<MechanicSessionDto>>(emptyList())
    val sessions: StateFlow<List<MechanicSessionDto>> = _sessions.asStateFlow()

    private var currentSessionId: String? = null
    private var initialSessionsReady = false
    private var queuedInitialPrompt: String? = null

    val motorcycle
        get() = repository.getMotorcycle()

    val bikeSpec
        get() = BikeSpecsCatalog.findSpec(motorcycle.make, motorcycle.model)

    val maintenanceWarnings
        get() = SmartGarageIntelligence.forecastComponentHealth(motorcycle, repository.getMaintenanceRecords())
            .filter { it.isWarning }

    val fuelAnomaly
        get() = SmartGarageIntelligence.analyzeFuelEconomy(repository.getFuelEntries(), motorcycle)

    init {
        loadSessions()
    }

    fun loadSessions() {
        viewModelScope.launch {
            val result = repository.getMechanicSessionsRemote()
            if (result.isSuccess) {
                val list = result.getOrNull() ?: emptyList()
                _sessions.value = list
                if (list.isNotEmpty() && currentSessionId == null && queuedInitialPrompt == null) {
                    loadSessionMessages(list.first().id)
                } else if (list.isEmpty()) {
                    startNewSession()
                }
            } else if (queuedInitialPrompt == null) {
                showInitialGreeting()
            }
            initialSessionsReady = true
            queuedInitialPrompt?.let { pending ->
                queuedInitialPrompt = null
                sendMessage(pending)
            }
        }
    }

    fun submitIncomingPrompt(prompt: String) {
        val clean = prompt.trim()
        if (clean.isBlank()) return
        if (!initialSessionsReady) {
            currentSessionId = null
            showInitialGreeting()
            queuedInitialPrompt = clean
        } else {
            sendMessage(clean)
        }
    }

    fun loadSessionMessages(sessionId: String) {
        currentSessionId = sessionId
        viewModelScope.launch {
            _isLoadingHistory.value = true
            val result = repository.getMechanicMessagesRemote(sessionId)
            if (result.isSuccess) {
                val dbMsgs = result.getOrNull() ?: emptyList()
                if (dbMsgs.isEmpty()) {
                    showInitialGreeting()
                } else {
                    _messages.value = dbMsgs.map {
                        ChatMessage(
                            sender = it.senderRole,
                            text = it.content,
                            isWarning = it.content.contains("⚠️")
                        )
                    }
                }
            } else {
                _messages.update {
                    it + ChatMessage("SYSTEM", "Could not load history.", isError = true)
                }
            }
            _isLoadingHistory.value = false
        }
    }

    fun startNewSession() {
        currentSessionId = null
        showInitialGreeting()
        viewModelScope.launch {
            val moto = repository.getMotorcycle()
            val result = repository.createMechanicSessionRemote("Diagnostic for ${moto.make} ${moto.model}")
            if (result.isSuccess) {
                currentSessionId = result.getOrNull()?.id
                loadSessions()
            }
        }
    }

    private fun showInitialGreeting() {
        val moto = repository.getMotorcycle()
        val spec = bikeSpec
        _messages.value = listOf(
            ChatMessage(
                sender = "AI",
                text = "Hello! I am your MotoBuddy Diagnostic Assistant for your ${moto.make} ${moto.model} (${moto.odometerKm} km).\n\n• 16-Domain Fault Diagnostics & Visual Part Inspection (Tyres, Chain, Spark Plug, Brakes, Fork Seals & Dash Lights)\n• Factory Specs: ${spec.engineOilGrade}, Chain ${spec.chainSlackMm}, ${spec.coldTyrePsiFront}/${spec.coldTyrePsiRear} PSI\n\nDescribe a symptom, ask for torque/fluid specs, or tap the Camera / Mic icons above."
            )
        )
    }

    fun recordVisualInspectionInChat(res: WearInspectionResult) {
        val summary = buildString {
            appendLine("📷 VISUAL DIAGNOSTIC REPORT: ${res.target.label.uppercase()} (${res.conditionLabel})")
            appendLine("Health Score: ${res.healthScore}% · Engine: ${res.source}")
            appendLine()
            appendLine("Findings: ${res.findings}")
            append("Action: ${res.recommendedAction}")
        }
        _messages.update { current ->
            current + ChatMessage(sender = "AI", text = summary, isWarning = res.isWarning)
        }
        if (res.suggestedChatPrompt.isNotBlank()) {
            sendMessage(res.suggestedChatPrompt)
        }
    }

    fun sendMessage(userText: String) {
        val trimmed = userText.trim()
        if (trimmed.isBlank() || _isSending.value) return

        val currentMoto = repository.getMotorcycle()
        val maintenanceRecords = repository.getMaintenanceRecords()

        _isSending.value = true
        _messages.update { current ->
            current + ChatMessage(sender = "USER", text = trimmed)
        }

        viewModelScope.launch {
            if (currentSessionId == null) {
                val sessionRes = repository.createMechanicSessionRemote("Diagnostic for ${currentMoto.make} ${currentMoto.model}")
                if (sessionRes.isSuccess) {
                    currentSessionId = sessionRes.getOrNull()?.id
                    loadSessions()
                }
            }

            val result = repository.sendMechanicMessageRemote(
                message = trimmed,
                model = "${currentMoto.make} ${currentMoto.model}",
                sessionId = currentSessionId,
                odometerKm = currentMoto.odometerKm
            )

            _isSending.value = false

            if (result.isSuccess) {
                val data = result.getOrNull()
                if (data != null) {
                    if (data.sessionId != null && currentSessionId == null) {
                        currentSessionId = data.sessionId
                        loadSessions()
                    }
                    _messages.update { current ->
                        current + ChatMessage(sender = "AI", text = data.reply, isWarning = data.isWarning)
                    }
                }
            } else {
                _messages.update { current ->
                    current + ChatMessage(
                        sender = "SYSTEM",
                        text = "Backend AI unreachable — using MotoBuddy On-Device 16-Domain Diagnostic Knowledge Base.",
                        isError = true
                    )
                }

                val fallbackResponse = MechanicKnowledgeEngine.diagnoseOffline(
                    query = trimmed,
                    motorcycle = currentMoto,
                    maintenanceRecords = maintenanceRecords
                )
                _messages.update { current ->
                    current + fallbackResponse
                }
            }
        }
    }

    fun clearChat() {
        if (_isSending.value) return
        startNewSession()
    }
}
