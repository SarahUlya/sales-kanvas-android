package com.mhyddnn.mubarokappmobile.feature.invoice_outlet.data

import org.junit.Assert.assertNotNull
import android.content.ContextWrapper
import com.google.gson.Gson
import com.mhyddnn.mubarokappmobile.core.common.Result
import com.mhyddnn.mubarokappmobile.core.datastore.SessionManager
import com.mhyddnn.mubarokappmobile.core.datastore.UserSession
import com.mhyddnn.mubarokappmobile.core.network.ApiResponse
import com.mhyddnn.mubarokappmobile.core.sync.SyncQueueDao
import com.mhyddnn.mubarokappmobile.core.sync.SyncQueueEntity
import com.mhyddnn.mubarokappmobile.core.sync.SyncScheduler
import com.mhyddnn.mubarokappmobile.feature.invoice_outlet.domain.CreateInvoiceOutletOutcome
import com.mhyddnn.mubarokappmobile.feature.invoice_outlet.domain.NewInvoiceOutlet
import com.mhyddnn.mubarokappmobile.feature.invoice_outlet.domain.NewInvoiceOutletDetail
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import java.io.IOException

class InvoiceOutletRepositoryTest {

    @Test
    fun createInvoice_onlineSuccess_returnsCreatedOutcomeWithoutQueuing() = runBlocking {
        val fakeQueueDao = FakeSyncQueueDao()
        val fakeScheduler = FakeSyncScheduler()
        val fakeApi = FakeInvoiceOutletApi()

        val repository = InvoiceOutletRepoImpl(
            api = fakeApi,
            dao = FakeInvoiceOutletDao(),
            syncQueueDao = fakeQueueDao,
            sessionManager = FakeSessionManager("tester"),
            syncScheduler = fakeScheduler,
        )

        val outcome = repository.createInvoice(sampleNewInvoice())

        assertTrue("Outcome harus berupa Created", outcome is Result.Success && outcome.data is CreateInvoiceOutletOutcome.Created)
        val created = (outcome as Result.Success).data as CreateInvoiceOutletOutcome.Created
        assertEquals(101, created.invoice.id)
        assertTrue("Antrean offline harus tetap kosong saat online sukses", fakeQueueDao.inserted.isEmpty())
        assertEquals(0, fakeScheduler.scheduledCount)
        assertTrue("Idempotency-Key harus terisi", !fakeApi.lastSentIdempotencyKey.isNullOrBlank())
    }

    @Test
    fun createInvoice_transientError_returnsQueuedOutcomeAndInsertsQueueWithSameIdempotencyKey() = runBlocking {
        val fakeQueueDao = FakeSyncQueueDao()
        val fakeScheduler = FakeSyncScheduler()
        val fakeApi = FakeInvoiceOutletApi().apply { throwIoException = true }

        val repository = InvoiceOutletRepoImpl(
            api = fakeApi,
            dao = FakeInvoiceOutletDao(),
            syncQueueDao = fakeQueueDao,
            sessionManager = FakeSessionManager("tester"),
            syncScheduler = fakeScheduler,
        )

        val outcome = repository.createInvoice(sampleNewInvoice())

        assertTrue("Outcome harus berupa Queued", outcome is Result.Success && outcome.data is CreateInvoiceOutletOutcome.Queued)
        assertEquals(1, fakeQueueDao.inserted.size)
        val queuedItem = fakeQueueDao.inserted.single()
        assertEquals("tester", queuedItem.owner)
        assertEquals("invoice-outlet-create", queuedItem.kind)
        assertEquals("invoice", queuedItem.path)
        assertEquals(fakeApi.lastSentIdempotencyKey, queuedItem.id)
        assertEquals(1, fakeScheduler.scheduledCount)
    }

    @Test
    fun createInvoice_nonTransientError_returnsErrorResultWithoutQueuing() = runBlocking {
        val fakeQueueDao = FakeSyncQueueDao()
        val fakeScheduler = FakeSyncScheduler()
        val fakeApi = FakeInvoiceOutletApi().apply { httpErrorCode = 400 }

        val repository = InvoiceOutletRepoImpl(
            api = fakeApi,
            dao = FakeInvoiceOutletDao(),
            syncQueueDao = fakeQueueDao,
            sessionManager = FakeSessionManager("tester"),
            syncScheduler = fakeScheduler,
        )

        val outcome = repository.createInvoice(sampleNewInvoice())

        assertTrue("Outcome harus berupa Result.Error", outcome is Result.Error)
        val error = outcome as Result.Error
        assertEquals(400, error.code)
        assertTrue("Antrean offline tidak boleh bertambah saat error 400", fakeQueueDao.inserted.isEmpty())
        assertEquals(0, fakeScheduler.scheduledCount)
    }

    @Test
    fun retryPending_callsDaoRetryAndSchedulesWorker() = runBlocking {
        val fakeQueueDao = FakeSyncQueueDao()
        val fakeScheduler = FakeSyncScheduler()

        val repository = InvoiceOutletRepoImpl(
            api = FakeInvoiceOutletApi(),
            dao = FakeInvoiceOutletDao(),
            syncQueueDao = fakeQueueDao,
            sessionManager = FakeSessionManager("tester"),
            syncScheduler = fakeScheduler,
        )

        repository.retryPending("uuid-retry-1")

        assertEquals("uuid-retry-1", fakeQueueDao.retriedId)
        assertEquals("tester", fakeQueueDao.retriedOwner)
        assertEquals(1, fakeScheduler.scheduledCount)
    }

    @Test
    fun discardPending_callsDaoDeleteWithCorrectIdAndOwner() = runBlocking {
        val fakeQueueDao = FakeSyncQueueDao()
        val fakeScheduler = FakeSyncScheduler()

        val repository = InvoiceOutletRepoImpl(
            api = FakeInvoiceOutletApi(),
            dao = FakeInvoiceOutletDao(),
            syncQueueDao = fakeQueueDao,
            sessionManager = FakeSessionManager("tester"),
            syncScheduler = fakeScheduler,
        )

        repository.discardPending("uuid-discard-1")

        assertEquals("uuid-discard-1", fakeQueueDao.deletedId)
        assertEquals("tester", fakeQueueDao.deletedOwner)
    }

    @Test
    fun createInvoice_withExistingPendingInvoiceSameOutletAndPlan_returnsError() = runBlocking {
        val request = CreateInvoiceOutletRequest(
            idOutlet = 8,
            idRencana = 12,
            tanggal = "2026-11-09",
            status = "TUNAI",
            detailInvoice = listOf(CreateInvoiceDetailRequest(idProduk = 3, idBatch = 31, qty = 2, harga = 50000.0)),
        )
        val existingEntity = SyncQueueEntity(
            id = "uuid-existing",
            owner = "tester",
            kind = "invoice-outlet-create",
            path = "invoice",
            body = Gson().toJson(request),
        )
        val fakeQueueDao = FakeSyncQueueDao().apply {
            observeList = listOf(existingEntity)
        }
        val fakeApi = FakeInvoiceOutletApi()

        val repository = InvoiceOutletRepoImpl(
            api = fakeApi,
            dao = FakeInvoiceOutletDao(),
            syncQueueDao = fakeQueueDao,
            sessionManager = FakeSessionManager("tester"),
            syncScheduler = FakeSyncScheduler(),
        )

        val outcome = repository.createInvoice(sampleNewInvoice())

        assertTrue("Outcome harus berupa Result.Error karena duplikasi pending", outcome is Result.Error)
        val error = outcome as Result.Error
        assertTrue(error.message.contains("sudah ada dalam antrean sinkronisasi"))
        assertEquals(null, fakeApi.lastSentIdempotencyKey)
    }

    @Test
    fun createInvoice_withExistingPendingInvoiceDifferentOutletOrPlan_succeeds() = runBlocking {
        val request = CreateInvoiceOutletRequest(
            idOutlet = 9,
            idRencana = 12,
            tanggal = "2026-11-09",
            status = "TUNAI",
            detailInvoice = listOf(CreateInvoiceDetailRequest(idProduk = 3, idBatch = 31, qty = 2, harga = 50000.0)),
        )
        val existingEntity = SyncQueueEntity(
            id = "uuid-existing",
            owner = "tester",
            kind = "invoice-outlet-create",
            path = "invoice",
            body = Gson().toJson(request),
        )
        val fakeQueueDao = FakeSyncQueueDao().apply {
            observeList = listOf(existingEntity)
        }
        val fakeApi = FakeInvoiceOutletApi()

        val repository = InvoiceOutletRepoImpl(
            api = fakeApi,
            dao = FakeInvoiceOutletDao(),
            syncQueueDao = fakeQueueDao,
            sessionManager = FakeSessionManager("tester"),
            syncScheduler = FakeSyncScheduler(),
        )

        val outcome = repository.createInvoice(sampleNewInvoice())

        assertTrue("Outcome harus berupa Success karena outlet berbeda", outcome is Result.Success)
        assertNotNull(fakeApi.lastSentIdempotencyKey)
    }

    @Test
    fun pendingInvoices_mapsQueueItemsWhenLoggedIn_andReturnsEmptyListWhenLoggedOut() = runBlocking {
        val request = CreateInvoiceOutletRequest(
            idOutlet = 8,
            idRencana = 12,
            tanggal = "2026-11-09",
            status = "TUNAI",
            detailInvoice = listOf(CreateInvoiceDetailRequest(idProduk = 3, idBatch = 31, qty = 2, harga = 50000.0)),
        )
        val queueItem = SyncQueueEntity(
            id = "uuid-pending-1",
            owner = "tester",
            kind = "invoice-outlet-create",
            path = "invoice",
            body = Gson().toJson(request),
            status = SyncQueueEntity.STATUS_PENDING,
            error = null,
        )

        val fakeQueueDao = FakeSyncQueueDao().apply {
            observeList = listOf(queueItem)
        }

        // Test saat logged in
        val loggedInRepo = InvoiceOutletRepoImpl(
            api = FakeInvoiceOutletApi(),
            dao = FakeInvoiceOutletDao(),
            syncQueueDao = fakeQueueDao,
            sessionManager = FakeSessionManager("tester"),
            syncScheduler = FakeSyncScheduler(),
        )

        val pendingList = loggedInRepo.pendingInvoices.first()
        assertEquals(1, pendingList.size)
        assertEquals("uuid-pending-1", pendingList.first().id)
        assertEquals("Outlet #8", pendingList.first().outletName)

        // Test saat logged out
        val loggedOutRepo = InvoiceOutletRepoImpl(
            api = FakeInvoiceOutletApi(),
            dao = FakeInvoiceOutletDao(),
            syncQueueDao = fakeQueueDao,
            sessionManager = FakeSessionManager(null),
            syncScheduler = FakeSyncScheduler(),
        )

        val emptyPendingList = loggedOutRepo.pendingInvoices.first()
        assertTrue("Harus mengembalikan daftar kosong ketika belum login", emptyPendingList.isEmpty())
    }

    @Test
    fun getMasterData_onlineSuccess_fetchesAllMasterAndSavesCacheForOwner() = runBlocking {
        val fakeDao = FakeInvoiceOutletDao()
        val repository = InvoiceOutletRepoImpl(
            api = FakeInvoiceOutletApi(),
            dao = fakeDao,
            syncQueueDao = FakeSyncQueueDao(),
            sessionManager = FakeSessionManager("tester"),
            syncScheduler = FakeSyncScheduler(),
        )

        val result = repository.getMasterData()

        assertTrue("Result harus Success", result is Result.Success)
        val data = (result as Result.Success).data
        assertEquals(1, data.outlets.size)
        assertEquals("Toko Mubarok", data.outlets.first().name)
        assertEquals(1, data.plans.size)
        assertEquals(12, data.plans.first().id)
        assertEquals(listOf(8), data.plans.first().outletIds)
        assertEquals(1, data.products.size)
        assertEquals("Jenang", data.products.first().name)
        assertEquals(1, data.batches.size)
        assertEquals("B1", data.batches.first().kodeBatch)

        val savedEntity = fakeDao.masterEntities["tester"]
        assertTrue("Cache master harus tersimpan untuk owner tester", savedEntity != null)
    }

    @Test
    fun getMasterData_planPaginationMultiplePages_fetchesAllPagesAndCombines() = runBlocking {
        val fakeApi = FakeInvoiceOutletApi().apply {
            planPagesToReturn[1] = com.mhyddnn.mubarokappmobile.feature.plan.data.PlanPageDto(
                items = listOf(samplePlanDto(101)),
                meta = com.mhyddnn.mubarokappmobile.core.network.Meta(page = 1, limit = 100, total = 2, totalPages = 2),
            )
            planPagesToReturn[2] = com.mhyddnn.mubarokappmobile.feature.plan.data.PlanPageDto(
                items = listOf(samplePlanDto(102)),
                meta = com.mhyddnn.mubarokappmobile.core.network.Meta(page = 2, limit = 100, total = 2, totalPages = 2),
            )
        }

        val repository = InvoiceOutletRepoImpl(
            api = fakeApi,
            dao = FakeInvoiceOutletDao(),
            syncQueueDao = FakeSyncQueueDao(),
            sessionManager = FakeSessionManager("tester"),
            syncScheduler = FakeSyncScheduler(),
        )

        val result = repository.getMasterData()

        assertTrue("Result harus Success", result is Result.Success)
        val data = (result as Result.Success).data
        assertEquals("Harus mengumpulkan rencana dari halaman 1 dan 2", 2, data.plans.size)
        assertEquals(101, data.plans[0].id)
        assertEquals(102, data.plans[1].id)
    }

    @Test
    fun getMasterData_onlineFailureWithCache_returnsCachedDataWithOfflineMessage() = runBlocking {
        val fakeDao = FakeInvoiceOutletDao().apply {
            val cacheDto = InvoiceOutletMasterCacheDto(
                outlets = listOf(InvoiceOutletMasterDto(id = 8, name = "Cache Toko")),
            )
            masterEntities["tester"] = InvoiceOutletMasterEntity("tester", Gson().toJson(cacheDto))
        }
        val fakeApi = FakeInvoiceOutletApi().apply { throwIoException = true }

        val repository = InvoiceOutletRepoImpl(
            api = fakeApi,
            dao = fakeDao,
            syncQueueDao = FakeSyncQueueDao(),
            sessionManager = FakeSessionManager("tester"),
            syncScheduler = FakeSyncScheduler(),
        )

        val result = repository.getMasterData()

        assertTrue("Result harus Success ketika cache lokal ada saat offline", result is Result.Success)
        val data = (result as Result.Success).data
        assertEquals("Cache Toko", data.outlets.first().name)
        assertTrue("offlineMessage harus terisi", !data.offlineMessage.isNullOrBlank())
    }

    @Test
    fun getMasterData_onlineFailureWithoutCache_returnsErrorWithGuidanceMessage() = runBlocking {
        val fakeApi = FakeInvoiceOutletApi().apply { throwIoException = true }

        val repository = InvoiceOutletRepoImpl(
            api = fakeApi,
            dao = FakeInvoiceOutletDao(),
            syncQueueDao = FakeSyncQueueDao(),
            sessionManager = FakeSessionManager("tester"),
            syncScheduler = FakeSyncScheduler(),
        )

        val result = repository.getMasterData()

        assertTrue("Result harus Error ketika offline dan belum ada cache", result is Result.Error)
        val error = result as Result.Error
        assertTrue("Pesan error harus memuat petunjuk online", error.message.contains("Buka form ini sekali saat online"))
    }

    @Test
    fun cachedMasterData_isolationByOwner_returnsDataForActiveOwnerOnly() = runBlocking {
        val fakeDao = FakeInvoiceOutletDao().apply {
            val cacheDto = InvoiceOutletMasterCacheDto(
                outlets = listOf(InvoiceOutletMasterDto(id = 8, name = "UserA Toko")),
            )
            masterEntities["userA"] = InvoiceOutletMasterEntity("userA", Gson().toJson(cacheDto))
        }

        val userARepo = InvoiceOutletRepoImpl(
            api = FakeInvoiceOutletApi(),
            dao = fakeDao,
            syncQueueDao = FakeSyncQueueDao(),
            sessionManager = FakeSessionManager("userA"),
            syncScheduler = FakeSyncScheduler(),
        )

        val userBRepo = InvoiceOutletRepoImpl(
            api = FakeInvoiceOutletApi(),
            dao = fakeDao,
            syncQueueDao = FakeSyncQueueDao(),
            sessionManager = FakeSessionManager("userB"),
            syncScheduler = FakeSyncScheduler(),
        )

        val userACached = userARepo.cachedMasterData()
        val userBCached = userBRepo.cachedMasterData()

        assertTrue("userA harus mendapatkan cache datanya", userACached != null && userACached.outlets.first().name == "UserA Toko")
        assertTrue("userB tidak boleh membaca cache milik userA", userBCached == null)
    }

    @Test
    fun getStokSales_validId_fetchesStokSalesSuccessfully() = runBlocking {
        val fakeApi = FakeInvoiceOutletApi()
        val repository = InvoiceOutletRepoImpl(
            api = fakeApi,
            dao = FakeInvoiceOutletDao(),
            syncQueueDao = FakeSyncQueueDao(),
            sessionManager = FakeSessionManager("tester"),
            syncScheduler = FakeSyncScheduler(),
        )

        val result = repository.getStokSales(12)

        assertTrue("Result harus Success", result is Result.Success)
        val list = (result as Result.Success).data
        assertEquals(1, list.size)
        assertEquals(12, list.first().idRencana)
        assertEquals(31, list.first().idBatch)
        assertEquals(50, list.first().stok)
        assertEquals(12, fakeApi.lastStokSalesIdRencana)
        assertEquals("NORMAL", fakeApi.lastStokSalesKondisi)
    }

    @Test
    fun getStokSales_requestsConditionNormal() = runBlocking {
        val fakeApi = FakeInvoiceOutletApi()
        val repository = InvoiceOutletRepoImpl(
            api = fakeApi,
            dao = FakeInvoiceOutletDao(),
            syncQueueDao = FakeSyncQueueDao(),
            sessionManager = FakeSessionManager("tester"),
            syncScheduler = FakeSyncScheduler(),
        )

        repository.getStokSales(15)

        assertEquals(15, fakeApi.lastStokSalesIdRencana)
        assertEquals("NORMAL", fakeApi.lastStokSalesKondisi)
    }

    @Test
    fun getStokSales_multiplePages_fetchesAllPagesAndCombines() = runBlocking {
        val fakeApi = FakeInvoiceOutletApi().apply {
            stokSalesPagesToReturn[1] = StokSalesPageDto(
                items = listOf(
                    StokSalesDto(idStokSales = 1, idRencana = 12, idBatch = 31, kondisi = "NORMAL", stok = 50),
                ),
                meta = com.mhyddnn.mubarokappmobile.core.network.Meta(page = 1, limit = 100, total = 2, totalPages = 2),
            )
            stokSalesPagesToReturn[2] = StokSalesPageDto(
                items = listOf(
                    StokSalesDto(idStokSales = 2, idRencana = 12, idBatch = 32, kondisi = "NORMAL", stok = 30),
                ),
                meta = com.mhyddnn.mubarokappmobile.core.network.Meta(page = 2, limit = 100, total = 2, totalPages = 2),
            )
        }

        val repository = InvoiceOutletRepoImpl(
            api = fakeApi,
            dao = FakeInvoiceOutletDao(),
            syncQueueDao = FakeSyncQueueDao(),
            sessionManager = FakeSessionManager("tester"),
            syncScheduler = FakeSyncScheduler(),
        )

        val result = repository.getStokSales(12)

        assertTrue("Result harus Success", result is Result.Success)
        val list = (result as Result.Success).data
        assertEquals("Harus mengumpulkan stok dari halaman 1 dan 2", 2, list.size)
        assertEquals(31, list[0].idBatch)
        assertEquals(32, list[1].idBatch)
    }

    @Test
    fun getStokSales_doesNotMixDataFromDifferentPlans() = runBlocking {
        val fakeApi = FakeInvoiceOutletApi().apply {
            stokSalesPagesToReturn[1] = StokSalesPageDto(
                items = listOf(
                    StokSalesDto(idStokSales = 1, idRencana = 12, idBatch = 31, kondisi = "NORMAL", stok = 50),
                    StokSalesDto(idStokSales = 2, idRencana = 99, idBatch = 32, kondisi = "NORMAL", stok = 100),
                ),
                meta = com.mhyddnn.mubarokappmobile.core.network.Meta(page = 1, limit = 100, total = 2, totalPages = 1),
            )
        }

        val repository = InvoiceOutletRepoImpl(
            api = fakeApi,
            dao = FakeInvoiceOutletDao(),
            syncQueueDao = FakeSyncQueueDao(),
            sessionManager = FakeSessionManager("tester"),
            syncScheduler = FakeSyncScheduler(),
        )

        val result = repository.getStokSales(12)

        assertTrue("Result harus Success", result is Result.Success)
        val list = (result as Result.Success).data
        assertEquals(1, list.size)
        assertEquals(12, list.first().idRencana)
        assertEquals(31, list.first().idBatch)
    }

    @Test
    fun getStokSales_apiError_forwardsAsResultError() = runBlocking {
        val fakeApi = FakeInvoiceOutletApi().apply { throwIoException = true }

        val repository = InvoiceOutletRepoImpl(
            api = fakeApi,
            dao = FakeInvoiceOutletDao(),
            syncQueueDao = FakeSyncQueueDao(),
            sessionManager = FakeSessionManager("tester"),
            syncScheduler = FakeSyncScheduler(),
        )

        val result = repository.getStokSales(12)

        assertTrue("Result harus Error saat API gagal", result is Result.Error)
    }

    @Test
    fun getStokSales_invalidIdRencana_rejectedWithoutCallingApi() = runBlocking {
        val fakeApi = FakeInvoiceOutletApi()

        val repository = InvoiceOutletRepoImpl(
            api = fakeApi,
            dao = FakeInvoiceOutletDao(),
            syncQueueDao = FakeSyncQueueDao(),
            sessionManager = FakeSessionManager("tester"),
            syncScheduler = FakeSyncScheduler(),
        )

        val resultZero = repository.getStokSales(0)
        val resultNegative = repository.getStokSales(-5)

        assertTrue("Result untuk idRencana=0 harus Error", resultZero is Result.Error)
        assertTrue("Result untuk idRencana=-5 harus Error", resultNegative is Result.Error)
        assertEquals("API tidak boleh dipanggil saat idRencana invalid", 0, fakeApi.stokSalesCallCount)
    }

    @Test
    fun getInvoice_success_invoiceNotInCache_savesToCacheWithMaxPosition() = runBlocking {
        val fakeDao = FakeInvoiceOutletDao()
        val repository = InvoiceOutletRepoImpl(
            api = FakeInvoiceOutletApi(),
            dao = fakeDao,
            syncQueueDao = FakeSyncQueueDao(),
            sessionManager = FakeSessionManager("tester"),
            syncScheduler = FakeSyncScheduler(),
        )

        val result = repository.getInvoice(999)

        assertTrue("Result harus Success", result is Result.Success)
        val cached = fakeDao.getById("tester", 999)
        assertTrue("Invoice harus disimpan di cache meskipun sebelumnya belum ada", cached != null)
        assertEquals(Int.MAX_VALUE, cached!!.position)
    }

    @Test
    fun getInvoice_success_invoiceAlreadyInCache_preservesPreviousPosition() = runBlocking {
        val fakeDao = FakeInvoiceOutletDao().apply {
            upsert(InvoiceOutletEntity(owner = "tester", id = 50, position = 3, json = "{}"))
        }
        val repository = InvoiceOutletRepoImpl(
            api = FakeInvoiceOutletApi(),
            dao = fakeDao,
            syncQueueDao = FakeSyncQueueDao(),
            sessionManager = FakeSessionManager("tester"),
            syncScheduler = FakeSyncScheduler(),
        )

        val result = repository.getInvoice(50)

        assertTrue("Result harus Success", result is Result.Success)
        val cached = fakeDao.getById("tester", 50)
        assertTrue("Invoice harus ada di cache", cached != null)
        assertEquals("Posisi sebelumnya harus dipertahankan", 3, cached!!.position)
    }

    private fun sampleNewInvoice() = NewInvoiceOutlet(
        outletId = 8,
        rencanaId = 12,
        tanggal = "2026-11-09",
        status = "TUNAI",
        details = listOf(
            NewInvoiceOutletDetail(produkId = 3, batchId = 31, qty = 2, harga = 50000.0),
        ),
    )

    private class FakeSyncQueueDao : SyncQueueDao {
        val inserted = mutableListOf<SyncQueueEntity>()
        var retriedId: String? = null
        var retriedOwner: String? = null
        var deletedId: String? = null
        var deletedOwner: String? = null
        var observeList = emptyList<SyncQueueEntity>()

        override suspend fun insert(item: SyncQueueEntity) { inserted.add(item) }
        override suspend fun delete(item: SyncQueueEntity) {}
        override suspend fun delete(id: String, owner: String) {
            deletedId = id
            deletedOwner = owner
        }
        override suspend fun nextPending(owner: String): SyncQueueEntity? = null
        override suspend fun markFailed(id: String, error: String) {}
        override suspend fun retry(id: String, owner: String) {
            retriedId = id
            retriedOwner = owner
        }
        override fun observe(owner: String, kind: String): Flow<List<SyncQueueEntity>> = flowOf(observeList)
        override fun observeCount(owner: String): Flow<Int> = flowOf(0)
        override fun observePendingCount(owner: String): Flow<Int> = flowOf(0)
        override fun observeFailedCount(owner: String): Flow<Int> = flowOf(0)
    }

    private class DummyContext : ContextWrapper(null)

    private class FakeSessionManager(val username: String?) : SessionManager(context = DummyContext()) {
        override val session: Flow<UserSession?> = flowOf(
            username?.let {
                UserSession(username = it, employeeName = "Tester", roleName = "Sales", permissions = setOf("invoice:write"))
            },
        )
    }

    private class FakeSyncScheduler : SyncScheduler(context = DummyContext()) {
        var scheduledCount = 0
        override fun schedule(policy: androidx.work.ExistingWorkPolicy) {
            scheduledCount++
        }
    }

    private class FakeInvoiceOutletApi : InvoiceOutletApi {
        var throwIoException = false
        var httpErrorCode: Int? = null
        var lastSentIdempotencyKey: String? = null

        var outletsToReturn = listOf(InvoiceOutletMasterDto(id = 8, name = "Toko Mubarok"))
        var productsToReturn = listOf(InvoiceProdukDto(idProduk = 3, namaProduk = "Jenang", barcode = "123", satuan = "Pcs", status = "AKTIF"))
        var batchesToReturn = listOf(InvoiceBatchDto(idBatch = 31, idProduk = 3, kodeBatch = "B1", expiredDate = "2027-12-31", stok = 100))
        var planPagesToReturn = mutableMapOf<Int, com.mhyddnn.mubarokappmobile.feature.plan.data.PlanPageDto>()

        override suspend fun getInvoices(page: Int, limit: Int, search: String?): Response<ApiResponse<InvoiceOutletPageDto>> =
            Response.success(ApiResponse(data = InvoiceOutletPageDto()))

        override suspend fun getInvoice(id: Int): Response<ApiResponse<InvoiceOutletDto>> =
            Response.success(ApiResponse(data = sampleInvoiceDto(id)))

        override suspend fun createInvoice(idempotencyKey: String, body: CreateInvoiceOutletRequest): Response<ApiResponse<InvoiceOutletDto>> {
            lastSentIdempotencyKey = idempotencyKey
            if (throwIoException) throw IOException("Network error")
            httpErrorCode?.let { code ->
                val errorResponseBody = """{"success":false,"message":"Validation error"}"""
                    .toResponseBody("application/json".toMediaType())
                return Response.error(code, errorResponseBody)
            }
            return Response.success(ApiResponse(data = sampleInvoiceDto(101)))
        }

        override suspend fun getOutlets(): Response<ApiResponse<List<InvoiceOutletMasterDto>>> {
            if (throwIoException) throw IOException("Network error")
            return Response.success(ApiResponse(data = outletsToReturn))
        }

        override suspend fun getProducts(): Response<ApiResponse<List<InvoiceProdukDto>>> {
            if (throwIoException) throw IOException("Network error")
            return Response.success(ApiResponse(data = productsToReturn))
        }

        override suspend fun getPlans(page: Int, limit: Int): Response<ApiResponse<com.mhyddnn.mubarokappmobile.feature.plan.data.PlanPageDto>> {
            if (throwIoException) throw IOException("Network error")
            val defaultDto = com.mhyddnn.mubarokappmobile.feature.plan.data.PlanPageDto(
                items = listOf(samplePlanDto(12)),
                meta = com.mhyddnn.mubarokappmobile.core.network.Meta(page = 1, limit = limit, total = 1, totalPages = 1),
            )
            val pageDto = planPagesToReturn[page] ?: defaultDto
            return Response.success(ApiResponse(data = pageDto))
        }

        override suspend fun getBatches(): Response<ApiResponse<List<InvoiceBatchDto>>> {
            if (throwIoException) throw IOException("Network error")
            return Response.success(ApiResponse(data = batchesToReturn))
        }

        var stokSalesCallCount = 0
        var lastStokSalesIdRencana: Int? = null
        var lastStokSalesKondisi: String? = null
        var stokSalesPagesToReturn = mutableMapOf<Int, StokSalesPageDto>()

        override suspend fun getStokSales(idRencana: Int?, kondisi: String, page: Int, limit: Int): Response<ApiResponse<StokSalesPageDto>> {
            stokSalesCallCount++
            lastStokSalesIdRencana = idRencana
            lastStokSalesKondisi = kondisi
            if (throwIoException) throw IOException("Network error")
            httpErrorCode?.let { code ->
                val errorResponseBody = """{"success":false,"message":"Server Error"}"""
                    .toResponseBody("application/json".toMediaType())
                return Response.error(code, errorResponseBody)
            }
            val defaultPage = StokSalesPageDto(
                items = listOf(
                    StokSalesDto(
                        idStokSales = 1,
                        idRencana = idRencana ?: 12,
                        idBatch = 31,
                        kondisi = kondisi,
                        stok = 50,
                        batch = StokSalesBatchDto(
                            idBatch = 31,
                            kodeBatch = "B1",
                            expiredDate = "2027-12-31",
                            produk = InvoiceProdukDto(3, "Jenang", "123", "Pcs", "AKTIF"),
                        ),
                    ),
                ),
                meta = com.mhyddnn.mubarokappmobile.core.network.Meta(page = 1, limit = limit, total = 1, totalPages = 1),
            )
            val pageDto = stokSalesPagesToReturn[page] ?: defaultPage
            return Response.success(ApiResponse(data = pageDto))
        }

        override suspend fun getPembayaranInvoices(page: Int, limit: Int): Response<ApiResponse<List<PembayaranInvoiceDto>>> =
            Response.success(ApiResponse(data = emptyList()))

        override suspend fun createPembayaranInvoice(idempotencyKey: String, body: CreatePembayaranInvoiceRequest): Response<ApiResponse<PembayaranInvoiceDto>> =
            Response.success(ApiResponse(data = PembayaranInvoiceDto(1, 101, "2026-11-09", "100000.00", "TUNAI")))
    }

    private class FakeInvoiceOutletDao : InvoiceOutletDao {
        val masterEntities = mutableMapOf<String, InvoiceOutletMasterEntity>()
        val invoiceEntities = mutableMapOf<String, InvoiceOutletEntity>()

        override suspend fun getAll(owner: String): List<InvoiceOutletEntity> =
            invoiceEntities.values.filter { it.owner == owner }.sortedBy { it.position }

        override suspend fun getById(owner: String, id: Int): InvoiceOutletEntity? =
            invoiceEntities["$owner-$id"]

        override suspend fun upsertAll(items: List<InvoiceOutletEntity>) {
            items.forEach { upsert(it) }
        }

        override suspend fun upsert(item: InvoiceOutletEntity) {
            invoiceEntities["${item.owner}-${item.id}"] = item
        }

        override suspend fun clear(owner: String) {
            invoiceEntities.entries.removeIf { it.value.owner == owner }
        }

        override suspend fun getMaster(owner: String): InvoiceOutletMasterEntity? = masterEntities[owner]
        override suspend fun upsertMaster(item: InvoiceOutletMasterEntity) {
            masterEntities[item.owner] = item
        }
    }

    private companion object {
        fun samplePlanDto(id: Int) = com.mhyddnn.mubarokappmobile.feature.plan.data.PlanDto(
            idRencana = id,
            tanggal = "2026-11-09",
            status = "DISETUJUI",
            detailRencana = listOf(
                com.mhyddnn.mubarokappmobile.feature.plan.data.PlanRouteDto(idDetailRencana = 1, idOutlet = 8, urutan = 1),
            ),
        )

        fun sampleInvoiceDto(id: Int) = InvoiceOutletDto(
            idInvoice = id,
            idOutlet = 8,
            idRencana = 12,
            tanggal = "2026-11-09T00:00:00.000Z",
            total = "100000.00",
            status = "DRAFT",
            jenisTransaksi = "TUNAI",
            outlet = InvoiceOutletRelationDto(8, 1, "Toko Mubarok", "Jl. Raya", "081"),
            rencanaKanvas = InvoiceRencanaDto(12, 3, 5, 1, "2026-11-09", "DISETUJUI"),
            detailInvoice = listOf(
                InvoiceDetailDto(
                    idDetailInvoice = 501, idInvoice = id, idProduk = 3, idBatch = 31,
                    qty = 2, harga = "50000.00", subtotal = "100000.00",
                    produk = InvoiceProdukDto(3, "Jenang", "123", "Pcs", "AKTIF"),
                    batch = InvoiceBatchDto(31, 3, "B1", "2027-12-31", 100),
                ),
            ),
        )
    }
}
