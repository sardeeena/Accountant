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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material3.AlertDialog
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
import com.example.core.design.StatusBadge
import com.example.core.model.CalendarDay
import com.example.core.model.JournalStatus
import com.example.core.model.LedgerStatusFilter

@Composable
fun GeneralLedgerScreen(
    uiState: GeneralLedgerUiState,
    onNavigateBack: () -> Unit,
    onAccountSelected: (String?) -> Unit,
    onPeriodSelected: (String?) -> Unit,
    onDateRangeChanged: (String, String) -> Unit,
    onStatusFilterChanged: (LedgerStatusFilter) -> Unit,
    onOpenJournalDetail: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val company = uiState.workspace?.company
    val report = uiState.report
    val currency = report?.baseCurrencyCode ?: company?.baseCurrencyCode ?: "EGP"
    val precision = report?.decimalPrecision ?: 2
    val selectedAccount = uiState.accounts.firstOrNull { it.id == uiState.selectedAccountId }

    var showAccountPicker by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("general_ledger_screen"),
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
                        Text("General Ledger", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = company?.let { "${it.displayName} (${it.code})" } ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = AccountantTheme.colors.textSecondary,
                        )
                    }
                    StatusBadge(text = "Posted Only", tone = BadgeTone.Primary)
                }
                HorizontalDivider(color = AccountantTheme.colors.border)
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("general_ledger_list"),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                LedgerCard(modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { showAccountPicker = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gl_account_filter_button"),
                    ) {
                        Text(
                            text = selectedAccount?.let { "${it.accountCode} — ${it.accountName}" }
                                ?: "Account: All Postable Accounts",
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = uiState.selectedPeriodId == null,
                                onClick = { onPeriodSelected(null) },
                                label = { Text("All Periods") },
                            )
                        }
                        items(uiState.periods, key = { it.id }) { p ->
                            FilterChip(
                                selected = uiState.selectedPeriodId == p.id,
                                onClick = { onPeriodSelected(p.id) },
                                label = { Text(p.periodName) },
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(LedgerStatusFilter.entries) { filter ->
                            FilterChip(
                                selected = uiState.statusFilter == filter,
                                onClick = { onStatusFilterChanged(filter) },
                                label = { Text(filter.displayName) },
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = uiState.startDateIso,
                            onValueChange = { onDateRangeChanged(it, uiState.endDateIso) },
                            label = { Text("From (YYYY-MM-DD)") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("gl_start_date_input"),
                        )
                        OutlinedTextField(
                            value = uiState.endDateIso,
                            onValueChange = { onDateRangeChanged(uiState.startDateIso, it) },
                            label = { Text("To (YYYY-MM-DD)") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("gl_end_date_input"),
                        )
                    }
                }
            }

            if (report != null) {
                item {
                    LedgerCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gl_summary_card"),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = report.account?.let { "${it.accountCode} ${it.accountName}" } ?: "All Accounts",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            report.account?.let {
                                StatusBadge(text = "Normal ${it.normalBalance.shortLabel}", tone = BadgeTone.Primary)
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        if (report.account != null) {
                            LedgerSummaryRow(
                                "Opening Balance",
                                AccountingFormatters.formatMoney(report.openingBalance, currency, precision),
                            )
                        }
                        LedgerSummaryRow(
                            "Period Debits",
                            AccountingFormatters.formatMoney(report.totalDebit, currency, precision),
                        )
                        LedgerSummaryRow(
                            "Period Credits",
                            AccountingFormatters.formatMoney(report.totalCredit, currency, precision),
                        )
                        LedgerSummaryRow(
                            if (report.account != null) "Closing Balance" else "Net Movement (DR - CR)",
                            AccountingFormatters.formatMoney(report.closingBalance, currency, precision),
                        )
                    }
                }
            }

            val rows = report?.rows.orEmpty()
            if (rows.isEmpty()) {
                item {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        EmptyStatePanel(
                            icon = Icons.AutoMirrored.Outlined.MenuBook,
                            badge = "No Posted Activity",
                            title = "No General Ledger Lines",
                            description = "Draft journals never appear in the General Ledger. Post a balanced journal entry or adjust your filters to inspect movements.",
                        )
                    }
                }
            } else {
                items(rows, key = { it.lineId }) { row ->
                    LedgerCard(
                        onClick = { onOpenJournalDetail(row.journalEntryId) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gl_row_${row.entryNumber}_${row.accountCode}"),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${row.entryNumber} • ${CalendarDay(row.entryDateEpochDay).formatIso()}",
                                style = AccountantTextStyles.NumericCode,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            StatusBadge(
                                text = row.status.displayName,
                                tone = if (row.status == JournalStatus.POSTED) BadgeTone.Success else BadgeTone.Neutral,
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${row.accountCode} — ${row.accountName}",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = row.lineDescription ?: row.entryDescription,
                            style = MaterialTheme.typography.bodySmall,
                            color = AccountantTheme.colors.textSecondary,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        HorizontalDivider(color = AccountantTheme.colors.border)
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column {
                                Text("Debit", style = MaterialTheme.typography.labelSmall, color = AccountantTheme.colors.textMuted)
                                Text(
                                    AccountingFormatters.formatDecimal(row.debitBase, precision),
                                    style = AccountantTextStyles.NumericCode,
                                )
                            }
                            Column {
                                Text("Credit", style = MaterialTheme.typography.labelSmall, color = AccountantTheme.colors.textMuted)
                                Text(
                                    AccountingFormatters.formatDecimal(row.creditBase, precision),
                                    style = AccountantTextStyles.NumericCode,
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    "Running (${row.normalBalance.shortLabel})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AccountantTheme.colors.textMuted,
                                )
                                Text(
                                    AccountingFormatters.formatMoney(row.runningBalance, currency, precision),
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

    if (showAccountPicker) {
        AlertDialog(
            onDismissRequest = { showAccountPicker = false },
            title = { Text("Filter by Account") },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    TextButton(
                        onClick = {
                            onAccountSelected(null)
                            showAccountPicker = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("All Postable Accounts")
                    }
                    uiState.accounts.forEach { acc ->
                        TextButton(
                            onClick = {
                                onAccountSelected(acc.id)
                                showAccountPicker = false
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("${acc.accountCode} — ${acc.accountName}")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAccountPicker = false }) { Text("Close") }
            },
        )
    }
}

@Composable
private fun LedgerSummaryRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = AccountantTheme.colors.textSecondary,
        )
        Text(
            text = value,
            style = AccountantTextStyles.NumericMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
