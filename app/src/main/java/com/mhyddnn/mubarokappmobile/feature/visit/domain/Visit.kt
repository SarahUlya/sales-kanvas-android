package com.mhyddnn.mubarokappmobile.feature.visit.domain

data class Visit(
    val id: Int,
    val outletId: Int,
    val outletName: String,
    val wilayahName: String?,
    val tanggal: String,
    val status: String,
    val catatan: String?,
)

data class VisitOption(
    val id: Int,
    val label: String,
    val wilayahName: String? = null,
)

data class VisitMasterData(
    val outlets: List<VisitOption>,
    val offlineMessage: String? = null,
)

data class NewVisit(
    val outletId: Int,
    val tanggal: String,
    val catatan: String?,
)

data class PendingVisit(
    val id: String,
    val outletName: String,
    val tanggal: String,
    val failedMessage: String?,
)

data class PendingVisitStatus(
    val id: String,
    val visitId: Int,
    val status: String,
    /** null = menunggu sinyal; terisi = ditolak server. */
    val failedMessage: String?,
)

object VisitStatus {
    const val DIRENCANAKAN = "DIRENCANAKAN"
    const val SELESAI = "SELESAI"
    const val CANCELLED = "BATAL"

    val selectable = listOf(DIRENCANAKAN, SELESAI, CANCELLED)
}

fun Visit.displayStatus(pending: List<PendingVisitStatus>): String =
    pending.firstOrNull { it.visitId == id && it.failedMessage == null }?.status ?: status

fun deliveredVisitStatuses(before: List<PendingVisitStatus>, after: List<PendingVisitStatus>): List<PendingVisitStatus> =
    before.filter { p -> p.failedMessage == null && after.none { it.id == p.id } }

fun Visit.withDelivered(delivered: List<PendingVisitStatus>): Visit =
    delivered.firstOrNull { it.visitId == id }?.let { copy(status = it.status) } ?: this

sealed interface CreateVisitOutcome {
    data class Created(val visit: Visit) : CreateVisitOutcome
    data object Queued : CreateVisitOutcome
}
