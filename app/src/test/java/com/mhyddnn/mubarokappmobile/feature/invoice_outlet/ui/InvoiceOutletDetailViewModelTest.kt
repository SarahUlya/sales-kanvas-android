package com.mhyddnn.mubarokappmobile.feature.invoice_outlet.ui

import androidx.lifecycle.SavedStateHandle
import com.mhyddnn.mubarokappmobile.core.common.Page
import com.mhyddnn.mubarokappmobile.core.common.Result
import com.mhyddnn.mubarokappmobile.feature.invoice_outlet.domain.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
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
                total = "100000.00",
                status = "DRAFT",
                jenisTransaksi = "TUNAI",
                details = emptyList(),
            ),
        ),
        var cachedInvoiceResult: InvoiceOutlet? = null,
    ) : InvoiceOutletRepository {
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
    }

    @Test
    fun load_failureWithCache_showsCachedDataAndOfflineMessage() = runTest {
        val savedStateHandle = SavedStateHandle(mapOf("id" to 101))
        val cached = InvoiceOutlet(
            id = 101,
            outletId = 8,
            outletName = "Cached Toko",
            rencanaId = 12,
            tanggal = "2026-11-09",
            total = "50000.00",
            status = "DRAFT",
            jenisTransaksi = "TUNAI",
            details = emptyList(),
        )
        val repo = FakeRepository(
            getInvoiceResult = Result.Error("Gagal jaringan"),
            cachedInvoiceResult = cached,
        )
        val viewModel = InvoiceOutletDetailViewModel(savedStateHandle, repo)
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertNull(state.errorMessage)
        assertEquals("Gagal jaringan", state.offlineMessage)
        assertNotNull(state.invoice)
        assertEquals("Cached Toko", state.invoice?.outletName)
    }

    @Test
    fun load_failureWithoutCache_showsErrorMessage() = runTest {
        val savedStateHandle = SavedStateHandle(mapOf("id" to 101))
        val repo = FakeRepository(
            getInvoiceResult = Result.Error("Server error"),
            cachedInvoiceResult = null,
        )
        val viewModel = InvoiceOutletDetailViewModel(savedStateHandle, repo)
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertEquals("Server error", state.errorMessage)
        assertNull(state.offlineMessage)
        assertNull(state.invoice)
    }
}
