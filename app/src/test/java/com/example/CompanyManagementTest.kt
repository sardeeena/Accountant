package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.example.core.database.AccountantDatabase
import com.example.core.model.AccountingPeriodDraft
import com.example.core.model.AccountingPeriodStatus
import com.example.core.model.AccountingStandard
import com.example.core.model.CompanyDraft
import com.example.core.model.IncomeTaxClassification
import com.example.core.model.LegalEntityType
import com.example.core.model.TaxProfileDraft
import com.example.core.model.TaxProfileVerificationStatus
import com.example.core.model.TaxpayerClassification
import com.example.core.model.VatRegistrationStatus
import com.example.core.security.EncryptedPayload
import com.example.core.security.KeyValueCipher
import com.example.core.security.SecurityPreferencesStore
import com.example.data.AuditRepository
import com.example.data.CompanyRepository
import com.example.data.CompanyResult
import com.example.data.DeleteCompanyResult
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private class CompanyTestCipher : KeyValueCipher {
    override fun encrypt(plaintext: String): EncryptedPayload = EncryptedPayload("iv_test", plaintext)
    override fun decrypt(payload: EncryptedPayload): String? = payload.cipherTextBase64
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CompanyManagementTest {

    private lateinit var db: AccountantDatabase
    private lateinit var auditRepo: AuditRepository
    private lateinit var companyRepo: CompanyRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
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
        val store = SecurityPreferencesStore(context, CompanyTestCipher())
        auditRepo = AuditRepository(db.auditLogDao())
        companyRepo = CompanyRepository(
            database = db,
            companyDao = db.companyDao(),
            accountingPeriodDao = db.accountingPeriodDao(),
            taxProfileDao = db.taxProfileDao(),
            auditLogDao = db.auditLogDao(),
            auditRepository = auditRepo,
            securityStore = store,
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `create company persists isolated workspace, settings, tax profile, and rejects invalid inputs`() = runBlocking {
        val invalid = companyRepo.createCompany(
            CompanyDraft(legalName = "X", code = "bad code", taxRegistrationNumber = "123"),
        )
        assertTrue(invalid is CompanyResult.Error)
        assertEquals(0, companyRepo.observeCompanyCount().first())

        val created = companyRepo.createCompany(
            CompanyDraft(
                legalName = "Nile Valley Industrial LLC",
                displayName = "Nile Industrial",
                code = "nile01",
                legalEntityType = LegalEntityType.LIMITED_LIABILITY_COMPANY,
                taxRegistrationNumber = "123456789",
                commercialRegistrationNumber = "44551",
                baseCurrencyCode = "egp",
                accountingStandard = AccountingStandard.EAS,
                vatRegistered = true,
                eInvoiceEnabled = true,
            ),
        )
        assertTrue(created is CompanyResult.Success)
        val ws = (created as CompanyResult.Success).data
        assertEquals("NILE01", ws.company.code)
        assertEquals("Nile Industrial", ws.company.displayName)
        assertEquals("EGP", ws.company.baseCurrencyCode)
        assertEquals(TaxProfileVerificationStatus.INFORMATION_ENTERED, ws.taxProfile?.verificationStatus)
        assertEquals(ws.company.id, companyRepo.activeWorkspaceId.value)
        assertEquals(1, companyRepo.observeCompanyCount().first())
    }

    @Test
    fun `unique company code enforced case-insensitively and edits update company preserving identity`() = runBlocking {
        val c1 = (companyRepo.createCompany(CompanyDraft(legalName = "Alpha Co", code = "ALPHA1")) as CompanyResult.Success).data
        val dup = companyRepo.createCompany(CompanyDraft(legalName = "Alpha Copy", code = "alpha1"))
        assertTrue(dup is CompanyResult.Error)

        val edited = companyRepo.updateCompany(
            companyId = c1.company.id,
            draft = CompanyDraft(
                legalName = "Alpha Holdings SAE",
                displayName = "Alpha Holdings",
                code = "ALPHA1",
                legalEntityType = LegalEntityType.JOINT_STOCK_COMPANY,
                taxRegistrationNumber = "987654321",
                baseCurrencyCode = "USD",
                accountingStandard = AccountingStandard.EAS_SME,
                decimalPrecision = 3,
                fiscalYearStartMonth = 7,
                fiscalYearStartDay = 1,
                fiscalYearEndMonth = 6,
                fiscalYearEndDay = 30,
                vatRegistered = true,
            ),
        )
        assertTrue(edited is CompanyResult.Success)
        val updated = (edited as CompanyResult.Success).data
        assertEquals("Alpha Holdings SAE", updated.company.name)
        assertEquals(LegalEntityType.JOINT_STOCK_COMPANY, updated.company.legalEntityType)
        assertEquals(AccountingStandard.EAS_SME, updated.settings?.accountingStandard)
        assertEquals(3, updated.settings?.decimalPrecision)
        assertEquals(7, updated.company.fiscalYearStartMonth)

        val logs = auditRepo.observeCompanyLogs(c1.company.id).first()
        assertTrue(logs.any { it.action == "COMPANY_UPDATED" })
    }

    @Test
    fun `archive clears active workspace, excludes from active list, restore recovers it, and delete is blocked`() = runBlocking {
        val ws = (companyRepo.createCompany(CompanyDraft(legalName = "Cairo Retail", code = "CAIRO1")) as CompanyResult.Success).data
        val id = ws.company.id
        assertEquals(id, companyRepo.activeWorkspaceId.value)

        val deleteResult = companyRepo.attemptDeleteCompany(id)
        assertTrue(deleteResult is DeleteCompanyResult.Blocked)
        assertNotNull(companyRepo.getWorkspaceById(id))

        val archiveRes = companyRepo.archiveCompany(id)
        assertTrue(archiveRes is CompanyResult.Success)
        assertNull("Archiving the active workspace must clear activeWorkspaceId", companyRepo.activeWorkspaceId.value)
        assertEquals(0, companyRepo.observeActiveWorkspaces().first().size)
        assertEquals(1, companyRepo.observeAllWorkspaces().first().size)
        assertNotNull(companyRepo.getWorkspaceById(id)?.company?.archivedAtEpochMillis)

        // Switching to archived workspace must fail
        val switchArchived = companyRepo.switchWorkspace(id)
        assertTrue(switchArchived is CompanyResult.Error)

        val restoreRes = companyRepo.restoreCompany(id)
        assertTrue(restoreRes is CompanyResult.Success)
        assertFalse(companyRepo.getWorkspaceById(id)!!.company.isArchived)
        assertEquals(1, companyRepo.observeActiveWorkspaces().first().size)
    }

    @Test
    fun `workspace switching persists across restore and keeps settings, tax profiles, and audit logs isolated`() = runBlocking {
        val coA = (companyRepo.createCompany(
            CompanyDraft(legalName = "Delta Tech LLC", code = "DELTA1", baseCurrencyCode = "EGP", vatRegistered = false),
            selectAsActive = false,
        ) as CompanyResult.Success).data
        val coB = (companyRepo.createCompany(
            CompanyDraft(legalName = "Sinai Exports SAE", code = "SINAI2", baseCurrencyCode = "USD", vatRegistered = true),
            selectAsActive = true,
        ) as CompanyResult.Success).data

        assertEquals(coB.company.id, companyRepo.activeWorkspaceId.value)

        val switched = companyRepo.switchWorkspace(coA.company.id)
        assertTrue(switched is CompanyResult.Success)
        assertEquals(coA.company.id, companyRepo.activeWorkspaceId.value)

        // Clear memory state and restore from encrypted DataStore
        companyRepo.clearActiveWorkspace()
        assertNull(companyRepo.activeWorkspaceId.value)
        companyRepo.switchWorkspace(coA.company.id)
        val restored = companyRepo.restoreActiveWorkspaceFromStore()
        assertEquals(coA.company.id, restored?.company?.id)

        // Modify Company A tax profile; verify Company B stays untouched
        val savedTaxA = companyRepo.saveTaxProfile(
            coA.company.id,
            TaxProfileDraft(
                vatRegistrationStatus = VatRegistrationStatus.REGISTERED,
                vatRegistrationNumber = "111222333",
                taxpayerClassification = TaxpayerClassification.SME,
                incomeTaxClassification = IncomeTaxClassification.CORPORATE,
                payrollTaxApplicable = true,
                withholdingTaxApplicable = true,
                eInvoiceApplicable = true,
                eReceiptApplicable = false,
                taxRegistrationNumber = "111222333",
                taxOfficeCode = "CAIRO-SME-04",
                verificationStatus = TaxProfileVerificationStatus.VERIFIED,
            ),
        )
        assertTrue(savedTaxA is CompanyResult.Success)

        val reloadA = companyRepo.getWorkspaceById(coA.company.id)!!
        val reloadB = companyRepo.getWorkspaceById(coB.company.id)!!
        assertEquals(TaxProfileVerificationStatus.VERIFIED, reloadA.taxProfile?.verificationStatus)
        assertTrue(reloadA.settings!!.vatRegistered)
        assertEquals("SINAI2", reloadB.company.code)
        assertEquals("USD", reloadB.company.baseCurrencyCode)
        assertEquals(TaxProfileVerificationStatus.INFORMATION_ENTERED, reloadB.taxProfile?.verificationStatus)

        // Audit logs are strictly company-scoped
        val logsA = auditRepo.observeCompanyLogs(coA.company.id).first()
        val logsB = auditRepo.observeCompanyLogs(coB.company.id).first()
        assertTrue(logsA.all { it.companyId == coA.company.id })
        assertTrue(logsB.all { it.companyId == coB.company.id })
        assertTrue(logsA.any { it.action == "TAX_PROFILE_UPDATED" })
        assertFalse(logsB.any { it.action == "TAX_PROFILE_UPDATED" })
    }

    @Test
    fun `accounting periods enforce overlap protection within company while isolating across companies`() = runBlocking {
        val coA = (companyRepo.createCompany(CompanyDraft(legalName = "Red Sea Co", code = "REDSEA")) as CompanyResult.Success).data
        val coB = (companyRepo.createCompany(CompanyDraft(legalName = "Upper Egypt Co", code = "UPPER1")) as CompanyResult.Success).data

        val p1 = companyRepo.createPeriod(
            coA.company.id,
            AccountingPeriodDraft(
                fiscalYearLabel = "FY 2026",
                periodName = "Q1 2026",
                startDateIso = "2026-01-01",
                endDateIso = "2026-03-31",
            ),
        )
        assertTrue(p1 is CompanyResult.Success)

        // Overlapping inside Company A must fail
        val overlap = companyRepo.createPeriod(
            coA.company.id,
            AccountingPeriodDraft(
                fiscalYearLabel = "FY 2026",
                periodName = "Mar-Jun Overlap",
                startDateIso = "2026-03-15",
                endDateIso = "2026-06-30",
            ),
        )
        assertTrue(overlap is CompanyResult.Error)

        // Contiguous Q2 inside Company A must succeed
        val q2 = companyRepo.createPeriod(
            coA.company.id,
            AccountingPeriodDraft(
                fiscalYearLabel = "FY 2026",
                periodName = "Q2 2026",
                startDateIso = "2026-04-01",
                endDateIso = "2026-06-30",
            ),
        )
        assertTrue(q2 is CompanyResult.Success)

        // Identical Q1 2026 dates inside Company B must succeed (strict company isolation)
        val p1CoB = companyRepo.createPeriod(
            coB.company.id,
            AccountingPeriodDraft(
                fiscalYearLabel = "FY 2026",
                periodName = "Q1 2026",
                startDateIso = "2026-01-01",
                endDateIso = "2026-03-31",
            ),
        )
        assertTrue(p1CoB is CompanyResult.Success)

        // Cross-company period status mutation must be rejected
        val periodAId = (p1 as CompanyResult.Success).data.id
        val crossMutate = companyRepo.updatePeriodStatus(coB.company.id, periodAId, AccountingPeriodStatus.CLOSED)
        assertTrue(crossMutate is CompanyResult.Error)

        // Valid owner-company period status toggle succeeds
        val validToggle = companyRepo.updatePeriodStatus(coA.company.id, periodAId, AccountingPeriodStatus.CLOSED)
        assertTrue(validToggle is CompanyResult.Success)
        val periodsA = companyRepo.observePeriods(coA.company.id).first()
        assertEquals(2, periodsA.size)
        assertEquals(AccountingPeriodStatus.CLOSED, periodsA.first { it.id == periodAId }.status)
    }
}
