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
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.*
import java.util.UUID
import javax.inject.Inject

private const val KIND_INVOICE_OUTLET_CREATE = "invoice-outlet-create"
private const val KIND_PEMBAYARAN_INVOICE_CREATE = "pembayaran-invoice-create"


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
            val existing = dao.getById(owner, id)
            val entity = InvoiceOutletEntity(
                owner = owner,
                id = id,
                position = existing?.position ?: Int.MAX_VALUE,
                json = gson.toJson(result.data),
            )
            dao.upsert(entity)
        }

        return result.map(InvoiceOutletDto::toDomain)
    }

    override suspend fun createInvoice(
        invoice: NewInvoiceOutlet,
    ): Result<CreateInvoiceOutletOutcome> {
        val owner = owner() ?: return Result.Error("Belum login")
        val request = invoice.toRequest()

        val pendingItems = syncQueueDao.observe(owner, KIND_INVOICE_OUTLET_CREATE).first()
        val hasDuplicate = pendingItems.any { item ->
            val existingReq = runCatching {
                gson.fromJson(item.body, CreateInvoiceOutletRequest::class.java)
            }.getOrNull()
            existingReq != null && existingReq.idRencana == invoice.rencanaId && existingReq.idOutlet == invoice.outletId
        }

        if (hasDuplicate) {
            return Result.Error("Invoice untuk outlet ini pada rencana tersebut sudah ada dalam antrean sinkronisasi. Harap selesaikan atau hapus antrean sebelumnya terlebih dahulu.")
        }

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

    override suspend fun getMasterData(): Result<InvoiceOutletMasterData> {
        val owner = owner()
        val fresh = fetchMasterData()

        if (fresh is Result.Success) {
            owner?.let {
                dao.upsertMaster(InvoiceOutletMasterEntity(it, gson.toJson(fresh.data)))
            }

            return Result.Success(fresh.data.toDomain())
        }

        val error = fresh as Result.Error

        val cached = owner?.let { dao.getMaster(it) }
            ?: return error.copy(
                message = "${error.message} Buka form ini sekali saat online agar bisa dipakai offline.",
            )

        return Result.Success(
            gson.fromJson(cached.json, InvoiceOutletMasterCacheDto::class.java)
                .toDomain(error.message),
        )
    }

    override suspend fun cachedMasterData(): InvoiceOutletMasterData? = owner()
        ?.let { dao.getMaster(it) }
        ?.let { gson.fromJson(it.json, InvoiceOutletMasterCacheDto::class.java).toDomain() }

    private suspend fun fetchAllPlans(): Result<List<com.mhyddnn.mubarokappmobile.feature.plan.data.PlanDto>> {
        val allPlans = mutableListOf<com.mhyddnn.mubarokappmobile.feature.plan.data.PlanDto>()
        var currentPage = 1
        var totalPages = 1

        while (currentPage <= totalPages) {
            val response = safeApiCall { api.getPlans(page = currentPage, limit = 100) }
            if (response is Result.Error) {
                return response
            }
            if (response is Result.Success) {
                val pageData = response.data
                val items = pageData.items.orEmpty()
                allPlans.addAll(items)
                totalPages = pageData.meta?.totalPages ?: 1
                if (items.isEmpty() || currentPage >= totalPages) {
                    break
                }
                currentPage++
            }
        }
        return Result.Success(allPlans)
    }

    private suspend fun fetchMasterData(): Result<InvoiceOutletMasterCacheDto> = coroutineScope {
        val outletsDeferred = async { safeApiCall { api.getOutlets() } }
        val productsDeferred = async { safeApiCall { api.getProducts() } }
        val batchesDeferred = async { safeApiCall { api.getBatches() } }
        val plansDeferred = async { fetchAllPlans() }

        val outletsResult = outletsDeferred.await()
        if (outletsResult is Result.Error) return@coroutineScope outletsResult

        val productsResult = productsDeferred.await()
        if (productsResult is Result.Error) return@coroutineScope productsResult

        val batchesResult = batchesDeferred.await()
        if (batchesResult is Result.Error) return@coroutineScope batchesResult

        val plansResult = plansDeferred.await()
        if (plansResult is Result.Error) return@coroutineScope plansResult

        val outlets = (outletsResult as Result.Success).data
        val products = (productsResult as Result.Success).data
        val batches = (batchesResult as Result.Success).data
        val plans = (plansResult as Result.Success).data

        Result.Success(
            InvoiceOutletMasterCacheDto(
                outlets = outlets,
                plans = plans,
                products = products,
                batches = batches,
            ),
        )
    }

    override suspend fun getStokSales(idRencana: Int): Result<List<InvoiceStokSales>> {
        if (idRencana <= 0) {
            return Result.Error("ID Rencana tidak valid")
        }

        val allStokSales = mutableListOf<InvoiceStokSales>()
        var currentPage = 1
        var totalPages = 1

        while (currentPage <= totalPages) {
            val response = safeApiCall {
                api.getStokSales(
                    idRencana = idRencana,
                    kondisi = "NORMAL",
                    page = currentPage,
                    limit = 100,
                )
            }
            if (response is Result.Error) {
                return response
            }
            if (response is Result.Success) {
                val pageData = response.data
                val rawItems = pageData.items.orEmpty()
                val items = rawItems
                    .filter { it.idRencana == idRencana }
                    .map { it.toDomain() }
                allStokSales.addAll(items)
                totalPages = pageData.meta?.totalPages ?: 1
                if (rawItems.isEmpty() || currentPage >= totalPages) {
                    break
                }
                currentPage++
            }
        }
        return Result.Success(allStokSales)
    }

    override suspend fun getPembayaranInvoices(): Result<List<PembayaranInvoice>> {
        val response = safeApiCall { api.getPembayaranInvoices() }
        return response.map { list -> list.map { it.toDomain() } }
    }

    override suspend fun createPembayaran(
        pembayaran: NewPembayaranInvoice,
    ): Result<CreatePembayaranInvoiceOutcome> {
        val owner = owner() ?: return Result.Error("Belum login")
        val request = pembayaran.toRequest()
        val key = UUID.randomUUID().toString()

        val result = safeApiCall {
            api.createPembayaranInvoice(key, request)
        }

        if (result !is Result.Error || !result.isTransient()) {
            return result.map { dto -> CreatePembayaranInvoiceOutcome.Created(dto.toDomain()) }
        }

        syncQueueDao.insert(
            SyncQueueEntity(
                id = key,
                owner = owner,
                kind = KIND_PEMBAYARAN_INVOICE_CREATE,
                path = "pembayaran-invoice",
                body = gson.toJson(request),
            ),
        )
        syncScheduler.schedule()

        return Result.Success(CreatePembayaranInvoiceOutcome.Queued)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override val pendingPembayaran: Flow<List<PendingPembayaranInvoice>> =
        sessionManager.session.flatMapLatest { session ->
            if (session == null) {
                flowOf(emptyList())
            } else {
                syncQueueDao.observe(session.username, KIND_PEMBAYARAN_INVOICE_CREATE).map { items ->
                    items.map { it.toPendingPembayaran() }
                }
            }
        }

    override suspend fun retryPembayaranPending(id: String) {
        val owner = owner() ?: return
        syncQueueDao.retry(id, owner)
        syncScheduler.schedule()
    }

    override suspend fun discardPembayaranPending(id: String) {
        val owner = owner() ?: return
        syncQueueDao.delete(id, owner)
    }
}
