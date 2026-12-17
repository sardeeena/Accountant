package com.example.di

import android.content.Context
import com.example.core.database.AccountantDatabase
import com.example.core.database.DatabaseIntegrityChecker
import com.example.core.security.AndroidKeyStoreCipher
import com.example.core.security.SecurityPreferencesStore
import com.example.data.AccountingPostingEngine
import com.example.data.AccountingReportService
import com.example.data.AuditRepository
import com.example.data.ChartOfAccountsRepository
import com.example.data.CompanyRepository
import com.example.data.JournalRepository
import com.example.data.OwnerAuthRepository

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: AccountantDatabase by lazy {
        AccountantDatabase.build(appContext)
    }

    val securityPreferencesStore: SecurityPreferencesStore by lazy {
        SecurityPreferencesStore(
            context = appContext,
            cipher = AndroidKeyStoreCipher(),
        )
    }

    val integrityChecker: DatabaseIntegrityChecker by lazy {
        DatabaseIntegrityChecker(database)
    }

    val auditRepository: AuditRepository by lazy {
        AuditRepository(database.auditLogDao())
    }

    val companyRepository: CompanyRepository by lazy {
        CompanyRepository(
            database = database,
            companyDao = database.companyDao(),
            accountingPeriodDao = database.accountingPeriodDao(),
            taxProfileDao = database.taxProfileDao(),
            auditLogDao = database.auditLogDao(),
            auditRepository = auditRepository,
            securityStore = securityPreferencesStore,
        )
    }

    val chartOfAccountsRepository: ChartOfAccountsRepository by lazy {
        ChartOfAccountsRepository(
            database = database,
            companyDao = database.companyDao(),
            chartDao = database.chartOfAccountDao(),
            journalDao = database.journalDao(),
            accountingAuditDao = database.accountingAuditAndClosureDao(),
            auditRepository = auditRepository,
        )
    }

    val accountingPostingEngine: AccountingPostingEngine by lazy {
        AccountingPostingEngine(
            database = database,
            companyDao = database.companyDao(),
            periodDao = database.accountingPeriodDao(),
            chartDao = database.chartOfAccountDao(),
            journalDao = database.journalDao(),
            accountingAuditDao = database.accountingAuditAndClosureDao(),
            auditRepository = auditRepository,
        )
    }

    val journalRepository: JournalRepository by lazy {
        JournalRepository(
            database = database,
            companyDao = database.companyDao(),
            periodDao = database.accountingPeriodDao(),
            chartDao = database.chartOfAccountDao(),
            journalDao = database.journalDao(),
            accountingAuditDao = database.accountingAuditAndClosureDao(),
            auditRepository = auditRepository,
        )
    }

    val accountingReportService: AccountingReportService by lazy {
        AccountingReportService(
            companyDao = database.companyDao(),
            periodDao = database.accountingPeriodDao(),
            chartDao = database.chartOfAccountDao(),
            journalDao = database.journalDao(),
        )
    }

    val ownerAuthRepository: OwnerAuthRepository by lazy {
        OwnerAuthRepository(
            database = database,
            ownerProfileDao = database.ownerProfileDao(),
            auditRepository = auditRepository,
            securityStore = securityPreferencesStore,
            integrityChecker = integrityChecker,
        )
    }
}
