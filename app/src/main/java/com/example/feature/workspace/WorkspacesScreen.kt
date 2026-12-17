package com.example.feature.workspace

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import com.example.core.design.AccountantTextStyles
import com.example.core.design.AccountantTheme
import com.example.core.design.BadgeTone
import com.example.core.design.EmptyStatePanel
import com.example.core.design.LedgerCard
import com.example.core.design.SectionHeader
import com.example.core.design.StatusBadge
import com.example.core.model.CompanyWorkspace
import com.example.core.model.TaxProfileVerificationStatus

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorkspacesScreen(
    uiState: WorkspacesUiState,
    onSearchQueryChanged: (String) -> Unit,
    onFilterChanged: (WorkspaceFilter) -> Unit,
    onCreateCompany: () -> Unit,
    onOpenCompanyDetail: (String) -> Unit,
    onSelectWorkspace: (String) -> Unit,
    onArchiveCompany: (String) -> Unit,
    onRestoreCompany: (String) -> Unit,
    onClearFeedback: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var pendingArchiveTarget by remember { mutableStateOf<CompanyWorkspace?>(null) }
    var pendingRestoreTarget by remember { mutableStateOf<CompanyWorkspace?>(null) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("workspaces_screen"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            SectionHeader(
                title = "Client Workspaces",
                subtitle = "Isolated Egyptian company profiles, settings, periods & tax configurations",
                trailing = {
                    Button(
                        onClick = onCreateCompany,
                        modifier = Modifier.testTag("create_company_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("New Company")
                    }
                },
            )
        }

        if (!uiState.feedbackMessage.isNullOrBlank()) {
            item {
                Surface(
                    color = if (uiState.feedbackIsError) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        AccountantTheme.colors.successContainer
                    },
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("workspaces_feedback_banner"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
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
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Dismiss message",
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = onSearchQueryChanged,
                    label = { Text("Search name, code, TRN, or CR") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null,
                        )
                    },
                    trailingIcon = {
                        if (uiState.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChanged("") }) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Clear search",
                                )
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("workspaces_search_input"),
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    WorkspaceFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = uiState.filter == filter,
                            onClick = { onFilterChanged(filter) },
                            label = { Text(filter.label) },
                            modifier = Modifier.testTag("filter_chip_${filter.name.lowercase()}"),
                        )
                    }
                }
            }
        }

        if (uiState.workspaces.isEmpty()) {
            item {
                val emptyTitle = when {
                    uiState.totalCount == 0 -> "No Client Workspaces Yet"
                    uiState.searchQuery.isNotBlank() -> "No Matching Companies"
                    uiState.filter == WorkspaceFilter.ARCHIVED -> "No Archived Companies"
                    else -> "No Active Companies"
                }
                val emptyDesc = when {
                    uiState.totalCount == 0 ->
                        "Create your first isolated Egyptian client company workspace to configure its financial year, accounting standard, periods, and tax profile."
                    uiState.searchQuery.isNotBlank() ->
                        "No company matched '${uiState.searchQuery}'. Try a different name, code, or registration number."
                    uiState.filter == WorkspaceFilter.ARCHIVED ->
                        "Archived companies remain safely preserved here and can be restored at any time."
                    else ->
                        "All registered companies are currently archived. Switch to the Archived filter to restore one, or create a new company."
                }
                EmptyStatePanel(
                    icon = Icons.Outlined.Apartment,
                    badge = if (uiState.totalCount == 0) "M2 Multi-Company Ready" else null,
                    title = emptyTitle,
                    description = emptyDesc,
                    action = if (uiState.totalCount == 0) {
                        {
                            Button(
                                onClick = onCreateCompany,
                                modifier = Modifier.testTag("empty_create_company_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Create First Company")
                            }
                        }
                    } else null,
                )
            }
        } else {
            items(uiState.workspaces, key = { it.company.id }) { workspace ->
                val isSelected = workspace.company.id == uiState.activeWorkspaceId
                CompanyWorkspaceCard(
                    workspace = workspace,
                    isSelected = isSelected,
                    onOpenDetail = { onOpenCompanyDetail(workspace.company.id) },
                    onSelect = { onSelectWorkspace(workspace.company.id) },
                    onArchive = { pendingArchiveTarget = workspace },
                    onRestore = { pendingRestoreTarget = workspace },
                )
            }
        }
    }

    pendingArchiveTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingArchiveTarget = null },
            title = { Text("Archive Company Workspace?") },
            text = {
                Text(
                    "Archiving '${target.company.displayName}' (${target.company.code}) removes it from active workspaces without deleting any accounting, period, tax, or audit records. You can restore it anytime.",
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onArchiveCompany(target.company.id)
                        pendingArchiveTarget = null
                    },
                    modifier = Modifier.testTag("confirm_archive_button"),
                ) {
                    Text("Archive")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingArchiveTarget = null }) {
                    Text("Cancel")
                }
            },
        )
    }

    pendingRestoreTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingRestoreTarget = null },
            title = { Text("Restore Company Workspace?") },
            text = {
                Text(
                    "Restore '${target.company.displayName}' (${target.company.code}) to Active status so it can be selected as an active workspace?",
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRestoreCompany(target.company.id)
                        pendingRestoreTarget = null
                    },
                    modifier = Modifier.testTag("confirm_restore_button"),
                ) {
                    Text("Restore")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestoreTarget = null }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun CompanyWorkspaceCard(
    workspace: CompanyWorkspace,
    isSelected: Boolean,
    onOpenDetail: () -> Unit,
    onSelect: () -> Unit,
    onArchive: () -> Unit,
    onRestore: () -> Unit,
) {
    val company = workspace.company
    val borderColor = if (isSelected) {
        MaterialTheme.colorScheme.primary
    } else {
        AccountantTheme.colors.border
    }

    Surface(
        onClick = onOpenDetail,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("company_card_${company.code}"),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = company.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    if (company.displayName != company.name) {
                        Text(
                            text = company.name,
                            style = MaterialTheme.typography.bodySmall,
                            color = AccountantTheme.colors.textSecondary,
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${company.code} • ${company.legalEntityType.displayName}",
                        style = AccountantTextStyles.NumericCode,
                        color = AccountantTheme.colors.textSecondary,
                    )
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (isSelected) {
                        StatusBadge(text = "Active Workspace", tone = BadgeTone.Primary)
                    }
                    StatusBadge(
                        text = if (company.isArchived) "Archived" else "Active",
                        tone = if (company.isArchived) BadgeTone.Neutral else BadgeTone.Success,
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusBadge(text = company.baseCurrencyCode, tone = BadgeTone.Accent)
                workspace.settings?.let { settings ->
                    StatusBadge(text = settings.accountingStandard.code, tone = BadgeTone.Neutral)
                }
                val taxStatus = workspace.taxProfile?.verificationStatus ?: TaxProfileVerificationStatus.NOT_CONFIGURED
                StatusBadge(
                    text = "Tax: ${taxStatus.displayName}",
                    tone = when (taxStatus) {
                        TaxProfileVerificationStatus.VERIFIED -> BadgeTone.Success
                        TaxProfileVerificationStatus.AWAITING_VERIFICATION -> BadgeTone.Accent
                        else -> BadgeTone.Neutral
                    },
                )
            }

            if (!company.taxRegistrationNumber.isNullOrBlank() || !company.commercialRegistrationNumber.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                val regSummary = buildString {
                    if (!company.taxRegistrationNumber.isNullOrBlank()) {
                        append("TRN: ${company.taxRegistrationNumber}")
                    }
                    if (!company.commercialRegistrationNumber.isNullOrBlank()) {
                        if (isNotEmpty()) append("  •  ")
                        append("CR: ${company.commercialRegistrationNumber}")
                    }
                }
                Text(
                    text = regSummary,
                    style = AccountantTextStyles.NumericCode,
                    color = AccountantTheme.colors.textSecondary,
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = AccountantTheme.colors.border)
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!company.isArchived) {
                    if (isSelected) {
                        OutlinedButton(
                            onClick = onOpenDetail,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Selected • Open")
                        }
                    } else {
                        Button(
                            onClick = onSelect,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("select_workspace_${company.code}"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.SwapHoriz,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Switch To")
                        }
                        OutlinedButton(
                            onClick = onOpenDetail,
                            modifier = Modifier.testTag("open_company_${company.code}"),
                        ) {
                            Text("Details")
                        }
                    }
                    IconButton(
                        onClick = onArchive,
                        modifier = Modifier.testTag("archive_company_${company.code}"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Archive,
                            contentDescription = "Archive ${company.displayName}",
                            tint = AccountantTheme.colors.textSecondary,
                        )
                    }
                } else {
                    OutlinedButton(
                        onClick = onOpenDetail,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Inspect Record")
                    }
                    Button(
                        onClick = onRestore,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("restore_company_${company.code}"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Unarchive,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Restore")
                    }
                }
            }
        }
    }
}
