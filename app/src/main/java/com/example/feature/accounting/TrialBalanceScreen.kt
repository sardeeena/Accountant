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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Balance
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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

@Composable
fun TrialBalanceScreen(
    uiState: TrialBalanceUiState,
    onNavigateBack: () -> Unit,
    onPeriodSelected: (String?) -> Unit,
    onDateRangeChanged: (String, String) -> Unit,
    onIncludeZeroChanged: (Boolean) -> Unit,
    onOpenAccountLedger: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val company = uiState.workspace?.company
    val report = uiState.report
    val currency = report?.baseCurrencyCode ?: company?.baseCurrencyCode ?: "EGP"
    val precision = report?.decimalPrecision ?: 2

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("trial_balance_screen"),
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
                        Text("Trial Balance", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = company?.let { "${it.displayName} (${it.code})" } ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = AccountantTheme.colors.textSecondary,
                        )
                    }
                    if (report != null && report.hasPostedActivity) {
                        StatusBadge(
                            text = if (report.isBalanced) "Reconciled" else "Imbalance",
                            tone = if (report.isBalanced) BadgeTone.Success else BadgeTone.Error,
                            modifier = Modifier.testTag("tb_reconciliation_badge"),
                        )
                    }
                }
                HorizontalDivider(color = AccountantTheme.colors.border)
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("trial_balance_list"),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                LedgerCard(modifier = Modifier.fillMaxWidth()) {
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
                                .testTag("tb_start_date_input"),
                        )
                        OutlinedTextField(
                            value = uiState.endDateIso,
                            onValueChange = { onDateRangeChanged(uiState.startDateIso, it) },
                            label = { Text("To (YYYY-MM-DD)") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tb_end_date_input"),
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Show Zero-Balance Accounts", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = uiState.includeZeroAccounts,
                            onCheckedChange = onIncludeZeroChanged,
                            modifier = Modifier.testTag("tb_include_zero_switch"),
                        )
                    }
                }
            }

            if (report == null || (!report.hasPostedActivity && report.rows.isEmpty())) {
                item {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        EmptyStatePanel(
                            icon = Icons.Outlined.Balance,
                            badge = "No Posted Entries",
                            title = "Trial Balance Is Empty",
                            description = "Draft entries are excluded. Post balanced double-entry journals to compute Trial Balance columns.",
                        )
                    }
                }
            } else {
                item {
                    LedgerCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tb_grand_totals_card"),
                    ) {
                        Text("Reconciliation Totals ($currency)", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        TrialTotalsRow(
                            "Opening",
                            AccountingFormatters.formatDecimal(report.totalOpeningDebit, precision),
                            AccountingFormatters.formatDecimal(report.totalOpeningCredit, precision),
                        )
                        TrialTotalsRow(
                            "Period",
                            AccountingFormatters.formatDecimal(report.totalPeriodDebit, precision),
                            AccountingFormatters.formatDecimal(report.totalPeriodCredit, precision),
                        )
                        TrialTotalsRow(
                            "Closing",
                            AccountingFormatters.formatDecimal(report.totalClosingDebit, precision),
                            AccountingFormatters.formatDecimal(report.totalClosingCredit, precision),
                        )
                    }
                }

                items(report.rows, key = { it.accountId }) { row ->
                    val indentDp = (row.depth.coerceAtMost(4) * 12).dp
                    LedgerCard(
                        onClick = if (!row.isGroupSummary) {
                            { onOpenAccountLedger(row.accountId) }
                        } else {
                            null
                        },
                        containerColor = if (row.isGroupSummary) {
                            MaterialTheme.colorScheme.surfaceVariant
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = indentDp)
                            .testTag("tb_row_${row.accountCode}"),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${row.accountCode} — ${row.accountName}",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = if (row.isGroupSummary) FontWeight.Bold else FontWeight.Medium,
                                ),
                                modifier = Modifier.weight(1f),
                            )
                            if (row.isGroupSummary) {
                                StatusBadge(text = "Group Subtotal", tone = BadgeTone.Primary)
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column {
                                Text("Period DR / CR", style = MaterialTheme.typography.labelSmall, color = AccountantTheme.colors.textMuted)
                                Text(
                                    "${AccountingFormatters.formatDecimal(row.periodDebit, precision)} / ${AccountingFormatters.formatDecimal(row.periodCredit, precision)}",
                                    style = AccountantTextStyles.NumericCode,
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Closing DR / CR", style = MaterialTheme.typography.labelSmall, color = AccountantTheme.colors.textMuted)
                                Text(
                                    "${AccountingFormatters.formatDecimal(row.closingDebit, precision)} / ${AccountingFormatters.formatDecimal(row.closingCredit, precision)}",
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

@Composable
private fun TrialTotalsRow(label: String, debit: String, credit: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = AccountantTheme.colors.textSecondary)
        Text(
            text = "DR $debit  •  CR $credit",
            style = AccountantTextStyles.NumericCode,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
