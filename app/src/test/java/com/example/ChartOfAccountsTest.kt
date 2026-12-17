package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.example.core.database.AccountantDatabase
import com.example.core.model.AccountDraft
import com.example.core.model.AccountSubtype
import com.example.core.model.AccountType
import com.example.core.model.AccountingPeriodDraft
import com.example.core.model.CompanyDraft
import com.example.core.model.JournalDraft
import com.example.core.model.JournalLineDraft
import com.example.core.model.NormalBalance
import com.example.core.security.AndroidKeyStoreCipher
import com.example.core.security.SecurityPreferencesStore
import com.example.data.AccountingOpResult
import com.example.data.AccountingPostingEngine
import com.example.data.AuditRepository
import com.example.data.ChartOfAccountsRepository
import com.example.data.CompanyRepository
import com.example.data.CompanyResult
import com.example.data.JournalRepository
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ChartOfAccountsTest {

    private lateinit var db: AccountantDatabase
    private lateinit var companyRepo: CompanyRepository
    private lateinit var chartRepo: ChartOfAccountsRepository
    private lateinit var journalRepo: JournalRepository
    private lateinit var postingEngine: AccountingPostingEngine

    private lateinit var companyAId: String
    private lateinit var companyBId: String
    private lateinit var periodAId: String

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
            database = db,
            companyDao = db.companyDao(),
            accountingPeriodDao = db.accountingPeriodDao(),
            taxProfileDao = db.taxProfileDao(),
            auditLogDao = db.auditLogDao(),
            auditRepository = auditRepo,
            securityStore = securityStore,
        )
        chartRepo = ChartOfAccountsRepository(
            database = db,
            companyDao = db.companyDao(),
            chartDao = db.chartOfAccountDao(),
            journalDao = db.journalDao(),
            accountingAuditDao = db.accountingAuditAndClosureDao(),
            auditRepository = auditRepo,
        )
        journalRepo = JournalRepository(
            database = db,
            companyDao = db.companyDao(),
            periodDao = db.accountingPeriodDao(),
            chartDao = db.chartOfAccountDao(),
            journalDao = db.journalDao(),
            accountingAuditDao = db.accountingAuditAndClosureDao(),
            auditRepository = auditRepo,
        )
        postingEngine = AccountingPostingEngine(
            database = db,
            companyDao = db.companyDao(),
            periodDao = db.accountingPeriodDao(),
            chartDao = db.chartOfAccountDao(),
            journalDao = db.journalDao(),
            accountingAuditDao = db.accountingAuditAndClosureDao(),
            auditRepository = auditRepo,
        )

        companyAId = (companyRepo.createCompany(CompanyDraft(legalName = "Alpha Trading LLC", code = "ALPHA1")) as CompanyResult.Success).data.company.id
        companyBId = (companyRepo.createCompany(CompanyDraft(legalName = "Beta Services LLC", code = "BETA2")) as CompanyResult.Success).data.company.id
        periodAId = (
            companyRepo.createPeriod(
                companyAId,
                AccountingPeriodDraft(
                    fiscalYearLabel = "FY 2026",
                    periodName = "FY 2026",
                    startDateIso = "2026-01-01",
                    endDateIso = "2026-12-31",
                ),
            ) as CompanyResult.Success
            ).data.id
        Unit
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `starter chart initialization covers all 5 account types and is idempotent`() = runBlocking {
        val firstInit = chartRepo.initializeStarterChart(companyAId)
        assertTrue(firstInit is AccountingOpResult.Success)
        val firstCount = (firstInit as AccountingOpResult.Success).data
        assertTrue(firstCount >= 25)

        val accounts = chartRepo.listAccounts(companyAId)
        assertTrue(accounts.any { it.accountType == AccountType.ASSET && !it.isPostable })
        assertTrue(accounts.any { it.accountType == AccountType.LIABILITY })
        assertTrue(accounts.any { it.accountType == AccountType.EQUITY })
        assertTrue(accounts.any { it.accountType == AccountType.REVENUE })
        assertTrue(accounts.any { it.accountType == AccountType.EXPENSE })
        // Contra-asset checks NormalBalance.CREDIT on ASSET
        val accumDepr = accounts.first { it.accountCode == "1220" }
        assertEquals(AccountType.ASSET, accumDepr.accountType)
        assertEquals(NormalBalance.CREDIT, accumDepr.normalBalance)

        // Second init adds zero duplicates
        val secondInit = chartRepo.initializeStarterChart(companyAId) as AccountingOpResult.Success
        assertEquals(0, secondInit.data)
        assertEquals(accounts.size, chartRepo.listAccounts(companyAId).size)
    }

    @Test
    fun `unique account code enforced per company while different companies can share codes`() = runBlocking {
        val createdA = chartRepo.createAccount(
            companyAId,
            AccountDraft(
                accountCode = "1115",
                accountName = "Main Safe",
                accountType = AccountType.ASSET,
                accountSubtype = AccountSubtype.CASH,
            ),
        )
        assertTrue(createdA is AccountingOpResult.Success)

        val duplicateInA = chartRepo.createAccount(
            companyAId,
            AccountDraft(
                accountCode = "1115",
                accountName = "Duplicate Safe",
                accountType = AccountType.ASSET,
                accountSubtype = AccountSubtype.CASH,
            ),
        )
        assertTrue(duplicateInA is AccountingOpResult.Error)

        val sameCodeInB = chartRepo.createAccount(
            companyBId,
            AccountDraft(
                accountCode = "1115",
                accountName = "Beta Safe",
                accountType = AccountType.ASSET,
                accountSubtype = AccountSubtype.CASH,
            ),
        )
        assertTrue(sameCodeInB is AccountingOpResult.Success)
    }

    @Test
    fun `circular parent hierarchy and cross-company parent links are rejected`() = runBlocking {
        val parent = (
            chartRepo.createAccount(
                companyAId,
                AccountDraft(
                    accountCode = "1000",
                    accountName = "Assets",
                    accountType = AccountType.ASSET,
                    accountSubtype = AccountSubtype.GROUP_HEADER,
                    isPostable = false,
                ),
            ) as AccountingOpResult.Success
            ).data

        val child = (
            chartRepo.createAccount(
                companyAId,
                AccountDraft(
                    accountCode = "1100",
                    accountName = "Current Assets",
                    parentAccountId = parent.id,
                    accountType = AccountType.ASSET,
                    accountSubtype = AccountSubtype.GROUP_HEADER,
                    isPostable = false,
                ),
            ) as AccountingOpResult.Success
            ).data

        // Self-parent rejected
        val selfParent = chartRepo.updateAccount(
            companyAId,
            parent.id,
            AccountDraft(
                accountCode = "1000",
                accountName = "Assets",
                parentAccountId = parent.id,
                accountType = AccountType.ASSET,
                accountSubtype = AccountSubtype.GROUP_HEADER,
                isPostable = false,
            ),
        )
        assertTrue(selfParent is AccountingOpResult.Error)

        // Descendant cycle (parent -> child -> parent) rejected
        val cycleUpdate = chartRepo.updateAccount(
            companyAId,
            parent.id,
            AccountDraft(
                accountCode = "1000",
                accountName = "Assets",
                parentAccountId = child.id,
                accountType = AccountType.ASSET,
                accountSubtype = AccountSubtype.GROUP_HEADER,
                isPostable = false,
            ),
        )
        assertTrue(cycleUpdate is AccountingOpResult.Error)

        // Cross-company parent rejected
        val crossParent = chartRepo.createAccount(
            companyBId,
            AccountDraft(
                accountCode = "1110",
                accountName = "Cross Co Cash",
                parentAccountId = parent.id,
                accountType = AccountType.ASSET,
                accountSubtype = AccountSubtype.CASH,
            ),
        )
        assertTrue(crossParent is AccountingOpResult.Error)
    }

    @Test
    fun `account delete and deactivation respect journal and balance guards`() = runBlocking {
        chartRepo.initializeStarterChart(companyAId)
        val accounts = chartRepo.listAccounts(companyAId)
        val cash = accounts.first { it.accountCode == "1110" }
        val sales = accounts.first { it.accountCode == "4100" }
        val unused = (
            chartRepo.createAccount(
                companyAId,
                AccountDraft(
                    accountCode = "5999",
                    accountName = "Temp Expense",
                    accountType = AccountType.EXPENSE,
                    accountSubtype = AccountSubtype.GENERAL_EXPENSES,
                ),
            ) as AccountingOpResult.Success
            ).data

        // Unused account can be deleted
        assertTrue(chartRepo.deleteAccount(companyAId, unused.id) is AccountingOpResult.Success)

        // Create and post journal touching Cash & Sales
        val draft = (
            journalRepo.saveDraft(
                companyAId,
                JournalDraft(
                    accountingPeriodId = periodAId,
                    entryDateIso = "2026-03-10",
                    description = "Cash sale",
                    lines = listOf(
                        JournalLineDraft(accountId = cash.id, debitText = "500.00"),
                        JournalLineDraft(accountId = sales.id, creditText = "500.00"),
                    ),
                ),
            ) as AccountingOpResult.Success
            ).data
        assertTrue(postingEngine.postDraftJournal(companyAId, draft.entry.id) is AccountingOpResult.Success)

        // Cannot delete account with posted history
        assertTrue(chartRepo.deleteAccount(companyAId, cash.id) is AccountingOpResult.Error)

        // Cannot deactivate account with open-period entries / non-zero balance
        assertTrue(chartRepo.setAccountActive(companyAId, cash.id, active = false) is AccountingOpResult.Error)

        // Reverse so balance nets to zero, close period, then deactivation succeeds
        assertTrue(
            postingEngine.reversePostedJournal(
                companyId = companyAId,
                originalJournalId = draft.entry.id,
                reversalDateIso = "2026-03-11",
                targetPeriodId = periodAId,
                reason = "Void sale to retire account",
            ) is AccountingOpResult.Success,
        )
        assertTrue(
            postingEngine.closePeriod(companyAId, periodAId, "2026-12-31") is AccountingOpResult.Success,
        )
        assertTrue(chartRepo.setAccountActive(companyAId, cash.id, active = false) is AccountingOpResult.Success)
    }
}
