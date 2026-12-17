# Automation Engine — Accountant Pro

> **Milestone Status:** Planned for **Milestone M8**. Not implemented in M1.

## Planned Architecture
- **Scheduler:** Android `WorkManager` for periodic and deferred background execution (`PeriodicWorkRequest` / `OneTimeWorkRequest`).
- **Triggers:** Invoice overdue, payment received, expense recorded, bank statement imported, unmatched transaction detected, month-end close reminder, tax deadline approaching, recurring transaction due, scheduled backup, unusual financial activity.
- **Actions:** Reminders, draft invoice creation, journal entry suggestions, categorization, report generation, local notifications, backup triggers, reconciliation checklists, daily/monthly summaries.
- **Reliability Guarantees:** Idempotency keys per rule + period, persisted execution history (`automation_runs`), explicit retry policies, and non-blocking error reporting.
