# Database Schema — Accountant Pro

**Engine:** Room 2.7.0 / SQLite (WAL mode, `PRAGMA foreign_keys = ON`)  
**Current Schema Version:** `3`  
**Schema Export Location:** `app/schemas/com.example.core.database.AccountantDatabase/` (`2.json`, `3.json`)

## Implemented Tables (M1 + M2)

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
Company-scoped financial period configuration (non-overlapping dates per company).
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

## Planned Tables (M3–M9)
`chart_of_accounts`, `journal_entries`, `journal_lines`, `customers`, `suppliers`, `invoices`, `invoice_lines`, `payments`, `expenses`, `bank_accounts`, `bank_transactions`, `reconciliations`, `tax_rules`, `tax_returns`, `employees`, `payroll_runs`, `fixed_assets`, `inventory_items`, `documents`, `automation_rules`, `automation_runs`, `ai_conversations`, `backup_records`.
