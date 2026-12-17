# Database Schema — Accountant Pro

**Engine:** Room 2.7.0 / SQLite (WAL mode, `PRAGMA foreign_keys = ON`)  
**Current Schema Version:** `4`  
**Schema Export Location:** `app/schemas/com.example.core.database.AccountantDatabase/` (`2.json`, `3.json`, `4.json`)

## Implemented Tables (M1 + M2 + M3)

### 1. `owner_profile`
Stores the single application owner's identity and salted credential hash.
- `id` (`TEXT`, PK) — Fixed `"owner_primary"` for single-owner enforcement
- `display_name` (`TEXT`, NOT NULL)
- `email` (`TEXT`, nullable)
- `firm_name` (`TEXT`, nullable, added in v2)
- `pin_salt` (`TEXT`, NOT NULL) — Hex-encoded 16-byte `SecureRandom` salt
- `pin_hash` (`TEXT`, NOT NULL) — Hex-encoded PBKDF2-HMAC-SHA256 hash
- `biometric_enabled` (`INTEGER`, NOT NULL)
- `auto_lock_timeout_minutes` (`INTEGER`, NOT NULL, default `5`, added in v2)
- `created_at_epoch_millis` (`INTEGER`, NOT NULL)
- `updated_at_epoch_millis` (`INTEGER`, NOT NULL)

### 2. `companies` (Extended in v3)
Authoritative table for isolated client company workspaces.
- `id` (`TEXT`, PK, UUID)
- `code` (`TEXT`, NOT NULL, **UNIQUE INDEX** `index_companies_code`)
- `name` (`TEXT`, NOT NULL) — Legal/business name
- `display_name` (`TEXT`, NOT NULL, added in v3) — Short/workspace label
- `name_ar` (`TEXT`, nullable)
- `legal_entity_type` (`TEXT`, NOT NULL)
- `tax_registration_number` (`TEXT`, nullable, **INDEX** `index_companies_tax_registration_number`)
- `vat_registration_number` (`TEXT`, nullable, added in v3)
- `commercial_registration_number` (`TEXT`, nullable)
- `tax_office` (`TEXT`, nullable)
- `business_activity` (`TEXT`, nullable, added in v3)
- `business_address` (`TEXT`, nullable, added in v3)
- `contact_email` (`TEXT`, nullable, added in v3)
- `contact_phone` (`TEXT`, nullable, added in v3)
- `base_currency_code` (`TEXT`, NOT NULL)
- `fiscal_year_start_month` (`INTEGER`, NOT NULL)
- `fiscal_year_start_day` (`INTEGER`, NOT NULL)
- `fiscal_year_end_month` (`INTEGER`, NOT NULL, added in v3)
- `fiscal_year_end_day` (`INTEGER`, NOT NULL, added in v3)
- `notes` (`TEXT`, nullable, added in v3)
- `is_active` (`INTEGER`, NOT NULL, **INDEX** `index_companies_is_active_is_archived`)
- `is_archived` (`INTEGER`, NOT NULL)
- `archived_at_epoch_millis` (`INTEGER`, nullable, added in v3)
- `created_at_epoch_millis` (`INTEGER`, NOT NULL)
- `updated_at_epoch_millis` (`INTEGER`, NOT NULL)

### 3. `company_settings`
Per-company accounting and Egyptian compliance flags.
- `company_id` (`TEXT`, PK, **FK** -> `companies.id` `ON DELETE CASCADE`)
- `accounting_standard` (`TEXT`, NOT NULL)
- `vat_registered` (`INTEGER`, NOT NULL)
- `e_invoice_enabled` (`INTEGER`, NOT NULL)
- `e_receipt_enabled` (`INTEGER`, NOT NULL)
- `decimal_precision` (`INTEGER`, NOT NULL)
- `lock_period_before_epoch_millis` (`INTEGER`, nullable)
- `updated_at_epoch_millis` (`INTEGER`, NOT NULL)

### 4. `accounting_periods` (Added in v3)
Company-scoped financial period configuration and period book closing status.
- `id` (`TEXT`, PK, UUID)
- `company_id` (`TEXT`, NOT NULL, **FK** -> `companies.id` `ON DELETE RESTRICT`, **INDEX** `index_accounting_periods_company_id`)
- `fiscal_year_label` (`TEXT`, NOT NULL)
- `period_name` (`TEXT`, NOT NULL, **UNIQUE INDEX** `index_accounting_periods_company_id_period_name` on `(company_id, period_name)`)
- `start_date_epoch_day` (`INTEGER`, NOT NULL, **INDEX** `index_accounting_periods_company_id_start_date_epoch_day_end_date_epoch_day` on `(company_id, start_date_epoch_day, end_date_epoch_day)`)
- `end_date_epoch_day` (`INTEGER`, NOT NULL)
- `status` (`TEXT`, NOT NULL — `OPEN` | `CLOSED`)
- `notes` (`TEXT`, nullable)
- `created_at_epoch_millis` (`INTEGER`, NOT NULL)
- `updated_at_epoch_millis` (`INTEGER`, NOT NULL)

### 5. `tax_profiles` (Added in v3)
Company-scoped Egyptian tax registration metadata and verification tracking (metadata only in M2; M6 adds tax rules/rates).
- `company_id` (`TEXT`, PK, **FK** -> `companies.id` `ON DELETE RESTRICT`)
- `vat_registration_status` (`TEXT`, NOT NULL)
- `vat_registration_number` (`TEXT`, nullable)
- `taxpayer_classification` (`TEXT`, NOT NULL)
- `income_tax_classification` (`TEXT`, NOT NULL)
- `payroll_tax_applicable` (`INTEGER`, NOT NULL)
- `withholding_tax_applicable` (`INTEGER`, NOT NULL)
- `e_invoice_applicable` (`INTEGER`, NOT NULL)
- `e_receipt_applicable` (`INTEGER`, NOT NULL)
- `tax_registration_number` (`TEXT`, nullable)
- `tax_office_code` (`TEXT`, nullable)
- `tax_file_number` (`TEXT`, nullable)
- `verification_status` (`TEXT`, NOT NULL — `NOT_CONFIGURED` | `INFORMATION_ENTERED` | `AWAITING_VERIFICATION` | `VERIFIED`)
- `notes` (`TEXT`, nullable)
- `updated_at_epoch_millis` (`INTEGER`, NOT NULL)

### 6. `audit_logs` (Added in v2)
Append-only security and workspace audit trail.
- `id` (`INTEGER`, PK AUTOINCREMENT)
- `company_id` (`TEXT`, nullable, **INDEX** `index_audit_logs_company_id`)
- `actor` (`TEXT`, NOT NULL)
- `action` (`TEXT`, NOT NULL)
- `entity_type` (`TEXT`, NOT NULL)
- `entity_id` (`TEXT`, nullable)
- `summary` (`TEXT`, NOT NULL)
- `timestamp_epoch_millis` (`INTEGER`, NOT NULL, **INDEX** `index_audit_logs_timestamp_epoch_millis`)

### 7. `chart_of_accounts` (Added in v4 — M3)
Per-company hierarchical Chart of Accounts.
- `id` (`TEXT`, PK, UUID)
- `company_id` (`TEXT`, NOT NULL, **FK** -> `companies.id` `ON DELETE RESTRICT`, **INDEX** `index_chart_of_accounts_company_id`)
- `account_code` (`TEXT`, NOT NULL, **UNIQUE INDEX** `index_chart_of_accounts_company_id_account_code`)
- `account_name` (`TEXT`, NOT NULL)
- `description` (`TEXT`, nullable)
- `parent_account_id` (`TEXT`, nullable, **FK** -> `chart_of_accounts.id` `ON DELETE RESTRICT`, **INDEX** `index_chart_of_accounts_parent_account_id`)
- `account_type` (`TEXT`, NOT NULL — `ASSET` | `LIABILITY` | `EQUITY` | `REVENUE` | `EXPENSE`)
- `account_subtype` (`TEXT`, NOT NULL)
- `normal_balance` (`TEXT`, NOT NULL — `DEBIT` | `CREDIT`)
- `is_active` (`INTEGER`, NOT NULL, **INDEX** `index_chart_of_accounts_company_id_account_type_is_active`)
- `is_system_account` (`INTEGER`, NOT NULL)
- `is_postable` (`INTEGER`, NOT NULL)
- `created_at_epoch_millis` (`INTEGER`, NOT NULL)
- `updated_at_epoch_millis` (`INTEGER`, NOT NULL)

### 8. `journal_entries` (Added in v4 — M3)
Company-scoped journal headers (`DRAFT`, `POSTED`, `REVERSED`).
- `id` (`TEXT`, PK, UUID)
- `company_id` (`TEXT`, NOT NULL, **FK** -> `companies.id` `ON DELETE RESTRICT`, **INDEX** `index_journal_entries_company_id`)
- `accounting_period_id` (`TEXT`, NOT NULL, **FK** -> `accounting_periods.id` `ON DELETE RESTRICT`, **INDEX** `index_journal_entries_accounting_period_id`)
- `entry_number` (`TEXT`, nullable, **UNIQUE INDEX** `index_journal_entries_company_id_entry_number`) — Assigned atomically on posting (`JE-000001`)
- `entry_date_epoch_day` (`INTEGER`, NOT NULL, **INDEX** `index_journal_entries_company_id_status_entry_date_epoch_day`)
- `description` (`TEXT`, NOT NULL)
- `reference` (`TEXT`, nullable)
- `status` (`TEXT`, NOT NULL — `DRAFT` | `POSTED` | `REVERSED`)
- `source_type` (`TEXT`, NOT NULL — `MANUAL` | `OPENING_BALANCE` | `ADJUSTMENT` | `REVERSAL`)
- `source_id` (`TEXT`, nullable)
- `created_by` (`TEXT`, NOT NULL)
- `created_at_epoch_millis` (`INTEGER`, NOT NULL)
- `updated_at_epoch_millis` (`INTEGER`, NOT NULL)
- `posted_at_epoch_millis` (`INTEGER`, nullable)
- `reversed_entry_id` (`TEXT`, nullable)

### 9. `journal_lines` (Added in v4 — M3)
Double-entry journal lines storing canonical decimal strings (`TEXT`, never `REAL`).
- `id` (`TEXT`, PK, UUID)
- `journal_entry_id` (`TEXT`, NOT NULL, **FK** -> `journal_entries.id` `ON DELETE RESTRICT`, **INDEX** `index_journal_lines_journal_entry_id`)
- `company_id` (`TEXT`, NOT NULL, **FK** -> `companies.id` `ON DELETE RESTRICT`, **INDEX** `index_journal_lines_company_id_account_id`)
- `account_id` (`TEXT`, NOT NULL, **FK** -> `chart_of_accounts.id` `ON DELETE RESTRICT`, **INDEX** `index_journal_lines_account_id`)
- `description` (`TEXT`, nullable)
- `debit_amount` (`TEXT`, NOT NULL)
- `credit_amount` (`TEXT`, NOT NULL)
- `currency_code` (`TEXT`, NOT NULL)
- `exchange_rate` (`TEXT`, NOT NULL)
- `base_currency_debit` (`TEXT`, NOT NULL)
- `base_currency_credit` (`TEXT`, NOT NULL)
- `line_order` (`INTEGER`, NOT NULL)

### 10. `journal_sequences` (Added in v4 — M3)
Per-company monotonic journal numbering sequence.
- `company_id` (`TEXT`, PK, **FK** -> `companies.id` `ON DELETE RESTRICT`)
- `next_number` (`INTEGER`, NOT NULL)
- `updated_at_epoch_millis` (`INTEGER`, NOT NULL)

### 11. `journal_reversal_links` (Added in v4 — M3)
Enforces one-to-one traceability between an original journal entry and its reversal entry.
- `id` (`TEXT`, PK, UUID)
- `company_id` (`TEXT`, NOT NULL, **FK** -> `companies.id` `ON DELETE RESTRICT`, **INDEX** `index_journal_reversal_links_company_id`)
- `original_journal_id` (`TEXT`, NOT NULL, **FK** -> `journal_entries.id` `ON DELETE RESTRICT`, **UNIQUE INDEX** `index_journal_reversal_links_original_journal_id`)
- `reversal_journal_id` (`TEXT`, NOT NULL, **FK** -> `journal_entries.id` `ON DELETE RESTRICT`, **UNIQUE INDEX** `index_journal_reversal_links_reversal_journal_id`)
- `reason` (`TEXT`, NOT NULL)
- `created_by` (`TEXT`, NOT NULL)
- `created_at_epoch_millis` (`INTEGER`, NOT NULL)

### 12. `accounting_period_closures` (Added in v4 — M3)
Audited log of every period closing (`CLOSED`) and owner reopening (`REOPENED`).
- `id` (`TEXT`, PK, UUID)
- `company_id` (`TEXT`, NOT NULL, **FK** -> `companies.id` `ON DELETE RESTRICT`, **INDEX** `index_accounting_period_closures_company_id_accounting_period_id`)
- `accounting_period_id` (`TEXT`, NOT NULL, **FK** -> `accounting_periods.id` `ON DELETE RESTRICT`, **INDEX** `index_accounting_period_closures_accounting_period_id`)
- `action` (`TEXT`, NOT NULL — `CLOSED` | `REOPENED`)
- `closing_date_epoch_day` (`INTEGER`, NOT NULL)
- `performed_by` (`TEXT`, NOT NULL)
- `reason` (`TEXT`, nullable)
- `performed_at_epoch_millis` (`INTEGER`, NOT NULL)

### 13. `accounting_audit_records` (Added in v4 — M3)
Detailed append-only accounting audit trail covering CoA mutations, drafts, postings, reversals, and period closures.
- `id` (`INTEGER`, PK AUTOINCREMENT)
- `company_id` (`TEXT`, NOT NULL, **FK** -> `companies.id` `ON DELETE RESTRICT`, **INDEX** `index_accounting_audit_records_company_id_timestamp_epoch_millis`)
- `actor` (`TEXT`, NOT NULL)
- `event_type` (`TEXT`, NOT NULL)
- `entity_type` (`TEXT`, NOT NULL)
- `entity_id` (`TEXT`, NOT NULL, **INDEX** `index_accounting_audit_records_entity_id`)
- `period_id` (`TEXT`, nullable)
- `details` (`TEXT`, NOT NULL)
- `timestamp_epoch_millis` (`INTEGER`, NOT NULL)

## Planned Tables (M4–M9)
`customers`, `suppliers`, `invoices`, `invoice_lines`, `payments`, `expenses`, `bank_accounts`, `bank_transactions`, `reconciliations`, `tax_rules`, `tax_returns`, `employees`, `payroll_runs`, `fixed_assets`, `inventory_items`, `documents`, `automation_rules`, `automation_runs`, `ai_conversations`, `backup_records`.
