# Accounting Rules — Accountant Pro

## Enforced Foundation & Workspace Rules (M1–M2)
1. **Exact Decimal Arithmetic:** All monetary values use `com.example.core.model.Money`, backed exclusively by `java.math.BigDecimal` with `RoundingMode.HALF_UP` and ISO 4217 currency code validation. Floating-point `Float` and `Double` are prohibited for money.
2. **Currency Isolation:** Adding or subtracting `Money` instances with mismatched currency codes throws `IllegalArgumentException`.
3. **Company Workspace Isolation:** Each client company is identified by a unique internal code (`UPPER(code)` uniqueness enforced) and isolated by `company_id` across `company_settings`, `accounting_periods`, `tax_profiles`, and company-scoped `audit_logs`.
4. **Non-Overlapping Accounting Period Configuration (M2):** Periods use pure-Gregorian `CalendarDay` (`epochDay`) with `startDateEpochDay <= endDateEpochDay` and database/repository overlap checks within the same `company_id`. Same date ranges across distinct client companies are permitted and remain completely isolated.
   - **Important Scope Distinction:** M2 period `OPEN` / `CLOSED` flags represent period configuration state only; transaction posting locks and formal period-end closing entries activate in **M3**.
5. **No Silent Record Deletion:** Companies with configuration, periods, tax profiles, or audit trail history cannot be permanently deleted; archiving (`is_archived = true`) is enforced instead (`ON DELETE RESTRICT` + `CompanyRepository.attemptDeleteCompany`).

## Mandatory Rules for Upcoming Accounting Engine (M3–M9)
1. **Double-Entry Balance:** Every posted journal entry must satisfy `SUM(debits) == SUM(credits)` using exact `BigDecimal` comparison (`compareTo == 0`).
2. **Draft vs Posted Isolation:** Draft journal entries never affect trial balances, general ledgers, or financial statements.
3. **Immutability of Posted Entries:** Posted entries cannot be silently edited or deleted. Corrections must be recorded via traceable reversal/adjustment entries.
4. **Closed Period Protection:** Posting, editing, or back-dating into closed accounting periods is blocked at the domain and database transaction layers.
5. **Company Isolation:** Every accounting entity row carries a non-null `company_id` foreign key. Consolidated reports are generated only when explicitly requested.
6. **Transactional Integrity:** Multi-line journal postings, invoice postings, and period closings execute inside atomic database transactions.
