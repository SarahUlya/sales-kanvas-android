package com.mhyddnn.mubarokappmobile.feature.invoice_outlet.domain

import com.mhyddnn.mubarokappmobile.core.common.Page
import com.mhyddnn.mubarokappmobile.core.common.Result
import kotlinx.coroutines.flow.Flow

interface InvoiceOutletRepository {

    /** Mengambil satu halaman daftar invoice dari server. Sukses → cache lokal ikut diperbarui. */
    suspend fun getInvoices(
        page: Int = 1,
        limit: Int = 10,
    ): Result<Page<InvoiceOutlet>>

    /** Mengambil daftar invoice dari cache lokal. */
    suspend fun cachedInvoices(): List<InvoiceOutlet>

    /** Mengambil satu invoice dari cache lokal berdasarkan ID. */
    suspend fun cachedInvoice(id: Int): InvoiceOutlet?

    /** Mengambil detail invoice dari server. */
    suspend fun getInvoice(id: Int): Result<InvoiceOutlet>

    /**
     * Membuat invoice melalui server.
     * Online dulu (Error = ditolak server); gagal sementara / offline → [CreateInvoiceOutletOutcome.Queued].
     */
    suspend fun createInvoice(
        invoice: NewInvoiceOutlet,
    ): Result<CreateInvoiceOutletOutcome>

    /** Invoice baru yang belum diterima server (dalam antrean sinkron), terbaru dulu. */
    val pendingInvoices: Flow<List<PendingInvoiceOutlet>>

    /** Coba kirim ulang item antrean pending berdasarkan ID. */
    suspend fun retryPending(id: String)

    /** Hapus item antrean pending dari antrean lokal berdasarkan ID. */
    suspend fun discardPending(id: String)

    /** Data master untuk form Invoice Outlet. Offline -> salinan terakhir di HP ([InvoiceOutletMasterData.offlineMessage]). */
    suspend fun getMasterData(): Result<InvoiceOutletMasterData>

    /** Salinan master terakhir di HP tanpa ke server; null = belum pernah dimuat online. */
    suspend fun cachedMasterData(): InvoiceOutletMasterData?

    /** Mengambil saldo Stok Sales untuk plan tertentu (kondisi NORMAL). */
    suspend fun getStokSales(idRencana: Int): Result<List<InvoiceStokSales>>

    /** Mengambil daftar pembayaran invoice. */
    suspend fun getPembayaranInvoices(): Result<List<PembayaranInvoice>>

    /**
     * Membuat pembayaran invoice melalui server.
     * Online dulu; gagal sementara / offline → [CreatePembayaranInvoiceOutcome.Queued].
     */
    suspend fun createPembayaran(
        pembayaran: NewPembayaranInvoice,
    ): Result<CreatePembayaranInvoiceOutcome>

    /** Pembayaran invoice yang belum diterima server (dalam antrean sinkron), terbaru dulu. */
    val pendingPembayaran: Flow<List<PendingPembayaranInvoice>>

    /** Coba kirim ulang item antrean pending pembayaran berdasarkan ID. */
    suspend fun retryPembayaranPending(id: String)

    /** Hapus item antrean pending pembayaran dari antrean lokal berdasarkan ID. */
    suspend fun discardPembayaranPending(id: String)
}
