package com.example.motobuddy.data.remote.api

import com.example.motobuddy.data.remote.dto.*
import retrofit2.Response
import retrofit2.http.*

interface MotoBuddyApiService {

    @POST("api/v1/auth/login.php")
    suspend fun login(@Body request: LoginRequest): Response<ApiResponse<AuthResponseData>>

    @POST("api/v1/auth/register.php")
    suspend fun register(@Body request: RegisterRequest): Response<ApiResponse<AuthResponseData>>

    @POST("api/v1/auth/verify_otp.php")
    suspend fun verifyOtp(@Body request: VerifyOtpRequest): Response<ApiResponse<AuthResponseData>>

    @POST("api/v1/auth/resend_otp.php")
    suspend fun resendOtp(@Body request: ResendOtpRequest): Response<ApiResponse<AuthResponseData>>

    @POST("api/v1/auth/logout.php")
    suspend fun logout(): Response<ApiResponse<Unit>>

    @GET("api/v1/user/profile.php")
    suspend fun getUserProfile(): Response<ApiResponse<UserProfileDto>>

    @POST("api/v1/user/profile.php")
    suspend fun updateUserProfile(@Body request: UpdateProfileRequest): Response<ApiResponse<UserProfileDto>>

    @GET("api/v1/user/rider_data.php")
    suspend fun getRiderDataBundle(): Response<ApiResponse<RiderDataBundleDto>>

    @POST("api/v1/user/rider_data.php")
    suspend fun saveRiderDataBundle(@Body bundle: RiderDataBundleDto): Response<ApiResponse<RiderDataBundleDto>>

    @GET("api/v1/motorcycles/index.php")
    suspend fun getMotorcycles(): Response<ApiResponse<List<MotorcycleDto>>>

    @POST("api/v1/motorcycles/index.php")
    suspend fun addMotorcycle(@Body motorcycle: MotorcycleDto): Response<ApiResponse<MotorcycleDto>>

    @DELETE("api/v1/motorcycles/index.php")
    suspend fun deleteMotorcycle(@Query("id") id: String): Response<ApiResponse<Unit>>

    @GET("api/v1/trips/index.php")
    suspend fun getTrips(): Response<ApiResponse<List<TripDto>>>

    @POST("api/v1/trips/index.php")
    suspend fun addTrip(@Body trip: TripDto): Response<ApiResponse<TripDto>>

    @DELETE("api/v1/trips/index.php")
    suspend fun deleteTrip(@Query("id") id: String): Response<ApiResponse<Unit>>

    @GET("api/v1/maintenance/index.php")
    suspend fun getMaintenanceRecords(): Response<ApiResponse<List<MaintenanceDto>>>

    @POST("api/v1/maintenance/index.php")
    suspend fun addMaintenanceRecord(@Body record: MaintenanceDto): Response<ApiResponse<MaintenanceDto>>

    @DELETE("api/v1/maintenance/index.php")
    suspend fun deleteMaintenanceRecord(@Query("id") id: String): Response<ApiResponse<Unit>>

    @POST("api/v1/mechanic/chat.php")
    suspend fun sendMechanicChatMessage(@Body request: ChatRequestDto): Response<ApiResponse<ChatResponseDto>>

    @GET("api/v1/mechanic/sessions.php")
    suspend fun getMechanicSessions(): Response<ApiResponse<List<MechanicSessionDto>>>

    @POST("api/v1/mechanic/sessions.php")
    suspend fun createMechanicSession(@Body body: Map<String, String>): Response<ApiResponse<MechanicSessionDto>>

    @GET("api/v1/mechanic/messages.php")
    suspend fun getMechanicMessages(@Query("session_id") sessionId: String): Response<ApiResponse<List<MechanicMessageDto>>>

    @GET("api/v1/fuel/index.php")
    suspend fun getFuelEntries(): Response<ApiResponse<List<FuelEntryDto>>>

    @POST("api/v1/fuel/index.php")
    suspend fun addFuelEntry(@Body entry: FuelEntryDto): Response<ApiResponse<FuelEntryDto>>

    @DELETE("api/v1/fuel/index.php")
    suspend fun deleteFuelEntry(@Query("id") id: String): Response<ApiResponse<Unit>>


}
