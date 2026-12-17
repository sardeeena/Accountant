package com.example.feature.security

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.database.DatabaseIntegrityReport
import com.example.core.model.AuditLog
import com.example.core.model.OwnerProfile
import com.example.data.AuditRepository
import com.example.data.OwnerAuthRepository
import com.example.data.PinChangeResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SecurityUiState(
    val owner: OwnerProfile? = null,
    val recentLogs: List<AuditLog> = emptyList(),
    val integrityReport: DatabaseIntegrityReport? = null,
    val isRunningIntegrityCheck: Boolean = false,
    val pinChangeMessage: String? = null,
    val pinChangeIsError: Boolean = false,
)

class SecurityViewModel(
    private val authRepository: OwnerAuthRepository,
    auditRepository: AuditRepository,
) : ViewModel() {

    private val integrityState = MutableStateFlow<DatabaseIntegrityReport?>(null)
    private val runningCheckState = MutableStateFlow(false)
    private val pinMessageState = MutableStateFlow<Pair<String?, Boolean>>(null to false)

    val uiState: StateFlow<SecurityUiState> = combine(
        authRepository.observeOwner(),
        auditRepository.observeRecentLogs(limit = 30),
        integrityState,
        runningCheckState,
        pinMessageState,
    ) { owner, logs, report, checking, pinFeedback ->
        SecurityUiState(
            owner = owner,
            recentLogs = logs,
            integrityReport = report,
            isRunningIntegrityCheck = checking,
            pinChangeMessage = pinFeedback.first,
            pinChangeIsError = pinFeedback.second,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SecurityUiState(),
    )

    fun runIntegrityCheck() {
        if (runningCheckState.value) return
        viewModelScope.launch {
            runningCheckState.value = true
            try {
                integrityState.value = authRepository.runDatabaseIntegrityCheck()
            } finally {
                runningCheckState.value = false
            }
        }
    }

    fun setBiometricEnabled(enabled: Boolean) {
        viewModelScope.launch {
            authRepository.updateBiometricEnabled(enabled)
        }
    }

    fun setAutoLockMinutes(minutes: Int) {
        viewModelScope.launch {
            authRepository.updateAutoLockTimeout(minutes)
        }
    }

    fun changePin(currentPin: String, newPin: String, confirmNewPin: String) {
        if (newPin != confirmNewPin) {
            pinMessageState.value = "New PIN confirmation does not match." to true
            return
        }
        val currentChars = currentPin.toCharArray()
        val newChars = newPin.toCharArray()
        viewModelScope.launch {
            try {
                when (val result = authRepository.changePin(currentChars, newChars)) {
                    PinChangeResult.Success -> {
                        pinMessageState.value = "Owner PIN updated successfully." to false
                    }
                    is PinChangeResult.Error -> {
                        pinMessageState.value = result.message to true
                    }
                }
            } finally {
                currentChars.fill('\u0000')
                newChars.fill('\u0000')
            }
        }
    }

    fun clearPinMessage() {
        pinMessageState.value = null to false
    }

    class Factory(
        private val authRepository: OwnerAuthRepository,
        private val auditRepository: AuditRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            SecurityViewModel(authRepository, auditRepository) as T
    }
}
