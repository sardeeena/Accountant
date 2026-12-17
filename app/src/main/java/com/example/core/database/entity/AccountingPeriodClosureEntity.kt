package com.example.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "accounting_period_closures",
    foreignKeys = [
        ForeignKey(
            entity = CompanyEntity::class,
            parentColumns = ["id"],
            childColumns = ["company_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = AccountingPeriodEntity::class,
            parentColumns = ["id"],
            childColumns = ["accounting_period_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["company_id", "accounting_period_id"]),
        Index(value = ["accounting_period_id"]),
    ],
)
data class AccountingPeriodClosureEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "company_id")
    val companyId: String,
    @ColumnInfo(name = "accounting_period_id")
    val accountingPeriodId: String,
    @ColumnInfo(name = "action")
    val action: String,
    @ColumnInfo(name = "closing_date_epoch_day")
    val closingDateEpochDay: Long,
    @ColumnInfo(name = "performed_by")
    val performedBy: String,
    @ColumnInfo(name = "reason")
    val reason: String?,
    @ColumnInfo(name = "performed_at_epoch_millis")
    val performedAtEpochMillis: Long,
)
