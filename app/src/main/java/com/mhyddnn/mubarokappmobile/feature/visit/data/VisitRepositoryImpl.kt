package com.mhyddnn.mubarokappmobile.feature.visit.data

import com.google.gson.Gson
import com.mhyddnn.mubarokappmobile.core.common.Page
import com.mhyddnn.mubarokappmobile.core.common.Result
import com.mhyddnn.mubarokappmobile.core.common.map
import com.mhyddnn.mubarokappmobile.core.common.mapItems
import com.mhyddnn.mubarokappmobile.core.datastore.SessionManager
import com.mhyddnn.mubarokappmobile.core.network.safeApiCall
import com.mhyddnn.mubarokappmobile.core.sync.SyncQueueDao
import com.mhyddnn.mubarokappmobile.core.sync.SyncQueueEntity
import com.mhyddnn.mubarokappmobile.core.sync.SyncScheduler
import com.mhyddnn.mubarokappmobile.core.sync.isTransient
import com.mhyddnn.mubarokappmobile.feature.visit.domain.*
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import java.util.UUID
import javax.inject.Inject

// Unik di seluruh app: dipakai syncQueueDao.observe() untuk memisahkan antrean tiap fitur.
private const val KIND_VISIT_CREATE = "visit-create"
private const val KIND_VISIT_STATUS = "visit-status"

class VisitRepositoryImpl @Inject constructor(
    private val api: VisitApi,
    private val dao: VisitDao,
    private val syncQueueDao: SyncQueueDao,
    private val sessionManager: SessionManager,
    private val syncScheduler: SyncScheduler,
) : VisitRepository {

    private val gson = Gson()

    /** Username aktif; null = belum login (cache tidak ditulis/dibaca). */
    private suspend fun owner(): String? = sessionManager.session.first()?.username

    private fun VisitEntity.toDomain(): Visit = gson.fromJson(json, VisitDto::class.java).toDomain()

    override suspend fun getVisits(
        page: Int,
        limit: Int,
    ): Result<Page<Visit>> {
        val response = safeApiCall {
            api.getVisits(page, limit)
        }

        val owner = owner()

        if (response is Result.Success && owner != null) {
            val entities = response.data.items.orEmpty().mapIndexed { i, dto ->
                VisitEntity(
                    owner,
                    dto.id,
                    position = (page - 1) * limit + i,
                    json = gson.toJson(dto),
                )
            }

            if (page == 1) {
                dao.replace(owner, entities)
            } else {
                dao.upsert(entities)
            }
        }

        return response.map { dto ->
            dto.toPage().mapItems(VisitDto::toDomain)
        }
    }

    override suspend fun cachedVisits(): List<Visit> =
        owner()?.let { dao.all(it).map { e -> e.toDomain() } }.orEmpty()

    override suspend fun cachedVisit(id: Int): Visit? =
        owner()?.let { dao.get(it, id)?.toDomain() }

    override suspend fun getVisit(id: Int): Result<Visit> {
        val result = safeApiCall { api.getVisit(id) }
        val owner = owner()
        if (result is Result.Success && owner != null) {
            // Hanya perbarui yang sudah ada di cache, agar urutan daftar tidak berubah.
            dao.get(owner, id)?.let { dao.upsert(listOf(it.copy(json = gson.toJson(result.data)))) }
        }
        return result.map { it.toDomain() }
    }

    override suspend fun getMasterData(): Result<VisitMasterData> {
        val owner = owner()
        val fresh = safeApiCall { api.getOutlets() }.map { VisitMasterCacheDto(it) }
        if (fresh is Result.Success) {
            owner?.let { dao.upsertMaster(VisitMasterEntity(it, gson.toJson(fresh.data))) }
            return Result.Success(fresh.data.toDomain())
        }
        val error = fresh as Result.Error
        val cached = owner?.let { dao.master(it) }
            ?: return error.copy(message = "${error.message} Buka form ini sekali saat online agar bisa dipakai offline.")
        return Result.Success(gson.fromJson(cached.json, VisitMasterCacheDto::class.java).toDomain(error.message))
    }

    override suspend fun cachedMasterData(): VisitMasterData? = owner()
        ?.let { dao.master(it) }
        ?.let { gson.fromJson(it.json, VisitMasterCacheDto::class.java).toDomain() }

    override suspend fun createVisit(visit: NewVisit): Result<CreateVisitOutcome> {
        val owner = owner() ?: return Result.Error("Belum login")
        val request = visit.toRequest()
        // Key yang sama untuk online & antrean: bila server sempat menyimpan tapi balasan hilang,
        // kiriman ulang mengembalikan kunjungan yang sama, bukan kunjungan kedua.
        val key = UUID.randomUUID().toString()
        val result = safeApiCall { api.createVisit(key, request) }
        if (result !is Result.Error || !result.isTransient()) {
            return result.map { CreateVisitOutcome.Created(it.toDomain()) }
        }
        syncQueueDao.insert(
            SyncQueueEntity(id = key, owner = owner, kind = KIND_VISIT_CREATE, path = "visit", body = gson.toJson(request)),
        )
        syncScheduler.schedule()
        return Result.Success(CreateVisitOutcome.Queued)
    }

    /** Aman dikirim ulang tanpa Idempotency-Key: BE membalas sukses bila status sudah sama. */
    override suspend fun updateStatus(visitId: Int, status: String) {
        require(status in VisitStatus.selectable) {
            "Status '$status' tidak valid untuk Visit. Hanya status ${VisitStatus.selectable} yang diperbolehkan."
        }
        val owner = checkNotNull(owner()) { "Belum login" }
        syncQueueDao.insert(
            SyncQueueEntity(
                id = UUID.randomUUID().toString(),
                owner = owner,
                kind = KIND_VISIT_STATUS,
                path = "visit/$visitId/update-status",
                body = gson.toJson(UpdateVisitStatusRequest(status)),
                method = SyncQueueEntity.METHOD_PATCH,
            ),
        )
        syncScheduler.schedule()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override val pendingVisits: Flow<List<PendingVisit>> = sessionManager.session.flatMapLatest { s ->
        if (s == null) flowOf(emptyList())
        else syncQueueDao.observe(s.username, KIND_VISIT_CREATE).map { items -> items.map { it.toPendingVisit() } }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override val pendingStatuses: Flow<List<PendingVisitStatus>> = sessionManager.session.flatMapLatest { s ->
        if (s == null) flowOf(emptyList())
        else syncQueueDao.observe(s.username, KIND_VISIT_STATUS).map { items -> items.map { it.toPendingVisitStatus() } }
    }

    override suspend fun retryPending(id: String) {
        val owner = owner() ?: return
        syncQueueDao.retry(id, owner)
        syncScheduler.schedule()
    }

    override suspend fun discardPending(id: String) {
        val owner = owner() ?: return
        syncQueueDao.delete(id, owner)
    }
}
