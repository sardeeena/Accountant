package com.example.data

import com.example.core.database.dao.CompanyWithSettingsRow
import com.example.core.database.entity.AccountingPeriodEntity
import com.example.core.database.entity.AuditLogEntity
import com.example.core.database.entity.CompanyEntity
import com.example.core.database.entity.CompanySettingsEntity
import com.example.core.database.entity.OwnerProfileEntity
import com.example.core.database.entity.TaxProfileEntity
import com.example.core.model.AccountingPeriod
import com.example.core.model.AccountingPeriodStatus
import com.example.core.model.AccountingStandard
import com.example.core.model.AuditLog
import com.example.core.model.Company
import com.example.core.model.CompanySettings
import com.example.core.model.CompanyWorkspace
import com.example.core.model.IncomeTaxClassification
import com.example.core.model.LegalEntityType
import com.example.core.model.OwnerProfile
import com.example.core.model.TaxProfile
import com.example.core.model.TaxProfileVerificationStatus
import com.example.core.model.TaxpayerClassification
import com.example.core.model.VatRegistrationStatus

fun OwnerProfileEntity.toDomain(): OwnerProfile =
    OwnerProfile(
        id = id,
        displayName = displayName,
        email = email,
        firmName = firmName,
        biometricEnabled = biometricEnabled,
        autoLockTimeoutMinutes = autoLockTimeoutMinutes,
        createdAtEpochMillis = createdAtEpochMillis,
        updatedAtEpochMillis = updatedAtEpochMillis,
    )

fun CompanyEntity.toDomain(): Company =
    Company(
        id = id,
        code = code,
        name = name,
        displayName = displayName.ifBlank { name },
        nameAr = nameAr,
        legalEntityType = LegalEntityType.fromStorage(legalEntityType),
        taxRegistrationNumber = taxRegistrationNumber,
        vatRegistrationNumber = vatRegistrationNumber,
        commercialRegistrationNumber = commercialRegistrationNumber,
        taxOffice = taxOffice,
        businessActivity = businessActivity,
        businessAddress = businessAddress,
        contactEmail = contactEmail,
        contactPhone = contactPhone,
        baseCurrencyCode = baseCurrencyCode,
        fiscalYearStartMonth = fiscalYearStartMonth,
        fiscalYearStartDay = fiscalYearStartDay,
        fiscalYearEndMonth = fiscalYearEndMonth,
        fiscalYearEndDay = fiscalYearEndDay,
        notes = notes,
        isActive = isActive,
        isArchived = isArchived,
        archivedAtEpochMillis = archivedAtEpochMillis,
        createdAtEpochMillis = createdAtEpochMillis,
        updatedAtEpochMillis = updatedAtEpochMillis,
    )

fun CompanySettingsEntity.toDomain(): CompanySettings =
    CompanySettings(
        companyId = companyId,
        accountingStandard = AccountingStandard.fromStorage(accountingStandard),
        vatRegistered = vatRegistered,
        eInvoiceEnabled = eInvoiceEnabled,
        eReceiptEnabled = eReceiptEnabled,
        decimalPrecision = decimalPrecision,
        lockPeriodBeforeEpochMillis = lockPeriodBeforeEpochMillis,
        updatedAtEpochMillis = updatedAtEpochMillis,
    )

fun TaxProfileEntity.toDomain(): TaxProfile =
    TaxProfile(
        companyId = companyId,
        vatRegistrationStatus = VatRegistrationStatus.fromStorage(vatRegistrationStatus),
        vatRegistrationNumber = vatRegistrationNumber,
        taxpayerClassification = TaxpayerClassification.fromStorage(taxpayerClassification),
        incomeTaxClassification = IncomeTaxClassification.fromStorage(incomeTaxClassification),
        payrollTaxApplicable = payrollTaxApplicable,
        withholdingTaxApplicable = withholdingTaxApplicable,
        eInvoiceApplicable = eInvoiceApplicable,
        eReceiptApplicable = eReceiptApplicable,
        taxRegistrationNumber = taxRegistrationNumber,
        taxOfficeCode = taxOfficeCode,
        taxFileNumber = taxFileNumber,
        verificationStatus = TaxProfileVerificationStatus.fromStorage(verificationStatus),
        notes = notes,
        updatedAtEpochMillis = updatedAtEpochMillis,
    )

fun AccountingPeriodEntity.toDomain(): AccountingPeriod =
    AccountingPeriod(
        id = id,
        companyId = companyId,
        fiscalYearLabel = fiscalYearLabel,
        periodName = periodName,
        startDateEpochDay = startDateEpochDay,
        endDateEpochDay = endDateEpochDay,
        status = AccountingPeriodStatus.fromStorage(status),
        notes = notes,
        createdAtEpochMillis = createdAtEpochMillis,
        updatedAtEpochMillis = updatedAtEpochMillis,
    )

fun CompanyWithSettingsRow.toDomain(): CompanyWorkspace =
    CompanyWorkspace(
        company = company.toDomain(),
        settings = settings?.toDomain(),
        taxProfile = taxProfile?.toDomain(),
    )

fun AuditLogEntity.toDomain(): AuditLog =
    AuditLog(
        id = id,
        companyId = companyId,
        actor = actor,
        action = action,
        entityType = entityType,
        entityId = entityId,
        summary = summary,
        timestampEpochMillis = timestampEpochMillis,
    )
