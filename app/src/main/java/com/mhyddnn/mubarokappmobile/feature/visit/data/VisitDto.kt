package com.mhyddnn.mubarokappmobile.feature.visit.data

import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import com.mhyddnn.mubarokappmobile.core.common.Page
import com.mhyddnn.mubarokappmobile.core.network.Meta
import com.mhyddnn.mubarokappmobile.core.sync.SyncQueueEntity
import com.mhyddnn.mubarokappmobile.feature.visit.domain.*

data class VisitPageDto(val items: List<VisitDto>? = null, val meta: Meta? = null)

// Field nullable + default: respons BE yang kurang field tidak membuat crash.
data class VisitDto(
    val id: Int,
    @SerializedName("store_name") val storeName: String? = null,
    /** DateTime dari BE, mis. "2026-11-12T00:00:00.000Z". */
    @SerializedName("visit_date") val visitDate: String? = null,
    val status: String? = null,
    val note: String? = null,
    val marketArea: VisitOptionDto? = null,
)

/** Satu baris master (market area): `{ id, name }`. */
data class VisitOptionDto(val id: Int, val name: String? = null)

/** Isi `visit_master_cache.json`: respons mentah endpoint master. */
data class VisitMasterCacheDto(val marketAreas: List<VisitOptionDto>? = null)

/** Body `POST /visit`. Skema BE `strict`: jangan tambah field yang tidak dikenal BE. */
data class CreateVisitRequest(
    @SerializedName("store_name") val storeName: String,
    @SerializedName("visit_date") val visitDate: String,
    @SerializedName("market_area_id") val marketAreaId: Int,
    val note: String? = null,
)

/** Body `PATCH /visit/:id/update-status` (lewat antrean). */
data class UpdateVisitStatusRequest(val status: String)

fun VisitPageDto.toPage(): Page<VisitDto> {
    val list = items.orEmpty()
    return Page(
        items = list,
        page = meta?.page ?: 1,
        limit = meta?.limit ?: list.size,
        total = meta?.total ?: list.size,
        totalPages = meta?.totalPages ?: 1,
    )
}

fun VisitDto.toDomain(): Visit = Visit(
    id = id,
    storeName = storeName.orEmpty(),
    visitDate = visitDate?.take(10).orEmpty(), // "yyyy-MM-dd"; format tampil di UI lewat Formatters
    status = status.orEmpty(),
    note = note,
    marketArea = marketArea?.name,
)

fun VisitMasterCacheDto.toDomain(offlineMessage: String? = null) = VisitMasterData(
    marketAreas = marketAreas.orEmpty().map { VisitOption(it.id, it.name ?: "#${it.id}") },
    offlineMessage = offlineMessage,
)

fun NewVisit.toRequest() = CreateVisitRequest(storeName, visitDate, marketAreaId, note)

private val gson = Gson()

/** Item antrean sinkron `POST visit` → ringkasan "Belum terkirim" di daftar. */
fun SyncQueueEntity.toPendingVisit(): PendingVisit {
    val req = gson.fromJson(body, CreateVisitRequest::class.java)
    return PendingVisit(
        id = id,
        storeName = req.storeName,
        visitDate = req.visitDate,
        failedMessage = error.takeIf { status == SyncQueueEntity.STATUS_FAILED },
    )
}