package com.mhyddnn.mubarokappmobile.feature.invoice_outlet.ui

import com.mhyddnn.mubarokappmobile.core.common.Formatters
import com.mhyddnn.mubarokappmobile.feature.invoice_outlet.domain.InvoiceOutletMasterData
import com.mhyddnn.mubarokappmobile.feature.invoice_outlet.domain.InvoiceStokSales
import com.mhyddnn.mubarokappmobile.feature.invoice_outlet.domain.NewInvoiceOutlet
import com.mhyddnn.mubarokappmobile.feature.invoice_outlet.domain.NewInvoiceOutletDetail
import java.time.LocalDate

data class InvoiceDetailRow(
    val produkId: Int? = null,
    val batchId: Int? = null,
    val qty: Int = 1,
    val harga: Double = 0.0,
) {
    val subtotal: Double get() = qty * harga
}

data class InvoiceOutletFormUiState(
    val isLoading: Boolean = true,
    val loadError: String? = null,
    val master: InvoiceOutletMasterData? = null,
    val rencanaId: Int? = null,
    val outletId: Int? = null,
    val tanggal: String = Formatters.toApiDate(LocalDate.now()),
    val status: String = "DRAFT",
    val jenisTransaksi: String = "TUNAI",
    val isLoadingStokSales: Boolean = false,
    val stokSalesList: List<InvoiceStokSales> = emptyList(),
    val stokSalesError: String? = null,
    val details: List<InvoiceDetailRow> = listOf(InvoiceDetailRow()),
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    /** Key = Backend Zod JSON path (`id_rencana`, `id_outlet`, `tanggal`, `status`, `jenis_transaksi`, `detailInvoice.0.id_produk`, dll.) */
    val fieldErrors: Map<String, String> = emptyMap(),
    val createdInvoiceId: Int? = null,
    val queued: Boolean = false,
) {
    val totalInvoice: Double get() = details.sumOf { it.subtotal }
}

private const val REQUIRED = "Wajib diisi"

/**
 * Memvalidasi [InvoiceOutletFormUiState] dan mengonversi ke [NewInvoiceOutlet].
 *
 * Mengembalikan [Pair] berisi:
 * - [NewInvoiceOutlet] jika validasi sukses (dan error map kosong).
 * - null dan map error jika ada field tidak valid, dengan key persis sesuai JSON path Zod Backend
 *   (`id_rencana`, `id_outlet`, `tanggal`, `status`, `jenis_transaksi`, `detailInvoice.0.id_produk`, dll.).
 */
fun InvoiceOutletFormUiState.toNewInvoiceOutlet(): Pair<NewInvoiceOutlet?, Map<String, String>> {
    val errors = buildMap {
        if (rencanaId == null) {
            put("id_rencana", REQUIRED)
        } else if (rencanaId <= 0) {
            put("id_rencana", "ID Rencana tidak valid")
        } else if (isLoadingStokSales) {
            put("id_rencana", "Stok sales sedang dimuat, harap tunggu")
        } else if (stokSalesError != null) {
            put("id_rencana", "Stok sales gagal dimuat: $stokSalesError")
        }

        if (outletId == null) {
            put("id_outlet", REQUIRED)
        } else if (outletId <= 0) {
            put("id_outlet", "ID Outlet tidak valid")
        }

        if (tanggal.isBlank()) {
            put("tanggal", REQUIRED)
        }

        if (status.isBlank()) {
            put("status", REQUIRED)
        }

        if (jenisTransaksi.isBlank()) {
            put("jenis_transaksi", REQUIRED)
        } else if (jenisTransaksi !in setOf("TUNAI", "KREDIT", "SAMPLE")) {
            put("jenis_transaksi", "Jenis transaksi tidak valid")
        }

        if (details.isEmpty()) {
            put("detailInvoice", "Minimal 1 item detail")
        } else {
            // Hitung akumulasi kuantitas seluruh baris per batchId
            val qtyTotalByBatch = details
                .filter { it.batchId != null && it.batchId > 0 && it.qty > 0 }
                .groupBy { it.batchId!! }
                .mapValues { (_, rows) -> rows.sumOf { it.qty } }

            details.forEachIndexed { i, row ->
                if (row.produkId == null) {
                    put("detailInvoice.$i.id_produk", REQUIRED)
                } else if (row.produkId <= 0) {
                    put("detailInvoice.$i.id_produk", "ID Produk tidak valid")
                } else if (!isLoadingStokSales && rencanaId != null && rencanaId > 0) {
                    val hasProductInStok = stokSalesList.any { it.idProduk == row.produkId && it.kondisi == "NORMAL" }
                    if (!hasProductInStok) {
                        put("detailInvoice.$i.id_produk", "Produk tidak tersedia dalam stok sales plan terpilih")
                    }
                }

                if (row.batchId == null) {
                    put("detailInvoice.$i.id_batch", REQUIRED)
                } else if (row.batchId <= 0) {
                    put("detailInvoice.$i.id_batch", "ID Batch tidak valid")
                }

                if (row.qty <= 0) {
                    put("detailInvoice.$i.qty", "Kuantitas harus > 0")
                }

                if (row.harga < 0.0) {
                    put("detailInvoice.$i.harga", "Harga tidak boleh negatif")
                }

                if (row.batchId != null && row.batchId > 0) {
                    val matchingStok = stokSalesList.firstOrNull { it.idBatch == row.batchId && it.kondisi == "NORMAL" }

                    // Jika stok sales tidak ditemukan untuk batch tersebut
                    if (matchingStok == null) {
                        put("detailInvoice.$i.id_batch", "Stok batch tidak ditemukan pada plan terpilih")
                    } else {
                        // Validasi kesesuaian produk dengan batch
                        if (row.produkId != null && row.produkId > 0 && matchingStok.idProduk > 0 && matchingStok.idProduk != row.produkId) {
                            put("detailInvoice.$i.id_batch", "Batch tidak sesuai dengan produk terpilih")
                        }

                        // Validasi batas akumulasi total stok sales NORMAL untuk batch tsb
                        if (row.qty > 0) {
                            val totalQty = qtyTotalByBatch[row.batchId] ?: row.qty
                            if (totalQty > matchingStok.stok) {
                                put("detailInvoice.$i.qty", "Stok tidak cukup (sisa ${matchingStok.stok})")
                            }
                        }
                    }
                }
            }
        }
    }

    if (errors.isNotEmpty()) {
        return null to errors
    }

    return NewInvoiceOutlet(
        outletId = outletId!!,
        rencanaId = rencanaId!!,
        tanggal = tanggal,
        status = status,
        jenisTransaksi = jenisTransaksi,
        details = details.map {
            NewInvoiceOutletDetail(
                produkId = it.produkId!!,
                batchId = it.batchId!!,
                qty = it.qty,
                harga = it.harga,
            )
        },
    ) to emptyMap()
}
