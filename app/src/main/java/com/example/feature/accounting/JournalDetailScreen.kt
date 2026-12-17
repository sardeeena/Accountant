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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Lock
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
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.design.AccountantTextStyles
import com.example.core.design.AccountantTheme
import com.example.core.design.BadgeTone
import com.example.core.design.LedgerCard
import com.example.core.design.StatusBadge
import com.example.core.model.AccountingAuditRecord
import com.example.core.model.AccountingPeriod
import com.example.core.model.AccountingPeriodStatus
import com.example.core.model.CalendarDay
import com.example.core.model.ChartOfAccount
import com.example.core.model.CompanyWorkspace
import com.example.core.model.JournalEntryWithLines
import com.example.core.model.JournalReversalLink
import com.example.core.model.JournalStatus
import com.example.data.AccountingOpResult
import com.example.data.AccountingPostingEngine
import com.example.data.ChartOfAccountsRepository
import com.example.data.CompanyRepository
import com.example.data.JournalRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class JournalDetailUiState(
    val workspace: CompanyWorkspace? = null,
    val entryWithLines: JournalEntryWithLines? = null,
    val periods: List<AccountingPeriod> = emptyList(),
    val accountsById: Map<String, ChartOfAccount> = emptyMap(),
    val reversalLink: JournalReversalLink? = null,
    val auditRecords: List<AccountingAuditRecord> = emptyList(),
    val isBusy: Boolean = false,
    val feedbackMessage: String? = null,
    val feedbackIsError: Boolean = false,
)

class JournalDetailViewModel(
    private val companyId: String,
    private val journalId: String,
    companyRepository: CompanyRepository,
    chartRepository: ChartOfAccountsRepository,
    journalRepository: JournalRepository,
    private val postingEngine: AccountingPostingEngine,
) : ViewModel() {

    private val busyState = MutableStateFlow(false)
    private val feedbackState = MutableStateFlow<Pair<String?, Boolean>>(null to false)

    val uiState: StateFlow<JournalDetailUiState> = combine(
        companyRepository.observeWorkspace(companyId),
        journalRepository.observeEntry(companyId, journalId),
        companyRepository.observePeriods(companyId),
        chartRepository.observeAccounts(companyId),
        journalRepository.observeReversalLink(companyId, journalId),
        journalRepository.observeAccountingAudit(companyId, limit = 100),
        busyState,
        feedbackState,
    ) { values ->
        val workspace = values[0] as CompanyWorkspace?
        val entry = values[1] as JournalEntryWithLines?
        @Suppress("UNCHECKED_CAST")
        val periods = values[2] as List<AccountingPeriod>
        @Suppress("UNCHECKED_CAST")
        val accounts = (values[3] as List<ChartOfAccount>).associateBy { it.id }
        val link = values[4] as JournalReversalLink?
        @Suppress("UNCHECKED_CAST")
        val allAudits = values[5] as List<AccountingAuditRecord>
        val isBusy = values[6] as Boolean
        @Suppress("UNCHECKED_CAST")
        val feedback = values[7] as Pair<String?, Boolean>

        JournalDetailUiState(
            workspace = workspace,
            entryWithLines = entry,
            periods = periods,
            accountsById = accounts,
            reversalLink = link,
            auditRecords = allAudits.filter { it.entityId == journalId },
            isBusy = isBusy,
            feedbackMessage = feedback.first,
            feedbackIsError = feedback.second,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = JournalDetailUiState(),
    )

    fun reverseEntry(
        targetPeriodId: String,
        reversalDateIso: String,
        reason: String,
        onReversed: (String) -> Unit,
    ) {
        viewModelScope.launch {
            busyState.value = true
            try {
                when (
                    val res = postingEngine.reversePostedJournal(
                        companyId = companyId,
                        originalJournalId = journalId,
                        reversalDateIso = reversalDateIso,
                        targetPeriodId = targetPeriodId,
                        reason = reason,
                    )
                ) {
                    is AccountingOpResult.Success -> {
                        feedbackState.value =
                            "Reversed via ${res.data.entry.entryNumber ?: res.data.entry.id}." to false
                        onReversed(res.data.entry.id)
                    }
                    is AccountingOpResult.Error -> {
                        feedbackState.value = res.message to true
                    }
                }
            } finally {
                busyState.value = false
            }
        }
    }

    fun clearFeedback() {
        feedbackState.value = null to false
    }

    class Factory(
        private val companyId: String,
        private val journalId: String,
        private val companyRepository: CompanyRepository,
        private val chartRepository: ChartOfAccountsRepository,
        private val journalRepository: JournalRepository,
        private val postingEngine: AccountingPostingEngine,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            JournalDetailViewModel(
                companyId,
                journalId,
                companyRepository,
                chartRepository,
                journalRepository,
                postingEngine,
            ) as T
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JournalDetailScreen(
    uiState: JournalDetailUiState,
    onNavigateBack: () -> Unit,
    onOpenEditor: (String) -> Unit,
    onOpenLinkedJournal: (String) -> Unit,
    onOpenGeneralLedger: (String) -> Unit,
    onReverseEntry: (targetPeriodId: String, reversalDateIso: String, reason: String, onReversed: (String) -> Unit) -> Unit,
    onClearFeedback: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val item = uiState.entryWithLines
    val company = uiState.workspace?.company
    val currency = company?.baseCurrencyCode ?: "EGP"
    val precision = uiState.workspace?.settings?.decimalPrecision ?: 2
    val isArchived = company?.isArchived == true

    var showReversalDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("journal_detail_screen"),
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
                            text = item?.entry?.entryNumber ?: "Journal Entry",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            text = company?.displayName.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = AccountantTheme.colors.textSecondary,
                        )
                    }
                    item?.entry?.status?.let { st ->
                        StatusBadge(
                            text = st.displayName,
                            tone = when (st) {
                                JournalStatus.DRAFT -> BadgeTone.Accent
                                JournalStatus.POSTED -> BadgeTone.Success
                                JournalStatus.REVERSED -> BadgeTone.Neutral
                            },
                            modifier = Modifier.testTag("journal_detail_status_badge"),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                    }
                }
                HorizontalDivider(color = AccountantTheme.colors.border)
            }
        }

        if (item == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Loading journal entry...", style = MaterialTheme.typography.bodyMedium)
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
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onClearFeedback) {
                        Icon(Icons.Outlined.Close, contentDescription = "Dismiss", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        val entry = item.entry
        val periodName = uiState.periods.firstOrNull { it.id == entry.accountingPeriodId }?.periodName ?: "Period"
        val dateFmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US) }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (entry.status != JournalStatus.DRAFT) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("journal_immutable_banner"),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Immutable Official Record: Posted entries cannot be edited or deleted. Corrections require an explicit reversal entry.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }
            }

            item {
                LedgerCard(modifier = Modifier.fillMaxWidth()) {
                    Text(entry.description, style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    DetailMetaRow("Entry Number", entry.entryNumber ?: "Draft (Unassigned)")
                    DetailMetaRow("Entry Date", CalendarDay(entry.entryDateEpochDay).formatIso())
                    DetailMetaRow("Accounting Period", periodName)
                    DetailMetaRow("Source Type", entry.sourceType.displayName)
                    DetailMetaRow("Reference", entry.reference ?: "None")
                    entry.postedAtEpochMillis?.let { postedAt ->
                        DetailMetaRow("Posted At", dateFmt.format(Date(postedAt)))
                    }
                }
            }

            uiState.reversalLink?.let { link ->
                item {
                    val isOriginal = link.originalJournalId == entry.id
                    val linkedId = if (isOriginal) link.reversalJournalId else link.originalJournalId
                    LedgerCard(
                        containerColor = AccountantTheme.colors.accentContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = if (isOriginal) "Reversed Entry" else "Reversal Entry",
                            style = MaterialTheme.typography.titleSmall,
                            color = AccountantTheme.colors.onAccentContainer,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Reason: ${link.reason}",
                            style = MaterialTheme.typography.bodySmall,
                            color = AccountantTheme.colors.onAccentContainer,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { onOpenLinkedJournal(linkedId) },
                            modifier = Modifier.testTag("journal_open_reversal_link_button"),
                        ) {
                            Text(if (isOriginal) "Open Reversal Entry" else "Open Original Entry")
                        }
                    }
                }
            }

            item {
                LedgerCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Journal Lines", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(10.dp))
                    item.lines.forEachIndexed { idx, line ->
                        if (idx > 0) {
                            HorizontalDivider(
                                color = AccountantTheme.colors.border,
                                modifier = Modifier.padding(vertical = 8.dp),
                            )
                        }
                        val account = uiState.accountsById[line.accountId]
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                TextButton(
                                    onClick = { onOpenGeneralLedger(line.accountId) },
                                    contentPadding = PaddingValues(0.dp),
                                ) {
                                    Text(
                                        text = account?.let { "${it.accountCode} — ${it.accountName}" } ?: line.accountId,
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                }
                                if (!line.description.isNullOrBlank()) {
                                    Text(
                                        text = line.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = AccountantTheme.colors.textSecondary,
                                    )
                                }
                                if (line.currencyCode != currency) {
                                    Text(
                                        text = "Original: ${line.currencyCode} @ ${line.exchangeRate.toPlainString()}",
                                        style = AccountantTextStyles.NumericCode,
                                        color = AccountantTheme.colors.textMuted,
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                if (line.baseCurrencyDebit > BigDecimal.ZERO) {
                                    Text(
                                        text = "DR ${AccountingFormatters.formatMoney(line.baseCurrencyDebit, currency, precision)}",
                                        style = AccountantTextStyles.NumericMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                                if (line.baseCurrencyCredit > BigDecimal.ZERO) {
                                    Text(
                                        text = "CR ${AccountingFormatters.formatMoney(line.baseCurrencyCredit, currency, precision)}",
                                        style = AccountantTextStyles.NumericMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                    HorizontalDivider(
                        color = AccountantTheme.colors.border,
                        modifier = Modifier.padding(vertical = 10.dp),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Totals", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "DR ${AccountingFormatters.formatMoney(item.totalBaseDebit, currency, precision)}  |  CR ${AccountingFormatters.formatMoney(item.totalBaseCredit, currency, precision)}",
                            style = AccountantTextStyles.NumericCode,
                        )
                    }
                }
            }

            if (!isArchived) {
                item {
                    when (entry.status) {
                        JournalStatus.DRAFT -> {
                            Button(
                                onClick = { onOpenEditor(entry.id) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("journal_detail_edit_button"),
                            ) {
                                Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Edit or Post Draft")
                            }
                        }
                        JournalStatus.POSTED -> {
                            OutlinedButton(
                                onClick = { showReversalDialog = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("journal_reverse_button"),
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Create Reversal Entry")
                            }
                        }
                        JournalStatus.REVERSED -> Unit
                    }
                }
            }

            if (uiState.auditRecords.isNotEmpty()) {
                item {
                    LedgerCard(modifier = Modifier.fillMaxWidth()) {
                        Text("Entry Audit History", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        uiState.auditRecords.forEach { rec ->
                            Row(
                                modifier = Modifier.padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    Icons.Outlined.History,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Column {
                                    Text(rec.details, style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        dateFmt.format(Date(rec.timestampEpochMillis)),
                                        style = AccountantTextStyles.NumericCode,
                                        color = AccountantTheme.colors.textMuted,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showReversalDialog && item != null) {
        val openPeriods = uiState.periods.filter { it.status == AccountingPeriodStatus.OPEN }
        val defaultPeriod = openPeriods.firstOrNull { it.id == item.entry.accountingPeriodId } ?: openPeriods.firstOrNull()
        var targetPeriodId by remember { mutableStateOf(defaultPeriod?.id.orEmpty()) }
        var reversalDateIso by remember {
            mutableStateOf(
                defaultPeriod?.let {
                    val clamped = item.entry.entryDateEpochDay.coerceIn(it.startDateEpochDay, it.endDateEpochDay)
                    CalendarDay(clamped).formatIso()
                } ?: CalendarDay(item.entry.entryDateEpochDay).formatIso(),
            )
        }
        var reason by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showReversalDialog = false },
            title = { Text("Reverse ${item.entry.entryNumber ?: "Journal"}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Generates a new balanced reversal entry swapping all debits and credits and marks this entry REVERSED.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AccountantTheme.colors.textSecondary,
                    )
                    if (openPeriods.isEmpty()) {
                        Text(
                            text = "No open accounting periods available for posting a reversal.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    } else {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            openPeriods.forEach { p ->
                                FilterChip(
                                    selected = targetPeriodId == p.id,
                                    onClick = {
                                        targetPeriodId = p.id
                                        reversalDateIso = CalendarDay(p.startDateEpochDay).formatIso()
                                    },
                                    label = { Text(p.periodName) },
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = reversalDateIso,
                        onValueChange = { reversalDateIso = it },
                        label = { Text("Reversal Date (YYYY-MM-DD) *") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reversal_date_input"),
                    )
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Reversal Reason *") },
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reversal_reason_input"),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onReverseEntry(targetPeriodId, reversalDateIso, reason) { newId ->
                            showReversalDialog = false
                            onOpenLinkedJournal(newId)
                        }
                    },
                    enabled = openPeriods.isNotEmpty() && !uiState.isBusy,
                    modifier = Modifier.testTag("confirm_reversal_button"),
                ) {
                    Text("Post Reversal")
                }
            },
            dismissButton = {
                TextButton(onClick = { showReversalDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun DetailMetaRow(label: String, value: String) {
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
            style = AccountantTextStyles.NumericCode,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
