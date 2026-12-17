package com.example.feature.workspace

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.model.AccountingStandard
import com.example.core.model.CompanyDraft
import com.example.core.model.LegalEntityType
import com.example.data.CompanyRepository
import com.example.data.CompanyResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CompanyFormUiState(
    val isEditing: Boolean = false,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val draft: CompanyDraft = CompanyDraft(legalName = "", code = ""),
    val errorMessage: String? = null,
    val savedCompanyId: String? = null,
)

class CompanyFormViewModel(
    private val companyRepository: CompanyRepository,
    private val editingCompanyId: String?,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        CompanyFormUiState(
            isEditing = editingCompanyId != null,
            isLoading = editingCompanyId != null,
        ),
    )
    val uiState: StateFlow<CompanyFormUiState> = _uiState.asStateFlow()

    init {
        if (editingCompanyId != null) {
            viewModelScope.launch {
                val existing = companyRepository.getWorkspaceById(editingCompanyId)
                if (existing == null) {
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = "Company workspace not found.")
                    }
                } else {
                    val c = existing.company
                    val s = existing.settings
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            draft = CompanyDraft(
                                legalName = c.name,
                                displayName = c.displayName,
                                code = c.code,
                                legalEntityType = c.legalEntityType,
                                commercialRegistrationNumber = c.commercialRegistrationNumber.orEmpty(),
                                taxRegistrationNumber = c.taxRegistrationNumber.orEmpty(),
                                vatRegistrationNumber = c.vatRegistrationNumber.orEmpty(),
                                taxOffice = c.taxOffice.orEmpty(),
                                businessActivity = c.businessActivity.orEmpty(),
                                businessAddress = c.businessAddress.orEmpty(),
                                contactEmail = c.contactEmail.orEmpty(),
                                contactPhone = c.contactPhone.orEmpty(),
                                baseCurrencyCode = c.baseCurrencyCode,
                                accountingStandard = s?.accountingStandard ?: AccountingStandard.EAS,
                                decimalPrecision = s?.decimalPrecision ?: 2,
                                fiscalYearStartMonth = c.fiscalYearStartMonth,
                                fiscalYearStartDay = c.fiscalYearStartDay,
                                fiscalYearEndMonth = c.fiscalYearEndMonth,
                                fiscalYearEndDay = c.fiscalYearEndDay,
                                vatRegistered = s?.vatRegistered ?: false,
                                eInvoiceEnabled = s?.eInvoiceEnabled ?: false,
                                eReceiptEnabled = s?.eReceiptEnabled ?: false,
                                notes = c.notes.orEmpty(),
                            ),
                        )
                    }
                }
            }
        }
    }

    fun updateDraft(transform: (CompanyDraft) -> CompanyDraft) {
        _uiState.update { state ->
            state.copy(
                draft = transform(state.draft),
                errorMessage = null,
            )
        }
    }

    fun save() {
        val current = _uiState.value
        if (current.isSaving) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            val result = if (editingCompanyId == null) {
                companyRepository.createCompany(current.draft, selectAsActive = true)
            } else {
                companyRepository.updateCompany(editingCompanyId, current.draft)
            }
            when (result) {
                is CompanyResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            savedCompanyId = result.data.company.id,
                            errorMessage = null,
                        )
                    }
                }
                is CompanyResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = result.message,
                        )
                    }
                }
            }
        }
    }

    class Factory(
        private val companyRepository: CompanyRepository,
        private val editingCompanyId: String?,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            CompanyFormViewModel(companyRepository, editingCompanyId) as T
    }
}
