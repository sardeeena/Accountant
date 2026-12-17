package com.example.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.core.database.entity.ChartOfAccountEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ChartOfAccountDao {

    @Query(
        """
        SELECT * FROM chart_of_accounts
        WHERE company_id = :companyId
        ORDER BY account_code ASC
        """,
    )
    fun observeForCompany(companyId: String): Flow<List<ChartOfAccountEntity>>

    @Query(
        """
        SELECT * FROM chart_of_accounts
        WHERE company_id = :companyId
        ORDER BY account_code ASC
        """,
    )
    suspend fun listForCompany(companyId: String): List<ChartOfAccountEntity>

    @Query(
        """
        SELECT * FROM chart_of_accounts
        WHERE id = :accountId AND company_id = :companyId
        LIMIT 1
        """,
    )
    suspend fun getForCompany(accountId: String, companyId: String): ChartOfAccountEntity?

    @Query(
        """
        SELECT * FROM chart_of_accounts
        WHERE id = :accountId AND company_id = :companyId
        LIMIT 1
        """,
    )
    fun observeAccountForCompany(accountId: String, companyId: String): Flow<ChartOfAccountEntity?>

    @Query(
        """
        SELECT COUNT(*) FROM chart_of_accounts
        WHERE company_id = :companyId
          AND UPPER(account_code) = UPPER(:code)
          AND id != :excludeAccountId
        """,
    )
    suspend fun countCodeInCompany(
        companyId: String,
        code: String,
        excludeAccountId: String = "",
    ): Int

    @Query(
        """
        SELECT COUNT(*) FROM chart_of_accounts
        WHERE company_id = :companyId AND parent_account_id = :parentAccountId
        """,
    )
    suspend fun countChildren(companyId: String, parentAccountId: String): Int

    @Query(
        """
        SELECT COUNT(*) FROM chart_of_accounts
        WHERE company_id = :companyId AND parent_account_id = :parentAccountId AND is_active = 1
        """,
    )
    suspend fun countActiveChildren(companyId: String, parentAccountId: String): Int

    @Query(
        """
        SELECT COUNT(*) FROM chart_of_accounts
        WHERE company_id = :companyId
        """,
    )
    suspend fun countForCompany(companyId: String): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAccount(account: ChartOfAccountEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAccountsIgnoreConflicts(accounts: List<ChartOfAccountEntity>)

    @Update
    suspend fun updateAccount(account: ChartOfAccountEntity)

    @Query(
        """
        DELETE FROM chart_of_accounts
        WHERE id = :accountId AND company_id = :companyId
        """,
    )
    suspend fun deleteForCompany(accountId: String, companyId: String): Int

    @Transaction
    suspend fun insertStarterAccountsIfMissing(accounts: List<ChartOfAccountEntity>) {
        insertAccountsIgnoreConflicts(accounts)
    }
}
