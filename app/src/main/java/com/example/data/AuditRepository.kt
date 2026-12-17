package com.example.data

import com.example.core.database.dao.AuditLogDao
import com.example.core.database.entity.AuditLogEntity
import com.example.core.model.AuditLog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class AuditRepository(
    private val auditLogDao: AuditLogDao,
) {
    fun observeRecentLogs(limit: Int = 50): Flow<List<AuditLog>> =
        auditLogDao.observeRecentLogs(limit).map { rows -> rows.map { it.toDomain() } }

    fun observeCompanyLogs(companyId: String, limit: Int = 50): Flow<List<AuditLog>> =
        auditLogDao.observeCompanyLogs(companyId, limit).map { rows -> rows.map { it.toDomain() } }

    fun observeTotalCount(): Flow<Int> = auditLogDao.observeTotalCount()

    suspend fun logEvent(
        action: String,
        entityType: String,
        summary: String,
        entityId: String? = null,
        companyId: String? = null,
        actor: String = "OWNER",
        timestampEpochMillis: Long = System.currentTimeMillis(),
    ) {
        auditLogDao.insertLog(
            AuditLogEntity(
                companyId = companyId,
                actor = actor,
                action = action,
                entityType = entityType,
                entityId = entityId,
                summary = summary,
                timestampEpochMillis = timestampEpochMillis,
            ),
        )
    }
}
