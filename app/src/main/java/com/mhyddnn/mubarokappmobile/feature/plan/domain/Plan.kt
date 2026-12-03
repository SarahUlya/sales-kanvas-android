package com.mhyddnn.mubarokappmobile.feature.plan.domain

data class Plan(
    val id: Int,
    val date: String?,
    val status: String,
    val employee: String?,
    val vehicle: String?,
    val marketArea: String?,
    val outlets: List<PlanOutlet>,
)

data class PlanOutlet(
    val id: Int?,
    val name: String,
    val address: String?,
    val phone: String?,
    val order: Int?,
)

/** Pilihan dropdown dari data master. */
data class PlanOption(val id: Int, val label: String)

data class PlanMasterData(
    val marketAreas: List<PlanOption>,
    val vehicles: List<PlanOption>,
    val employees: List<PlanOption>,
    val outlets: List<PlanOption>,
    /** Terisi bila diambil dari HP karena server tak terjangkau (alasannya). */
    val offlineMessage: String? = null,
)

/** Hasil simpan plan baru. */
sealed interface CreatePlanOutcome {
    /** Diterima server langsung. */
    data class Created(val plan: Plan) : CreatePlanOutcome

    /** Tidak ada sinyal → masuk antrean, dikirim otomatis (lihat [PendingPlan]). */
    data object Queued : CreatePlanOutcome
}

/** Plan baru yang dibuat di HP tapi belum diterima server — belum punya id & invoice. */
data class PendingPlan(
    /** Id antrean sinkron (= Idempotency-Key). */
    val id: String,
    val departDate: String,
    val marketArea: String?,
    val vehicle: String?,
    val note: String?,
    /** null = menunggu sinyal; terisi = ditolak server. */
    val failedMessage: String?,
)

data class NewPlan(
    val employeeId: Int,
    val vehicleId: Int,
    val wilayahId: Int,
    val tanggal: String,
    val routes: List<NewPlanRoute>,
)

data class NewPlanRoute(
    val outletId: Int,
    val order: Int,
)

/** Perubahan status yang dibuat di HP tapi belum diterima server. */
data class PendingPlanStatus(
    val id: String,
    val planId: Int,
    val status: String,
    /** null = menunggu sinyal; terisi = ditolak server. */
    val failedMessage: String?,
)

object PlanStatus {
    const val DRAFT = "DRAFT"
    const val APPROVED = "DISETUJUI"
    const val LOADING = "LOADING"
    const val COMPLETE = "KOMPLIT"
    const val CANCELLED = "BATAL"

    /** Hanya DRAFT, DISETUJUI, dan BATAL yang diizinkan BE untuk transisi status Plan lewat update-status. */
    val selectable = listOf(DRAFT, APPROVED, CANCELLED)
}

fun Plan.displayStatus(pending: List<PendingPlanStatus>): String =
    pending.firstOrNull { it.planId == id && it.failedMessage == null }?.status ?: status

fun deliveredStatuses(before: List<PendingPlanStatus>, after: List<PendingPlanStatus>): List<PendingPlanStatus> =
    before.filter { p -> p.failedMessage == null && after.none { it.id == p.id } }

fun Plan.withDelivered(delivered: List<PendingPlanStatus>): Plan =
    delivered.firstOrNull { it.planId == id }?.let { copy(status = it.status) } ?: this
