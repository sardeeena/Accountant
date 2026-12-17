package com.example.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "journal_lines",
    foreignKeys = [
        ForeignKey(
            entity = JournalEntryEntity::class,
            parentColumns = ["id"],
            childColumns = ["journal_entry_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = CompanyEntity::class,
            parentColumns = ["id"],
            childColumns = ["company_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = ChartOfAccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["account_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["journal_entry_id"]),
        Index(value = ["company_id", "account_id"]),
        Index(value = ["account_id"]),
    ],
)
data class JournalLineEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "journal_entry_id")
    val journalEntryId: String,
    @ColumnInfo(name = "company_id")
    val companyId: String,
    @ColumnInfo(name = "account_id")
    val accountId: String,
    @ColumnInfo(name = "description")
    val description: String?,
    @ColumnInfo(name = "debit_amount")
    val debitAmount: String,
    @ColumnInfo(name = "credit_amount")
    val creditAmount: String,
    @ColumnInfo(name = "currency_code")
    val currencyCode: String,
    @ColumnInfo(name = "exchange_rate")
    val exchangeRate: String,
    @ColumnInfo(name = "base_currency_debit")
    val baseCurrencyDebit: String,
    @ColumnInfo(name = "base_currency_credit")
    val baseCurrencyCredit: String,
    @ColumnInfo(name = "line_order")
    val lineOrder: Int,
)
