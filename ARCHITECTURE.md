# Architecture — Accountant Pro

## Architectural Pattern
Accountant Pro follows **MVVM + Repository Pattern** with strict unidirectional data flow:
`Compose UI -> ViewModel (StateFlow) -> Repository -> Room DAOs / Security Stores`

## Package Structure (M1 + M2)
Modules are organized as strict package boundaries inside `:app` to keep AGP 9.1.1 + KSP builds deterministic while preserving clean extraction boundaries for future Gradle subprojects:

- `com.example.core.design` — Light Material 3 theme tokens, bundled fonts, shapes, and reusable ledger components (`LedgerCard`, `StatusBadge`, `MetricPlaceholderCard`, `EmptyStatePanel`, `SectionHeader`).
- `com.example.core.model` — Pure Kotlin domain models (`Money`, `CalendarDay`, `Company`, `CompanySettings`, `TaxProfile`, `CompanyWorkspace`, `AccountingPeriod`, `OwnerProfile`, `AuditLog`), domain enums (including `TaxProfileVerificationStatus`), draft classes, and `CompanyValidator`.
- `com.example.core.security` — `PinHasher` (PBKDF2-HMAC-SHA256), `AndroidKeyStoreCipher` (AES-256-GCM), `SecurityPreferencesStore` (DataStore), `BiometricHelper`.
- `com.example.core.database` — Room `AccountantDatabase` (`CURRENT_VERSION = 3`), entities (`OwnerProfileEntity`, `CompanyEntity`, `CompanySettingsEntity`, `AccountingPeriodEntity`, `TaxProfileEntity`, `AuditLogEntity`), DAOs, `AccountantMigrations` (`MIGRATION_1_2`, `MIGRATION_2_3`), and `DatabaseIntegrityChecker`.
- `com.example.data` — Domain mappers (`Mappers.kt`) and repositories (`OwnerAuthRepository`, `CompanyRepository`, `AuditRepository`).
- `com.example.di` — Manual constructor-injection `AppContainer`.
- `com.example.navigation` — Type-safe `@Serializable` routes (`AccountantRoute`: `Overview`, `Workspaces`, `Modules`, `Security`, `CompanyCreate`, `CompanyEdit`, `CompanyDetail`) and adaptive `AccountantShell` with global active-workspace header & switcher bottom sheet.
- `com.example.feature.auth` — First-run setup and PIN/biometric lock gate.
- `com.example.feature.dashboard` — Dashboard showing active client workspace overview, company-scoped recent audit logs, honest `"—"` metric placeholders until M3–M4, and DB diagnostics.
- `com.example.feature.workspace` — Multi-company management: `WorkspacesScreen`, `CompanyFormScreen`, `CompanyDetailScreen`, `CompanyPeriodAndTaxSections`, and ViewModels (`WorkspaceViewModel`, `CompanyFormViewModel`, `CompanyDetailViewModel`).
- `com.example.feature.modules` — Planned module roadmap explorer.
- `com.example.feature.security` — Owner controls, PIN rotation, integrity runner, and live audit trail.

## Workspace Isolation & Concurrency
- All client-scoped records (`company_settings`, `accounting_periods`, `tax_profiles`, and company `audit_logs`) are partitioned by `company_id` at the DAO and Repository layers rather than relying solely on UI filtering.
- `CompanyRepository.activeWorkspaceId` tracks the selected workspace in memory and seals the active company ID in `SecurityPreferencesStore` so workspace selection survives app lock/relaunch while clearing automatically if a company is archived.
- Multi-table database writes (`createCompany`, `updateCompany`, `archiveCompany`, `restoreCompany`, `createPeriod`, `updatePeriodStatus`, `saveTaxProfile`) execute atomically inside `database.withTransaction`.
- `MainActivity` observes `Lifecycle.Event.ON_STOP` and `ON_START` to enforce inactivity auto-lock.
