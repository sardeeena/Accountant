package com.example.feature.accounting

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.model.AccountDraft
import com.example.core.model.AccountType
import com.example.core.model.ChartOfAccount
import com.example.core.model.CompanyWorkspace
import com.example.data.AccountingOpResult
import com.example.data.ChartOfAccountsRepository
import com.example.data.CompanyRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HierarchicalAccountNode(
    val account: ChartOfAccount,
    val depth: Int,
    val childCount: Int,
)

data class ChartOfAccountsUiState(
    val workspace: CompanyWorkspace? = null,
    val allAccounts: List<ChartOfAccount> = emptyList(),
    val visibleNodes: List<HierarchicalAccountNode> = emptyList(),
    val searchQuery: String = "",
    val selectedTypeFilter: AccountType? = null,
    val includeInactive: Boolean = true,
    val isBusy: Boolean = false,
    val feedbackMessage: String? = null,
    val feedbackIsError: Boolean = false,
)

class ChartOfAccountsViewModel(
    private val companyId: String,
    companyRepository: CompanyRepository,
    private val chartRepository: ChartOfAccountsRepository,
) : ViewModel() {

    private val searchQueryState = MutableStateFlow("")
    private val selectedTypeState = MutableStateFlow<AccountType?>(null)
    private val includeInactiveState = MutableStateFlow(true)
    private val busyState = MutableStateFlow(false)
    private val feedbackState = MutableStateFlow<Pair<String?, Boolean>>(null to false)

    val uiState: StateFlow<ChartOfAccountsUiState> = combine(
        companyRepository.observeWorkspace(companyId),
        chartRepository.observeAccounts(companyId),
        searchQueryState,
        selectedTypeState,
        includeInactiveState,
        busyState,
        feedbackState,
    ) { values ->
        val workspace = values[0] as CompanyWorkspace?
        @Suppress("UNCHECKED_CAST")
        val accounts = values[1] as List<ChartOfAccount>
        val query = values[2] as String
        val typeFilter = values[3] as AccountType?
        val includeInactive = values[4] as Boolean
        val isBusy = values[5] as Boolean
        @Suppress("UNCHECKED_CAST")
        val feedback = values[6] as Pair<String?, Boolean>

        ChartOfAccountsUiState(
            workspace = workspace,
            allAccounts = accounts,
            visibleNodes = buildHierarchy(accounts, query, typeFilter, includeInactive),
            searchQuery = query,
            selectedTypeFilter = typeFilter,
            includeInactive = includeInactive,
            isBusy = isBusy,
            feedbackMessage = feedback.first,
            feedbackIsError = feedback.second,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ChartOfAccountsUiState(),
    )

    fun onSearchQueryChanged(query: String) {
        searchQueryState.value = query
    }

    fun onTypeFilterChanged(type: AccountType?) {
        selectedTypeState.value = type
    }

    fun onIncludeInactiveChanged(include: Boolean) {
        includeInactiveState.value = include
    }

    fun initializeStarterChart() {
        viewModelScope.launch {
            busyState.value = true
            try {
                when (val res = chartRepository.initializeStarterChart(companyId)) {
                    is AccountingOpResult.Success -> {
                        val msg = if (res.data == 0) {
                            "All starter Chart of Accounts categories are already present."
                        } else {
                            "Initialized ${res.data} starter Chart of Accounts entries."
                        }
                        feedbackState.value = msg to false
                    }
                    is AccountingOpResult.Error -> {
                        feedbackState.value = res.message to true
                    }
                }
            } finally {
                busyState.value = false
            }
        }
    }

    fun saveAccount(
        editingAccountId: String?,
        draft: AccountDraft,
        onSuccess: () -> Unit,
    ) {
        viewModelScope.launch {
            busyState.value = true
            try {
                val res = if (editingAccountId == null) {
                    chartRepository.createAccount(companyId, draft)
                } else {
                    chartRepository.updateAccount(companyId, editingAccountId, draft)
                }
                when (res) {
                    is AccountingOpResult.Success -> {
                        feedbackState.value =
                            "${if (editingAccountId == null) "Created" else "Updated"} account ${res.data.accountCode} ${res.data.accountName}." to false
                        onSuccess()
                    }
                    is AccountingOpResult.Error -> {
                        feedbackState.value = res.message to true
                    }
                }
            } finally {
                busyState.value = false
            }
        }
    }

    fun setAccountActive(account: ChartOfAccount, active: Boolean) {
        viewModelScope.launch {
            busyState.value = true
            try {
                when (val res = chartRepository.setAccountActive(companyId, account.id, active)) {
                    is AccountingOpResult.Success -> {
                        feedbackState.value =
                            "Account ${account.accountCode} marked ${if (active) "Active" else "Inactive"}." to false
                    }
                    is AccountingOpResult.Error -> {
                        feedbackState.value = res.message to true
                    }
                }
            } finally {
                busyState.value = false
            }
        }
    }

    fun deleteAccount(account: ChartOfAccount) {
        viewModelScope.launch {
            busyState.value = true
            try {
                when (val res = chartRepository.deleteAccount(companyId, account.id)) {
                    is AccountingOpResult.Success -> {
                        feedbackState.value = "Deleted unused account ${account.accountCode}." to false
                    }
                    is AccountingOpResult.Error -> {
                        feedbackState.value = res.message to true
                    }
                }
            } finally {
                busyState.value = false
            }
        }
    }

    fun clearFeedback() {
        feedbackState.value = null to false
    }

    private fun buildHierarchy(
        accounts: List<ChartOfAccount>,
        query: String,
        typeFilter: AccountType?,
        includeInactive: Boolean,
    ): List<HierarchicalAccountNode> {
        val childrenMap = accounts.groupBy { it.parentAccountId }
        val ordered = mutableListOf<HierarchicalAccountNode>()
        val visited = mutableSetOf<String>()

        fun visit(account: ChartOfAccount, depth: Int) {
            if (!visited.add(account.id)) return
            val kids = childrenMap[account.id].orEmpty().sortedBy { it.accountCode }
            ordered += HierarchicalAccountNode(
                account = account,
                depth = depth,
                childCount = kids.size,
            )
            kids.forEach { visit(it, depth + 1) }
        }

        childrenMap[null].orEmpty()
            .sortedBy { it.accountCode }
            .forEach { visit(it, 0) }

        accounts.sortedBy { it.accountCode }.forEach { acc ->
            if (!visited.contains(acc.id)) visit(acc, 0)
        }

        val cleanQuery = query.trim().lowercase()
        return ordered.filter { node ->
            val acc = node.account
            val matchesType = typeFilter == null || acc.accountType == typeFilter
            val matchesActive = includeInactive || acc.isActive
            val matchesQuery = cleanQuery.isEmpty() ||
                acc.accountCode.lowercase().contains(cleanQuery) ||
                acc.accountName.lowercase().contains(cleanQuery) ||
                acc.accountSubtype.displayName.lowercase().contains(cleanQuery)
            matchesType && matchesActive && matchesQuery
        }
    }

    class Factory(
        private val companyId: String,
        private val companyRepository: CompanyRepository,
        private val chartRepository: ChartOfAccountsRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            ChartOfAccountsViewModel(companyId, companyRepository, chartRepository) as T
    }
}
