package com.mhyddnn.mubarokappmobile.feature.invoice_outlet.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.mhyddnn.mubarokappmobile.core.common.Result
import com.mhyddnn.mubarokappmobile.feature.invoice_outlet.domain.InvoiceOutletRepository
import com.mhyddnn.mubarokappmobile.feature.salescanvas.SalesCanvasRoutes
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class InvoiceOutletDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: InvoiceOutletRepository,
) : ViewModel() {

    val invoiceId: Int = runCatching {
        savedStateHandle.toRoute<SalesCanvasRoutes.InvoiceOutletDetail>().id
    }.getOrDefault(savedStateHandle.get<Int>("id") ?: 0)

    private val _uiState = MutableStateFlow(InvoiceOutletDetailUiState())
    val uiState: StateFlow<InvoiceOutletDetailUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            val cached = if (_uiState.value.invoice == null && invoiceId > 0) {
                repository.cachedInvoice(invoiceId)
            } else {
                null
            }
            _uiState.update {
                val inv = it.invoice ?: cached
                it.copy(isLoading = inv == null, invoice = inv, errorMessage = null)
            }
            if (invoiceId <= 0) {
                _uiState.update { it.copy(isLoading = false, errorMessage = "ID Invoice tidak valid") }
                return@launch
            }
            when (val result = repository.getInvoice(invoiceId)) {
                is Result.Success -> _uiState.update {
                    it.copy(isLoading = false, invoice = result.data, offlineMessage = null, errorMessage = null)
                }
                is Result.Error -> _uiState.update {
                    if (it.invoice != null) it.copy(isLoading = false, offlineMessage = result.message)
                    else it.copy(isLoading = false, errorMessage = result.message)
                }
                Result.Loading -> Unit
            }
        }
    }
}
