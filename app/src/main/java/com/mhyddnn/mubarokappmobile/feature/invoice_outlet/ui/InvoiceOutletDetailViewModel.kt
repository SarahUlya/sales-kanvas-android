package com.mhyddnn.mubarokappmobile.feature.invoice_outlet.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.mhyddnn.mubarokappmobile.core.common.Formatters
import com.mhyddnn.mubarokappmobile.core.common.Result
import com.mhyddnn.mubarokappmobile.feature.invoice_outlet.domain.CreatePembayaranInvoiceOutcome
import com.mhyddnn.mubarokappmobile.feature.invoice_outlet.domain.InvoiceOutletRepository
import com.mhyddnn.mubarokappmobile.feature.invoice_outlet.domain.NewPembayaranInvoice
import com.mhyddnn.mubarokappmobile.feature.salescanvas.SalesCanvasRoutes
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.time.LocalDate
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
        observePendingPayments()
    }

    private fun observePendingPayments() {
        viewModelScope.launch {
            repository.pendingPembayaran.collect { pending ->
                _uiState.update { it.copy(pendingPayments = pending) }
            }
        }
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

            // Load invoice details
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

            // Load payment history
            when (val payResult = repository.getPembayaranInvoices()) {
                is Result.Success -> {
                    val filteredPayments = payResult.data.filter { it.invoiceId == invoiceId }
                    _uiState.update { it.copy(payments = filteredPayments) }
                }
                is Result.Error -> {
                    // Ignore payment history fetch error or keep cached/empty
                }
                Result.Loading -> Unit
            }
        }
    }

    fun updateFormTanggal(tanggal: String) {
        _uiState.update { it.copy(formTanggal = tanggal, paymentError = null, paymentSuccessMessage = null) }
    }

    fun updateFormJumlah(jumlah: Long) {
        _uiState.update { it.copy(formJumlah = jumlah, paymentError = null, paymentSuccessMessage = null) }
    }

    fun updateFormMetode(metode: String) {
        _uiState.update { it.copy(formMetode = metode, paymentError = null, paymentSuccessMessage = null) }
    }

    private fun isValidIsoDate(date: String): Boolean {
        val regex = Regex("^\\d{4}-\\d{2}-\\d{2}$")
        if (!regex.matches(date)) return false
        return runCatching { LocalDate.parse(date); true }.getOrDefault(false)
    }

    fun submitPayment() {
        val state = _uiState.value
        val invoice = state.invoice ?: return

        if (!state.canPay) {
            _uiState.update { it.copy(paymentError = "Pembayaran hanya dapat dilakukan jika status invoice KREDIT") }
            return
        }
        if (state.formTanggal.isBlank() || !isValidIsoDate(state.formTanggal)) {
            _uiState.update { it.copy(paymentError = "Format tanggal pembayaran tidak valid (gunakan YYYY-MM-DD)") }
            return
        }
        if (state.formJumlah <= 0L) {
            _uiState.update { it.copy(paymentError = "Jumlah pembayaran harus lebih dari nol") }
            return
        }
        val jumlahDecimal = BigDecimal(state.formJumlah)
        if (jumlahDecimal > state.sisaTagihan) {
            _uiState.update { it.copy(paymentError = "Jumlah pembayaran tidak boleh melebihi sisa tagihan (${Formatters.rupiahDecimal(state.sisaTagihan.toPlainString())})") }
            return
        }
        if (state.formMetode.isBlank()) {
            _uiState.update { it.copy(paymentError = "Metode pembayaran wajib diisi") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingPayment = true, paymentError = null, paymentSuccessMessage = null) }
            val newPayment = NewPembayaranInvoice(
                invoiceId = invoiceId,
                tanggal = state.formTanggal,
                jumlah = jumlahDecimal,
                metode = state.formMetode,
            )
            when (val result = repository.createPembayaran(newPayment)) {
                is Result.Success -> {
                    when (result.data) {
                        is CreatePembayaranInvoiceOutcome.Created -> {
                            _uiState.update {
                                it.copy(
                                    isSubmittingPayment = false,
                                    paymentSuccessMessage = "Pembayaran berhasil disimpan",
                                    formJumlah = 0L,
                                    formTanggal = Formatters.toApiDate(LocalDate.now()),
                                )
                            }
                            load()
                        }
                        CreatePembayaranInvoiceOutcome.Queued -> {
                            _uiState.update {
                                it.copy(
                                    isSubmittingPayment = false,
                                    paymentSuccessMessage = "Pembayaran disimpan ke antrean offline (menunggu sinkronisasi)",
                                    formJumlah = 0L,
                                    formTanggal = Formatters.toApiDate(LocalDate.now()),
                                )
                            }
                            load()
                        }
                    }
                }
                is Result.Error -> {
                    _uiState.update { it.copy(isSubmittingPayment = false, paymentError = result.message) }
                }
                Result.Loading -> Unit
            }
        }
    }

    fun retryPayment(id: String) {
        viewModelScope.launch {
            repository.retryPembayaranPending(id)
            load()
        }
    }

    fun discardPayment(id: String) {
        viewModelScope.launch {
            repository.discardPembayaranPending(id)
            load()
        }
    }
}
