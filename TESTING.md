# Testing — Accountant Pro

## Testing Strategy
- **Unit Tests (JVM):** Pure business logic (`MoneyPrecisionTest`, `PinHasherTest`, `CompanyValidationTest`, `ExampleUnitTest`).
- **Robolectric & Room Tests (JVM, `@Config(sdk = [36])`):** Database constraints, SQLite integrity checks, `MIGRATION_1_2`, `MIGRATION_2_3`, and `MIGRATION_3_4` verification (`AccountantDatabaseTest`), repository auth & lockout flows (`OwnerAuthRepositoryTest`), multi-company CRUD / workspace switching / overlap-free accounting periods / tax profiles / isolation / archive & delete protection (`CompanyManagementTest`), Chart of Accounts hierarchy & guards (`ChartOfAccountsTest`), atomic journal posting & reversal workflows (`JournalPostingAndReversalTest`), General Ledger / Trial Balance / period close-reopen workflows (`AccountingReportsAndPeriodTest`), and Jetpack Compose CUJ UI flows (`AccountantProUiTest`, `ExampleRobolectricTest`).
- **No Emulator / ADB Tests:** All tests execute locally on the JVM without requiring Android instrumented emulators or physical Android hardware.

## Mandatory Acceptance Criteria (Enforced Across Milestones)
- Debits equal credits on all posted journals (enforced & tested in M3).
- Trial balance and general ledger reconcile across posted/reversed entries and exclude drafts (enforced & tested in M3).
- Financial statements and tax schedules reconcile (M4–M9).
- Company isolation verified across queries, postings, periods, and repositories (enforced & tested in M2–M3).
- Non-destructive migrations tested for every schema increment (`MIGRATION_1_2`, `MIGRATION_2_3`, `MIGRATION_3_4` tested).
- Tests are never disabled to achieve a green build, and results are reported strictly from actual test execution.

## Executed M1, M2 & M3 Test Suites (39 Tests Passing)
Run via `./gradlew :app:testDebugUnitTest`:
- `ExampleUnitTest` (1 test)
- `ExampleRobolectricTest` (1 test)
- `MoneyPrecisionTest` (4 tests — M1 decimal `BigDecimal` precision & currency isolation)
- `PinHasherTest` (3 tests — M1 salted PBKDF2-HMAC-SHA256 verification)
- `OwnerAuthRepositoryTest` (1 test — M1 owner setup, PIN verification, lockout, PIN change)
- `CompanyValidationTest` (3 tests — M2 `CalendarDay` leap/round-trip & `CompanyValidator` rules)
- `CompanyManagementTest` (5 tests — M2 CRUD, code uniqueness, archive/restore, unsafe delete blocking, persistent switching, cross-company isolation, non-overlapping periods)
- `AccountantDatabaseTest` (7 tests — M1/M2/M3 FKs, unique constraints, `RESTRICT` FK delete blocking, `MIGRATION_1_2`, `MIGRATION_2_3`, and `MIGRATION_3_4` preserving M1+M2 records and verifying M3 tables)
- `ChartOfAccountsTest` (4 tests — M3 27-account starter initialization idempotency, per-company code uniqueness, circular/cross-company parent rejection, journal/balance delete & deactivation guards)
- `JournalPostingAndReversalTest` (4 tests — M3 draft validation rejections, draft exclusion & per-company sequential numbering, atomic transaction rollback & concurrency/duplicate post blocking, immutable posted entries & 1:1 traceable reversals)
- `AccountingReportsAndPeriodTest` (3 tests — M3 General Ledger opening/movement/normal balance/pagination/draft exclusion, hierarchical Trial Balance reconciliation without parent double-counting, period closing draft/post blocks + audited owner reopen + company isolation)
- `AccountantProUiTest` (3 tests — M1 setup -> empty dashboard -> navigation -> locking; M2 multi-company create -> detail tabs -> topbar switching; M3 company + period creation -> CoA init -> balanced journal post -> immutable detail `JE-000001` -> Trial Balance & General Ledger verification)
