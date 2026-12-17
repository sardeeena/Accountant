package com.example.core.database.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Update
import com.example.core.database.entity.JournalEntryEntity
import com.example.core.database.entity.JournalLineEntity
import com.example.core.database.entity.JournalReversalLinkEntity
import com.example.core.database.entity.JournalSequenceEntity
import kotlinx.coroutines.flow.Flow

data class JournalEntryWithLinesRow(
    @Embedded val entry: JournalEntryEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "journal_entry_id",
    )
    val lines: List<JournalLineEntity>,
)

data class PostedLedgerLineTuple(
    val lineId: String,
    val journalEntryId: String,
    val companyId: String,
    val accountingPeriodId: String,
    val entryNumber: String,
    val entryDateEpochDay: Long,
    val entryDescription: String,
    val reference: String?,
    val status: String,
    val sourceType: String,
    val postedAtEpochMillis: Long,
    val accountId: String,
    val accountCode: String,
    val accountName: String,
    val accountType: String,
    val normalBalance: String,
    val lineDescription: String?,
    val debitAmount: String,
    val creditAmount: String,
    val currencyCode: String,
    val exchangeRate: String,
    val baseCurrencyDebit: String,
    val baseCurrencyCredit: String,
    val lineOrder: Int,
)

@Dao
interface JournalDao {

    @Transaction
    @Query(
        """
        SELECT * FROM journal_entries
        WHERE company_id = :companyId
        ORDER BY entry_date_epoch_day DESC, created_at_epoch_millis DESC
        """,
    )
    fun observeEntriesForCompany(companyId: String): Flow<List<JournalEntryWithLinesRow>>

    @Transaction
    @Query(
        """
        SELECT * FROM journal_entries
        WHERE company_id = :companyId
        ORDER BY entry_date_epoch_day DESC, created_at_epoch_millis DESC
        """,
    )
    suspend fun listEntriesForCompany(companyId: String): List<JournalEntryWithLinesRow>

    @Transaction
    @Query(
        """
        SELECT * FROM journal_entries
        WHERE id = :journalId AND company_id = :companyId
        LIMIT 1
        """,
    )
    fun observeEntryForCompany(journalId: String, companyId: String): Flow<JournalEntryWithLinesRow?>

    @Transaction
    @Query(
        """
        SELECT * FROM journal_entries
        WHERE id = :journalId AND company_id = :companyId
        LIMIT 1
        """,
    )
    suspend fun getEntryForCompany(journalId: String, companyId: String): JournalEntryWithLinesRow?

    @Query(
        """
        SELECT * FROM journal_reversal_links
        WHERE company_id = :companyId
          AND (original_journal_id = :journalId OR reversal_journal_id = :journalId)
        LIMIT 1
        """,
    )
    suspend fun getReversalLinkForJournal(
        companyId: String,
        journalId: String,
    ): JournalReversalLinkEntity?

    @Query(
        """
        SELECT * FROM journal_reversal_links
        WHERE company_id = :companyId
          AND (original_journal_id = :journalId OR reversal_journal_id = :journalId)
        LIMIT 1
        """,
    )
    fun observeReversalLinkForJournal(
        companyId: String,
        journalId: String,
    ): Flow<JournalReversalLinkEntity?>

    @Query("SELECT COUNT(*) FROM journal_lines WHERE account_id = :accountId AND company_id = :companyId")
    suspend fun countLinesForAccount(companyId: String, accountId: String): Int

    @Query(
        """
        SELECT COUNT(*) FROM journal_lines jl
        INNER JOIN journal_entries je ON je.id = jl.journal_entry_id
        WHERE jl.company_id = :companyId
          AND jl.account_id = :accountId
          AND je.status = 'DRAFT'
        """,
    )
    suspend fun countDraftLinesForAccount(companyId: String, accountId: String): Int

    @Query(
        """
        SELECT COUNT(*) FROM journal_lines jl
        INNER JOIN journal_entries je ON je.id = jl.journal_entry_id
        INNER JOIN accounting_periods ap ON ap.id = je.accounting_period_id
        WHERE jl.company_id = :companyId
          AND jl.account_id = :accountId
          AND je.status IN ('POSTED', 'REVERSED')
          AND ap.status = 'OPEN'
        """,
    )
    suspend fun countPostedLinesInOpenPeriodsForAccount(companyId: String, accountId: String): Int

    @Query(
        """
        SELECT COUNT(*) FROM journal_entries
        WHERE company_id = :companyId
          AND accounting_period_id = :periodId
          AND status = 'DRAFT'
        """,
    )
    suspend fun countDraftsInPeriod(companyId: String, periodId: String): Int

    @Query(
        """
        SELECT COUNT(*) FROM journal_entries
        WHERE company_id = :companyId
          AND status IN ('POSTED', 'REVERSED')
        """,
    )
    fun observePostedEntryCount(companyId: String): Flow<Int>

    @Transaction
    @Query(
        """
        SELECT * FROM journal_entries
        WHERE company_id = :companyId
          AND accounting_period_id = :periodId
          AND status IN ('POSTED', 'REVERSED')
        """,
    )
    suspend fun listPostedEntriesInPeriod(
        companyId: String,
        periodId: String,
    ): List<JournalEntryWithLinesRow>

    @Query(
        """
        SELECT
            jl.id AS lineId,
            je.id AS journalEntryId,
            je.company_id AS companyId,
            je.accounting_period_id AS accountingPeriodId,
            COALESCE(je.entry_number, '') AS entryNumber,
            je.entry_date_epoch_day AS entryDateEpochDay,
            je.description AS entryDescription,
            je.reference AS reference,
            je.status AS status,
            je.source_type AS sourceType,
            COALESCE(je.posted_at_epoch_millis, je.updated_at_epoch_millis) AS postedAtEpochMillis,
            coa.id AS accountId,
            coa.account_code AS accountCode,
            coa.account_name AS accountName,
            coa.account_type AS accountType,
            coa.normal_balance AS normalBalance,
            jl.description AS lineDescription,
            jl.debit_amount AS debitAmount,
            jl.credit_amount AS creditAmount,
            jl.currency_code AS currencyCode,
            jl.exchange_rate AS exchangeRate,
            jl.base_currency_debit AS baseCurrencyDebit,
            jl.base_currency_credit AS baseCurrencyCredit,
            jl.line_order AS lineOrder
        FROM journal_lines jl
        INNER JOIN journal_entries je ON je.id = jl.journal_entry_id
        INNER JOIN chart_of_accounts coa ON coa.id = jl.account_id
        WHERE je.company_id = :companyId
          AND jl.company_id = :companyId
          AND coa.company_id = :companyId
          AND je.status IN ('POSTED', 'REVERSED')
          AND je.entry_number IS NOT NULL
        ORDER BY je.entry_date_epoch_day ASC,
                 je.posted_at_epoch_millis ASC,
                 je.entry_number ASC,
                 jl.line_order ASC
        """,
    )
    suspend fun listPostedLedgerLines(companyId: String): List<PostedLedgerLineTuple>

    @Query(
        """
        SELECT
            jl.id AS lineId,
            je.id AS journalEntryId,
            je.company_id AS companyId,
            je.accounting_period_id AS accountingPeriodId,
            COALESCE(je.entry_number, '') AS entryNumber,
            je.entry_date_epoch_day AS entryDateEpochDay,
            je.description AS entryDescription,
            je.reference AS reference,
            je.status AS status,
            je.source_type AS sourceType,
            COALESCE(je.posted_at_epoch_millis, je.updated_at_epoch_millis) AS postedAtEpochMillis,
            coa.id AS accountId,
            coa.account_code AS accountCode,
            coa.account_name AS accountName,
            coa.account_type AS accountType,
            coa.normal_balance AS normalBalance,
            jl.description AS lineDescription,
            jl.debit_amount AS debitAmount,
            jl.credit_amount AS creditAmount,
            jl.currency_code AS currencyCode,
            jl.exchange_rate AS exchangeRate,
            jl.base_currency_debit AS baseCurrencyDebit,
            jl.base_currency_credit AS baseCurrencyCredit,
            jl.line_order AS lineOrder
        FROM journal_lines jl
        INNER JOIN journal_entries je ON je.id = jl.journal_entry_id
        INNER JOIN chart_of_accounts coa ON coa.id = jl.account_id
        WHERE je.company_id = :companyId
          AND jl.company_id = :companyId
          AND coa.company_id = :companyId
          AND je.status IN ('POSTED', 'REVERSED')
          AND je.entry_number IS NOT NULL
        ORDER BY je.entry_date_epoch_day ASC,
                 je.posted_at_epoch_millis ASC,
                 je.entry_number ASC,
                 jl.line_order ASC
        """,
    )
    fun observePostedLedgerLines(companyId: String): Flow<List<PostedLedgerLineTuple>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertEntry(entry: JournalEntryEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertLines(lines: List<JournalLineEntity>)

    @Query(
        """
        UPDATE journal_entries
        SET accounting_period_id = :periodId,
            entry_date_epoch_day = :entryDateEpochDay,
            description = :description,
            reference = :reference,
            updated_at_epoch_millis = :updatedAt
        WHERE id = :journalId
          AND company_id = :companyId
          AND status = 'DRAFT'
        """,
    )
    suspend fun updateDraftEntryIfStillDraft(
        journalId: String,
        companyId: String,
        periodId: String,
        entryDateEpochDay: Long,
        description: String,
        reference: String?,
        updatedAt: Long,
    ): Int

    @Query(
        """
        DELETE FROM journal_lines
        WHERE journal_entry_id = :journalId
          AND company_id = :companyId
          AND EXISTS (
              SELECT 1 FROM journal_entries
              WHERE id = :journalId AND company_id = :companyId AND status = 'DRAFT'
          )
        """,
    )
    suspend fun deleteLinesOfDraftEntry(journalId: String, companyId: String): Int

    @Query(
        """
        DELETE FROM journal_entries
        WHERE id = :journalId AND company_id = :companyId AND status = 'DRAFT'
        """,
    )
    suspend fun deleteDraftEntry(journalId: String, companyId: String): Int

    @Query("SELECT * FROM journal_sequences WHERE company_id = :companyId LIMIT 1")
    suspend fun getSequenceForCompany(companyId: String): JournalSequenceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSequence(sequence: JournalSequenceEntity)

    @Query(
        """
        UPDATE journal_entries
        SET status = 'POSTED',
            entry_number = :entryNumber,
            posted_at_epoch_millis = :postedAt,
            updated_at_epoch_millis = :postedAt
        WHERE id = :journalId
          AND company_id = :companyId
          AND status = 'DRAFT'
        """,
    )
    suspend fun markEntryPostedAtomically(
        journalId: String,
        companyId: String,
        entryNumber: String,
        postedAt: Long,
    ): Int

    @Query(
        """
        UPDATE journal_entries
        SET status = 'REVERSED',
            reversed_entry_id = :reversalJournalId,
            updated_at_epoch_millis = :updatedAt
        WHERE id = :originalJournalId
          AND company_id = :companyId
          AND status = 'POSTED'
        """,
    )
    suspend fun markEntryReversedAtomically(
        originalJournalId: String,
        companyId: String,
        reversalJournalId: String,
        updatedAt: Long,
    ): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertReversalLink(link: JournalReversalLinkEntity)

    @Transaction
    suspend fun replaceDraftEntryAndLines(
        entry: JournalEntryEntity,
        lines: List<JournalLineEntity>,
        isNew: Boolean,
    ): Boolean {
        if (isNew) {
            insertEntry(entry)
            insertLines(lines)
            return true
        }
        val updatedRows = updateDraftEntryIfStillDraft(
            journalId = entry.id,
            companyId = entry.companyId,
            periodId = entry.accountingPeriodId,
            entryDateEpochDay = entry.entryDateEpochDay,
            description = entry.description,
            reference = entry.reference,
            updatedAt = entry.updatedAtEpochMillis,
        )
        if (updatedRows != 1) return false
        deleteLinesOfDraftEntry(entry.id, entry.companyId)
        insertLines(lines)
        return true
    }

    @Transaction
    suspend fun deleteDraftWithLines(journalId: String, companyId: String): Boolean {
        deleteLinesOfDraftEntry(journalId, companyId)
        return deleteDraftEntry(journalId, companyId) == 1
    }
}
