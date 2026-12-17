# Testing — Accountant Pro

## Testing Strategy
- **Unit Tests (JVM):** Pure business logic (`MoneyPrecisionTest`, `PinHasherTest`, `CompanyValidationTest`, `ExampleUnitTest`).
- **Robolectric & Room Tests (JVM, `@Config(sdk = [36])`):** Database constraints, SQLite integrity checks, `MIGRATION_1_2` & `MIGRATION_2_3` verification (`AccountantDatabaseTest`), repository auth & lockout flows (`OwnerAuthRepositoryTest`), multi-company CRUD / workspace switching / overlap-free accounting periods / tax profiles / isolation / archive & delete protection (`CompanyManagementTest`), and Jetpack Compose CUJ UI flows (`AccountantProUiTest`, `ExampleRobolectricTest`).
- **No Emulator / ADB Tests:** All tests execute locally on the JVM without requiring Android instrumented emulators or physical Android hardware.

## Mandatory Acceptance Criteria (Enforced Across Milestones)
- Debits equal credits on all posted journals (M3).
- Trial balance, general ledger, balance sheet, income statement, and tax schedules reconcile (M3–M9).
- Company isolation verified across queries and repositories (enforced & tested in M2).
- Non-destructive migrations tested for every schema increment (`MIGRATION_1_2`, `MIGRATION_2_3` tested).
- Tests are never disabled to achieve a green build, and results are reported strictly from actual test execution.

## Executed M1 & M2 Test Suites
Run via `./gradlew :app:testDebugUnitTest`:
- `ExampleUnitTest`
- `ExampleRobolectricTest`
- `MoneyPrecisionTest`
- `PinHasherTest`
- `CompanyValidationTest` (M2: `CalendarDay` leap/round-trip & `CompanyValidator` rules)
- `AccountantDatabaseTest` (M1 + M2: FKs, unique code, `RESTRICT` FK delete blocking, `MIGRATION_1_2`, `MIGRATION_2_3` preserving M1 records)
- `OwnerAuthRepositoryTest` (M1 regression: setup, PIN verify, lockout, PIN change)
- `CompanyManagementTest` (M2: CRUD, validation, code uniqueness, edit, archive/restore, unsafe delete blocking, persistent switching, cross-company settings/tax/period/audit isolation, non-overlapping periods)
- `AccountantProUiTest` (M1 + M2: setup -> empty dashboard -> navigation -> locking, and multi-company create -> detail tabs -> topbar workspace switching E2E)
