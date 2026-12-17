# Project Specification — Accountant Pro

## 1. Product Identity
- **Product Name:** Accountant Pro
- **Target Market:** Egypt
- **Primary Language:** English (with Arabic/RTL localization readiness via nullable Arabic fields and `supportsRtl="true"`)
- **Target User:** Single professional accountant managing multiple isolated client companies
- **Theme:** Light Material 3 (`#245A81` Primary, `#193B56` Secondary, `#F5F7FA` Background, `#FFFFFF` Surface, `#16805D` Success, `#D39E36` Accent, `#64748B` Secondary Text, `#E2E8F0` Borders)

## 2. Implemented Scope

### Milestone M1 — Foundation
1. Native Android project configuration (`compileSdk 36`, `targetSdk 36`, `minSdk 24`, unique `applicationId = com.aistudio.accountantpro.egxkpz`).
2. Custom adaptive launcher icon and bundled Google Fonts (`Plus Jakarta Sans`, `Inter`, `JetBrains Mono`).
3. Material 3 light institutional design system (`AccountantProTheme`, `LedgerCard`, `StatusBadge`, `MetricPlaceholderCard`, `EmptyStatePanel`).
4. Responsive Navigation Shell (`NavigationBar` on compact screens, `NavigationRail` on >= 600dp tablets/foldables) with type-safe Navigation Compose routes.
5. Single-owner authentication foundation: first-run setup, PBKDF2-HMAC-SHA256 PIN verification, brute-force cooldown lockout, optional `BiometricPrompt`, and lifecycle background auto-lock.
6. Local Room / SQLite database with `PRAGMA foreign_keys = ON`, WAL mode, schema JSON export, `MIGRATION_1_2`, and live `PRAGMA integrity_check` + `PRAGMA foreign_key_check`.
7. Exact `BigDecimal`-backed `Money` value type (`com.example.core.model.Money`).

### Milestone M2 — Multi-Company Management
1. Full isolated client company lifecycle: validated creation (`CompanyDraft`), profile & accounting settings editing (`LEGAL_NAME`, `DISPLAY_NAME`, unique case-insensitive `CODE`, Egyptian entity type, optional 9-digit TRN/VAT/CR/tax office, base currency, EAS/EAS_SME, decimal precision, financial year start/end), archive, restore, and unsafe permanent-deletion blocking (`DeleteCompanyResult.Blocked`).
2. Workspace list (`WorkspacesScreen`) with live search across name/display name/code/TRN/CR and status filtering (`Active`, `Archived`, `All`).
3. Persistent active workspace switching (`CompanyRepository.switchWorkspace`, top app bar Workspace Switcher bottom sheet, Dashboard overview integration, and automatic clearing when the selected company is archived).
4. Workspace Detail hub (`CompanyDetailScreen`) with 4 isolated tabs: **Profile**, **Periods**, **Tax Profile**, and **Audit Log**.
5. Company-scoped Accounting Period Configuration (`accounting_periods` with `CalendarDay` pure-Kotlin date handling, `OPEN` / `CLOSED` configuration state, and non-overlapping date range enforcement per company).
6. Company-scoped Egyptian Tax Profile configuration (`tax_profiles` tracking VAT status, taxpayer & income tax classification, payroll/withholding/e-Invoice/e-Receipt applicability, TRN/VAT/tax-office/file metadata, and explicit `verification_status` without inventing tax calculations).
7. Room schema upgrade to version `3` via non-destructive `MIGRATION_2_3`, preserving M1 owner, company, settings, and audit records.

## 3. Planned Milestones (Not Yet Implemented)
- **M3:** Chart of accounts, double-entry journals, general ledger, trial balance, accounting period book closing & locks, reversals.
- **M4:** Customers, suppliers, invoicing, purchases, expenses, banking, reconciliation.
- **M5:** Excel & Office Center (XLSX/CSV/PDF/DOCX import/export).
- **M6:** Egyptian Tax Engine & ETA e-Invoice/e-Receipt architecture.
- **M7:** Gemini AI Accounting Assistants with mandatory human approval.
- **M8:** WorkManager Automation Engine.
- **M9:** Financial Statements & Analytics Suite.
- **M10:** Full security/SQLCipher audit, encrypted backup/restore, release hardening.
