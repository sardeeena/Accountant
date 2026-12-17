package com.example.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.core.database.dao.AccountingAuditAndClosureDao
import com.example.core.database.dao.AccountingPeriodDao
import com.example.core.database.dao.AuditLogDao
import com.example.core.database.dao.ChartOfAccountDao
import com.example.core.database.dao.CompanyDao
import com.example.core.database.dao.JournalDao
import com.example.core.database.dao.OwnerProfileDao
import com.example.core.database.dao.TaxProfileDao
import com.example.core.database.entity.AccountingAuditRecordEntity
import com.example.core.database.entity.AccountingPeriodClosureEntity
import com.example.core.database.entity.AccountingPeriodEntity
import com.example.core.database.entity.AuditLogEntity
import com.example.core.database.entity.ChartOfAccountEntity
import com.example.core.database.entity.CompanyEntity
import com.example.core.database.entity.CompanySettingsEntity
import com.example.core.database.entity.JournalEntryEntity
import com.example.core.database.entity.JournalLineEntity
import com.example.core.database.entity.JournalReversalLinkEntity
import com.example.core.database.entity.JournalSequenceEntity
import com.example.core.database.entity.OwnerProfileEntity
import com.example.core.database.entity.TaxProfileEntity

@Database(
    entities = [
        OwnerProfileEntity::class,
        CompanyEntity::class,
        CompanySettingsEntity::class,
        AuditLogEntity::class,
        AccountingPeriodEntity::class,
        TaxProfileEntity::class,
        ChartOfAccountEntity::class,
        JournalEntryEntity::class,
        JournalLineEntity::class,
        JournalSequenceEntity::class,
        JournalReversalLinkEntity::class,
        AccountingPeriodClosureEntity::class,
        AccountingAuditRecordEntity::class,
    ],
    version = AccountantDatabase.CURRENT_VERSION,
    exportSchema = true,
)
abstract class AccountantDatabase : RoomDatabase() {

    abstract fun ownerProfileDao(): OwnerProfileDao
    abstract fun companyDao(): CompanyDao
    abstract fun auditLogDao(): AuditLogDao
    abstract fun accountingPeriodDao(): AccountingPeriodDao
    abstract fun taxProfileDao(): TaxProfileDao
    abstract fun chartOfAccountDao(): ChartOfAccountDao
    abstract fun journalDao(): JournalDao
    abstract fun accountingAuditAndClosureDao(): AccountingAuditAndClosureDao

    companion object {
        const val CURRENT_VERSION = 4
        const val DATABASE_NAME = "accountant_pro.db"

        fun build(context: Context): AccountantDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                AccountantDatabase::class.java,
                DATABASE_NAME,
            )
                .addMigrations(*AccountantMigrations.ALL)
                .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                .addCallback(
                    object : Callback() {
                        override fun onOpen(db: SupportSQLiteDatabase) {
                            super.onOpen(db)
                            db.execSQL("PRAGMA foreign_keys = ON")
                        }
                    },
                )
                .build()
    }
}
