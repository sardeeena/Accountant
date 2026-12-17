package com.example.feature.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.model.OwnerProfile
import com.example.core.security.PinHasher
import com.example.data.OwnerAuthRepository
import com.example.data.PinVerifyResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface AuthGateState {
    data object Loading : AuthGateState
    data object NeedsSetup : AuthGateState
    data class Locked(val owner: OwnerProfile) : AuthGateState
    data class Unlocked(val owner: OwnerProfile) : AuthGateState
}

data class AuthUiState(
    val gateState: AuthGateState = AuthGateState.Loading,
    val errorMessage: String? = null,
    val isSubmitting: Boolean = false,
    val lockoutSecondsRemaining: Long? = null,
)

class AuthViewModel(
    private val authRepository: OwnerAuthRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val owner = authRepository.observeOwner().first()
            _uiState.update { state ->
                state.copy(
                    gateState = if (owner == null) {
                        AuthGateState.NeedsSetup
                    } else {
                        AuthGateState.Locked(owner)
                    },
                )
            }
        }
    }

    fun initializeOwner(
        displayName: String,
        firmName: String,
        email: String,
        pin: String,
        confirmPin: String,
        biometricEnabled: Boolean,
    ) {
        val trimmedName = displayName.trim()
        if (trimmedName.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Please enter the accountant's name.") }
            return
        }
        val pinChars = pin.toCharArray()
        if (!PinHasher.isValidPinFormat(pinChars)) {
            pinChars.fill('\u0000')
            _uiState.update {
                it.copy(
                    errorMessage = "PIN must be ${PinHasher.MIN_PIN_LENGTH} to ${PinHasher.MAX_PIN_LENGTH} numeric digits.",
                )
            }
            return
        }
        if (pin != confirmPin) {
            pinChars.fill('\u0000')
            _uiState.update { it.copy(errorMessage = "PIN confirmation does not match.") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            try {
                val created = authRepository.initializeOwner(
                    displayName = trimmedName,
                    firmName = firmName,
                    email = email,
                    pin = pinChars,
                    biometricEnabled = biometricEnabled,
                )
                _uiState.update {
                    it.copy(
                        gateState = AuthGateState.Unlocked(created),
                        isSubmitting = false,
                        errorMessage = null,
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        errorMessage = e.message ?: "Unable to initialize owner profile.",
                    )
                }
            } finally {
                pinChars.fill('\u0000')
            }
        }
    }

    fun unlockWithPin(pin: String) {
        if (pin.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Enter your owner PIN.") }
            return
        }
        val pinChars = pin.toCharArray()
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            try {
                when (val result = authRepository.verifyPin(pinChars)) {
                    is PinVerifyResult.Unlocked -> {
                        _uiState.update {
                            it.copy(
                                gateState = AuthGateState.Unlocked(result.profile),
                                isSubmitting = false,
                                errorMessage = null,
                                lockoutSecondsRemaining = null,
                            )
                        }
                    }
                    is PinVerifyResult.InvalidPin -> {
                        val warning = if (result.failedAttempts >= 3) {
                            "Incorrect PIN (attempt ${result.failedAttempts}). Temporary lockout applies at 5 attempts."
                        } else {
                            "Incorrect PIN. Please try again."
                        }
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                errorMessage = warning,
                                lockoutSecondsRemaining = null,
                            )
                        }
                    }
                    is PinVerifyResult.LockedOut -> {
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                lockoutSecondsRemaining = result.retryAfterSeconds,
                                errorMessage = "Too many failed attempts. Try again in ${result.retryAfterSeconds}s.",
                            )
                        }
                    }
                    PinVerifyResult.NotInitialized -> {
                        _uiState.update {
                            it.copy(
                                gateState = AuthGateState.NeedsSetup,
                                isSubmitting = false,
                            )
                        }
                    }
                }
            } finally {
                pinChars.fill('\u0000')
            }
        }
    }

    fun onBiometricSuccess() {
        viewModelScope.launch {
            val profile = authRepository.recordBiometricUnlock()
            if (profile != null) {
                _uiState.update {
                    it.copy(
                        gateState = AuthGateState.Unlocked(profile),
                        errorMessage = null,
                        lockoutSecondsRemaining = null,
                    )
                }
            }
        }
    }

    fun onBiometricError(message: String) {
        _uiState.update { it.copy(errorMessage = message) }
    }

    fun lockWorkspace() {
        val current = _uiState.value.gateState
        if (current is AuthGateState.Unlocked) {
            viewModelScope.launch {
                val latestOwner = authRepository.getOwnerOnce() ?: current.owner
                authRepository.recordSessionLocked()
                _uiState.update {
                    it.copy(
                        gateState = AuthGateState.Locked(latestOwner),
                        errorMessage = null,
                    )
                }
            }
        }
    }

    fun onAppBackgrounded() {
        if (_uiState.value.gateState is AuthGateState.Unlocked) {
            viewModelScope.launch {
                authRepository.recordBackgroundEvent()
            }
        }
    }

    fun onAppForegrounded() {
        val current = _uiState.value.gateState
        if (current is AuthGateState.Unlocked) {
            viewModelScope.launch {
                if (authRepository.shouldAutoLockOnResume()) {
                    val latestOwner = authRepository.getOwnerOnce() ?: current.owner
                    authRepository.recordSessionLocked()
                    _uiState.update {
                        it.copy(
                            gateState = AuthGateState.Locked(latestOwner),
                            errorMessage = "Session locked after inactivity timeout.",
                        )
                    }
                }
            }
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    class Factory(
        private val authRepository: OwnerAuthRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            AuthViewModel(authRepository) as T
    }
}
