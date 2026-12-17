package com.example.data

import androidx.room.withTransaction
import com.example.core.database.AccountantDatabase
import com.example.core.database.DatabaseIntegrityChecker
import com.example.core.database.DatabaseIntegrityReport
import com.example.core.database.dao.OwnerProfileDao
import com.example.core.database.entity.OwnerProfileEntity
import com.example.core.model.OwnerProfile
import com.example.core.security.HashedPin
import com.example.core.security.PinHasher
import com.example.core.security.SecurityPreferencesStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

sealed interface PinVerifyResult {
    data class Unlocked(val profile: OwnerProfile) : PinVerifyResult
    data class InvalidPin(val failedAttempts: Int) : PinVerifyResult
    data class LockedOut(val retryAfterSeconds: Long) : PinVerifyResult
    data object NotInitialized : PinVerifyResult
}

sealed interface PinChangeResult {
    data object Success : PinChangeResult
    data class Error(val message: String) : PinChangeResult
}

class OwnerAuthRepository(
    private val database: AccountantDatabase,
    private val ownerProfileDao: OwnerProfileDao,
    private val auditRepository: AuditRepository,
    private val securityStore: SecurityPreferencesStore,
    private val integrityChecker: DatabaseIntegrityChecker,
) {
    fun observeOwner(): Flow<OwnerProfile?> =
        ownerProfileDao.observeOwner().map { it?.toDomain() }

    suspend fun getOwnerOnce(): OwnerProfile? =
        ownerProfileDao.getOwnerOnce()?.toDomain()

    suspend fun initializeOwner(
        displayName: String,
        firmName: String?,
        email: String?,
        pin: CharArray,
        biometricEnabled: Boolean,
    ): OwnerProfile {
        val cleanName = displayName.trim()
        require(cleanName.isNotBlank()) { "Accountant display name is required." }
        require(ownerProfileDao.getOwnerOnce() == null) {
            "Single-owner profile already initialized."
        }
        val hashed = PinHasher.hashPin(pin)
        val now = System.currentTimeMillis()
        val entity = OwnerProfileEntity(
            id = PRIMARY_OWNER_ID,
            displayName = cleanName,
            email = email?.trim()?.takeIf { it.isNotEmpty() },
            firmName = firmName?.trim()?.takeIf { it.isNotEmpty() },
            pinSalt = hashed.saltBase64,
            pinHash = hashed.hashBase64,
            biometricEnabled = biometricEnabled,
            autoLockTimeoutMinutes = DEFAULT_AUTO_LOCK_MINUTES,
            createdAtEpochMillis = now,
            updatedAtEpochMillis = now,
        )

        database.withTransaction {
            ownerProfileDao.insertOwner(entity)
            auditRepository.logEvent(
                action = "OWNER_INITIALIZED",
                entityType = "OWNER_PROFILE",
                entityId = PRIMARY_OWNER_ID,
                summary = "Initialized single-owner workspace for $cleanName",
                timestampEpochMillis = now,
            )
        }
        securityStore.clearFailedAttempts()
        return entity.toDomain()
    }

    suspend fun verifyPin(
        pin: CharArray,
        nowEpochMillis: Long = System.currentTimeMillis(),
    ): PinVerifyResult {
        val owner = ownerProfileDao.getOwnerOnce() ?: return PinVerifyResult.NotInitialized
        val session = securityStore.getSessionState()
        if (session.lockoutUntilEpochMillis > nowEpochMillis) {
            val remainingSec = ((session.lockoutUntilEpochMillis - nowEpochMillis) / 1000L).coerceAtLeast(1L)
            return PinVerifyResult.LockedOut(remainingSec)
        }

        val matches = PinHasher.verifyPin(
            pin = pin,
            expected = HashedPin(saltBase64 = owner.pinSalt, hashBase64 = owner.pinHash),
        )
        return if (matches) {
            securityStore.clearFailedAttempts()
            auditRepository.logEvent(
                action = "OWNER_UNLOCKED_PIN",
                entityType = "SESSION",
                entityId = owner.id,
                summary = "Workspace unlocked via owner PIN",
                timestampEpochMillis = nowEpochMillis,
            )
            PinVerifyResult.Unlocked(owner.toDomain())
        } else {
            val updated = securityStore.recordFailedAttempt(nowEpochMillis)
            auditRepository.logEvent(
                action = "AUTH_FAILED",
                entityType = "SESSION",
                entityId = owner.id,
                summary = "Failed PIN unlock attempt #${updated.failedAttempts}",
                timestampEpochMillis = nowEpochMillis,
            )
            if (updated.lockoutUntilEpochMillis > nowEpochMillis) {
                val retrySec = ((updated.lockoutUntilEpochMillis - nowEpochMillis) / 1000L).coerceAtLeast(1L)
                PinVerifyResult.LockedOut(retrySec)
            } else {
                PinVerifyResult.InvalidPin(updated.failedAttempts)
            }
        }
    }

    suspend fun recordBiometricUnlock(nowEpochMillis: Long = System.currentTimeMillis()): OwnerProfile? {
        val owner = ownerProfileDao.getOwnerOnce() ?: return null
        securityStore.clearFailedAttempts()
        auditRepository.logEvent(
            action = "OWNER_UNLOCKED_BIOMETRIC",
            entityType = "SESSION",
            entityId = owner.id,
            summary = "Workspace unlocked via device biometrics",
            timestampEpochMillis = nowEpochMillis,
        )
        return owner.toDomain()
    }

    suspend fun recordSessionLocked(nowEpochMillis: Long = System.currentTimeMillis()) {
        val owner = ownerProfileDao.getOwnerOnce() ?: return
        auditRepository.logEvent(
            action = "SESSION_LOCKED",
            entityType = "SESSION",
            entityId = owner.id,
            summary = "Owner locked accounting workspace",
            timestampEpochMillis = nowEpochMillis,
        )
    }

    suspend fun updateBiometricEnabled(enabled: Boolean) {
        val owner = ownerProfileDao.getOwnerOnce() ?: return
        val now = System.currentTimeMillis()
        database.withTransaction {
            ownerProfileDao.updateBiometricEnabled(owner.id, enabled, now)
            auditRepository.logEvent(
                action = "BIOMETRIC_SETTING_CHANGED",
                entityType = "OWNER_PROFILE",
                entityId = owner.id,
                summary = if (enabled) "Enabled biometric unlock" else "Disabled biometric unlock",
                timestampEpochMillis = now,
            )
        }
    }

    suspend fun updateAutoLockTimeout(minutes: Int) {
        val safeMinutes = minutes.coerceIn(1, 60)
        val owner = ownerProfileDao.getOwnerOnce() ?: return
        val now = System.currentTimeMillis()
        database.withTransaction {
            ownerProfileDao.updateAutoLockTimeout(owner.id, safeMinutes, now)
            auditRepository.logEvent(
                action = "AUTO_LOCK_UPDATED",
                entityType = "OWNER_PROFILE",
                entityId = owner.id,
                summary = "Updated auto-lock timeout to $safeMinutes minute(s)",
                timestampEpochMillis = now,
            )
        }
    }

    suspend fun changePin(currentPin: CharArray, newPin: CharArray): PinChangeResult {
        val owner = ownerProfileDao.getOwnerOnce() ?: return PinChangeResult.Error("Owner profile not found.")
        val currentMatches = PinHasher.verifyPin(
            currentPin,
            HashedPin(owner.pinSalt, owner.pinHash),
        )
        if (!currentMatches) {
            return PinChangeResult.Error("Current PIN is incorrect.")
        }
        if (!PinHasher.isValidPinFormat(newPin)) {
            return PinChangeResult.Error(
                "New PIN must be ${PinHasher.MIN_PIN_LENGTH} to ${PinHasher.MAX_PIN_LENGTH} numeric digits.",
            )
        }
        val hashed = PinHasher.hashPin(newPin)
        val now = System.currentTimeMillis()
        database.withTransaction {
            ownerProfileDao.updatePin(owner.id, hashed.saltBase64, hashed.hashBase64, now)
            auditRepository.logEvent(
                action = "OWNER_PIN_CHANGED",
                entityType = "OWNER_PROFILE",
                entityId = owner.id,
                summary = "Owner updated access PIN",
                timestampEpochMillis = now,
            )
        }
        return PinChangeResult.Success
    }

    suspend fun recordBackgroundEvent(nowEpochMillis: Long = System.currentTimeMillis()) {
        securityStore.recordBackgroundTimestamp(nowEpochMillis)
    }

    suspend fun shouldAutoLockOnResume(nowEpochMillis: Long = System.currentTimeMillis()): Boolean {
        val owner = ownerProfileDao.getOwnerOnce() ?: return false
        val session = securityStore.getSessionState()
        if (session.lastBackgroundEpochMillis <= 0L) return false
        val elapsedMillis = nowEpochMillis - session.lastBackgroundEpochMillis
        val timeoutMillis = owner.autoLockTimeoutMinutes * 60_000L
        return elapsedMillis >= timeoutMillis
    }

    suspend fun runDatabaseIntegrityCheck(): DatabaseIntegrityReport {
        val report = integrityChecker.runIntegrityCheck()
        auditRepository.logEvent(
            action = if (report.isHealthy) "DB_INTEGRITY_VERIFIED" else "DB_INTEGRITY_ALERT",
            entityType = "DATABASE",
            entityId = AccountantDatabase.DATABASE_NAME,
            summary = "Schema v${report.schemaVersion}: integrity=${report.integrityCheckResult}, fk_violations=${report.foreignKeyViolations}",
            timestampEpochMillis = report.checkedAtEpochMillis,
        )
        return report
    }

    companion object {
        const val PRIMARY_OWNER_ID = "owner_primary"
        const val DEFAULT_AUTO_LOCK_MINUTES = 5
    }
}
