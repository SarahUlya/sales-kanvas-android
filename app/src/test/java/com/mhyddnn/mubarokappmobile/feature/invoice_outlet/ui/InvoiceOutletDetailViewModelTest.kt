package com.mhyddnn.mubarokappmobile.feature.invoice_outlet.ui

import androidx.lifecycle.SavedStateHandle
import com.mhyddnn.mubarokappmobile.core.common.Page
import com.mhyddnn.mubarokappmobile.core.common.Result
import com.mhyddnn.mubarokappmobile.feature.invoice_outlet.domain.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.math.BigDecimal

@OptIn(ExperimentalCoroutinesApi::class)
class InvoiceOutletDetailViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class FakeRepository(
        var getInvoiceResult: Result<InvoiceOutlet> = Result.Success(
            InvoiceOutlet(
                id = 101,
                outletId = 8,
                outletName = "Toko Mubarok",
                rencanaId = 12,
                tanggal = "2026-11-09",
                total = "1000000.00",
                status = "KREDIT",
                jenisTransaksi = "KREDIT",
                details = emptyList(),
            ),
        ),
        var cachedInvoiceResult: InvoiceOutlet? = null,
        var paymentsResult: List<PembayaranInvoice> = emptyList(),
        var pendingFlow: Flow<List<PendingPembayaranInvoice>> = flowOf(emptyList()),
    ) : InvoiceOutletRepository {
        var createdPayments = mutableListOf<NewPembayaranInvoice>()

        override suspend fun getInvoices(page: Int, limit: Int): Result<Page<InvoiceOutlet>> = Result.Success(Page(emptyList(), 1, 1, 0, 1))
        override suspend fun cachedInvoices(): List<InvoiceOutlet> = emptyList()
        override suspend fun cachedInvoice(id: Int): InvoiceOutlet? = cachedInvoiceResult
        override suspend fun getInvoice(id: Int): Result<InvoiceOutlet> = getInvoiceResult
        override suspend fun createInvoice(invoice: NewInvoiceOutlet): Result<CreateInvoiceOutletOutcome> = Result.Error("Not implemented")
        override val pendingInvoices: Flow<List<PendingInvoiceOutlet>> = flowOf(emptyList())
        override suspend fun retryPending(id: String) {}
        override suspend fun discardPending(id: String) {}
        override suspend fun getMasterData(): Result<InvoiceOutletMasterData> = Result.Error("Not implemented")
        override suspend fun cachedMasterData(): InvoiceOutletMasterData? = null
        override suspend fun getStokSales(idRencana: Int): Result<List<InvoiceStokSales>> = Result.Success(emptyList())

        override suspend fun getPembayaranInvoices(): Result<List<PembayaranInvoice>> = Result.Success(paymentsResult)

        override suspend fun createPembayaran(pembayaran: NewPembayaranInvoice): Result<CreatePembayaranInvoiceOutcome> {
            createdPayments.add(pembayaran)
            return Result.Success(
                CreatePembayaranInvoiceOutcome.Created(
                    PembayaranInvoice(
                        id = 1,
                        invoiceId = pembayaran.invoiceId,
                        tanggal = pembayaran.tanggal,
                        jumlah = pembayaran.jumlah.toPlainString(),
                        metode = pembayaran.metode,
                    ),
                ),
            )
        }

        override val pendingPembayaran: Flow<List<PendingPembayaranInvoice>> = pendingFlow
        override suspend fun retryPembayaranPending(id: String) {}
        override suspend fun discardPembayaranPending(id: String) {}
    }

    @Test
    fun load_success_updatesStateWithInvoice() = runTest {
        val savedStateHandle = SavedStateHandle(mapOf("id" to 101))
        val repo = FakeRepository()
        val viewModel = InvoiceOutletDetailViewModel(savedStateHandle, repo)
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertNull(state.errorMessage)
        assertNull(state.offlineMessage)
        assertNotNull(state.invoice)
        assertEquals(101, state.invoice?.id)
        assertEquals("Toko Mubarok", state.invoice?.outletName)
        assertTrue(state.canPay)
    }

    @Test
    fun pendingPayments_doNotReduceServerSisaTagihan() = runTest {
        val savedStateHandle = SavedStateHandle(mapOf("id" to 101))
        val pendingShared = MutableSharedFlow<List<PendingPembayaranInvoice>>(replay = 1)
        pendingShared.tryEmit(
            listOf(
                PendingPembayaranInvoice(
                    id = "p-1",
                    invoiceId = 101,
                    tanggal = "2026-11-09",
                    jumlah = "300000.00",
                    metode = "TUNAI",
                    failedMessage = null,
                ),
            ),
        )

        val repo = FakeRepository(
            paymentsResult = emptyList(), // No confirmed payments from backend yet
            pendingFlow = pendingShared,
        )

        val viewModel = InvoiceOutletDetailViewModel(savedStateHandle, repo)
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        // Total invoice = 1000000.00, confirmed payments = 0, pending payments = 300000.00
        // Because pending payments do NOT reduce server sisa tagihan, totalDibayar should be 0 and sisaTagihan should remain 1000000.00
        assertEquals(0, BigDecimal("0").compareTo(state.totalDibayar))
        assertEquals(0, BigDecimal("1000000.00").compareTo(state.sisaTagihan))
        assertEquals(1, state.pendingPayments.size)
    }

    @Test
    fun successfulPayments_reduceSisaTagihan() = runTest {
        val savedStateHandle = SavedStateHandle(mapOf("id" to 101))
        val repo = FakeRepository(
            paymentsResult = listOf(
                PembayaranInvoice(
                    id = 1,
                    invoiceId = 101,
                    tanggal = "2026-11-09",
                    jumlah = "400000.00",
                    metode = "TUNAI",
                ),
            ),
        )

        val viewModel = InvoiceOutletDetailViewModel(savedStateHandle, repo)
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(0, BigDecimal("400000.00").compareTo(state.totalDibayar))
        assertEquals(0, BigDecimal("600000.00").compareTo(state.sisaTagihan))
    }

    @Test
    fun paymentExceedingSisaTagihan_isRejected() = runTest {
        val savedStateHandle = SavedStateHandle(mapOf("id" to 101))
        val repo = FakeRepository(
            paymentsResult = listOf(
                PembayaranInvoice(
                    id = 1,
                    invoiceId = 101,
                    tanggal = "2026-11-09",
                    jumlah = "800000.00",
                    metode = "TUNAI",
                ),
            ),
        )

        val viewModel = InvoiceOutletDetailViewModel(savedStateHandle, repo)
        testScheduler.advanceUntilIdle()

        // Sisa tagihan is 200000.00. Try to pay 300000.00.
        viewModel.updateFormTanggal("2026-11-09")
        viewModel.updateFormJumlah(300000L)
        viewModel.updateFormMetode("TUNAI")
        viewModel.submitPayment()
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertNotNull(state.paymentError)
        assertTrue(state.paymentError!!.contains("melebihi sisa tagihan"))
        assertEquals(0, repo.createdPayments.size)
    }

    @Test
    fun invalidDate_isRejected() = runTest {
        val savedStateHandle = SavedStateHandle(mapOf("id" to 101))
        val repo = FakeRepository()

        val viewModel = InvoiceOutletDetailViewModel(savedStateHandle, repo)
        testScheduler.advanceUntilIdle()

        viewModel.updateFormTanggal("09-11-2026") // Invalid format (not YYYY-MM-DD)
        viewModel.updateFormJumlah(100000L)
        viewModel.updateFormMetode("TUNAI")
        viewModel.submitPayment()
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertNotNull(state.paymentError)
        assertTrue(state.paymentError!!.contains("tanggal"))
        assertEquals(0, repo.createdPayments.size)
    }

    @Test
    fun paymentWhenStatusNotKredit_isRejected() = runTest {
        val savedStateHandle = SavedStateHandle(mapOf("id" to 101))
        val nonKreditInvoice = InvoiceOutlet(
            id = 101,
            outletId = 8,
            outletName = "Toko Mubarok",
            rencanaId = 12,
            tanggal = "2026-11-09",
            total = "1000000.00",
            status = "LUNAS", // Not KREDIT
            jenisTransaksi = "TUNAI",
            details = emptyList(),
        )
        val repo = FakeRepository(
            getInvoiceResult = Result.Success(nonKreditInvoice),
        )

        val viewModel = InvoiceOutletDetailViewModel(savedStateHandle, repo)
        testScheduler.advanceUntilIdle()

        assertFalse(viewModel.uiState.value.canPay)

        viewModel.updateFormTanggal("2026-11-09")
        viewModel.updateFormJumlah(100000L)
        viewModel.updateFormMetode("TUNAI")
        viewModel.submitPayment()
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertNotNull(state.paymentError)
        assertTrue(state.paymentError!!.contains("KREDIT"))
        assertEquals(0, repo.createdPayments.size)
    }
}
