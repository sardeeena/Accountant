package com.example.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey

@Entity(
    tableName = "tax_profiles",
    foreignKeys = [
        ForeignKey(
            entity = CompanyEntity::class,
            parentColumns = ["id"],
            childColumns = ["company_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
)
data class TaxProfileEntity(
    @PrimaryKey
    @ColumnInfo(name = "company_id")
    val companyId: String,
    @ColumnInfo(name = "vat_registration_status")
    val vatRegistrationStatus: String,
    @ColumnInfo(name = "vat_registration_number")
    val vatRegistrationNumber: String?,
    @ColumnInfo(name = "taxpayer_classification")
    val taxpayerClassification: String,
    @ColumnInfo(name = "income_tax_classification")
    val incomeTaxClassification: String,
    @ColumnInfo(name = "payroll_tax_applicable")
    val payrollTaxApplicable: Boolean,
    @ColumnInfo(name = "withholding_tax_applicable")
    val withholdingTaxApplicable: Boolean,
    @ColumnInfo(name = "e_invoice_applicable")
    val eInvoiceApplicable: Boolean,
    @ColumnInfo(name = "e_receipt_applicable")
    val eReceiptApplicable: Boolean,
    @ColumnInfo(name = "tax_registration_number")
    val taxRegistrationNumber: String?,
    @ColumnInfo(name = "tax_office_code")
    val taxOfficeCode: String?,
    @ColumnInfo(name = "tax_file_number")
    val taxFileNumber: String?,
    @ColumnInfo(name = "verification_status")
    val verificationStatus: String,
    @ColumnInfo(name = "notes")
    val notes: String?,
    @ColumnInfo(name = "updated_at_epoch_millis")
    val updatedAtEpochMillis: Long,
)
