package com.mhyddnn.mubarokappmobile.feature.visit.data

import android.content.ContextWrapper
import com.mhyddnn.mubarokappmobile.core.datastore.SessionManager
import com.mhyddnn.mubarokappmobile.core.datastore.UserSession
import com.mhyddnn.mubarokappmobile.core.network.ApiResponse
import com.mhyddnn.mubarokappmobile.core.sync.SyncQueueDao
import com.mhyddnn.mubarokappmobile.core.sync.SyncQueueEntity
import com.mhyddnn.mubarokappmobile.core.sync.SyncScheduler
import com.mhyddnn.mubarokappmobile.feature.visit.domain.VisitStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import retrofit2.Response

class VisitSyncTest {

    @Test
    fun toPendingVisitStatus_mapsPendingStatusCorrectly() {
        val entity = SyncQueueEntity(
            id = "uuid-1",
            owner = "tester",
            kind = "visit-status",
            path = "visit/5/update-status",
            body = """{"status":"SELESAI"}""",
            status = SyncQueueEntity.STATUS_PENDING,
            error = null,
        )

        val pendingStatus = entity.toPendingVisitStatus()

        assertEquals("uuid-1", pendingStatus.id)
        assertEquals(5, pendingStatus.visitId)
        assertEquals("SELESAI", pendingStatus.status)
        assertNull(pendingStatus.failedMessage)
    }

    @Test
    fun toPendingVisitStatus_mapsFailedStatusWithErrorCorrectly() {
        val errorMsg = "Validation failed: status: Invalid option: expected one of \"DIRENCANAKAN\"|\"SELESAI\"|\"BATAL\""
        val entity = SyncQueueEntity(
            id = "uuid-2",
            owner = "tester",
            kind = "visit-status",
            path = "visit/5/update-status",
            body = """{"status":"DISETUJUI"}""",
            status = SyncQueueEntity.STATUS_FAILED,
            error = errorMsg,
        )

        val pendingStatus = entity.toPendingVisitStatus()

        assertEquals("uuid-2", pendingStatus.id)
        assertEquals(5, pendingStatus.visitId)
        assertEquals("DISETUJUI", pendingStatus.status)
        assertEquals(errorMsg, pendingStatus.failedMessage)
    }

    @Test
    fun toPendingVisitStatus_mapsFailedStatusWithoutErrorCorrectly() {
        val entity = SyncQueueEntity(
            id = "uuid-3",
            owner = "tester",
            kind = "visit-status",
            path = "visit/5/update-status",
            body = """{"status":"SELESAI"}""",
            status = SyncQueueEntity.STATUS_FAILED,
            error = null,
        )

        val pendingStatus = entity.toPendingVisitStatus()

        assertEquals("uuid-3", pendingStatus.id)
        assertEquals(5, pendingStatus.visitId)
        assertEquals("SELESAI", pendingStatus.status)
        assertNull(pendingStatus.failedMessage)
    }

    @Test
    fun updateStatus_rejectsDISETUJUI_withoutInsertingQueueEntity() = runBlocking {
        val fakeQueueDao = FakeSyncQueueDao()
        val fakeSessionManager = FakeSessionManager()
        val fakeScheduler = FakeSyncScheduler()

        val repository = VisitRepositoryImpl(
            api = FakeVisitApi(),
            dao = FakeVisitDao(),
            syncQueueDao = fakeQueueDao,
            sessionManager = fakeSessionManager,
            syncScheduler = fakeScheduler,
        )

        try {
            repository.updateStatus(visitId = 5, status = "DISETUJUI")
            fail("Seharusnya melemparkan IllegalArgumentException untuk status 'DISETUJUI'")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message?.contains("DISETUJUI") == true)
        }

        assertTrue("Antrean tidak boleh bertambah ketika status invalid", fakeQueueDao.inserted.isEmpty())
        assertEquals(0, fakeScheduler.scheduledCount)
    }

    @Test
    fun updateStatus_acceptsAllThreeValidVisitStatuses() = runBlocking {
        val fakeQueueDao = FakeSyncQueueDao()
        val fakeSessionManager = FakeSessionManager()
        val fakeScheduler = FakeSyncScheduler()

        val repository = VisitRepositoryImpl(
            api = FakeVisitApi(),
            dao = FakeVisitDao(),
            syncQueueDao = fakeQueueDao,
            sessionManager = fakeSessionManager,
            syncScheduler = fakeScheduler,
        )

        val validStatuses = listOf(
            VisitStatus.DIRENCANAKAN,
            VisitStatus.SELESAI,
            VisitStatus.CANCELLED,
        )

        for (status in validStatuses) {
            repository.updateStatus(visitId = 10, status = status)
        }

        assertEquals(3, fakeQueueDao.inserted.size)
        assertEquals(3, fakeScheduler.scheduledCount)
    }

    private class FakeSyncQueueDao : SyncQueueDao {
        val inserted = mutableListOf<SyncQueueEntity>()
        override suspend fun insert(item: SyncQueueEntity) { inserted.add(item) }
        override suspend fun delete(item: SyncQueueEntity) {}
        override suspend fun delete(id: String, owner: String) {}
        override suspend fun nextPending(owner: String): SyncQueueEntity? = null
        override suspend fun markFailed(id: String, error: String) {}
        override suspend fun retry(id: String, owner: String) {}
        override fun observe(owner: String, kind: String): Flow<List<SyncQueueEntity>> = flowOf(emptyList())
        override fun observeCount(owner: String): Flow<Int> = flowOf(0)
        override fun observePendingCount(owner: String): Flow<Int> = flowOf(0)
        override fun observeFailedCount(owner: String): Flow<Int> = flowOf(0)
    }

    private class DummyContext : ContextWrapper(null)

    private class FakeSessionManager : SessionManager(context = DummyContext()) {
        override val session: Flow<UserSession?> = flowOf(
            UserSession(username = "tester", employeeName = "Tester", roleName = "Sales", permissions = setOf("visit:write")),
        )
    }

    private class FakeSyncScheduler : SyncScheduler(context = DummyContext()) {
        var scheduledCount = 0
        override fun schedule(policy: androidx.work.ExistingWorkPolicy) {
            scheduledCount++
        }
    }

    private class FakeVisitApi : VisitApi {
        override suspend fun getVisits(page: Int, limit: Int): Response<ApiResponse<VisitPageDto>> =
            Response.success(ApiResponse(data = VisitPageDto()))

        override suspend fun getVisit(id: Int): Response<ApiResponse<VisitDto>> =
            Response.success(ApiResponse(data = VisitDto()))

        override suspend fun getOutlets(): Response<ApiResponse<List<VisitOptionDto>>> =
            Response.success(ApiResponse(data = emptyList()))

        override suspend fun createVisit(idempotencyKey: String, body: CreateVisitRequest): Response<ApiResponse<VisitDto>> =
            Response.success(ApiResponse(data = VisitDto()))

        override suspend fun updateVisitStatus(id: Int, body: UpdateVisitStatusRequest): Response<ApiResponse<VisitDto>> =
            Response.success(ApiResponse(data = VisitDto()))
    }

    private class FakeVisitDao : VisitDao {
        override suspend fun all(owner: String): List<VisitEntity> = emptyList()
        override suspend fun get(owner: String, id: Int): VisitEntity? = null
        override suspend fun upsert(items: List<VisitEntity>) {}
        override suspend fun clear(owner: String) {}
        override suspend fun master(owner: String): VisitMasterEntity? = null
        override suspend fun upsertMaster(item: VisitMasterEntity) {}
    }
}
