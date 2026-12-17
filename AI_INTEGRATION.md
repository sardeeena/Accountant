# AI Integration — Accountant Pro

> **Milestone Status:** Planned for **Milestone M7**. No live Gemini AI calls are active in M1.

## Planned AI Capabilities (M7)
1. AI Accountant (natural-language queries & draft journal suggestions)
2. AI Tax Assistant (explanations grounded in verified Egyptian tax rules)
3. AI Auditor (anomaly & duplicate detection)
4. AI Excel Analyst (workbook analysis & mapping assistance)
5. AI Invoice Assistant (invoice & receipt OCR extraction)
6. AI Financial Analyst (variance & cash flow commentary)
7. AI Payroll Assistant
8. AI Report Writer
9. AI Office Assistant

## Non-Negotiable Guardrails
- **Never fabricate financial numbers or legal rules.**
- **Never let AI compute authoritative balances:** All ledger, trial balance, VAT, and statement figures come deterministically from Room + `BigDecimal` accounting services.
- **Company Isolation:** Prompts and context windows are strictly scoped to one active `company_id`.
- **Mandatory Approval Gate:** AI can only propose drafts; nothing is posted or modified without explicit owner confirmation.
- **No Embedded API Keys:** No Gemini API keys are stored in source code or shipped inside the APK. When M7 is implemented, Firebase AI Logic (with App Check) or a server-side proxy will be provisioned.
