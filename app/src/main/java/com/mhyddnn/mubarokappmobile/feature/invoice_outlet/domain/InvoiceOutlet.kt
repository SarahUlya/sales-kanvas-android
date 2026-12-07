package com.mhyddnn.mubarokappmobile.feature.invoice_outlet.domain

data class InvoiceOutlet(
    val id: Int,
    val outletId: Int,
    val outletName: String,
    val rencanaId: Int,
    val tanggal: String,
    val total: String,
    val status: String,
    val jenisTransaksi: String?,
    val details: List<InvoiceOutletDetail>,
)

data class InvoiceOutletDetail(
    val id: Int,
    val produkId: Int,
    val produkName: String,
    val batchId: Int,
    val kodeBatch: String?,
    val expiredDate: String,
    val qty: Int,
    val harga: String,
    val subtotal: String,
)

data class NewInvoiceOutlet(
    val outletId: Int,
    val rencanaId: Int,
    val tanggal: String,
    val status: String,
    val jenisTransaksi: String,
    val details: List<NewInvoiceOutletDetail>,
)

data class NewInvoiceOutletDetail(
    val produkId: Int,
    val batchId: Int,
    val qty: Int,
    val harga: Double,
)

data class PendingInvoiceOutlet(
    val id: String,
    val outletName: String,
    val tanggal: String,
    val total: String?,
    val failedMessage: String?,
)

sealed interface CreateInvoiceOutletOutcome {
    data class Created(val invoice: InvoiceOutlet) : CreateInvoiceOutletOutcome
    data object Queued : CreateInvoiceOutletOutcome
}
