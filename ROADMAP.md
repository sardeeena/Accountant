# Roadmap — Accountant Pro

| Milestone | Scope | Status |
| :--- | :--- | :--- |
| **M1 — Foundation** | Project setup, light design system, responsive navigation shell, single-owner auth, Room v2 DB + `MIGRATION_1_2`, `Company` & `Money` foundations, documentation | **Completed** |
| **M2 — Multi-Company Management** | Company CRUD & search/filter, persistent workspace switching, company settings UI, Egyptian tax profile metadata, non-overlapping accounting periods, Room v3 + `MIGRATION_2_3`, cross-company isolation & archive/restore tests | **Completed** |
| **M3 — Accounting Engine** | Per-company Chart of Accounts (27-account EAS starter + hierarchy/guards), double-entry draft/posted/reversed journals, `Mutex`-serialized `AccountingPostingEngine`, immutable posted entries, 1:1 traceable reversals, General Ledger, Trial Balance, period closing locks & audited reopening, Room v4 + `MIGRATION_3_4` | **Completed** |
| **M4 — Invoices & Banking** | Customers, suppliers, sales & purchases, payments, expenses, bank accounts, statement reconciliation | Planned |
| **M5 — Excel & Office Center** | 10-step XLSX/CSV import workflow, formatted Excel/PDF/DOCX exports | Planned |
| **M6 — Egyptian Tax Engine** | Versioned ETA/MOF/FRA rules (VAT, Income, Payroll, Withholding, Stamp), ETA e-Invoice/e-Receipt architecture | Planned |
| **M7 — AI Accounting Suite** | Gemini assistants (Accountant, Tax, Auditor, Excel, OCR) with strict approval gates & zero fabricated numbers | Planned |
| **M8 — Automation Engine** | WorkManager rules, overdue reminders, recurring drafts, tax deadline alerts, scheduled jobs | Planned |
| **M9 — Financial Reporting** | Balance Sheet, Income Statement, Cash Flow, AR/AP, VAT & Asset schedules with drill-down | Planned |
| **M10 — Production Hardening** | SQLCipher DB encryption, encrypted backup/restore, performance & regression audit, release signing | Planned |
