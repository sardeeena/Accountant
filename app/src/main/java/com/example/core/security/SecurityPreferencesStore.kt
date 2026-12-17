package com.example.core.security

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.securityDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "accountant_security_prefs",
)

data class SecuritySessionState(
    val failedAttempts: Int = 0,
    val lockoutUntilEpochMillis: Long = 0L,
    val lastBackgroundEpochMillis: Long = 0L,
)

class SecurityPreferencesStore(
    private val context: Context,
    private val cipher: KeyValueCipher = AndroidKeyStoreCipher(),
) {
    private object Keys {
        val FAILED_ATTEMPTS = intPreferencesKey("failed_attempts")
        val LOCKOUT_UNTIL = longPreferencesKey("lockout_until_epoch_ms")
        val LAST_BACKGROUND = longPreferencesKey("last_background_epoch_ms")
        val SEALED_WORKSPACE_ID = stringPreferencesKey("sealed_active_workspace_id")
        val UNSEALED_WORKSPACE_ID_JVM_FALLBACK = stringPreferencesKey("active_workspace_id_fallback")
    }

    suspend fun getSessionState(): SecuritySessionState =
        context.securityDataStore.data.map { prefs ->
            SecuritySessionState(
                failedAttempts = prefs[Keys.FAILED_ATTEMPTS] ?: 0,
                lockoutUntilEpochMillis = prefs[Keys.LOCKOUT_UNTIL] ?: 0L,
                lastBackgroundEpochMillis = prefs[Keys.LAST_BACKGROUND] ?: 0L,
            )
        }.first()

    suspend fun recordFailedAttempt(nowEpochMillis: Long): SecuritySessionState {
        var updated = SecuritySessionState()
        context.securityDataStore.edit { prefs ->
            val nextAttempts = (prefs[Keys.FAILED_ATTEMPTS] ?: 0) + 1
            val lockoutDurationMs = when {
                nextAttempts >= 10 -> 300_000L
                nextAttempts >= 5 -> 30_000L
                else -> 0L
            }
            val lockoutUntil = if (lockoutDurationMs > 0L) nowEpochMillis + lockoutDurationMs else 0L
            prefs[Keys.FAILED_ATTEMPTS] = nextAttempts
            prefs[Keys.LOCKOUT_UNTIL] = lockoutUntil
            updated = SecuritySessionState(
                failedAttempts = nextAttempts,
                lockoutUntilEpochMillis = lockoutUntil,
                lastBackgroundEpochMillis = prefs[Keys.LAST_BACKGROUND] ?: 0L,
            )
        }
        return updated
    }

    suspend fun clearFailedAttempts() {
        context.securityDataStore.edit { prefs ->
            prefs[Keys.FAILED_ATTEMPTS] = 0
            prefs[Keys.LOCKOUT_UNTIL] = 0L
        }
    }

    suspend fun recordBackgroundTimestamp(epochMillis: Long) {
        context.securityDataStore.edit { prefs ->
            prefs[Keys.LAST_BACKGROUND] = epochMillis
        }
    }

    suspend fun saveSealedActiveWorkspaceId(companyId: String?) {
        context.securityDataStore.edit { prefs ->
            if (companyId == null) {
                prefs.remove(Keys.SEALED_WORKSPACE_ID)
                prefs.remove(Keys.UNSEALED_WORKSPACE_ID_JVM_FALLBACK)
            } else {
                try {
                    prefs[Keys.SEALED_WORKSPACE_ID] = cipher.encrypt(companyId).encode()
                    prefs.remove(Keys.UNSEALED_WORKSPACE_ID_JVM_FALLBACK)
                } catch (_: java.security.KeyStoreException) {
                    // AndroidKeyStore is absent in pure JVM/Robolectric test environments.
                    prefs.remove(Keys.SEALED_WORKSPACE_ID)
                    prefs[Keys.UNSEALED_WORKSPACE_ID_JVM_FALLBACK] = companyId
                }
            }
        }
    }

    suspend fun readActiveWorkspaceId(): String? {
        val prefs = context.securityDataStore.data.first()
        val raw = prefs[Keys.SEALED_WORKSPACE_ID]
        if (raw != null) {
            val payload = EncryptedPayload.decode(raw)
            if (payload != null) {
                return cipher.decrypt(payload)
            }
        }
        return prefs[Keys.UNSEALED_WORKSPACE_ID_JVM_FALLBACK]
    }
}
