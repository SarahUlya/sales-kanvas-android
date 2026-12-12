package com.mhyddnn.mubarokappmobile.feature.invoice_outlet.ui

import com.google.gson.Gson
import com.mhyddnn.mubarokappmobile.feature.invoice_outlet.data.toRequest
import com.mhyddnn.mubarokappmobile.feature.invoice_outlet.domain.InvoiceStokSales
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InvoiceOutletFormTest {

    @Test
    fun toNewInvoiceOutlet_missingRequiredFields_returnsBackendPathErrorKeys() {
        val state = InvoiceOutletFormUiState(
            rencanaId = null,
            outletId = null,
            tanggal = "",
            status = "",
            jenisTransaksi = "",
            stokSalesList = listOf(
                sampleStokSales(idBatch = 31, idProduk = 3, stok = 50),
            ),
            details = listOf(InvoiceDetailRow(produkId = null, batchId = null, qty = 1, harga = 0.0)),
        )

        val (invoice, errors) = state.toNewInvoiceOutlet()

        assertNull(invoice)
        assertEquals(
            setOf(
                "id_rencana",
                "id_outlet",
                "tanggal",
                "status",
                "jenis_transaksi",
                "detailInvoice.0.id_produk",
                "detailInvoice.0.id_batch",
            ),
            errors.keys,
        )
    }

    @Test
    fun toNewInvoiceOutlet_invalidQuantitiesAndPrices_returnsValidationErrors() {
        val state = InvoiceOutletFormUiState(
            rencanaId = 12,
            outletId = 8,
            tanggal = "2026-11-09",
            status = "DRAFT",
            jenisTransaksi = "TUNAI",
            stokSalesList = listOf(
                sampleStokSales(idBatch = 31, idProduk = 3, stok = 50),
            ),
            details = listOf(
                InvoiceDetailRow(produkId = 3, batchId = 31, qty = 0, harga = -1000.0),
            ),
        )

        val (invoice, errors) = state.toNewInvoiceOutlet()

        assertNull(invoice)
        assertTrue("Error qty harus ada", errors.containsKey("detailInvoice.0.qty"))
        assertTrue("Error harga harus ada", errors.containsKey("detailInvoice.0.harga"))
        assertEquals("Kuantitas harus > 0", errors["detailInvoice.0.qty"])
        assertEquals("Harga tidak boleh negatif", errors["detailInvoice.0.harga"])
    }

    @Test
    fun toNewInvoiceOutlet_invalidJenisTransaksi_returnsError() {
        val state = InvoiceOutletFormUiState(
            rencanaId = 12,
            outletId = 8,
            tanggal = "2026-11-09",
            status = "DRAFT",
            jenisTransaksi = "CREDIT_CARD",
            details = listOf(InvoiceDetailRow(produkId = 3, batchId = 31, qty = 1, harga = 50000.0)),
        )

        val (invoice, errors) = state.toNewInvoiceOutlet()

        assertNull(invoice)
        assertEquals("Jenis transaksi tidak valid", errors["jenis_transaksi"])
    }

    @Test
    fun toNewInvoiceOutlet_exceedsStokSales_returnsStockError() {
        val stokSalesList = listOf(
            sampleStokSales(idBatch = 31, idProduk = 3, stok = 10),
        )

        val state = InvoiceOutletFormUiState(
            rencanaId = 12,
            outletId = 8,
            tanggal = "2026-11-09",
            status = "DRAFT",
            jenisTransaksi = "TUNAI",
            stokSalesList = stokSalesList,
            details = listOf(
                InvoiceDetailRow(produkId = 3, batchId = 31, qty = 15, harga = 50000.0),
            ),
        )

        val (invoice, errors) = state.toNewInvoiceOutlet()

        assertNull(invoice)
        assertEquals("Stok tidak cukup (sisa 10)", errors["detailInvoice.0.qty"])
    }

    @Test
    fun toNewInvoiceOutlet_duplicateBatchRowsWithinStock_valid() {
        val stokSalesList = listOf(
            sampleStokSales(idBatch = 31, idProduk = 3, stok = 10),
        )

        val state = InvoiceOutletFormUiState(
            rencanaId = 12,
            outletId = 8,
            tanggal = "2026-11-09",
            status = "DRAFT",
            jenisTransaksi = "TUNAI",
            stokSalesList = stokSalesList,
            details = listOf(
                InvoiceDetailRow(produkId = 3, batchId = 31, qty = 4, harga = 50000.0),
                InvoiceDetailRow(produkId = 3, batchId = 31, qty = 4, harga = 50000.0),
            ),
        )

        val (invoice, errors) = state.toNewInvoiceOutlet()

        assertNotNull(invoice)
        assertTrue("Sisa stok 10 mencukupi total 8", errors.isEmpty())
        assertEquals(2, invoice!!.details.size)
    }

    @Test
    fun toNewInvoiceOutlet_duplicateBatchRowsExceedingStock_returnsErrorOnBothRows() {
        val stokSalesList = listOf(
            sampleStokSales(idBatch = 31, idProduk = 3, stok = 10),
        )

        val state = InvoiceOutletFormUiState(
            rencanaId = 12,
            outletId = 8,
            tanggal = "2026-11-09",
            status = "DRAFT",
            jenisTransaksi = "TUNAI",
            stokSalesList = stokSalesList,
            details = listOf(
                InvoiceDetailRow(produkId = 3, batchId = 31, qty = 6, harga = 50000.0),
                InvoiceDetailRow(produkId = 3, batchId = 31, qty = 6, harga = 50000.0),
            ),
        )

        val (invoice, errors) = state.toNewInvoiceOutlet()

        assertNull(invoice)
        assertEquals("Stok tidak cukup (sisa 10)", errors["detailInvoice.0.qty"])
        assertEquals("Stok tidak cukup (sisa 10)", errors["detailInvoice.1.qty"])
    }

    @Test
    fun toNewInvoiceOutlet_differentBatchesValidatedIndependently() {
        val stokSalesList = listOf(
            sampleStokSales(idBatch = 31, idProduk = 3, stok = 10),
            sampleStokSales(idBatch = 32, idProduk = 4, stok = 5),
        )

        val state = InvoiceOutletFormUiState(
            rencanaId = 12,
            outletId = 8,
            tanggal = "2026-11-09",
            status = "DRAFT",
            jenisTransaksi = "TUNAI",
            stokSalesList = stokSalesList,
            details = listOf(
                InvoiceDetailRow(produkId = 3, batchId = 31, qty = 6, harga = 50000.0),
                InvoiceDetailRow(produkId = 4, batchId = 32, qty = 4, harga = 25000.0),
            ),
        )

        val (invoice, errors) = state.toNewInvoiceOutlet()

        assertNotNull(invoice)
        assertTrue("Batch 31 (6/10) & Batch 32 (4/5) keduanya valid", errors.isEmpty())
    }

    @Test
    fun toNewInvoiceOutlet_batchNotFoundInStokSales_failsValidation() {
        val stokSalesList = listOf(
            sampleStokSales(idBatch = 31, idProduk = 3, stok = 10),
        )

        val state = InvoiceOutletFormUiState(
            rencanaId = 12,
            outletId = 8,
            tanggal = "2026-11-09",
            status = "DRAFT",
            jenisTransaksi = "TUNAI",
            stokSalesList = stokSalesList,
            details = listOf(
                InvoiceDetailRow(produkId = 3, batchId = 99, qty = 2, harga = 50000.0),
            ),
        )

        val (invoice, errors) = state.toNewInvoiceOutlet()

        assertNull(invoice)
        assertEquals("Stok batch tidak ditemukan pada plan terpilih", errors["detailInvoice.0.id_batch"])
    }

    @Test
    fun toNewInvoiceOutlet_batchMismatchesProduct_failsValidation() {
        val stokSalesList = listOf(
            sampleStokSales(idBatch = 31, idProduk = 3, stok = 10),
        )

        val state = InvoiceOutletFormUiState(
            rencanaId = 12,
            outletId = 8,
            tanggal = "2026-11-09",
            status = "DRAFT",
            jenisTransaksi = "TUNAI",
            stokSalesList = stokSalesList,
            details = listOf(
                InvoiceDetailRow(produkId = 4, batchId = 31, qty = 2, harga = 50000.0),
            ),
        )

        val (invoice, errors) = state.toNewInvoiceOutlet()

        assertNull(invoice)
        assertEquals("Batch tidak sesuai dengan produk terpilih", errors["detailInvoice.0.id_batch"])
    }

    @Test
    fun toNewInvoiceOutlet_validComplete_returnsNewInvoiceOutletAndEmptyErrors() {
        val stokSalesList = listOf(
            sampleStokSales(idBatch = 31, idProduk = 3, stok = 50),
        )

        val state = InvoiceOutletFormUiState(
            rencanaId = 12,
            outletId = 8,
            tanggal = "2026-11-09",
            status = "DRAFT",
            jenisTransaksi = "TUNAI",
            stokSalesList = stokSalesList,
            details = listOf(
                InvoiceDetailRow(produkId = 3, batchId = 31, qty = 2, harga = 50000.0),
            ),
        )

        val (invoice, errors) = state.toNewInvoiceOutlet()

        assertNotNull(invoice)
        assertTrue(errors.isEmpty())
        assertEquals(8, invoice!!.outletId)
        assertEquals(12, invoice.rencanaId)
        assertEquals("2026-11-09", invoice.tanggal)
        assertEquals("DRAFT", invoice.status)
        assertEquals("TUNAI", invoice.jenisTransaksi)
        assertEquals(1, invoice.details.size)

        val detail = invoice.details.single()
        assertEquals(3, detail.produkId)
        assertEquals(31, detail.batchId)
        assertEquals(2, detail.qty)
        assertEquals(50000.0, detail.harga, 0.001)
    }

    @Test
    fun toNewInvoiceOutlet_productNotAvailableInStokSales_failsValidation() {
        val stokSalesList = listOf(
            sampleStokSales(idBatch = 31, idProduk = 3, stok = 10),
        )

        val state = InvoiceOutletFormUiState(
            rencanaId = 12,
            outletId = 8,
            tanggal = "2026-11-09",
            status = "DRAFT",
            jenisTransaksi = "TUNAI",
            stokSalesList = stokSalesList,
            details = listOf(
                InvoiceDetailRow(produkId = 999, batchId = 31, qty = 2, harga = 50000.0),
            ),
        )

        val (invoice, errors) = state.toNewInvoiceOutlet()

        assertNull(invoice)
        assertEquals("Produk tidak tersedia dalam stok sales plan terpilih", errors["detailInvoice.0.id_produk"])
    }

    @Test
    fun toNewInvoiceOutlet_stokSalesLoading_failsValidation() {
        val state = InvoiceOutletFormUiState(
            rencanaId = 12,
            outletId = 8,
            tanggal = "2026-11-09",
            status = "DRAFT",
            jenisTransaksi = "TUNAI",
            isLoadingStokSales = true,
            stokSalesList = emptyList(),
            details = listOf(
                InvoiceDetailRow(produkId = 3, batchId = 31, qty = 2, harga = 50000.0),
            ),
        )

        val (invoice, errors) = state.toNewInvoiceOutlet()

        assertNull(invoice)
        assertEquals("Stok sales sedang dimuat, harap tunggu", errors["id_rencana"])
    }

    @Test
    fun toNewInvoiceOutlet_stokSalesEmpty_failsValidation() {
        val state = InvoiceOutletFormUiState(
            rencanaId = 12,
            outletId = 8,
            tanggal = "2026-11-09",
            status = "DRAFT",
            jenisTransaksi = "TUNAI",
            isLoadingStokSales = false,
            stokSalesList = emptyList(),
            details = listOf(
                InvoiceDetailRow(produkId = 3, batchId = 31, qty = 2, harga = 50000.0),
            ),
        )

        val (invoice, errors) = state.toNewInvoiceOutlet()

        assertNull(invoice)
        assertEquals("Produk tidak tersedia dalam stok sales plan terpilih", errors["detailInvoice.0.id_produk"])
        assertEquals("Stok batch tidak ditemukan pada plan terpilih", errors["detailInvoice.0.id_batch"])
    }

    @Test
    fun toNewInvoiceOutlet_validComplete_serializesToBackendRequestJson() {
        val state = InvoiceOutletFormUiState(
            rencanaId = 12,
            outletId = 8,
            tanggal = "2026-11-09",
            status = "DRAFT",
            jenisTransaksi = "TUNAI",
            stokSalesList = listOf(
                sampleStokSales(idBatch = 31, idProduk = 3, stok = 50),
            ),
            details = listOf(
                InvoiceDetailRow(produkId = 3, batchId = 31, qty = 2, harga = 50000.0),
            ),
        )

        val (invoice, errors) = state.toNewInvoiceOutlet()

        assertTrue(errors.isEmpty())
        val requestBodyJson = Gson().toJson(invoice!!.toRequest())

        assertEquals(
            """{"id_outlet":8,"id_rencana":12,"tanggal":"2026-11-09","status":"DRAFT","jenis_transaksi":"TUNAI","detailInvoice":[{"id_produk":3,"id_batch":31,"qty":2,"harga":50000.0}]}""",
            requestBodyJson,
        )
    }

    private companion object {
        fun sampleStokSales(idBatch: Int, idProduk: Int, stok: Int) = InvoiceStokSales(
            idRencana = 12,
            idBatch = idBatch,
            idProduk = idProduk,
            namaProduk = "Produk #$idProduk",
            satuan = "Pcs",
            kodeBatch = "B$idBatch",
            expiredDate = "2027-12-31",
            stok = stok,
            kondisi = "NORMAL",
        )
    }
}
