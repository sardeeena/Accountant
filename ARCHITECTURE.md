# Architecture — Accountant Pro

## Architectural Pattern
Accountant Pro follows **MVVM + Repository Pattern** with strict unidirectional data flow:
`Compose UI -> ViewModel (StateFlow) -> Repository -> Room DAOs / Security Stores`

## Package Structure (M1 + M2 + M3)
Modules are organized as strict package boundaries inside `:app` to keep AGP 9.1.1 + KSP builds deterministic while preserving clean extraction boundaries for future Gradle subprojects:

- `com.example.core.design` — Light Material 3 theme tokens, bundled fonts, shapes, and reusable ledger components (`LedgerCard`, `StatusBadge`, `MetricPlaceholderCard`, `EmptyStatePanel`, `SectionHeader`).
- `com.example.core.model` — Pure Kotlin domain models (`Money`, `CalendarDay`, `Company`, `CompanySettings`, `TaxProfile`, `CompanyWorkspace`, `AccountingPeriod`, `OwnerProfile`, `AuditLog`, `ChartOfAccount`, `JournalEntry`, `JournalLine`, `JournalReversalLink`, `AccountingPeriodClosure`, `AccountingAuditRecord`, `GeneralLedgerReport`, `TrialBalanceReport`, `DashboardAccountingSummary`), domain enums, draft models, `CompanyValidator`, and `AccountingValidator`.
- `com.example.core.security` — `PinHasher` (PBKDF2-HMAC-SHA256), `AndroidKeyStoreCipher` (AES-256-GCM), `SecurityPreferencesStore` (DataStore), `BiometricHelper`.
- `com.example.core.database` — Room `AccountantDatabase` (`CURRENT_VERSION = 4`), entities (`OwnerProfileEntity`, `CompanyEntity`, `CompanySettingsEntity`, `AccountingPeriodEntity`, `TaxProfileEntity`, `AuditLogEntity`, `ChartOfAccountEntity`, `JournalEntryEntity`, `JournalLineEntity`, `JournalSequenceEntity`, `JournalReversalLinkEntity`, `AccountingPeriodClosureEntity`, `AccountingAuditRecordEntity`), DAOs, `AccountantMigrations` (`MIGRATION_1_2`, `MIGRATION_2_3`, `MIGRATION_3_4`), and `DatabaseIntegrityChecker`.
- `com.example.data` — Domain mappers (`Mappers.kt`), repositories (`OwnerAuthRepository`, `CompanyRepository`, `AuditRepository`, `ChartOfAccountsRepository`, `JournalRepository`), `AccountingPostingEngine`, and `AccountingReportService`.
- `com.example.di` — Manual constructor-injection `AppContainer`.
- `com.example.navigation` — Type-safe `@Serializable` routes (`AccountantRoute`: `Overview`, `Workspaces`, `Accounting`, `Modules`, `Security`, `CompanyCreate`, `CompanyEdit`, `CompanyDetail`, `ChartOfAccounts`, `JournalList`, `JournalEditor`, `JournalDetail`, `GeneralLedger`, `TrialBalance`) and adaptive `AccountantShell` with global active-workspace header & switcher bottom sheet.
- `com.example.feature.auth` — First-run setup and PIN/biometric lock gate.
- `com.example.feature.dashboard` — Dashboard showing active client workspace overview, company-scoped recent audit logs, live M3 Revenue/Expenses/Net Profit/Cash & Bank metrics derived solely from posted journals (`"—"` when zero posted entries), and DB diagnostics.
- `com.example.feature.workspace` — Multi-company management: `WorkspacesScreen`, `CompanyFormScreen`, `CompanyDetailScreen`, `CompanyPeriodAndTaxSections` (integrating M3 period close/reopen via `AccountingPostingEngine`), and ViewModels.
- `com.example.feature.accounting` — Double-entry accounting UI & ViewModels: `AccountingHubScreen`, `ChartOfAccountsScreen`, `ChartAccountEditorDialog`, `JournalListScreen`, `JournalEditorScreen`, `JournalDetailScreen`, `GeneralLedgerScreen`, `TrialBalanceScreen`, and `AccountingFormatters`.
- `com.example.feature.modules` — Module status & roadmap explorer (M1–M3 active, M4–M10 planned).
- `com.example.feature.security` — Owner controls, PIN rotation, integrity runner, and live audit trail.

## Workspace Isolation & Concurrency
- All client-scoped records (`company_settings`, `accounting_periods`, `tax_profiles`, `chart_of_accounts`, `journal_entries`, `journal_lines`, `journal_sequences`, `journal_reversal_links`, `accounting_period_closures`, `accounting_audit_records`, and company `audit_logs`) are partitioned by `company_id` at the DAO, Repository, and Engine layers.
- `CompanyRepository.activeWorkspaceId` tracks the selected workspace in memory and seals the active company ID in `SecurityPreferencesStore` so workspace selection survives app lock/relaunch while clearing automatically if a company is archived.
- `AccountingPostingEngine` serializes journal posting, reversal, period closing, and period reopening under an in-process `Mutex` combined with Room `database.withTransaction` and conditional atomic `UPDATE` guards.
- `MainActivity` observes `Lifecycle.Event.ON_STOP` and `ON_START` to enforce inactivity auto-lock.
