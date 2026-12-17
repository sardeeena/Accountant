package com.example.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.core.database.entity.AuditLogEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AuditLogDao {

    @Query("SELECT * FROM audit_logs ORDER BY timestamp_epoch_millis DESC, id DESC LIMIT :limit")
    fun observeRecentLogs(limit: Int = 50): Flow<List<AuditLogEntity>>

    @Query(
        """
        SELECT * FROM audit_logs
        WHERE company_id = :companyId
        ORDER BY timestamp_epoch_millis DESC, id DESC
        LIMIT :limit
        """,
    )
    fun observeCompanyLogs(companyId: String, limit: Int = 50): Flow<List<AuditLogEntity>>

    @Query("SELECT COUNT(*) FROM audit_logs")
    fun observeTotalCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM audit_logs WHERE company_id = :companyId")
    suspend fun countForCompany(companyId: String): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertLog(entry: AuditLogEntity): Long
}
