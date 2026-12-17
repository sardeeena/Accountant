package com.example.core.model

enum class LegalEntityType(val displayName: String) {
    SOLE_PROPRIETORSHIP("Sole Proprietorship"),
    PARTNERSHIP("General Partnership"),
    LIMITED_PARTNERSHIP("Limited Partnership"),
    LIMITED_LIABILITY_COMPANY("Limited Liability Company (LLC)"),
    ONE_PERSON_COMPANY("One-Person Company"),
    JOINT_STOCK_COMPANY("Joint Stock Company (JSC)"),
    FOREIGN_BRANCH("Foreign Branch"),
    NON_PROFIT_ASSOCIATION("Non-Profit / Association"),
    ;

    companion object {
        fun fromStorage(raw: String): LegalEntityType =
            entries.firstOrNull { it.name == raw } ?: LIMITED_LIABILITY_COMPANY
    }
}

enum class AccountingStandard(val code: String, val displayName: String) {
    EAS("EAS", "Egyptian Accounting Standards (EAS)"),
    EAS_SME("EAS_SME", "EAS for Small & Medium Entities"),
    ;

    companion object {
        fun fromStorage(raw: String): AccountingStandard =
            entries.firstOrNull { it.code == raw } ?: EAS
    }
}

enum class AccountingPeriodStatus(val displayName: String) {
    OPEN("Open"),
    CLOSED("Closed"),
    ;

    companion object {
        fun fromStorage(raw: String): AccountingPeriodStatus =
            entries.firstOrNull { it.name == raw } ?: OPEN
    }
}

enum class VatRegistrationStatus(val displayName: String) {
    NOT_REGISTERED("Not Registered"),
    REGISTERED("VAT Registered"),
    VOLUNTARY("Voluntary Registration"),
    EXEMPT("Exempt Activity"),
    UNKNOWN("To Be Confirmed"),
    ;

    companion object {
        fun fromStorage(raw: String): VatRegistrationStatus =
            entries.firstOrNull { it.name == raw } ?: NOT_REGISTERED
    }
}

enum class TaxpayerClassification(val displayName: String) {
    UNSPECIFIED("Not Specified"),
    MICRO_SME("Micro / Small Enterprise"),
    SME("Medium Enterprise"),
    LARGE_TAXPAYER("Large Taxpayer Center"),
    PROFESSIONAL_INDIVIDUAL("Professional / Individual"),
    OTHER("Other Classification"),
    ;

    companion object {
        fun fromStorage(raw: String): TaxpayerClassification =
            entries.firstOrNull { it.name == raw } ?: UNSPECIFIED
    }
}

enum class IncomeTaxClassification(val displayName: String) {
    UNSPECIFIED("Not Specified"),
    CORPORATE("Corporate Income Tax"),
    INDIVIDUAL_COMMERCIAL("Individual Commercial & Industrial"),
    INDIVIDUAL_PROFESSIONAL("Individual Non-Commercial / Professional"),
    EXEMPT_ENTITY("Tax-Exempt / Special Regime"),
    ;

    companion object {
        fun fromStorage(raw: String): IncomeTaxClassification =
            entries.firstOrNull { it.name == raw } ?: UNSPECIFIED
    }
}

enum class TaxProfileVerificationStatus(val displayName: String) {
    NOT_CONFIGURED("Not Configured"),
    INFORMATION_ENTERED("Information Entered"),
    AWAITING_VERIFICATION("Awaiting Verification"),
    VERIFIED("Verified"),
    ;

    companion object {
        fun fromStorage(raw: String): TaxProfileVerificationStatus =
            entries.firstOrNull { it.name == raw } ?: NOT_CONFIGURED
    }
}

data class Company(
    val id: String,
    val code: String,
    val name: String,
    val displayName: String,
    val nameAr: String?,
    val legalEntityType: LegalEntityType,
    val taxRegistrationNumber: String?,
    val vatRegistrationNumber: String?,
    val commercialRegistrationNumber: String?,
    val taxOffice: String?,
    val businessActivity: String?,
    val businessAddress: String?,
    val contactEmail: String?,
    val contactPhone: String?,
    val baseCurrencyCode: String,
    val fiscalYearStartMonth: Int,
    val fiscalYearStartDay: Int,
    val fiscalYearEndMonth: Int,
    val fiscalYearEndDay: Int,
    val notes: String?,
    val isActive: Boolean,
    val isArchived: Boolean,
    val archivedAtEpochMillis: Long?,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long,
)

data class CompanySettings(
    val companyId: String,
    val accountingStandard: AccountingStandard,
    val vatRegistered: Boolean,
    val eInvoiceEnabled: Boolean,
    val eReceiptEnabled: Boolean,
    val decimalPrecision: Int,
    val lockPeriodBeforeEpochMillis: Long?,
    val updatedAtEpochMillis: Long,
)

data class TaxProfile(
    val companyId: String,
    val vatRegistrationStatus: VatRegistrationStatus,
    val vatRegistrationNumber: String?,
    val taxpayerClassification: TaxpayerClassification,
    val incomeTaxClassification: IncomeTaxClassification,
    val payrollTaxApplicable: Boolean,
    val withholdingTaxApplicable: Boolean,
    val eInvoiceApplicable: Boolean,
    val eReceiptApplicable: Boolean,
    val taxRegistrationNumber: String?,
    val taxOfficeCode: String?,
    val taxFileNumber: String?,
    val verificationStatus: TaxProfileVerificationStatus,
    val notes: String?,
    val updatedAtEpochMillis: Long,
)

data class CompanyWorkspace(
    val company: Company,
    val settings: CompanySettings?,
    val taxProfile: TaxProfile? = null,
)

data class AccountingPeriod(
    val id: String,
    val companyId: String,
    val fiscalYearLabel: String,
    val periodName: String,
    val startDateEpochDay: Long,
    val endDateEpochDay: Long,
    val status: AccountingPeriodStatus,
    val notes: String?,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long,
)

data class OwnerProfile(
    val id: String,
    val displayName: String,
    val email: String?,
    val firmName: String?,
    val biometricEnabled: Boolean,
    val autoLockTimeoutMinutes: Int,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long,
)

data class AuditLog(
    val id: Long,
    val companyId: String?,
    val actor: String,
    val action: String,
    val entityType: String,
    val entityId: String?,
    val summary: String,
    val timestampEpochMillis: Long,
)
