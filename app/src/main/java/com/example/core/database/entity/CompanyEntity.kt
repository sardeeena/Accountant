package com.example.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "companies",
    indices = [
        Index(value = ["code"], unique = true),
        Index(value = ["tax_registration_number"]),
        Index(value = ["is_active", "is_archived"]),
    ],
)
data class CompanyEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "code")
    val code: String,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "display_name")
    val displayName: String,
    @ColumnInfo(name = "name_ar")
    val nameAr: String?,
    @ColumnInfo(name = "legal_entity_type")
    val legalEntityType: String,
    @ColumnInfo(name = "tax_registration_number")
    val taxRegistrationNumber: String?,
    @ColumnInfo(name = "vat_registration_number")
    val vatRegistrationNumber: String?,
    @ColumnInfo(name = "commercial_registration_number")
    val commercialRegistrationNumber: String?,
    @ColumnInfo(name = "tax_office")
    val taxOffice: String?,
    @ColumnInfo(name = "business_activity")
    val businessActivity: String?,
    @ColumnInfo(name = "business_address")
    val businessAddress: String?,
    @ColumnInfo(name = "contact_email")
    val contactEmail: String?,
    @ColumnInfo(name = "contact_phone")
    val contactPhone: String?,
    @ColumnInfo(name = "base_currency_code")
    val baseCurrencyCode: String,
    @ColumnInfo(name = "fiscal_year_start_month")
    val fiscalYearStartMonth: Int,
    @ColumnInfo(name = "fiscal_year_start_day")
    val fiscalYearStartDay: Int,
    @ColumnInfo(name = "fiscal_year_end_month")
    val fiscalYearEndMonth: Int,
    @ColumnInfo(name = "fiscal_year_end_day")
    val fiscalYearEndDay: Int,
    @ColumnInfo(name = "notes")
    val notes: String?,
    @ColumnInfo(name = "is_active")
    val isActive: Boolean,
    @ColumnInfo(name = "is_archived")
    val isArchived: Boolean,
    @ColumnInfo(name = "archived_at_epoch_millis")
    val archivedAtEpochMillis: Long?,
    @ColumnInfo(name = "created_at_epoch_millis")
    val createdAtEpochMillis: Long,
    @ColumnInfo(name = "updated_at_epoch_millis")
    val updatedAtEpochMillis: Long,
)
