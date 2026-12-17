package com.example.core.model

data class CompanyDraft(
    val legalName: String,
    val displayName: String = "",
    val code: String,
    val legalEntityType: LegalEntityType = LegalEntityType.LIMITED_LIABILITY_COMPANY,
    val commercialRegistrationNumber: String = "",
    val taxRegistrationNumber: String = "",
    val vatRegistrationNumber: String = "",
    val taxOffice: String = "",
    val businessActivity: String = "",
    val businessAddress: String = "",
    val contactEmail: String = "",
    val contactPhone: String = "",
    val baseCurrencyCode: String = "EGP",
    val accountingStandard: AccountingStandard = AccountingStandard.EAS,
    val decimalPrecision: Int = 2,
    val fiscalYearStartMonth: Int = 1,
    val fiscalYearStartDay: Int = 1,
    val fiscalYearEndMonth: Int = 12,
    val fiscalYearEndDay: Int = 31,
    val vatRegistered: Boolean = false,
    val eInvoiceEnabled: Boolean = false,
    val eReceiptEnabled: Boolean = false,
    val notes: String = "",
)

data class AccountingPeriodDraft(
    val fiscalYearLabel: String,
    val periodName: String,
    val startDateIso: String,
    val endDateIso: String,
    val status: AccountingPeriodStatus = AccountingPeriodStatus.OPEN,
    val notes: String = "",
)

data class TaxProfileDraft(
    val vatRegistrationStatus: VatRegistrationStatus = VatRegistrationStatus.NOT_REGISTERED,
    val vatRegistrationNumber: String = "",
    val taxpayerClassification: TaxpayerClassification = TaxpayerClassification.UNSPECIFIED,
    val incomeTaxClassification: IncomeTaxClassification = IncomeTaxClassification.UNSPECIFIED,
    val payrollTaxApplicable: Boolean = false,
    val withholdingTaxApplicable: Boolean = false,
    val eInvoiceApplicable: Boolean = false,
    val eReceiptApplicable: Boolean = false,
    val taxRegistrationNumber: String = "",
    val taxOfficeCode: String = "",
    val taxFileNumber: String = "",
    val verificationStatus: TaxProfileVerificationStatus = TaxProfileVerificationStatus.NOT_CONFIGURED,
    val notes: String = "",
)

object CompanyValidator {
    private val CODE_REGEX = Regex("^[A-Z0-9_-]{2,20}$")
    private val CURRENCY_REGEX = Regex("^[A-Z]{3}$")
    private val TRN_REGEX = Regex("^\\d{9}$")
    private val EMAIL_REGEX = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
    private val PHONE_REGEX = Regex("^[+0-9()\\s-]{6,22}$")
    private val CR_REGEX = Regex("^[A-Za-z0-9/-]{1,24}$")

    fun validateCompanyDraft(draft: CompanyDraft): String? {
        val legalName = draft.legalName.trim()
        if (legalName.length < 2) return "Legal / business name must be at least 2 characters."
        if (legalName.length > 150) return "Legal / business name cannot exceed 150 characters."

        val displayName = draft.displayName.trim()
        if (displayName.isNotEmpty() && displayName.length < 2) {
            return "Display name must be at least 2 characters when provided."
        }

        val normalizedCode = draft.code.trim().uppercase()
        if (!CODE_REGEX.matches(normalizedCode)) {
            return "Company code must be 2–20 uppercase letters, digits, '-' or '_'."
        }

        val currency = draft.baseCurrencyCode.trim().uppercase()
        if (!CURRENCY_REGEX.matches(currency)) {
            return "Base currency must be a 3-letter ISO code (e.g., EGP, USD)."
        }

        val trn = draft.taxRegistrationNumber.trim()
        if (trn.isNotEmpty() && !TRN_REGEX.matches(trn)) {
            return "Tax Registration Number must be 9 digits when provided."
        }

        val vat = draft.vatRegistrationNumber.trim()
        if (vat.isNotEmpty() && !TRN_REGEX.matches(vat)) {
            return "VAT Registration Number must be 9 digits when provided."
        }

        val cr = draft.commercialRegistrationNumber.trim()
        if (cr.isNotEmpty() && !CR_REGEX.matches(cr)) {
            return "Commercial Registration Number contains invalid characters."
        }

        val email = draft.contactEmail.trim()
        if (email.isNotEmpty() && !EMAIL_REGEX.matches(email)) {
            return "Contact email format is invalid."
        }

        val phone = draft.contactPhone.trim()
        if (phone.isNotEmpty() && !PHONE_REGEX.matches(phone)) {
            return "Contact phone format is invalid."
        }

        if (draft.decimalPrecision !in 0..4) {
            return "Decimal precision must be between 0 and 4."
        }

        if (!CalendarDay.isValidDate(2025, draft.fiscalYearStartMonth, draft.fiscalYearStartDay)) {
            return "Invalid financial year start month/day."
        }
        if (!CalendarDay.isValidDate(2025, draft.fiscalYearEndMonth, draft.fiscalYearEndDay)) {
            return "Invalid financial year end month/day."
        }

        return null
    }

    fun validatePeriodDraft(
        draft: AccountingPeriodDraft,
    ): Pair<Pair<CalendarDay, CalendarDay>?, String?> {
        if (draft.fiscalYearLabel.trim().isEmpty()) {
            return null to "Fiscal year label is required (e.g., FY 2026)."
        }
        if (draft.periodName.trim().isEmpty()) {
            return null to "Period name is required (e.g., Q1 2026 or Jan 2026)."
        }
        val start = CalendarDay.parseIsoOrNull(draft.startDateIso)
            ?: return null to "Start date must use valid YYYY-MM-DD format."
        val end = CalendarDay.parseIsoOrNull(draft.endDateIso)
            ?: return null to "End date must use valid YYYY-MM-DD format."
        if (start > end) {
            return null to "Period start date cannot be after end date."
        }
        return (start to end) to null
    }

    fun validateTaxProfileDraft(draft: TaxProfileDraft): String? {
        val trn = draft.taxRegistrationNumber.trim()
        if (trn.isNotEmpty() && !TRN_REGEX.matches(trn)) {
            return "Tax Registration Number must be 9 digits when provided."
        }
        val vat = draft.vatRegistrationNumber.trim()
        if (vat.isNotEmpty() && !TRN_REGEX.matches(vat)) {
            return "VAT Registration Number must be 9 digits when provided."
        }
        return null
    }
}
