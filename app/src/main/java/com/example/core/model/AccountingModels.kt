package com.example.core.model

import java.math.BigDecimal

enum class AccountType(
    val displayName: String,
    val defaultNormalBalance: NormalBalance,
) {
    ASSET("Asset", NormalBalance.DEBIT),
    LIABILITY("Liability", NormalBalance.CREDIT),
    EQUITY("Equity", NormalBalance.CREDIT),
    REVENUE("Revenue", NormalBalance.CREDIT),
    EXPENSE("Expense", NormalBalance.DEBIT),
    ;

    companion object {
        fun fromStorage(raw: String): AccountType =
            entries.firstOrNull { it.name == raw } ?: ASSET
    }
}

enum class NormalBalance(val displayName: String, val shortLabel: String) {
    DEBIT("Debit", "DR"),
    CREDIT("Credit", "CR"),
    ;

    companion object {
        fun fromStorage(raw: String): NormalBalance =
            entries.firstOrNull { it.name == raw } ?: DEBIT
    }
}

enum class AccountSubtype(val displayName: String, val accountType: AccountType) {
    GROUP_HEADER("Category Header", AccountType.ASSET),
    CASH("Cash", AccountType.ASSET),
    BANK("Bank", AccountType.ASSET),
    ACCOUNTS_RECEIVABLE("Accounts Receivable", AccountType.ASSET),
    INVENTORY("Inventory", AccountType.ASSET),
    FIXED_ASSETS("Fixed Assets", AccountType.ASSET),
    ACCUMULATED_DEPRECIATION("Accumulated Depreciation", AccountType.ASSET),
    PREPAYMENTS("Prepayments", AccountType.ASSET),
    ACCOUNTS_PAYABLE("Accounts Payable", AccountType.LIABILITY),
    TAX_PAYABLE("Tax Payable", AccountType.LIABILITY),
    PAYROLL_PAYABLE("Payroll Payable", AccountType.LIABILITY),
    LOANS("Loans", AccountType.LIABILITY),
    ACCRUED_EXPENSES("Accrued Expenses", AccountType.LIABILITY),
    OWNER_CAPITAL("Owner Capital", AccountType.EQUITY),
    RETAINED_EARNINGS("Retained Earnings", AccountType.EQUITY),
    CURRENT_YEAR_EARNINGS("Current Year Earnings", AccountType.EQUITY),
    SALES_REVENUE("Sales Revenue", AccountType.REVENUE),
    SERVICE_REVENUE("Service Revenue", AccountType.REVENUE),
    OTHER_INCOME("Other Income", AccountType.REVENUE),
    COST_OF_GOODS_SOLD("Cost of Goods Sold", AccountType.EXPENSE),
    SALARIES("Salaries", AccountType.EXPENSE),
    RENT("Rent", AccountType.EXPENSE),
    UTILITIES("Utilities", AccountType.EXPENSE),
    MARKETING("Marketing", AccountType.EXPENSE),
    TRANSPORTATION("Transportation", AccountType.EXPENSE),
    DEPRECIATION("Depreciation", AccountType.EXPENSE),
    GENERAL_EXPENSES("General Expenses", AccountType.EXPENSE),
    OTHER("Other Account", AccountType.EXPENSE),
    ;

    companion object {
        fun fromStorage(raw: String): AccountSubtype =
            entries.firstOrNull { it.name == raw } ?: OTHER

        fun forAccountType(type: AccountType): List<AccountSubtype> =
            entries.filter { it == OTHER || it == GROUP_HEADER || it.accountType == type }
    }
}

enum class JournalStatus(val displayName: String) {
    DRAFT("Draft"),
    POSTED("Posted"),
    REVERSED("Reversed"),
    ;

    val affectsOfficialReports: Boolean
        get() = this == POSTED || this == REVERSED

    companion object {
        fun fromStorage(raw: String): JournalStatus =
            entries.firstOrNull { it.name == raw } ?: DRAFT
    }
}

enum class JournalSourceType(val displayName: String) {
    MANUAL("Manual Journal"),
    REVERSAL("Reversal Entry"),
    ADJUSTMENT("Adjustment Entry"),
    ;

    companion object {
        fun fromStorage(raw: String): JournalSourceType =
            entries.firstOrNull { it.name == raw } ?: MANUAL
    }
}

enum class PeriodClosureAction(val displayName: String) {
    CLOSED("Closed"),
    REOPENED("Reopened"),
    ;

    companion object {
        fun fromStorage(raw: String): PeriodClosureAction =
            entries.firstOrNull { it.name == raw } ?: CLOSED
    }
}

data class ChartOfAccount(
    val id: String,
    val companyId: String,
    val accountCode: String,
    val accountName: String,
    val description: String?,
    val parentAccountId: String?,
    val accountType: AccountType,
    val accountSubtype: AccountSubtype,
    val normalBalance: NormalBalance,
    val isActive: Boolean,
    val isSystemAccount: Boolean,
    val isPostable: Boolean,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long,
)

data class JournalLine(
    val id: String,
    val journalEntryId: String,
    val companyId: String,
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

data class JournalEntry(
    val id: String,
    val companyId: String,
    val accountingPeriodId: String,
    val entryNumber: String?,
    val entryDateEpochDay: Long,
    val description: String,
    val reference: String?,
    val status: JournalStatus,
    val sourceType: JournalSourceType,
    val sourceId: String?,
    val createdBy: String,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long,
    val postedAtEpochMillis: Long?,
    val reversedEntryId: String?,
)

data class JournalEntryWithLines(
    val entry: JournalEntry,
    val lines: List<JournalLine>,
) {
    val totalBaseDebit: BigDecimal
        get() = lines.fold(BigDecimal.ZERO) { acc, line -> acc.add(line.baseCurrencyDebit) }

    val totalBaseCredit: BigDecimal
        get() = lines.fold(BigDecimal.ZERO) { acc, line -> acc.add(line.baseCurrencyCredit) }

    val isBalanced: Boolean
        get() = totalBaseDebit.compareTo(totalBaseCredit) == 0 && totalBaseDebit > BigDecimal.ZERO
}

data class JournalReversalLink(
    val id: String,
    val companyId: String,
    val originalJournalId: String,
    val reversalJournalId: String,
    val reason: String,
    val createdBy: String,
    val createdAtEpochMillis: Long,
)

data class AccountingPeriodClosure(
    val id: String,
    val companyId: String,
    val accountingPeriodId: String,
    val action: PeriodClosureAction,
    val closingDateEpochDay: Long,
    val performedBy: String,
    val reason: String?,
    val performedAtEpochMillis: Long,
)

data class AccountingAuditRecord(
    val id: Long,
    val companyId: String,
    val actor: String,
    val eventType: String,
    val entityType: String,
    val entityId: String,
    val periodId: String?,
    val details: String,
    val timestampEpochMillis: Long,
)

enum class LedgerStatusFilter(val displayName: String) {
    ALL_OFFICIAL("Posted & Reversed"),
    POSTED_ONLY("Posted Only"),
    REVERSED_ONLY("Reversed Only"),
}

data class GeneralLedgerRow(
    val lineId: String,
    val journalEntryId: String,
    val entryNumber: String,
    val entryDateEpochDay: Long,
    val accountId: String,
    val accountCode: String,
    val accountName: String,
    val normalBalance: NormalBalance,
    val entryDescription: String,
    val lineDescription: String?,
    val reference: String?,
    val status: JournalStatus,
    val debitBase: BigDecimal,
    val creditBase: BigDecimal,
    val runningBalance: BigDecimal,
    val originalCurrencyCode: String,
    val originalDebit: BigDecimal,
    val originalCredit: BigDecimal,
)

data class GeneralLedgerReport(
    val companyId: String,
    val baseCurrencyCode: String,
    val decimalPrecision: Int,
    val account: ChartOfAccount?,
    val openingBalance: BigDecimal,
    val totalDebit: BigDecimal,
    val totalCredit: BigDecimal,
    val closingBalance: BigDecimal,
    val rows: List<GeneralLedgerRow>,
)

data class TrialBalanceRow(
    val accountId: String,
    val parentAccountId: String?,
    val accountCode: String,
    val accountName: String,
    val accountType: AccountType,
    val normalBalance: NormalBalance,
    val depth: Int,
    val isGroupSummary: Boolean,
    val openingDebit: BigDecimal,
    val openingCredit: BigDecimal,
    val periodDebit: BigDecimal,
    val periodCredit: BigDecimal,
    val closingDebit: BigDecimal,
    val closingCredit: BigDecimal,
)

data class TrialBalanceReport(
    val companyId: String,
    val baseCurrencyCode: String,
    val decimalPrecision: Int,
    val startDateEpochDay: Long?,
    val endDateEpochDay: Long?,
    val periodName: String?,
    val rows: List<TrialBalanceRow>,
    val totalOpeningDebit: BigDecimal,
    val totalOpeningCredit: BigDecimal,
    val totalPeriodDebit: BigDecimal,
    val totalPeriodCredit: BigDecimal,
    val totalClosingDebit: BigDecimal,
    val totalClosingCredit: BigDecimal,
) {
    val isBalanced: Boolean
        get() = totalOpeningDebit.compareTo(totalOpeningCredit) == 0 &&
            totalPeriodDebit.compareTo(totalPeriodCredit) == 0 &&
            totalClosingDebit.compareTo(totalClosingCredit) == 0

    val hasPostedActivity: Boolean
        get() = rows.any {
            it.openingDebit > BigDecimal.ZERO ||
                it.openingCredit > BigDecimal.ZERO ||
                it.periodDebit > BigDecimal.ZERO ||
                it.periodCredit > BigDecimal.ZERO
        }
}
