package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.database.AccountantDatabase
import com.example.core.database.DatabaseIntegrityChecker
import com.example.core.security.EncryptedPayload
import com.example.core.security.KeyValueCipher
import com.example.core.security.SecurityPreferencesStore
import com.example.data.AuditRepository
import com.example.data.OwnerAuthRepository
import com.example.data.PinChangeResult
import com.example.data.PinVerifyResult
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private class InMemoryTestCipher : KeyValueCipher {
    override fun encrypt(plaintext: String): EncryptedPayload =
        EncryptedPayload("test_iv", plaintext)

    override fun decrypt(payload: EncryptedPayload): String? = payload.cipherTextBase64
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OwnerAuthRepositoryTest {

    private lateinit var db: AccountantDatabase
    private lateinit var auditRepo: AuditRepository
    private lateinit var authRepo: OwnerAuthRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AccountantDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val store = SecurityPreferencesStore(context, InMemoryTestCipher())
        auditRepo = AuditRepository(db.auditLogDao())
        authRepo = OwnerAuthRepository(
            database = db,
            ownerProfileDao = db.ownerProfileDao(),
            auditRepository = auditRepo,
            securityStore = store,
            integrityChecker = DatabaseIntegrityChecker(db),
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `owner setup, pin verification, lockout, and pin rotation work end-to-end`() = runBlocking {
        val profile = authRepo.initializeOwner(
            displayName = "Hossam El-Din",
            firmName = "El-Din CPA",
            email = "hossam@cpa.eg",
            pin = "112233".toCharArray(),
            biometricEnabled = false,
        )
        assertEquals("Hossam El-Din", profile.displayName)

        val ok = authRepo.verifyPin("112233".toCharArray(), nowEpochMillis = 10_000L)
        assertTrue(ok is PinVerifyResult.Unlocked)

        for (attempt in 1..4) {
            val bad = authRepo.verifyPin("999999".toCharArray(), nowEpochMillis = 20_000L + attempt)
            assertTrue(bad is PinVerifyResult.InvalidPin)
        }
        val fifth = authRepo.verifyPin("999999".toCharArray(), nowEpochMillis = 30_000L)
        assertTrue(fifth is PinVerifyResult.LockedOut)

        val rotated = authRepo.changePin("112233".toCharArray(), "445566".toCharArray())
        assertTrue(rotated is PinChangeResult.Success)

        val afterLockout = authRepo.verifyPin("445566".toCharArray(), nowEpochMillis = 100_000L)
        assertTrue(afterLockout is PinVerifyResult.Unlocked)

        val logs = auditRepo.observeRecentLogs().first()
        assertTrue(logs.any { it.action == "OWNER_INITIALIZED" })
        assertTrue(logs.any { it.action == "AUTH_FAILED" })
        assertTrue(logs.any { it.action == "OWNER_PIN_CHANGED" })
    }
}
