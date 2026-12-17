package com.example.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.core.database.entity.TaxProfileEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TaxProfileDao {

    @Query("SELECT * FROM tax_profiles WHERE company_id = :companyId LIMIT 1")
    fun observeForCompany(companyId: String): Flow<TaxProfileEntity?>

    @Query("SELECT * FROM tax_profiles WHERE company_id = :companyId LIMIT 1")
    suspend fun getForCompanyOnce(companyId: String): TaxProfileEntity?

    @Query("SELECT COUNT(*) FROM tax_profiles WHERE company_id = :companyId")
    suspend fun countForCompany(companyId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTaxProfile(profile: TaxProfileEntity)
}
