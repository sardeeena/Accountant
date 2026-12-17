package com.example.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey

@Entity(
    tableName = "company_settings",
    foreignKeys = [
        ForeignKey(
            entity = CompanyEntity::class,
            parentColumns = ["id"],
            childColumns = ["company_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class CompanySettingsEntity(
    @PrimaryKey
    @ColumnInfo(name = "company_id")
    val companyId: String,
    @ColumnInfo(name = "accounting_standard")
    val accountingStandard: String,
    @ColumnInfo(name = "vat_registered")
    val vatRegistered: Boolean,
    @ColumnInfo(name = "e_invoice_enabled")
    val eInvoiceEnabled: Boolean,
    @ColumnInfo(name = "e_receipt_enabled")
    val eReceiptEnabled: Boolean,
    @ColumnInfo(name = "decimal_precision")
    val decimalPrecision: Int,
    @ColumnInfo(name = "lock_period_before_epoch_millis")
    val lockPeriodBeforeEpochMillis: Long?,
    @ColumnInfo(name = "updated_at_epoch_millis")
    val updatedAtEpochMillis: Long,
)
