package com.example.feature.workspace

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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.core.design.LedgerCard
import com.example.core.design.StatusBadge
import com.example.core.model.AccountingPeriod
import com.example.core.model.AccountingPeriodDraft
import com.example.core.model.AuditLog
import com.example.core.model.CompanyWorkspace
import com.example.core.model.TaxProfileDraft
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CompanyDetailScreen(
    uiState: CompanyDetailUiState,
    onNavigateBack: () -> Unit,
    onEditCompany: () -> Unit,
    onSwitchToWorkspace: () -> Unit,
    onArchiveCompany: () -> Unit,
    onRestoreCompany: () -> Unit,
    onAttemptDelete: () -> Unit,
    onCreatePeriod: (AccountingPeriodDraft, onSuccess: () -> Unit) -> Unit,
    onClosePeriod: (AccountingPeriod, closingDateIso: String, notes: String?, onSuccess: () -> Unit) -> Unit,
    onReopenPeriod: (AccountingPeriod, reason: String, onSuccess: () -> Unit) -> Unit,
    onSaveTaxProfile: (TaxProfileDraft) -> Unit,
    onOpenChartOfAccounts: () -> Unit,
    onOpenJournals: () -> Unit,
    onOpenTrialBalance: () -> Unit,
    onClearFeedback: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val workspace = uiState.workspace
    if (workspace == null) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = "Loading company workspace...",
                style = MaterialTheme.typography.bodyMedium,
                color = AccountantTheme.colors.textSecondary,
            )
        }
        return
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var showArchiveConfirm by remember { mutableStateOf(false) }
    var showRestoreConfirm by remember { mutableStateOf(false) }
    val tabs = listOf("Profile", "Periods", "Tax Profile", "Audit Log")
    val company = workspace.company

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("company_detail_screen"),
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
                            contentDescription = "Back to workspaces",
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = company.displayName,
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            text = "${company.code} • ${company.baseCurrencyCode} • ${company.legalEntityType.displayName}",
                            style = AccountantTextStyles.NumericCode,
                            color = AccountantTheme.colors.textSecondary,
                        )
                    }
                    StatusBadge(
                        text = when {
                            company.isArchived -> "Archived"
                            uiState.isActiveWorkspace -> "Active Workspace"
                            else -> "Active"
                        },
                        tone = when {
                            company.isArchived -> BadgeTone.Neutral
                            uiState.isActiveWorkspace -> BadgeTone.Primary
                            else -> BadgeTone.Success
                        },
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                }

                TabRow(selectedTabIndex = selectedTab) {
                    tabs.forEachIndexed { index, title ->
                        Tab(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            text = { Text(title) },
                            modifier = Modifier.testTag("detail_tab_${title.lowercase().replace(' ', '_')}"),
                        )
                    }
                }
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
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Dismiss",
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            when (selectedTab) {
                0 -> {
                    item {
                        CompanyProfileTabContent(
                            workspace = workspace,
                            isActiveWorkspace = uiState.isActiveWorkspace,
                            onEditCompany = onEditCompany,
                            onSwitchToWorkspace = onSwitchToWorkspace,
                            onOpenChartOfAccounts = onOpenChartOfAccounts,
                            onOpenJournals = onOpenJournals,
                            onOpenTrialBalance = onOpenTrialBalance,
                            onRequestArchive = { showArchiveConfirm = true },
                            onRequestRestore = { showRestoreConfirm = true },
                            onAttemptDelete = onAttemptDelete,
                        )
                    }
                }
                1 -> {
                    item {
                        CompanyPeriodsSection(
                            isArchived = company.isArchived,
                            periods = uiState.periods,
                            closures = uiState.periodClosures,
                            onAddPeriod = onCreatePeriod,
                            onClosePeriod = onClosePeriod,
                            onReopenPeriod = onReopenPeriod,
                        )
                    }
                }
                2 -> {
                    item {
                        CompanyTaxProfileSection(
                            isArchived = company.isArchived,
                            taxProfile = uiState.taxProfile,
                            onSaveTaxProfile = onSaveTaxProfile,
                        )
                    }
                }
                3 -> {
                    if (uiState.auditLogs.isEmpty()) {
                        item {
                            LedgerCard(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "No audit events recorded for this company yet.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = AccountantTheme.colors.textSecondary,
                                )
                            }
                        }
                    } else {
                        items(uiState.auditLogs, key = { it.id }) { log ->
                            CompanyAuditRow(log)
                        }
                    }
                }
            }
        }
    }

    if (showArchiveConfirm) {
        AlertDialog(
            onDismissRequest = { showArchiveConfirm = false },
            title = { Text("Archive Company?") },
            text = {
                Text("Archiving '${company.displayName}' protects all historical data while removing it from active workspaces.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onArchiveCompany()
                        showArchiveConfirm = false
                    },
                ) {
                    Text("Archive")
                }
            },
            dismissButton = {
                TextButton(onClick = { showArchiveConfirm = false }) { Text("Cancel") }
            },
        )
    }

    if (showRestoreConfirm) {
        AlertDialog(
            onDismissRequest = { showRestoreConfirm = false },
            title = { Text("Restore Company?") },
            text = {
                Text("Restore '${company.displayName}' to Active status?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRestoreCompany()
                        showRestoreConfirm = false
                    },
                ) {
                    Text("Restore")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRestoreConfirm = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun CompanyProfileTabContent(
    workspace: CompanyWorkspace,
    isActiveWorkspace: Boolean,
    onEditCompany: () -> Unit,
    onSwitchToWorkspace: () -> Unit,
    onOpenChartOfAccounts: () -> Unit,
    onOpenJournals: () -> Unit,
    onOpenTrialBalance: () -> Unit,
    onRequestArchive: () -> Unit,
    onRequestRestore: () -> Unit,
    onAttemptDelete: () -> Unit,
) {
    val company = workspace.company
    val settings = workspace.settings
    val dateFmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (!company.isArchived) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (!isActiveWorkspace) {
                    Button(
                        onClick = onSwitchToWorkspace,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("detail_activate_workspace_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.SwapHoriz,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Activate Workspace")
                    }
                }
                OutlinedButton(
                    onClick = onEditCompany,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("detail_edit_company_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Edit Profile")
                }
            }
        }

        LedgerCard(modifier = Modifier.fillMaxWidth()) {
            Text("Accounting Books (M3)", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onOpenChartOfAccounts,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("detail_open_coa_button"),
                ) {
                    Text("Accounts")
                }
                OutlinedButton(
                    onClick = onOpenJournals,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("detail_open_journals_button"),
                ) {
                    Text("Journals")
                }
                OutlinedButton(
                    onClick = onOpenTrialBalance,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("detail_open_tb_button"),
                ) {
                    Text("Trial Bal.")
                }
            }
        }

        LedgerCard(modifier = Modifier.fillMaxWidth()) {
            Text("Identity & Registration", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(10.dp))
            DetailRow("Legal Name", company.name)
            DetailRow("Display Name", company.displayName)
            DetailRow("Workspace Code", company.code)
            DetailRow("Entity Type", company.legalEntityType.displayName)
            DetailRow("Tax Reg. No. (TRN)", company.taxRegistrationNumber ?: "Not provided")
            DetailRow("VAT Reg. No.", company.vatRegistrationNumber ?: "Not provided")
            DetailRow("Commercial Reg.", company.commercialRegistrationNumber ?: "Not provided")
            DetailRow("Tax Office", company.taxOffice ?: "Not provided")
        }

        LedgerCard(modifier = Modifier.fillMaxWidth()) {
            Text("Accounting & Fiscal Year", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(10.dp))
            DetailRow("Base Currency", company.baseCurrencyCode)
            DetailRow("Accounting Standard", settings?.accountingStandard?.displayName ?: "EAS")
            DetailRow("Decimal Precision", "${settings?.decimalPrecision ?: 2} digits")
            DetailRow(
                "Financial Year",
                "${company.fiscalYearStartMonth}/${company.fiscalYearStartDay} – ${company.fiscalYearEndMonth}/${company.fiscalYearEndDay}",
            )
            DetailRow("VAT Registered", if (settings?.vatRegistered == true) "Yes" else "No")
            DetailRow("ETA e-Invoice", if (settings?.eInvoiceEnabled == true) "Applicable" else "No")
            DetailRow("ETA e-Receipt", if (settings?.eReceiptEnabled == true) "Applicable" else "No")
        }

        LedgerCard(modifier = Modifier.fillMaxWidth()) {
            Text("Business, Contact & Audit Metadata", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(10.dp))
            DetailRow("Activity", company.businessActivity ?: "Not provided")
            DetailRow("Address", company.businessAddress ?: "Not provided")
            DetailRow("Email", company.contactEmail ?: "Not provided")
            DetailRow("Phone", company.contactPhone ?: "Not provided")
            DetailRow("Notes", company.notes ?: "None")
            HorizontalDivider(
                color = AccountantTheme.colors.border,
                modifier = Modifier.padding(vertical = 8.dp),
            )
            DetailRow("Created", dateFmt.format(Date(company.createdAtEpochMillis)))
            DetailRow("Updated", dateFmt.format(Date(company.updatedAtEpochMillis)))
            company.archivedAtEpochMillis?.let { archivedAt ->
                DetailRow("Archived", dateFmt.format(Date(archivedAt)))
            }
        }

        LedgerCard(modifier = Modifier.fillMaxWidth()) {
            Text("Lifecycle & Protection", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (!company.isArchived) {
                    OutlinedButton(
                        onClick = onRequestArchive,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("detail_archive_button"),
                    ) {
                        Icon(Icons.Outlined.Archive, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Archive")
                    }
                } else {
                    Button(
                        onClick = onRequestRestore,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("detail_restore_button"),
                    ) {
                        Icon(Icons.Outlined.Unarchive, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Restore")
                    }
                }
                OutlinedButton(
                    onClick = onAttemptDelete,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("detail_delete_protection_button"),
                ) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Delete Check")
                }
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = AccountantTheme.colors.textSecondary,
            modifier = Modifier.weight(0.42f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(0.58f),
        )
    }
}

@Composable
private fun CompanyAuditRow(log: AuditLog) {
    val formatter = remember { SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US) }
    LedgerCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusBadge(text = log.action, tone = BadgeTone.Primary)
            Text(
                text = formatter.format(Date(log.timestampEpochMillis)),
                style = AccountantTextStyles.NumericCode,
                color = AccountantTheme.colors.textMuted,
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = log.summary,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}
