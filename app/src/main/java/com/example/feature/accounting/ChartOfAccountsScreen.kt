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
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ToggleOff
import androidx.compose.material.icons.outlined.ToggleOn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.design.AccountantTextStyles
import com.example.core.design.AccountantTheme
import com.example.core.design.BadgeTone
import com.example.core.design.EmptyStatePanel
import com.example.core.design.LedgerCard
import com.example.core.design.StatusBadge
import com.example.core.model.AccountDraft
import com.example.core.model.AccountType
import com.example.core.model.ChartOfAccount

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChartOfAccountsScreen(
    uiState: ChartOfAccountsUiState,
    onNavigateBack: () -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onTypeFilterChanged: (AccountType?) -> Unit,
    onIncludeInactiveChanged: (Boolean) -> Unit,
    onInitializeStarterChart: () -> Unit,
    onSaveAccount: (editingId: String?, draft: AccountDraft, onSuccess: () -> Unit) -> Unit,
    onSetAccountActive: (ChartOfAccount, Boolean) -> Unit,
    onDeleteAccount: (ChartOfAccount) -> Unit,
    onOpenGeneralLedger: (String) -> Unit,
    onClearFeedback: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val company = uiState.workspace?.company
    val isArchived = company?.isArchived == true

    var showStarterConfirm by remember { mutableStateOf(false) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingAccount by remember { mutableStateOf<ChartOfAccount?>(null) }
    var selectedAccount by remember { mutableStateOf<ChartOfAccount?>(null) }
    var confirmDeleteAccount by remember { mutableStateOf<ChartOfAccount?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("chart_of_accounts_screen"),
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
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Back",
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Chart of Accounts", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = company?.let { "${it.displayName} (${it.code})" } ?: "Company Workspace",
                            style = MaterialTheme.typography.bodySmall,
                            color = AccountantTheme.colors.textSecondary,
                        )
                    }
                    if (!isArchived) {
                        IconButton(
                            onClick = { showStarterConfirm = true },
                            modifier = Modifier.testTag("coa_topbar_init_starter"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoFixHigh,
                                contentDescription = "Initialize Starter Chart",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                        IconButton(
                            onClick = { showCreateDialog = true },
                            modifier = Modifier.testTag("coa_add_account_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = "Add Account",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
                HorizontalDivider(color = AccountantTheme.colors.border)
            }
        }

        if (!uiState.feedbackMessage.isNullOrBlank()) {
            Surface(
                color = if (uiState.feedbackIsError) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    AccountantTheme.colors.successContainer
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                shape = MaterialTheme.shapes.medium,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = uiState.feedbackMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (uiState.feedbackIsError) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            AccountantTheme.colors.onSuccessContainer
                        },
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onClearFeedback) {
                        Icon(Icons.Outlined.Close, contentDescription = "Dismiss", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        if (uiState.allAccounts.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                contentAlignment = Alignment.Center,
            ) {
                EmptyStatePanel(
                    icon = Icons.Outlined.AccountTree,
                    badge = "Per-Company Isolation",
                    title = "No Accounts Configured Yet",
                    description = "Initialize the starter Chart of Accounts (Assets, Liabilities, Equity, Revenue, Expenses) or create your first custom account.",
                    action = if (!isArchived) {
                        {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Button(
                                    onClick = { showStarterConfirm = true },
                                    modifier = Modifier.testTag("coa_init_starter_button"),
                                ) {
                                    Icon(Icons.Outlined.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Initialize Starter Chart")
                                }
                                OutlinedButton(
                                    onClick = { showCreateDialog = true },
                                    modifier = Modifier.testTag("coa_empty_create_button"),
                                ) {
                                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Create Custom Account")
                                }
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
                        placeholder = { Text("Search code, name, or subtype") },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("coa_search_input"),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = uiState.selectedTypeFilter == null,
                                onClick = { onTypeFilterChanged(null) },
                                label = { Text("All (${uiState.allAccounts.size})") },
                            )
                        }
                        items(AccountType.entries) { type ->
                            FilterChip(
                                selected = uiState.selectedTypeFilter == type,
                                onClick = { onTypeFilterChanged(type) },
                                label = { Text(type.displayName) },
                            )
                        }
                        item {
                            FilterChip(
                                selected = uiState.includeInactive,
                                onClick = { onIncludeInactiveChanged(!uiState.includeInactive) },
                                label = { Text(if (uiState.includeInactive) "Showing Inactive" else "Active Only") },
                            )
                        }
                    }
                }

                items(uiState.visibleNodes, key = { it.account.id }) { node ->
                    val acc = node.account
                    val indentDp = (node.depth.coerceAtMost(4) * 14).dp
                    LedgerCard(
                        onClick = { selectedAccount = acc },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = indentDp)
                            .testTag("coa_account_${acc.accountCode}"),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = acc.accountCode,
                                        style = AccountantTextStyles.NumericCode,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = acc.accountName,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = if (!acc.isPostable) FontWeight.Bold else FontWeight.SemiBold,
                                        ),
                                        color = if (acc.isActive) {
                                            MaterialTheme.colorScheme.onSurface
                                        } else {
                                            AccountantTheme.colors.textMuted
                                        },
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${acc.accountType.displayName} • ${acc.accountSubtype.displayName} • Normal ${acc.normalBalance.shortLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AccountantTheme.colors.textSecondary,
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                StatusBadge(
                                    text = if (!acc.isPostable) "Group" else "Postable",
                                    tone = if (!acc.isPostable) BadgeTone.Primary else BadgeTone.Success,
                                )
                                if (!acc.isActive) {
                                    StatusBadge(text = "Inactive", tone = BadgeTone.Neutral)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showStarterConfirm) {
        AlertDialog(
            onDismissRequest = { showStarterConfirm = false },
            title = { Text("Initialize Starter Chart?") },
            text = {
                Text(
                    "Adds standard Egyptian-friendly starter accounts across Assets, Liabilities, Equity, Revenue, and Expenses for '${company?.displayName}'. Existing account codes remain untouched.",
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onInitializeStarterChart()
                        showStarterConfirm = false
                    },
                    modifier = Modifier.testTag("coa_confirm_init_button"),
                ) {
                    Text("Initialize")
                }
            },
            dismissButton = {
                TextButton(onClick = { showStarterConfirm = false }) { Text("Cancel") }
            },
        )
    }

    if (showCreateDialog) {
        ChartAccountEditorDialog(
            editingAccount = null,
            allAccounts = uiState.allAccounts,
            onDismiss = { showCreateDialog = false },
            onSubmit = { draft ->
                onSaveAccount(null, draft) { showCreateDialog = false }
            },
        )
    }

    editingAccount?.let { target ->
        ChartAccountEditorDialog(
            editingAccount = target,
            allAccounts = uiState.allAccounts,
            onDismiss = { editingAccount = null },
            onSubmit = { draft ->
                onSaveAccount(target.id, draft) { editingAccount = null }
            },
        )
    }

    selectedAccount?.let { acc ->
        ModalBottomSheet(
            onDismissRequest = { selectedAccount = null },
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${acc.accountCode} — ${acc.accountName}",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f),
                    )
                    StatusBadge(
                        text = if (acc.isActive) "Active" else "Inactive",
                        tone = if (acc.isActive) BadgeTone.Success else BadgeTone.Neutral,
                    )
                }
                Text(
                    text = "${acc.accountType.displayName} • ${acc.accountSubtype.displayName} • Normal Balance: ${acc.normalBalance.displayName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = AccountantTheme.colors.textSecondary,
                )
                if (!acc.description.isNullOrBlank()) {
                    Text(text = acc.description, style = MaterialTheme.typography.bodyMedium)
                }
                HorizontalDivider(color = AccountantTheme.colors.border)

                if (acc.isPostable) {
                    Button(
                        onClick = {
                            selectedAccount = null
                            onOpenGeneralLedger(acc.id)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("coa_sheet_open_gl"),
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Open General Ledger")
                    }
                }
                if (!isArchived) {
                    OutlinedButton(
                        onClick = {
                            selectedAccount = null
                            editingAccount = acc
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("coa_sheet_edit"),
                    ) {
                        Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Edit Account")
                    }
                    OutlinedButton(
                        onClick = {
                            selectedAccount = null
                            onSetAccountActive(acc, !acc.isActive)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("coa_sheet_toggle_active"),
                    ) {
                        Icon(
                            if (acc.isActive) Icons.Outlined.ToggleOff else Icons.Outlined.ToggleOn,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (acc.isActive) "Deactivate Account" else "Activate Account")
                    }
                    OutlinedButton(
                        onClick = {
                            selectedAccount = null
                            confirmDeleteAccount = acc
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("coa_sheet_delete"),
                    ) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Delete Unused Account")
                    }
                }
            }
        }
    }

    confirmDeleteAccount?.let { target ->
        AlertDialog(
            onDismissRequest = { confirmDeleteAccount = null },
            title = { Text("Delete Account ${target.accountCode}?") },
            text = {
                Text("Deletion succeeds only if '${target.accountName}' has no child accounts and zero draft or posted journal lines.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteAccount(target)
                        confirmDeleteAccount = null
                    },
                    modifier = Modifier.testTag("coa_confirm_delete_button"),
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteAccount = null }) { Text("Cancel") }
            },
        )
    }
}
