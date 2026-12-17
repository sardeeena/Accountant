# Accountant Pro

**Accountant Pro** is a native Android accounting application designed for one professional accountant managing multiple Egyptian companies and clients inside isolated local-first workspaces.

> **Current Status:** Milestones **M1 (Foundation)** and **M2 (Multi-Company Management)** are implemented. Milestones M3–M10 are planned and documented below.

## Core Design & Architecture Principles
- **Native Stack:** Kotlin, Jetpack Compose, Material Design 3 (light theme default), Room / SQLite, Coroutines & Flow, DataStore, and Navigation Compose.
- **Financial Precision:** Monetary calculations use `java.math.BigDecimal` (`Money`) exclusively; floating-point (`Float`/`Double`) arithmetic is prohibited.
- **Company Isolation:** Client companies are isolated workspaces scoped by `company_id` across Room tables, DAOs, repositories, active workspace switching, accounting periods, tax profiles, and audit logs.
- **Egyptian Compliance First:** Built around Egyptian Accounting Standards (EAS) and official ETA/MOF/FRA regulatory tracking (zero invented tax rates; M2 tax profiles track metadata only until M6).
- **Single-Owner Security:** PBKDF2-HMAC-SHA256 salted PIN hashing, optional AndroidX `BiometricPrompt`, Android Keystore AES-256-GCM metadata sealing, background auto-lock, and SQLite integrity verification.

## Documentation Index
| Document | Purpose |
| :--- | :--- |
| [PROJECT_SPECIFICATION.md](PROJECT_SPECIFICATION.md) | Product identity, implemented scope (M1–M2), planned milestones (M3–M10) |
| [ARCHITECTURE.md](ARCHITECTURE.md) | Package layering, dependency flow, state management |
| [DATABASE_SCHEMA.md](DATABASE_SCHEMA.md) | Implemented M1–M2 Room schema (v3) and planned M3–M9 entities |
| [DATABASE_MIGRATIONS.md](DATABASE_MIGRATIONS.md) | Migration strategy, `MIGRATION_1_2`, `MIGRATION_2_3`, and schema export |
| [ACCOUNTING_RULES.md](ACCOUNTING_RULES.md) | Decimal arithmetic rules, M2 period config vs M3 book closing rules |
| [EGYPTIAN_TAX_COMPLIANCE.md](EGYPTIAN_TAX_COMPLIANCE.md) | M2 Egyptian tax profile metadata vs planned M6 regulatory tax engine |
| [REGULATORY_SOURCES.md](REGULATORY_SOURCES.md) | Official Egyptian regulatory authorities & verification rules |
| [EXCEL_INTEGRATION.md](EXCEL_INTEGRATION.md) | Planned 10-step Excel & Office Center workflow (M5) |
| [AI_INTEGRATION.md](AI_INTEGRATION.md) | Planned Gemini accounting assistants & guardrails (M7) |
| [AUTOMATION_ENGINE.md](AUTOMATION_ENGINE.md) | Planned WorkManager automation triggers & actions (M8) |
| [SECURITY.md](SECURITY.md) | Threat model, M1–M2 controls, and known limitations |
| [BACKUP_AND_RECOVERY.md](BACKUP_AND_RECOVERY.md) | Backup exclusions in M1–M2 and encrypted backup plan (M10) |
| [TESTING.md](TESTING.md) | Executed unit, Room migration, repository, and Robolectric UI tests |
| [RELEASE_GUIDE.md](RELEASE_GUIDE.md) | Build variants, signing config protection, and release checklist |
| [CHANGELOG.md](CHANGELOG.md) | Milestone release history |
| [ROADMAP.md](ROADMAP.md) | Phased delivery roadmap M1–M10 |
