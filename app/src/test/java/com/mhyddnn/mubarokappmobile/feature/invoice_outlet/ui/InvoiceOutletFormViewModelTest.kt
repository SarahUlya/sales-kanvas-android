package com.mhyddnn.mubarokappmobile.feature.invoice_outlet.ui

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
class InvoiceOutletFormViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    class FakeInvoiceOutletRepository : InvoiceOutletRepository {
        var masterDataResult: Result<InvoiceOutletMasterData> = Result.Success(
            InvoiceOutletMasterData(
                outlets = listOf(InvoiceOutletOption(1, "Outlet A"), InvoiceOutletOption(2, "Outlet B")),
                plans = listOf(
                    InvoicePlanOption(10, "Plan 10", "2026-11-08", listOf(1)),
                    InvoicePlanOption(20, "Plan 20", "2026-11-09", listOf(2)),
                ),
                products = listOf(InvoiceProductOption(3, "Produk 3", "Pcs")),
                batches = listOf(InvoiceBatchOption(31, 3, "B31", "2027-12-31", 50)),
            )
        )
        var cachedMaster: InvoiceOutletMasterData? = null
        var stokSalesMap: Map<Int, List<InvoiceStokSales>> = mapOf(
            10 to listOf(
                InvoiceStokSales(10, 31, 3, "Produk 3", "Pcs", "B31", "2027-12-31", 50, "NORMAL")
            ),
            20 to listOf(
                InvoiceStokSales(20, 32, 4, "Produk 4", "Pcs", "B32", "2027-12-31", 30, "NORMAL")
            )
        )
        var stokSalesDelay: Long = 0
        var createInvoiceResult: Result<CreateInvoiceOutletOutcome> = Result.Success(
            CreateInvoiceOutletOutcome.Created(
                InvoiceOutlet(id = 1, outletId = 1, outletName = "Outlet A", rencanaId = 10, tanggal = "2026-11-09", total = "50000", status = "DRAFT", jenisTransaksi = "TUNAI", details = emptyList())
            )
        )
        var customCreateInvoice: (suspend (NewInvoiceOutlet) -> Result<CreateInvoiceOutletOutcome>)? = null
        var createInvoiceCallCount = 0

        override suspend fun getInvoices(page: Int, limit: Int): Result<Page<InvoiceOutlet>> = Result.Success(Page(emptyList(), 1, 1, 0, 1))
        override suspend fun cachedInvoices(): List<InvoiceOutlet> = emptyList()
        override suspend fun cachedInvoice(id: Int): InvoiceOutlet? = null
        override suspend fun getInvoice(id: Int): Result<InvoiceOutlet> = Result.Error("Not implemented")

        override suspend fun createInvoice(invoice: NewInvoiceOutlet): Result<CreateInvoiceOutletOutcome> {
            createInvoiceCallCount++
            return customCreateInvoice?.invoke(invoice) ?: createInvoiceResult
        }

        override val pendingInvoices: Flow<List<PendingInvoiceOutlet>> = flowOf(emptyList())
        override suspend fun retryPending(id: String) {}
        override suspend fun discardPending(id: String) {}
        override suspend fun getPembayaranInvoices(): Result<List<PembayaranInvoice>> = Result.Success(emptyList())
        override suspend fun createPembayaran(pembayaran: NewPembayaranInvoice): Result<CreatePembayaranInvoiceOutcome> = Result.Success(CreatePembayaranInvoiceOutcome.Created(PembayaranInvoice(1, 101, "2026-11-09", "100000.00", "TUNAI")))
        override val pendingPembayaran: Flow<List<PendingPembayaranInvoice>> = flowOf(emptyList())
        override suspend fun retryPembayaranPending(id: String) {}
        override suspend fun discardPembayaranPending(id: String) {}

        override suspend fun getMasterData(): Result<InvoiceOutletMasterData> = masterDataResult
        override suspend fun cachedMasterData(): InvoiceOutletMasterData? = cachedMaster

        override suspend fun getStokSales(idRencana: Int): Result<List<InvoiceStokSales>> {
            if (stokSalesDelay > 0) {
                kotlinx.coroutines.delay(stokSalesDelay)
            }
            val list = stokSalesMap[idRencana] ?: emptyList()
            return Result.Success(list)
        }
    }

    @Test
    fun loadMaster_success_updatesState() = runTest {
        val repo = FakeInvoiceOutletRepository()
        val viewModel = InvoiceOutletFormViewModel(repo)
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertNull(state.loadError)
        assertNotNull(state.master)
        assertEquals(2, state.master?.outlets?.size)
        assertEquals("Outlet A", state.master?.outlets?.get(0)?.name)
    }

    @Test
    fun loadMaster_error_setsLoadError() = runTest {
        val repo = FakeInvoiceOutletRepository().apply {
            masterDataResult = Result.Error("Gagal jaringan")
            cachedMaster = null
        }
        val viewModel = InvoiceOutletFormViewModel(repo)
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertEquals("Gagal jaringan", state.loadError)
    }

    @Test
    fun selectRencana_loadsStokSales() = runTest {
        val repo = FakeInvoiceOutletRepository()
        val viewModel = InvoiceOutletFormViewModel(repo)
        testScheduler.advanceUntilIdle()

        viewModel.selectRencana(10)
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(10, state.rencanaId)
        assertFalse(state.isLoadingStokSales)
        assertEquals(1, state.stokSalesList.size)
        assertEquals(31, state.stokSalesList[0].idBatch)
    }

    @Test
    fun selectRencana_clearsPreviousStokSales() = runTest {
        val repo = FakeInvoiceOutletRepository()
        val viewModel = InvoiceOutletFormViewModel(repo)
        testScheduler.advanceUntilIdle()

        viewModel.selectRencana(10)
        testScheduler.advanceUntilIdle()
        assertEquals(1, viewModel.uiState.value.stokSalesList.size)

        // Switch to plan 20
        viewModel.selectRencana(20)
        testScheduler.advanceUntilIdle()
        val state = viewModel.uiState.value
        assertEquals(20, state.rencanaId)
        assertEquals(1, state.stokSalesList.size)
        assertEquals(32, state.stokSalesList[0].idBatch)
    }

    @Test
    fun selectRencana_invalidatesOutletIfNotInNewPlan() = runTest {
        val repo = FakeInvoiceOutletRepository()
        val viewModel = InvoiceOutletFormViewModel(repo)
        testScheduler.advanceUntilIdle()

        viewModel.edit { it.copy(outletId = 1, rencanaId = 10) }
        assertEquals(1, viewModel.uiState.value.outletId)

        // Switch to plan 20 (outlet 1 is not in plan 20's outletIds [2])
        viewModel.selectRencana(20)
        testScheduler.advanceUntilIdle()

        assertNull(viewModel.uiState.value.outletId)
    }

    @Test
    fun selectRencana_planNotFoundOrNull_clearsOutlet() = runTest {
        val repo = FakeInvoiceOutletRepository()
        val viewModel = InvoiceOutletFormViewModel(repo)
        testScheduler.advanceUntilIdle()

        viewModel.edit { it.copy(outletId = 1, rencanaId = 10) }
        assertEquals(1, viewModel.uiState.value.outletId)

        // Select non-existent plan ID 999
        viewModel.selectRencana(999)
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.outletId)

        // Select null plan
        viewModel.edit { it.copy(outletId = 1) }
        viewModel.selectRencana(null)
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.outletId)
    }

    @Test
    fun selectRencana_fastSwitching_preventsStaleResults() = runTest {
        val repo = FakeInvoiceOutletRepository().apply {
            stokSalesDelay = 100 // slow request for plan 10
        }
        val viewModel = InvoiceOutletFormViewModel(repo)
        testScheduler.advanceUntilIdle()

        // Trigger plan 10 (slow)
        viewModel.selectRencana(10)
        // Immediately switch to plan 20 (fast)
        repo.stokSalesDelay = 0
        viewModel.selectRencana(20)

        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(20, state.rencanaId)
        // Should contain plan 20's batch (32), not plan 10's batch (31)
        assertEquals(32, state.stokSalesList.single().idBatch)
    }

    @Test
    fun addDetailRow_and_removeDetailRow_modifiesDetails() = runTest {
        val repo = FakeInvoiceOutletRepository()
        val viewModel = InvoiceOutletFormViewModel(repo)
        testScheduler.advanceUntilIdle()

        assertEquals(1, viewModel.uiState.value.details.size)

        viewModel.addDetailRow()
        assertEquals(2, viewModel.uiState.value.details.size)

        viewModel.removeDetailRow(0)
        assertEquals(1, viewModel.uiState.value.details.size)
    }

    @Test
    fun updateDetailRow_clearsErrorForThatRow() = runTest {
        val repo = FakeInvoiceOutletRepository()
        val viewModel = InvoiceOutletFormViewModel(repo)
        testScheduler.advanceUntilIdle()

        viewModel.edit {
            it.copy(
                fieldErrors = mapOf(
                    "detailInvoice.0.qty" to "Error",
                    "detailInvoice.1.qty" to "Other Error"
                )
            )
        }

        viewModel.updateDetailRow(0, InvoiceDetailRow(produkId = 3, batchId = 31, qty = 5, harga = 1000.0))

        val errors = viewModel.uiState.value.fieldErrors
        assertFalse(errors.containsKey("detailInvoice.0.qty"))
        assertTrue(errors.containsKey("detailInvoice.1.qty"))
    }

    @Test
    fun submit_valid_producesCreated() = runTest {
        val repo = FakeInvoiceOutletRepository()
        val viewModel = InvoiceOutletFormViewModel(repo)
        testScheduler.advanceUntilIdle()

        viewModel.selectRencana(10)
        testScheduler.advanceUntilIdle()

        viewModel.edit {
            it.copy(
                outletId = 1,
                tanggal = "2026-11-09",
                status = "DRAFT",
                jenisTransaksi = "TUNAI",
                details = listOf(InvoiceDetailRow(produkId = 3, batchId = 31, qty = 2, harga = 25000.0)),
            )
        }

        viewModel.submit()
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isSaving)
        assertNotNull(state.createdInvoiceId)
        assertEquals(1, state.createdInvoiceId)
        assertEquals(1, repo.createInvoiceCallCount)
    }

    @Test
    fun submit_valid_producesQueued() = runTest {
        val repo = FakeInvoiceOutletRepository().apply {
            createInvoiceResult = Result.Success(CreateInvoiceOutletOutcome.Queued)
        }
        val viewModel = InvoiceOutletFormViewModel(repo)
        testScheduler.advanceUntilIdle()

        viewModel.selectRencana(10)
        testScheduler.advanceUntilIdle()

        viewModel.edit {
            it.copy(
                outletId = 1,
                tanggal = "2026-11-09",
                status = "DRAFT",
                jenisTransaksi = "TUNAI",
                details = listOf(InvoiceDetailRow(produkId = 3, batchId = 31, qty = 2, harga = 25000.0)),
            )
        }

        viewModel.submit()
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isSaving)
        assertTrue(state.queued)
        assertEquals(1, repo.createInvoiceCallCount)
    }

    @Test
    fun submit_invalid_doesNotCallRepository() = runTest {
        val repo = FakeInvoiceOutletRepository()
        val viewModel = InvoiceOutletFormViewModel(repo)
        testScheduler.advanceUntilIdle()

        // Missing required fields (rencanaId = null)
        viewModel.submit()
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isSaving)
        assertTrue(state.fieldErrors.containsKey("id_rencana"))
        assertEquals("Lengkapi isian yang ditandai.", state.errorMessage)
        assertEquals(0, repo.createInvoiceCallCount)
    }

    @Test
    fun submit_failure_preservesFormContent() = runTest {
        val repo = FakeInvoiceOutletRepository().apply {
            createInvoiceResult = Result.Error("Gagal simpan", fieldErrors = mapOf("detailInvoice.0.qty" to "Stok kurang"))
        }
        val viewModel = InvoiceOutletFormViewModel(repo)
        testScheduler.advanceUntilIdle()

        viewModel.selectRencana(10)
        testScheduler.advanceUntilIdle()

        viewModel.edit {
            it.copy(
                outletId = 1,
                tanggal = "2026-11-09",
                status = "DRAFT",
                jenisTransaksi = "TUNAI",
                details = listOf(InvoiceDetailRow(produkId = 3, batchId = 31, qty = 2, harga = 25000.0)),
            )
        }

        viewModel.submit()
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isSaving)
        assertEquals("Gagal simpan", state.errorMessage)
        assertEquals("Stok kurang", state.fieldErrors["detailInvoice.0.qty"])
        // Form content preserved
        assertEquals(10, state.rencanaId)
        assertEquals(1, state.outletId)
        assertEquals(2, state.details[0].qty)
    }

    @Test
    fun submit_concurrentSubmits_prevented() = runTest {
        val deferred = kotlinx.coroutines.CompletableDeferred<Result<CreateInvoiceOutletOutcome>>()
        val repo = FakeInvoiceOutletRepository().apply {
            customCreateInvoice = {
                deferred.await()
            }
        }
        val viewModel = InvoiceOutletFormViewModel(repo)
        testScheduler.advanceUntilIdle()

        viewModel.selectRencana(10)
        testScheduler.advanceUntilIdle()

        viewModel.edit {
            it.copy(
                outletId = 1,
                tanggal = "2026-11-09",
                status = "DRAFT",
                jenisTransaksi = "TUNAI",
                details = listOf(InvoiceDetailRow(produkId = 3, batchId = 31, qty = 2, harga = 25000.0)),
            )
        }

        // Call submit twice concurrently while createInvoice is suspended
        viewModel.submit()
        viewModel.submit()

        deferred.complete(Result.Success(CreateInvoiceOutletOutcome.Created(InvoiceOutlet(id = 1, outletId = 1, outletName = "A", rencanaId = 10, tanggal = "2026-11-09", total = "1", status = "DRAFT", jenisTransaksi = "TUNAI", details = emptyList()))))
        testScheduler.advanceUntilIdle()

        assertEquals(1, repo.createInvoiceCallCount)
    }

    @Test
    fun selectRencana_resetsDetailsAndStokSales() = runTest {
        val repo = FakeInvoiceOutletRepository()
        val viewModel = InvoiceOutletFormViewModel(repo)
        testScheduler.advanceUntilIdle()

        // Select Plan 10 and set details
        viewModel.selectRencana(10)
        testScheduler.advanceUntilIdle()
        viewModel.edit { it.copy(details = listOf(InvoiceDetailRow(produkId = 3, batchId = 31, qty = 5))) }

        // Switch to Plan 20
        viewModel.selectRencana(20)

        // Immediately after selectRencana, details is reset to 1 empty row and stokSales is loading
        val stateImmediate = viewModel.uiState.value
        assertEquals(20, stateImmediate.rencanaId)
        assertTrue(stateImmediate.isLoadingStokSales)
        assertEquals(1, stateImmediate.details.size)
        assertNull(stateImmediate.details[0].produkId)

        testScheduler.advanceUntilIdle()

        // After loading finished, plan 20's stock sales loaded (batch 32, product 4)
        val stateLoaded = viewModel.uiState.value
        assertFalse(stateLoaded.isLoadingStokSales)
        assertEquals(1, stateLoaded.stokSalesList.size)
        assertEquals(32, stateLoaded.stokSalesList[0].idBatch)
    }

    @Test
    fun selectRencana_clearsInvalidSelectionsInDetails() = runTest {
        val repo = FakeInvoiceOutletRepository()
        val viewModel = InvoiceOutletFormViewModel(repo)
        testScheduler.advanceUntilIdle()

        viewModel.selectRencana(10)
        testScheduler.advanceUntilIdle()

        // Manually inject invalid product/batch into details (e.g. product 99 which is not in plan 10's stok sales)
        viewModel.edit { it.copy(details = listOf(InvoiceDetailRow(produkId = 99, batchId = 999))) }

        // Trigger stok sales reload via selectRencana
        viewModel.selectRencana(10)
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        // Invalid product 99 and batch 999 cleared
        assertNull(state.details[0].produkId)
        assertNull(state.details[0].batchId)
    }
}
