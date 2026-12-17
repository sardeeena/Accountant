package com.example.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.database.DatabaseIntegrityReport
import com.example.core.model.AccountingPeriod
import com.example.core.model.AuditLog
import com.example.core.model.CompanyWorkspace
import com.example.core.model.OwnerProfile
import com.example.data.AccountingReportService
import com.example.data.AuditRepository
import com.example.data.CompanyRepository
import com.example.data.DashboardAccountingSummary
import com.example.data.OwnerAuthRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DashboardUiState(
    val owner: OwnerProfile? = null,
    val activeWorkspace: CompanyWorkspace? = null,
    val activeWorkspaces: List<CompanyWorkspace> = emptyList(),
    val totalCompanyCount: Int = 0,
    val activeCompanyPeriods: List<AccountingPeriod> = emptyList(),
    val activeCompanyAuditLogs: List<AuditLog> = emptyList(),
    val accountingSummary: DashboardAccountingSummary? = null,
    val auditEventCount: Int = 0,
    val latestIntegrityReport: DatabaseIntegrityReport? = null,
    val isCheckingIntegrity: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardViewModel(
    private val authRepository: OwnerAuthRepository,
    private val companyRepository: CompanyRepository,
    private val auditRepository: AuditRepository,
    private val reportService: AccountingReportService,
) : ViewModel() {

    private val integrityState = MutableStateFlow<DatabaseIntegrityReport?>(null)
    private val checkingState = MutableStateFlow(false)

    private val activePeriodsFlow = companyRepository.activeWorkspaceId.flatMapLatest { id ->
        if (id == null) flowOf(emptyList()) else companyRepository.observePeriods(id)
    }

    private val activeCompanyLogsFlow = companyRepository.activeWorkspaceId.flatMapLatest { id ->
        if (id == null) flowOf(emptyList()) else auditRepository.observeCompanyLogs(id, limit = 5)
    }

    private val accountingSummaryFlow = companyRepository.activeWorkspaceId.flatMapLatest { id ->
        if (id == null) flowOf(null) else reportService.observeDashboardSummary(id)
    }

    val uiState: StateFlow<DashboardUiState> = combine(
        authRepository.observeOwner(),
        companyRepository.activeWorkspace,
        companyRepository.observeActiveWorkspaces(),
        companyRepository.observeAllWorkspaces(),
        activePeriodsFlow,
        activeCompanyLogsFlow,
        accountingSummaryFlow,
        auditRepository.observeTotalCount(),
        integrityState,
        checkingState,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val owner = values[0] as OwnerProfile?
        val activeWorkspace = values[1] as CompanyWorkspace?
        @Suppress("UNCHECKED_CAST")
        val activeList = values[2] as List<CompanyWorkspace>
        @Suppress("UNCHECKED_CAST")
        val allList = values[3] as List<CompanyWorkspace>
        @Suppress("UNCHECKED_CAST")
        val periods = values[4] as List<AccountingPeriod>
        @Suppress("UNCHECKED_CAST")
        val companyLogs = values[5] as List<AuditLog>
        val accountingSummary = values[6] as DashboardAccountingSummary?
        val totalAudit = values[7] as Int
        val integrity = values[8] as DatabaseIntegrityReport?
        val checking = values[9] as Boolean

        DashboardUiState(
            owner = owner,
            activeWorkspace = activeWorkspace,
            activeWorkspaces = activeList,
            totalCompanyCount = allList.size,
            activeCompanyPeriods = periods,
            activeCompanyAuditLogs = companyLogs,
            accountingSummary = accountingSummary,
            auditEventCount = totalAudit,
            latestIntegrityReport = integrity,
            isCheckingIntegrity = checking,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DashboardUiState(),
    )

    init {
        viewModelScope.launch {
            companyRepository.restoreActiveWorkspaceFromStore()
        }
        refreshIntegrityStatus()
    }

    fun refreshIntegrityStatus() {
        if (checkingState.value) return
        viewModelScope.launch {
            checkingState.value = true
            try {
                integrityState.value = authRepository.runDatabaseIntegrityCheck()
            } finally {
                checkingState.value = false
            }
        }
    }

    fun switchWorkspace(companyId: String) {
        viewModelScope.launch {
            companyRepository.switchWorkspace(companyId)
        }
    }

    class Factory(
        private val authRepository: OwnerAuthRepository,
        private val companyRepository: CompanyRepository,
        private val auditRepository: AuditRepository,
        private val reportService: AccountingReportService,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            DashboardViewModel(authRepository, companyRepository, auditRepository, reportService) as T
    }
}
