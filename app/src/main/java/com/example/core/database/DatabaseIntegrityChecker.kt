package com.example.core.database

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class DatabaseIntegrityReport(
    val isHealthy: Boolean,
    val integrityCheckResult: String,
    val foreignKeyViolations: Int,
    val schemaVersion: Int,
    val checkedAtEpochMillis: Long,
)

class DatabaseIntegrityChecker(
    private val database: AccountantDatabase,
) {
    suspend fun runIntegrityCheck(
        nowEpochMillis: Long = System.currentTimeMillis(),
    ): DatabaseIntegrityReport = withContext(Dispatchers.IO) {
        val db = database.openHelper.readableDatabase

        val integrityResult = db.query("PRAGMA integrity_check").use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else "unknown"
        }

        var fkViolations = 0
        db.query("PRAGMA foreign_key_check").use { cursor ->
            while (cursor.moveToNext()) {
                fkViolations++
            }
        }

        val version = db.version
        DatabaseIntegrityReport(
            isHealthy = integrityResult.equals("ok", ignoreCase = true) && fkViolations == 0,
            integrityCheckResult = integrityResult,
            foreignKeyViolations = fkViolations,
            schemaVersion = version,
            checkedAtEpochMillis = nowEpochMillis,
        )
    }
}
