package com.example.feature.accounting

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Publish
import androidx.compose.material.icons.outlined.Save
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.design.AccountantTextStyles
import com.example.core.design.AccountantTheme
import com.example.core.design.BadgeTone
import com.example.core.design.EmptyStatePanel
import com.example.core.design.LedgerCard
import com.example.core.design.StatusBadge
import com.example.core.model.ChartOfAccount
import com.example.core.model.JournalSourceType

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JournalEditorScreen(
    uiState: JournalEditorUiState,
    onNavigateBack: () -> Unit,
    onPeriodSelected: (String) -> Unit,
    onDateChanged: (String) -> Unit,
    onDescriptionChanged: (String) -> Unit,
    onReferenceChanged: (String) -> Unit,
    onSourceTypeChanged: (JournalSourceType) -> Unit,
    onAddLine: () -> Unit,
    onRemoveLine: (Long) -> Unit,
    onUpdateLineAccount: (Long, ChartOfAccount) -> Unit,
    onUpdateLineDescription: (Long, String) -> Unit,
    onUpdateLineDebit: (Long, String) -> Unit,
    onUpdateLineCredit: (Long, String) -> Unit,
    onValidate: () -> Unit,
    onSaveDraft: (onSaved: (String) -> Unit) -> Unit,
    onPostJournal: (onPosted: (String) -> Unit) -> Unit,
    onDeleteDraft: (onDeleted: () -> Unit) -> Unit,
    onClearFeedback: () -> Unit,
    onPostedSuccess: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val company = uiState.workspace?.company
    val baseCurrency = company?.baseCurrencyCode ?: "EGP"
    val precision = uiState.workspace?.settings?.decimalPrecision ?: 2

    var pickingLineKey by remember { mutableStateOf<Long?>(null) }
    var accountSearchQuery by remember { mutableStateOf("") }
    var showPostConfirm by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("journal_editor_screen"),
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
                        Text(
                            text = if (uiState.editingJournalId == null) "New Journal Entry" else "Edit Draft Journal",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            text = company?.let { "${it.displayName} • Base ${it.baseCurrencyCode}" } ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = AccountantTheme.colors.textSecondary,
                        )
                    }
                    if (uiState.editingJournalId != null && uiState.lockedNonDraftReason == null) {
                        IconButton(
                            onClick = { showDeleteConfirm = true },
                            modifier = Modifier.testTag("journal_delete_draft_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Delete Draft",
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
                HorizontalDivider(color = AccountantTheme.colors.border)
            }
        }

        if (uiState.isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Loading journal workspace...", style = MaterialTheme.typography.bodyMedium)
            }
            return
        }

        if (uiState.lockedNonDraftReason != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                contentAlignment = Alignment.Center,
            ) {
                EmptyStatePanel(
                    icon = Icons.Outlined.Lock,
                    badge = "Immutable Record",
                    title = "Posted Entry Cannot Be Edited",
                    description = uiState.lockedNonDraftReason,
                    action = {
                        Button(onClick = onNavigateBack) { Text("Back") }
                    },
                )
            }
            return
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
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .testTag("journal_editor_feedback"),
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

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("journal_editor_list"),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                LedgerCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Header & Accounting Period", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))

                    if (uiState.openPeriods.isEmpty()) {
                        Text(
                            text = "No OPEN accounting periods configured for this company. Open or create a period before saving or posting.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    } else {
                        Text("Open Accounting Period *", style = MaterialTheme.typography.labelLarge)
                        Spacer(modifier = Modifier.height(4.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            uiState.openPeriods.forEach { period ->
                                FilterChip(
                                    selected = uiState.selectedPeriodId == period.id,
                                    onClick = { onPeriodSelected(period.id) },
                                    label = { Text(period.periodName) },
                                    modifier = Modifier.testTag("journal_period_${period.periodName}"),
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = uiState.entryDateIso,
                        onValueChange = onDateChanged,
                        label = { Text("Entry Date (YYYY-MM-DD) *") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("journal_date_input"),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = uiState.description,
                        onValueChange = onDescriptionChanged,
                        label = { Text("Description *") },
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("journal_description_input"),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = uiState.reference,
                        onValueChange = onReferenceChanged,
                        label = { Text("Reference / Document No. (optional)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("journal_reference_input"),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(JournalSourceType.MANUAL, JournalSourceType.ADJUSTMENT).forEach { st ->
                            FilterChip(
                                selected = uiState.sourceType == st,
                                onClick = { onSourceTypeChanged(st) },
                                label = { Text(st.displayName) },
                            )
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Journal Lines (${uiState.lines.size})",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    OutlinedButton(
                        onClick = onAddLine,
                        modifier = Modifier.testTag("journal_add_line_button"),
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Line")
                    }
                }
            }

            itemsIndexed(uiState.lines, key = { _, line -> line.key }) { index, line ->
                LedgerCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Line ${index + 1}",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        if (uiState.lines.size > 2) {
                            IconButton(
                                onClick = { onRemoveLine(line.key) },
                                modifier = Modifier.testTag("line_remove_button_$index"),
                            ) {
                                Icon(
                                    Icons.Outlined.DeleteOutline,
                                    contentDescription = "Remove line",
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = {
                            accountSearchQuery = ""
                            pickingLineKey = line.key
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("line_account_button_$index"),
                    ) {
                        Text(
                            text = line.accountLabel.ifBlank { "Select Postable Account *" },
                            maxLines = 1,
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = line.debitText,
                            onValueChange = { onUpdateLineDebit(line.key, it) },
                            label = { Text("Debit (${line.currencyCode})") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("line_debit_input_$index"),
                        )
                        OutlinedTextField(
                            value = line.creditText,
                            onValueChange = { onUpdateLineCredit(line.key, it) },
                            label = { Text("Credit (${line.currencyCode})") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("line_credit_input_$index"),
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = line.description,
                        onValueChange = { onUpdateLineDescription(line.key, it) },
                        label = { Text("Line Memo (optional)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("line_desc_input_$index"),
                    )
                }
            }
        }

        // Balance Summary & Actions Footer
        Surface(color = MaterialTheme.colorScheme.surface) {
            Column {
                HorizontalDivider(color = AccountantTheme.colors.border)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = "DR ${AccountingFormatters.formatMoney(uiState.totalBaseDebit, baseCurrency, precision)}  •  CR ${AccountingFormatters.formatMoney(uiState.totalBaseCredit, baseCurrency, precision)}",
                                style = AccountantTextStyles.NumericCode,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            if (!uiState.isBalanced) {
                                Text(
                                    text = "Difference: ${AccountingFormatters.formatMoney(uiState.difference, baseCurrency, precision)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                        StatusBadge(
                            text = if (uiState.isBalanced) "Balanced" else "Unbalanced",
                            tone = if (uiState.isBalanced) BadgeTone.Success else BadgeTone.Error,
                            modifier = Modifier.testTag("journal_balance_status"),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = onValidate,
                            enabled = !uiState.isSavingOrPosting,
                            modifier = Modifier.testTag("journal_validate_button"),
                        ) {
                            Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Check")
                        }
                        OutlinedButton(
                            onClick = { onSaveDraft {} },
                            enabled = !uiState.isSavingOrPosting,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("journal_save_draft_button"),
                        ) {
                            Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Save Draft")
                        }
                        Button(
                            onClick = { showPostConfirm = true },
                            enabled = !uiState.isSavingOrPosting,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("journal_post_button"),
                        ) {
                            Icon(Icons.Outlined.Publish, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Post")
                        }
                    }
                }
            }
        }
    }

    pickingLineKey?.let { key ->
        val filteredAccounts = remember(uiState.postableAccounts, accountSearchQuery) {
            val q = accountSearchQuery.trim().lowercase()
            if (q.isEmpty()) {
                uiState.postableAccounts
            } else {
                uiState.postableAccounts.filter {
                    it.accountCode.lowercase().contains(q) || it.accountName.lowercase().contains(q)
                }
            }
        }
        AlertDialog(
            onDismissRequest = { pickingLineKey = null },
            title = { Text("Select Account") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = accountSearchQuery,
                        onValueChange = { accountSearchQuery = it },
                        placeholder = { Text("Filter code or name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (filteredAccounts.isEmpty()) {
                        Text(
                            text = "No postable active accounts found. Initialize the Chart of Accounts first.",
                            style = MaterialTheme.typography.bodySmall,
                            color = AccountantTheme.colors.textSecondary,
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .heightIn(max = 320.dp)
                                .verticalScroll(rememberScrollState()),
                        ) {
                            filteredAccounts.forEach { acc ->
                                TextButton(
                                    onClick = {
                                        onUpdateLineAccount(key, acc)
                                        pickingLineKey = null
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("picker_account_${acc.accountCode}"),
                                ) {
                                    Text(
                                        text = "${acc.accountCode} — ${acc.accountName} (${acc.accountType.displayName})",
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { pickingLineKey = null }) { Text("Close") }
            },
        )
    }

    if (showPostConfirm) {
        AlertDialog(
            onDismissRequest = { showPostConfirm = false },
            title = { Text("Post Journal Entry?") },
            text = {
                Text(
                    "Posting assigns a permanent sequential journal number and updates the General Ledger and Trial Balance. Posted entries are immutable and can only be corrected by reversal.",
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPostConfirm = false
                        onPostJournal(onPostedSuccess)
                    },
                    modifier = Modifier.testTag("journal_confirm_post_button"),
                ) {
                    Text("Confirm Post")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPostConfirm = false }) { Text("Cancel") }
            },
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Draft Journal?") },
            text = { Text("This permanently deletes the unposted draft journal and its lines.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteDraft(onNavigateBack)
                    },
                    modifier = Modifier.testTag("journal_confirm_delete_button"),
                ) {
                    Text("Delete Draft")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            },
        )
    }
}
