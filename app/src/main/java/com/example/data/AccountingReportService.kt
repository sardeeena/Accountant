package com.example.data

import com.example.core.database.dao.AccountingPeriodDao
import com.example.core.database.dao.ChartOfAccountDao
import com.example.core.database.dao.CompanyDao
import com.example.core.database.dao.JournalDao
import com.example.core.database.dao.PostedLedgerLineTuple
import com.example.core.model.AccountType
import com.example.core.model.ChartOfAccount
import com.example.core.model.GeneralLedgerReport
import com.example.core.model.GeneralLedgerRow
import com.example.core.model.JournalStatus
import com.example.core.model.LedgerStatusFilter
import com.example.core.model.NormalBalance
import com.example.core.model.TrialBalanceReport
import com.example.core.model.TrialBalanceRow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.math.BigDecimal
import java.math.RoundingMode

data class DashboardAccountingSummary(
    val baseCurrencyCode: String = "EGP",
    val decimalPrecision: Int = 2,
    val postedEntryCount: Int = 0,
    val totalRevenue: BigDecimal? = null,
    val totalExpenses: BigDecimal? = null,
    val netProfit: BigDecimal? = null,
    val cashAndBankBalance: BigDecimal? = null,
) {
    val hasPostedEntries: Boolean get() = postedEntryCount > 0
}

class AccountingReportService(
    private val companyDao: CompanyDao,
    private val periodDao: AccountingPeriodDao,
    private val chartDao: ChartOfAccountDao,
    private val journalDao: JournalDao,
) {
    fun observeDashboardSummary(companyId: String): Flow<DashboardAccountingSummary> =
        combine(
            companyDao.observeCompanyWithSettings(companyId),
            chartDao.observeForCompany(companyId),
            journalDao.observePostedEntryCount(companyId),
            journalDao.observePostedLedgerLines(companyId),
        ) { workspace, accountEntities, postedCount, lines ->
            val currency = workspace?.company?.baseCurrencyCode ?: "EGP"
            val precision = workspace?.settings?.decimalPrecision ?: 2
            if (postedCount == 0) {
                return@combine DashboardAccountingSummary(
                    baseCurrencyCode = currency,
                    decimalPrecision = precision,
                    postedEntryCount = 0,
                )
            }
            val accountsById = accountEntities.associateBy { it.id }
            var revenue = BigDecimal.ZERO
            var expense = BigDecimal.ZERO
            var cashBank = BigDecimal.ZERO

            lines.forEach { line ->
                val debit = line.baseCurrencyDebit.toBigDecimalOrNull() ?: BigDecimal.ZERO
                val credit = line.baseCurrencyCredit.toBigDecimalOrNull() ?: BigDecimal.ZERO
                val account = accountsById[line.accountId]
                when (AccountType.fromStorage(line.accountType)) {
                    AccountType.REVENUE -> revenue = revenue.add(credit).subtract(debit)
                    AccountType.EXPENSE -> expense = expense.add(debit).subtract(credit)
                    AccountType.ASSET -> {
                        val subtype = account?.accountSubtype
                        if (subtype == "CASH" || subtype == "BANK") {
                            cashBank = cashBank.add(debit).subtract(credit)
                        }
                    }
                    else -> Unit
                }
            }

            DashboardAccountingSummary(
                baseCurrencyCode = currency,
                decimalPrecision = precision,
                postedEntryCount = postedCount,
                totalRevenue = revenue.setScale(precision, RoundingMode.HALF_UP),
                totalExpenses = expense.setScale(precision, RoundingMode.HALF_UP),
                netProfit = revenue.subtract(expense).setScale(precision, RoundingMode.HALF_UP),
                cashAndBankBalance = cashBank.setScale(precision, RoundingMode.HALF_UP),
            )
        }

    fun observeGeneralLedger(
        companyId: String,
        accountId: String? = null,
        startDateEpochDay: Long? = null,
        endDateEpochDay: Long? = null,
        periodId: String? = null,
        statusFilter: LedgerStatusFilter = LedgerStatusFilter.ALL_OFFICIAL,
        limit: Int = Int.MAX_VALUE,
        offset: Int = 0,
    ): Flow<GeneralLedgerReport> =
        combine(
            companyDao.observeCompanyWithSettings(companyId),
            chartDao.observeForCompany(companyId),
            journalDao.observePostedLedgerLines(companyId),
        ) { _, _, _ ->
            generateGeneralLedger(
                companyId = companyId,
                accountId = accountId,
                startDateEpochDay = startDateEpochDay,
                endDateEpochDay = endDateEpochDay,
                periodId = periodId,
                statusFilter = statusFilter,
                limit = limit,
                offset = offset,
            )
        }

    suspend fun generateGeneralLedger(
        companyId: String,
        accountId: String? = null,
        startDateEpochDay: Long? = null,
        endDateEpochDay: Long? = null,
        periodId: String? = null,
        statusFilter: LedgerStatusFilter = LedgerStatusFilter.ALL_OFFICIAL,
        limit: Int = Int.MAX_VALUE,
        offset: Int = 0,
    ): GeneralLedgerReport {
        val workspace = companyDao.getCompanyWithSettings(companyId)
        val currency = workspace?.company?.baseCurrencyCode ?: "EGP"
        val precision = workspace?.settings?.decimalPrecision ?: 2
        val targetAccount = accountId?.let { chartDao.getForCompany(it, companyId)?.toDomain() }
        val period = periodId?.let { periodDao.getForCompany(it, companyId) }

        val effectiveStart = startDateEpochDay ?: period?.startDateEpochDay
        val effectiveEnd = endDateEpochDay ?: period?.endDateEpochDay

        val allLines = journalDao.listPostedLedgerLines(companyId)
            .let { list ->
                if (accountId != null) list.filter { it.accountId == accountId } else list
            }

        var openingBalance = BigDecimal.ZERO.setScale(precision, RoundingMode.HALF_UP)
        val runningPerAccount = mutableMapOf<String, BigDecimal>()

        allLines.forEach { tuple ->
            if (effectiveStart != null && tuple.entryDateEpochDay < effectiveStart) {
                val delta = signedDelta(tuple)
                runningPerAccount[tuple.accountId] =
                    (runningPerAccount[tuple.accountId] ?: BigDecimal.ZERO).add(delta)
                if (targetAccount != null) {
                    openingBalance = openingBalance.add(delta)
                }
            }
        }

        val matchingLines = allLines.filter { tuple ->
            val afterStart = effectiveStart == null || tuple.entryDateEpochDay >= effectiveStart
            val beforeEnd = effectiveEnd == null || tuple.entryDateEpochDay <= effectiveEnd
            val matchesPeriod = periodId == null || tuple.accountingPeriodId == periodId
            val status = JournalStatus.fromStorage(tuple.status)
            val matchesStatus = when (statusFilter) {
                LedgerStatusFilter.ALL_OFFICIAL -> status.affectsOfficialReports
                LedgerStatusFilter.POSTED_ONLY -> status == JournalStatus.POSTED
                LedgerStatusFilter.REVERSED_ONLY -> status == JournalStatus.REVERSED
            }
            afterStart && beforeEnd && matchesPeriod && matchesStatus
        }

        var totalDebit = BigDecimal.ZERO.setScale(precision, RoundingMode.HALF_UP)
        var totalCredit = BigDecimal.ZERO.setScale(precision, RoundingMode.HALF_UP)
        var singleRunning = openingBalance

        val computedRows = matchingLines.map { tuple ->
            val debitBase = (tuple.baseCurrencyDebit.toBigDecimalOrNull() ?: BigDecimal.ZERO)
                .setScale(precision, RoundingMode.HALF_UP)
            val creditBase = (tuple.baseCurrencyCredit.toBigDecimalOrNull() ?: BigDecimal.ZERO)
                .setScale(precision, RoundingMode.HALF_UP)
            totalDebit = totalDebit.add(debitBase)
            totalCredit = totalCredit.add(creditBase)

            val delta = signedDelta(tuple)
            val rowBalance = if (targetAccount != null) {
                singleRunning = singleRunning.add(delta).setScale(precision, RoundingMode.HALF_UP)
                singleRunning
            } else {
                val next = (runningPerAccount[tuple.accountId] ?: BigDecimal.ZERO)
                    .add(delta)
                    .setScale(precision, RoundingMode.HALF_UP)
                runningPerAccount[tuple.accountId] = next
                next
            }

            GeneralLedgerRow(
                lineId = tuple.lineId,
                journalEntryId = tuple.journalEntryId,
                entryNumber = tuple.entryNumber,
                entryDateEpochDay = tuple.entryDateEpochDay,
                accountId = tuple.accountId,
                accountCode = tuple.accountCode,
                accountName = tuple.accountName,
                normalBalance = NormalBalance.fromStorage(tuple.normalBalance),
                entryDescription = tuple.entryDescription,
                lineDescription = tuple.lineDescription,
                reference = tuple.reference,
                status = JournalStatus.fromStorage(tuple.status),
                debitBase = debitBase,
                creditBase = creditBase,
                runningBalance = rowBalance,
                originalCurrencyCode = tuple.currencyCode,
                originalDebit = tuple.debitAmount.toBigDecimalOrNull() ?: BigDecimal.ZERO,
                originalCredit = tuple.creditAmount.toBigDecimalOrNull() ?: BigDecimal.ZERO,
            )
        }

        val safeOffset = offset.coerceAtLeast(0).coerceAtMost(computedRows.size)
        val safeEnd = if (limit == Int.MAX_VALUE) {
            computedRows.size
        } else {
            (safeOffset + limit.coerceAtLeast(0)).coerceAtMost(computedRows.size)
        }
        val pagedRows = computedRows.subList(safeOffset, safeEnd)

        val closingBalance = if (targetAccount != null) {
            singleRunning.setScale(precision, RoundingMode.HALF_UP)
        } else {
            totalDebit.subtract(totalCredit).setScale(precision, RoundingMode.HALF_UP)
        }

        return GeneralLedgerReport(
            companyId = companyId,
            baseCurrencyCode = currency,
            decimalPrecision = precision,
            account = targetAccount,
            openingBalance = openingBalance.setScale(precision, RoundingMode.HALF_UP),
            totalDebit = totalDebit,
            totalCredit = totalCredit,
            closingBalance = closingBalance,
            rows = pagedRows,
        )
    }

    fun observeTrialBalance(
        companyId: String,
        startDateEpochDay: Long? = null,
        endDateEpochDay: Long? = null,
        periodId: String? = null,
        includeZeroAccounts: Boolean = false,
    ): Flow<TrialBalanceReport> =
        combine(
            companyDao.observeCompanyWithSettings(companyId),
            chartDao.observeForCompany(companyId),
            journalDao.observePostedLedgerLines(companyId),
        ) { _, _, _ ->
            generateTrialBalance(
                companyId = companyId,
                startDateEpochDay = startDateEpochDay,
                endDateEpochDay = endDateEpochDay,
                periodId = periodId,
                includeZeroAccounts = includeZeroAccounts,
            )
        }

    suspend fun generateTrialBalance(
        companyId: String,
        startDateEpochDay: Long? = null,
        endDateEpochDay: Long? = null,
        periodId: String? = null,
        includeZeroAccounts: Boolean = false,
    ): TrialBalanceReport {
        val workspace = companyDao.getCompanyWithSettings(companyId)
        val currency = workspace?.company?.baseCurrencyCode ?: "EGP"
        val precision = workspace?.settings?.decimalPrecision ?: 2
        val period = periodId?.let { periodDao.getForCompany(it, companyId) }

        val effectiveStart = startDateEpochDay ?: period?.startDateEpochDay
        val effectiveEnd = endDateEpochDay ?: period?.endDateEpochDay

        val accounts = chartDao.listForCompany(companyId).map { it.toDomain() }
        val lines = journalDao.listPostedLedgerLines(companyId)

        val openingNetByAccount = mutableMapOf<String, BigDecimal>()
        val periodDebitByAccount = mutableMapOf<String, BigDecimal>()
        val periodCreditByAccount = mutableMapOf<String, BigDecimal>()

        lines.forEach { tuple ->
            val debit = tuple.baseCurrencyDebit.toBigDecimalOrNull() ?: BigDecimal.ZERO
            val credit = tuple.baseCurrencyCredit.toBigDecimalOrNull() ?: BigDecimal.ZERO
            val isBeforeStart = effectiveStart != null && tuple.entryDateEpochDay < effectiveStart
            if (isBeforeStart) {
                val prev = openingNetByAccount[tuple.accountId] ?: BigDecimal.ZERO
                openingNetByAccount[tuple.accountId] = prev.add(debit).subtract(credit)
            } else {
                val afterStart = effectiveStart == null || tuple.entryDateEpochDay >= effectiveStart
                val beforeEnd = effectiveEnd == null || tuple.entryDateEpochDay <= effectiveEnd
                val matchesPeriod = periodId == null || tuple.accountingPeriodId == periodId
                if (afterStart && beforeEnd && matchesPeriod) {
                    periodDebitByAccount[tuple.accountId] =
                        (periodDebitByAccount[tuple.accountId] ?: BigDecimal.ZERO).add(debit)
                    periodCreditByAccount[tuple.accountId] =
                        (periodCreditByAccount[tuple.accountId] ?: BigDecimal.ZERO).add(credit)
                }
            }
        }

        val childrenByParent = accounts.groupBy { it.parentAccountId }
        val zero = BigDecimal.ZERO.setScale(precision, RoundingMode.HALF_UP)

        data class LeafTotals(
            val openDr: BigDecimal,
            val openCr: BigDecimal,
            val periodDr: BigDecimal,
            val periodCr: BigDecimal,
            val closeDr: BigDecimal,
            val closeCr: BigDecimal,
        )

        val directTotals = mutableMapOf<String, LeafTotals>()
        accounts.forEach { account ->
            val openNet = (openingNetByAccount[account.id] ?: BigDecimal.ZERO).setScale(precision, RoundingMode.HALF_UP)
            val pDr = (periodDebitByAccount[account.id] ?: BigDecimal.ZERO).setScale(precision, RoundingMode.HALF_UP)
            val pCr = (periodCreditByAccount[account.id] ?: BigDecimal.ZERO).setScale(precision, RoundingMode.HALF_UP)
            val closeNet = openNet.add(pDr).subtract(pCr).setScale(precision, RoundingMode.HALF_UP)

            directTotals[account.id] = LeafTotals(
                openDr = if (openNet > BigDecimal.ZERO) openNet else zero,
                openCr = if (openNet < BigDecimal.ZERO) openNet.abs() else zero,
                periodDr = pDr,
                periodCr = pCr,
                closeDr = if (closeNet > BigDecimal.ZERO) closeNet else zero,
                closeCr = if (closeNet < BigDecimal.ZERO) closeNet.abs() else zero,
            )
        }

        fun aggregateSubtree(accountId: String): LeafTotals {
            val own = directTotals[accountId] ?: LeafTotals(zero, zero, zero, zero, zero, zero)
            val kids = childrenByParent[accountId].orEmpty()
            return kids.fold(own) { acc, child ->
                val sub = aggregateSubtree(child.id)
                LeafTotals(
                    openDr = acc.openDr.add(sub.openDr),
                    openCr = acc.openCr.add(sub.openCr),
                    periodDr = acc.periodDr.add(sub.periodDr),
                    periodCr = acc.periodCr.add(sub.periodCr),
                    closeDr = acc.closeDr.add(sub.closeDr),
                    closeCr = acc.closeCr.add(sub.closeCr),
                )
            }
        }

        fun hasNonZero(t: LeafTotals): Boolean =
            t.openDr.compareTo(BigDecimal.ZERO) != 0 ||
                t.openCr.compareTo(BigDecimal.ZERO) != 0 ||
                t.periodDr.compareTo(BigDecimal.ZERO) != 0 ||
                t.periodCr.compareTo(BigDecimal.ZERO) != 0 ||
                t.closeDr.compareTo(BigDecimal.ZERO) != 0 ||
                t.closeCr.compareTo(BigDecimal.ZERO) != 0

        val orderedRows = mutableListOf<TrialBalanceRow>()
        val visited = mutableSetOf<String>()

        fun appendNode(account: ChartOfAccount, depth: Int) {
            if (!visited.add(account.id)) return
            val children = childrenByParent[account.id].orEmpty().sortedBy { it.accountCode }
            val isGroup = !account.isPostable && children.isNotEmpty()
            val displayTotals = if (isGroup) aggregateSubtree(account.id) else directTotals[account.id]!!

            if (includeZeroAccounts || hasNonZero(displayTotals)) {
                orderedRows += TrialBalanceRow(
                    accountId = account.id,
                    parentAccountId = account.parentAccountId,
                    accountCode = account.accountCode,
                    accountName = account.accountName,
                    accountType = account.accountType,
                    normalBalance = account.normalBalance,
                    depth = depth,
                    isGroupSummary = isGroup,
                    openingDebit = displayTotals.openDr.setScale(precision, RoundingMode.HALF_UP),
                    openingCredit = displayTotals.openCr.setScale(precision, RoundingMode.HALF_UP),
                    periodDebit = displayTotals.periodDr.setScale(precision, RoundingMode.HALF_UP),
                    periodCredit = displayTotals.periodCr.setScale(precision, RoundingMode.HALF_UP),
                    closingDebit = displayTotals.closeDr.setScale(precision, RoundingMode.HALF_UP),
                    closingCredit = displayTotals.closeCr.setScale(precision, RoundingMode.HALF_UP),
                )
            }
            children.forEach { child -> appendNode(child, depth + 1) }
        }

        childrenByParent[null].orEmpty()
            .sortedBy { it.accountCode }
            .forEach { root -> appendNode(root, 0) }

        // Defensive pass for any orphan nodes if parentId was somehow outside root traversal
        accounts.sortedBy { it.accountCode }.forEach { acc ->
            if (!visited.contains(acc.id)) {
                appendNode(acc, 0)
            }
        }

        var grandOpenDr = zero
        var grandOpenCr = zero
        var grandPeriodDr = zero
        var grandPeriodCr = zero
        var grandCloseDr = zero
        var grandCloseCr = zero

        // Sum ONLY non-group rows so parent summary lines never double-count child balances.
        orderedRows.filter { !it.isGroupSummary }.forEach { row ->
            grandOpenDr = grandOpenDr.add(row.openingDebit)
            grandOpenCr = grandOpenCr.add(row.openingCredit)
            grandPeriodDr = grandPeriodDr.add(row.periodDebit)
            grandPeriodCr = grandPeriodCr.add(row.periodCredit)
            grandCloseDr = grandCloseDr.add(row.closingDebit)
            grandCloseCr = grandCloseCr.add(row.closingCredit)
        }

        return TrialBalanceReport(
            companyId = companyId,
            baseCurrencyCode = currency,
            decimalPrecision = precision,
            startDateEpochDay = effectiveStart,
            endDateEpochDay = effectiveEnd,
            periodName = period?.periodName,
            rows = orderedRows,
            totalOpeningDebit = grandOpenDr.setScale(precision, RoundingMode.HALF_UP),
            totalOpeningCredit = grandOpenCr.setScale(precision, RoundingMode.HALF_UP),
            totalPeriodDebit = grandPeriodDr.setScale(precision, RoundingMode.HALF_UP),
            totalPeriodCredit = grandPeriodCr.setScale(precision, RoundingMode.HALF_UP),
            totalClosingDebit = grandCloseDr.setScale(precision, RoundingMode.HALF_UP),
            totalClosingCredit = grandCloseCr.setScale(precision, RoundingMode.HALF_UP),
        )
    }

    private fun signedDelta(tuple: PostedLedgerLineTuple): BigDecimal {
        val debit = tuple.baseCurrencyDebit.toBigDecimalOrNull() ?: BigDecimal.ZERO
        val credit = tuple.baseCurrencyCredit.toBigDecimalOrNull() ?: BigDecimal.ZERO
        return when (NormalBalance.fromStorage(tuple.normalBalance)) {
            NormalBalance.DEBIT -> debit.subtract(credit)
            NormalBalance.CREDIT -> credit.subtract(debit)
        }
    }
}
