package com.example.feature.dashboard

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
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.design.AccountantTextStyles
import com.example.core.design.AccountantTheme
import com.example.core.design.BadgeTone
import com.example.core.design.LedgerCard
import com.example.core.design.MetricPlaceholderCard
import com.example.core.design.SectionHeader
import com.example.core.design.StatusBadge
import com.example.core.model.CompanyWorkspace
import com.example.core.model.TaxProfileVerificationStatus
import com.example.feature.accounting.AccountingFormatters
import java.math.BigDecimal

private data class IndicatorDependencyInfo(
    val title: String,
    val milestone: String,
    val explanation: String,
    val prerequisites: List<String>,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    uiState: DashboardUiState,
    onNavigateToWorkspaces: () -> Unit,
    onNavigateToAccounting: () -> Unit,
    onCreateCompany: () -> Unit,
    onOpenWorkspaceDetail: (String) -> Unit,
    onOpenWorkspaceSwitcher: () -> Unit,
    onNavigateToModules: () -> Unit,
    onNavigateToSecurity: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedIndicator by remember { mutableStateOf<IndicatorDependencyInfo?>(null) }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 720.dp

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("dashboard_screen"),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item {
                val active = uiState.activeWorkspace
                if (active != null) {
                    ActiveWorkspaceOverviewCard(
                        workspace = active,
                        periodCount = uiState.activeCompanyPeriods.size,
                        onOpenDetail = { onOpenWorkspaceDetail(active.company.id) },
                        onOpenAccounting = onNavigateToAccounting,
                        onSwitchWorkspace = onOpenWorkspaceSwitcher,
                    )
                } else {
                    NoActiveWorkspaceCard(
                        ownerName = uiState.owner?.displayName ?: "Accountant",
                        firmName = uiState.owner?.firmName,
                        activeCount = uiState.activeWorkspaces.size,
                        totalCount = uiState.totalCompanyCount,
                        onCreateCompany = onCreateCompany,
                        onNavigateToWorkspaces = onNavigateToWorkspaces,
                        onOpenSwitcher = onOpenWorkspaceSwitcher,
                    )
                }
            }

            if (uiState.activeWorkspace != null) {
                item {
                    SectionHeader(
                        title = "Recent Company Activity",
                        subtitle = "Audit trail scoped strictly to ${uiState.activeWorkspace.company.displayName}",
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LedgerCard(modifier = Modifier.fillMaxWidth()) {
                        if (uiState.activeCompanyAuditLogs.isEmpty()) {
                            Text(
                                text = "No audit events logged yet for this company.",
                                style = MaterialTheme.typography.bodySmall,
                                color = AccountantTheme.colors.textSecondary,
                            )
                        } else {
                            uiState.activeCompanyAuditLogs.forEachIndexed { idx, log ->
                                if (idx > 0) {
                                    HorizontalDivider(
                                        color = AccountantTheme.colors.border,
                                        modifier = Modifier.padding(vertical = 8.dp),
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.History,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = log.summary,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    StatusBadge(text = log.action, tone = BadgeTone.Neutral)
                                }
                            }
                        }
                    }
                }
            }

            item {
                val summary = uiState.accountingSummary
                val hasPosted = summary?.hasPostedEntries == true
                SectionHeader(
                    title = if (hasPosted) {
                        "Ledger Summary (Derived From Posted Journals)"
                    } else {
                        "Financial Metrics (Awaiting Posted Journals)"
                    },
                    subtitle = if (hasPosted) {
                        "Calculated deterministically from ${summary?.postedEntryCount ?: 0} posted journal(s); drafts excluded"
                    } else {
                        "No sample or fabricated balances are displayed; post a journal in Accounting to activate"
                    },
                    trailing = {
                        OutlinedButton(onClick = onNavigateToModules) {
                            Text("Modules")
                        }
                    },
                )
            }

            item {
                val summary = uiState.accountingSummary
                val hasPosted = summary?.hasPostedEntries == true
                val curr = summary?.baseCurrencyCode ?: "EGP"
                val prec = summary?.decimalPrecision ?: 2

                val revText = if (hasPosted && summary?.totalRevenue != null) {
                    AccountingFormatters.formatMoney(summary.totalRevenue, curr, prec)
                } else {
                    "—"
                }
                val revStatus = if (hasPosted && summary?.totalExpenses != null) {
                    "Exp ${AccountingFormatters.formatMoney(summary.totalExpenses, curr, prec)}"
                } else {
                    "No posted entries"
                }
                val profitText = if (hasPosted && summary?.netProfit != null) {
                    AccountingFormatters.formatMoney(summary.netProfit, curr, prec)
                } else {
                    "—"
                }
                val profitStatus = if (hasPosted) "From posted journals" else "Requires posted entries"
                val cashText = if (hasPosted && summary?.cashAndBankBalance != null) {
                    AccountingFormatters.formatMoney(summary.cashAndBankBalance, curr, prec)
                } else {
                    "—"
                }
                val cashStatus = if (hasPosted) "Cash & bank accounts" else "No posted cash lines"

                val indicators = remember {
                    listOf(
                        IndicatorDependencyInfo(
                            title = "Revenue & Expenses",
                            milestone = "M3 Ledger (Active)",
                            explanation = "Derived exclusively from posted double-entry revenue and expense journal lines.",
                            prerequisites = listOf(
                                "Active client workspace (M2 — Ready)",
                                "Chart of Accounts (M3 — Ready)",
                                "Posted balanced journal entries (M3 — Ready)",
                            ),
                        ),
                        IndicatorDependencyInfo(
                            title = "Net Profit",
                            milestone = "M3 Ledger (Active)",
                            explanation = "Calculated deterministically using BigDecimal arithmetic across posted and reversed ledger entries.",
                            prerequisites = listOf(
                                "Posted income & expense ledger accounts (M3 — Ready)",
                                "Accounting vs taxable profit separation (M6)",
                            ),
                        ),
                        IndicatorDependencyInfo(
                            title = "Cash & Bank Balances",
                            milestone = "M3 Ledger / M4 Banking",
                            explanation = "Shows posted cash & bank account balances from M3; bank statement import and reconciliation arrive in M4.",
                            prerequisites = listOf(
                                "Posted cash & bank journal lines (M3 — Ready)",
                                "Statement import & reconciliation (M4)",
                            ),
                        ),
                        IndicatorDependencyInfo(
                            title = "Receivables & Payables",
                            milestone = "M4 Invoicing",
                            explanation = "Tracks open customer tax invoices and supplier bills with partial payment matching.",
                            prerequisites = listOf(
                                "Customer & supplier sub-ledgers (M4)",
                                "Posted sales & purchase invoices (M4)",
                            ),
                        ),
                    )
                }

                if (isWide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        MetricPlaceholderCard(
                            title = "Revenue & Expenses",
                            valueText = revText,
                            statusText = revStatus,
                            icon = Icons.Outlined.Insights,
                            badgeText = if (hasPosted) "Live M3" else "M3 Ledger",
                            badgeTone = if (hasPosted) BadgeTone.Success else BadgeTone.Neutral,
                            onClick = { selectedIndicator = indicators[0] },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kpi_revenue_expenses"),
                        )
                        MetricPlaceholderCard(
                            title = "Net Profit",
                            valueText = profitText,
                            statusText = profitStatus,
                            icon = Icons.Outlined.AccountBalanceWallet,
                            badgeText = if (hasPosted) "Live M3" else "M3 Ledger",
                            badgeTone = if (hasPosted) BadgeTone.Success else BadgeTone.Neutral,
                            onClick = { selectedIndicator = indicators[1] },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kpi_net_profit"),
                        )
                        MetricPlaceholderCard(
                            title = "Cash & Bank",
                            valueText = cashText,
                            statusText = cashStatus,
                            icon = Icons.Outlined.AccountBalance,
                            badgeText = if (hasPosted) "Ledger M3" else "M4 Banking",
                            badgeTone = if (hasPosted) BadgeTone.Primary else BadgeTone.Neutral,
                            onClick = { selectedIndicator = indicators[2] },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kpi_cash_bank"),
                        )
                        MetricPlaceholderCard(
                            title = "AR / AP Open",
                            valueText = "—",
                            statusText = "No open invoices",
                            icon = Icons.AutoMirrored.Outlined.ReceiptLong,
                            badgeText = "M4 Invoicing",
                            onClick = { selectedIndicator = indicators[3] },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kpi_ar_ap"),
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            MetricPlaceholderCard(
                                title = "Revenue & Expenses",
                                valueText = revText,
                                statusText = revStatus,
                                icon = Icons.Outlined.Insights,
                                badgeText = if (hasPosted) "Live M3" else "M3 Ledger",
                                badgeTone = if (hasPosted) BadgeTone.Success else BadgeTone.Neutral,
                                onClick = { selectedIndicator = indicators[0] },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("kpi_revenue_expenses"),
                            )
                            MetricPlaceholderCard(
                                title = "Net Profit",
                                valueText = profitText,
                                statusText = profitStatus,
                                icon = Icons.Outlined.AccountBalanceWallet,
                                badgeText = if (hasPosted) "Live M3" else "M3 Ledger",
                                badgeTone = if (hasPosted) BadgeTone.Success else BadgeTone.Neutral,
                                onClick = { selectedIndicator = indicators[1] },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("kpi_net_profit"),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            MetricPlaceholderCard(
                                title = "Cash & Bank",
                                valueText = cashText,
                                statusText = cashStatus,
                                icon = Icons.Outlined.AccountBalance,
                                badgeText = if (hasPosted) "Ledger M3" else "M4 Banking",
                                badgeTone = if (hasPosted) BadgeTone.Primary else BadgeTone.Neutral,
                                onClick = { selectedIndicator = indicators[2] },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("kpi_cash_bank"),
                            )
                            MetricPlaceholderCard(
                                title = "AR / AP Open",
                                valueText = "—",
                                statusText = "No open invoices",
                                icon = Icons.AutoMirrored.Outlined.ReceiptLong,
                                badgeText = "M4 Invoicing",
                                onClick = { selectedIndicator = indicators[3] },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("kpi_ar_ap"),
                            )
                        }
                    }
                }
            }

            item {
                SectionHeader(
                    title = "Foundation Diagnostics",
                    subtitle = "Live Room / SQLite and security state verified on this device",
                )
            }

            item {
                if (isWide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        DatabaseHealthCard(
                            uiState = uiState,
                            onNavigateToSecurity = onNavigateToSecurity,
                            modifier = Modifier.weight(1f),
                        )
                        AccountingGuardrailsCard(
                            modifier = Modifier.weight(1f),
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        DatabaseHealthCard(
                            uiState = uiState,
                            onNavigateToSecurity = onNavigateToSecurity,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        AccountingGuardrailsCard(
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }

    selectedIndicator?.let { info ->
        ModalBottomSheet(
            onDismissRequest = { selectedIndicator = null },
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                StatusBadge(text = "Planned: ${info.milestone}", tone = BadgeTone.Accent)
                Text(
                    text = info.title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = info.explanation,
                    style = MaterialTheme.typography.bodyMedium,
                    color = AccountantTheme.colors.textSecondary,
                )
                HorizontalDivider(color = AccountantTheme.colors.border)
                Text(
                    text = "Required Foundation Dependencies",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                info.prerequisites.forEach { item ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = AccountantTheme.colors.success,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = item,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveWorkspaceOverviewCard(
    workspace: CompanyWorkspace,
    periodCount: Int,
    onOpenDetail: () -> Unit,
    onOpenAccounting: () -> Unit,
    onSwitchWorkspace: () -> Unit,
) {
    val c = workspace.company
    val s = workspace.settings
    val taxStatus = workspace.taxProfile?.verificationStatus ?: TaxProfileVerificationStatus.NOT_CONFIGURED

    LedgerCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("active_workspace_overview_card"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                StatusBadge(text = "Active Client Workspace", tone = BadgeTone.Success)
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = c.displayName,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (c.displayName != c.name) {
                    Text(
                        text = c.name,
                        style = MaterialTheme.typography.bodySmall,
                        color = AccountantTheme.colors.textSecondary,
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${c.code} • ${c.legalEntityType.displayName}",
                    style = AccountantTextStyles.NumericCode,
                    color = AccountantTheme.colors.textSecondary,
                )
            }
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Business,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(color = AccountantTheme.colors.border)
        Spacer(modifier = Modifier.height(10.dp))

        DiagnosticRow("Base Currency & Standard", "${c.baseCurrencyCode} • ${s?.accountingStandard?.code ?: "EAS"}")
        DiagnosticRow(
            "Financial Year",
            "${c.fiscalYearStartMonth}/${c.fiscalYearStartDay} – ${c.fiscalYearEndMonth}/${c.fiscalYearEndDay}",
        )
        DiagnosticRow("Configured Periods", "$periodCount period(s)")
        DiagnosticRow("Tax Profile Status", taxStatus.displayName)
        DiagnosticRow("TRN / CR", "${c.taxRegistrationNumber ?: "—"} / ${c.commercialRegistrationNumber ?: "—"}")

        Spacer(modifier = Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = onOpenAccounting,
                modifier = Modifier
                    .weight(1f)
                    .testTag("dashboard_open_accounting_button"),
            ) {
                Text("Accounting")
            }
            OutlinedButton(
                onClick = onOpenDetail,
                modifier = Modifier
                    .weight(1f)
                    .testTag("dashboard_manage_company_button"),
            ) {
                Text("Workspace")
            }
            OutlinedButton(
                onClick = onSwitchWorkspace,
                modifier = Modifier.testTag("dashboard_switch_workspace_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.SwapHoriz,
                    contentDescription = "Switch Workspace",
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun NoActiveWorkspaceCard(
    ownerName: String,
    firmName: String?,
    activeCount: Int,
    totalCount: Int,
    onCreateCompany: () -> Unit,
    onNavigateToWorkspaces: () -> Unit,
    onOpenSwitcher: () -> Unit,
) {
    LedgerCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                StatusBadge(text = "No Active Workspace", tone = BadgeTone.Accent)
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = firmName ?: "$ownerName's Office",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (activeCount == 0) {
                        "Create your first isolated client company workspace to get started."
                    } else {
                        "Select one of your $activeCount active client workspaces to view its profile, periods, and tax configuration."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = AccountantTheme.colors.textSecondary,
                )
            }
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Business,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        HorizontalDivider(color = AccountantTheme.colors.border)
        Spacer(modifier = Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = "Registered Workspaces",
                    style = MaterialTheme.typography.labelMedium,
                    color = AccountantTheme.colors.textSecondary,
                )
                Text(
                    text = "$totalCount registered",
                    style = AccountantTextStyles.NumericMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            if (activeCount > 0) {
                Button(
                    onClick = onOpenSwitcher,
                    modifier = Modifier.testTag("dashboard_select_workspace_button"),
                ) {
                    Text("Select Workspace")
                }
            } else {
                Button(
                    onClick = onCreateCompany,
                    modifier = Modifier.testTag("dashboard_create_company_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("New Company")
                }
            }
        }
        if (totalCount > 0) {
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = onNavigateToWorkspaces,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dashboard_view_workspaces_button"),
            ) {
                Text("Manage All Workspaces")
            }
        }
    }
}

@Composable
private fun DatabaseHealthCard(
    uiState: DashboardUiState,
    onNavigateToSecurity: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val report = uiState.latestIntegrityReport
    LedgerCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Shield,
                    contentDescription = null,
                    tint = AccountantTheme.colors.success,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Database & Audit Health",
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            StatusBadge(
                text = if (report?.isHealthy == true) "Verified" else "Checking",
                tone = if (report?.isHealthy == true) BadgeTone.Success else BadgeTone.Neutral,
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        DiagnosticRow("Room Schema Version", "v${report?.schemaVersion ?: 4}")
        DiagnosticRow("SQLite PRAGMA Integrity", report?.integrityCheckResult ?: "pending")
        DiagnosticRow("Foreign Key Violations", "${report?.foreignKeyViolations ?: 0}")
        DiagnosticRow("Recorded Audit Events", "${uiState.auditEventCount}")
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedButton(
            onClick = onNavigateToSecurity,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("dashboard_open_security_button"),
        ) {
            Icon(
                imageVector = Icons.Outlined.VerifiedUser,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Inspect Security & Audit Log")
        }
    }
}

@Composable
private fun AccountingGuardrailsCard(modifier: Modifier = Modifier) {
    LedgerCard(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Outlined.Gavel,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Enforced Financial Rules",
                style = MaterialTheme.typography.titleMedium,
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        GuardrailItem("Exact BigDecimal monetary arithmetic (zero Float/Double)")
        GuardrailItem("Company-scoped isolation & archive protection across repositories")
        GuardrailItem("Non-destructive Room migrations with foreign keys enforced")
        GuardrailItem("Unverified Egyptian tax profiles marked separately from M6 rules")
    }
}

@Composable
private fun DiagnosticRow(label: String, value: String) {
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
        )
        Text(
            text = value,
            style = AccountantTextStyles.NumericCode,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun GuardrailItem(text: String) {
    Row(
        modifier = Modifier.padding(vertical = 4.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.FactCheck,
            contentDescription = null,
            tint = AccountantTheme.colors.success,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = AccountantTheme.colors.textSecondary,
        )
    }
}
