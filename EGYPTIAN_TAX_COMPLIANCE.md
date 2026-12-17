# Egyptian Tax Compliance — Accountant Pro

> **Milestone Status:**  
> - **M1:** Added company Egyptian registration identifiers (`tax_registration_number`, `commercial_registration_number`, `tax_office`) and company flags (`accounting_standard`, `vat_registered`, `e_invoice_enabled`, `e_receipt_enabled`).  
> - **M2:** Added company-scoped `tax_profiles` tracking VAT registration status, optional VAT number, taxpayer classification, income tax classification, payroll/withholding/e-Invoice/e-Receipt applicability, tax office/file metadata, and explicit `verification_status` (`Not Configured`, `Information Entered`, `Awaiting Verification`, `Verified`).  
> - **M2 Boundary:** Entering or marking a tax profile in M2 tracks company configuration metadata **only**. It does **not** perform tax rate lookups, VAT/income tax calculations, or ETA API submissions, nor claim legal compliance certification.  
> - **M6 (Planned):** Versioned regulatory tax rules, schedules, and ETA e-Invoice/e-Receipt compliance engine.

## Mandatory Compliance Principles
1. **No Invented Tax Rates:** Tax rates, brackets, exemptions, and penalties must never be hardcoded or guessed without verified legal citations.
2. **Verification Gating (M2 Tax Profile & M6 Rules Engine):** Every tax rule record (M6) will track `tax_type`, `taxpayer_classification`, `legal_reference`, `effective_date`, `expiry_date`, `calculation_methodology`, `verification_status` (`VERIFIED` vs `UNVERIFIED`), `test_cases`, and `version_history`. Until M6 rules are verified, no automatic tax calculations are performed.
3. **No Uniform VAT Assumption:** Different goods, services, exemptions, schedule taxes, and zero-rated exports will be modeled separately rather than applying one VAT rate across all transactions.
4. **Accounting vs Taxable Profit:** Corporate income tax calculations (M6) will maintain an explicit reconciliation bridge from EAS accounting profit to taxable profit (non-deductible expenses, tax depreciation differences, carried-forward losses).
5. **ETA e-Invoicing & e-Receipts:** M6 will implement document schema validation, UUID tracking, and submission status workflows. No claim of live ETA submission will be made without official authorization, signing certificates, and verified integration tests.
