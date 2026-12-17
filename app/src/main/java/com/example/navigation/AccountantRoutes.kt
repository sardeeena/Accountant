package com.example.navigation

import kotlinx.serialization.Serializable

sealed interface AccountantRoute {
    @Serializable
    data object Overview : AccountantRoute

    @Serializable
    data object Workspaces : AccountantRoute

    @Serializable
    data object Accounting : AccountantRoute

    @Serializable
    data object Modules : AccountantRoute

    @Serializable
    data object Security : AccountantRoute

    @Serializable
    data object CompanyCreate : AccountantRoute

    @Serializable
    data class CompanyEdit(val companyId: String) : AccountantRoute

    @Serializable
    data class CompanyDetail(val companyId: String) : AccountantRoute

    @Serializable
    data class ChartOfAccounts(val companyId: String) : AccountantRoute

    @Serializable
    data class JournalList(val companyId: String) : AccountantRoute

    @Serializable
    data class JournalEditor(val companyId: String, val journalId: String? = null) : AccountantRoute

    @Serializable
    data class JournalDetail(val companyId: String, val journalId: String) : AccountantRoute

    @Serializable
    data class GeneralLedger(val companyId: String, val accountId: String? = null) : AccountantRoute

    @Serializable
    data class TrialBalance(val companyId: String) : AccountantRoute
}
