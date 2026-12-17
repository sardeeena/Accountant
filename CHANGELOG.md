# Changelog — Accountant Pro

## [0.3.0-m3] - 2026-12-17 (Milestone M3: Double-Entry Accounting Engine)
### Added
- Room schema upgrade to **v4** (`AccountantDatabase.CURRENT_VERSION = 4`) with non-destructive `MIGRATION_3_4`, exported `4.json`, and 7 new accounting tables: `chart_of_accounts`, `journal_entries`, `journal_lines`, `journal_sequences`, `journal_reversal_links`, `accounting_period_closures`, and `accounting_audit_records`.
- Per-company `ChartOfAccountsRepository` with idempotent 27-account EAS starter initialization (including contra-asset `1220` Accumulated Depreciation `CREDIT`), parent/child hierarchy & cycle validation, and journal/balance delete & deactivation guards.
- Authoritative `AccountingPostingEngine` (`Mutex` + `database.withTransaction`) and `JournalRepository` implementing balanced `BigDecimal` draft validation, atomic per-company sequential numbering (`JE-000001`), immutable `POSTED` entries, 1:1 traceable reversals (`REVERSED` + `journal_reversal_links`), and audited period closing/reopening (`closePeriod` / `reopenPeriod`).
- Deterministic `AccountingReportService` generating General Ledger (opening/movement/closing/running balances, pagination, draft exclusion), hierarchical Trial Balance (reconciled without double-counting parent rows), and live non-fabricated Dashboard metrics when posted journals exist (`"—"` when zero posted entries).
- Accounting Hub navigation tab & screens (`AccountingHubScreen`, `ChartOfAccountsScreen`, `JournalListScreen`, `JournalEditorScreen`, `JournalDetailScreen`, `GeneralLedgerScreen`, `TrialBalanceScreen`), plus M3 period close/reopen integration in `CompanyDetailScreen`.
- Added `ChartOfAccountsTest`, `JournalPostingAndReversalTest`, `AccountingReportsAndPeriodTest`, `MIGRATION_3_4` test in `AccountantDatabaseTest`, and M3 E2E Compose UI test in `AccountantProUiTest` (39/39 passing).

## [0.2.0-m2] - 2026-12-17 (Milestone M2: Multi-Company Management)
### Added
- Room schema upgrade to **v3** (`AccountantDatabase.CURRENT_VERSION = 3`) with non-destructive `MIGRATION_2_3`, exported `3.json`, `accounting_periods`, `tax_profiles`, and extended `companies` metadata (`display_name`, VAT number, activity, address, contact info, financial year end date, notes, `archived_at_epoch_millis`).
- Multi-company workspace CRUD & lifecycle in `CompanyRepository`: validated company creation, profile & settings updates, case-insensitive unique code checks, safe archive/restore (auto-clearing active selection if archived), and `attemptDeleteCompany` protection.
- Persistent active workspace switching (`SecurityPreferencesStore` active ID sealing, top app bar Workspace Switcher bottom sheet, and Dashboard active company summary with `"—"` placeholders for future M3–M4 metrics).
- `WorkspacesScreen` (search by name/code/TRN/CR and `Active`/`Archived`/`All` filtering), `CompanyFormScreen`, and `CompanyDetailScreen` (Profile, Periods, Tax Profile, Audit Log tabs).
- Pure-Kotlin Gregorian `CalendarDay` utility and `CompanyValidator`, non-overlapping per-company accounting period configuration, and Egyptian tax profile configuration (`NOT_CONFIGURED` to `VERIFIED` metadata tracking).
- `CompanyValidationTest`, `CompanyManagementTest`, expanded `AccountantDatabaseTest` (`MIGRATION_2_3` + `RESTRICT` FK tests), and expanded `AccountantProUiTest` (E2E multi-company creation and switching).

## [0.1.0-m1] - 2026-12-17 (Milestone M1: Foundation)
### Added
- Native Android project setup (`Accountant Pro`, `com.aistudio.accountantpro.egxkpz`), custom adaptive launcher icon, and bundled local typography (`Plus Jakarta Sans`, `Inter`, `JetBrains Mono`).
- Material Design 3 light institutional theme (`#245A81` Primary, `#193B56` Secondary, `#F5F7FA` Background, `#FFFFFF` Surface, `#16805D` Success, `#D39E36` Accent).
- Responsive `AccountantShell` using type-safe Navigation Compose (`NavigationBar` on phones, `NavigationRail` on tablets/foldables) with Overview, Workspaces, Modules, and Office & Security hubs.
- Single-owner authentication foundation: first-run setup, PBKDF2-HMAC-SHA256 PIN hashing, lockout protection, AndroidX `BiometricPrompt`, lifecycle auto-lock, and PIN rotation.
- Android Keystore AES-256-GCM cipher (`AndroidKeyStoreCipher`) and DataStore security preferences.
- Room `AccountantDatabase` (v2) with `owner_profile`, `companies`, `company_settings`, `audit_logs`, `MIGRATION_1_2`, exported schema JSON, WAL mode, `PRAGMA foreign_keys = ON`, and `DatabaseIntegrityChecker`.
- `Money` value class backed strictly by `BigDecimal`.
- Unit, Room migration, repository, and Robolectric Compose UI test suites plus full project documentation suite.
