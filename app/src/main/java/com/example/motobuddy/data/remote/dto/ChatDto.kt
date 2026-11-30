package com.example.motobuddy.data.remote.dto

data class ChatRequestDto(
    val message: String,
    val motorcycleModel: String? = null,
    val sessionId: String? = null,
    val odometerKm: Int? = null
)

data class ChatResponseDto(
    val sessionId: String? = null,
    val reply: String,
    val isWarning: Boolean = false
)

data class MechanicSessionDto(
    val id: String,
    val title: String,
    val updatedAt: String
)

data class MechanicMessageDto(
    val id: String,
    val sessionId: String,
    val senderRole: String, // "USER" or "AI"
    val content: String,
    val timestamp: String
)
