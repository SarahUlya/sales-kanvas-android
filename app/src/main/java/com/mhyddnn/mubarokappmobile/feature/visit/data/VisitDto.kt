package com.mhyddnn.mubarokappmobile.feature.visit.data

import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import com.mhyddnn.mubarokappmobile.core.common.Page
import com.mhyddnn.mubarokappmobile.core.network.Meta
import com.mhyddnn.mubarokappmobile.core.sync.SyncQueueEntity
import com.mhyddnn.mubarokappmobile.feature.visit.domain.*

data class VisitPageDto(
    val items: List<VisitDto>? = null,
    val meta: Meta? = null,
)

data class VisitDto(
    @SerializedName(value = "id_visit", alternate = ["id"])
    val id: Int = 0,

    @SerializedName("id_outlet")
    val outletId: Int = 0,

    @SerializedName("tanggal", alternate = ["visit_date"])
    val tanggal: String? = null,

    val status: String? = null,

    @SerializedName("catatan", alternate = ["note"])
    val catatan: String? = null,

    val outlet: VisitOutletDto? = null,

    // Kompatibilitas cache lama.
    @SerializedName("store_name")
    val legacyStoreName: String? = null,

    @SerializedName("marketArea")
    val legacyMarketArea: VisitOptionDto? = null,
)

data class VisitOutletDto(
    @SerializedName("id_outlet")
    val id: Int = 0,

    @SerializedName("nama_outlet")
    val namaOutlet: String? = null,

    val wilayahKanvas: VisitWilayahDto? = null,
)

data class VisitWilayahDto(
    @SerializedName("nama_wilayah")
    val namaWilayah: String? = null,
)

data class VisitOptionDto(
    @SerializedName(value = "id_outlet", alternate = ["id"])
    val id: Int = 0,

    @SerializedName(value = "nama_outlet", alternate = ["name"])
    val namaOutlet: String? = null,

    val wilayahKanvas: VisitWilayahDto? = null,
)

data class VisitMasterCacheDto(
    val outlets: List<VisitOptionDto>? = null,

    // Kompatibilitas cache master lama.
    val marketAreas: List<VisitOptionDto>? = null,
)

data class CreateVisitRequest(
    @SerializedName("id_outlet")
    val outletId: Int,

    val tanggal: String,
    val catatan: String? = null,
)

data class UpdateVisitStatusRequest(
    val status: String,
)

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
    outletId = outletId,
    outletName = outlet?.namaOutlet ?: legacyStoreName.orEmpty(),
    wilayahName = outlet?.wilayahKanvas?.namaWilayah
        ?: legacyMarketArea?.namaOutlet,
    tanggal = tanggal?.take(10).orEmpty(),
    status = status.orEmpty(),
    catatan = catatan,
)

fun VisitMasterCacheDto.toDomain(
    offlineMessage: String? = null,
) = VisitMasterData(
    outlets = (outlets ?: marketAreas.orEmpty()).map {
        VisitOption(
            id = it.id,
            label = it.namaOutlet ?: "#${it.id}",
            wilayahName = it.wilayahKanvas?.namaWilayah,
        )
    },
    offlineMessage = offlineMessage,
)

fun NewVisit.toRequest() = CreateVisitRequest(
    outletId = outletId,
    tanggal = tanggal,
    catatan = catatan,
)

private val gson = Gson()

private data class LegacyCreateVisitRequest(
    @SerializedName("store_name")
    val storeName: String? = null,

    @SerializedName("visit_date")
    val visitDate: String? = null,

    @SerializedName("market_area_id")
    val marketAreaId: Int? = null,
)

fun SyncQueueEntity.toPendingVisit(): PendingVisit {
    val json = gson.fromJson(body, com.google.gson.JsonObject::class.java)

    val isLegacy = json.has("store_name")

    val outletName = if (isLegacy) {
        gson.fromJson(body, LegacyCreateVisitRequest::class.java)
            .storeName.orEmpty()
    } else {
        val outletId = json.get("id_outlet")?.asInt
        outletId?.let { "Outlet #$it" } ?: "Outlet"
    }

    val tanggal = if (isLegacy) {
        gson.fromJson(body, LegacyCreateVisitRequest::class.java)
            .visitDate.orEmpty()
    } else {
        json.get("tanggal")?.takeUnless { it.isJsonNull }
            ?.asString.orEmpty()
    }

    return PendingVisit(
        id = id,
        outletName = outletName,
        tanggal = tanggal,
        failedMessage = error.takeIf {
            this.status == SyncQueueEntity.STATUS_FAILED
        },
    )
}

fun SyncQueueEntity.toPendingVisitStatus(): PendingVisitStatus = PendingVisitStatus(
    id = id,
    visitId = path.removePrefix("visit/").removeSuffix("/update-status").toIntOrNull() ?: 0,
    status = gson.fromJson(body, UpdateVisitStatusRequest::class.java).status,
    failedMessage = error.takeIf { this.status == SyncQueueEntity.STATUS_FAILED },
)