package com.example.feature.workspace

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.model.CompanyWorkspace
import com.example.data.CompanyRepository
import com.example.data.CompanyResult
import com.example.data.DeleteCompanyResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class WorkspaceFilter(val label: String) {
    ACTIVE("Active"),
    ARCHIVED("Archived"),
    ALL("All"),
}

data class WorkspacesUiState(
    val searchQuery: String = "",
    val filter: WorkspaceFilter = WorkspaceFilter.ACTIVE,
    val workspaces: List<CompanyWorkspace> = emptyList(),
    val totalCount: Int = 0,
    val activeWorkspaceId: String? = null,
    val feedbackMessage: String? = null,
    val feedbackIsError: Boolean = false,
)

class WorkspaceViewModel(
    private val companyRepository: CompanyRepository,
) : ViewModel() {

    private val searchQueryState = MutableStateFlow("")
    private val filterState = MutableStateFlow(WorkspaceFilter.ACTIVE)
    private val feedbackState = MutableStateFlow<Pair<String?, Boolean>>(null to false)

    val uiState: StateFlow<WorkspacesUiState> = combine(
        companyRepository.observeAllWorkspaces(),
        companyRepository.activeWorkspaceId,
        searchQueryState,
        filterState,
        feedbackState,
    ) { all, activeId, query, filter, feedback ->
        val trimmedQuery = query.trim()
        val filtered = all.filter { ws ->
            val matchesFilter = when (filter) {
                WorkspaceFilter.ACTIVE -> !ws.company.isArchived
                WorkspaceFilter.ARCHIVED -> ws.company.isArchived
                WorkspaceFilter.ALL -> true
            }
            val matchesQuery = if (trimmedQuery.isEmpty()) {
                true
            } else {
                ws.company.displayName.contains(trimmedQuery, ignoreCase = true) ||
                    ws.company.name.contains(trimmedQuery, ignoreCase = true) ||
                    ws.company.code.contains(trimmedQuery, ignoreCase = true) ||
                    (ws.company.taxRegistrationNumber?.contains(trimmedQuery, ignoreCase = true) == true) ||
                    (ws.company.commercialRegistrationNumber?.contains(trimmedQuery, ignoreCase = true) == true)
            }
            matchesFilter && matchesQuery
        }

        WorkspacesUiState(
            searchQuery = query,
            filter = filter,
            workspaces = filtered,
            totalCount = all.size,
            activeWorkspaceId = activeId,
            feedbackMessage = feedback.first,
            feedbackIsError = feedback.second,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = WorkspacesUiState(),
    )

    fun onSearchQueryChanged(query: String) {
        searchQueryState.value = query
    }

    fun onFilterChanged(filter: WorkspaceFilter) {
        filterState.value = filter
    }

    fun switchWorkspace(companyId: String) {
        viewModelScope.launch {
            when (val result = companyRepository.switchWorkspace(companyId)) {
                is CompanyResult.Success -> {
                    feedbackState.value = "Active workspace: ${result.data.company.displayName}" to false
                }
                is CompanyResult.Error -> {
                    feedbackState.value = result.message to true
                }
            }
        }
    }

    fun archiveCompany(companyId: String) {
        viewModelScope.launch {
            when (val result = companyRepository.archiveCompany(companyId)) {
                is CompanyResult.Success -> {
                    feedbackState.value = "Company archived. Historical records remain recoverable." to false
                }
                is CompanyResult.Error -> {
                    feedbackState.value = result.message to true
                }
            }
        }
    }

    fun restoreCompany(companyId: String) {
        viewModelScope.launch {
            when (val result = companyRepository.restoreCompany(companyId)) {
                is CompanyResult.Success -> {
                    feedbackState.value = "Company restored to active workspaces." to false
                }
                is CompanyResult.Error -> {
                    feedbackState.value = result.message to true
                }
            }
        }
    }

    fun requestDeleteExplanation(companyId: String) {
        viewModelScope.launch {
            when (val result = companyRepository.attemptDeleteCompany(companyId)) {
                is DeleteCompanyResult.Blocked -> {
                    feedbackState.value = result.reason to true
                }
            }
        }
    }

    fun clearFeedback() {
        feedbackState.value = null to false
    }

    class Factory(
        private val companyRepository: CompanyRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            WorkspaceViewModel(companyRepository) as T
    }
}
