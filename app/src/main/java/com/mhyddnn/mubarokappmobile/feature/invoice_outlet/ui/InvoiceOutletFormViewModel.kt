package com.mhyddnn.mubarokappmobile.feature.invoice_outlet.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mhyddnn.mubarokappmobile.core.common.Result
import com.mhyddnn.mubarokappmobile.feature.invoice_outlet.domain.CreateInvoiceOutletOutcome
import com.mhyddnn.mubarokappmobile.feature.invoice_outlet.domain.InvoiceOutletRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class InvoiceOutletFormViewModel @Inject constructor(
    private val repository: InvoiceOutletRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(InvoiceOutletFormUiState())
    val uiState: StateFlow<InvoiceOutletFormUiState> = _uiState.asStateFlow()

    private var stokSalesJob: Job? = null

    init {
        loadMaster()
    }

    fun loadMaster() {
        _uiState.update { it.copy(isLoading = it.master == null, loadError = null) }
        viewModelScope.launch {
            if (_uiState.value.master == null) {
                repository.cachedMasterData()?.let { cached ->
                    _uiState.update { it.copy(isLoading = false, master = cached) }
                }
            }
            when (val result = repository.getMasterData()) {
                is Result.Success -> _uiState.update { it.copy(isLoading = false, master = result.data, loadError = null) }
                is Result.Error -> _uiState.update { it.copy(isLoading = false, loadError = result.message) }
                Result.Loading -> Unit
            }
        }
    }

    fun retryLoadMaster() {
        loadMaster()
    }

    fun selectRencana(id: Int?) {
        stokSalesJob?.cancel()
        _uiState.update { state ->
            val selectedPlan = state.master?.plans?.firstOrNull { it.id == id }
            val currentOutletValid = id != null && selectedPlan != null && state.outletId != null && state.outletId in selectedPlan.outletIds
            val newOutletId = if (currentOutletValid) state.outletId else null

            state.copy(
                rencanaId = id,
                outletId = newOutletId,
                stokSalesList = emptyList(),
                details = listOf(InvoiceDetailRow()),
                isLoadingStokSales = id != null && id > 0,
                stokSalesError = null,
                fieldErrors = state.fieldErrors - setOf("id_rencana", "id_outlet") - state.fieldErrors.keys.filter { it.startsWith("detailInvoice.") }.toSet(),
            )
        }
        if (id == null || id <= 0) return

        stokSalesJob = viewModelScope.launch {
            when (val result = repository.getStokSales(id)) {
                is Result.Success -> {
                    if (_uiState.value.rencanaId == id) {
                        val newStokSales = result.data
                        val normalBatchIds = newStokSales.filter { it.kondisi == "NORMAL" }.map { it.idBatch }.toSet()
                        val normalProductIds = newStokSales.filter { it.kondisi == "NORMAL" }.map { it.idProduk }.toSet()

                        _uiState.update { state ->
                            val cleanedDetails = state.details.map { row ->
                                val validProd = row.produkId != null && row.produkId in normalProductIds
                                val validBatch = row.batchId != null && row.batchId in normalBatchIds
                                when {
                                    !validProd && !validBatch -> InvoiceDetailRow()
                                    !validBatch -> row.copy(batchId = null)
                                    !validProd -> row.copy(produkId = null, batchId = null)
                                    else -> row
                                }
                            }
                            state.copy(
                                stokSalesList = newStokSales,
                                isLoadingStokSales = false,
                                stokSalesError = null,
                                details = cleanedDetails.ifEmpty { listOf(InvoiceDetailRow()) },
                            )
                        }
                    }
                }
                is Result.Error -> {
                    if (_uiState.value.rencanaId == id) {
                        _uiState.update {
                            it.copy(
                                isLoadingStokSales = false,
                                stokSalesError = result.message,
                            )
                        }
                    }
                }
                Result.Loading -> Unit
            }
        }
    }

    fun retryLoadStokSales() {
        val currentRencanaId = _uiState.value.rencanaId
        if (currentRencanaId != null && currentRencanaId > 0) {
            selectRencana(currentRencanaId)
        }
    }

    fun edit(transform: (InvoiceOutletFormUiState) -> InvoiceOutletFormUiState) {
        _uiState.update(transform)
    }

    fun addDetailRow() {
        _uiState.update { state ->
            state.copy(
                details = state.details + InvoiceDetailRow(),
                fieldErrors = state.fieldErrors.toMutableMap().apply {
                    remove("detailInvoice")
                },
            )
        }
    }

    fun removeDetailRow(index: Int) {
        _uiState.update { state ->
            state.copy(
                details = state.details.filterIndexed { i, _ -> i != index },
                fieldErrors = state.fieldErrors.toMutableMap().apply {
                    remove("detailInvoice")
                    keys.removeIf { it.startsWith("detailInvoice.") }
                },
            )
        }
    }

    fun updateDetailRow(index: Int, row: InvoiceDetailRow) {
        _uiState.update { state ->
            state.copy(
                details = state.details.toMutableList().also { list ->
                    if (index in list.indices) list[index] = row
                },
                fieldErrors = state.fieldErrors.toMutableMap().apply {
                    remove("detailInvoice")
                    remove("detailInvoice.$index.id_produk")
                    remove("detailInvoice.$index.id_batch")
                    remove("detailInvoice.$index.qty")
                    remove("detailInvoice.$index.harga")
                },
            )
        }
    }

    fun submit() {
        val state = _uiState.value
        if (state.isSaving) return
        val (invoice, errors) = state.toNewInvoiceOutlet()
        if (invoice == null) {
            _uiState.update { it.copy(fieldErrors = errors, errorMessage = "Lengkapi isian yang ditandai.") }
            return
        }
        _uiState.update { it.copy(isSaving = true, fieldErrors = emptyMap(), errorMessage = null) }
        viewModelScope.launch {
            when (val result = repository.createInvoice(invoice)) {
                is Result.Success -> {
                    _uiState.update {
                        when (val outcome = result.data) {
                            is CreateInvoiceOutletOutcome.Created -> it.copy(isSaving = false, createdInvoiceId = outcome.invoice.id)
                            CreateInvoiceOutletOutcome.Queued -> it.copy(isSaving = false, queued = true)
                        }
                    }
                }
                is Result.Error -> {
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = result.message,
                            fieldErrors = result.fieldErrors.orEmpty(),
                        )
                    }
                }
                Result.Loading -> Unit
            }
        }
    }
}
