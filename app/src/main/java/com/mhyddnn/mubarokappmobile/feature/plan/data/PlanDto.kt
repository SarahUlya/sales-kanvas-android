package com.mhyddnn.mubarokappmobile.feature.plan.data

import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import com.mhyddnn.mubarokappmobile.core.common.Page
import com.mhyddnn.mubarokappmobile.core.network.Meta
import com.mhyddnn.mubarokappmobile.core.sync.SyncQueueEntity
import com.mhyddnn.mubarokappmobile.feature.plan.domain.NewPlan
import com.mhyddnn.mubarokappmobile.feature.plan.domain.PendingPlan
import com.mhyddnn.mubarokappmobile.feature.plan.domain.PendingPlanStatus
import com.mhyddnn.mubarokappmobile.feature.plan.domain.Plan
import com.mhyddnn.mubarokappmobile.feature.plan.domain.PlanMasterData
import com.mhyddnn.mubarokappmobile.feature.plan.domain.PlanOption
import com.mhyddnn.mubarokappmobile.feature.plan.domain.PlanOutlet

data class PlanPageDto(
    val items: List<PlanDto>? = null,
    val meta: Meta? = null,
)

data class PlanDto(
    @SerializedName(value = "id_rencana", alternate = ["id"])
    val idRencana: Int,

    val tanggal: String? = null,
    val status: String? = null,

    val karyawan: PlanEmployeeDto? = null,
    val kendaraan: PlanVehicleDto? = null,
    val wilayahKanvas: PlanRegionDto? = null,

    val detailRencana: List<PlanRouteDto>? = null,
)

data class PlanEmployeeDto(
    val nama: String? = null,
)

data class PlanVehicleDto(
    @SerializedName("nomor_plat")
    val nomorPlat: String? = null,
    val jenis: String? = null,
)

data class PlanRegionDto(
    @SerializedName("nama_wilayah")
    val namaWilayah: String? = null,
)

data class PlanRouteDto(
    @SerializedName("id_detail_rencana")
    val idDetailRencana: Int? = null,
    @SerializedName("id_outlet")
    val idOutlet: Int? = null,
    val urutan: Int? = null,
    val outlet: PlanOutletDto? = null,
)

data class PlanOutletDto(
    @SerializedName("nama_outlet")
    val namaOutlet: String? = null,
    val alamat: String? = null,
    @SerializedName("no_hp")
    val noHp: String? = null,
)

/** Satu record master (market area, kendaraan, karyawan, outlet); field lain diabaikan. */
data class MasterOptionDto(
    @SerializedName(value = "id", alternate = ["id_karyawan", "id_kendaraan", "id_wilayah", "id_outlet"])
    val id: Int = 0,

    @SerializedName(value = "name", alternate = ["nama", "nama_outlet", "nama_wilayah"])
    val name: String? = null,

    val code: String? = null,

    @SerializedName(value = "nopol", alternate = ["nomor_plat"])
    val nopol: String? = null,
)

fun MasterOptionDto.toOption(): PlanOption =
    PlanOption(id, listOfNotNull(code, name, nopol).joinToString(" · ").ifBlank { "#$id" })

/** Isi `master_data_cache.json`: respons mentah endpoint master. */
data class PlanMasterCacheDto(
    val marketAreas: List<MasterOptionDto>? = null,
    val vehicles: List<MasterOptionDto>? = null,
    val employees: List<MasterOptionDto>? = null,
    val outlets: List<MasterOptionDto>? = null,
)

fun PlanMasterCacheDto.toDomain(offlineMessage: String? = null): PlanMasterData = PlanMasterData(
    marketAreas = marketAreas.orEmpty().map(MasterOptionDto::toOption),
    vehicles = vehicles.orEmpty().map(MasterOptionDto::toOption),
    employees = employees.orEmpty().map(MasterOptionDto::toOption),
    outlets = outlets.orEmpty().map(MasterOptionDto::toOption),
    offlineMessage = offlineMessage,
)

/** Body `POST /plan`. Skema BE `strict`: id_karyawan, id_kendaraan, id_wilayah, tanggal, detailRencana. */
data class CreatePlanRequest(
    @SerializedName("id_karyawan") val employeeId: Int,
    @SerializedName("id_kendaraan") val vehicleId: Int,
    @SerializedName("id_wilayah") val wilayahId: Int,
    val tanggal: String,
    val detailRencana: List<DetailRencanaRequest>,
)

data class DetailRencanaRequest(
    @SerializedName("id_outlet") val outletId: Int,
    val urutan: Int,
)

fun NewPlan.toRequest(): CreatePlanRequest = CreatePlanRequest(
    employeeId = employeeId,
    vehicleId = vehicleId,
    wilayahId = wilayahId,
    tanggal = tanggal,
    detailRencana = routes.map { DetailRencanaRequest(it.outletId, it.order) },
)

/** Body `PATCH /plan/:id/update-status`. */
data class UpdatePlanStatusRequest(val status: String)

fun PlanPageDto.toPage(): Page<PlanDto> {
    val list = items.orEmpty()
    return Page(
        items = list,
        page = meta?.page ?: 1,
        limit = meta?.limit ?: list.size,
        total = meta?.total ?: list.size,
        totalPages = meta?.totalPages ?: 1,
    )
}

fun PlanDto.toDomain(): Plan = Plan(
    id = idRencana,
    date = tanggal,
    status = status ?: "DRAFT",
    employee = karyawan?.nama,
    vehicle = kendaraan?.let {
        listOfNotNull(it.nomorPlat, it.jenis)
            .joinToString(" · ")
            .ifBlank { null }
    },
    marketArea = wilayahKanvas?.namaWilayah,
    outlets = detailRencana.orEmpty()
        .sortedBy { it.urutan ?: Int.MAX_VALUE }
        .map { detail ->
            PlanOutlet(
                id = detail.idOutlet,
                name = detail.outlet?.namaOutlet ?: "-",
                address = detail.outlet?.alamat,
                phone = detail.outlet?.noHp,
                order = detail.urutan,
            )
        },
)

private val gson = Gson()

/** Antrean sinkron `POST plan` → ringkasan untuk daftar; label diambil dari [master] (null = tampil tanpa label). */
fun SyncQueueEntity.toPendingPlan(master: PlanMasterData?): PendingPlan {
    val req = gson.fromJson(body, CreatePlanRequest::class.java)
    return PendingPlan(
        id = id,
        departDate = req.tanggal,
        marketArea = master?.marketAreas?.firstOrNull { it.id == req.wilayahId }?.label,
        vehicle = master?.vehicles?.firstOrNull { it.id == req.vehicleId }?.label,
        note = null,
        failedMessage = error.takeIf { status == SyncQueueEntity.STATUS_FAILED },
    )
}

/**
 * Path antrean sinkron `plan/{id}/update-status` -> id plan-nya.
 */
fun SyncQueueEntity.toPendingPlanStatus(): PendingPlanStatus = PendingPlanStatus(
    id = id,
    planId = path.split('/')[1].toInt(),
    status = gson.fromJson(body, UpdatePlanStatusRequest::class.java).status,
    failedMessage = error.takeIf { status == SyncQueueEntity.STATUS_FAILED },
)
