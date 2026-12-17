package com.example.core.model

import java.math.BigDecimal
import java.math.RoundingMode

data class AccountDraft(
    val accountCode: String,
    val accountName: String,
    val description: String = "",
    val parentAccountId: String? = null,
    val accountType: AccountType = AccountType.ASSET,
    val accountSubtype: AccountSubtype = AccountSubtype.CASH,
    val normalBalance: NormalBalance = accountType.defaultNormalBalance,
    val isPostable: Boolean = true,
)

data class JournalLineDraft(
    val accountId: String,
    val description: String = "",
    val debitText: String = "",
    val creditText: String = "",
    val currencyCode: String = Money.DEFAULT_CURRENCY_EGP,
    val exchangeRateText: String = "1.000000",
)

data class JournalDraft(
    val journalId: String? = null,
    val accountingPeriodId: String,
    val entryDateIso: String,
    val description: String,
    val reference: String = "",
    val sourceType: JournalSourceType = JournalSourceType.MANUAL,
    val lines: List<JournalLineDraft> = emptyList(),
)

data class ValidatedJournalLine(
    val accountId: String,
    val description: String?,
    val debitAmount: BigDecimal,
    val creditAmount: BigDecimal,
    val currencyCode: String,
    val exchangeRate: BigDecimal,
    val baseCurrencyDebit: BigDecimal,
    val baseCurrencyCredit: BigDecimal,
    val lineOrder: Int,
)

data class ValidatedJournalPreparation(
    val entryDate: CalendarDay,
    val lines: List<ValidatedJournalLine>,
    val totalBaseDebit: BigDecimal,
    val totalBaseCredit: BigDecimal,
)

object DecimalParser {
    private val CURRENCY_REGEX = Regex("^[A-Z]{3}$")

    fun parseNonNegativeOrZero(raw: String, scale: Int = 2): BigDecimal? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return BigDecimal.ZERO.setScale(scale, RoundingMode.HALF_UP)
        val bd = trimmed.toBigDecimalOrNull() ?: return null
        if (bd < BigDecimal.ZERO) return null
        return bd.setScale(scale, RoundingMode.HALF_UP)
    }

    fun parseExactBigDecimalOrZero(raw: String): BigDecimal? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return BigDecimal.ZERO
        return trimmed.toBigDecimalOrNull()
    }

    fun parsePositiveRate(raw: String): BigDecimal? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val bd = trimmed.toBigDecimalOrNull() ?: return null
        if (bd <= BigDecimal.ZERO) return null
        return bd.setScale(6, RoundingMode.HALF_UP)
    }

    fun isValidCurrencyCode(code: String): Boolean = CURRENCY_REGEX.matches(code.trim().uppercase())

    fun formatDecimal(value: BigDecimal, scale: Int = 2): String {
        val scaled = value.setScale(scale, RoundingMode.HALF_UP)
        return "%,.${scale}f".format(java.util.Locale.US, scaled)
    }
}

object AccountingValidator {
    private val ACCOUNT_CODE_REGEX = Regex("^[A-Za-z0-9._-]{2,20}$")

    fun validateAccountDraft(
        draft: AccountDraft,
        parentAccount: ChartOfAccount? = null,
    ): String? {
        val code = draft.accountCode.trim()
        if (!ACCOUNT_CODE_REGEX.matches(code)) {
            return "Account code must be 2–20 alphanumeric, '.', '-', or '_' characters."
        }
        val name = draft.accountName.trim()
        if (name.length < 2) return "Account name must be at least 2 characters."
        if (name.length > 120) return "Account name cannot exceed 120 characters."

        if (draft.parentAccountId != null && parentAccount == null) {
            return "Selected parent account does not exist in this company."
        }
        if (parentAccount != null && parentAccount.accountType != draft.accountType) {
            return "Child account type (${draft.accountType.displayName}) must match parent (${parentAccount.accountType.displayName})."
        }
        return null
    }

    /**
     * Enforces all 12 double-entry journal validation rules using BigDecimal arithmetic only.
     * Can be run prior to saving drafts (for pre-flight checks) and inside the atomic posting transaction.
     */
    fun validateJournal(
        draft: JournalDraft,
        company: Company,
        period: AccountingPeriod?,
        accountsById: Map<String, ChartOfAccount>,
        decimalPrecision: Int = 2,
        requireBalanced: Boolean = true,
    ): Pair<ValidatedJournalPreparation?, String?> {
        if (company.isArchived) {
            return null to "Archived companies cannot create or post new journal entries."
        }
        val desc = draft.description.trim()
        if (desc.length < 3) {
            return null to "Journal description must be at least 3 characters."
        }
        if (period == null || period.companyId != company.id) {
            return null to "Selected accounting period does not belong to '${company.displayName}'."
        }
        if (period.status != AccountingPeriodStatus.OPEN) {
            return null to "Accounting period '${period.periodName}' is CLOSED and cannot accept entries."
        }

        val entryDate = CalendarDay.parseIsoOrNull(draft.entryDateIso)
            ?: return null to "Entry date must be valid YYYY-MM-DD."

        if (entryDate.epochDay < period.startDateEpochDay || entryDate.epochDay > period.endDateEpochDay) {
            val startStr = CalendarDay(period.startDateEpochDay).formatIso()
            val endStr = CalendarDay(period.endDateEpochDay).formatIso()
            return null to "Entry date ${entryDate.formatIso()} falls outside period '${period.periodName}' ($startStr to $endStr)."
        }

        if (draft.lines.size < 2) {
            return null to "A double-entry journal requires at least 2 lines."
        }

        val normalizedLines = mutableListOf<ValidatedJournalLine>()
        var totalBaseDebit = BigDecimal.ZERO.setScale(decimalPrecision, RoundingMode.HALF_UP)
        var totalBaseCredit = BigDecimal.ZERO.setScale(decimalPrecision, RoundingMode.HALF_UP)

        draft.lines.forEachIndexed { idx, line ->
            val lineNum = idx + 1
            val account = accountsById[line.accountId]
                ?: return null to "Line $lineNum references an account that does not belong to '${company.displayName}'."
            if (account.companyId != company.id) {
                return null to "Line $lineNum references an account from another company."
            }
            if (!account.isActive) {
                return null to "Line $lineNum account '${account.accountCode} ${account.accountName}' is inactive."
            }
            if (!account.isPostable) {
                return null to "Line $lineNum account '${account.accountCode} ${account.accountName}' is a non-postable parent group."
            }

            val lineCurrency = line.currencyCode.trim().uppercase()
            if (!DecimalParser.isValidCurrencyCode(lineCurrency)) {
                return null to "Line $lineNum currency code '$lineCurrency' is invalid."
            }

            val rawDebit = line.debitText.trim()
            val rawCredit = line.creditText.trim()

            val parsedDebit = if (rawDebit.isEmpty()) BigDecimal.ZERO else rawDebit.toBigDecimalOrNull()
                ?: return null to "Line $lineNum debit amount is not a valid decimal."
            val parsedCredit = if (rawCredit.isEmpty()) BigDecimal.ZERO else rawCredit.toBigDecimalOrNull()
                ?: return null to "Line $lineNum credit amount is not a valid decimal."

            if (parsedDebit < BigDecimal.ZERO || parsedCredit < BigDecimal.ZERO) {
                return null to "Line $lineNum amounts must be positive (negative values are prohibited)."
            }

            val hasDebit = parsedDebit > BigDecimal.ZERO
            val hasCredit = parsedCredit > BigDecimal.ZERO
            if (hasDebit && hasCredit) {
                return null to "Line $lineNum cannot contain both a debit and a credit amount."
            }
            if (!hasDebit && !hasCredit) {
                return null to "Line $lineNum must have a positive debit or credit amount."
            }

            val exchangeRate = if (lineCurrency == company.baseCurrencyCode) {
                val parsedRate = DecimalParser.parsePositiveRate(line.exchangeRateText)
                if (parsedRate != null && parsedRate.compareTo(BigDecimal.ONE) != 0) {
                    return null to "Line $lineNum exchange rate must be 1.0 when currency matches base (${company.baseCurrencyCode})."
                }
                BigDecimal.ONE.setScale(6, RoundingMode.HALF_UP)
            } else {
                DecimalParser.parsePositiveRate(line.exchangeRateText)
                    ?: return null to "Line $lineNum foreign currency $lineCurrency requires a positive exchange rate."
            }

            val scaledDebit = parsedDebit.setScale(decimalPrecision, RoundingMode.HALF_UP)
            val scaledCredit = parsedCredit.setScale(decimalPrecision, RoundingMode.HALF_UP)

            if (hasDebit && scaledDebit <= BigDecimal.ZERO) {
                return null to "Line $lineNum debit rounds to zero at $decimalPrecision decimal places."
            }
            if (hasCredit && scaledCredit <= BigDecimal.ZERO) {
                return null to "Line $lineNum credit rounds to zero at $decimalPrecision decimal places."
            }

            val baseDebit = if (hasDebit) {
                scaledDebit.multiply(exchangeRate).setScale(decimalPrecision, RoundingMode.HALF_UP)
            } else {
                BigDecimal.ZERO.setScale(decimalPrecision, RoundingMode.HALF_UP)
            }
            val baseCredit = if (hasCredit) {
                scaledCredit.multiply(exchangeRate).setScale(decimalPrecision, RoundingMode.HALF_UP)
            } else {
                BigDecimal.ZERO.setScale(decimalPrecision, RoundingMode.HALF_UP)
            }

            totalBaseDebit = totalBaseDebit.add(baseDebit)
            totalBaseCredit = totalBaseCredit.add(baseCredit)

            normalizedLines += ValidatedJournalLine(
                accountId = account.id,
                description = line.description.trim().takeIf { it.isNotEmpty() },
                debitAmount = scaledDebit,
                creditAmount = scaledCredit,
                currencyCode = lineCurrency,
                exchangeRate = exchangeRate,
                baseCurrencyDebit = baseDebit,
                baseCurrencyCredit = baseCredit,
                lineOrder = lineNum,
            )
        }

        if (requireBalanced) {
            if (totalBaseDebit <= BigDecimal.ZERO || totalBaseCredit <= BigDecimal.ZERO) {
                return null to "Journal total must be greater than zero."
            }
            if (totalBaseDebit.compareTo(totalBaseCredit) != 0) {
                val diff = totalBaseDebit.subtract(totalBaseCredit).abs()
                return null to "Journal is unbalanced by ${company.baseCurrencyCode} ${diff.toPlainString()} (Debits: ${totalBaseDebit.toPlainString()}, Credits: ${totalBaseCredit.toPlainString()})."
            }
        }

        return ValidatedJournalPreparation(
            entryDate = entryDate,
            lines = normalizedLines,
            totalBaseDebit = totalBaseDebit,
            totalBaseCredit = totalBaseCredit,
        ) to null
    }
}
