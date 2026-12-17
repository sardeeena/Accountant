package com.example.data

import com.example.core.database.dao.CompanyWithSettingsRow
import com.example.core.database.dao.JournalEntryWithLinesRow
import com.example.core.database.entity.AccountingAuditRecordEntity
import com.example.core.database.entity.AccountingPeriodClosureEntity
import com.example.core.database.entity.AccountingPeriodEntity
import com.example.core.database.entity.AuditLogEntity
import com.example.core.database.entity.ChartOfAccountEntity
import com.example.core.database.entity.CompanyEntity
import com.example.core.database.entity.CompanySettingsEntity
import com.example.core.database.entity.JournalEntryEntity
import com.example.core.database.entity.JournalLineEntity
import com.example.core.database.entity.JournalReversalLinkEntity
import com.example.core.database.entity.OwnerProfileEntity
import com.example.core.database.entity.TaxProfileEntity
import com.example.core.model.AccountSubtype
import com.example.core.model.AccountType
import com.example.core.model.AccountingAuditRecord
import com.example.core.model.AccountingPeriod
import com.example.core.model.AccountingPeriodClosure
import com.example.core.model.AccountingPeriodStatus
import com.example.core.model.AccountingStandard
import com.example.core.model.AuditLog
import com.example.core.model.ChartOfAccount
import com.example.core.model.Company
import com.example.core.model.CompanySettings
import com.example.core.model.CompanyWorkspace
import com.example.core.model.IncomeTaxClassification
import com.example.core.model.JournalEntry
import com.example.core.model.JournalEntryWithLines
import com.example.core.model.JournalLine
import com.example.core.model.JournalReversalLink
import com.example.core.model.JournalSourceType
import com.example.core.model.JournalStatus
import com.example.core.model.LegalEntityType
import com.example.core.model.NormalBalance
import com.example.core.model.OwnerProfile
import com.example.core.model.PeriodClosureAction
import com.example.core.model.TaxProfile
import com.example.core.model.TaxProfileVerificationStatus
import com.example.core.model.TaxpayerClassification
import com.example.core.model.VatRegistrationStatus
import java.math.BigDecimal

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

fun ChartOfAccountEntity.toDomain(): ChartOfAccount =
    ChartOfAccount(
        id = id,
        companyId = companyId,
        accountCode = accountCode,
        accountName = accountName,
        description = description,
        parentAccountId = parentAccountId,
        accountType = AccountType.fromStorage(accountType),
        accountSubtype = AccountSubtype.fromStorage(accountSubtype),
        normalBalance = NormalBalance.fromStorage(normalBalance),
        isActive = isActive,
        isSystemAccount = isSystemAccount,
        isPostable = isPostable,
        createdAtEpochMillis = createdAtEpochMillis,
        updatedAtEpochMillis = updatedAtEpochMillis,
    )

fun JournalEntryEntity.toDomain(): JournalEntry =
    JournalEntry(
        id = id,
        companyId = companyId,
        accountingPeriodId = accountingPeriodId,
        entryNumber = entryNumber,
        entryDateEpochDay = entryDateEpochDay,
        description = description,
        reference = reference,
        status = JournalStatus.fromStorage(status),
        sourceType = JournalSourceType.fromStorage(sourceType),
        sourceId = sourceId,
        createdBy = createdBy,
        createdAtEpochMillis = createdAtEpochMillis,
        updatedAtEpochMillis = updatedAtEpochMillis,
        postedAtEpochMillis = postedAtEpochMillis,
        reversedEntryId = reversedEntryId,
    )

fun JournalLineEntity.toDomain(): JournalLine =
    JournalLine(
        id = id,
        journalEntryId = journalEntryId,
        companyId = companyId,
        accountId = accountId,
        description = description,
        debitAmount = debitAmount.toBigDecimalOrNull() ?: BigDecimal.ZERO,
        creditAmount = creditAmount.toBigDecimalOrNull() ?: BigDecimal.ZERO,
        currencyCode = currencyCode,
        exchangeRate = exchangeRate.toBigDecimalOrNull() ?: BigDecimal.ONE,
        baseCurrencyDebit = baseCurrencyDebit.toBigDecimalOrNull() ?: BigDecimal.ZERO,
        baseCurrencyCredit = baseCurrencyCredit.toBigDecimalOrNull() ?: BigDecimal.ZERO,
        lineOrder = lineOrder,
    )

fun JournalEntryWithLinesRow.toDomain(): JournalEntryWithLines =
    JournalEntryWithLines(
        entry = entry.toDomain(),
        lines = lines.sortedBy { it.lineOrder }.map { it.toDomain() },
    )

fun JournalReversalLinkEntity.toDomain(): JournalReversalLink =
    JournalReversalLink(
        id = id,
        companyId = companyId,
        originalJournalId = originalJournalId,
        reversalJournalId = reversalJournalId,
        reason = reason,
        createdBy = createdBy,
        createdAtEpochMillis = createdAtEpochMillis,
    )

fun AccountingPeriodClosureEntity.toDomain(): AccountingPeriodClosure =
    AccountingPeriodClosure(
        id = id,
        companyId = companyId,
        accountingPeriodId = accountingPeriodId,
        action = PeriodClosureAction.fromStorage(action),
        closingDateEpochDay = closingDateEpochDay,
        performedBy = performedBy,
        reason = reason,
        performedAtEpochMillis = performedAtEpochMillis,
    )

fun AccountingAuditRecordEntity.toDomain(): AccountingAuditRecord =
    AccountingAuditRecord(
        id = id,
        companyId = companyId,
        actor = actor,
        eventType = eventType,
        entityType = entityType,
        entityId = entityId,
        periodId = periodId,
        details = details,
        timestampEpochMillis = timestampEpochMillis,
    )
