package com.example.core.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Explicit versioned Room migrations for Accountant Pro.
 * Destructive fallback is strictly prohibited to protect financial records.
 */
object AccountantMigrations {

    /**
     * Upgrades initial v1 foundation schema (owner_profile, companies, company_settings)
     * to v2 by adding practice metadata & auto-lock settings to owner_profile and
     * introducing the indexed append-only audit_logs table.
     */
    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE owner_profile ADD COLUMN firm_name TEXT")
            db.execSQL(
                "ALTER TABLE owner_profile ADD COLUMN auto_lock_timeout_minutes INTEGER NOT NULL DEFAULT 5",
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS audit_logs (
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
                "CREATE INDEX IF NOT EXISTS index_audit_logs_company_id ON audit_logs(company_id)",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS index_audit_logs_timestamp_epoch_millis ON audit_logs(timestamp_epoch_millis)",
            )
        }
    }

    /**
     * Upgrades v2 schema to v3 for Milestone M2 (Multi-Company Management):
     * - Extends companies with display_name, VAT/contact/activity/address fields,
     *   fiscal_year_end_month/day, notes, and archived_at_epoch_millis.
     * - Backfills display_name from existing name for all v2 company rows.
     * - Creates accounting_periods and tax_profiles tables with RESTRICT foreign keys.
     * - Backfills NOT_CONFIGURED tax_profiles rows for any existing v2 companies.
     */
    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE companies ADD COLUMN display_name TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE companies ADD COLUMN vat_registration_number TEXT")
            db.execSQL("ALTER TABLE companies ADD COLUMN business_activity TEXT")
            db.execSQL("ALTER TABLE companies ADD COLUMN business_address TEXT")
            db.execSQL("ALTER TABLE companies ADD COLUMN contact_email TEXT")
            db.execSQL("ALTER TABLE companies ADD COLUMN contact_phone TEXT")
            db.execSQL(
                "ALTER TABLE companies ADD COLUMN fiscal_year_end_month INTEGER NOT NULL DEFAULT 12",
            )
            db.execSQL(
                "ALTER TABLE companies ADD COLUMN fiscal_year_end_day INTEGER NOT NULL DEFAULT 31",
            )
            db.execSQL("ALTER TABLE companies ADD COLUMN notes TEXT")
            db.execSQL("ALTER TABLE companies ADD COLUMN archived_at_epoch_millis INTEGER")

            db.execSQL("UPDATE companies SET display_name = name WHERE display_name = ''")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS accounting_periods (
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
                    FOREIGN KEY(company_id) REFERENCES companies(id) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent(),
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS index_accounting_periods_company_id ON accounting_periods(company_id)",
            )
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS index_accounting_periods_company_id_period_name ON accounting_periods(company_id, period_name)",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS index_accounting_periods_company_id_start_date_epoch_day_end_date_epoch_day ON accounting_periods(company_id, start_date_epoch_day, end_date_epoch_day)",
            )

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS tax_profiles (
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
                    FOREIGN KEY(company_id) REFERENCES companies(id) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent(),
            )

            db.execSQL(
                """
                INSERT OR IGNORE INTO tax_profiles (
                    company_id,
                    vat_registration_status,
                    vat_registration_number,
                    taxpayer_classification,
                    income_tax_classification,
                    payroll_tax_applicable,
                    withholding_tax_applicable,
                    e_invoice_applicable,
                    e_receipt_applicable,
                    tax_registration_number,
                    tax_office_code,
                    tax_file_number,
                    verification_status,
                    notes,
                    updated_at_epoch_millis
                )
                SELECT
                    c.id,
                    CASE WHEN COALESCE(s.vat_registered, 0) = 1 THEN 'REGISTERED' ELSE 'NOT_REGISTERED' END,
                    NULL,
                    'UNSPECIFIED',
                    'UNSPECIFIED',
                    0,
                    0,
                    COALESCE(s.e_invoice_enabled, 0),
                    COALESCE(s.e_receipt_enabled, 0),
                    c.tax_registration_number,
                    NULL,
                    NULL,
                    'NOT_CONFIGURED',
                    NULL,
                    c.updated_at_epoch_millis
                FROM companies c
                LEFT JOIN company_settings s ON s.company_id = c.id
                """.trimIndent(),
            )
        }
    }

    /**
     * Upgrades v3 schema to v4 for Milestone M3 (Double-Entry Accounting Engine):
     * - Preserves every existing owner_profile, companies, company_settings, audit_logs,
     *   accounting_periods, and tax_profiles row.
     * - Creates chart_of_accounts, journal_entries, journal_lines, journal_sequences,
     *   journal_reversal_links, accounting_period_closures, and accounting_audit_records
     *   with ON DELETE RESTRICT foreign keys and canonical TEXT decimal amounts.
     */
    val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS chart_of_accounts (
                    id TEXT NOT NULL PRIMARY KEY,
                    company_id TEXT NOT NULL,
                    account_code TEXT NOT NULL,
                    account_name TEXT NOT NULL,
                    description TEXT,
                    parent_account_id TEXT,
                    account_type TEXT NOT NULL,
                    account_subtype TEXT NOT NULL,
                    normal_balance TEXT NOT NULL,
                    is_active INTEGER NOT NULL,
                    is_system_account INTEGER NOT NULL,
                    is_postable INTEGER NOT NULL,
                    created_at_epoch_millis INTEGER NOT NULL,
                    updated_at_epoch_millis INTEGER NOT NULL,
                    FOREIGN KEY(company_id) REFERENCES companies(id) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(parent_account_id) REFERENCES chart_of_accounts(id) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent(),
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS index_chart_of_accounts_company_id ON chart_of_accounts(company_id)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_chart_of_accounts_parent_account_id ON chart_of_accounts(parent_account_id)")
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS index_chart_of_accounts_company_id_account_code ON chart_of_accounts(company_id, account_code)",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS index_chart_of_accounts_company_id_account_type_is_active ON chart_of_accounts(company_id, account_type, is_active)",
            )

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS journal_entries (
                    id TEXT NOT NULL PRIMARY KEY,
                    company_id TEXT NOT NULL,
                    accounting_period_id TEXT NOT NULL,
                    entry_number TEXT,
                    entry_date_epoch_day INTEGER NOT NULL,
                    description TEXT NOT NULL,
                    reference TEXT,
                    status TEXT NOT NULL,
                    source_type TEXT NOT NULL,
                    source_id TEXT,
                    created_by TEXT NOT NULL,
                    created_at_epoch_millis INTEGER NOT NULL,
                    updated_at_epoch_millis INTEGER NOT NULL,
                    posted_at_epoch_millis INTEGER,
                    reversed_entry_id TEXT,
                    FOREIGN KEY(company_id) REFERENCES companies(id) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(accounting_period_id) REFERENCES accounting_periods(id) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent(),
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS index_journal_entries_company_id ON journal_entries(company_id)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_journal_entries_accounting_period_id ON journal_entries(accounting_period_id)")
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS index_journal_entries_company_id_entry_number ON journal_entries(company_id, entry_number)",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS index_journal_entries_company_id_status_entry_date_epoch_day ON journal_entries(company_id, status, entry_date_epoch_day)",
            )

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS journal_lines (
                    id TEXT NOT NULL PRIMARY KEY,
                    journal_entry_id TEXT NOT NULL,
                    company_id TEXT NOT NULL,
                    account_id TEXT NOT NULL,
                    description TEXT,
                    debit_amount TEXT NOT NULL,
                    credit_amount TEXT NOT NULL,
                    currency_code TEXT NOT NULL,
                    exchange_rate TEXT NOT NULL,
                    base_currency_debit TEXT NOT NULL,
                    base_currency_credit TEXT NOT NULL,
                    line_order INTEGER NOT NULL,
                    FOREIGN KEY(journal_entry_id) REFERENCES journal_entries(id) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(company_id) REFERENCES companies(id) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(account_id) REFERENCES chart_of_accounts(id) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent(),
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS index_journal_lines_journal_entry_id ON journal_lines(journal_entry_id)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_journal_lines_company_id_account_id ON journal_lines(company_id, account_id)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_journal_lines_account_id ON journal_lines(account_id)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS journal_sequences (
                    company_id TEXT NOT NULL PRIMARY KEY,
                    next_number INTEGER NOT NULL,
                    updated_at_epoch_millis INTEGER NOT NULL,
                    FOREIGN KEY(company_id) REFERENCES companies(id) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent(),
            )

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS journal_reversal_links (
                    id TEXT NOT NULL PRIMARY KEY,
                    company_id TEXT NOT NULL,
                    original_journal_id TEXT NOT NULL,
                    reversal_journal_id TEXT NOT NULL,
                    reason TEXT NOT NULL,
                    created_by TEXT NOT NULL,
                    created_at_epoch_millis INTEGER NOT NULL,
                    FOREIGN KEY(company_id) REFERENCES companies(id) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(original_journal_id) REFERENCES journal_entries(id) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(reversal_journal_id) REFERENCES journal_entries(id) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent(),
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS index_journal_reversal_links_company_id ON journal_reversal_links(company_id)")
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS index_journal_reversal_links_original_journal_id ON journal_reversal_links(original_journal_id)",
            )
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS index_journal_reversal_links_reversal_journal_id ON journal_reversal_links(reversal_journal_id)",
            )

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS accounting_period_closures (
                    id TEXT NOT NULL PRIMARY KEY,
                    company_id TEXT NOT NULL,
                    accounting_period_id TEXT NOT NULL,
                    action TEXT NOT NULL,
                    closing_date_epoch_day INTEGER NOT NULL,
                    performed_by TEXT NOT NULL,
                    reason TEXT,
                    performed_at_epoch_millis INTEGER NOT NULL,
                    FOREIGN KEY(company_id) REFERENCES companies(id) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(accounting_period_id) REFERENCES accounting_periods(id) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent(),
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS index_accounting_period_closures_company_id_accounting_period_id ON accounting_period_closures(company_id, accounting_period_id)",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS index_accounting_period_closures_accounting_period_id ON accounting_period_closures(accounting_period_id)",
            )

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS accounting_audit_records (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    company_id TEXT NOT NULL,
                    actor TEXT NOT NULL,
                    event_type TEXT NOT NULL,
                    entity_type TEXT NOT NULL,
                    entity_id TEXT NOT NULL,
                    period_id TEXT,
                    details TEXT NOT NULL,
                    timestamp_epoch_millis INTEGER NOT NULL,
                    FOREIGN KEY(company_id) REFERENCES companies(id) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent(),
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS index_accounting_audit_records_company_id_timestamp_epoch_millis ON accounting_audit_records(company_id, timestamp_epoch_millis)",
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS index_accounting_audit_records_entity_id ON accounting_audit_records(entity_id)")
        }
    }

    val ALL: Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
}
