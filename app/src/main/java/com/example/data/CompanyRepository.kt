package com.example.data

import android.database.sqlite.SQLiteConstraintException
import androidx.room.withTransaction
import com.example.core.database.AccountantDatabase
import com.example.core.database.dao.AccountingPeriodDao
import com.example.core.database.dao.AuditLogDao
import com.example.core.database.dao.CompanyDao
import com.example.core.database.dao.TaxProfileDao
import com.example.core.database.entity.AccountingPeriodEntity
import com.example.core.database.entity.CompanyEntity
import com.example.core.database.entity.CompanySettingsEntity
import com.example.core.database.entity.TaxProfileEntity
import com.example.core.model.AccountingPeriod
import com.example.core.model.AccountingPeriodDraft
import com.example.core.model.AccountingPeriodStatus
import com.example.core.model.CompanyDraft
import com.example.core.model.CompanyValidator
import com.example.core.model.CompanyWorkspace
import com.example.core.model.TaxProfile
import com.example.core.model.TaxProfileDraft
import com.example.core.model.TaxProfileVerificationStatus
import com.example.core.model.TaxpayerClassification
import com.example.core.model.IncomeTaxClassification
import com.example.core.model.VatRegistrationStatus
import com.example.core.security.SecurityPreferencesStore
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.util.UUID

sealed interface CompanyResult<out T> {
    data class Success<T>(val data: T) : CompanyResult<T>
    data class Error(val message: String) : CompanyResult<Nothing>
}

sealed interface DeleteCompanyResult {
    data class Blocked(val reason: String) : DeleteCompanyResult
}

/**
 * Authoritative multi-company repository enforcing strict company_id isolation,
 * transactional multi-table writes, archive/restore lifecycle, and audit trails.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CompanyRepository(
    private val database: AccountantDatabase,
    private val companyDao: CompanyDao,
    private val accountingPeriodDao: AccountingPeriodDao,
    private val taxProfileDao: TaxProfileDao,
    private val auditLogDao: AuditLogDao,
    private val auditRepository: AuditRepository,
    private val securityStore: SecurityPreferencesStore,
) {
    private val _activeWorkspaceId = MutableStateFlow<String?>(null)
    val activeWorkspaceId: StateFlow<String?> = _activeWorkspaceId.asStateFlow()

    val activeWorkspace: Flow<CompanyWorkspace?> = activeWorkspaceId.flatMapLatest { id ->
        if (id == null) {
            flowOf(null)
        } else {
            companyDao.observeCompanyWithSettings(id).map { row ->
                val domain = row?.toDomain()
                if (domain != null && !domain.company.isArchived) domain else null
            }
        }
    }

    fun observeAllWorkspaces(): Flow<List<CompanyWorkspace>> =
        companyDao.observeAllCompanies().map { rows -> rows.map { it.toDomain() } }

    fun observeActiveWorkspaces(): Flow<List<CompanyWorkspace>> =
        companyDao.observeActiveCompanies().map { rows -> rows.map { it.toDomain() } }

    fun observeWorkspace(companyId: String): Flow<CompanyWorkspace?> =
        companyDao.observeCompanyWithSettings(companyId).map { it?.toDomain() }

    fun observeCompanyCount(): Flow<Int> = companyDao.observeCompanyCount()

    suspend fun getWorkspaceById(companyId: String): CompanyWorkspace? =
        companyDao.getCompanyWithSettings(companyId)?.toDomain()

    suspend fun restoreActiveWorkspaceFromStore(): CompanyWorkspace? {
        val storedId = securityStore.readActiveWorkspaceId() ?: return null
        val workspace = companyDao.getCompanyWithSettings(storedId)?.toDomain()
        return if (workspace != null && !workspace.company.isArchived) {
            _activeWorkspaceId.value = storedId
            workspace
        } else {
            securityStore.saveSealedActiveWorkspaceId(null)
            _activeWorkspaceId.value = null
            null
        }
    }

    suspend fun switchWorkspace(companyId: String): CompanyResult<CompanyWorkspace> {
        val workspace = companyDao.getCompanyWithSettings(companyId)?.toDomain()
            ?: return CompanyResult.Error("Company workspace not found.")
        if (workspace.company.isArchived) {
            return CompanyResult.Error("Cannot activate an archived workspace. Restore it first.")
        }
        securityStore.saveSealedActiveWorkspaceId(companyId)
        _activeWorkspaceId.value = companyId
        auditRepository.logEvent(
            action = "WORKSPACE_SWITCHED",
            entityType = "COMPANY",
            entityId = companyId,
            companyId = companyId,
            summary = "Switched active workspace to '${workspace.company.displayName}' (${workspace.company.code})",
        )
        return CompanyResult.Success(workspace)
    }

    suspend fun clearActiveWorkspace(reason: String? = null) {
        val previousId = _activeWorkspaceId.value
        securityStore.saveSealedActiveWorkspaceId(null)
        _activeWorkspaceId.value = null
        if (previousId != null && !reason.isNullOrBlank()) {
            auditRepository.logEvent(
                action = "WORKSPACE_CLEARED",
                entityType = "COMPANY",
                entityId = previousId,
                companyId = previousId,
                summary = reason,
            )
        }
    }

    suspend fun createCompany(
        draft: CompanyDraft,
        selectAsActive: Boolean = true,
    ): CompanyResult<CompanyWorkspace> {
        CompanyValidator.validateCompanyDraft(draft)?.let { error ->
            return CompanyResult.Error(error)
        }

        val normalizedCode = draft.code.trim().uppercase()
        if (companyDao.countCompaniesWithCode(normalizedCode) > 0) {
            return CompanyResult.Error("Company code '$normalizedCode' is already in use.")
        }

        val now = System.currentTimeMillis()
        val companyId = UUID.randomUUID().toString()
        val legalName = draft.legalName.trim()
        val displayName = draft.displayName.trim().ifEmpty { legalName }
        val trn = draft.taxRegistrationNumber.trim().takeIf { it.isNotEmpty() }
        val vatNum = draft.vatRegistrationNumber.trim().takeIf { it.isNotEmpty() }

        val companyEntity = CompanyEntity(
            id = companyId,
            code = normalizedCode,
            name = legalName,
            displayName = displayName,
            nameAr = null,
            legalEntityType = draft.legalEntityType.name,
            taxRegistrationNumber = trn,
            vatRegistrationNumber = vatNum,
            commercialRegistrationNumber = draft.commercialRegistrationNumber.trim().takeIf { it.isNotEmpty() },
            taxOffice = draft.taxOffice.trim().takeIf { it.isNotEmpty() },
            businessActivity = draft.businessActivity.trim().takeIf { it.isNotEmpty() },
            businessAddress = draft.businessAddress.trim().takeIf { it.isNotEmpty() },
            contactEmail = draft.contactEmail.trim().takeIf { it.isNotEmpty() },
            contactPhone = draft.contactPhone.trim().takeIf { it.isNotEmpty() },
            baseCurrencyCode = draft.baseCurrencyCode.trim().uppercase(),
            fiscalYearStartMonth = draft.fiscalYearStartMonth,
            fiscalYearStartDay = draft.fiscalYearStartDay,
            fiscalYearEndMonth = draft.fiscalYearEndMonth,
            fiscalYearEndDay = draft.fiscalYearEndDay,
            notes = draft.notes.trim().takeIf { it.isNotEmpty() },
            isActive = true,
            isArchived = false,
            archivedAtEpochMillis = null,
            createdAtEpochMillis = now,
            updatedAtEpochMillis = now,
        )

        val settingsEntity = CompanySettingsEntity(
            companyId = companyId,
            accountingStandard = draft.accountingStandard.code,
            vatRegistered = draft.vatRegistered,
            eInvoiceEnabled = draft.eInvoiceEnabled,
            eReceiptEnabled = draft.eReceiptEnabled,
            decimalPrecision = draft.decimalPrecision,
            lockPeriodBeforeEpochMillis = null,
            updatedAtEpochMillis = now,
        )

        val hasTaxHints = trn != null || vatNum != null || draft.vatRegistered || draft.eInvoiceEnabled || draft.eReceiptEnabled
        val taxProfileEntity = TaxProfileEntity(
            companyId = companyId,
            vatRegistrationStatus = if (draft.vatRegistered) {
                VatRegistrationStatus.REGISTERED.name
            } else {
                VatRegistrationStatus.NOT_REGISTERED.name
            },
            vatRegistrationNumber = vatNum,
            taxpayerClassification = TaxpayerClassification.UNSPECIFIED.name,
            incomeTaxClassification = IncomeTaxClassification.UNSPECIFIED.name,
            payrollTaxApplicable = false,
            withholdingTaxApplicable = false,
            eInvoiceApplicable = draft.eInvoiceEnabled,
            eReceiptApplicable = draft.eReceiptEnabled,
            taxRegistrationNumber = trn,
            taxOfficeCode = null,
            taxFileNumber = null,
            verificationStatus = if (hasTaxHints) {
                TaxProfileVerificationStatus.INFORMATION_ENTERED.name
            } else {
                TaxProfileVerificationStatus.NOT_CONFIGURED.name
            },
            notes = null,
            updatedAtEpochMillis = now,
        )

        return try {
            database.withTransaction {
                companyDao.insertCompanyWithSettings(
                    company = companyEntity,
                    settings = settingsEntity,
                    taxProfile = taxProfileEntity,
                    insertTaxProfile = taxProfileDao::upsertTaxProfile,
                )
                auditRepository.logEvent(
                    action = "COMPANY_CREATED",
                    entityType = "COMPANY",
                    entityId = companyId,
                    companyId = companyId,
                    summary = "Created workspace '$displayName' ($normalizedCode)",
                    timestampEpochMillis = now,
                )
            }
            if (selectAsActive) {
                securityStore.saveSealedActiveWorkspaceId(companyId)
                _activeWorkspaceId.value = companyId
            }
            CompanyResult.Success(
                CompanyWorkspace(
                    company = companyEntity.toDomain(),
                    settings = settingsEntity.toDomain(),
                    taxProfile = taxProfileEntity.toDomain(),
                ),
            )
        } catch (e: SQLiteConstraintException) {
            CompanyResult.Error("Could not create company due to duplicate code or constraint: ${e.message}")
        }
    }

    suspend fun updateCompany(
        companyId: String,
        draft: CompanyDraft,
    ): CompanyResult<CompanyWorkspace> {
        CompanyValidator.validateCompanyDraft(draft)?.let { error ->
            return CompanyResult.Error(error)
        }

        val existing = companyDao.getCompanyWithSettings(companyId)
            ?: return CompanyResult.Error("Company workspace not found.")
        val normalizedCode = draft.code.trim().uppercase()
        if (companyDao.countCompaniesWithCode(normalizedCode, excludeCompanyId = companyId) > 0) {
            return CompanyResult.Error("Company code '$normalizedCode' is already used by another company.")
        }

        val now = System.currentTimeMillis()
        val legalName = draft.legalName.trim()
        val displayName = draft.displayName.trim().ifEmpty { legalName }

        val updatedCompany = existing.company.copy(
            code = normalizedCode,
            name = legalName,
            displayName = displayName,
            legalEntityType = draft.legalEntityType.name,
            taxRegistrationNumber = draft.taxRegistrationNumber.trim().takeIf { it.isNotEmpty() },
            vatRegistrationNumber = draft.vatRegistrationNumber.trim().takeIf { it.isNotEmpty() },
            commercialRegistrationNumber = draft.commercialRegistrationNumber.trim().takeIf { it.isNotEmpty() },
            taxOffice = draft.taxOffice.trim().takeIf { it.isNotEmpty() },
            businessActivity = draft.businessActivity.trim().takeIf { it.isNotEmpty() },
            businessAddress = draft.businessAddress.trim().takeIf { it.isNotEmpty() },
            contactEmail = draft.contactEmail.trim().takeIf { it.isNotEmpty() },
            contactPhone = draft.contactPhone.trim().takeIf { it.isNotEmpty() },
            baseCurrencyCode = draft.baseCurrencyCode.trim().uppercase(),
            fiscalYearStartMonth = draft.fiscalYearStartMonth,
            fiscalYearStartDay = draft.fiscalYearStartDay,
            fiscalYearEndMonth = draft.fiscalYearEndMonth,
            fiscalYearEndDay = draft.fiscalYearEndDay,
            notes = draft.notes.trim().takeIf { it.isNotEmpty() },
            updatedAtEpochMillis = now,
        )

        val updatedSettings = (existing.settings ?: CompanySettingsEntity(
            companyId = companyId,
            accountingStandard = draft.accountingStandard.code,
            vatRegistered = draft.vatRegistered,
            eInvoiceEnabled = draft.eInvoiceEnabled,
            eReceiptEnabled = draft.eReceiptEnabled,
            decimalPrecision = draft.decimalPrecision,
            lockPeriodBeforeEpochMillis = null,
            updatedAtEpochMillis = now,
        )).copy(
            accountingStandard = draft.accountingStandard.code,
            vatRegistered = draft.vatRegistered,
            eInvoiceEnabled = draft.eInvoiceEnabled,
            eReceiptEnabled = draft.eReceiptEnabled,
            decimalPrecision = draft.decimalPrecision,
            updatedAtEpochMillis = now,
        )

        database.withTransaction {
            companyDao.updateCompany(updatedCompany)
            if (existing.settings == null) {
                companyDao.insertSettings(updatedSettings)
            } else {
                companyDao.updateSettings(updatedSettings)
            }
            auditRepository.logEvent(
                action = "COMPANY_UPDATED",
                entityType = "COMPANY",
                entityId = companyId,
                companyId = companyId,
                summary = "Updated profile & accounting settings for '$displayName' ($normalizedCode)",
                timestampEpochMillis = now,
            )
        }

        val reloaded = companyDao.getCompanyWithSettings(companyId)?.toDomain()
            ?: return CompanyResult.Error("Failed to reload updated workspace.")
        return CompanyResult.Success(reloaded)
    }

    suspend fun archiveCompany(companyId: String): CompanyResult<Unit> {
        val existing = companyDao.getCompanyWithSettings(companyId)
            ?: return CompanyResult.Error("Company not found.")
        if (existing.company.isArchived) {
            return CompanyResult.Error("Company is already archived.")
        }
        val now = System.currentTimeMillis()
        database.withTransaction {
            companyDao.updateArchiveState(
                companyId = companyId,
                isActive = false,
                isArchived = true,
                archivedAt = now,
                updatedAt = now,
            )
            auditRepository.logEvent(
                action = "COMPANY_ARCHIVED",
                entityType = "COMPANY",
                entityId = companyId,
                companyId = companyId,
                summary = "Archived workspace '${existing.company.displayName}' (${existing.company.code})",
                timestampEpochMillis = now,
            )
        }
        if (_activeWorkspaceId.value == companyId) {
            securityStore.saveSealedActiveWorkspaceId(null)
            _activeWorkspaceId.value = null
            auditRepository.logEvent(
                action = "WORKSPACE_CLEARED_ON_ARCHIVE",
                entityType = "COMPANY",
                entityId = companyId,
                companyId = companyId,
                summary = "Cleared active workspace selection because '${existing.company.displayName}' was archived",
            )
        }
        return CompanyResult.Success(Unit)
    }

    suspend fun restoreCompany(companyId: String): CompanyResult<Unit> {
        val existing = companyDao.getCompanyWithSettings(companyId)
            ?: return CompanyResult.Error("Company not found.")
        if (!existing.company.isArchived) {
            return CompanyResult.Error("Company is already active.")
        }
        val now = System.currentTimeMillis()
        database.withTransaction {
            companyDao.updateArchiveState(
                companyId = companyId,
                isActive = true,
                isArchived = false,
                archivedAt = null,
                updatedAt = now,
            )
            auditRepository.logEvent(
                action = "COMPANY_RESTORED",
                entityType = "COMPANY",
                entityId = companyId,
                companyId = companyId,
                summary = "Restored workspace '${existing.company.displayName}' (${existing.company.code})",
                timestampEpochMillis = now,
            )
        }
        return CompanyResult.Success(Unit)
    }

    /**
     * Silent or unsafe deletion of client companies is prohibited.
     * Enforces Archive/Restore instead when any settings, periods, tax profile, or audit trail exist.
     */
    suspend fun attemptDeleteCompany(companyId: String): DeleteCompanyResult {
        val existing = companyDao.getCompanyWithSettings(companyId)
            ?: return DeleteCompanyResult.Blocked("Company does not exist.")
        val periods = accountingPeriodDao.countForCompany(companyId)
        val taxProfiles = taxProfileDao.countForCompany(companyId)
        val logs = auditLogDao.countForCompany(companyId)
        if (periods > 0 || taxProfiles > 0 || logs > 0 || existing.settings != null) {
            auditRepository.logEvent(
                action = "COMPANY_DELETE_BLOCKED",
                entityType = "COMPANY",
                entityId = companyId,
                companyId = companyId,
                summary = "Blocked unsafe deletion of '${existing.company.displayName}'; use Archive instead.",
            )
            return DeleteCompanyResult.Blocked(
                "Companies with configuration or audit records cannot be permanently deleted. Use Archive instead.",
            )
        }
        return DeleteCompanyResult.Blocked("Permanent deletion is disabled to preserve audit continuity. Archive the company instead.")
    }

    fun observePeriods(companyId: String): Flow<List<AccountingPeriod>> =
        accountingPeriodDao.observeForCompany(companyId).map { list -> list.map { it.toDomain() } }

    suspend fun createPeriod(
        companyId: String,
        draft: AccountingPeriodDraft,
    ): CompanyResult<AccountingPeriod> {
        val company = companyDao.getCompanyWithSettings(companyId)?.company
            ?: return CompanyResult.Error("Company workspace not found.")
        if (company.isArchived) {
            return CompanyResult.Error("Cannot configure periods for an archived company.")
        }

        val (dates, error) = CompanyValidator.validatePeriodDraft(draft)
        if (error != null || dates == null) {
            return CompanyResult.Error(error ?: "Invalid period dates.")
        }
        val (startDay, endDay) = dates

        val overlapping = accountingPeriodDao.findOverlapping(
            companyId = companyId,
            startDateEpochDay = startDay.epochDay,
            endDateEpochDay = endDay.epochDay,
        )
        if (overlapping.isNotEmpty()) {
            return CompanyResult.Error(
                "Period dates overlap with existing period '${overlapping.first().periodName}'.",
            )
        }

        val now = System.currentTimeMillis()
        val periodEntity = AccountingPeriodEntity(
            id = UUID.randomUUID().toString(),
            companyId = companyId,
            fiscalYearLabel = draft.fiscalYearLabel.trim(),
            periodName = draft.periodName.trim(),
            startDateEpochDay = startDay.epochDay,
            endDateEpochDay = endDay.epochDay,
            status = draft.status.name,
            notes = draft.notes.trim().takeIf { it.isNotEmpty() },
            createdAtEpochMillis = now,
            updatedAtEpochMillis = now,
        )

        return try {
            database.withTransaction {
                accountingPeriodDao.insertPeriod(periodEntity)
                auditRepository.logEvent(
                    action = "ACCOUNTING_PERIOD_CREATED",
                    entityType = "ACCOUNTING_PERIOD",
                    entityId = periodEntity.id,
                    companyId = companyId,
                    summary = "Configured period '${periodEntity.periodName}' (${startDay.formatIso()} to ${endDay.formatIso()}) [${periodEntity.status}]",
                    timestampEpochMillis = now,
                )
            }
            CompanyResult.Success(periodEntity.toDomain())
        } catch (e: SQLiteConstraintException) {
            CompanyResult.Error("A period named '${periodEntity.periodName}' already exists for this company.")
        }
    }

    suspend fun updatePeriodStatus(
        companyId: String,
        periodId: String,
        newStatus: AccountingPeriodStatus,
    ): CompanyResult<Unit> {
        val existing = accountingPeriodDao.getForCompany(periodId, companyId)
            ?: return CompanyResult.Error("Period does not belong to this company workspace.")
        val now = System.currentTimeMillis()
        database.withTransaction {
            val updatedRows = accountingPeriodDao.updateStatusForCompany(
                periodId = periodId,
                companyId = companyId,
                status = newStatus.name,
                updatedAt = now,
            )
            if (updatedRows == 0) {
                throw IllegalStateException("Company ownership mismatch during period update.")
            }
            auditRepository.logEvent(
                action = "ACCOUNTING_PERIOD_STATUS_UPDATED",
                entityType = "ACCOUNTING_PERIOD",
                entityId = periodId,
                companyId = companyId,
                summary = "Changed period '${existing.periodName}' status from ${existing.status} to ${newStatus.name}",
                timestampEpochMillis = now,
            )
        }
        return CompanyResult.Success(Unit)
    }

    fun observeTaxProfile(companyId: String): Flow<TaxProfile?> =
        taxProfileDao.observeForCompany(companyId).map { it?.toDomain() }

    suspend fun saveTaxProfile(
        companyId: String,
        draft: TaxProfileDraft,
    ): CompanyResult<TaxProfile> {
        val workspace = companyDao.getCompanyWithSettings(companyId)
            ?: return CompanyResult.Error("Company workspace not found.")
        if (workspace.company.isArchived) {
            return CompanyResult.Error("Restore the archived company before modifying its tax profile.")
        }
        CompanyValidator.validateTaxProfileDraft(draft)?.let { error ->
            return CompanyResult.Error(error)
        }

        val now = System.currentTimeMillis()
        val entity = TaxProfileEntity(
            companyId = companyId,
            vatRegistrationStatus = draft.vatRegistrationStatus.name,
            vatRegistrationNumber = draft.vatRegistrationNumber.trim().takeIf { it.isNotEmpty() },
            taxpayerClassification = draft.taxpayerClassification.name,
            incomeTaxClassification = draft.incomeTaxClassification.name,
            payrollTaxApplicable = draft.payrollTaxApplicable,
            withholdingTaxApplicable = draft.withholdingTaxApplicable,
            eInvoiceApplicable = draft.eInvoiceApplicable,
            eReceiptApplicable = draft.eReceiptApplicable,
            taxRegistrationNumber = draft.taxRegistrationNumber.trim().takeIf { it.isNotEmpty() },
            taxOfficeCode = draft.taxOfficeCode.trim().takeIf { it.isNotEmpty() },
            taxFileNumber = draft.taxFileNumber.trim().takeIf { it.isNotEmpty() },
            verificationStatus = draft.verificationStatus.name,
            notes = draft.notes.trim().takeIf { it.isNotEmpty() },
            updatedAtEpochMillis = now,
        )

        database.withTransaction {
            taxProfileDao.upsertTaxProfile(entity)
            workspace.settings?.let { currentSettings ->
                companyDao.updateSettings(
                    currentSettings.copy(
                        vatRegistered = draft.vatRegistrationStatus == VatRegistrationStatus.REGISTERED ||
                            draft.vatRegistrationStatus == VatRegistrationStatus.VOLUNTARY,
                        eInvoiceEnabled = draft.eInvoiceApplicable,
                        eReceiptEnabled = draft.eReceiptApplicable,
                        updatedAtEpochMillis = now,
                    ),
                )
            }
            auditRepository.logEvent(
                action = "TAX_PROFILE_UPDATED",
                entityType = "TAX_PROFILE",
                entityId = companyId,
                companyId = companyId,
                summary = "Updated tax profile (${draft.verificationStatus.displayName}, VAT: ${draft.vatRegistrationStatus.displayName})",
                timestampEpochMillis = now,
            )
        }

        return CompanyResult.Success(entity.toDomain())
    }
}
