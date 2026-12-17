package com.example.feature.workspace

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.model.AccountingPeriod
import com.example.core.model.AccountingPeriodDraft
import com.example.core.model.AccountingPeriodStatus
import com.example.core.model.AuditLog
import com.example.core.model.CompanyWorkspace
import com.example.core.model.TaxProfile
import com.example.core.model.TaxProfileDraft
import com.example.data.AuditRepository
import com.example.data.CompanyRepository
import com.example.data.CompanyResult
import com.example.data.DeleteCompanyResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CompanyDetailUiState(
    val workspace: CompanyWorkspace? = null,
    val isActiveWorkspace: Boolean = false,
    val periods: List<AccountingPeriod> = emptyList(),
    val taxProfile: TaxProfile? = null,
    val auditLogs: List<AuditLog> = emptyList(),
    val feedbackMessage: String? = null,
    val feedbackIsError: Boolean = false,
)

class CompanyDetailViewModel(
    private val companyId: String,
    private val companyRepository: CompanyRepository,
    auditRepository: AuditRepository,
) : ViewModel() {

    private val feedbackState = MutableStateFlow<Pair<String?, Boolean>>(null to false)

    val uiState: StateFlow<CompanyDetailUiState> = combine(
        companyRepository.observeWorkspace(companyId),
        companyRepository.activeWorkspaceId,
        companyRepository.observePeriods(companyId),
        companyRepository.observeTaxProfile(companyId),
        auditRepository.observeCompanyLogs(companyId, limit = 40),
        feedbackState,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val workspace = values[0] as CompanyWorkspace?
        val activeId = values[1] as String?
        @Suppress("UNCHECKED_CAST")
        val periods = values[2] as List<AccountingPeriod>
        val taxProfile = values[3] as TaxProfile?
        @Suppress("UNCHECKED_CAST")
        val logs = values[4] as List<AuditLog>
        @Suppress("UNCHECKED_CAST")
        val feedback = values[5] as Pair<String?, Boolean>
        CompanyDetailUiState(
            workspace = workspace,
            isActiveWorkspace = activeId == companyId && workspace?.company?.isArchived == false,
            periods = periods,
            taxProfile = taxProfile,
            auditLogs = logs,
            feedbackMessage = feedback.first,
            feedbackIsError = feedback.second,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CompanyDetailUiState(),
    )

    fun switchToThisWorkspace() {
        viewModelScope.launch {
            when (val res = companyRepository.switchWorkspace(companyId)) {
                is CompanyResult.Success -> feedbackState.value = "Workspace activated." to false
                is CompanyResult.Error -> feedbackState.value = res.message to true
            }
        }
    }

    fun archiveCompany() {
        viewModelScope.launch {
            when (val res = companyRepository.archiveCompany(companyId)) {
                is CompanyResult.Success -> feedbackState.value = "Company archived." to false
                is CompanyResult.Error -> feedbackState.value = res.message to true
            }
        }
    }

    fun restoreCompany() {
        viewModelScope.launch {
            when (val res = companyRepository.restoreCompany(companyId)) {
                is CompanyResult.Success -> feedbackState.value = "Company restored." to false
                is CompanyResult.Error -> feedbackState.value = res.message to true
            }
        }
    }

    fun attemptDelete() {
        viewModelScope.launch {
            when (val res = companyRepository.attemptDeleteCompany(companyId)) {
                is DeleteCompanyResult.Blocked -> feedbackState.value = res.reason to true
            }
        }
    }

    fun createPeriod(
        draft: AccountingPeriodDraft,
        onSuccess: () -> Unit,
    ) {
        viewModelScope.launch {
            when (val res = companyRepository.createPeriod(companyId, draft)) {
                is CompanyResult.Success -> {
                    feedbackState.value = "Configured period '${res.data.periodName}'." to false
                    onSuccess()
                }
                is CompanyResult.Error -> {
                    feedbackState.value = res.message to true
                }
            }
        }
    }

    fun togglePeriodStatus(period: AccountingPeriod) {
        val next = if (period.status == AccountingPeriodStatus.OPEN) {
            AccountingPeriodStatus.CLOSED
        } else {
            AccountingPeriodStatus.OPEN
        }
        viewModelScope.launch {
            when (val res = companyRepository.updatePeriodStatus(companyId, period.id, next)) {
                is CompanyResult.Success -> {
                    feedbackState.value = "Period '${period.periodName}' marked ${next.displayName}." to false
                }
                is CompanyResult.Error -> {
                    feedbackState.value = res.message to true
                }
            }
        }
    }

    fun saveTaxProfile(draft: TaxProfileDraft) {
        viewModelScope.launch {
            when (val res = companyRepository.saveTaxProfile(companyId, draft)) {
                is CompanyResult.Success -> {
                    feedbackState.value = "Tax profile saved (${res.data.verificationStatus.displayName})." to false
                }
                is CompanyResult.Error -> {
                    feedbackState.value = res.message to true
                }
            }
        }
    }

    fun clearFeedback() {
        feedbackState.value = null to false
    }

    class Factory(
        private val companyId: String,
        private val companyRepository: CompanyRepository,
        private val auditRepository: AuditRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            CompanyDetailViewModel(companyId, companyRepository, auditRepository) as T
    }
}
