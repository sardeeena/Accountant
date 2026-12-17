package com.example.feature.workspace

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.design.AccountantTheme
import com.example.core.design.LedgerCard
import com.example.core.model.AccountingStandard
import com.example.core.model.CompanyDraft
import com.example.core.model.LegalEntityType

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CompanyFormScreen(
    uiState: CompanyFormUiState,
    onUpdateDraft: ((CompanyDraft) -> CompanyDraft) -> Unit,
    onSave: () -> Unit,
    onNavigateBack: () -> Unit,
    onSaved: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(uiState.savedCompanyId) {
        uiState.savedCompanyId?.let(onSaved)
    }

    if (uiState.isLoading) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val draft = uiState.draft
    var entityMenuExpanded by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("company_form_screen"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                IconButton(onClick = onNavigateBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Back",
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Column {
                    Text(
                        text = if (uiState.isEditing) "Edit Company Workspace" else "New Client Company",
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    Text(
                        text = "Configure isolated company identity, Egyptian registration & fiscal year",
                        style = MaterialTheme.typography.bodySmall,
                        color = AccountantTheme.colors.textSecondary,
                    )
                }
            }
        }

        item {
            LedgerCard(modifier = Modifier.fillMaxWidth()) {
                Text("1. Company Identity", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = draft.legalName,
                    onValueChange = { v -> onUpdateDraft { it.copy(legalName = v) } },
                    label = { Text("Legal / Business Name *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("company_legal_name_input"),
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = draft.displayName,
                    onValueChange = { v -> onUpdateDraft { it.copy(displayName = v) } },
                    label = { Text("Display Name (optional, defaults to legal name)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("company_display_name_input"),
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = draft.code,
                    onValueChange = { v ->
                        onUpdateDraft { it.copy(code = v.uppercase()) }
                    },
                    label = { Text("Internal Company Code * (e.g., NILE01)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("company_code_input"),
                )
                Spacer(modifier = Modifier.height(10.dp))

                ExposedDropdownMenuBox(
                    expanded = entityMenuExpanded,
                    onExpandedChange = { entityMenuExpanded = !entityMenuExpanded },
                ) {
                    OutlinedTextField(
                        value = draft.legalEntityType.displayName,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Legal Entity Type") },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = entityMenuExpanded)
                        },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth(),
                    )
                    ExposedDropdownMenu(
                        expanded = entityMenuExpanded,
                        onDismissRequest = { entityMenuExpanded = false },
                    ) {
                        LegalEntityType.entries.forEach { type ->
                            DropdownMenuItem(
                                text = { Text(type.displayName) },
                                onClick = {
                                    onUpdateDraft { it.copy(legalEntityType = type) }
                                    entityMenuExpanded = false
                                },
                            )
                        }
                    }
                }
            }
        }

        item {
            LedgerCard(modifier = Modifier.fillMaxWidth()) {
                Text("2. Egyptian Registration (Optional)", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Leave blank if not applicable. TRN / VAT numbers must be 9 digits when provided.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AccountantTheme.colors.textSecondary,
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = draft.taxRegistrationNumber,
                    onValueChange = { v -> onUpdateDraft { it.copy(taxRegistrationNumber = v) } },
                    label = { Text("Tax Registration Number (9 digits)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("company_trn_input"),
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = draft.commercialRegistrationNumber,
                    onValueChange = { v -> onUpdateDraft { it.copy(commercialRegistrationNumber = v) } },
                    label = { Text("Commercial Registration Number") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("company_cr_input"),
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = draft.vatRegistrationNumber,
                    onValueChange = { v -> onUpdateDraft { it.copy(vatRegistrationNumber = v) } },
                    label = { Text("VAT Registration Number (if applicable)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = draft.taxOffice,
                    onValueChange = { v -> onUpdateDraft { it.copy(taxOffice = v) } },
                    label = { Text("Tax Office") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        item {
            LedgerCard(modifier = Modifier.fillMaxWidth()) {
                Text("3. Financial Year & Accounting Settings", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(12.dp))

                Text("Base Accounting Currency", style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf("EGP", "USD", "EUR", "SAR", "AED").forEach { code ->
                        FilterChip(
                            selected = draft.baseCurrencyCode == code,
                            onClick = { onUpdateDraft { it.copy(baseCurrencyCode = code) } },
                            label = { Text(code) },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = draft.baseCurrencyCode,
                    onValueChange = { v -> onUpdateDraft { it.copy(baseCurrencyCode = v.uppercase().take(3)) } },
                    label = { Text("Currency ISO Code (3 letters)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(modifier = Modifier.height(12.dp))
                Text("Accounting Standard", style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AccountingStandard.entries.forEach { std ->
                        FilterChip(
                            selected = draft.accountingStandard == std,
                            onClick = { onUpdateDraft { it.copy(accountingStandard = std) } },
                            label = { Text(std.code) },
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text("Financial Year Calendar", style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = draft.fiscalYearStartMonth == 1 && draft.fiscalYearEndMonth == 12,
                        onClick = {
                            onUpdateDraft {
                                it.copy(
                                    fiscalYearStartMonth = 1,
                                    fiscalYearStartDay = 1,
                                    fiscalYearEndMonth = 12,
                                    fiscalYearEndDay = 31,
                                )
                            }
                        },
                        label = { Text("Jan 1 – Dec 31") },
                    )
                    FilterChip(
                        selected = draft.fiscalYearStartMonth == 7 && draft.fiscalYearEndMonth == 6,
                        onClick = {
                            onUpdateDraft {
                                it.copy(
                                    fiscalYearStartMonth = 7,
                                    fiscalYearStartDay = 1,
                                    fiscalYearEndMonth = 6,
                                    fiscalYearEndDay = 30,
                                )
                            }
                        },
                        label = { Text("Jul 1 – Jun 30") },
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                FormSwitchRow(
                    title = "VAT Registered",
                    checked = draft.vatRegistered,
                    onCheckedChange = { checked -> onUpdateDraft { it.copy(vatRegistered = checked) } },
                )
                FormSwitchRow(
                    title = "ETA e-Invoice Applicable",
                    checked = draft.eInvoiceEnabled,
                    onCheckedChange = { checked -> onUpdateDraft { it.copy(eInvoiceEnabled = checked) } },
                )
                FormSwitchRow(
                    title = "ETA e-Receipt Applicable",
                    checked = draft.eReceiptEnabled,
                    onCheckedChange = { checked -> onUpdateDraft { it.copy(eReceiptEnabled = checked) } },
                )
            }
        }

        item {
            LedgerCard(modifier = Modifier.fillMaxWidth()) {
                Text("4. Business & Contact Details (Optional)", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = draft.businessActivity,
                    onValueChange = { v -> onUpdateDraft { it.copy(businessActivity = v) } },
                    label = { Text("Business Activity") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = draft.businessAddress,
                    onValueChange = { v -> onUpdateDraft { it.copy(businessAddress = v) } },
                    label = { Text("Business Address") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = draft.contactEmail,
                    onValueChange = { v -> onUpdateDraft { it.copy(contactEmail = v) } },
                    label = { Text("Contact Email") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = draft.contactPhone,
                    onValueChange = { v -> onUpdateDraft { it.copy(contactPhone = v) } },
                    label = { Text("Contact Phone") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = draft.notes,
                    onValueChange = { v -> onUpdateDraft { it.copy(notes = v) } },
                    label = { Text("Internal Accountant Notes") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        if (!uiState.errorMessage.isNullOrBlank()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("company_form_error"),
                ) {
                    Text(
                        text = uiState.errorMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }
        }

        item {
            Button(
                onClick = onSave,
                enabled = !uiState.isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("company_form_save_button"),
            ) {
                if (uiState.isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                    )
                } else {
                    Text(if (uiState.isEditing) "Save Company Changes" else "Create Company Workspace")
                }
            }
        }
    }
}

@Composable
private fun FormSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = title, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
