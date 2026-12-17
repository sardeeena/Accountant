package com.example.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.core.database.entity.AccountingAuditRecordEntity
import com.example.core.database.entity.AccountingPeriodClosureEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountingAuditAndClosureDao {

    @Query(
        """
        SELECT * FROM accounting_period_closures
        WHERE company_id = :companyId
        ORDER BY performed_at_epoch_millis DESC
        """,
    )
    fun observeClosuresForCompany(companyId: String): Flow<List<AccountingPeriodClosureEntity>>

    @Query(
        """
        SELECT * FROM accounting_period_closures
        WHERE company_id = :companyId AND accounting_period_id = :periodId
        ORDER BY performed_at_epoch_millis DESC
        """,
    )
    suspend fun listClosuresForPeriod(
        companyId: String,
        periodId: String,
    ): List<AccountingPeriodClosureEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPeriodClosure(closure: AccountingPeriodClosureEntity)

    @Query(
        """
        SELECT * FROM accounting_audit_records
        WHERE company_id = :companyId
        ORDER BY timestamp_epoch_millis DESC, id DESC
        LIMIT :limit
        """,
    )
    fun observeAccountingAuditForCompany(
        companyId: String,
        limit: Int = 100,
    ): Flow<List<AccountingAuditRecordEntity>>

    @Query(
        """
        SELECT * FROM accounting_audit_records
        WHERE company_id = :companyId AND entity_id = :entityId
        ORDER BY timestamp_epoch_millis DESC, id DESC
        """,
    )
    suspend fun listAuditForEntity(
        companyId: String,
        entityId: String,
    ): List<AccountingAuditRecordEntity>

    @Insert
    suspend fun insertAccountingAudit(record: AccountingAuditRecordEntity)
}
