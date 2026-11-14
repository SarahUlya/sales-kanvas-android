package com.mhyddnn.mubarokappmobile.feature.visit.domain

data class Visit(
    val id: Int,
    val storeName: String,
    /** "yyyy-MM-dd". */
    val visitDate: String,
    /** DIRENCANAKAN, SELESAI, BATAL. */
    val status: String,
    val note: String?,
    val marketArea: String?,
)

data class VisitOption(val id: Int, val label: String)

data class VisitMasterData(
    val marketAreas: List<VisitOption>,
    /** Terisi bila diambil dari HP karena server tak terjangkau (alasannya). */
    val offlineMessage: String? = null,
)

data class NewVisit(
    val storeName: String,
    val visitDate: String,
    val marketAreaId: Int,
    val note: String?,
)

/** Kunjungan yang dibuat di HP tapi belum diterima server — belum punya id. */
data class PendingVisit(
    /** Id antrean sinkron (= Idempotency-Key). */
    val id: String,
    val storeName: String,
    val visitDate: String,
    /** null = menunggu sinyal; terisi = ditolak server. */
    val failedMessage: String?,
)

sealed interface CreateVisitOutcome {
    data class Created(val visit: Visit) : CreateVisitOutcome
    data object Queued : CreateVisitOutcome
}