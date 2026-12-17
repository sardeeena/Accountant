package com.example.data

import androidx.room.withTransaction
import com.example.core.database.AccountantDatabase
import com.example.core.database.dao.AccountingAuditAndClosureDao
import com.example.core.database.dao.AccountingPeriodDao
import com.example.core.database.dao.ChartOfAccountDao
import com.example.core.database.dao.CompanyDao
import com.example.core.database.dao.JournalDao
import com.example.core.database.entity.AccountingAuditRecordEntity
import com.example.core.database.entity.JournalEntryEntity
import com.example.core.database.entity.JournalLineEntity
import com.example.core.model.AccountingAuditRecord
import com.example.core.model.AccountingPeriodClosure
import com.example.core.model.AccountingValidator
import com.example.core.model.JournalDraft
import com.example.core.model.JournalEntryWithLines
import com.example.core.model.JournalReversalLink
import com.example.core.model.JournalStatus
import com.example.core.model.ValidatedJournalPreparation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class JournalRepository(
    private val database: AccountantDatabase,
    private val companyDao: CompanyDao,
    private val periodDao: AccountingPeriodDao,
    private val chartDao: ChartOfAccountDao,
    private val journalDao: JournalDao,
    private val accountingAuditDao: AccountingAuditAndClosureDao,
    private val auditRepository: AuditRepository,
) {
    fun observeEntries(companyId: String): Flow<List<JournalEntryWithLines>> =
        journalDao.observeEntriesForCompany(companyId).map { list -> list.map { it.toDomain() } }

    fun observeEntry(companyId: String, journalId: String): Flow<JournalEntryWithLines?> =
        journalDao.observeEntryForCompany(journalId, companyId).map { it?.toDomain() }

    fun observeReversalLink(companyId: String, journalId: String): Flow<JournalReversalLink?> =
        journalDao.observeReversalLinkForJournal(companyId, journalId).map { it?.toDomain() }

    fun observePeriodClosures(companyId: String): Flow<List<AccountingPeriodClosure>> =
        accountingAuditDao.observeClosuresForCompany(companyId).map { list -> list.map { it.toDomain() } }

    fun observeAccountingAudit(companyId: String, limit: Int = 100): Flow<List<AccountingAuditRecord>> =
        accountingAuditDao.observeAccountingAuditForCompany(companyId, limit).map { list -> list.map { it.toDomain() } }

    fun observePostedEntryCount(companyId: String): Flow<Int> =
        journalDao.observePostedEntryCount(companyId)

    suspend fun getEntry(companyId: String, journalId: String): JournalEntryWithLines? =
        journalDao.getEntryForCompany(journalId, companyId)?.toDomain()

    suspend fun validateDraft(
        companyId: String,
        draft: JournalDraft,
    ): AccountingOpResult<ValidatedJournalPreparation> {
        val workspaceRow = companyDao.getCompanyWithSettings(companyId)
            ?: return AccountingOpResult.Error("Company workspace not found.")
        val company = workspaceRow.company.toDomain()
        val precision = workspaceRow.settings?.decimalPrecision ?: 2
        val period = periodDao.getForCompany(draft.accountingPeriodId, companyId)?.toDomain()
        val accountsMap = chartDao.listForCompany(companyId).map { it.toDomain() }.associateBy { it.id }

        val (prepared, err) = AccountingValidator.validateJournal(
            draft = draft,
            company = company,
            period = period,
            accountsById = accountsMap,
            decimalPrecision = precision,
            requireBalanced = true,
        )
        return if (err != null || prepared == null) {
            AccountingOpResult.Error(err ?: "Journal validation failed.")
        } else {
            AccountingOpResult.Success(prepared)
        }
    }

    suspend fun saveDraft(
        companyId: String,
        draft: JournalDraft,
        requireBalanced: Boolean = true,
    ): AccountingOpResult<JournalEntryWithLines> {
        val workspaceRow = companyDao.getCompanyWithSettings(companyId)
            ?: return AccountingOpResult.Error("Company workspace not found.")
        val company = workspaceRow.company.toDomain()
        val precision = workspaceRow.settings?.decimalPrecision ?: 2
        val period = periodDao.getForCompany(draft.accountingPeriodId, companyId)?.toDomain()
        val accountsMap = chartDao.listForCompany(companyId).map { it.toDomain() }.associateBy { it.id }

        val existing = draft.journalId?.let { id ->
            val found = journalDao.getEntryForCompany(id, companyId)
                ?: return AccountingOpResult.Error("Journal entry not found in this company workspace.")
            if (found.entry.status != JournalStatus.DRAFT.name) {
                return AccountingOpResult.Error("Posted or reversed journal entries are immutable and cannot be modified.")
            }
            found
        }

        val (prepared, err) = AccountingValidator.validateJournal(
            draft = draft,
            company = company,
            period = period,
            accountsById = accountsMap,
            decimalPrecision = precision,
            requireBalanced = requireBalanced,
        )
        if (err != null || prepared == null) {
            return AccountingOpResult.Error(err ?: "Draft validation failed.")
        }

        val now = System.currentTimeMillis()
        val journalId = existing?.entry?.id ?: UUID.randomUUID().toString()
        val isNew = existing == null

        val entryEntity = JournalEntryEntity(
            id = journalId,
            companyId = companyId,
            accountingPeriodId = draft.accountingPeriodId,
            entryNumber = null,
            entryDateEpochDay = prepared.entryDate.epochDay,
            description = draft.description.trim(),
            reference = draft.reference.trim().takeIf { it.isNotEmpty() },
            status = JournalStatus.DRAFT.name,
            sourceType = draft.sourceType.name,
            sourceId = null,
            createdBy = "OWNER",
            createdAtEpochMillis = existing?.entry?.createdAtEpochMillis ?: now,
            updatedAtEpochMillis = now,
            postedAtEpochMillis = null,
            reversedEntryId = null,
        )

        val lineEntities = prepared.lines.map { line ->
            JournalLineEntity(
                id = UUID.randomUUID().toString(),
                journalEntryId = journalId,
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

        var savedOk = false
        database.withTransaction {
            savedOk = journalDao.replaceDraftEntryAndLines(
                entry = entryEntity,
                lines = lineEntities,
                isNew = isNew,
            )
            if (savedOk) {
                accountingAuditDao.insertAccountingAudit(
                    AccountingAuditRecordEntity(
                        companyId = companyId,
                        actor = "OWNER",
                        eventType = if (isNew) "JOURNAL_DRAFT_CREATED" else "JOURNAL_DRAFT_UPDATED",
                        entityType = "JOURNAL_ENTRY",
                        entityId = journalId,
                        periodId = draft.accountingPeriodId,
                        details = "${if (isNew) "Created" else "Updated"} draft (${prepared.entryDate.formatIso()}): ${entryEntity.description}",
                        timestampEpochMillis = now,
                    ),
                )
            }
        }

        if (!savedOk) {
            return AccountingOpResult.Error("Draft could not be updated because its status is no longer DRAFT.")
        }

        val reloaded = journalDao.getEntryForCompany(journalId, companyId)?.toDomain()
            ?: return AccountingOpResult.Error("Failed to load saved draft.")
        return AccountingOpResult.Success(reloaded)
    }

    suspend fun deleteDraft(
        companyId: String,
        journalId: String,
    ): AccountingOpResult<Unit> {
        val existing = journalDao.getEntryForCompany(journalId, companyId)
            ?: return AccountingOpResult.Error("Journal entry not found in this company workspace.")
        if (existing.entry.status != JournalStatus.DRAFT.name) {
            return AccountingOpResult.Error("Posted or reversed journal entries cannot be deleted. Create a reversal entry instead.")
        }
        val now = System.currentTimeMillis()
        var deleted = false
        database.withTransaction {
            deleted = journalDao.deleteDraftWithLines(journalId, companyId)
            if (deleted) {
                accountingAuditDao.insertAccountingAudit(
                    AccountingAuditRecordEntity(
                        companyId = companyId,
                        actor = "OWNER",
                        eventType = "JOURNAL_DRAFT_DELETED",
                        entityType = "JOURNAL_ENTRY",
                        entityId = journalId,
                        periodId = existing.entry.accountingPeriodId,
                        details = "Deleted draft journal: ${existing.entry.description}",
                        timestampEpochMillis = now,
                    ),
                )
                auditRepository.logEvent(
                    action = "JOURNAL_DRAFT_DELETED",
                    entityType = "JOURNAL_ENTRY",
                    entityId = journalId,
                    companyId = companyId,
                    summary = "Deleted draft journal '${existing.entry.description}'",
                    timestampEpochMillis = now,
                )
            }
        }
        return if (deleted) {
            AccountingOpResult.Success(Unit)
        } else {
            AccountingOpResult.Error("Could not delete draft journal (status may have changed).")
        }
    }
}
