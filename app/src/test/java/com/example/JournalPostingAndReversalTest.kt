package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.example.core.database.AccountantDatabase
import com.example.core.model.AccountingPeriodDraft
import com.example.core.model.AccountingPeriodStatus
import com.example.core.model.CompanyDraft
import com.example.core.model.JournalDraft
import com.example.core.model.JournalLineDraft
import com.example.core.model.JournalStatus
import com.example.core.security.AndroidKeyStoreCipher
import com.example.core.security.SecurityPreferencesStore
import com.example.data.AccountingOpResult
import com.example.data.AccountingPostingEngine
import com.example.data.AccountingReportService
import com.example.data.AuditRepository
import com.example.data.ChartOfAccountsRepository
import com.example.data.CompanyRepository
import com.example.data.CompanyResult
import com.example.data.JournalRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.math.BigDecimal

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class JournalPostingAndReversalTest {

    private lateinit var db: AccountantDatabase
    private lateinit var companyRepo: CompanyRepository
    private lateinit var chartRepo: ChartOfAccountsRepository
    private lateinit var journalRepo: JournalRepository
    private lateinit var postingEngine: AccountingPostingEngine
    private lateinit var reportService: AccountingReportService

    private lateinit var companyAId: String
    private lateinit var companyBId: String
    private lateinit var openPeriodAId: String
    private lateinit var closedPeriodAId: String
    private lateinit var openPeriodBId: String

    private lateinit var cashAId: String
    private lateinit var salesAId: String
    private lateinit var groupAssetsAId: String
    private lateinit var cashBId: String
    private lateinit var salesBId: String

    @Before
    fun setUp() = runBlocking {
        val context: Context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AccountantDatabase::class.java)
            .allowMainThreadQueries()
            .addCallback(
                object : androidx.room.RoomDatabase.Callback() {
                    override fun onOpen(db: SupportSQLiteDatabase) {
                        super.onOpen(db)
                        db.execSQL("PRAGMA foreign_keys = ON")
                    }
                },
            )
            .build()
        val auditRepo = AuditRepository(db.auditLogDao())
        val securityStore = SecurityPreferencesStore(context, AndroidKeyStoreCipher())
        companyRepo = CompanyRepository(
            db, db.companyDao(), db.accountingPeriodDao(), db.taxProfileDao(),
            db.auditLogDao(), auditRepo, securityStore,
        )
        chartRepo = ChartOfAccountsRepository(
            db, db.companyDao(), db.chartOfAccountDao(), db.journalDao(),
            db.accountingAuditAndClosureDao(), auditRepo,
        )
        journalRepo = JournalRepository(
            db, db.companyDao(), db.accountingPeriodDao(), db.chartOfAccountDao(),
            db.journalDao(), db.accountingAuditAndClosureDao(), auditRepo,
        )
        postingEngine = AccountingPostingEngine(
            db, db.companyDao(), db.accountingPeriodDao(), db.chartOfAccountDao(),
            db.journalDao(), db.accountingAuditAndClosureDao(), auditRepo,
        )
        reportService = AccountingReportService(
            db.companyDao(), db.accountingPeriodDao(), db.chartOfAccountDao(), db.journalDao(),
        )

        companyAId = (companyRepo.createCompany(CompanyDraft("Nile LLC", code = "NILE01")) as CompanyResult.Success).data.company.id
        companyBId = (companyRepo.createCompany(CompanyDraft("Delta SAE", code = "DELTA2")) as CompanyResult.Success).data.company.id

        openPeriodAId = (
            companyRepo.createPeriod(
                companyAId,
                AccountingPeriodDraft("FY 2026", "Q1-Q4 2026", "2026-01-01", "2026-12-31"),
            ) as CompanyResult.Success
            ).data.id
        closedPeriodAId = (
            companyRepo.createPeriod(
                companyAId,
                AccountingPeriodDraft("FY 2025", "FY 2025", "2025-01-01", "2025-12-31", AccountingPeriodStatus.CLOSED),
            ) as CompanyResult.Success
            ).data.id
        openPeriodBId = (
            companyRepo.createPeriod(
                companyBId,
                AccountingPeriodDraft("FY 2026", "FY 2026", "2026-01-01", "2026-12-31"),
            ) as CompanyResult.Success
            ).data.id

        chartRepo.initializeStarterChart(companyAId)
        chartRepo.initializeStarterChart(companyBId)

        val accountsA = chartRepo.listAccounts(companyAId)
        val accountsB = chartRepo.listAccounts(companyBId)
        cashAId = accountsA.first { it.accountCode == "1110" }.id
        salesAId = accountsA.first { it.accountCode == "4100" }.id
        groupAssetsAId = accountsA.first { it.accountCode == "1000" }.id
        cashBId = accountsB.first { it.accountCode == "1110" }.id
        salesBId = accountsB.first { it.accountCode == "4100" }.id
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `draft validation rejects unbalanced, negative, zero, single-line, mixed, non-postable, cross-company, closed-period, and out-of-range entries`() = runBlocking {
        // 1. Unbalanced
        assertTrue(
            journalRepo.validateDraft(
                companyAId,
                JournalDraft(
                    accountingPeriodId = openPeriodAId,
                    entryDateIso = "2026-05-01",
                    description = "Unbalanced",
                    lines = listOf(
                        JournalLineDraft(cashAId, debitText = "100.00"),
                        JournalLineDraft(salesAId, creditText = "99.99"),
                    ),
                ),
            ) is AccountingOpResult.Error,
        )
        // 2. Zero amount
        assertTrue(
            journalRepo.validateDraft(
                companyAId,
                JournalDraft(
                    accountingPeriodId = openPeriodAId,
                    entryDateIso = "2026-05-01",
                    description = "Zero line",
                    lines = listOf(
                        JournalLineDraft(cashAId, debitText = "0.00"),
                        JournalLineDraft(salesAId, creditText = "0.00"),
                    ),
                ),
            ) is AccountingOpResult.Error,
        )
        // 3. Negative amount
        assertTrue(
            journalRepo.validateDraft(
                companyAId,
                JournalDraft(
                    accountingPeriodId = openPeriodAId,
                    entryDateIso = "2026-05-01",
                    description = "Negative line",
                    lines = listOf(
                        JournalLineDraft(cashAId, debitText = "-50.00"),
                        JournalLineDraft(salesAId, creditText = "-50.00"),
                    ),
                ),
            ) is AccountingOpResult.Error,
        )
        // 4. < 2 lines
        assertTrue(
            journalRepo.validateDraft(
                companyAId,
                JournalDraft(
                    accountingPeriodId = openPeriodAId,
                    entryDateIso = "2026-05-01",
                    description = "Single line",
                    lines = listOf(JournalLineDraft(cashAId, debitText = "50.00")),
                ),
            ) is AccountingOpResult.Error,
        )
        // 5. Same line has both debit and credit
        assertTrue(
            journalRepo.validateDraft(
                companyAId,
                JournalDraft(
                    accountingPeriodId = openPeriodAId,
                    entryDateIso = "2026-05-01",
                    description = "Both debit and credit",
                    lines = listOf(
                        JournalLineDraft(cashAId, debitText = "50.00", creditText = "50.00"),
                        JournalLineDraft(salesAId, creditText = "50.00"),
                    ),
                ),
            ) is AccountingOpResult.Error,
        )
        // 6. Non-postable parent group account
        assertTrue(
            journalRepo.validateDraft(
                companyAId,
                JournalDraft(
                    accountingPeriodId = openPeriodAId,
                    entryDateIso = "2026-05-01",
                    description = "Group account line",
                    lines = listOf(
                        JournalLineDraft(groupAssetsAId, debitText = "50.00"),
                        JournalLineDraft(salesAId, creditText = "50.00"),
                    ),
                ),
            ) is AccountingOpResult.Error,
        )
        // 7. Cross-company account
        assertTrue(
            journalRepo.validateDraft(
                companyAId,
                JournalDraft(
                    accountingPeriodId = openPeriodAId,
                    entryDateIso = "2026-05-01",
                    description = "Cross company account",
                    lines = listOf(
                        JournalLineDraft(cashBId, debitText = "50.00"),
                        JournalLineDraft(salesAId, creditText = "50.00"),
                    ),
                ),
            ) is AccountingOpResult.Error,
        )
        // 8. Cross-company period
        assertTrue(
            journalRepo.validateDraft(
                companyAId,
                JournalDraft(
                    accountingPeriodId = openPeriodBId,
                    entryDateIso = "2026-05-01",
                    description = "Cross company period",
                    lines = listOf(
                        JournalLineDraft(cashAId, debitText = "50.00"),
                        JournalLineDraft(salesAId, creditText = "50.00"),
                    ),
                ),
            ) is AccountingOpResult.Error,
        )
        // 9. Closed period
        assertTrue(
            journalRepo.validateDraft(
                companyAId,
                JournalDraft(
                    accountingPeriodId = closedPeriodAId,
                    entryDateIso = "2025-06-01",
                    description = "Closed period entry",
                    lines = listOf(
                        JournalLineDraft(cashAId, debitText = "50.00"),
                        JournalLineDraft(salesAId, creditText = "50.00"),
                    ),
                ),
            ) is AccountingOpResult.Error,
        )
        // 10. Date outside period boundaries
        assertTrue(
            journalRepo.validateDraft(
                companyAId,
                JournalDraft(
                    accountingPeriodId = openPeriodAId,
                    entryDateIso = "2027-01-01",
                    description = "Outside 2026 period",
                    lines = listOf(
                        JournalLineDraft(cashAId, debitText = "50.00"),
                        JournalLineDraft(salesAId, creditText = "50.00"),
                    ),
                ),
            ) is AccountingOpResult.Error,
        )
    }

    @Test
    fun `draft excluded from official reports until posted and sequential numbering is per company`() = runBlocking {
        val draftA = (
            journalRepo.saveDraft(
                companyAId,
                JournalDraft(
                    accountingPeriodId = openPeriodAId,
                    entryDateIso = "2026-04-01",
                    description = "USD revenue with FX",
                    lines = listOf(
                        JournalLineDraft(
                            accountId = cashAId,
                            debitText = "100.00",
                            currencyCode = "USD",
                            exchangeRateText = "50.000000",
                        ),
                        JournalLineDraft(
                            accountId = salesAId,
                            creditText = "5000.00",
                            currencyCode = "EGP",
                            exchangeRateText = "1.000000",
                        ),
                    ),
                ),
            ) as AccountingOpResult.Success
            ).data
        assertEquals(JournalStatus.DRAFT, draftA.entry.status)
        assertNull(draftA.entry.entryNumber)

        // Draft must NOT appear in General Ledger or Trial Balance
        assertTrue(reportService.generateGeneralLedger(companyAId).rows.isEmpty())
        assertTrue(reportService.generateTrialBalance(companyAId).rows.isEmpty())

        // Post Company A #1 and Company B #1
        val postedA1 = (postingEngine.postDraftJournal(companyAId, draftA.entry.id) as AccountingOpResult.Success).data
        assertEquals(JournalStatus.POSTED, postedA1.entry.status)
        assertEquals("JE-000001", postedA1.entry.entryNumber)
        assertEquals(0, BigDecimal("5000.00").compareTo(postedA1.totalBaseDebit))

        val draftB = (
            journalRepo.saveDraft(
                companyBId,
                JournalDraft(
                    accountingPeriodId = openPeriodBId,
                    entryDateIso = "2026-04-02",
                    description = "Beta sale",
                    lines = listOf(
                        JournalLineDraft(cashBId, debitText = "300.00"),
                        JournalLineDraft(salesBId, creditText = "300.00"),
                    ),
                ),
            ) as AccountingOpResult.Success
            ).data
        val postedB1 = (postingEngine.postDraftJournal(companyBId, draftB.entry.id) as AccountingOpResult.Success).data
        assertEquals("JE-000001", postedB1.entry.entryNumber)
    }

    @Test
    fun `atomic posting rolls back on mid-transaction failure and blocks concurrent or duplicate posts`() = runBlocking {
        val draft = (
            journalRepo.saveDraft(
                companyAId,
                JournalDraft(
                    accountingPeriodId = openPeriodAId,
                    entryDateIso = "2026-06-01",
                    description = "Rollback test",
                    lines = listOf(
                        JournalLineDraft(cashAId, debitText = "750.00"),
                        JournalLineDraft(salesAId, creditText = "750.00"),
                    ),
                ),
            ) as AccountingOpResult.Success
            ).data

        // Simulate mid-transaction failure -> whole Room transaction must roll back
        var threw = false
        try {
            postingEngine.postDraftJournal(companyAId, draft.entry.id) {
                throw IllegalStateException("Simulated power loss before commit")
            }
        } catch (_: IllegalStateException) {
            threw = true
        }
        assertTrue(threw)

        // Entry must remain DRAFT with no number and zero ledger rows
        val afterFailure = journalRepo.getEntry(companyAId, draft.entry.id)!!
        assertEquals(JournalStatus.DRAFT, afterFailure.entry.status)
        assertNull(afterFailure.entry.entryNumber)
        assertTrue(reportService.generateGeneralLedger(companyAId).rows.isEmpty())

        // Concurrent posting race -> exactly 1 succeeds, others rejected, number starts at JE-000001
        val concurrentResults = (1..5).map {
            async { postingEngine.postDraftJournal(companyAId, draft.entry.id) }
        }.awaitAll()
        assertEquals(1, concurrentResults.count { it is AccountingOpResult.Success })
        assertEquals(4, concurrentResults.count { it is AccountingOpResult.Error })
        val posted = (concurrentResults.first { it is AccountingOpResult.Success } as AccountingOpResult.Success).data
        assertEquals("JE-000001", posted.entry.entryNumber)

        // Duplicate post rejected
        assertTrue(postingEngine.postDraftJournal(companyAId, draft.entry.id) is AccountingOpResult.Error)
    }

    @Test
    fun `posted entries are immutable and traceable reversals swap debits credits and prevent duplicate reversal`() = runBlocking {
        val draft = (
            journalRepo.saveDraft(
                companyAId,
                JournalDraft(
                    accountingPeriodId = openPeriodAId,
                    entryDateIso = "2026-07-10",
                    description = "Service fee",
                    lines = listOf(
                        JournalLineDraft(cashAId, debitText = "1200.00"),
                        JournalLineDraft(salesAId, creditText = "1200.00"),
                    ),
                ),
            ) as AccountingOpResult.Success
            ).data
        val posted = (postingEngine.postDraftJournal(companyAId, draft.entry.id) as AccountingOpResult.Success).data

        // Edit & Delete blocked on POSTED
        assertTrue(
            journalRepo.saveDraft(
                companyAId,
                JournalDraft(
                    journalId = posted.entry.id,
                    accountingPeriodId = openPeriodAId,
                    entryDateIso = "2026-07-10",
                    description = "Tampered",
                    lines = listOf(
                        JournalLineDraft(cashAId, debitText = "10.00"),
                        JournalLineDraft(salesAId, creditText = "10.00"),
                    ),
                ),
            ) is AccountingOpResult.Error,
        )
        assertTrue(journalRepo.deleteDraft(companyAId, posted.entry.id) is AccountingOpResult.Error)

        // Cross-company reversal rejected
        assertTrue(
            postingEngine.reversePostedJournal(
                companyBId, posted.entry.id, "2026-07-11", openPeriodBId, "Cross company attempt",
            ) is AccountingOpResult.Error,
        )

        // Valid reversal
        val reversal = (
            postingEngine.reversePostedJournal(
                companyId = companyAId,
                originalJournalId = posted.entry.id,
                reversalDateIso = "2026-07-11",
                targetPeriodId = openPeriodAId,
                reason = "Client billed in error",
            ) as AccountingOpResult.Success
            ).data
        assertEquals("JE-000002", reversal.entry.entryNumber)
        assertEquals(JournalStatus.POSTED, reversal.entry.status)
        assertEquals(posted.entry.id, reversal.entry.reversedEntryId)
        assertEquals(0, BigDecimal("1200.00").compareTo(reversal.lines.first { it.accountId == cashAId }.creditAmount))
        assertEquals(0, BigDecimal("1200.00").compareTo(reversal.lines.first { it.accountId == salesAId }.debitAmount))

        val originalReloaded = journalRepo.getEntry(companyAId, posted.entry.id)!!
        assertEquals(JournalStatus.REVERSED, originalReloaded.entry.status)
        assertEquals(reversal.entry.id, originalReloaded.entry.reversedEntryId)

        // Duplicate reversal blocked
        assertTrue(
            postingEngine.reversePostedJournal(
                companyAId, posted.entry.id, "2026-07-12", openPeriodAId, "Second reversal",
            ) is AccountingOpResult.Error,
        )

        // Net balance on Cash and Sales in GL is zero after reversal
        val cashGl = reportService.generateGeneralLedger(companyAId, accountId = cashAId)
        assertEquals(0, BigDecimal.ZERO.compareTo(cashGl.closingBalance))
        val salesGl = reportService.generateGeneralLedger(companyAId, accountId = salesAId)
        assertEquals(0, BigDecimal.ZERO.compareTo(salesGl.closingBalance))
    }
}
