package com.example.data

import android.database.sqlite.SQLiteConstraintException
import androidx.room.withTransaction
import com.example.core.database.AccountantDatabase
import com.example.core.database.dao.AccountingAuditAndClosureDao
import com.example.core.database.dao.ChartOfAccountDao
import com.example.core.database.dao.CompanyDao
import com.example.core.database.dao.JournalDao
import com.example.core.database.entity.AccountingAuditRecordEntity
import com.example.core.database.entity.ChartOfAccountEntity
import com.example.core.model.AccountDraft
import com.example.core.model.AccountSubtype
import com.example.core.model.AccountType
import com.example.core.model.AccountingValidator
import com.example.core.model.ChartOfAccount
import com.example.core.model.NormalBalance
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.math.BigDecimal
import java.util.UUID

sealed interface AccountingOpResult<out T> {
    data class Success<T>(val data: T) : AccountingOpResult<T>
    data class Error(val message: String) : AccountingOpResult<Nothing>
}

private data class StarterAccountSpec(
    val code: String,
    val name: String,
    val type: AccountType,
    val subtype: AccountSubtype,
    val normalBalance: NormalBalance,
    val parentCode: String?,
    val isPostable: Boolean,
    val description: String,
)

class ChartOfAccountsRepository(
    private val database: AccountantDatabase,
    private val companyDao: CompanyDao,
    private val chartDao: ChartOfAccountDao,
    private val journalDao: JournalDao,
    private val accountingAuditDao: AccountingAuditAndClosureDao,
    private val auditRepository: AuditRepository,
) {
    fun observeAccounts(companyId: String): Flow<List<ChartOfAccount>> =
        chartDao.observeForCompany(companyId).map { list -> list.map { it.toDomain() } }

    fun observeAccount(companyId: String, accountId: String): Flow<ChartOfAccount?> =
        chartDao.observeAccountForCompany(accountId, companyId).map { it?.toDomain() }

    suspend fun listAccounts(companyId: String): List<ChartOfAccount> =
        chartDao.listForCompany(companyId).map { it.toDomain() }

    suspend fun getAccount(companyId: String, accountId: String): ChartOfAccount? =
        chartDao.getForCompany(accountId, companyId)?.toDomain()

    /**
     * Explicitly initializes starter Chart of Accounts categories for [companyId].
     * Idempotent: repeated calls add only missing starter account codes without duplicating existing accounts.
     */
    suspend fun initializeStarterChart(companyId: String): AccountingOpResult<Int> {
        val company = companyDao.getCompanyWithSettings(companyId)?.company
            ?: return AccountingOpResult.Error("Company workspace not found.")
        if (company.isArchived) {
            return AccountingOpResult.Error("Restore the archived company before initializing its chart of accounts.")
        }

        val now = System.currentTimeMillis()
        var insertedCount = 0

        database.withTransaction {
            val existingByCode = chartDao.listForCompany(companyId)
                .associateBy { it.accountCode.uppercase() }
                .toMutableMap()

            val toInsert = mutableListOf<ChartOfAccountEntity>()
            STARTER_ACCOUNTS.forEach { spec ->
                val normalizedCode = spec.code.uppercase()
                if (!existingByCode.containsKey(normalizedCode)) {
                    val parentId = spec.parentCode?.let { pCode ->
                        existingByCode[pCode.uppercase()]?.id
                    }
                    val entity = ChartOfAccountEntity(
                        id = UUID.randomUUID().toString(),
                        companyId = companyId,
                        accountCode = spec.code,
                        accountName = spec.name,
                        description = spec.description,
                        parentAccountId = parentId,
                        accountType = spec.type.name,
                        accountSubtype = spec.subtype.name,
                        normalBalance = spec.normalBalance.name,
                        isActive = true,
                        isSystemAccount = true,
                        isPostable = spec.isPostable,
                        createdAtEpochMillis = now,
                        updatedAtEpochMillis = now,
                    )
                    existingByCode[normalizedCode] = entity
                    toInsert += entity
                }
            }

            if (toInsert.isNotEmpty()) {
                chartDao.insertStarterAccountsIfMissing(toInsert)
                insertedCount = toInsert.size
                accountingAuditDao.insertAccountingAudit(
                    AccountingAuditRecordEntity(
                        companyId = companyId,
                        actor = "OWNER",
                        eventType = "COA_STARTER_INITIALIZED",
                        entityType = "CHART_OF_ACCOUNTS",
                        entityId = companyId,
                        periodId = null,
                        details = "Initialized $insertedCount starter Chart of Accounts categories for '${company.displayName}'",
                        timestampEpochMillis = now,
                    ),
                )
                auditRepository.logEvent(
                    action = "COA_STARTER_INITIALIZED",
                    entityType = "CHART_OF_ACCOUNTS",
                    entityId = companyId,
                    companyId = companyId,
                    summary = "Initialized $insertedCount starter accounts for '${company.displayName}'",
                    timestampEpochMillis = now,
                )
            }
        }

        return AccountingOpResult.Success(insertedCount)
    }

    suspend fun createAccount(
        companyId: String,
        draft: AccountDraft,
    ): AccountingOpResult<ChartOfAccount> {
        val company = companyDao.getCompanyWithSettings(companyId)?.company
            ?: return AccountingOpResult.Error("Company workspace not found.")
        if (company.isArchived) {
            return AccountingOpResult.Error("Cannot add accounts to an archived company.")
        }

        val parent = draft.parentAccountId?.let { parentId ->
            chartDao.getForCompany(parentId, companyId)?.toDomain()
                ?: return AccountingOpResult.Error("Parent account does not belong to '${company.displayName}'.")
        }

        AccountingValidator.validateAccountDraft(draft, parent)?.let { err ->
            return AccountingOpResult.Error(err)
        }

        val normalizedCode = draft.accountCode.trim().uppercase()
        if (chartDao.countCodeInCompany(companyId, normalizedCode) > 0) {
            return AccountingOpResult.Error("Account code '$normalizedCode' already exists in this company.")
        }

        val now = System.currentTimeMillis()
        val entity = ChartOfAccountEntity(
            id = UUID.randomUUID().toString(),
            companyId = companyId,
            accountCode = normalizedCode,
            accountName = draft.accountName.trim(),
            description = draft.description.trim().takeIf { it.isNotEmpty() },
            parentAccountId = draft.parentAccountId,
            accountType = draft.accountType.name,
            accountSubtype = draft.accountSubtype.name,
            normalBalance = draft.normalBalance.name,
            isActive = true,
            isSystemAccount = false,
            isPostable = draft.isPostable,
            createdAtEpochMillis = now,
            updatedAtEpochMillis = now,
        )

        return try {
            database.withTransaction {
                chartDao.insertAccount(entity)
                accountingAuditDao.insertAccountingAudit(
                    AccountingAuditRecordEntity(
                        companyId = companyId,
                        actor = "OWNER",
                        eventType = "ACCOUNT_CREATED",
                        entityType = "CHART_OF_ACCOUNT",
                        entityId = entity.id,
                        periodId = null,
                        details = "Created account ${entity.accountCode} - ${entity.accountName} (${entity.accountType})",
                        timestampEpochMillis = now,
                    ),
                )
                auditRepository.logEvent(
                    action = "ACCOUNT_CREATED",
                    entityType = "CHART_OF_ACCOUNT",
                    entityId = entity.id,
                    companyId = companyId,
                    summary = "Created account ${entity.accountCode} ${entity.accountName}",
                    timestampEpochMillis = now,
                )
            }
            AccountingOpResult.Success(entity.toDomain())
        } catch (e: SQLiteConstraintException) {
            AccountingOpResult.Error("Could not create account: ${e.message}")
        }
    }

    suspend fun updateAccount(
        companyId: String,
        accountId: String,
        draft: AccountDraft,
    ): AccountingOpResult<ChartOfAccount> {
        val company = companyDao.getCompanyWithSettings(companyId)?.company
            ?: return AccountingOpResult.Error("Company workspace not found.")
        if (company.isArchived) {
            return AccountingOpResult.Error("Restore the archived company before editing accounts.")
        }

        val existing = chartDao.getForCompany(accountId, companyId)
            ?: return AccountingOpResult.Error("Account not found in '${company.displayName}'.")

        if (draft.parentAccountId == accountId) {
            return AccountingOpResult.Error("An account cannot be its own parent (circular hierarchy).")
        }

        val allAccounts = chartDao.listForCompany(companyId).associateBy { it.id }
        val parent = draft.parentAccountId?.let { parentId ->
            allAccounts[parentId]?.toDomain()
                ?: return AccountingOpResult.Error("Selected parent account does not belong to '${company.displayName}'.")
        }

        AccountingValidator.validateAccountDraft(draft, parent)?.let { err ->
            return AccountingOpResult.Error(err)
        }

        // Prevent circular hierarchy by walking ancestors of proposed parentAccountId
        var cursorId = draft.parentAccountId
        val visited = mutableSetOf(accountId)
        while (cursorId != null) {
            if (!visited.add(cursorId)) {
                return AccountingOpResult.Error("Circular hierarchy detected: selected parent is a descendant of this account.")
            }
            cursorId = allAccounts[cursorId]?.parentAccountId
        }

        val normalizedCode = draft.accountCode.trim().uppercase()
        if (chartDao.countCodeInCompany(companyId, normalizedCode, excludeAccountId = accountId) > 0) {
            return AccountingOpResult.Error("Account code '$normalizedCode' is already used by another account in this company.")
        }

        val referencedLinesCount = journalDao.countLinesForAccount(companyId, accountId)
        if (referencedLinesCount > 0) {
            if (draft.accountType.name != existing.accountType || draft.normalBalance.name != existing.normalBalance) {
                return AccountingOpResult.Error(
                    "Cannot change account type or normal balance after journal lines exist on this account.",
                )
            }
            if (!draft.isPostable && existing.isPostable) {
                return AccountingOpResult.Error(
                    "Cannot convert a posted account into a non-postable group account.",
                )
            }
        }
        val childCount = chartDao.countChildren(companyId, accountId)
        if (childCount > 0 && draft.accountType.name != existing.accountType) {
            return AccountingOpResult.Error("Cannot change account type while child accounts depend on it.")
        }

        val now = System.currentTimeMillis()
        val updated = existing.copy(
            accountCode = normalizedCode,
            accountName = draft.accountName.trim(),
            description = draft.description.trim().takeIf { it.isNotEmpty() },
            parentAccountId = draft.parentAccountId,
            accountType = draft.accountType.name,
            accountSubtype = draft.accountSubtype.name,
            normalBalance = draft.normalBalance.name,
            isPostable = draft.isPostable,
            updatedAtEpochMillis = now,
        )

        database.withTransaction {
            chartDao.updateAccount(updated)
            accountingAuditDao.insertAccountingAudit(
                AccountingAuditRecordEntity(
                    companyId = companyId,
                    actor = "OWNER",
                    eventType = "ACCOUNT_UPDATED",
                    entityType = "CHART_OF_ACCOUNT",
                    entityId = accountId,
                    periodId = null,
                    details = "Updated account ${updated.accountCode} - ${updated.accountName}",
                    timestampEpochMillis = now,
                ),
            )
            auditRepository.logEvent(
                action = "ACCOUNT_UPDATED",
                entityType = "CHART_OF_ACCOUNT",
                entityId = accountId,
                companyId = companyId,
                summary = "Updated account ${updated.accountCode} ${updated.accountName}",
                timestampEpochMillis = now,
            )
        }

        return AccountingOpResult.Success(updated.toDomain())
    }

    suspend fun setAccountActive(
        companyId: String,
        accountId: String,
        active: Boolean,
    ): AccountingOpResult<Unit> {
        val company = companyDao.getCompanyWithSettings(companyId)?.company
            ?: return AccountingOpResult.Error("Company workspace not found.")
        if (company.isArchived) {
            return AccountingOpResult.Error("Restore the archived company before modifying accounts.")
        }
        val existing = chartDao.getForCompany(accountId, companyId)
            ?: return AccountingOpResult.Error("Account not found in '${company.displayName}'.")

        if (!active) {
            if (chartDao.countActiveChildren(companyId, accountId) > 0) {
                return AccountingOpResult.Error("Deactivate child accounts before deactivating this parent account.")
            }
            if (journalDao.countDraftLinesForAccount(companyId, accountId) > 0) {
                return AccountingOpResult.Error("Account is referenced by unresolved draft journal lines.")
            }
            if (journalDao.countPostedLinesInOpenPeriodsForAccount(companyId, accountId) > 0) {
                return AccountingOpResult.Error("Account has posted entries inside open accounting periods.")
            }
            val postedLines = journalDao.listPostedLedgerLines(companyId).filter { it.accountId == accountId }
            val netBalance = postedLines.fold(BigDecimal.ZERO) { acc, line ->
                val d = line.baseCurrencyDebit.toBigDecimalOrNull() ?: BigDecimal.ZERO
                val c = line.baseCurrencyCredit.toBigDecimalOrNull() ?: BigDecimal.ZERO
                acc.add(d).subtract(c)
            }
            if (netBalance.compareTo(BigDecimal.ZERO) != 0) {
                return AccountingOpResult.Error(
                    "Account still carries a non-zero balance (${netBalance.abs().toPlainString()}) and cannot be deactivated.",
                )
            }
        }

        val now = System.currentTimeMillis()
        database.withTransaction {
            chartDao.updateAccount(existing.copy(isActive = active, updatedAtEpochMillis = now))
            val event = if (active) "ACCOUNT_ACTIVATED" else "ACCOUNT_DEACTIVATED"
            accountingAuditDao.insertAccountingAudit(
                AccountingAuditRecordEntity(
                    companyId = companyId,
                    actor = "OWNER",
                    eventType = event,
                    entityType = "CHART_OF_ACCOUNT",
                    entityId = accountId,
                    periodId = null,
                    details = "${if (active) "Activated" else "Deactivated"} account ${existing.accountCode} ${existing.accountName}",
                    timestampEpochMillis = now,
                ),
            )
            auditRepository.logEvent(
                action = event,
                entityType = "CHART_OF_ACCOUNT",
                entityId = accountId,
                companyId = companyId,
                summary = "${if (active) "Activated" else "Deactivated"} account ${existing.accountCode} ${existing.accountName}",
                timestampEpochMillis = now,
            )
        }
        return AccountingOpResult.Success(Unit)
    }

    suspend fun deleteAccount(
        companyId: String,
        accountId: String,
    ): AccountingOpResult<Unit> {
        val company = companyDao.getCompanyWithSettings(companyId)?.company
            ?: return AccountingOpResult.Error("Company workspace not found.")
        if (company.isArchived) {
            return AccountingOpResult.Error("Cannot modify an archived company.")
        }
        val existing = chartDao.getForCompany(accountId, companyId)
            ?: return AccountingOpResult.Error("Account not found in '${company.displayName}'.")

        if (chartDao.countChildren(companyId, accountId) > 0) {
            return AccountingOpResult.Error("Cannot delete account '${existing.accountCode}' while child accounts exist.")
        }
        if (journalDao.countLinesForAccount(companyId, accountId) > 0) {
            return AccountingOpResult.Error(
                "Cannot delete account '${existing.accountCode}' because it is referenced by journal history.",
            )
        }

        val now = System.currentTimeMillis()
        database.withTransaction {
            val deleted = chartDao.deleteForCompany(accountId, companyId)
            if (deleted == 0) {
                throw IllegalStateException("Account could not be deleted.")
            }
            accountingAuditDao.insertAccountingAudit(
                AccountingAuditRecordEntity(
                    companyId = companyId,
                    actor = "OWNER",
                    eventType = "ACCOUNT_DELETED",
                    entityType = "CHART_OF_ACCOUNT",
                    entityId = accountId,
                    periodId = null,
                    details = "Deleted unused account ${existing.accountCode} ${existing.accountName}",
                    timestampEpochMillis = now,
                ),
            )
            auditRepository.logEvent(
                action = "ACCOUNT_DELETED",
                entityType = "CHART_OF_ACCOUNT",
                entityId = accountId,
                companyId = companyId,
                summary = "Deleted unused account ${existing.accountCode} ${existing.accountName}",
                timestampEpochMillis = now,
            )
        }
        return AccountingOpResult.Success(Unit)
    }

    companion object {
        private val STARTER_ACCOUNTS = listOf(
            // Root Group Headers (non-postable parent accounts)
            StarterAccountSpec("1000", "Assets", AccountType.ASSET, AccountSubtype.GROUP_HEADER, NormalBalance.DEBIT, null, false, "Current and non-current assets"),
            StarterAccountSpec("2000", "Liabilities", AccountType.LIABILITY, AccountSubtype.GROUP_HEADER, NormalBalance.CREDIT, null, false, "Current and long-term obligations"),
            StarterAccountSpec("3000", "Equity", AccountType.EQUITY, AccountSubtype.GROUP_HEADER, NormalBalance.CREDIT, null, false, "Owner capital and retained earnings"),
            StarterAccountSpec("4000", "Revenue", AccountType.REVENUE, AccountSubtype.GROUP_HEADER, NormalBalance.CREDIT, null, false, "Operating and other income"),
            StarterAccountSpec("5000", "Expenses", AccountType.EXPENSE, AccountSubtype.GROUP_HEADER, NormalBalance.DEBIT, null, false, "Cost of sales and operating expenses"),

            // Assets
            StarterAccountSpec("1110", "Cash", AccountType.ASSET, AccountSubtype.CASH, NormalBalance.DEBIT, "1000", true, "Petty cash and cash on hand"),
            StarterAccountSpec("1120", "Bank", AccountType.ASSET, AccountSubtype.BANK, NormalBalance.DEBIT, "1000", true, "Operating bank accounts"),
            StarterAccountSpec("1130", "Accounts Receivable", AccountType.ASSET, AccountSubtype.ACCOUNTS_RECEIVABLE, NormalBalance.DEBIT, "1000", true, "Trade customer receivables"),
            StarterAccountSpec("1140", "Inventory", AccountType.ASSET, AccountSubtype.INVENTORY, NormalBalance.DEBIT, "1000", true, "Merchandise and raw materials"),
            StarterAccountSpec("1150", "Prepayments", AccountType.ASSET, AccountSubtype.PREPAYMENTS, NormalBalance.DEBIT, "1000", true, "Prepaid rent, insurance, and advances"),
            StarterAccountSpec("1210", "Fixed Assets", AccountType.ASSET, AccountSubtype.FIXED_ASSETS, NormalBalance.DEBIT, "1000", true, "Property, plant, and equipment"),
            StarterAccountSpec("1220", "Accumulated Depreciation", AccountType.ASSET, AccountSubtype.ACCUMULATED_DEPRECIATION, NormalBalance.CREDIT, "1000", true, "Contra-asset accumulated depreciation"),

            // Liabilities
            StarterAccountSpec("2110", "Accounts Payable", AccountType.LIABILITY, AccountSubtype.ACCOUNTS_PAYABLE, NormalBalance.CREDIT, "2000", true, "Trade supplier payables"),
            StarterAccountSpec("2120", "Tax Payable", AccountType.LIABILITY, AccountSubtype.TAX_PAYABLE, NormalBalance.CREDIT, "2000", true, "VAT, withholding, and income tax payable"),
            StarterAccountSpec("2130", "Payroll Payable", AccountType.LIABILITY, AccountSubtype.PAYROLL_PAYABLE, NormalBalance.CREDIT, "2000", true, "Salaries and social insurance payable"),
            StarterAccountSpec("2140", "Accrued Expenses", AccountType.LIABILITY, AccountSubtype.ACCRUED_EXPENSES, NormalBalance.CREDIT, "2000", true, "Unbilled accrued liabilities"),
            StarterAccountSpec("2210", "Loans", AccountType.LIABILITY, AccountSubtype.LOANS, NormalBalance.CREDIT, "2000", true, "Short and long-term financing facilities"),

            // Equity
            StarterAccountSpec("3100", "Owner Capital", AccountType.EQUITY, AccountSubtype.OWNER_CAPITAL, NormalBalance.CREDIT, "3000", true, "Paid-in capital"),
            StarterAccountSpec("3200", "Retained Earnings", AccountType.EQUITY, AccountSubtype.RETAINED_EARNINGS, NormalBalance.CREDIT, "3000", true, "Accumulated prior-period earnings"),
            StarterAccountSpec("3300", "Current Year Earnings", AccountType.EQUITY, AccountSubtype.CURRENT_YEAR_EARNINGS, NormalBalance.CREDIT, "3000", true, "Current fiscal year net profit/loss transfer account"),

            // Revenue
            StarterAccountSpec("4100", "Sales Revenue", AccountType.REVENUE, AccountSubtype.SALES_REVENUE, NormalBalance.CREDIT, "4000", true, "Product sales revenue"),
            StarterAccountSpec("4200", "Service Revenue", AccountType.REVENUE, AccountSubtype.SERVICE_REVENUE, NormalBalance.CREDIT, "4000", true, "Consulting and service fees"),
            StarterAccountSpec("4300", "Other Income", AccountType.REVENUE, AccountSubtype.OTHER_INCOME, NormalBalance.CREDIT, "4000", true, "Non-operating income"),

            // Expenses
            StarterAccountSpec("5100", "Cost of Goods Sold", AccountType.EXPENSE, AccountSubtype.COST_OF_GOODS_SOLD, NormalBalance.DEBIT, "5000", true, "Direct cost of inventory sold"),
            StarterAccountSpec("5210", "Salaries", AccountType.EXPENSE, AccountSubtype.SALARIES, NormalBalance.DEBIT, "5000", true, "Employee wages and benefits"),
            StarterAccountSpec("5220", "Rent", AccountType.EXPENSE, AccountSubtype.RENT, NormalBalance.DEBIT, "5000", true, "Office and facility lease expense"),
            StarterAccountSpec("5230", "Utilities", AccountType.EXPENSE, AccountSubtype.UTILITIES, NormalBalance.DEBIT, "5000", true, "Electricity, water, and telecom"),
            StarterAccountSpec("5240", "Marketing", AccountType.EXPENSE, AccountSubtype.MARKETING, NormalBalance.DEBIT, "5000", true, "Advertising and promotion"),
            StarterAccountSpec("5250", "Transportation", AccountType.EXPENSE, AccountSubtype.TRANSPORTATION, NormalBalance.DEBIT, "5000", true, "Freight, fuel, and local transit"),
            StarterAccountSpec("5260", "Depreciation", AccountType.EXPENSE, AccountSubtype.DEPRECIATION, NormalBalance.DEBIT, "5000", true, "Periodic fixed asset depreciation"),
            StarterAccountSpec("5270", "General Expenses", AccountType.EXPENSE, AccountSubtype.GENERAL_EXPENSES, NormalBalance.DEBIT, "5000", true, "General administrative expenses"),
        )
    }
}
