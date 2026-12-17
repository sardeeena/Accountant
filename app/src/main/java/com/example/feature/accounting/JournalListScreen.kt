package com.example.feature.accounting

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.design.AccountantTextStyles
import com.example.core.design.AccountantTheme
import com.example.core.design.BadgeTone
import com.example.core.design.EmptyStatePanel
import com.example.core.design.LedgerCard
import com.example.core.design.StatusBadge
import com.example.core.model.CalendarDay
import com.example.core.model.CompanyWorkspace
import com.example.core.model.JournalEntryWithLines
import com.example.core.model.JournalStatus
import com.example.data.CompanyRepository
import com.example.data.JournalRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class JournalListUiState(
    val workspace: CompanyWorkspace? = null,
    val allEntries: List<JournalEntryWithLines> = emptyList(),
    val filteredEntries: List<JournalEntryWithLines> = emptyList(),
    val statusFilter: JournalStatus? = null,
    val searchQuery: String = "",
)

class JournalListViewModel(
    companyId: String,
    companyRepository: CompanyRepository,
    journalRepository: JournalRepository,
) : ViewModel() {

    private val statusFilterState = MutableStateFlow<JournalStatus?>(null)
    private val searchQueryState = MutableStateFlow("")

    val uiState: StateFlow<JournalListUiState> = combine(
        companyRepository.observeWorkspace(companyId),
        journalRepository.observeEntries(companyId),
        statusFilterState,
        searchQueryState,
    ) { workspace, entries, statusFilter, query ->
        val cleanQuery = query.trim().lowercase()
        val filtered = entries.filter { item ->
            val e = item.entry
            val matchesStatus = statusFilter == null || e.status == statusFilter
            val matchesQuery = cleanQuery.isEmpty() ||
                (e.entryNumber?.lowercase()?.contains(cleanQuery) == true) ||
                e.description.lowercase().contains(cleanQuery) ||
                (e.reference?.lowercase()?.contains(cleanQuery) == true)
            matchesStatus && matchesQuery
        }
        JournalListUiState(
            workspace = workspace,
            allEntries = entries,
            filteredEntries = filtered,
            statusFilter = statusFilter,
            searchQuery = query,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = JournalListUiState(),
    )

    fun onStatusFilterChanged(status: JournalStatus?) {
        statusFilterState.value = status
    }

    fun onSearchQueryChanged(query: String) {
        searchQueryState.value = query
    }

    class Factory(
        private val companyId: String,
        private val companyRepository: CompanyRepository,
        private val journalRepository: JournalRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            JournalListViewModel(companyId, companyRepository, journalRepository) as T
    }
}

@Composable
fun JournalListScreen(
    uiState: JournalListUiState,
    onNavigateBack: () -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onStatusFilterChanged: (JournalStatus?) -> Unit,
    onCreateJournal: () -> Unit,
    onOpenDraft: (String) -> Unit,
    onOpenDetail: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val company = uiState.workspace?.company
    val currency = company?.baseCurrencyCode ?: "EGP"
    val precision = uiState.workspace?.settings?.decimalPrecision ?: 2
    val isArchived = company?.isArchived == true

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("journal_list_screen"),
    ) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Journal Entries", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = company?.let { "${it.displayName} (${it.code})" } ?: "Company Workspace",
                            style = MaterialTheme.typography.bodySmall,
                            color = AccountantTheme.colors.textSecondary,
                        )
                    }
                    if (!isArchived) {
                        Button(
                            onClick = onCreateJournal,
                            modifier = Modifier.testTag("journal_new_button"),
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("New")
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                }
                HorizontalDivider(color = AccountantTheme.colors.border)
            }
        }

        if (uiState.allEntries.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                contentAlignment = Alignment.Center,
            ) {
                EmptyStatePanel(
                    icon = Icons.Outlined.Book,
                    badge = "Double-Entry Engine",
                    title = "No Journal Entries Yet",
                    description = "Draft and post balanced double-entry journals for ${company?.displayName ?: "this company"}. Drafts remain editable until posted.",
                    action = if (!isArchived) {
                        {
                            Button(
                                onClick = onCreateJournal,
                                modifier = Modifier.testTag("journal_empty_new_button"),
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Create First Journal")
                            }
                        }
                    } else {
                        null
                    },
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    OutlinedTextField(
                        value = uiState.searchQuery,
                        onValueChange = onSearchQueryChanged,
                        placeholder = { Text("Search entry number, description, or reference") },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("journal_search_input"),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = uiState.statusFilter == null,
                                onClick = { onStatusFilterChanged(null) },
                                label = { Text("All (${uiState.allEntries.size})") },
                            )
                        }
                        items(JournalStatus.entries) { status ->
                            val count = uiState.allEntries.count { it.entry.status == status }
                            FilterChip(
                                selected = uiState.statusFilter == status,
                                onClick = { onStatusFilterChanged(status) },
                                label = { Text("${status.displayName} ($count)") },
                                modifier = Modifier.testTag("journal_filter_${status.name.lowercase()}"),
                            )
                        }
                    }
                }

                if (uiState.filteredEntries.isEmpty()) {
                    item {
                        LedgerCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "No journal entries match the selected filter.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = AccountantTheme.colors.textSecondary,
                            )
                        }
                    }
                } else {
                    items(uiState.filteredEntries, key = { it.entry.id }) { item ->
                        val entry = item.entry
                        val dateStr = CalendarDay(entry.entryDateEpochDay).formatIso()
                        val badgeTone = when (entry.status) {
                            JournalStatus.DRAFT -> BadgeTone.Accent
                            JournalStatus.POSTED -> BadgeTone.Success
                            JournalStatus.REVERSED -> BadgeTone.Neutral
                        }
                        LedgerCard(
                            onClick = {
                                if (entry.status == JournalStatus.DRAFT) {
                                    onOpenDraft(entry.id)
                                } else {
                                    onOpenDetail(entry.id)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("journal_card_${entry.entryNumber ?: entry.id}"),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = entry.entryNumber ?: "UNPOSTED DRAFT",
                                    style = AccountantTextStyles.NumericCode,
                                    color = if (entry.entryNumber != null) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        AccountantTheme.colors.accent
                                    },
                                )
                                StatusBadge(text = entry.status.displayName, tone = badgeTone)
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = entry.description,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "$dateStr • ${entry.sourceType.displayName} • ${item.lines.size} lines",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AccountantTheme.colors.textSecondary,
                                )
                                Text(
                                    text = AccountingFormatters.formatMoney(
                                        value = item.totalBaseDebit,
                                        currencyCode = currency,
                                        precision = precision,
                                    ),
                                    style = AccountantTextStyles.NumericMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
