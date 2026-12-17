package com.example.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "accounting_periods",
    foreignKeys = [
        ForeignKey(
            entity = CompanyEntity::class,
            parentColumns = ["id"],
            childColumns = ["company_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["company_id"]),
        Index(value = ["company_id", "period_name"], unique = true),
        Index(value = ["company_id", "start_date_epoch_day", "end_date_epoch_day"]),
    ],
)
data class AccountingPeriodEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "company_id")
    val companyId: String,
    @ColumnInfo(name = "fiscal_year_label")
    val fiscalYearLabel: String,
    @ColumnInfo(name = "period_name")
    val periodName: String,
    @ColumnInfo(name = "start_date_epoch_day")
    val startDateEpochDay: Long,
    @ColumnInfo(name = "end_date_epoch_day")
    val endDateEpochDay: Long,
    @ColumnInfo(name = "status")
    val status: String,
    @ColumnInfo(name = "notes")
    val notes: String?,
    @ColumnInfo(name = "created_at_epoch_millis")
    val createdAtEpochMillis: Long,
    @ColumnInfo(name = "updated_at_epoch_millis")
    val updatedAtEpochMillis: Long,
)
