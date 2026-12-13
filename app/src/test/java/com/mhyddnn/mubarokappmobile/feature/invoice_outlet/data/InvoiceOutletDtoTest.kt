package com.mhyddnn.mubarokappmobile.feature.invoice_outlet.data

import com.google.gson.Gson
import com.mhyddnn.mubarokappmobile.core.network.Meta
import com.mhyddnn.mubarokappmobile.core.sync.SyncQueueEntity
import com.mhyddnn.mubarokappmobile.feature.invoice_outlet.domain.NewInvoiceOutlet
import com.mhyddnn.mubarokappmobile.feature.invoice_outlet.domain.NewInvoiceOutletDetail
import com.mhyddnn.mubarokappmobile.feature.invoice_outlet.domain.NewPembayaranInvoice
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InvoiceOutletDtoTest {

    @Test
    fun toPage_withFilledMeta_mapsCorrectly() {
        val pageDto = InvoiceOutletPageDto(
            items = listOf(sampleInvoiceDto(1)),
            meta = Meta(page = 2, limit = 15, total = 45, totalPages = 3),
        )

        val page = pageDto.toPage()

        assertEquals(1, page.items.size)
        assertEquals(2, page.page)
        assertEquals(15, page.limit)
        assertEquals(45, page.total)
        assertEquals(3, page.totalPages)
    }

    @Test
    fun toPage_withNullMetaAndEmptyItems_usesFallbackLimit10() {
        val pageDto = InvoiceOutletPageDto(
            items = emptyList(),
            meta = null,
        )

        val page = pageDto.toPage()

        assertTrue(page.items.isEmpty())
        assertEquals(1, page.page)
        assertEquals(10, page.limit)
        assertEquals(0, page.total)
        assertEquals(1, page.totalPages)
    }

    @Test
    fun toPage_withNullMetaAndNonEmptyItems_usesFallbackLimit10() {
        val pageDto = InvoiceOutletPageDto(
            items = listOf(sampleInvoiceDto(1), sampleInvoiceDto(2)),
            meta = null,
        )

        val page = pageDto.toPage()

        assertEquals(2, page.items.size)
        assertEquals(1, page.page)
        assertEquals(10, page.limit)
        assertEquals(2, page.total)
        assertEquals(1, page.totalPages)
    }

    @Test
    fun toDomain_mapsInvoiceAndDetailWithRelationsCorrectly() {
        val dto = sampleInvoiceDto(id = 100)

        val domain = dto.toDomain()

        assertEquals(100, domain.id)
        assertEquals(8, domain.outletId)
        assertEquals("Toko Mubarok", domain.outletName)
        assertEquals("Jl. Raya No. 1", domain.outletAlamat)
        assertEquals("08123456789", domain.outletNoHp)
        assertEquals(12, domain.rencanaId)
        assertEquals("2026-11-09", domain.tanggal)
        assertEquals("100000.00", domain.total)
        assertEquals("DRAFT", domain.status)
        assertEquals("TUNAI", domain.jenisTransaksi)

        assertEquals(1, domain.details.size)
        val detail = domain.details.single()
        assertEquals(501, detail.id)
        assertEquals(3, detail.produkId)
        assertEquals("Kue Jenang", detail.produkName)
        assertEquals("Pcs", detail.satuan)
        assertEquals(31, detail.batchId)
        assertEquals("BATCH-001", detail.kodeBatch)
        assertEquals("2027-12-31", detail.expiredDate)
        assertEquals(2, detail.qty)
        assertEquals("50000.00", detail.harga)
        assertEquals("100000.00", detail.subtotal)
    }

    @Test
    fun toDomain_nullOrEmptyDatesAndStrings_handlesSafelyWithoutCrash() {
        val dto = sampleInvoiceDto(id = 200).copy(
            tanggal = "",
            total = "",
            status = "",
            detailInvoice = listOf(
                InvoiceDetailDto(
                    idDetailInvoice = 601,
                    idInvoice = 200,
                    idProduk = 4,
                    idBatch = 32,
                    qty = 1,
                    harga = "",
                    subtotal = "",
                    produk = InvoiceProdukDto(4, "Nastar", null, null, null),
                    batch = InvoiceBatchDto(32, 4, null, null, 0),
                ),
            ),
        )

        val domain = dto.toDomain()

        assertEquals("", domain.tanggal)
        assertEquals("", domain.total)
        assertEquals("", domain.status)
        val detail = domain.details.single()
        assertNull(detail.satuan)
        assertNull(detail.kodeBatch)
        assertEquals("", detail.expiredDate)
        assertEquals("", detail.harga)
        assertEquals("", detail.subtotal)
    }

    @Test
    fun toRequest_mapsDomainNewInvoiceToRequestDtoCorrectly() {
        val newInvoice = NewInvoiceOutlet(
            outletId = 8,
            rencanaId = 12,
            tanggal = "2026-11-09",
            status = "DRAFT",
            jenisTransaksi = "TUNAI",
            details = listOf(
                NewInvoiceOutletDetail(
                    produkId = 3,
                    batchId = 31,
                    qty = 2,
                    harga = 50000.0,
                ),
            ),
        )

        val request = newInvoice.toRequest()

        assertEquals(8, request.idOutlet)
        assertEquals(12, request.idRencana)
        assertEquals("2026-11-09", request.tanggal)
        assertEquals("DRAFT", request.status)
        assertEquals("TUNAI", request.jenisTransaksi)
        assertEquals(1, request.detailInvoice.size)

        val reqDetail = request.detailInvoice.single()
        assertEquals(3, reqDetail.idProduk)
        assertEquals(31, reqDetail.idBatch)
        assertEquals(2, reqDetail.qty)
        assertEquals(50000.0, reqDetail.harga, 0.001)
    }

    @Test
    fun toPendingInvoiceOutlet_validJson_calculatesTotalWithBigDecimalPrecision() {
        val request = CreateInvoiceOutletRequest(
            idOutlet = 8,
            idRencana = 12,
            tanggal = "2026-11-09",
            status = "DRAFT",
            jenisTransaksi = "TUNAI",
            detailInvoice = listOf(
                CreateInvoiceDetailRequest(idProduk = 3, idBatch = 31, qty = 2, harga = 50000.0),
                CreateInvoiceDetailRequest(idProduk = 4, idBatch = 32, qty = 3, harga = 12500.50),
            ),
        )

        val entity = SyncQueueEntity(
            id = "uuid-invoice-1",
            owner = "tester",
            kind = "invoice-outlet-create",
            path = "invoice",
            body = Gson().toJson(request),
            status = SyncQueueEntity.STATUS_PENDING,
            error = null,
        )

        val pending = entity.toPendingInvoiceOutlet()

        assertEquals("uuid-invoice-1", pending.id)
        assertEquals("Outlet #8", pending.outletName)
        assertEquals("2026-11-09", pending.tanggal)
        // 2 * 50000 = 100000, 3 * 12500.50 = 37501.5 => 137501.5
        assertEquals("137501.5", pending.total)
        assertNull(pending.failedMessage)
    }

    @Test
    fun toPendingInvoiceOutlet_corruptJson_doesNotCrashAndReturnsFallback() {
        val entity = SyncQueueEntity(
            id = "uuid-corrupt",
            owner = "tester",
            kind = "invoice-outlet-create",
            path = "invoice",
            body = "{ invalid json payload }",
            status = SyncQueueEntity.STATUS_FAILED,
            error = "Server error 500",
        )

        val pending = entity.toPendingInvoiceOutlet()

        assertEquals("uuid-corrupt", pending.id)
        assertEquals("Outlet", pending.outletName)
        assertEquals("", pending.tanggal)
        assertNull(pending.total)
        assertEquals("Server error 500", pending.failedMessage)
    }

    @Test
    fun toPendingInvoiceOutlet_emptyDetails_returnsNullTotal() {
        val request = CreateInvoiceOutletRequest(
            idOutlet = 15,
            idRencana = 20,
            tanggal = "2026-11-10",
            status = "DRAFT",
            jenisTransaksi = "KREDIT",
            detailInvoice = emptyList(),
        )

        val entity = SyncQueueEntity(
            id = "uuid-empty-details",
            owner = "tester",
            kind = "invoice-outlet-create",
            path = "invoice",
            body = Gson().toJson(request),
            status = SyncQueueEntity.STATUS_PENDING,
            error = null,
        )

        val pending = entity.toPendingInvoiceOutlet()

        assertEquals("uuid-empty-details", pending.id)
        assertEquals("Outlet #15", pending.outletName)
        assertEquals("2026-11-10", pending.tanggal)
        assertNull(pending.total)
        assertNull(pending.failedMessage)
    }

    @Test
    fun stokSalesPageDto_toPage_mapsCorrectly() {
        val pageDto = StokSalesPageDto(
            items = listOf(
                StokSalesDto(
                    idStokSales = 1,
                    idRencana = 12,
                    idBatch = 31,
                    kondisi = "NORMAL",
                    stok = 50,
                ),
            ),
            meta = Meta(page = 1, limit = 100, total = 1, totalPages = 1),
        )

        val page = pageDto.toPage()

        assertEquals(1, page.items.size)
        assertEquals(1, page.page)
        assertEquals(100, page.limit)
        assertEquals(1, page.total)
        assertEquals(1, page.totalPages)
    }

    @Test
    fun stokSalesDto_toDomain_fullData_mapsAllFieldsCorrectly() {
        val dto = StokSalesDto(
            idStokSales = 15,
            idRencana = 12,
            idBatch = 31,
            kondisi = "NORMAL",
            stok = 50,
            batch = StokSalesBatchDto(
                idBatch = 31,
                kodeBatch = "B1",
                expiredDate = "2027-12-31T00:00:00.000Z",
                produk = InvoiceProdukDto(
                    idProduk = 3,
                    namaProduk = "Jenang Kudus",
                    barcode = "899123456",
                    satuan = "Pcs",
                    status = "AKTIF",
                ),
            ),
        )

        val domain = dto.toDomain()

        assertEquals(12, domain.idRencana)
        assertEquals(31, domain.idBatch)
        assertEquals(3, domain.idProduk)
        assertEquals("Jenang Kudus", domain.namaProduk)
        assertEquals("Pcs", domain.satuan)
        assertEquals("B1", domain.kodeBatch)
        assertEquals("2027-12-31", domain.expiredDate)
        assertEquals(50, domain.stok)
        assertEquals("NORMAL", domain.kondisi)
        assertEquals("B1 · Exp: 2027-12-31 (Stok: 50)", domain.displayLabel)
    }

    @Test
    fun stokSalesDto_toDomain_nullBatchOrProduk_handlesNullsSafely() {
        val dtoWithNullBatch = StokSalesDto(
            idStokSales = 16,
            idRencana = 12,
            idBatch = 32,
            kondisi = "NORMAL",
            stok = 10,
            batch = null,
        )

        val domain1 = dtoWithNullBatch.toDomain()

        assertEquals(12, domain1.idRencana)
        assertEquals(32, domain1.idBatch)
        assertEquals(0, domain1.idProduk)
        assertEquals("Produk", domain1.namaProduk)
        assertNull(domain1.satuan)
        assertNull(domain1.kodeBatch)
        assertEquals("", domain1.expiredDate)
        assertEquals(10, domain1.stok)
        assertEquals("NORMAL", domain1.kondisi)
        assertEquals("Batch #32 (Stok: 10)", domain1.displayLabel)

        val dtoWithNullProduk = StokSalesDto(
            idStokSales = 17,
            idRencana = 12,
            idBatch = 33,
            kondisi = "RETUR",
            stok = 5,
            batch = StokSalesBatchDto(
                idBatch = 33,
                kodeBatch = "B33",
                expiredDate = "2028-06-15",
                produk = null,
            ),
        )

        val domain2 = dtoWithNullProduk.toDomain()

        assertEquals(33, domain2.idBatch)
        assertEquals(0, domain2.idProduk)
        assertEquals("Produk", domain2.namaProduk)
        assertEquals("B33", domain2.kodeBatch)
        assertEquals("2028-06-15", domain2.expiredDate)
        assertEquals(5, domain2.stok)
        assertEquals("RETUR", domain2.kondisi)
    }

    private fun sampleInvoiceDto(id: Int): InvoiceOutletDto = InvoiceOutletDto(
        idInvoice = id,
        idOutlet = 8,
        idRencana = 12,
        tanggal = "2026-11-09T00:00:00.000Z",
        total = "100000.00",
        status = "DRAFT",
        jenisTransaksi = "TUNAI",
        outlet = InvoiceOutletRelationDto(
            idOutlet = 8,
            idWilayah = 1,
            namaOutlet = "Toko Mubarok",
            alamat = "Jl. Raya No. 1",
            noHp = "08123456789",
        ),
        rencanaKanvas = InvoiceRencanaDto(
            idRencana = 12,
            idKaryawan = 3,
            idKendaraan = 5,
            idWilayah = 1,
            tanggal = "2026-11-09",
            status = "DISETUJUI",
        ),
        detailInvoice = listOf(
            InvoiceDetailDto(
                idDetailInvoice = 501,
                idInvoice = id,
                idProduk = 3,
                idBatch = 31,
                qty = 2,
                harga = "50000.00",
                subtotal = "100000.00",
                produk = InvoiceProdukDto(
                    idProduk = 3,
                    namaProduk = "Kue Jenang",
                    barcode = "899123456",
                    satuan = "Pcs",
                    status = "AKTIF",
                ),
                batch = InvoiceBatchDto(
                    idBatch = 31,
                    idProduk = 3,
                    kodeBatch = "BATCH-001",
                    expiredDate = "2027-12-31",
                    stok = 100,
                ),
            ),
        ),
    )

    @Test
    fun pembayaranInvoiceDto_toDomain_mapsCorrectly() {
        val dto = PembayaranInvoiceDto(
            idPembayaran = 10,
            idInvoice = 101,
            tanggal = "2026-11-09T00:00:00.000Z",
            jumlah = "250000.00",
            metode = "TUNAI",
            invoice = PembayaranInvoiceRelationDto(
                idInvoice = 101,
                total = "1000000.00",
                status = "KREDIT",
            ),
        )

        val domain = dto.toDomain()

        assertEquals(10, domain.id)
        assertEquals(101, domain.invoiceId)
        assertEquals("2026-11-09", domain.tanggal)
        assertEquals("250000.00", domain.jumlah)
        assertEquals("TUNAI", domain.metode)
        assertEquals("1000000.00", domain.invoiceTotal)
        assertEquals("KREDIT", domain.invoiceStatus)
    }

    @Test
    fun newPembayaranInvoice_toRequest_mapsCorrectly() {
        val newPembayaran = NewPembayaranInvoice(
            invoiceId = 101,
            tanggal = "2026-11-09",
            jumlah = BigDecimal("250000.0"),
            metode = "TRANSFER",
        )

        val request = newPembayaran.toRequest()

        assertEquals(101, request.idInvoice)
        assertEquals("2026-11-09", request.tanggal)
        assertEquals(0, BigDecimal("250000.0").compareTo(request.jumlah))
        assertEquals("TRANSFER", request.metode)
    }
}
