package com.example.feature.accounting

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.model.AccountingPeriod
import com.example.core.model.AccountingPeriodStatus
import com.example.core.model.AccountingValidator
import com.example.core.model.CalendarDay
import com.example.core.model.ChartOfAccount
import com.example.core.model.CompanyWorkspace
import com.example.core.model.JournalDraft
import com.example.core.model.JournalLineDraft
import com.example.core.model.JournalSourceType
import com.example.core.model.JournalStatus
import com.example.data.AccountingOpResult
import com.example.data.AccountingPostingEngine
import com.example.data.ChartOfAccountsRepository
import com.example.data.CompanyRepository
import com.example.data.JournalRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Calendar

data class JournalEditorLineUi(
    val key: Long,
    val accountId: String = "",
    val accountLabel: String = "",
    val description: String = "",
    val debitText: String = "",
    val creditText: String = "",
    val currencyCode: String = "EGP",
    val exchangeRateText: String = "1.000000",
)

data class JournalEditorUiState(
    val isLoading: Boolean = true,
    val isSavingOrPosting: Boolean = false,
    val workspace: CompanyWorkspace? = null,
    val openPeriods: List<AccountingPeriod> = emptyList(),
    val postableAccounts: List<ChartOfAccount> = emptyList(),
    val editingJournalId: String? = null,
    val lockedNonDraftReason: String? = null,
    val selectedPeriodId: String = "",
    val entryDateIso: String = "",
    val description: String = "",
    val reference: String = "",
    val sourceType: JournalSourceType = JournalSourceType.MANUAL,
    val lines: List<JournalEditorLineUi> = emptyList(),
    val totalBaseDebit: BigDecimal = BigDecimal.ZERO,
    val totalBaseCredit: BigDecimal = BigDecimal.ZERO,
    val isBalanced: Boolean = false,
    val feedbackMessage: String? = null,
    val feedbackIsError: Boolean = false,
) {
    val difference: BigDecimal
        get() = totalBaseDebit.subtract(totalBaseCredit).abs()
}

class JournalEditorViewModel(
    private val companyId: String,
    private val journalId: String?,
    private val companyRepository: CompanyRepository,
    private val chartRepository: ChartOfAccountsRepository,
    private val journalRepository: JournalRepository,
    private val postingEngine: AccountingPostingEngine,
) : ViewModel() {

    private var nextLineKey = 1L
    private val _uiState = MutableStateFlow(JournalEditorUiState())
    val uiState: StateFlow<JournalEditorUiState> = _uiState.asStateFlow()

    init {
        loadInitialData()
    }

    private fun loadInitialData() {
        viewModelScope.launch {
            val workspace = companyRepository.observeWorkspace(companyId).first()
            val allPeriods = companyRepository.observePeriods(companyId).first()
            val openPeriods = allPeriods.filter { it.status == AccountingPeriodStatus.OPEN }
            val allAccounts = chartRepository.listAccounts(companyId)
            val postableAccounts = allAccounts.filter { it.isActive && it.isPostable }.sortedBy { it.accountCode }
            val accountMap = allAccounts.associateBy { it.id }

            val baseCurrency = workspace?.company?.baseCurrencyCode ?: "EGP"
            val precision = workspace?.settings?.decimalPrecision ?: 2
            val existing = journalId?.let { journalRepository.getEntry(companyId, it) }

            if (existing != null && existing.entry.status != JournalStatus.DRAFT) {
                _uiState.value = JournalEditorUiState(
                    isLoading = false,
                    workspace = workspace,
                    openPeriods = openPeriods,
                    postableAccounts = postableAccounts,
                    editingJournalId = existing.entry.id,
                    lockedNonDraftReason = "Journal ${existing.entry.entryNumber ?: existing.entry.id} is ${existing.entry.status.displayName} and immutable. Use Reversal instead of editing.",
                )
                return@launch
            }

            val defaultPeriod = openPeriods.firstOrNull()
            val cal = Calendar.getInstance()
            val today = CalendarDay.of(
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH) + 1,
                cal.get(Calendar.DAY_OF_MONTH),
            )
            val defaultDateIso = if (defaultPeriod != null) {
                val clampedEpoch = today.epochDay.coerceIn(
                    defaultPeriod.startDateEpochDay,
                    defaultPeriod.endDateEpochDay,
                )
                CalendarDay(clampedEpoch).formatIso()
            } else {
                today.formatIso()
            }

            val initialLines = if (existing != null) {
                existing.lines.sortedBy { it.lineOrder }.map { line ->
                    val acc = accountMap[line.accountId]
                    JournalEditorLineUi(
                        key = nextLineKey++,
                        accountId = line.accountId,
                        accountLabel = acc?.let { "${it.accountCode} — ${it.accountName}" } ?: line.accountId,
                        description = line.description.orEmpty(),
                        debitText = if (line.debitAmount > BigDecimal.ZERO) line.debitAmount.toPlainString() else "",
                        creditText = if (line.creditAmount > BigDecimal.ZERO) line.creditAmount.toPlainString() else "",
                        currencyCode = line.currencyCode,
                        exchangeRateText = line.exchangeRate.toPlainString(),
                    )
                }
            } else {
                listOf(
                    JournalEditorLineUi(key = nextLineKey++, currencyCode = baseCurrency),
                    JournalEditorLineUi(key = nextLineKey++, currencyCode = baseCurrency),
                )
            }

            val rawState = JournalEditorUiState(
                isLoading = false,
                workspace = workspace,
                openPeriods = openPeriods,
                postableAccounts = postableAccounts,
                editingJournalId = existing?.entry?.id,
                selectedPeriodId = existing?.entry?.accountingPeriodId ?: defaultPeriod?.id.orEmpty(),
                entryDateIso = existing?.let { CalendarDay(it.entry.entryDateEpochDay).formatIso() } ?: defaultDateIso,
                description = existing?.entry?.description.orEmpty(),
                reference = existing?.entry?.reference.orEmpty(),
                sourceType = existing?.entry?.sourceType ?: JournalSourceType.MANUAL,
                lines = initialLines,
            )
            _uiState.value = recomputeTotals(rawState, precision)
        }
    }

    fun onPeriodSelected(periodId: String) {
        val state = _uiState.value
        val period = state.openPeriods.firstOrNull { it.id == periodId }
        val currentDate = CalendarDay.parseIsoOrNull(state.entryDateIso)
        val updatedDate = if (period != null &&
            (currentDate == null || currentDate.epochDay < period.startDateEpochDay || currentDate.epochDay > period.endDateEpochDay)
        ) {
            CalendarDay(period.startDateEpochDay).formatIso()
        } else {
            state.entryDateIso
        }
        _uiState.value = state.copy(selectedPeriodId = periodId, entryDateIso = updatedDate)
    }

    fun onDateChanged(dateIso: String) {
        _uiState.value = _uiState.value.copy(entryDateIso = dateIso)
    }

    fun onDescriptionChanged(description: String) {
        _uiState.value = _uiState.value.copy(description = description)
    }

    fun onReferenceChanged(reference: String) {
        _uiState.value = _uiState.value.copy(reference = reference)
    }

    fun onSourceTypeChanged(sourceType: JournalSourceType) {
        if (sourceType == JournalSourceType.REVERSAL) return
        _uiState.value = _uiState.value.copy(sourceType = sourceType)
    }

    fun addLine() {
        val state = _uiState.value
        val baseCurrency = state.workspace?.company?.baseCurrencyCode ?: "EGP"
        val updated = state.copy(
            lines = state.lines + JournalEditorLineUi(key = nextLineKey++, currencyCode = baseCurrency),
        )
        _uiState.value = updated
    }

    fun removeLine(key: Long) {
        val state = _uiState.value
        if (state.lines.size <= 2) {
            _uiState.value = state.copy(
                feedbackMessage = "A double-entry journal must keep at least 2 lines.",
                feedbackIsError = true,
            )
            return
        }
        val precision = state.workspace?.settings?.decimalPrecision ?: 2
        _uiState.value = recomputeTotals(
            state.copy(lines = state.lines.filterNot { it.key == key }),
            precision,
        )
    }

    fun updateLineAccount(key: Long, account: ChartOfAccount) {
        val state = _uiState.value
        val precision = state.workspace?.settings?.decimalPrecision ?: 2
        val updated = state.lines.map { line ->
            if (line.key == key) {
                line.copy(
                    accountId = account.id,
                    accountLabel = "${account.accountCode} — ${account.accountName}",
                )
            } else {
                line
            }
        }
        _uiState.value = recomputeTotals(state.copy(lines = updated), precision)
    }

    fun updateLineDescription(key: Long, description: String) {
        val state = _uiState.value
        val updated = state.lines.map { if (it.key == key) it.copy(description = description) else it }
        _uiState.value = state.copy(lines = updated)
    }

    fun updateLineDebit(key: Long, debitText: String) {
        val state = _uiState.value
        val precision = state.workspace?.settings?.decimalPrecision ?: 2
        val updated = state.lines.map { line ->
            if (line.key == key) {
                val clearedCredit = if (debitText.isNotBlank()) "" else line.creditText
                line.copy(debitText = debitText, creditText = clearedCredit)
            } else {
                line
            }
        }
        _uiState.value = recomputeTotals(state.copy(lines = updated), precision)
    }

    fun updateLineCredit(key: Long, creditText: String) {
        val state = _uiState.value
        val precision = state.workspace?.settings?.decimalPrecision ?: 2
        val updated = state.lines.map { line ->
            if (line.key == key) {
                val clearedDebit = if (creditText.isNotBlank()) "" else line.debitText
                line.copy(creditText = creditText, debitText = clearedDebit)
            } else {
                line
            }
        }
        _uiState.value = recomputeTotals(state.copy(lines = updated), precision)
    }

    fun updateLineCurrency(key: Long, currencyCode: String, exchangeRateText: String) {
        val state = _uiState.value
        val precision = state.workspace?.settings?.decimalPrecision ?: 2
        val updated = state.lines.map { line ->
            if (line.key == key) {
                line.copy(currencyCode = currencyCode.uppercase(), exchangeRateText = exchangeRateText)
            } else {
                line
            }
        }
        _uiState.value = recomputeTotals(state.copy(lines = updated), precision)
    }

    fun validateCurrentDraft() {
        viewModelScope.launch {
            val draft = buildJournalDraft()
            when (val res = journalRepository.validateDraft(companyId, draft)) {
                is AccountingOpResult.Success -> {
                    val currency = _uiState.value.workspace?.company?.baseCurrencyCode ?: "EGP"
                    val precision = _uiState.value.workspace?.settings?.decimalPrecision ?: 2
                    _uiState.value = _uiState.value.copy(
                        feedbackMessage = "Valid & balanced (${AccountingFormatters.formatMoney(res.data.totalBaseDebit, currency, precision)}). Ready to post.",
                        feedbackIsError = false,
                    )
                }
                is AccountingOpResult.Error -> {
                    _uiState.value = _uiState.value.copy(
                        feedbackMessage = res.message,
                        feedbackIsError = true,
                    )
                }
            }
        }
    }

    fun saveDraft(onSaved: (String) -> Unit) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSavingOrPosting = true)
            try {
                when (val res = journalRepository.saveDraft(companyId, buildJournalDraft(), requireBalanced = false)) {
                    is AccountingOpResult.Success -> {
                        _uiState.value = _uiState.value.copy(
                            editingJournalId = res.data.entry.id,
                            feedbackMessage = "Draft saved (${res.data.lines.size} lines).",
                            feedbackIsError = false,
                        )
                        onSaved(res.data.entry.id)
                    }
                    is AccountingOpResult.Error -> {
                        _uiState.value = _uiState.value.copy(
                            feedbackMessage = res.message,
                            feedbackIsError = true,
                        )
                    }
                }
            } finally {
                _uiState.value = _uiState.value.copy(isSavingOrPosting = false)
            }
        }
    }

    fun saveAndPost(onPosted: (String) -> Unit) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSavingOrPosting = true)
            try {
                val saveRes = journalRepository.saveDraft(companyId, buildJournalDraft(), requireBalanced = true)
                if (saveRes is AccountingOpResult.Error) {
                    _uiState.value = _uiState.value.copy(
                        feedbackMessage = saveRes.message,
                        feedbackIsError = true,
                    )
                    return@launch
                }
                val savedId = (saveRes as AccountingOpResult.Success).data.entry.id
                _uiState.value = _uiState.value.copy(editingJournalId = savedId)

                when (val postRes = postingEngine.postDraftJournal(companyId, savedId)) {
                    is AccountingOpResult.Success -> {
                        onPosted(postRes.data.entry.id)
                    }
                    is AccountingOpResult.Error -> {
                        _uiState.value = _uiState.value.copy(
                            feedbackMessage = postRes.message,
                            feedbackIsError = true,
                        )
                    }
                }
            } finally {
                _uiState.value = _uiState.value.copy(isSavingOrPosting = false)
            }
        }
    }

    fun deleteDraft(onDeleted: () -> Unit) {
        val id = _uiState.value.editingJournalId ?: return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSavingOrPosting = true)
            try {
                when (val res = journalRepository.deleteDraft(companyId, id)) {
                    is AccountingOpResult.Success -> onDeleted()
                    is AccountingOpResult.Error -> {
                        _uiState.value = _uiState.value.copy(
                            feedbackMessage = res.message,
                            feedbackIsError = true,
                        )
                    }
                }
            } finally {
                _uiState.value = _uiState.value.copy(isSavingOrPosting = false)
            }
        }
    }

    fun clearFeedback() {
        _uiState.value = _uiState.value.copy(feedbackMessage = null, feedbackIsError = false)
    }

    private fun buildJournalDraft(): JournalDraft {
        val state = _uiState.value
        return JournalDraft(
            journalId = state.editingJournalId,
            accountingPeriodId = state.selectedPeriodId,
            entryDateIso = state.entryDateIso,
            description = state.description,
            reference = state.reference,
            sourceType = state.sourceType,
            lines = state.lines.map { line ->
                JournalLineDraft(
                    accountId = line.accountId,
                    description = line.description,
                    debitText = line.debitText,
                    creditText = line.creditText,
                    currencyCode = line.currencyCode,
                    exchangeRateText = line.exchangeRateText,
                )
            },
        )
    }

    private fun recomputeTotals(state: JournalEditorUiState, precision: Int): JournalEditorUiState {
        var totalDr = BigDecimal.ZERO.setScale(precision, RoundingMode.HALF_UP)
        var totalCr = BigDecimal.ZERO.setScale(precision, RoundingMode.HALF_UP)
        state.lines.forEach { line ->
            val rate = line.exchangeRateText.trim().toBigDecimalOrNull()?.takeIf { it > BigDecimal.ZERO }
                ?: BigDecimal.ONE
            val dr = line.debitText.trim().toBigDecimalOrNull()?.takeIf { it > BigDecimal.ZERO }
            val cr = line.creditText.trim().toBigDecimalOrNull()?.takeIf { it > BigDecimal.ZERO }
            if (dr != null) {
                totalDr = totalDr.add(dr.multiply(rate).setScale(precision, RoundingMode.HALF_UP))
            }
            if (cr != null) {
                totalCr = totalCr.add(cr.multiply(rate).setScale(precision, RoundingMode.HALF_UP))
            }
        }
        val balanced = totalDr > BigDecimal.ZERO && totalDr.compareTo(totalCr) == 0
        return state.copy(
            totalBaseDebit = totalDr,
            totalBaseCredit = totalCr,
            isBalanced = balanced,
        )
    }

    class Factory(
        private val companyId: String,
        private val journalId: String?,
        private val companyRepository: CompanyRepository,
        private val chartRepository: ChartOfAccountsRepository,
        private val journalRepository: JournalRepository,
        private val postingEngine: AccountingPostingEngine,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            JournalEditorViewModel(
                companyId,
                journalId,
                companyRepository,
                chartRepository,
                journalRepository,
                postingEngine,
            ) as T
    }
}
