package com.example.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "chart_of_accounts",
    foreignKeys = [
        ForeignKey(
            entity = CompanyEntity::class,
            parentColumns = ["id"],
            childColumns = ["company_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = ChartOfAccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["parent_account_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["company_id"]),
        Index(value = ["parent_account_id"]),
        Index(value = ["company_id", "account_code"], unique = true),
        Index(value = ["company_id", "account_type", "is_active"]),
    ],
)
data class ChartOfAccountEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "company_id")
    val companyId: String,
    @ColumnInfo(name = "account_code")
    val accountCode: String,
    @ColumnInfo(name = "account_name")
    val accountName: String,
    @ColumnInfo(name = "description")
    val description: String?,
    @ColumnInfo(name = "parent_account_id")
    val parentAccountId: String?,
    @ColumnInfo(name = "account_type")
    val accountType: String,
    @ColumnInfo(name = "account_subtype")
    val accountSubtype: String,
    @ColumnInfo(name = "normal_balance")
    val normalBalance: String,
    @ColumnInfo(name = "is_active")
    val isActive: Boolean,
    @ColumnInfo(name = "is_system_account")
    val isSystemAccount: Boolean,
    @ColumnInfo(name = "is_postable")
    val isPostable: Boolean,
    @ColumnInfo(name = "created_at_epoch_millis")
    val createdAtEpochMillis: Long,
    @ColumnInfo(name = "updated_at_epoch_millis")
    val updatedAtEpochMillis: Long,
)
