package com.example.feature.workspace

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.design.AccountantTextStyles
import com.example.core.design.AccountantTheme
import com.example.core.design.BadgeTone
import com.example.core.design.EmptyStatePanel
import com.example.core.design.LedgerCard
import com.example.core.design.StatusBadge
import com.example.core.model.AccountingPeriod
import com.example.core.model.AccountingPeriodDraft
import com.example.core.model.AccountingPeriodStatus
import com.example.core.model.CalendarDay
import com.example.core.model.IncomeTaxClassification
import com.example.core.model.TaxProfile
import com.example.core.model.TaxProfileDraft
import com.example.core.model.TaxProfileVerificationStatus
import com.example.core.model.TaxpayerClassification
import com.example.core.model.VatRegistrationStatus

@Composable
fun CompanyPeriodsSection(
    isArchived: Boolean,
    periods: List<AccountingPeriod>,
    closures: List<com.example.core.model.AccountingPeriodClosure>,
    onAddPeriod: (AccountingPeriodDraft, onSuccess: () -> Unit) -> Unit,
    onClosePeriod: (AccountingPeriod, closingDateIso: String, notes: String?, onSuccess: () -> Unit) -> Unit,
    onReopenPeriod: (AccountingPeriod, reason: String, onSuccess: () -> Unit) -> Unit,
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var closingTarget by remember { mutableStateOf<AccountingPeriod?>(null) }
    var reopeningTarget by remember { mutableStateOf<AccountingPeriod?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "Period Controls (M3): Closing a period validates zero unresolved drafts and balanced posted entries, blocking further postings or reversals until explicitly reopened with a documented reason.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }

        if (!isArchived) {
            Button(
                onClick = { showAddDialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("add_period_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Configure Accounting Period")
            }
        }

        if (periods.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Outlined.DateRange,
                title = "No Accounting Periods Configured",
                description = "Add fiscal year or monthly/quarterly periods for this company. Overlapping date ranges are automatically prevented.",
            )
        } else {
            periods.forEach { period ->
                val startStr = CalendarDay(period.startDateEpochDay).formatIso()
                val endStr = CalendarDay(period.endDateEpochDay).formatIso()
                val latestClosure = closures.firstOrNull { it.accountingPeriodId == period.id }
                LedgerCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = period.periodName,
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = "${period.fiscalYearLabel} • $startStr to $endStr",
                                style = AccountantTextStyles.NumericCode,
                                color = AccountantTheme.colors.textSecondary,
                            )
                        }
                        StatusBadge(
                            text = period.status.displayName,
                            tone = if (period.status == AccountingPeriodStatus.OPEN) {
                                BadgeTone.Success
                            } else {
                                BadgeTone.Neutral
                            },
                        )
                    }
                    if (!period.notes.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = period.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = AccountantTheme.colors.textSecondary,
                        )
                    }
                    latestClosure?.let { closure ->
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Last ${closure.action.displayName.lowercase()} (${CalendarDay(closure.closingDateEpochDay).formatIso()})${closure.reason?.let { " — $it" }.orEmpty()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = AccountantTheme.colors.textMuted,
                        )
                    }
                    if (!isArchived) {
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = {
                                if (period.status == AccountingPeriodStatus.OPEN) {
                                    closingTarget = period
                                } else {
                                    reopeningTarget = period
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("toggle_period_${period.periodName}"),
                        ) {
                            Text(
                                if (period.status == AccountingPeriodStatus.OPEN) {
                                    "Close Accounting Period"
                                } else {
                                    "Reopen Period (Owner)"
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddAccountingPeriodDialog(
            onDismiss = { showAddDialog = false },
            onSubmit = { draft ->
                onAddPeriod(draft) { showAddDialog = false }
            },
        )
    }

    closingTarget?.let { period ->
        var closingDateIso by remember(period) {
            mutableStateOf(CalendarDay(period.endDateEpochDay).formatIso())
        }
        var notes by remember(period) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { closingTarget = null },
            title = { Text("Close ${period.periodName}?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Verifies zero unresolved drafts and balanced posted journals before locking this period against new postings or reversals.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AccountantTheme.colors.textSecondary,
                    )
                    OutlinedTextField(
                        value = closingDateIso,
                        onValueChange = { closingDateIso = it },
                        label = { Text("Closing Date (YYYY-MM-DD) *") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("period_close_date_input"),
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Closing Note (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onClosePeriod(period, closingDateIso, notes) { closingTarget = null }
                    },
                    modifier = Modifier.testTag("confirm_close_period_button"),
                ) {
                    Text("Close Period")
                }
            },
            dismissButton = {
                TextButton(onClick = { closingTarget = null }) { Text("Cancel") }
            },
        )
    }

    reopeningTarget?.let { period ->
        var reason by remember(period) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { reopeningTarget = null },
            title = { Text("Reopen ${period.periodName}?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Reopening a closed period is audited and allows new entries or reversals in '${period.periodName}'. Document the owner justification below.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AccountantTheme.colors.textSecondary,
                    )
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Reason for Reopening *") },
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("period_reopen_reason_input"),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onReopenPeriod(period, reason) { reopeningTarget = null }
                    },
                    modifier = Modifier.testTag("confirm_reopen_period_button"),
                ) {
                    Text("Reopen Period")
                }
            },
            dismissButton = {
                TextButton(onClick = { reopeningTarget = null }) { Text("Cancel") }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddAccountingPeriodDialog(
    onDismiss: () -> Unit,
    onSubmit: (AccountingPeriodDraft) -> Unit,
) {
    var fiscalYearLabel by remember { mutableStateOf("FY 2026") }
    var periodName by remember { mutableStateOf("") }
    var startDate by remember { mutableStateOf("2026-01-01") }
    var endDate by remember { mutableStateOf("2026-12-31") }
    var status by remember { mutableStateOf(AccountingPeriodStatus.OPEN) }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Configure Accounting Period") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = fiscalYearLabel,
                    onValueChange = { fiscalYearLabel = it },
                    label = { Text("Fiscal Year Label *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("period_fy_input"),
                )
                OutlinedTextField(
                    value = periodName,
                    onValueChange = { periodName = it },
                    label = { Text("Period Name * (e.g., Q1 2026)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("period_name_input"),
                )
                OutlinedTextField(
                    value = startDate,
                    onValueChange = { startDate = it },
                    label = { Text("Start Date (YYYY-MM-DD) *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("period_start_input"),
                )
                OutlinedTextField(
                    value = endDate,
                    onValueChange = { endDate = it },
                    label = { Text("End Date (YYYY-MM-DD) *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("period_end_input"),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AccountingPeriodStatus.entries.forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.displayName) },
                        )
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSubmit(
                        AccountingPeriodDraft(
                            fiscalYearLabel = fiscalYearLabel,
                            periodName = periodName,
                            startDateIso = startDate,
                            endDateIso = endDate,
                            status = status,
                            notes = notes,
                        ),
                    )
                },
                modifier = Modifier.testTag("save_period_button"),
            ) {
                Text("Save Period")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CompanyTaxProfileSection(
    isArchived: Boolean,
    taxProfile: TaxProfile?,
    onSaveTaxProfile: (TaxProfileDraft) -> Unit,
) {
    var vatStatus by remember(taxProfile) {
        mutableStateOf(taxProfile?.vatRegistrationStatus ?: VatRegistrationStatus.NOT_REGISTERED)
    }
    var vatNumber by remember(taxProfile) {
        mutableStateOf(taxProfile?.vatRegistrationNumber.orEmpty())
    }
    var taxpayerClass by remember(taxProfile) {
        mutableStateOf(taxProfile?.taxpayerClassification ?: TaxpayerClassification.UNSPECIFIED)
    }
    var incomeTaxClass by remember(taxProfile) {
        mutableStateOf(taxProfile?.incomeTaxClassification ?: IncomeTaxClassification.UNSPECIFIED)
    }
    var payrollApplicable by remember(taxProfile) {
        mutableStateOf(taxProfile?.payrollTaxApplicable ?: false)
    }
    var withholdingApplicable by remember(taxProfile) {
        mutableStateOf(taxProfile?.withholdingTaxApplicable ?: false)
    }
    var eInvoiceApplicable by remember(taxProfile) {
        mutableStateOf(taxProfile?.eInvoiceApplicable ?: false)
    }
    var eReceiptApplicable by remember(taxProfile) {
        mutableStateOf(taxProfile?.eReceiptApplicable ?: false)
    }
    var trn by remember(taxProfile) {
        mutableStateOf(taxProfile?.taxRegistrationNumber.orEmpty())
    }
    var taxOfficeCode by remember(taxProfile) {
        mutableStateOf(taxProfile?.taxOfficeCode.orEmpty())
    }
    var taxFileNumber by remember(taxProfile) {
        mutableStateOf(taxProfile?.taxFileNumber.orEmpty())
    }
    var verificationStatus by remember(taxProfile) {
        mutableStateOf(taxProfile?.verificationStatus ?: TaxProfileVerificationStatus.NOT_CONFIGURED)
    }
    var notes by remember(taxProfile) {
        mutableStateOf(taxProfile?.notes.orEmpty())
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(
            color = AccountantTheme.colors.accentContainer,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "Configuration Metadata Only (M2)",
                    style = MaterialTheme.typography.titleSmall,
                    color = AccountantTheme.colors.onAccentContainer,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Completing a tax profile does not compute taxes or certify legal compliance. Verified Egyptian tax rates, schedules, and ETA compliance rules are implemented in M6.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AccountantTheme.colors.onAccentContainer,
                )
            }
        }

        LedgerCard(modifier = Modifier.fillMaxWidth()) {
            Text("Verification Status", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TaxProfileVerificationStatus.entries.forEach { st ->
                    FilterChip(
                        selected = verificationStatus == st,
                        onClick = { if (!isArchived) verificationStatus = st },
                        label = { Text(st.displayName) },
                        modifier = Modifier.testTag("tax_verification_${st.name.lowercase()}"),
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = AccountantTheme.colors.border)
            Spacer(modifier = Modifier.height(12.dp))

            Text("VAT Registration Status", style = MaterialTheme.typography.titleSmall)
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                VatRegistrationStatus.entries.forEach { vs ->
                    FilterChip(
                        selected = vatStatus == vs,
                        onClick = { if (!isArchived) vatStatus = vs },
                        label = { Text(vs.displayName) },
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = trn,
                onValueChange = { trn = it },
                enabled = !isArchived,
                label = { Text("Tax Registration Number (9 digits)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tax_profile_trn_input"),
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = vatNumber,
                onValueChange = { vatNumber = it },
                enabled = !isArchived,
                label = { Text("VAT Registration Number (optional)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = taxOfficeCode,
                onValueChange = { taxOfficeCode = it },
                enabled = !isArchived,
                label = { Text("Tax Office / Mamouria Code (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = taxFileNumber,
                onValueChange = { taxFileNumber = it },
                enabled = !isArchived,
                label = { Text("Tax File Number (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.height(12.dp))
            Text("Taxpayer Classification", style = MaterialTheme.typography.titleSmall)
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TaxpayerClassification.entries.forEach { tc ->
                    FilterChip(
                        selected = taxpayerClass == tc,
                        onClick = { if (!isArchived) taxpayerClass = tc },
                        label = { Text(tc.displayName) },
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text("Income Tax Classification", style = MaterialTheme.typography.titleSmall)
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IncomeTaxClassification.entries.forEach { ic ->
                    FilterChip(
                        selected = incomeTaxClass == ic,
                        onClick = { if (!isArchived) incomeTaxClass = ic },
                        label = { Text(ic.displayName) },
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            TaxToggleRow("Payroll Tax Applicable", payrollApplicable, !isArchived) {
                payrollApplicable = it
            }
            TaxToggleRow("Withholding Tax Applicable", withholdingApplicable, !isArchived) {
                withholdingApplicable = it
            }
            TaxToggleRow("ETA e-Invoice Applicable", eInvoiceApplicable, !isArchived) {
                eInvoiceApplicable = it
            }
            TaxToggleRow("ETA e-Receipt Applicable", eReceiptApplicable, !isArchived) {
                eReceiptApplicable = it
            }

            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                enabled = !isArchived,
                label = { Text("Tax Profile Notes") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )

            if (!isArchived) {
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = {
                        onSaveTaxProfile(
                            TaxProfileDraft(
                                vatRegistrationStatus = vatStatus,
                                vatRegistrationNumber = vatNumber,
                                taxpayerClassification = taxpayerClass,
                                incomeTaxClassification = incomeTaxClass,
                                payrollTaxApplicable = payrollApplicable,
                                withholdingTaxApplicable = withholdingApplicable,
                                eInvoiceApplicable = eInvoiceApplicable,
                                eReceiptApplicable = eReceiptApplicable,
                                taxRegistrationNumber = trn,
                                taxOfficeCode = taxOfficeCode,
                                taxFileNumber = taxFileNumber,
                                verificationStatus = verificationStatus,
                                notes = notes,
                            ),
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("save_tax_profile_button"),
                ) {
                    Text("Save Tax Profile")
                }
            }
        }
    }
}

@Composable
private fun TaxToggleRow(
    label: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}
