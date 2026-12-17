package com.example.feature.accounting

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.unit.dp
import com.example.core.design.AccountantTheme
import com.example.core.model.AccountDraft
import com.example.core.model.AccountSubtype
import com.example.core.model.AccountType
import com.example.core.model.ChartOfAccount
import com.example.core.model.NormalBalance

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChartAccountEditorDialog(
    editingAccount: ChartOfAccount?,
    allAccounts: List<ChartOfAccount>,
    onDismiss: () -> Unit,
    onSubmit: (AccountDraft) -> Unit,
) {
    var code by remember(editingAccount) { mutableStateOf(editingAccount?.accountCode.orEmpty()) }
    var name by remember(editingAccount) { mutableStateOf(editingAccount?.accountName.orEmpty()) }
    var description by remember(editingAccount) { mutableStateOf(editingAccount?.description.orEmpty()) }
    var accountType by remember(editingAccount) { mutableStateOf(editingAccount?.accountType ?: AccountType.ASSET) }
    var accountSubtype by remember(editingAccount) {
        mutableStateOf(editingAccount?.accountSubtype ?: AccountSubtype.CASH)
    }
    var normalBalance by remember(editingAccount) {
        mutableStateOf(editingAccount?.normalBalance ?: AccountType.ASSET.defaultNormalBalance)
    }
    var parentId by remember(editingAccount) { mutableStateOf(editingAccount?.parentAccountId) }
    var isPostable by remember(editingAccount) { mutableStateOf(editingAccount?.isPostable ?: true) }
    var showParentPicker by remember { mutableStateOf(false) }

    val availableParents = remember(allAccounts, editingAccount, accountType) {
        val disallowedIds = mutableSetOf<String>()
        if (editingAccount != null) {
            disallowedIds += editingAccount.id
            var added = true
            while (added) {
                added = false
                allAccounts.forEach { acc ->
                    if (acc.parentAccountId != null &&
                        acc.parentAccountId in disallowedIds &&
                        disallowedIds.add(acc.id)
                    ) {
                        added = true
                    }
                }
            }
        }
        allAccounts.filter { acc ->
            acc.id !in disallowedIds && acc.accountType == accountType
        }.sortedBy { it.accountCode }
    }
    val selectedParent = availableParents.firstOrNull { it.id == parentId }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (editingAccount == null) "New Account" else "Edit Account ${editingAccount.accountCode}")
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it },
                    label = { Text("Account Code * (e.g., 1125)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("coa_code_input"),
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Account Name *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("coa_name_input"),
                )
                Text("Account Type", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    AccountType.entries.forEach { type ->
                        FilterChip(
                            selected = accountType == type,
                            onClick = {
                                accountType = type
                                normalBalance = type.defaultNormalBalance
                                val matchingSubtypes = AccountSubtype.forAccountType(type)
                                if (accountSubtype !in matchingSubtypes) {
                                    accountSubtype = matchingSubtypes.firstOrNull { it != AccountSubtype.GROUP_HEADER }
                                        ?: AccountSubtype.OTHER
                                }
                                if (selectedParent != null && selectedParent.accountType != type) {
                                    parentId = null
                                }
                            },
                            label = { Text(type.displayName) },
                            modifier = Modifier.testTag("coa_type_${type.name.lowercase()}"),
                        )
                    }
                }

                Text("Account Subtype", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    AccountSubtype.forAccountType(accountType).forEach { st ->
                        FilterChip(
                            selected = accountSubtype == st,
                            onClick = {
                                accountSubtype = st
                                if (st == AccountSubtype.ACCUMULATED_DEPRECIATION) {
                                    normalBalance = NormalBalance.CREDIT
                                } else if (st == AccountSubtype.GROUP_HEADER) {
                                    isPostable = false
                                }
                            },
                            label = { Text(st.displayName) },
                        )
                    }
                }

                Text("Normal Balance", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NormalBalance.entries.forEach { nb ->
                        FilterChip(
                            selected = normalBalance == nb,
                            onClick = { normalBalance = nb },
                            label = { Text("${nb.displayName} (${nb.shortLabel})") },
                            modifier = Modifier.testTag("coa_normal_${nb.name.lowercase()}"),
                        )
                    }
                }

                OutlinedButton(
                    onClick = { showParentPicker = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("coa_parent_picker_button"),
                ) {
                    Text(
                        text = if (selectedParent != null) {
                            "Parent: ${selectedParent.accountCode} ${selectedParent.accountName}"
                        } else {
                            "Parent: None (Root Account)"
                        },
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Allow Journal Posting", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = if (isPostable) {
                                "Postable account (can receive journal lines)"
                            } else {
                                "Group / summary header (non-postable)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = AccountantTheme.colors.textSecondary,
                        )
                    }
                    Switch(
                        checked = isPostable,
                        onCheckedChange = { isPostable = it },
                        modifier = Modifier.testTag("coa_postable_switch"),
                    )
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (optional)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSubmit(
                        AccountDraft(
                            accountCode = code,
                            accountName = name,
                            description = description,
                            parentAccountId = parentId,
                            accountType = accountType,
                            accountSubtype = accountSubtype,
                            normalBalance = normalBalance,
                            isPostable = isPostable,
                        ),
                    )
                },
                modifier = Modifier.testTag("coa_save_account_button"),
            ) {
                Text(if (editingAccount == null) "Create Account" else "Save Changes")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )

    if (showParentPicker) {
        AlertDialog(
            onDismissRequest = { showParentPicker = false },
            title = { Text("Select Parent Account (${accountType.displayName})") },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    TextButton(
                        onClick = {
                            parentId = null
                            showParentPicker = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("None (Root Account)")
                    }
                    availableParents.forEach { candidate ->
                        TextButton(
                            onClick = {
                                parentId = candidate.id
                                showParentPicker = false
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("${candidate.accountCode} — ${candidate.accountName}")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showParentPicker = false }) { Text("Close") }
            },
        )
    }
}
