package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.example.core.database.AccountantDatabase
import com.example.core.model.AccountingPeriodDraft
import com.example.core.model.AccountingPeriodStatus
import com.example.core.model.CalendarDay
import com.example.core.model.CompanyDraft
import com.example.core.model.JournalDraft
import com.example.core.model.JournalLineDraft
import com.example.core.model.LedgerStatusFilter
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.math.BigDecimal

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AccountingReportsAndPeriodTest {

    private lateinit var db: AccountantDatabase
    private lateinit var companyRepo: CompanyRepository
    private lateinit var chartRepo: ChartOfAccountsRepository
    private lateinit var journalRepo: JournalRepository
    private lateinit var postingEngine: AccountingPostingEngine
    private lateinit var reportService: AccountingReportService

    private lateinit var companyAId: String
    private lateinit var companyBId: String
    private lateinit var q1PeriodAId: String
    private lateinit var q2PeriodAId: String
    private lateinit var fyPeriodBId: String

    private lateinit var cashAId: String
    private lateinit var salesAId: String
    private lateinit var rentAId: String
    private lateinit var accumDeprAId: String
    private lateinit var deprExpAId: String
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

        companyAId = (companyRepo.createCompany(CompanyDraft("Nile Trading", code = "NILE1")) as CompanyResult.Success).data.company.id
        companyBId = (companyRepo.createCompany(CompanyDraft("Red Sea Co", code = "RED02")) as CompanyResult.Success).data.company.id

        q1PeriodAId = (
            companyRepo.createPeriod(
                companyAId,
                AccountingPeriodDraft("FY 2026", "Q1 2026", "2026-01-01", "2026-03-31"),
            ) as CompanyResult.Success
            ).data.id
        q2PeriodAId = (
            companyRepo.createPeriod(
                companyAId,
                AccountingPeriodDraft("FY 2026", "Q2 2026", "2026-04-01", "2026-06-30"),
            ) as CompanyResult.Success
            ).data.id
        fyPeriodBId = (
            companyRepo.createPeriod(
                companyBId,
                AccountingPeriodDraft("FY 2026", "FY 2026", "2026-01-01", "2026-12-31"),
            ) as CompanyResult.Success
            ).data.id

        chartRepo.initializeStarterChart(companyAId)
        chartRepo.initializeStarterChart(companyBId)

        val accountsA = chartRepo.listAccounts(companyAId)
        cashAId = accountsA.first { it.accountCode == "1110" }.id
        salesAId = accountsA.first { it.accountCode == "4100" }.id
        rentAId = accountsA.first { it.accountCode == "5220" }.id
        accumDeprAId = accountsA.first { it.accountCode == "1220" }.id
        deprExpAId = accountsA.first { it.accountCode == "5260" }.id

        val accountsB = chartRepo.listAccounts(companyBId)
        cashBId = accountsB.first { it.accountCode == "1110" }.id
        salesBId = accountsB.first { it.accountCode == "4100" }.id
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `general ledger computes opening, movement, normal balance, pagination, and excludes drafts`() = runBlocking {
        // Post Q1 entries: +2000 Cash/Sales on Feb 15, +500 Rent/Cash on Mar 10
        val j1 = (
            journalRepo.saveDraft(
                companyAId,
                JournalDraft(
                    accountingPeriodId = q1PeriodAId,
                    entryDateIso = "2026-02-15",
                    description = "Q1 Sales",
                    lines = listOf(
                        JournalLineDraft(cashAId, debitText = "2000.00"),
                        JournalLineDraft(salesAId, creditText = "2000.00"),
                    ),
                ),
            ) as AccountingOpResult.Success
            ).data
        postingEngine.postDraftJournal(companyAId, j1.entry.id)

        val j2 = (
            journalRepo.saveDraft(
                companyAId,
                JournalDraft(
                    accountingPeriodId = q1PeriodAId,
                    entryDateIso = "2026-03-10",
                    description = "Q1 Rent",
                    lines = listOf(
                        JournalLineDraft(rentAId, debitText = "500.00"),
                        JournalLineDraft(cashAId, creditText = "500.00"),
                    ),
                ),
            ) as AccountingOpResult.Success
            ).data
        postingEngine.postDraftJournal(companyAId, j2.entry.id)

        // Post Q2 entry: +1000 Cash/Sales on Apr 05, plus Depreciation 300 on contra-asset 1220
        val j3 = (
            journalRepo.saveDraft(
                companyAId,
                JournalDraft(
                    accountingPeriodId = q2PeriodAId,
                    entryDateIso = "2026-04-05",
                    description = "Q2 Sales",
                    lines = listOf(
                        JournalLineDraft(cashAId, debitText = "1000.00"),
                        JournalLineDraft(salesAId, creditText = "1000.00"),
                    ),
                ),
            ) as AccountingOpResult.Success
            ).data
        postingEngine.postDraftJournal(companyAId, j3.entry.id)

        val j4 = (
            journalRepo.saveDraft(
                companyAId,
                JournalDraft(
                    accountingPeriodId = q2PeriodAId,
                    entryDateIso = "2026-04-20",
                    description = "Depreciation",
                    lines = listOf(
                        JournalLineDraft(deprExpAId, debitText = "300.00"),
                        JournalLineDraft(accumDeprAId, creditText = "300.00"),
                    ),
                ),
            ) as AccountingOpResult.Success
            ).data
        postingEngine.postDraftJournal(companyAId, j4.entry.id)

        // Save an unposted Q2 draft — must NOT affect GL
        journalRepo.saveDraft(
            companyAId,
            JournalDraft(
                accountingPeriodId = q2PeriodAId,
                entryDateIso = "2026-04-25",
                description = "Unposted Q2 draft",
                lines = listOf(
                    JournalLineDraft(cashAId, debitText = "9999.00"),
                    JournalLineDraft(salesAId, creditText = "9999.00"),
                ),
            ),
        )

        // Q2 Cash ledger: opening = 2000 - 500 = 1500, movement = +1000, closing = 2500
        val q2CashGl = reportService.generateGeneralLedger(
            companyId = companyAId,
            accountId = cashAId,
            startDateEpochDay = CalendarDay.parseIsoOrNull("2026-04-01")!!.epochDay,
            endDateEpochDay = CalendarDay.parseIsoOrNull("2026-06-30")!!.epochDay,
        )
        assertEquals(0, BigDecimal("1500.00").compareTo(q2CashGl.openingBalance))
        assertEquals(0, BigDecimal("1000.00").compareTo(q2CashGl.totalDebit))
        assertEquals(0, BigDecimal.ZERO.compareTo(q2CashGl.totalCredit))
        assertEquals(0, BigDecimal("2500.00").compareTo(q2CashGl.closingBalance))
        assertEquals(1, q2CashGl.rows.size)

        // Contra-asset (CREDIT normal balance) shows positive +300 closing balance
        val accumDeprGl = reportService.generateGeneralLedger(companyAId, accountId = accumDeprAId)
        assertEquals(0, BigDecimal("300.00").compareTo(accumDeprGl.closingBalance))

        // Pagination check across full Cash GL (3 posted rows) keeps full totals while returning 2 rows
        val pagedCash = reportService.generateGeneralLedger(
            companyId = companyAId,
            accountId = cashAId,
            statusFilter = LedgerStatusFilter.ALL_OFFICIAL,
            limit = 2,
            offset = 0,
        )
        assertEquals(2, pagedCash.rows.size)
        assertEquals(0, BigDecimal("3000.00").compareTo(pagedCash.totalDebit))
        assertEquals(0, BigDecimal("500.00").compareTo(pagedCash.totalCredit))
    }

    @Test
    fun `trial balance reconciles debits and credits without double counting hierarchical parents`() = runBlocking {
        // Empty state initially
        val emptyTb = reportService.generateTrialBalance(companyAId)
        assertFalse(emptyTb.hasPostedActivity)
        assertTrue(emptyTb.rows.isEmpty())

        val j1 = (
            journalRepo.saveDraft(
                companyAId,
                JournalDraft(
                    accountingPeriodId = q1PeriodAId,
                    entryDateIso = "2026-02-01",
                    description = "Sale 1",
                    lines = listOf(
                        JournalLineDraft(cashAId, debitText = "4000.00"),
                        JournalLineDraft(salesAId, creditText = "4000.00"),
                    ),
                ),
            ) as AccountingOpResult.Success
            ).data
        postingEngine.postDraftJournal(companyAId, j1.entry.id)

        val j2 = (
            journalRepo.saveDraft(
                companyAId,
                JournalDraft(
                    accountingPeriodId = q2PeriodAId,
                    entryDateIso = "2026-05-01",
                    description = "Rent & Depr",
                    lines = listOf(
                        JournalLineDraft(rentAId, debitText = "1000.00"),
                        JournalLineDraft(deprExpAId, debitText = "250.00"),
                        JournalLineDraft(cashAId, creditText = "1000.00"),
                        JournalLineDraft(accumDeprAId, creditText = "250.00"),
                    ),
                ),
            ) as AccountingOpResult.Success
            ).data
        postingEngine.postDraftJournal(companyAId, j2.entry.id)

        val tbFull = reportService.generateTrialBalance(companyAId)
        assertTrue(tbFull.hasPostedActivity)
        assertTrue(tbFull.isBalanced)
        // Leaf sums only: Assets (Cash 3000 DR, AccumDepr 250 CR), Revenue (Sales 4000 CR), Expenses (Rent 1000 DR, Depr 250 DR)
        // Closing DR = 3000 + 1000 + 250 = 4250; Closing CR = 4000 + 250 = 4250 (group rows 1000/4000/5000 NOT double-counted!)
        assertEquals(0, BigDecimal("4250.00").compareTo(tbFull.totalClosingDebit))
        assertEquals(0, BigDecimal("4250.00").compareTo(tbFull.totalClosingCredit))
        // Verify group subtotal row for Assets exists and has children totals
        val assetsGroup = tbFull.rows.first { it.accountCode == "1000" }
        assertTrue(assetsGroup.isGroupSummary)
        assertEquals(0, BigDecimal("3000.00").compareTo(assetsGroup.closingDebit))
        assertEquals(0, BigDecimal("250.00").compareTo(assetsGroup.closingCredit))

        // Q2 slice should show Q1 balances in Opening DR/CR (4000 DR Cash / 4000 CR Sales)
        val tbQ2 = reportService.generateTrialBalance(companyAId, periodId = q2PeriodAId)
        assertTrue(tbQ2.isBalanced)
        assertEquals(0, BigDecimal("4000.00").compareTo(tbQ2.totalOpeningDebit))
        assertEquals(0, BigDecimal("4000.00").compareTo(tbQ2.totalOpeningCredit))
        assertEquals(0, BigDecimal("1250.00").compareTo(tbQ2.totalPeriodDebit))
        assertEquals(0, BigDecimal("1250.00").compareTo(tbQ2.totalPeriodCredit))
    }

    @Test
    fun `period closing blocks drafts, locks postings, allows audited owner reopen, and isolates companies`() = runBlocking {
        // Create an unresolved draft in Q1
        val draftQ1 = (
            journalRepo.saveDraft(
                companyAId,
                JournalDraft(
                    accountingPeriodId = q1PeriodAId,
                    entryDateIso = "2026-01-15",
                    description = "Draft blocking close",
                    lines = listOf(
                        JournalLineDraft(cashAId, debitText = "100.00"),
                        JournalLineDraft(salesAId, creditText = "100.00"),
                    ),
                ),
            ) as AccountingOpResult.Success
            ).data

        // Closing Q1 must fail while draft exists
        val closeWithDraft = postingEngine.closePeriod(companyAId, q1PeriodAId, "2026-03-31")
        assertTrue(closeWithDraft is AccountingOpResult.Error)

        // Post the draft, then close Q1
        assertTrue(postingEngine.postDraftJournal(companyAId, draftQ1.entry.id) is AccountingOpResult.Success)
        assertTrue(postingEngine.closePeriod(companyAId, q1PeriodAId, "2026-03-31", "Month-end verified") is AccountingOpResult.Success)

        val q1Reloaded = companyRepo.observePeriods(companyAId).first().first { it.id == q1PeriodAId }
        assertEquals(AccountingPeriodStatus.CLOSED, q1Reloaded.status)

        // New draft/posting inside closed Q1 rejected
        assertTrue(
            journalRepo.saveDraft(
                companyAId,
                JournalDraft(
                    accountingPeriodId = q1PeriodAId,
                    entryDateIso = "2026-02-01",
                    description = "Late entry",
                    lines = listOf(
                        JournalLineDraft(cashAId, debitText = "50.00"),
                        JournalLineDraft(salesAId, creditText = "50.00"),
                    ),
                ),
            ) is AccountingOpResult.Error,
        )

        // Reopen requires documented reason (>=3 chars)
        assertTrue(postingEngine.reopenPeriod(companyAId, q1PeriodAId, "") is AccountingOpResult.Error)
        assertTrue(postingEngine.reopenPeriod(companyAId, q1PeriodAId, "Audit adjustment required") is AccountingOpResult.Success)

        val closures = journalRepo.observePeriodClosures(companyAId).first()
        assertEquals(2, closures.size)

        // Company B remains completely isolated from Company A postings & Company B reports work read-only when archived
        val draftB = (
            journalRepo.saveDraft(
                companyBId,
                JournalDraft(
                    accountingPeriodId = fyPeriodBId,
                    entryDateIso = "2026-03-01",
                    description = "Beta isolated sale",
                    lines = listOf(
                        JournalLineDraft(cashBId, debitText = "800.00"),
                        JournalLineDraft(salesBId, creditText = "800.00"),
                    ),
                ),
            ) as AccountingOpResult.Success
            ).data
        postingEngine.postDraftJournal(companyBId, draftB.entry.id)

        assertTrue(companyRepo.archiveCompany(companyBId) is CompanyResult.Success)
        // Archived Company B cannot create new drafts
        assertTrue(
            journalRepo.saveDraft(
                companyBId,
                JournalDraft(
                    accountingPeriodId = fyPeriodBId,
                    entryDateIso = "2026-03-05",
                    description = "Blocked while archived",
                    lines = listOf(
                        JournalLineDraft(cashBId, debitText = "10.00"),
                        JournalLineDraft(salesBId, creditText = "10.00"),
                    ),
                ),
            ) is AccountingOpResult.Error,
        )
        // Historical posted reports for archived Company B remain readable & isolated
        val tbB = reportService.generateTrialBalance(companyBId)
        assertEquals(0, BigDecimal("800.00").compareTo(tbB.totalClosingDebit))
        val tbA = reportService.generateTrialBalance(companyAId)
        assertEquals(0, BigDecimal("100.00").compareTo(tbA.totalClosingDebit))
    }
}
