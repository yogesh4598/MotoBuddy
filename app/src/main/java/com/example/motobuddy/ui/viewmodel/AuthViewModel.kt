package com.example.motobuddy.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.motobuddy.data.remote.dto.UserProfileDto
import com.example.motobuddy.data.repository.AuthRepository
import com.example.motobuddy.data.repository.AuthValidator
import com.example.motobuddy.data.repository.VerificationRequiredException
import com.example.motobuddy.ui.state.UiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class AuthViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = AuthRepository(application)

    private val _loginState = MutableStateFlow<UiState<UserProfileDto?>>(UiState.Idle)
    val loginState: StateFlow<UiState<UserProfileDto?>> = _loginState

    private val _registerState = MutableStateFlow<UiState<UserProfileDto?>>(UiState.Idle)
    val registerState: StateFlow<UiState<UserProfileDto?>> = _registerState

    private val _verifyState = MutableStateFlow<UiState<UserProfileDto?>>(UiState.Idle)
    val verifyState: StateFlow<UiState<UserProfileDto?>> = _verifyState

    private val _pendingVerificationEmail = MutableStateFlow<String?>(null)
    val pendingVerificationEmail: StateFlow<String?> = _pendingVerificationEmail

    private val _verificationInfoMessage = MutableStateFlow<String?>(null)
    val verificationInfoMessage: StateFlow<String?> = _verificationInfoMessage

    private val _isResendingOtp = MutableStateFlow(false)
    val isResendingOtp: StateFlow<Boolean> = _isResendingOtp

    private val _logoutState = MutableStateFlow<UiState<Boolean>>(UiState.Idle)
    val logoutState: StateFlow<UiState<Boolean>> = _logoutState

    fun login(email: String, pass: String) {
        val trimmedEmail = email.trim().lowercase()
        val trimmedPass = pass

        if (trimmedEmail.isBlank() || trimmedPass.isBlank()) {
            _loginState.value = UiState.Error("Email and password cannot be empty.")
            return
        }

        val emailErr = AuthValidator.validateEmail(trimmedEmail)
        if (emailErr != null) {
            _loginState.value = UiState.Error(emailErr)
            return
        }

        viewModelScope.launch {
            _loginState.value = UiState.Loading
            val result = repository.login(trimmedEmail, trimmedPass)
            result.onSuccess {
                _pendingVerificationEmail.value = null
                _verificationInfoMessage.value = null
                _loginState.value = UiState.Success(it)
            }.onFailure { err ->
                if (err is VerificationRequiredException) {
                    _pendingVerificationEmail.value = err.email.ifBlank { trimmedEmail }
                    _verificationInfoMessage.value = err.message
                    _verifyState.value = UiState.Idle
                    _loginState.value = UiState.Idle
                } else {
                    _loginState.value = UiState.Error(err.localizedMessage ?: "Login failed")
                }
            }
        }
    }

    fun register(name: String, email: String, pass: String) {
        val trimmedName = name.trim()
        val trimmedEmail = email.trim().lowercase()

        if (trimmedName.length < 2) {
            _registerState.value = UiState.Error("Please enter your full name (at least 2 characters).")
            return
        }

        val emailErr = AuthValidator.validateEmail(trimmedEmail)
        if (emailErr != null) {
            _registerState.value = UiState.Error(emailErr)
            return
        }

        val passErr = AuthValidator.validateRegistrationPassword(pass)
        if (passErr != null) {
            _registerState.value = UiState.Error(passErr)
            return
        }

        viewModelScope.launch {
            _registerState.value = UiState.Loading
            val result = repository.register(trimmedName, trimmedEmail, pass)
            result.onSuccess {
                _pendingVerificationEmail.value = null
                _verificationInfoMessage.value = null
                _registerState.value = UiState.Success(it)
            }.onFailure { err ->
                if (err is VerificationRequiredException) {
                    _pendingVerificationEmail.value = err.email.ifBlank { trimmedEmail }
                    _verificationInfoMessage.value = err.message
                    _verifyState.value = UiState.Idle
                    _registerState.value = UiState.Idle
                } else {
                    _registerState.value = UiState.Error(err.localizedMessage ?: "Registration failed")
                }
            }
        }
    }

    fun submitVerificationOtp(code: String) {
        val targetEmail = _pendingVerificationEmail.value ?: return
        val cleanCode = code.filter { it.isDigit() }
        if (cleanCode.length != 6) {
            _verifyState.value = UiState.Error("Enter the 6-digit verification code from your inbox.")
            return
        }

        viewModelScope.launch {
            _verifyState.value = UiState.Loading
            val result = repository.verifyOtp(targetEmail, cleanCode)
            result.onSuccess {
                _pendingVerificationEmail.value = null
                _verificationInfoMessage.value = null
                _verifyState.value = UiState.Success(it)
            }.onFailure { err ->
                _verifyState.value = UiState.Error(err.localizedMessage ?: "Invalid or expired verification code.")
            }
        }
    }

    fun resendVerificationOtp() {
        val targetEmail = _pendingVerificationEmail.value ?: return
        if (_isResendingOtp.value) return
        viewModelScope.launch {
            _isResendingOtp.value = true
            val result = repository.resendOtp(targetEmail)
            result.onSuccess { msg ->
                _verificationInfoMessage.value = msg
                _verifyState.value = UiState.Idle
            }.onFailure { err ->
                _verifyState.value = UiState.Error(err.localizedMessage ?: "Unable to resend verification code.")
            }
            _isResendingOtp.value = false
        }
    }

    fun cancelVerification() {
        _pendingVerificationEmail.value = null
        _verificationInfoMessage.value = null
        _verifyState.value = UiState.Idle
    }

    fun performLogout() {
        viewModelScope.launch {
            _logoutState.value = UiState.Loading
            repository.logout()
            _pendingVerificationEmail.value = null
            _verificationInfoMessage.value = null
            _loginState.value = UiState.Idle
            _registerState.value = UiState.Idle
            _verifyState.value = UiState.Idle
            _logoutState.value = UiState.Success(true)
        }
    }

    fun resetLogoutState() {
        _logoutState.value = UiState.Idle
    }
}
