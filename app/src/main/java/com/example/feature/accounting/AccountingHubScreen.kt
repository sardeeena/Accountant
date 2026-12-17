package com.example.feature.accounting

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Balance
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.design.AccountantTextStyles
import com.example.core.design.AccountantTheme
import com.example.core.design.BadgeTone
import com.example.core.design.EmptyStatePanel
import com.example.core.design.LedgerCard
import com.example.core.design.SectionHeader
import com.example.core.design.StatusBadge
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AccountingHubScreen(
    uiState: AccountingHubUiState,
    onOpenChartOfAccounts: (String) -> Unit,
    onOpenJournals: (String) -> Unit,
    onCreateJournal: (String) -> Unit,
    onOpenGeneralLedger: (String) -> Unit,
    onOpenTrialBalance: (String) -> Unit,
    onOpenCompanyPeriods: (String) -> Unit,
    onSwitchWorkspace: () -> Unit,
    onCreateCompany: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val workspace = uiState.activeWorkspace

    if (workspace == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(20.dp)
                .testTag("accounting_hub_no_workspace"),
            contentAlignment = Alignment.Center,
        ) {
            EmptyStatePanel(
                icon = Icons.Outlined.Business,
                badge = "Workspace Required",
                title = "Select a Client Company First",
                description = "Double-entry ledgers, journals, and trial balances are strictly isolated per client company.",
                action = {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onSwitchWorkspace,
                            modifier = Modifier.testTag("accounting_select_workspace_button"),
                        ) {
                            Icon(Icons.Outlined.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Select Workspace")
                        }
                        OutlinedButton(onClick = onCreateCompany) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("New Company")
                        }
                    }
                },
            )
        }
        return
    }

    val company = workspace.company
    val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 720.dp

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("accounting_hub_screen"),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                LedgerCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            StatusBadge(
                                text = if (company.isArchived) "Archived (Read-Only Reports)" else "Double-Entry Active",
                                tone = if (company.isArchived) BadgeTone.Neutral else BadgeTone.Success,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = company.displayName,
                                style = MaterialTheme.typography.headlineSmall,
                            )
                            Text(
                                text = "${company.code} • Base ${company.baseCurrencyCode} • ${workspace.settings?.accountingStandard?.code ?: "EAS"}",
                                style = AccountantTextStyles.NumericCode,
                                color = AccountantTheme.colors.textSecondary,
                            )
                        }
                        if (!company.isArchived) {
                            Button(
                                onClick = { onCreateJournal(company.id) },
                                modifier = Modifier.testTag("accounting_quick_new_journal_button"),
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("New Journal")
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = AccountantTheme.colors.border)
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        HubStat("Accounts", "${uiState.accountCount} (${uiState.postableAccountCount} postable)")
                        HubStat("Drafts", "${uiState.draftJournalCount}")
                        HubStat("Posted", "${uiState.postedJournalCount + uiState.reversedJournalCount}")
                        HubStat("Open Periods", "${uiState.openPeriodCount}")
                    }
                }
            }

            item {
                SectionHeader(
                    title = "Accounting Engine",
                    subtitle = "Authoritative double-entry books for ${company.displayName}",
                )
            }

            item {
                val cards = listOf(
                    Triple(
                        "Chart of Accounts",
                        "${uiState.accountCount} accounts configured • Hierarchical EAS tree",
                        Icons.Outlined.AccountTree,
                    ) to Pair("accounting_nav_coa") { onOpenChartOfAccounts(company.id) },
                    Triple(
                        "Journal Entries",
                        "${uiState.draftJournalCount} draft • ${uiState.postedJournalCount} posted • ${uiState.reversedJournalCount} reversed",
                        Icons.Outlined.Book,
                    ) to Pair("accounting_nav_journals") { onOpenJournals(company.id) },
                    Triple(
                        "General Ledger",
                        "Account movement, opening/closing balance & drill-down",
                        Icons.AutoMirrored.Outlined.MenuBook,
                    ) to Pair("accounting_nav_gl") { onOpenGeneralLedger(company.id) },
                    Triple(
                        "Trial Balance",
                        "Reconciled debit & credit verification across posted entries",
                        Icons.Outlined.Balance,
                    ) to Pair("accounting_nav_tb") { onOpenTrialBalance(company.id) },
                )

                if (isWide) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        cards.chunked(2).forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                rowItems.forEach { (meta, action) ->
                                    AccountingModuleCard(
                                        title = meta.first,
                                        subtitle = meta.second,
                                        icon = meta.third,
                                        onClick = action.second,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag(action.first),
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        cards.forEach { (meta, action) ->
                            AccountingModuleCard(
                                title = meta.first,
                                subtitle = meta.second,
                                icon = meta.third,
                                onClick = action.second,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag(action.first),
                            )
                        }
                    }
                }
            }

            item {
                LedgerCard(
                    onClick = { onOpenCompanyPeriods(company.id) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("accounting_nav_periods"),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DateRange,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Column {
                                Text("Accounting Periods & Book Closing", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "${uiState.openPeriodCount} open • ${uiState.closedPeriodCount} closed",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AccountantTheme.colors.textSecondary,
                                )
                            }
                        }
                        StatusBadge(text = "Controls", tone = BadgeTone.Primary)
                    }
                }
            }

            item {
                SectionHeader(
                    title = "Accounting Audit Trail",
                    subtitle = "Immutable record of chart updates, postings, reversals, and period closures",
                )
                Spacer(modifier = Modifier.height(8.dp))
                LedgerCard(modifier = Modifier.fillMaxWidth()) {
                    if (uiState.recentAuditRecords.isEmpty()) {
                        Text(
                            text = "No accounting events recorded yet for ${company.displayName}.",
                            style = MaterialTheme.typography.bodySmall,
                            color = AccountantTheme.colors.textSecondary,
                        )
                    } else {
                        uiState.recentAuditRecords.forEachIndexed { idx, record ->
                            if (idx > 0) {
                                HorizontalDivider(
                                    color = AccountantTheme.colors.border,
                                    modifier = Modifier.padding(vertical = 8.dp),
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top,
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.History,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Column {
                                        Text(
                                            text = record.details,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = dateFmt.format(Date(record.timestampEpochMillis)),
                                            style = AccountantTextStyles.NumericCode,
                                            color = AccountantTheme.colors.textMuted,
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                StatusBadge(text = record.eventType, tone = BadgeTone.Neutral)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HubStat(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = AccountantTheme.colors.textSecondary,
        )
        Text(
            text = value,
            style = AccountantTextStyles.NumericCode,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun AccountingModuleCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LedgerCard(onClick = onClick, modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = AccountantTheme.colors.textSecondary,
                )
            }
        }
    }
}
