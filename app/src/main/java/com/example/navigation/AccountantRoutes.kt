package com.example.navigation

import kotlinx.serialization.Serializable

sealed interface AccountantRoute {
    @Serializable
    data object Overview : AccountantRoute

    @Serializable
    data object Workspaces : AccountantRoute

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
}
