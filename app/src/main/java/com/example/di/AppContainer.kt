package com.example.di

import android.content.Context
import com.example.core.database.AccountantDatabase
import com.example.core.database.DatabaseIntegrityChecker
import com.example.core.security.AndroidKeyStoreCipher
import com.example.core.security.SecurityPreferencesStore
import com.example.data.AuditRepository
import com.example.data.CompanyRepository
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
