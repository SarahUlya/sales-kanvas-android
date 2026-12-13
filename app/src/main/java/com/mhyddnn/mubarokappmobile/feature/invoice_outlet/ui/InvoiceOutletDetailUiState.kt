package com.mhyddnn.mubarokappmobile.feature.invoice_outlet.ui

import com.mhyddnn.mubarokappmobile.core.common.Formatters
import com.mhyddnn.mubarokappmobile.feature.invoice_outlet.domain.InvoiceOutlet
import com.mhyddnn.mubarokappmobile.feature.invoice_outlet.domain.PembayaranInvoice
import com.mhyddnn.mubarokappmobile.feature.invoice_outlet.domain.PendingPembayaranInvoice
import java.math.BigDecimal
import java.time.LocalDate

data class InvoiceOutletDetailUiState(
    val isLoading: Boolean = true,
    val invoice: InvoiceOutlet? = null,
    val payments: List<PembayaranInvoice> = emptyList(),
    val pendingPayments: List<PendingPembayaranInvoice> = emptyList(),
    val errorMessage: String? = null,
    val offlineMessage: String? = null,
    // Payment form state
    val formTanggal: String = Formatters.toApiDate(LocalDate.now()),
    val formJumlah: Long = 0L,
    val formMetode: String = "TUNAI",
    val isSubmittingPayment: Boolean = false,
    val paymentError: String? = null,
    val paymentSuccessMessage: String? = null,
) {
    val totalInvoice: BigDecimal
        get() = runCatching { BigDecimal(invoice?.total ?: "0") }.getOrDefault(BigDecimal.ZERO)

    val totalDibayar: BigDecimal
        get() {
            val invoiceId = invoice?.id ?: 0
            return payments
                .filter { it.invoiceId == invoiceId }
                .fold(BigDecimal.ZERO) { acc, p -> acc.add(runCatching { BigDecimal(p.jumlah) }.getOrDefault(BigDecimal.ZERO)) }
        }

    val sisaTagihan: BigDecimal
        get() = totalInvoice.subtract(totalDibayar).max(BigDecimal.ZERO)

    val canPay: Boolean
        get() = invoice?.status?.uppercase() == "KREDIT"
}
