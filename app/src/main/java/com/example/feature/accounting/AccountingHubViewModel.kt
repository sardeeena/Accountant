package com.example.feature.accounting

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.model.AccountingAuditRecord
import com.example.core.model.AccountingPeriod
import com.example.core.model.AccountingPeriodStatus
import com.example.core.model.CompanyWorkspace
import com.example.core.model.JournalStatus
import com.example.data.ChartOfAccountsRepository
import com.example.data.CompanyRepository
import com.example.data.JournalRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn

data class AccountingHubUiState(
    val activeWorkspace: CompanyWorkspace? = null,
    val accountCount: Int = 0,
    val postableAccountCount: Int = 0,
    val draftJournalCount: Int = 0,
    val postedJournalCount: Int = 0,
    val reversedJournalCount: Int = 0,
    val openPeriodCount: Int = 0,
    val closedPeriodCount: Int = 0,
    val recentAuditRecords: List<AccountingAuditRecord> = emptyList(),
)

@OptIn(ExperimentalCoroutinesApi::class)
class AccountingHubViewModel(
    companyRepository: CompanyRepository,
    chartRepository: ChartOfAccountsRepository,
    journalRepository: JournalRepository,
) : ViewModel() {

    private val accountsFlow = companyRepository.activeWorkspaceId.flatMapLatest { id ->
        if (id == null) flowOf(emptyList()) else chartRepository.observeAccounts(id)
    }

    private val journalsFlow = companyRepository.activeWorkspaceId.flatMapLatest { id ->
        if (id == null) flowOf(emptyList()) else journalRepository.observeEntries(id)
    }

    private val periodsFlow = companyRepository.activeWorkspaceId.flatMapLatest { id ->
        if (id == null) flowOf(emptyList()) else companyRepository.observePeriods(id)
    }

    private val auditFlow = companyRepository.activeWorkspaceId.flatMapLatest { id ->
        if (id == null) flowOf(emptyList()) else journalRepository.observeAccountingAudit(id, limit = 10)
    }

    val uiState: StateFlow<AccountingHubUiState> = combine(
        companyRepository.activeWorkspace,
        accountsFlow,
        journalsFlow,
        periodsFlow,
        auditFlow,
    ) { workspace, accounts, journals, periods, audits ->
        AccountingHubUiState(
            activeWorkspace = workspace,
            accountCount = accounts.size,
            postableAccountCount = accounts.count { it.isPostable && it.isActive },
            draftJournalCount = journals.count { it.entry.status == JournalStatus.DRAFT },
            postedJournalCount = journals.count { it.entry.status == JournalStatus.POSTED },
            reversedJournalCount = journals.count { it.entry.status == JournalStatus.REVERSED },
            openPeriodCount = periods.count { it.status == AccountingPeriodStatus.OPEN },
            closedPeriodCount = periods.count { it.status == AccountingPeriodStatus.CLOSED },
            recentAuditRecords = audits,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AccountingHubUiState(),
    )

    class Factory(
        private val companyRepository: CompanyRepository,
        private val chartRepository: ChartOfAccountsRepository,
        private val journalRepository: JournalRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            AccountingHubViewModel(companyRepository, chartRepository, journalRepository) as T
    }
}
