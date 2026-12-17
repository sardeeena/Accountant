# Database Migrations — Accountant Pro

## Policy
- **Destructive migrations are strictly prohibited.** `fallbackToDestructiveMigration()` must never be enabled in `AccountantDatabase`.
- Every schema change increments `AccountantDatabase.CURRENT_VERSION`, adds an explicit `Migration(from, to)` object to `AccountantMigrations.ALL`, exports a Room schema JSON to `app/schemas/`, and adds a dedicated migration test.

## Migration History

### Version 1 -> Version 2 (`AccountantMigrations.MIGRATION_1_2`)
- **Implemented:** Yes (verified in `AccountantDatabaseTest`)
- **Changes:**
  1. `ALTER TABLE owner_profile ADD COLUMN firm_name TEXT`
  2. `ALTER TABLE owner_profile ADD COLUMN auto_lock_timeout_minutes INTEGER NOT NULL DEFAULT 5`
  3. Created `audit_logs` table with `id` autoincrement primary key and indexes on `company_id` and `timestamp_epoch_millis`.
- **Verification:** `AccountantDatabaseTest.migration 1 to 2 upgrades v1 schema and preserves owner data` creates a v1 SQLite database with sample `owner_profile` data, runs `MIGRATION_1_2.migrate(db)`, and verifies preserved row data, default values, and new table existence.

### Version 2 -> Version 3 (`AccountantMigrations.MIGRATION_2_3`)
- **Implemented:** Yes (verified in `AccountantDatabaseTest`, exported as `3.json`)
- **Changes:**
  1. Extended `companies` with `display_name`, `vat_registration_number`, `business_activity`, `business_address`, `contact_email`, `contact_phone`, `fiscal_year_end_month` (`DEFAULT 12`), `fiscal_year_end_day` (`DEFAULT 31`), `notes`, and `archived_at_epoch_millis`.
  2. Backfilled `display_name = name` for all existing v2 `companies` rows.
  3. Created `accounting_periods` table with `FOREIGN KEY(company_id) REFERENCES companies(id) ON DELETE RESTRICT`, unique `(company_id, period_name)`, and date-range lookup index.
  4. Created `tax_profiles` table with `FOREIGN KEY(company_id) REFERENCES companies(id) ON DELETE RESTRICT`.
  5. Backfilled initial `tax_profiles` rows (carrying `vat_registered`, `e_invoice_enabled`, `e_receipt_enabled`, and `tax_registration_number`, defaulting `verification_status` to `NOT_CONFIGURED`) for all pre-existing v2 companies.
- **Verification:** `AccountantDatabaseTest.migration 2 to 3 preserves M1 owner, companies, settings, and audit logs while creating v3 tables` constructs a v2 database with owner, company, settings, and audit records, runs `MIGRATION_2_3.migrate(db)`, and verifies full preservation, backfills, and new schema objects.

### Version 3 -> Version 4 (`AccountantMigrations.MIGRATION_3_4`)
- **Implemented:** Yes (verified in `AccountantDatabaseTest`, exported as `4.json`)
- **Changes:**
  1. Preserves every existing record across `owner_profile`, `companies`, `company_settings`, `audit_logs`, `accounting_periods`, and `tax_profiles`.
  2. Creates `chart_of_accounts` with `ON DELETE RESTRICT` foreign keys to `companies(id)` and self-referencing `chart_of_accounts(id)`, unique `(company_id, account_code)` index, and type/active lookup indexes.
  3. Creates `journal_entries` with `ON DELETE RESTRICT` foreign keys to `companies(id)` and `accounting_periods(id)`, unique `(company_id, entry_number)` index, and status/date lookup indexes.
  4. Creates `journal_lines` with `ON DELETE RESTRICT` foreign keys to `journal_entries(id)`, `companies(id)`, and `chart_of_accounts(id)` using canonical decimal `TEXT` columns (`debit_amount`, `credit_amount`, `exchange_rate`, `base_currency_debit`, `base_currency_credit`).
  5. Creates `journal_sequences`, `journal_reversal_links` (unique `original_journal_id` and `reversal_journal_id` indexes), `accounting_period_closures`, and `accounting_audit_records`.
- **Verification:** `AccountantDatabaseTest.migration 3 to 4 preserves all M1 and M2 records and creates M3 double-entry tables` constructs a v3 SQLite database populated with owner, company, settings, period, tax profile, and audit records, executes `MIGRATION_3_4.migrate(db)`, and verifies every preserved row alongside functional integrity checks on all 7 new M3 tables.
