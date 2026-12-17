# Regulatory Sources — Accountant Pro

> **Current Implementation Note (M1–M2):** Format checks in M2 (e.g., optional 9-digit Egyptian Tax Registration Number / VAT format validation) are basic data-hygiene checks only and do not imply tax computation or legal certification. Tax schedules and statutory calculations await Milestone M6.

All Egyptian accounting and tax rules implemented in Milestone M6 and beyond must be verified exclusively against official Egyptian authorities and legislation:

1. **Egyptian Tax Authority (ETA):** https://www.eta.gov.eg/
   - Value Added Tax (VAT), Income Tax, Withholding Tax, Payroll Tax, Stamp Duty, e-Invoicing, and e-Receipt SDK/specifications.
2. **Ministry of Finance (MOF):** https://www.mof.gov.eg/
   - Ministerial decrees, executive regulations, tax procedural laws, and fiscal circulars.
3. **Financial Regulatory Authority (FRA):** https://fra.gov.eg/en/
   - Egyptian Accounting Standards (EAS) and non-banking financial reporting rules.

## Verification Policy
- No regulatory rate or filing deadline may be marked `VERIFIED` without documenting the exact law/decree number, article reference, and effective date from the official sources above.
- Until verified in M6, any draft rule template remains explicitly marked `UNVERIFIED`.
