package com.mhyddnn.mubarokappmobile.feature.invoice_outlet.data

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
import com.mhyddnn.mubarokappmobile.feature.invoice_outlet.domain.*
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import java.util.UUID
import javax.inject.Inject

private const val KIND_INVOICE_OUTLET_CREATE = "invoice-outlet-create"

class InvoiceOutletRepoImpl @Inject constructor(
    private val api: InvoiceOutletApi,
    private val dao: InvoiceOutletDao,
    private val syncQueueDao: SyncQueueDao,
    private val sessionManager: SessionManager,
    private val syncScheduler: SyncScheduler,
) : InvoiceOutletRepository {

    private val gson = Gson()

    /** Username aktif; null = belum login. */
    private suspend fun owner(): String? =
        sessionManager.session.first()?.username

    private fun InvoiceOutletEntity.toDomain(): InvoiceOutlet =
        gson.fromJson(json, InvoiceOutletDto::class.java).toDomain()

    override suspend fun getInvoices(
        page: Int,
        limit: Int,
    ): Result<Page<InvoiceOutlet>> {
        val response = safeApiCall {
            api.getInvoices(page, limit)
        }

        val owner = owner()

        if (response is Result.Success && owner != null) {
            val entities = response.data.items.orEmpty().mapIndexed { index, dto ->
                InvoiceOutletEntity(
                    owner = owner,
                    id = dto.idInvoice,
                    position = (page - 1) * limit + index,
                    json = gson.toJson(dto),
                )
            }

            if (page == 1) {
                dao.replaceAll(owner, entities)
            } else {
                dao.upsertAll(entities)
            }
        }

        return response.map { pageDto ->
            pageDto.toPage().mapItems(InvoiceOutletDto::toDomain)
        }
    }

    override suspend fun cachedInvoices(): List<InvoiceOutlet> =
        owner()?.let { username ->
            dao.getAll(username).map { it.toDomain() }
        }.orEmpty()

    override suspend fun cachedInvoice(id: Int): InvoiceOutlet? =
        owner()?.let { username ->
            dao.getById(username, id)?.toDomain()
        }

    override suspend fun getInvoice(id: Int): Result<InvoiceOutlet> {
        val result = safeApiCall {
            api.getInvoice(id)
        }

        val owner = owner()

        if (result is Result.Success && owner != null) {
            dao.getById(owner, id)?.let { cached ->
                dao.upsert(
                    cached.copy(json = gson.toJson(result.data))
                )
            }
        }

        return result.map(InvoiceOutletDto::toDomain)
    }

    override suspend fun createInvoice(
        invoice: NewInvoiceOutlet,
    ): Result<CreateInvoiceOutletOutcome> {
        val owner = owner() ?: return Result.Error("Belum login")
        val request = invoice.toRequest()
        val key = UUID.randomUUID().toString()

        val result = safeApiCall {
            api.createInvoice(key, request)
        }

        if (result !is Result.Error || !result.isTransient()) {
            return result.map { dto -> CreateInvoiceOutletOutcome.Created(dto.toDomain()) }
        }

        syncQueueDao.insert(
            SyncQueueEntity(
                id = key,
                owner = owner,
                kind = KIND_INVOICE_OUTLET_CREATE,
                path = "invoice",
                body = gson.toJson(request),
            ),
        )
        syncScheduler.schedule()

        return Result.Success(CreateInvoiceOutletOutcome.Queued)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override val pendingInvoices: Flow<List<PendingInvoiceOutlet>> =
        sessionManager.session.flatMapLatest { session ->
            if (session == null) {
                flowOf(emptyList())
            } else {
                syncQueueDao.observe(session.username, KIND_INVOICE_OUTLET_CREATE).map { items ->
                    items.map { it.toPendingInvoiceOutlet() }
                }
            }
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
