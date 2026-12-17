package com.example.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.core.database.entity.OwnerProfileEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface OwnerProfileDao {

    @Query("SELECT * FROM owner_profile LIMIT 1")
    fun observeOwner(): Flow<OwnerProfileEntity?>

    @Query("SELECT * FROM owner_profile LIMIT 1")
    suspend fun getOwnerOnce(): OwnerProfileEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertOwner(profile: OwnerProfileEntity)

    @Query(
        """
        UPDATE owner_profile
        SET pin_salt = :pinSalt, pin_hash = :pinHash, updated_at_epoch_millis = :updatedAt
        WHERE id = :ownerId
        """,
    )
    suspend fun updatePin(ownerId: String, pinSalt: String, pinHash: String, updatedAt: Long)

    @Query(
        """
        UPDATE owner_profile
        SET biometric_enabled = :enabled, updated_at_epoch_millis = :updatedAt
        WHERE id = :ownerId
        """,
    )
    suspend fun updateBiometricEnabled(ownerId: String, enabled: Boolean, updatedAt: Long)

    @Query(
        """
        UPDATE owner_profile
        SET auto_lock_timeout_minutes = :minutes, updated_at_epoch_millis = :updatedAt
        WHERE id = :ownerId
        """,
    )
    suspend fun updateAutoLockTimeout(ownerId: String, minutes: Int, updatedAt: Long)
}
