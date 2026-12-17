package com.example.feature.accounting

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.model.AccountingPeriod
import com.example.core.model.CalendarDay
import com.example.core.model.ChartOfAccount
import com.example.core.model.CompanyWorkspace
import com.example.core.model.GeneralLedgerReport
import com.example.core.model.LedgerStatusFilter
import com.example.core.model.TrialBalanceReport
import com.example.data.AccountingReportService
import com.example.data.ChartOfAccountsRepository
import com.example.data.CompanyRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

data class GeneralLedgerUiState(
    val workspace: CompanyWorkspace? = null,
    val accounts: List<ChartOfAccount> = emptyList(),
    val periods: List<AccountingPeriod> = emptyList(),
    val selectedAccountId: String? = null,
    val selectedPeriodId: String? = null,
    val startDateIso: String = "",
    val endDateIso: String = "",
    val statusFilter: LedgerStatusFilter = LedgerStatusFilter.ALL_OFFICIAL,
    val report: GeneralLedgerReport? = null,
)

data class TrialBalanceUiState(
    val workspace: CompanyWorkspace? = null,
    val periods: List<AccountingPeriod> = emptyList(),
    val selectedPeriodId: String? = null,
    val startDateIso: String = "",
    val endDateIso: String = "",
    val includeZeroAccounts: Boolean = false,
    val report: TrialBalanceReport? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class GeneralLedgerViewModel(
    private val companyId: String,
    initialAccountId: String?,
    companyRepository: CompanyRepository,
    chartRepository: ChartOfAccountsRepository,
    private val reportService: AccountingReportService,
) : ViewModel() {

    private val accountIdState = MutableStateFlow(initialAccountId)
    private val periodIdState = MutableStateFlow<String?>(null)
    private val startDateState = MutableStateFlow("")
    private val endDateState = MutableStateFlow("")
    private val statusFilterState = MutableStateFlow(LedgerStatusFilter.ALL_OFFICIAL)

    private val filtersFlow = combine(
        accountIdState,
        periodIdState,
        startDateState,
        endDateState,
        statusFilterState,
    ) { accountId, periodId, startIso, endIso, statusFilter ->
        FilterParams(accountId, periodId, startIso, endIso, statusFilter)
    }

    private val reportFlow = filtersFlow.flatMapLatest { params ->
        val startEpoch = CalendarDay.parseIsoOrNull(params.startIso)?.epochDay
        val endEpoch = CalendarDay.parseIsoOrNull(params.endIso)?.epochDay
        reportService.observeGeneralLedger(
            companyId = companyId,
            accountId = params.accountId,
            startDateEpochDay = startEpoch,
            endDateEpochDay = endEpoch,
            periodId = params.periodId,
            statusFilter = params.statusFilter,
        )
    }

    val uiState: StateFlow<GeneralLedgerUiState> = combine(
        companyRepository.observeWorkspace(companyId),
        chartRepository.observeAccounts(companyId),
        companyRepository.observePeriods(companyId),
        filtersFlow,
        reportFlow,
    ) { workspace, accounts, periods, params, report ->
        GeneralLedgerUiState(
            workspace = workspace,
            accounts = accounts.filter { it.isPostable }.sortedBy { it.accountCode },
            periods = periods,
            selectedAccountId = params.accountId,
            selectedPeriodId = params.periodId,
            startDateIso = params.startIso,
            endDateIso = params.endIso,
            statusFilter = params.statusFilter,
            report = report,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = GeneralLedgerUiState(selectedAccountId = initialAccountId),
    )

    fun onAccountSelected(accountId: String?) {
        accountIdState.value = accountId
    }

    fun onPeriodSelected(periodId: String?) {
        periodIdState.value = periodId
    }

    fun onDateRangeChanged(startIso: String, endIso: String) {
        startDateState.value = startIso
        endDateState.value = endIso
    }

    fun onStatusFilterChanged(filter: LedgerStatusFilter) {
        statusFilterState.value = filter
    }

    private data class FilterParams(
        val accountId: String?,
        val periodId: String?,
        val startIso: String,
        val endIso: String,
        val statusFilter: LedgerStatusFilter,
    )

    class Factory(
        private val companyId: String,
        private val initialAccountId: String?,
        private val companyRepository: CompanyRepository,
        private val chartRepository: ChartOfAccountsRepository,
        private val reportService: AccountingReportService,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            GeneralLedgerViewModel(
                companyId,
                initialAccountId,
                companyRepository,
                chartRepository,
                reportService,
            ) as T
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class TrialBalanceViewModel(
    private val companyId: String,
    companyRepository: CompanyRepository,
    private val reportService: AccountingReportService,
) : ViewModel() {

    private val periodIdState = MutableStateFlow<String?>(null)
    private val startDateState = MutableStateFlow("")
    private val endDateState = MutableStateFlow("")
    private val includeZeroState = MutableStateFlow(false)

    private val filterFlow = combine(
        periodIdState,
        startDateState,
        endDateState,
        includeZeroState,
    ) { periodId, startIso, endIso, includeZero ->
        TbFilter(periodId, startIso, endIso, includeZero)
    }

    private val reportFlow = filterFlow.flatMapLatest { filter ->
        val startEpoch = CalendarDay.parseIsoOrNull(filter.startIso)?.epochDay
        val endEpoch = CalendarDay.parseIsoOrNull(filter.endIso)?.epochDay
        reportService.observeTrialBalance(
            companyId = companyId,
            startDateEpochDay = startEpoch,
            endDateEpochDay = endEpoch,
            periodId = filter.periodId,
            includeZeroAccounts = filter.includeZero,
        )
    }

    val uiState: StateFlow<TrialBalanceUiState> = combine(
        companyRepository.observeWorkspace(companyId),
        companyRepository.observePeriods(companyId),
        filterFlow,
        reportFlow,
    ) { workspace, periods, filter, report ->
        TrialBalanceUiState(
            workspace = workspace,
            periods = periods,
            selectedPeriodId = filter.periodId,
            startDateIso = filter.startIso,
            endDateIso = filter.endIso,
            includeZeroAccounts = filter.includeZero,
            report = report,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TrialBalanceUiState(),
    )

    fun onPeriodSelected(periodId: String?) {
        periodIdState.value = periodId
    }

    fun onDateRangeChanged(startIso: String, endIso: String) {
        startDateState.value = startIso
        endDateState.value = endIso
    }

    fun onIncludeZeroChanged(include: Boolean) {
        includeZeroState.value = include
    }

    private data class TbFilter(
        val periodId: String?,
        val startIso: String,
        val endIso: String,
        val includeZero: Boolean,
    )

    class Factory(
        private val companyId: String,
        private val companyRepository: CompanyRepository,
        private val reportService: AccountingReportService,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            TrialBalanceViewModel(companyId, companyRepository, reportService) as T
    }
}
