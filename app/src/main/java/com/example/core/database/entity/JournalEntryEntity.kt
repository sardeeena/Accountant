package com.example.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "journal_entries",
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
        Index(value = ["company_id"]),
        Index(value = ["accounting_period_id"]),
        Index(value = ["company_id", "entry_number"], unique = true),
        Index(value = ["company_id", "status", "entry_date_epoch_day"]),
    ],
)
data class JournalEntryEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "company_id")
    val companyId: String,
    @ColumnInfo(name = "accounting_period_id")
    val accountingPeriodId: String,
    @ColumnInfo(name = "entry_number")
    val entryNumber: String?,
    @ColumnInfo(name = "entry_date_epoch_day")
    val entryDateEpochDay: Long,
    @ColumnInfo(name = "description")
    val description: String,
    @ColumnInfo(name = "reference")
    val reference: String?,
    @ColumnInfo(name = "status")
    val status: String,
    @ColumnInfo(name = "source_type")
    val sourceType: String,
    @ColumnInfo(name = "source_id")
    val sourceId: String?,
    @ColumnInfo(name = "created_by")
    val createdBy: String,
    @ColumnInfo(name = "created_at_epoch_millis")
    val createdAtEpochMillis: Long,
    @ColumnInfo(name = "updated_at_epoch_millis")
    val updatedAtEpochMillis: Long,
    @ColumnInfo(name = "posted_at_epoch_millis")
    val postedAtEpochMillis: Long?,
    @ColumnInfo(name = "reversed_entry_id")
    val reversedEntryId: String?,
)
