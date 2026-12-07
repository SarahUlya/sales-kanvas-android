package com.mhyddnn.mubarokappmobile.feature.invoice_outlet.data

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
    fun pendingInvoices_mapsQueueItemsWhenLoggedIn_andReturnsEmptyListWhenLoggedOut() = runBlocking {
        val request = CreateInvoiceOutletRequest(
            idOutlet = 8,
            idRencana = 12,
            tanggal = "2026-11-09",
            status = "DRAFT",
            jenisTransaksi = "TUNAI",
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

    private fun sampleNewInvoice() = NewInvoiceOutlet(
        outletId = 8,
        rencanaId = 12,
        tanggal = "2026-11-09",
        status = "DRAFT",
        jenisTransaksi = "TUNAI",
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
    }

    private class FakeInvoiceOutletDao : InvoiceOutletDao {
        override suspend fun getAll(owner: String): List<InvoiceOutletEntity> = emptyList()
        override suspend fun getById(owner: String, id: Int): InvoiceOutletEntity? = null
        override suspend fun upsertAll(items: List<InvoiceOutletEntity>) {}
        override suspend fun upsert(item: InvoiceOutletEntity) {}
        override suspend fun clear(owner: String) {}
    }

    private companion object {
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
