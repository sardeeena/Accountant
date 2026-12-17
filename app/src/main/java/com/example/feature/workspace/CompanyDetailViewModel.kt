package com.example.feature.workspace

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.model.AccountingPeriod
import com.example.core.model.AccountingPeriodClosure
import com.example.core.model.AccountingPeriodDraft
import com.example.core.model.AuditLog
import com.example.core.model.CompanyWorkspace
import com.example.core.model.TaxProfile
import com.example.core.model.TaxProfileDraft
import com.example.data.AccountingOpResult
import com.example.data.AccountingPostingEngine
import com.example.data.AuditRepository
import com.example.data.CompanyRepository
import com.example.data.CompanyResult
import com.example.data.DeleteCompanyResult
import com.example.data.JournalRepository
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
    val periodClosures: List<AccountingPeriodClosure> = emptyList(),
    val taxProfile: TaxProfile? = null,
    val auditLogs: List<AuditLog> = emptyList(),
    val feedbackMessage: String? = null,
    val feedbackIsError: Boolean = false,
)

class CompanyDetailViewModel(
    private val companyId: String,
    private val companyRepository: CompanyRepository,
    private val postingEngine: AccountingPostingEngine,
    journalRepository: JournalRepository,
    auditRepository: AuditRepository,
) : ViewModel() {

    private val feedbackState = MutableStateFlow<Pair<String?, Boolean>>(null to false)

    val uiState: StateFlow<CompanyDetailUiState> = combine(
        companyRepository.observeWorkspace(companyId),
        companyRepository.activeWorkspaceId,
        companyRepository.observePeriods(companyId),
        journalRepository.observePeriodClosures(companyId),
        companyRepository.observeTaxProfile(companyId),
        auditRepository.observeCompanyLogs(companyId, limit = 40),
        feedbackState,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val workspace = values[0] as CompanyWorkspace?
        val activeId = values[1] as String?
        @Suppress("UNCHECKED_CAST")
        val periods = values[2] as List<AccountingPeriod>
        @Suppress("UNCHECKED_CAST")
        val closures = values[3] as List<AccountingPeriodClosure>
        val taxProfile = values[4] as TaxProfile?
        @Suppress("UNCHECKED_CAST")
        val logs = values[5] as List<AuditLog>
        @Suppress("UNCHECKED_CAST")
        val feedback = values[6] as Pair<String?, Boolean>
        CompanyDetailUiState(
            workspace = workspace,
            isActiveWorkspace = activeId == companyId && workspace?.company?.isArchived == false,
            periods = periods,
            periodClosures = closures,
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

    fun closePeriod(
        period: AccountingPeriod,
        closingDateIso: String,
        notes: String?,
        onSuccess: () -> Unit,
    ) {
        viewModelScope.launch {
            when (
                val res = postingEngine.closePeriod(
                    companyId = companyId,
                    periodId = period.id,
                    closingDateIso = closingDateIso,
                    notes = notes,
                )
            ) {
                is AccountingOpResult.Success -> {
                    feedbackState.value = "Closed accounting period '${period.periodName}' ($closingDateIso)." to false
                    onSuccess()
                }
                is AccountingOpResult.Error -> {
                    feedbackState.value = res.message to true
                }
            }
        }
    }

    fun reopenPeriod(
        period: AccountingPeriod,
        reason: String,
        onSuccess: () -> Unit,
    ) {
        viewModelScope.launch {
            when (
                val res = postingEngine.reopenPeriod(
                    companyId = companyId,
                    periodId = period.id,
                    reason = reason,
                )
            ) {
                is AccountingOpResult.Success -> {
                    feedbackState.value = "Reopened period '${period.periodName}'." to false
                    onSuccess()
                }
                is AccountingOpResult.Error -> {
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
        private val postingEngine: AccountingPostingEngine,
        private val journalRepository: JournalRepository,
        private val auditRepository: AuditRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            CompanyDetailViewModel(
                companyId,
                companyRepository,
                postingEngine,
                journalRepository,
                auditRepository,
            ) as T
    }
}
