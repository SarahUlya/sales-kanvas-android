package com.mhyddnn.mubarokappmobile.feature.visit.domain

import com.mhyddnn.mubarokappmobile.core.common.Page
import com.mhyddnn.mubarokappmobile.core.common.Result
import kotlinx.coroutines.flow.Flow

interface VisitRepository {
    /** Satu halaman daftar. Sukses → cache lokal ikut diperbarui. */
    suspend fun getVisits(page: Int = 1, limit: Int = 10): Result<Page<Visit>>
    suspend fun cachedVisits(): List<Visit>
    suspend fun cachedVisit(id: Int): Visit?
    suspend fun getVisit(id: Int): Result<Visit>
    /** Offline → salinan terakhir di HP ([VisitMasterData.offlineMessage]). */
    suspend fun getMasterData(): Result<VisitMasterData>
    /** Salinan master di HP tanpa ke server; form menampilkannya dulu agar tidak menunggu timeout. */
    suspend fun cachedMasterData(): VisitMasterData?
    /** Online dulu (Error = ditolak server); gagal sementara → [CreateVisitOutcome.Queued]. */
    suspend fun createVisit(visit: NewVisit): Result<CreateVisitOutcome>
    /** Selalu lewat antrean sinkron, juga saat online. */
    suspend fun updateStatus(visitId: Int, status: String)
    /** Kunjungan baru yang belum diterima server, terbaru dulu. */
    val pendingVisits: Flow<List<PendingVisit>>
    /** Perubahan status visit yang belum diterima server, terbaru dulu. */
    val pendingStatuses: Flow<List<PendingVisitStatus>>
    suspend fun retryPending(id: String)
    suspend fun discardPending(id: String)
}
