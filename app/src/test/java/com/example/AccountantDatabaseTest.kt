package com.example

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.core.database.AccountantDatabase
import com.example.core.database.AccountantMigrations
import com.example.core.database.DatabaseIntegrityChecker
import com.example.core.database.entity.AccountingPeriodEntity
import com.example.core.database.entity.CompanyEntity
import com.example.core.database.entity.CompanySettingsEntity
import com.example.core.database.entity.TaxProfileEntity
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AccountantDatabaseTest {

    private lateinit var context: Context
    private lateinit var db: AccountantDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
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
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `foreign key constraint blocks orphan company_settings and accounting_periods inserts`() = runBlocking {
        var threwSettingsFk = false
        try {
            db.companyDao().insertSettings(
                CompanySettingsEntity(
                    companyId = "missing_company_id",
                    accountingStandard = "EAS",
                    vatRegistered = false,
                    eInvoiceEnabled = false,
                    eReceiptEnabled = false,
                    decimalPrecision = 2,
                    lockPeriodBeforeEpochMillis = null,
                    updatedAtEpochMillis = 1_000L,
                ),
            )
        } catch (_: SQLiteConstraintException) {
            threwSettingsFk = true
        }
        assertTrue("Expected SQLiteConstraintException for missing company FK", threwSettingsFk)

        var threwPeriodFk = false
        try {
            db.accountingPeriodDao().insertPeriod(
                AccountingPeriodEntity(
                    id = "p-orphan",
                    companyId = "missing_company_id",
                    fiscalYearLabel = "FY 2026",
                    periodName = "FY 2026",
                    startDateEpochDay = 20454L,
                    endDateEpochDay = 20818L,
                    status = "OPEN",
                    notes = null,
                    createdAtEpochMillis = 1_000L,
                    updatedAtEpochMillis = 1_000L,
                ),
            )
        } catch (_: SQLiteConstraintException) {
            threwPeriodFk = true
        }
        assertTrue("Expected SQLiteConstraintException for orphan accounting_periods FK", threwPeriodFk)
    }

    @Test
    fun `company code unique constraint prevents duplicates`() = runBlocking {
        val now = 1_000L
        db.companyDao().insertCompany(sampleCompanyEntity(id = "c1", code = "NILE01", name = "Nile Trading LLC", now = now))
        var duplicateBlocked = false
        try {
            db.companyDao().insertCompany(sampleCompanyEntity(id = "c2", code = "NILE01", name = "Duplicate Code Co", now = now))
        } catch (_: SQLiteConstraintException) {
            duplicateBlocked = true
        }
        assertTrue("Expected unique index constraint on companies.code", duplicateBlocked)
    }

    @Test
    fun `restrict foreign key blocks deleting company with tax_profile or accounting_periods`() = runBlocking {
        val now = 2_000L
        db.companyDao().insertCompanyWithSettings(
            company = sampleCompanyEntity(id = "c-lock", code = "LOCK01", name = "Protected Co", now = now),
            settings = sampleSettingsEntity(companyId = "c-lock", vatRegistered = true, now = now),
            taxProfile = sampleTaxProfileEntity(companyId = "c-lock", now = now),
            insertTaxProfile = db.taxProfileDao()::upsertTaxProfile,
        )

        var restrictBlocked = false
        try {
            db.companyDao().deleteCompanyById("c-lock")
        } catch (_: SQLiteConstraintException) {
            restrictBlocked = true
        }
        assertTrue("Expected RESTRICT FK to block unsafe company deletion", restrictBlocked)
    }

    @Test
    fun `transactional insert and integrity check pass`() = runBlocking {
        val now = 2_000L
        db.companyDao().insertCompanyWithSettings(
            company = sampleCompanyEntity(
                id = "c-ok",
                code = "CAIRO01",
                name = "Cairo Engineering Co",
                trn = "123456789",
                cr = "98765",
                taxOffice = "Cairo Corporate",
                now = now,
            ),
            settings = sampleSettingsEntity(companyId = "c-ok", vatRegistered = true, now = now),
            taxProfile = sampleTaxProfileEntity(companyId = "c-ok", trn = "123456789", now = now),
            insertTaxProfile = db.taxProfileDao()::upsertTaxProfile,
        )

        val list = db.companyDao().observeActiveCompanies().first()
        assertEquals(1, list.size)
        assertEquals("Cairo Engineering Co", list.first().company.name)
        assertEquals("Cairo Engineering Co", list.first().company.displayName)
        assertEquals("NOT_CONFIGURED", list.first().taxProfile?.verificationStatus)

        val report = DatabaseIntegrityChecker(db).runIntegrityCheck(now)
        assertTrue(report.isHealthy)
        assertEquals("ok", report.integrityCheckResult)
        assertEquals(0, report.foreignKeyViolations)
    }

    @Test
    fun `migration 1 to 2 upgrades v1 schema and preserves owner data`() {
        val helperFactory = FrameworkSQLiteOpenHelperFactory()
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(null)
            .callback(
                object : SupportSQLiteOpenHelper.Callback(1) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE owner_profile (
                                id TEXT NOT NULL PRIMARY KEY,
                                display_name TEXT NOT NULL,
                                email TEXT,
                                pin_salt TEXT NOT NULL,
                                pin_hash TEXT NOT NULL,
                                biometric_enabled INTEGER NOT NULL,
                                created_at_epoch_millis INTEGER NOT NULL,
                                updated_at_epoch_millis INTEGER NOT NULL
                            )
                            """.trimIndent(),
                        )
                        db.execSQL(
                            """
                            INSERT INTO owner_profile
                            (id, display_name, email, pin_salt, pin_hash, biometric_enabled, created_at_epoch_millis, updated_at_epoch_millis)
                            VALUES ('owner_primary', 'Tariq Hassan', 'tariq@office.eg', 'salt', 'hash', 0, 1000, 1000)
                            """.trimIndent(),
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                },
            )
            .build()

        val helper = helperFactory.create(config)
        val rawDb = helper.writableDatabase
        AccountantMigrations.MIGRATION_1_2.migrate(rawDb)

        rawDb.query("SELECT display_name, firm_name, auto_lock_timeout_minutes FROM owner_profile WHERE id = 'owner_primary'").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("Tariq Hassan", cursor.getString(0))
            assertTrue(cursor.isNull(1))
            assertEquals(5, cursor.getInt(2))
        }

        rawDb.query("SELECT name FROM sqlite_master WHERE type='table' AND name='audit_logs'").use { cursor ->
            assertTrue("Expected audit_logs table after MIGRATION_1_2", cursor.moveToFirst())
        }
        helper.close()
    }

    @Test
    fun `migration 2 to 3 preserves M1 owner, companies, settings, and audit logs while creating v3 tables`() {
        val helperFactory = FrameworkSQLiteOpenHelperFactory()
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(null)
            .callback(
                object : SupportSQLiteOpenHelper.Callback(2) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE owner_profile (
                                id TEXT NOT NULL PRIMARY KEY,
                                display_name TEXT NOT NULL,
                                email TEXT,
                                firm_name TEXT,
                                pin_salt TEXT NOT NULL,
                                pin_hash TEXT NOT NULL,
                                biometric_enabled INTEGER NOT NULL,
                                auto_lock_timeout_minutes INTEGER NOT NULL,
                                created_at_epoch_millis INTEGER NOT NULL,
                                updated_at_epoch_millis INTEGER NOT NULL
                            )
                            """.trimIndent(),
                        )
                        db.execSQL(
                            """
                            CREATE TABLE companies (
                                id TEXT NOT NULL PRIMARY KEY,
                                code TEXT NOT NULL,
                                name TEXT NOT NULL,
                                name_ar TEXT,
                                legal_entity_type TEXT NOT NULL,
                                tax_registration_number TEXT,
                                commercial_registration_number TEXT,
                                tax_office TEXT,
                                base_currency_code TEXT NOT NULL,
                                fiscal_year_start_month INTEGER NOT NULL,
                                fiscal_year_start_day INTEGER NOT NULL,
                                is_active INTEGER NOT NULL,
                                is_archived INTEGER NOT NULL,
                                created_at_epoch_millis INTEGER NOT NULL,
                                updated_at_epoch_millis INTEGER NOT NULL
                            )
                            """.trimIndent(),
                        )
                        db.execSQL("CREATE UNIQUE INDEX index_companies_code ON companies(code)")
                        db.execSQL(
                            """
                            CREATE TABLE company_settings (
                                company_id TEXT NOT NULL PRIMARY KEY,
                                accounting_standard TEXT NOT NULL,
                                vat_registered INTEGER NOT NULL,
                                e_invoice_enabled INTEGER NOT NULL,
                                e_receipt_enabled INTEGER NOT NULL,
                                decimal_precision INTEGER NOT NULL,
                                lock_period_before_epoch_millis INTEGER,
                                updated_at_epoch_millis INTEGER NOT NULL,
                                FOREIGN KEY(company_id) REFERENCES companies(id) ON DELETE CASCADE
                            )
                            """.trimIndent(),
                        )
                        db.execSQL(
                            """
                            CREATE TABLE audit_logs (
                                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                company_id TEXT,
                                actor TEXT NOT NULL,
                                action TEXT NOT NULL,
                                entity_type TEXT NOT NULL,
                                entity_id TEXT,
                                summary TEXT NOT NULL,
                                timestamp_epoch_millis INTEGER NOT NULL
                            )
                            """.trimIndent(),
                        )

                        db.execSQL(
                            """
                            INSERT INTO owner_profile VALUES
                            ('owner_primary', 'Salma Adel', 'salma@office.eg', 'Adel Advisory', 's1', 'h1', 1, 10, 1000, 1000)
                            """.trimIndent(),
                        )
                        db.execSQL(
                            """
                            INSERT INTO companies VALUES
                            ('c-v2', 'ALEX01', 'Alexandria Marine LLC', NULL, 'LIMITED_LIABILITY_COMPANY', '200300400', '55443', 'Alexandria 1', 'EGP', 1, 1, 1, 0, 2000, 2500)
                            """.trimIndent(),
                        )
                        db.execSQL(
                            """
                            INSERT INTO company_settings VALUES
                            ('c-v2', 'EAS', 1, 1, 0, 2, NULL, 2500)
                            """.trimIndent(),
                        )
                        db.execSQL(
                            """
                            INSERT INTO audit_logs (company_id, actor, action, entity_type, entity_id, summary, timestamp_epoch_millis) VALUES
                            ('c-v2', 'OWNER', 'LEGACY_M1_LOG', 'COMPANY', 'c-v2', 'Created in v2 schema', 2500)
                            """.trimIndent(),
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                },
            )
            .build()

        val helper = helperFactory.create(config)
        val rawDb = helper.writableDatabase
        AccountantMigrations.MIGRATION_2_3.migrate(rawDb)

        rawDb.query("SELECT display_name, firm_name FROM owner_profile WHERE id = 'owner_primary'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("Salma Adel", c.getString(0))
            assertEquals("Adel Advisory", c.getString(1))
        }

        rawDb.query(
            "SELECT display_name, fiscal_year_end_month, fiscal_year_end_day, is_archived FROM companies WHERE id = 'c-v2'",
        ).use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("Alexandria Marine LLC", c.getString(0))
            assertEquals(12, c.getInt(1))
            assertEquals(31, c.getInt(2))
            assertFalse(c.getInt(3) == 1)
        }

        rawDb.query(
            "SELECT vat_registration_status, e_invoice_applicable, tax_registration_number, verification_status FROM tax_profiles WHERE company_id = 'c-v2'",
        ).use { c ->
            assertTrue("Expected backfilled tax_profiles row for c-v2", c.moveToFirst())
            assertEquals("REGISTERED", c.getString(0))
            assertEquals(1, c.getInt(1))
            assertEquals("200300400", c.getString(2))
            assertEquals("NOT_CONFIGURED", c.getString(3))
        }

        rawDb.query("SELECT summary FROM audit_logs WHERE action = 'LEGACY_M1_LOG'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("Created in v2 schema", c.getString(0))
        }

        rawDb.query("SELECT name FROM sqlite_master WHERE type='table' AND name='accounting_periods'").use { c ->
            assertTrue(c.moveToFirst())
        }
        helper.close()
    }

    @Test
    fun `migration 3 to 4 preserves all M1 and M2 records and creates M3 double-entry tables`() {
        val helperFactory = FrameworkSQLiteOpenHelperFactory()
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(null)
            .callback(
                object : SupportSQLiteOpenHelper.Callback(3) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE owner_profile (
                                id TEXT NOT NULL PRIMARY KEY,
                                display_name TEXT NOT NULL,
                                email TEXT,
                                firm_name TEXT,
                                pin_salt TEXT NOT NULL,
                                pin_hash TEXT NOT NULL,
                                biometric_enabled INTEGER NOT NULL,
                                auto_lock_timeout_minutes INTEGER NOT NULL,
                                created_at_epoch_millis INTEGER NOT NULL,
                                updated_at_epoch_millis INTEGER NOT NULL
                            )
                            """.trimIndent(),
                        )
                        db.execSQL(
                            """
                            CREATE TABLE companies (
                                id TEXT NOT NULL PRIMARY KEY,
                                code TEXT NOT NULL,
                                name TEXT NOT NULL,
                                display_name TEXT NOT NULL,
                                name_ar TEXT,
                                legal_entity_type TEXT NOT NULL,
                                tax_registration_number TEXT,
                                vat_registration_number TEXT,
                                commercial_registration_number TEXT,
                                tax_office TEXT,
                                business_activity TEXT,
                                business_address TEXT,
                                contact_email TEXT,
                                contact_phone TEXT,
                                base_currency_code TEXT NOT NULL,
                                fiscal_year_start_month INTEGER NOT NULL,
                                fiscal_year_start_day INTEGER NOT NULL,
                                fiscal_year_end_month INTEGER NOT NULL,
                                fiscal_year_end_day INTEGER NOT NULL,
                                notes TEXT,
                                is_active INTEGER NOT NULL,
                                is_archived INTEGER NOT NULL,
                                archived_at_epoch_millis INTEGER,
                                created_at_epoch_millis INTEGER NOT NULL,
                                updated_at_epoch_millis INTEGER NOT NULL
                            )
                            """.trimIndent(),
                        )
                        db.execSQL("CREATE UNIQUE INDEX index_companies_code ON companies(code)")
                        db.execSQL(
                            """
                            CREATE TABLE company_settings (
                                company_id TEXT NOT NULL PRIMARY KEY,
                                accounting_standard TEXT NOT NULL,
                                vat_registered INTEGER NOT NULL,
                                e_invoice_enabled INTEGER NOT NULL,
                                e_receipt_enabled INTEGER NOT NULL,
                                decimal_precision INTEGER NOT NULL,
                                lock_period_before_epoch_millis INTEGER,
                                updated_at_epoch_millis INTEGER NOT NULL,
                                FOREIGN KEY(company_id) REFERENCES companies(id) ON DELETE RESTRICT
                            )
                            """.trimIndent(),
                        )
                        db.execSQL(
                            """
                            CREATE TABLE audit_logs (
                                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                company_id TEXT,
                                actor TEXT NOT NULL,
                                action TEXT NOT NULL,
                                entity_type TEXT NOT NULL,
                                entity_id TEXT,
                                summary TEXT NOT NULL,
                                timestamp_epoch_millis INTEGER NOT NULL
                            )
                            """.trimIndent(),
                        )
                        db.execSQL(
                            """
                            CREATE TABLE accounting_periods (
                                id TEXT NOT NULL PRIMARY KEY,
                                company_id TEXT NOT NULL,
                                fiscal_year_label TEXT NOT NULL,
                                period_name TEXT NOT NULL,
                                start_date_epoch_day INTEGER NOT NULL,
                                end_date_epoch_day INTEGER NOT NULL,
                                status TEXT NOT NULL,
                                notes TEXT,
                                created_at_epoch_millis INTEGER NOT NULL,
                                updated_at_epoch_millis INTEGER NOT NULL,
                                FOREIGN KEY(company_id) REFERENCES companies(id) ON DELETE RESTRICT
                            )
                            """.trimIndent(),
                        )
                        db.execSQL(
                            """
                            CREATE TABLE tax_profiles (
                                company_id TEXT NOT NULL PRIMARY KEY,
                                vat_registration_status TEXT NOT NULL,
                                vat_registration_number TEXT,
                                taxpayer_classification TEXT NOT NULL,
                                income_tax_classification TEXT NOT NULL,
                                payroll_tax_applicable INTEGER NOT NULL,
                                withholding_tax_applicable INTEGER NOT NULL,
                                e_invoice_applicable INTEGER NOT NULL,
                                e_receipt_applicable INTEGER NOT NULL,
                                tax_registration_number TEXT,
                                tax_office_code TEXT,
                                tax_file_number TEXT,
                                verification_status TEXT NOT NULL,
                                notes TEXT,
                                updated_at_epoch_millis INTEGER NOT NULL,
                                FOREIGN KEY(company_id) REFERENCES companies(id) ON DELETE RESTRICT
                            )
                            """.trimIndent(),
                        )

                        db.execSQL(
                            """
                            INSERT INTO owner_profile VALUES
                            ('owner_primary', 'Karim Nabil', 'karim@eg.com', 'Nabil CPA', 's3', 'h3', 0, 5, 1000, 1000)
                            """.trimIndent(),
                        )
                        db.execSQL(
                            """
                            INSERT INTO companies VALUES
                            ('c-v3', 'GIZA01', 'Giza Logistics SAE', 'Giza Logistics', NULL, 'JOINT_STOCK_COMPANY', '333444555', NULL, '88776', 'Giza 2', 'Logistics', 'Giza', NULL, NULL, 'EGP', 1, 1, 12, 31, 'M2 Note', 1, 0, NULL, 2000, 2000)
                            """.trimIndent(),
                        )
                        db.execSQL(
                            """
                            INSERT INTO company_settings VALUES
                            ('c-v3', 'EAS', 1, 1, 0, 2, NULL, 2000)
                            """.trimIndent(),
                        )
                        db.execSQL(
                            """
                            INSERT INTO accounting_periods VALUES
                            ('p-v3', 'c-v3', 'FY 2026', 'FY 2026', 20454, 20818, 'OPEN', NULL, 2000, 2000)
                            """.trimIndent(),
                        )
                        db.execSQL(
                            """
                            INSERT INTO tax_profiles VALUES
                            ('c-v3', 'REGISTERED', '333444555', 'SME', 'CORPORATE', 1, 1, 1, 0, '333444555', 'GZ2', 'TF1', 'INFORMATION_ENTERED', NULL, 2000)
                            """.trimIndent(),
                        )
                        db.execSQL(
                            """
                            INSERT INTO audit_logs (company_id, actor, action, entity_type, entity_id, summary, timestamp_epoch_millis) VALUES
                            ('c-v3', 'OWNER', 'COMPANY_CREATED', 'COMPANY', 'c-v3', 'Created in v3 schema', 2000)
                            """.trimIndent(),
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                },
            )
            .build()

        val helper = helperFactory.create(config)
        val rawDb = helper.writableDatabase
        AccountantMigrations.MIGRATION_3_4.migrate(rawDb)

        rawDb.query("SELECT display_name, firm_name FROM owner_profile WHERE id = 'owner_primary'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("Karim Nabil", c.getString(0))
            assertEquals("Nabil CPA", c.getString(1))
        }
        rawDb.query("SELECT code, display_name, tax_registration_number FROM companies WHERE id = 'c-v3'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("GIZA01", c.getString(0))
            assertEquals("Giza Logistics", c.getString(1))
            assertEquals("333444555", c.getString(2))
        }
        rawDb.query("SELECT decimal_precision FROM company_settings WHERE company_id = 'c-v3'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(2, c.getInt(0))
        }
        rawDb.query("SELECT period_name, status FROM accounting_periods WHERE id = 'p-v3'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("FY 2026", c.getString(0))
            assertEquals("OPEN", c.getString(1))
        }
        rawDb.query("SELECT tax_file_number, verification_status FROM tax_profiles WHERE company_id = 'c-v3'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("TF1", c.getString(0))
            assertEquals("INFORMATION_ENTERED", c.getString(1))
        }
        rawDb.query("SELECT summary FROM audit_logs WHERE company_id = 'c-v3'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("Created in v3 schema", c.getString(0))
        }

        val expectedTables = listOf(
            "chart_of_accounts",
            "journal_entries",
            "journal_lines",
            "journal_sequences",
            "journal_reversal_links",
            "accounting_period_closures",
            "accounting_audit_records",
        )
        expectedTables.forEach { table ->
            rawDb.query("SELECT name FROM sqlite_master WHERE type='table' AND name=?", arrayOf(table)).use { c ->
                assertTrue("Expected M3 table '$table' after MIGRATION_3_4", c.moveToFirst())
            }
        }
        helper.close()
    }

    private fun sampleCompanyEntity(
        id: String,
        code: String,
        name: String,
        trn: String? = null,
        cr: String? = null,
        taxOffice: String? = null,
        now: Long,
    ): CompanyEntity = CompanyEntity(
        id = id,
        code = code,
        name = name,
        displayName = name,
        nameAr = null,
        legalEntityType = "LIMITED_LIABILITY_COMPANY",
        taxRegistrationNumber = trn,
        vatRegistrationNumber = null,
        commercialRegistrationNumber = cr,
        taxOffice = taxOffice,
        businessActivity = null,
        businessAddress = null,
        contactEmail = null,
        contactPhone = null,
        baseCurrencyCode = "EGP",
        fiscalYearStartMonth = 1,
        fiscalYearStartDay = 1,
        fiscalYearEndMonth = 12,
        fiscalYearEndDay = 31,
        notes = null,
        isActive = true,
        isArchived = false,
        archivedAtEpochMillis = null,
        createdAtEpochMillis = now,
        updatedAtEpochMillis = now,
    )

    private fun sampleSettingsEntity(
        companyId: String,
        vatRegistered: Boolean,
        now: Long,
    ): CompanySettingsEntity = CompanySettingsEntity(
        companyId = companyId,
        accountingStandard = "EAS",
        vatRegistered = vatRegistered,
        eInvoiceEnabled = false,
        eReceiptEnabled = false,
        decimalPrecision = 2,
        lockPeriodBeforeEpochMillis = null,
        updatedAtEpochMillis = now,
    )

    private fun sampleTaxProfileEntity(
        companyId: String,
        trn: String? = null,
        now: Long,
    ): TaxProfileEntity = TaxProfileEntity(
        companyId = companyId,
        vatRegistrationStatus = "NOT_REGISTERED",
        vatRegistrationNumber = null,
        taxpayerClassification = "UNSPECIFIED",
        incomeTaxClassification = "UNSPECIFIED",
        payrollTaxApplicable = false,
        withholdingTaxApplicable = false,
        eInvoiceApplicable = false,
        eReceiptApplicable = false,
        taxRegistrationNumber = trn,
        taxOfficeCode = null,
        taxFileNumber = null,
        verificationStatus = "NOT_CONFIGURED",
        notes = null,
        updatedAtEpochMillis = now,
    )
}
