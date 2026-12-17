package com.example.core.database.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Update
import com.example.core.database.entity.CompanyEntity
import com.example.core.database.entity.CompanySettingsEntity
import com.example.core.database.entity.TaxProfileEntity
import kotlinx.coroutines.flow.Flow

data class CompanyWithSettingsRow(
    @Embedded val company: CompanyEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "company_id",
    )
    val settings: CompanySettingsEntity?,
    @Relation(
        parentColumn = "id",
        entityColumn = "company_id",
    )
    val taxProfile: TaxProfileEntity?,
)

@Dao
interface CompanyDao {

    @Transaction
    @Query("SELECT * FROM companies ORDER BY is_archived ASC, display_name ASC")
    fun observeAllCompanies(): Flow<List<CompanyWithSettingsRow>>

    @Transaction
    @Query("SELECT * FROM companies WHERE is_archived = 0 ORDER BY display_name ASC")
    fun observeActiveCompanies(): Flow<List<CompanyWithSettingsRow>>

    @Transaction
    @Query("SELECT * FROM companies WHERE id = :companyId LIMIT 1")
    fun observeCompanyWithSettings(companyId: String): Flow<CompanyWithSettingsRow?>

    @Transaction
    @Query("SELECT * FROM companies WHERE id = :companyId LIMIT 1")
    suspend fun getCompanyWithSettings(companyId: String): CompanyWithSettingsRow?

    @Query("SELECT COUNT(*) FROM companies WHERE is_archived = 0")
    fun observeCompanyCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM companies WHERE UPPER(code) = UPPER(:code) AND id != :excludeCompanyId")
    suspend fun countCompaniesWithCode(code: String, excludeCompanyId: String = ""): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCompany(company: CompanyEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSettings(settings: CompanySettingsEntity)

    @Update
    suspend fun updateCompany(company: CompanyEntity)

    @Update
    suspend fun updateSettings(settings: CompanySettingsEntity)

    @Query(
        """
        UPDATE companies
        SET is_active = :isActive,
            is_archived = :isArchived,
            archived_at_epoch_millis = :archivedAt,
            updated_at_epoch_millis = :updatedAt
        WHERE id = :companyId
        """,
    )
    suspend fun updateArchiveState(
        companyId: String,
        isActive: Boolean,
        isArchived: Boolean,
        archivedAt: Long?,
        updatedAt: Long,
    )

    @Query("DELETE FROM companies WHERE id = :companyId")
    suspend fun deleteCompanyById(companyId: String): Int

    @Transaction
    suspend fun insertCompanyWithSettings(
        company: CompanyEntity,
        settings: CompanySettingsEntity,
        taxProfile: TaxProfileEntity,
        insertTaxProfile: suspend (TaxProfileEntity) -> Unit,
    ) {
        insertCompany(company)
        insertSettings(settings)
        insertTaxProfile(taxProfile)
    }
}
