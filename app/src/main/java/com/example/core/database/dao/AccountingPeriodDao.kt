package com.example.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.core.database.entity.AccountingPeriodEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountingPeriodDao {

    @Query(
        """
        SELECT * FROM accounting_periods
        WHERE company_id = :companyId
        ORDER BY start_date_epoch_day DESC, period_name ASC
        """,
    )
    fun observeForCompany(companyId: String): Flow<List<AccountingPeriodEntity>>

    @Query(
        """
        SELECT * FROM accounting_periods
        WHERE company_id = :companyId
          AND id != :excludeId
          AND start_date_epoch_day <= :endDateEpochDay
          AND :startDateEpochDay <= end_date_epoch_day
        """,
    )
    suspend fun findOverlapping(
        companyId: String,
        startDateEpochDay: Long,
        endDateEpochDay: Long,
        excludeId: String = "",
    ): List<AccountingPeriodEntity>

    @Query("SELECT * FROM accounting_periods WHERE id = :periodId AND company_id = :companyId LIMIT 1")
    suspend fun getForCompany(periodId: String, companyId: String): AccountingPeriodEntity?

    @Query("SELECT COUNT(*) FROM accounting_periods WHERE company_id = :companyId")
    suspend fun countForCompany(companyId: String): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPeriod(period: AccountingPeriodEntity)

    @Query(
        """
        UPDATE accounting_periods
        SET status = :status, updated_at_epoch_millis = :updatedAt
        WHERE id = :periodId AND company_id = :companyId
        """,
    )
    suspend fun updateStatusForCompany(
        periodId: String,
        companyId: String,
        status: String,
        updatedAt: Long,
    ): Int
}
