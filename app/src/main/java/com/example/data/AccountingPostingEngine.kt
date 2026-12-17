package com.example.data

import android.database.sqlite.SQLiteConstraintException
import androidx.room.withTransaction
import com.example.core.database.AccountantDatabase
import com.example.core.database.dao.AccountingAuditAndClosureDao
import com.example.core.database.dao.AccountingPeriodDao
import com.example.core.database.dao.ChartOfAccountDao
import com.example.core.database.dao.CompanyDao
import com.example.core.database.dao.JournalDao
import com.example.core.database.entity.AccountingAuditRecordEntity
import com.example.core.database.entity.AccountingPeriodClosureEntity
import com.example.core.database.entity.JournalEntryEntity
import com.example.core.database.entity.JournalLineEntity
import com.example.core.database.entity.JournalReversalLinkEntity
import com.example.core.database.entity.JournalSequenceEntity
import com.example.core.model.AccountingPeriodStatus
import com.example.core.model.AccountingValidator
import com.example.core.model.CalendarDay
import com.example.core.model.JournalDraft
import com.example.core.model.JournalEntryWithLines
import com.example.core.model.JournalLineDraft
import com.example.core.model.JournalSourceType
import com.example.core.model.JournalStatus
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.UUID

/**
 * Single authoritative transactional engine for:
 * - Atomic journal posting & company-specific sequential entry numbering
 * - Traceable debit/credit journal reversals with one-to-one unique links
 * - Accounting period closing and explicit owner reopening
 *
 * Protected by an in-process [postingMutex] plus SQLite transaction/constraint guards.
 */
class AccountingPostingEngine(
    private val database: AccountantDatabase,
    private val companyDao: CompanyDao,
    private val periodDao: AccountingPeriodDao,
    private val chartDao: ChartOfAccountDao,
    private val journalDao: JournalDao,
    private val accountingAuditDao: AccountingAuditAndClosureDao,
    private val auditRepository: AuditRepository,
) {
    private val postingMutex = Mutex()

    suspend fun postDraftJournal(
        companyId: String,
        journalId: String,
        beforeCommitHook: suspend () -> Unit = {},
    ): AccountingOpResult<JournalEntryWithLines> {
        return postingMutex.withLock {
            try {
                var postedResult: JournalEntryWithLines? = null

                database.withTransaction {
                    val existingRow = journalDao.getEntryForCompany(journalId, companyId)
                        ?: throw AccountingEngineAbort("Journal entry not found in this company workspace.")

                    if (existingRow.entry.status != JournalStatus.DRAFT.name) {
                        throw AccountingEngineAbort(
                            "Journal is already ${existingRow.entry.status} and cannot be posted again.",
                        )
                    }

                    val workspaceRow = companyDao.getCompanyWithSettings(companyId)
                        ?: throw AccountingEngineAbort("Company workspace not found.")
                    val company = workspaceRow.company.toDomain()
                    val decimalPrecision = workspaceRow.settings?.decimalPrecision ?: 2

                    val period = periodDao.getForCompany(existingRow.entry.accountingPeriodId, companyId)?.toDomain()
                        ?: throw AccountingEngineAbort("Accounting period does not belong to this company.")

                    val accountsMap = chartDao.listForCompany(companyId)
                        .map { it.toDomain() }
                        .associateBy { it.id }

                    val draftFromDb = JournalDraft(
                        journalId = existingRow.entry.id,
                        accountingPeriodId = existingRow.entry.accountingPeriodId,
                        entryDateIso = CalendarDay(existingRow.entry.entryDateEpochDay).formatIso(),
                        description = existingRow.entry.description,
                        reference = existingRow.entry.reference.orEmpty(),
                        sourceType = JournalSourceType.fromStorage(existingRow.entry.sourceType),
                        lines = existingRow.lines.sortedBy { it.lineOrder }.map { line ->
                            JournalLineDraft(
                                accountId = line.accountId,
                                description = line.description.orEmpty(),
                                debitText = line.debitAmount,
                                creditText = line.creditAmount,
                                currencyCode = line.currencyCode,
                                exchangeRateText = line.exchangeRate,
                            )
                        },
                    )

                    val (prepared, validationError) = AccountingValidator.validateJournal(
                        draft = draftFromDb,
                        company = company,
                        period = period,
                        accountsById = accountsMap,
                        decimalPrecision = decimalPrecision,
                        requireBalanced = true,
                    )
                    if (validationError != null || prepared == null) {
                        throw AccountingEngineAbort(validationError ?: "Journal validation failed.")
                    }

                    val now = System.currentTimeMillis()
                    val entryNumber = allocateNextEntryNumberLocked(companyId, now)

                    val updatedRows = journalDao.markEntryPostedAtomically(
                        journalId = journalId,
                        companyId = companyId,
                        entryNumber = entryNumber,
                        postedAt = now,
                    )
                    if (updatedRows != 1) {
                        throw AccountingEngineAbort("Journal state changed concurrently; duplicate posting prevented.")
                    }

                    accountingAuditDao.insertAccountingAudit(
                        AccountingAuditRecordEntity(
                            companyId = companyId,
                            actor = "OWNER",
                            eventType = "JOURNAL_POSTED",
                            entityType = "JOURNAL_ENTRY",
                            entityId = journalId,
                            periodId = period.id,
                            details = "Posted $entryNumber (${prepared.entryDate.formatIso()}): ${existingRow.entry.description} [${company.baseCurrencyCode} ${prepared.totalBaseDebit.toPlainString()}]",
                            timestampEpochMillis = now,
                        ),
                    )
                    auditRepository.logEvent(
                        action = "JOURNAL_POSTED",
                        entityType = "JOURNAL_ENTRY",
                        entityId = journalId,
                        companyId = companyId,
                        summary = "Posted journal $entryNumber (${company.baseCurrencyCode} ${prepared.totalBaseDebit.toPlainString()})",
                        timestampEpochMillis = now,
                    )

                    beforeCommitHook()

                    postedResult = journalDao.getEntryForCompany(journalId, companyId)?.toDomain()
                        ?: throw AccountingEngineAbort("Failed to reload posted journal entry.")
                }

                val finalEntry = postedResult
                    ?: return@withLock AccountingOpResult.Error("Posting failed unexpectedly.")
                AccountingOpResult.Success(finalEntry)
            } catch (abort: AccountingEngineAbort) {
                AccountingOpResult.Error(abort.message ?: "Journal posting rejected.")
            } catch (e: SQLiteConstraintException) {
                AccountingOpResult.Error("Database constraint blocked posting: ${e.message}")
            }
        }
    }

    suspend fun reversePostedJournal(
        companyId: String,
        originalJournalId: String,
        reversalDateIso: String,
        targetPeriodId: String,
        reason: String,
    ): AccountingOpResult<JournalEntryWithLines> {
        val cleanReason = reason.trim()
        if (cleanReason.length < 3) {
            return AccountingOpResult.Error("Reversal reason must be at least 3 characters.")
        }

        return postingMutex.withLock {
            try {
                var reversalEntryResult: JournalEntryWithLines? = null

                database.withTransaction {
                    val originalRow = journalDao.getEntryForCompany(originalJournalId, companyId)
                        ?: throw AccountingEngineAbort("Original journal not found in this company.")

                    if (originalRow.entry.status == JournalStatus.REVERSED.name ||
                        originalRow.entry.reversedEntryId != null ||
                        journalDao.getReversalLinkForJournal(companyId, originalJournalId) != null
                    ) {
                        throw AccountingEngineAbort("This journal entry has already been reversed.")
                    }
                    if (originalRow.entry.status != JournalStatus.POSTED.name) {
                        throw AccountingEngineAbort("Only POSTED journals can be reversed.")
                    }

                    val workspaceRow = companyDao.getCompanyWithSettings(companyId)
                        ?: throw AccountingEngineAbort("Company workspace not found.")
                    val company = workspaceRow.company.toDomain()
                    if (company.isArchived) {
                        throw AccountingEngineAbort("Restore the archived company before reversing entries.")
                    }
                    val decimalPrecision = workspaceRow.settings?.decimalPrecision ?: 2

                    val targetPeriod = periodDao.getForCompany(targetPeriodId, companyId)?.toDomain()
                        ?: throw AccountingEngineAbort("Selected reversal period does not belong to '${company.displayName}'.")
                    if (targetPeriod.status != AccountingPeriodStatus.OPEN) {
                        throw AccountingEngineAbort("Target period '${targetPeriod.periodName}' is CLOSED.")
                    }

                    val reversalDate = CalendarDay.parseIsoOrNull(reversalDateIso)
                        ?: throw AccountingEngineAbort("Reversal date must use valid YYYY-MM-DD format.")
                    if (reversalDate.epochDay < targetPeriod.startDateEpochDay ||
                        reversalDate.epochDay > targetPeriod.endDateEpochDay
                    ) {
                        throw AccountingEngineAbort("Reversal date falls outside period '${targetPeriod.periodName}'.")
                    }

                    val accountsMap = chartDao.listForCompany(companyId)
                        .map { it.toDomain() }
                        .associateBy { it.id }

                    val reversedLineDrafts = originalRow.lines.sortedBy { it.lineOrder }.map { line ->
                        JournalLineDraft(
                            accountId = line.accountId,
                            description = "Reversal: ${line.description ?: originalRow.entry.description}",
                            debitText = line.creditAmount,
                            creditText = line.debitAmount,
                            currencyCode = line.currencyCode,
                            exchangeRateText = line.exchangeRate,
                        )
                    }

                    val reversalDraft = JournalDraft(
                        accountingPeriodId = targetPeriod.id,
                        entryDateIso = reversalDate.formatIso(),
                        description = "Reversal of ${originalRow.entry.entryNumber ?: originalRow.entry.id}: $cleanReason",
                        reference = originalRow.entry.entryNumber.orEmpty(),
                        sourceType = JournalSourceType.REVERSAL,
                        lines = reversedLineDrafts,
                    )

                    val (prepared, valErr) = AccountingValidator.validateJournal(
                        draft = reversalDraft,
                        company = company,
                        period = targetPeriod,
                        accountsById = accountsMap,
                        decimalPrecision = decimalPrecision,
                        requireBalanced = true,
                    )
                    if (valErr != null || prepared == null) {
                        throw AccountingEngineAbort(valErr ?: "Reversal validation failed.")
                    }

                    val now = System.currentTimeMillis()
                    val reversalId = UUID.randomUUID().toString()
                    val reversalNumber = allocateNextEntryNumberLocked(companyId, now)

                    val reversalEntity = JournalEntryEntity(
                        id = reversalId,
                        companyId = companyId,
                        accountingPeriodId = targetPeriod.id,
                        entryNumber = reversalNumber,
                        entryDateEpochDay = reversalDate.epochDay,
                        description = reversalDraft.description,
                        reference = originalRow.entry.entryNumber,
                        status = JournalStatus.POSTED.name,
                        sourceType = JournalSourceType.REVERSAL.name,
                        sourceId = originalJournalId,
                        createdBy = "OWNER",
                        createdAtEpochMillis = now,
                        updatedAtEpochMillis = now,
                        postedAtEpochMillis = now,
                        reversedEntryId = originalJournalId,
                    )

                    val reversalLineEntities = prepared.lines.map { line ->
                        JournalLineEntity(
                            id = UUID.randomUUID().toString(),
                            journalEntryId = reversalId,
                            companyId = companyId,
                            accountId = line.accountId,
                            description = line.description,
                            debitAmount = line.debitAmount.toPlainString(),
                            creditAmount = line.creditAmount.toPlainString(),
                            currencyCode = line.currencyCode,
                            exchangeRate = line.exchangeRate.toPlainString(),
                            baseCurrencyDebit = line.baseCurrencyDebit.toPlainString(),
                            baseCurrencyCredit = line.baseCurrencyCredit.toPlainString(),
                            lineOrder = line.lineOrder,
                        )
                    }

                    journalDao.insertEntry(reversalEntity)
                    journalDao.insertLines(reversalLineEntities)

                    val markedOriginal = journalDao.markEntryReversedAtomically(
                        originalJournalId = originalJournalId,
                        companyId = companyId,
                        reversalJournalId = reversalId,
                        updatedAt = now,
                    )
                    if (markedOriginal != 1) {
                        throw AccountingEngineAbort("Original journal could not be marked reversed.")
                    }

                    journalDao.insertReversalLink(
                        JournalReversalLinkEntity(
                            id = UUID.randomUUID().toString(),
                            companyId = companyId,
                            originalJournalId = originalJournalId,
                            reversalJournalId = reversalId,
                            reason = cleanReason,
                            createdBy = "OWNER",
                            createdAtEpochMillis = now,
                        ),
                    )

                    accountingAuditDao.insertAccountingAudit(
                        AccountingAuditRecordEntity(
                            companyId = companyId,
                            actor = "OWNER",
                            eventType = "JOURNAL_REVERSED",
                            entityType = "JOURNAL_ENTRY",
                            entityId = originalJournalId,
                            periodId = targetPeriod.id,
                            details = "Reversed ${originalRow.entry.entryNumber} via $reversalNumber: $cleanReason",
                            timestampEpochMillis = now,
                        ),
                    )
                    auditRepository.logEvent(
                        action = "JOURNAL_REVERSED",
                        entityType = "JOURNAL_ENTRY",
                        entityId = originalJournalId,
                        companyId = companyId,
                        summary = "Reversed ${originalRow.entry.entryNumber} with $reversalNumber ($cleanReason)",
                        timestampEpochMillis = now,
                    )

                    reversalEntryResult = journalDao.getEntryForCompany(reversalId, companyId)?.toDomain()
                }

                val finalEntry = reversalEntryResult
                    ?: return@withLock AccountingOpResult.Error("Reversal failed unexpectedly.")
                AccountingOpResult.Success(finalEntry)
            } catch (abort: AccountingEngineAbort) {
                AccountingOpResult.Error(abort.message ?: "Reversal rejected.")
            } catch (e: SQLiteConstraintException) {
                AccountingOpResult.Error("Duplicate reversal prevented by database constraint: ${e.message}")
            }
        }
    }

    suspend fun closePeriod(
        companyId: String,
        periodId: String,
        closingDateIso: String,
        notes: String? = null,
    ): AccountingOpResult<Unit> {
        if (!postingMutex.tryLock()) {
            return AccountingOpResult.Error("A journal posting operation is currently in progress. Wait before closing the period.")
        }
        return try {
            val closingDate = CalendarDay.parseIsoOrNull(closingDateIso)
                ?: return AccountingOpResult.Error("Closing date must use valid YYYY-MM-DD format.")

            database.withTransaction {
                val company = companyDao.getCompanyWithSettings(companyId)?.company
                    ?: throw AccountingEngineAbort("Company workspace not found.")
                if (company.isArchived) {
                    throw AccountingEngineAbort("Cannot close periods on an archived company.")
                }

                val period = periodDao.getForCompany(periodId, companyId)
                    ?: throw AccountingEngineAbort("Accounting period does not belong to '${company.displayName}'.")
                if (period.status == AccountingPeriodStatus.CLOSED.name) {
                    throw AccountingEngineAbort("Period '${period.periodName}' is already closed.")
                }

                val draftCount = journalDao.countDraftsInPeriod(companyId, periodId)
                if (draftCount > 0) {
                    throw AccountingEngineAbort(
                        "Period '${period.periodName}' has $draftCount unresolved draft journal(s). Post or delete drafts before closing.",
                    )
                }

                val postedInPeriod = journalDao.listPostedEntriesInPeriod(companyId, periodId)
                postedInPeriod.forEach { row ->
                    if (row.lines.size < 2) {
                        throw AccountingEngineAbort("Journal ${row.entry.entryNumber ?: row.entry.id} has fewer than 2 lines.")
                    }
                    val totalDebit = row.lines.fold(BigDecimal.ZERO) { acc, l ->
                        acc.add(l.baseCurrencyDebit.toBigDecimalOrNull() ?: BigDecimal.ZERO)
                    }
                    val totalCredit = row.lines.fold(BigDecimal.ZERO) { acc, l ->
                        acc.add(l.baseCurrencyCredit.toBigDecimalOrNull() ?: BigDecimal.ZERO)
                    }
                    if (totalDebit.compareTo(totalCredit) != 0) {
                        throw AccountingEngineAbort(
                            "Posted journal ${row.entry.entryNumber ?: row.entry.id} fails balance check.",
                        )
                    }
                }

                val now = System.currentTimeMillis()
                val updatedRows = periodDao.updateStatusForCompany(
                    periodId = periodId,
                    companyId = companyId,
                    status = AccountingPeriodStatus.CLOSED.name,
                    updatedAt = now,
                )
                if (updatedRows != 1) {
                    throw AccountingEngineAbort("Could not update accounting period status.")
                }

                accountingAuditDao.insertPeriodClosure(
                    AccountingPeriodClosureEntity(
                        id = UUID.randomUUID().toString(),
                        companyId = companyId,
                        accountingPeriodId = periodId,
                        action = "CLOSED",
                        closingDateEpochDay = closingDate.epochDay,
                        performedBy = "OWNER",
                        reason = notes?.trim()?.takeIf { it.isNotEmpty() },
                        performedAtEpochMillis = now,
                    ),
                )
                accountingAuditDao.insertAccountingAudit(
                    AccountingAuditRecordEntity(
                        companyId = companyId,
                        actor = "OWNER",
                        eventType = "PERIOD_CLOSED",
                        entityType = "ACCOUNTING_PERIOD",
                        entityId = periodId,
                        periodId = periodId,
                        details = "Closed period '${period.periodName}' as of ${closingDate.formatIso()} (${postedInPeriod.size} posted entries validated)",
                        timestampEpochMillis = now,
                    ),
                )
                auditRepository.logEvent(
                    action = "ACCOUNTING_PERIOD_CLOSED",
                    entityType = "ACCOUNTING_PERIOD",
                    entityId = periodId,
                    companyId = companyId,
                    summary = "Closed accounting period '${period.periodName}' (${closingDate.formatIso()})",
                    timestampEpochMillis = now,
                )
            }
            AccountingOpResult.Success(Unit)
        } catch (abort: AccountingEngineAbort) {
            AccountingOpResult.Error(abort.message ?: "Period closing rejected.")
        } finally {
            postingMutex.unlock()
        }
    }

    suspend fun reopenPeriod(
        companyId: String,
        periodId: String,
        reason: String,
    ): AccountingOpResult<Unit> {
        val cleanReason = reason.trim()
        if (cleanReason.length < 3) {
            return AccountingOpResult.Error("Reopening an accounting period requires a documented reason (at least 3 characters).")
        }

        return postingMutex.withLock {
            try {
                database.withTransaction {
                    val company = companyDao.getCompanyWithSettings(companyId)?.company
                        ?: throw AccountingEngineAbort("Company workspace not found.")
                    if (company.isArchived) {
                        throw AccountingEngineAbort("Restore the archived company before reopening its periods.")
                    }
                    val period = periodDao.getForCompany(periodId, companyId)
                        ?: throw AccountingEngineAbort("Accounting period does not belong to '${company.displayName}'.")
                    if (period.status != AccountingPeriodStatus.CLOSED.name) {
                        throw AccountingEngineAbort("Period '${period.periodName}' is already open.")
                    }

                    val now = System.currentTimeMillis()
                    val updatedRows = periodDao.updateStatusForCompany(
                        periodId = periodId,
                        companyId = companyId,
                        status = AccountingPeriodStatus.OPEN.name,
                        updatedAt = now,
                    )
                    if (updatedRows != 1) {
                        throw AccountingEngineAbort("Could not reopen accounting period.")
                    }

                    accountingAuditDao.insertPeriodClosure(
                        AccountingPeriodClosureEntity(
                            id = UUID.randomUUID().toString(),
                            companyId = companyId,
                            accountingPeriodId = periodId,
                            action = "REOPENED",
                            closingDateEpochDay = period.endDateEpochDay,
                            performedBy = "OWNER",
                            reason = cleanReason,
                            performedAtEpochMillis = now,
                        ),
                    )
                    accountingAuditDao.insertAccountingAudit(
                        AccountingAuditRecordEntity(
                            companyId = companyId,
                            actor = "OWNER",
                            eventType = "PERIOD_REOPENED",
                            entityType = "ACCOUNTING_PERIOD",
                            entityId = periodId,
                            periodId = periodId,
                            details = "Reopened period '${period.periodName}': $cleanReason",
                            timestampEpochMillis = now,
                        ),
                    )
                    auditRepository.logEvent(
                        action = "ACCOUNTING_PERIOD_REOPENED",
                        entityType = "ACCOUNTING_PERIOD",
                        entityId = periodId,
                        companyId = companyId,
                        summary = "Reopened accounting period '${period.periodName}': $cleanReason",
                        timestampEpochMillis = now,
                    )
                }
                AccountingOpResult.Success(Unit)
            } catch (abort: AccountingEngineAbort) {
                AccountingOpResult.Error(abort.message ?: "Period reopen rejected.")
            }
        }
    }

    private suspend fun allocateNextEntryNumberLocked(companyId: String, nowEpochMillis: Long): String {
        val current = journalDao.getSequenceForCompany(companyId)
        val assignedNumber = current?.nextNumber ?: 1L
        journalDao.upsertSequence(
            JournalSequenceEntity(
                companyId = companyId,
                nextNumber = assignedNumber + 1L,
                updatedAtEpochMillis = nowEpochMillis,
            ),
        )
        return "JE-${assignedNumber.toString().padStart(6, '0')}"
    }

    private class AccountingEngineAbort(message: String) : RuntimeException(message)
}
