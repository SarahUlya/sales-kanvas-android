package com.mhyddnn.mubarokappmobile.feature.invoice_outlet.domain

import java.math.BigDecimal

data class InvoiceOutlet(
    val id: Int,
    val outletId: Int,
    val outletName: String,
    val outletAlamat: String? = null,
    val outletNoHp: String? = null,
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
    val satuan: String? = null,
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

// ==================== MASTER DATA ====================

data class InvoiceOutletOption(
    val id: Int,
    val name: String,
)

data class InvoicePlanOption(
    val id: Int,
    val label: String,
    val tanggal: String?,
    val outletIds: List<Int>,
)

data class InvoiceProductOption(
    val id: Int,
    val name: String,
    val unit: String?,
)

data class InvoiceBatchOption(
    val id: Int,
    val produkId: Int,
    val kodeBatch: String?,
    val expiredDate: String,
    val stok: Int,
) {
    val displayLabel: String get() {
        val code = kodeBatch ?: "Batch #$id"
        val exp = if (expiredDate.isNotBlank()) " · Exp: $expiredDate" else ""
        return "$code$exp (Stok: $stok)"
    }
}

data class InvoiceStokSales(
    val idRencana: Int,
    val idBatch: Int,
    val idProduk: Int,
    val namaProduk: String,
    val satuan: String?,
    val kodeBatch: String?,
    val expiredDate: String,
    val stok: Int,
    val kondisi: String,
) {
    val displayLabel: String get() {
        val code = kodeBatch ?: "Batch #$idBatch"
        val exp = if (expiredDate.isNotBlank()) " · Exp: $expiredDate" else ""
        return "$code$exp (Stok: $stok)"
    }
}

data class InvoiceOutletMasterData(
    val outlets: List<InvoiceOutletOption>,
    val plans: List<InvoicePlanOption>,
    val products: List<InvoiceProductOption>,
    val batches: List<InvoiceBatchOption>,
    val offlineMessage: String? = null,
)

// ==================== PEMBAYARAN INVOICE ====================

data class PembayaranInvoice(
    val id: Int,
    val invoiceId: Int,
    val tanggal: String,
    val jumlah: String,
    val metode: String,
    val invoiceTotal: String? = null,
    val invoiceStatus: String? = null,
)

data class NewPembayaranInvoice(
    val invoiceId: Int,
    val tanggal: String,
    val jumlah: BigDecimal,
    val metode: String,
)

data class PendingPembayaranInvoice(
    val id: String,
    val invoiceId: Int,
    val tanggal: String,
    val jumlah: String,
    val metode: String,
    val failedMessage: String?,
)

sealed interface CreatePembayaranInvoiceOutcome {
    data class Created(val pembayaran: PembayaranInvoice) : CreatePembayaranInvoiceOutcome
    data object Queued : CreatePembayaranInvoiceOutcome
}
