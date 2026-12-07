package com.example.motobuddy.data.remote.dto

data class LoginRequest(
    val email: String,
    val password: String
)

data class RegisterRequest(
    val name: String,
    val email: String,
    val password: String
)

data class VerifyOtpRequest(
    val email: String,
    val code: String
)

data class ResendOtpRequest(
    val email: String
)

data class AuthResponseData(
    val token: String?,
    val user: UserProfileDto?,
    val requiresVerification: Boolean = false,
    val email: String? = null,
    val mailDelivered: Boolean? = null
)

data class UserProfileDto(
    val id: String?,
    val name: String?,
    val email: String?
)

data class UpdateProfileRequest(
    val name: String
)

data class EmergencyContactDto(
    val id: String = "",
    val name: String = "",
    val relationship: String = "Family",
    val phone: String = ""
)

data class VehicleDocumentDto(
    val id: String = "",
    val docType: String = "",
    val docNumber: String = "",
    val expiryDate: String = "",
    val photoUri: String = "",
    val notes: String = ""
)

data class RiderPreferencesDto(
    val useKm: Boolean = true,
    val offlineMapCache: Boolean = true,
    val weatherAlerts: Boolean = true,
    val maintenanceAlerts: Boolean = true
)

data class RiderDataBundleDto(
    val emergencyContacts: List<EmergencyContactDto> = emptyList(),
    val vehicleDocuments: List<VehicleDocumentDto> = emptyList(),
    val preferences: RiderPreferencesDto? = null
)
