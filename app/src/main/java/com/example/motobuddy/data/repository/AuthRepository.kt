package com.example.motobuddy.data.repository

import android.content.Context
import com.example.motobuddy.data.local.AuthManager
import com.example.motobuddy.data.remote.ApiConstants
import com.example.motobuddy.data.remote.RetrofitClient
import com.example.motobuddy.data.remote.dto.LoginRequest
import com.example.motobuddy.data.remote.dto.RegisterRequest
import com.example.motobuddy.data.remote.dto.ResendOtpRequest
import com.example.motobuddy.data.remote.dto.UserProfileDto
import com.example.motobuddy.data.remote.dto.VerifyOtpRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import retrofit2.Response
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class VerificationRequiredException(
    val email: String,
    val mailDelivered: Boolean,
    message: String
) : Exception(message)

class AuthRepository(private val context: Context) {
    private fun apiService() = RetrofitClient.getApiService(context)
    val authManager = AuthManager(context)

    private fun parseErrorBody(response: Response<*>): Exception {
        return try {
            val errorJson = response.errorBody()?.string()
            if (!errorJson.isNullOrBlank() && errorJson.trim().startsWith("{")) {
                val jsonObject = JSONObject(errorJson)
                val msg = jsonObject.optString("message", "Server error (${response.code()})")
                val dataObj = jsonObject.optJSONObject("data")
                if (dataObj != null && dataObj.optBoolean("requiresVerification", false)) {
                    val email = dataObj.optString("email", "")
                    val delivered = dataObj.optBoolean("mailDelivered", false)
                    VerificationRequiredException(email, delivered, msg)
                } else {
                    Exception(msg)
                }
            } else {
                Exception("Server error (${response.code()}): ${response.message()}")
            }
        } catch (e: Exception) {
            Exception("Server error (${response.code()}): ${response.message()}")
        }
    }

    private fun formatConnectionError(e: Exception): String {
        val baseUrl = ApiConstants.BASE_URL
        return when (e) {
            is SocketTimeoutException ->
                "Connection timed out reaching $baseUrl. Check Windows Firewall (port 80) or verify your PC IP in App Preferences."
            is ConnectException, is UnknownHostException ->
                "Cannot connect to server at $baseUrl (${e.javaClass.simpleName}). Ensure XAMPP Apache is running and your device is on the same network."
            else ->
                "Server communication error at $baseUrl: ${e.localizedMessage ?: e.javaClass.simpleName}"
        }
    }

    private fun ensureReachableServerHost() {
        ApiConstants.init(context)
        val current = ApiConstants.BASE_URL
        if (!ApiConstants.isUrlReachable(current, timeoutMs = 1800)) {
            val working = ApiConstants.discoverWorkingBaseUrl(context)
            if (working != null) {
                if (working.equals(ApiConstants.PHYSICAL_DEVICE_BASE_URL, ignoreCase = true) ||
                    working.equals(ApiConstants.EMULATOR_BASE_URL, ignoreCase = true)
                ) {
                    ApiConstants.setCustomHost(context, null)
                } else {
                    ApiConstants.setCustomHost(context, working)
                }
            }
        }
    }

    private fun persistAuthenticatedSession(email: String, fallbackName: String, token: String, user: UserProfileDto?) {
        authManager.saveAuthToken(token)
        authManager.saveUserEmail(user?.email ?: email.trim().lowercase())
        val resolvedName = user?.name?.takeIf { it.isNotBlank() }
            ?: fallbackName.takeIf { it.isNotBlank() }
            ?: email.trim().substringBefore("@").replace(".", " ").replaceFirstChar { it.uppercase() }
        authManager.saveUserName(resolvedName)
    }

    suspend fun login(email: String, pass: String): Result<UserProfileDto?> = withContext(Dispatchers.IO) {
        try {
            ensureReachableServerHost()
            val cleanEmail = email.trim().lowercase()
            val response = apiService().login(LoginRequest(cleanEmail, pass))
            if (response.isSuccessful) {
                val body = response.body()
                val data = body?.data
                if (data?.requiresVerification == true) {
                    return@withContext Result.failure(
                        VerificationRequiredException(
                            email = data.email ?: cleanEmail,
                            mailDelivered = data.mailDelivered ?: false,
                            message = body.message ?: "Email verification required."
                        )
                    )
                }
                if (body?.success == true && !data?.token.isNullOrBlank()) {
                    persistAuthenticatedSession(cleanEmail, "", data!!.token!!, data.user)
                    Result.success(data.user)
                } else {
                    Result.failure(Exception(body?.message ?: "Invalid email or password."))
                }
            } else {
                Result.failure(parseErrorBody(response))
            }
        } catch (e: Exception) {
            Result.failure(Exception(formatConnectionError(e)))
        }
    }

    suspend fun register(name: String, email: String, pass: String): Result<UserProfileDto?> = withContext(Dispatchers.IO) {
        try {
            ensureReachableServerHost()
            val cleanEmail = email.trim().lowercase()
            val cleanName = name.trim()
            val response = apiService().register(RegisterRequest(cleanName, cleanEmail, pass))
            if (response.isSuccessful) {
                val body = response.body()
                val data = body?.data
                if (data?.requiresVerification == true || data?.token.isNullOrBlank()) {
                    return@withContext Result.failure(
                        VerificationRequiredException(
                            email = data?.email ?: cleanEmail,
                            mailDelivered = data?.mailDelivered ?: false,
                            message = body?.message ?: "Enter the 6-digit verification code sent to $cleanEmail."
                        )
                    )
                }
                if (body?.success == true && !data?.token.isNullOrBlank()) {
                    persistAuthenticatedSession(cleanEmail, cleanName, data!!.token!!, data.user)
                    Result.success(data.user)
                } else {
                    Result.failure(Exception(body?.message ?: "Registration failed."))
                }
            } else {
                Result.failure(parseErrorBody(response))
            }
        } catch (e: Exception) {
            Result.failure(Exception(formatConnectionError(e)))
        }
    }

    suspend fun verifyOtp(email: String, code: String): Result<UserProfileDto?> = withContext(Dispatchers.IO) {
        try {
            ensureReachableServerHost()
            val cleanEmail = email.trim().lowercase()
            val cleanCode = code.filter { it.isDigit() }
            val response = apiService().verifyOtp(VerifyOtpRequest(cleanEmail, cleanCode))
            if (response.isSuccessful) {
                val body = response.body()
                val data = body?.data
                if (body?.success == true && !data?.token.isNullOrBlank()) {
                    persistAuthenticatedSession(cleanEmail, "", data!!.token!!, data.user)
                    Result.success(data.user)
                } else {
                    Result.failure(Exception(body?.message ?: "Invalid or expired verification code."))
                }
            } else {
                Result.failure(parseErrorBody(response))
            }
        } catch (e: Exception) {
            Result.failure(Exception(formatConnectionError(e)))
        }
    }

    suspend fun resendOtp(email: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            ensureReachableServerHost()
            val cleanEmail = email.trim().lowercase()
            val response = apiService().resendOtp(ResendOtpRequest(cleanEmail))
            if (response.isSuccessful) {
                val body = response.body()
                if (body?.success == true) {
                    Result.success(body.message ?: "Verification code resent.")
                } else {
                    Result.failure(Exception(body?.message ?: "Unable to resend verification code."))
                }
            } else {
                Result.failure(parseErrorBody(response))
            }
        } catch (e: Exception) {
            Result.failure(Exception(formatConnectionError(e)))
        }
    }

    suspend fun logout(): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            apiService().logout()
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            authManager.clearSession()
            MotoRepository(context).clearUserData()
        }
        Result.success(Unit)
    }
}
