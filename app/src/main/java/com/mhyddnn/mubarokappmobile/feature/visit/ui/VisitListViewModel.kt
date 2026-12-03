package com.mhyddnn.mubarokappmobile.feature.visit.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mhyddnn.mubarokappmobile.core.common.Result
import com.mhyddnn.mubarokappmobile.feature.visit.domain.PendingVisit
import com.mhyddnn.mubarokappmobile.feature.visit.domain.PendingVisitStatus
import com.mhyddnn.mubarokappmobile.feature.visit.domain.Visit
import com.mhyddnn.mubarokappmobile.feature.visit.domain.VisitRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class VisitListUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isAppending: Boolean = false,
    val visits: List<Visit> = emptyList(),
    val page: Int = 0,
    val totalPages: Int = 1,
    val errorMessage: String? = null,
    /** Terisi bila daftar diambil dari cache HP karena server tak terjangkau (alasannya). */
    val offlineMessage: String? = null,
    /** Kunjungan baru yang belum diterima server. */
    val pendingVisits: List<PendingVisit> = emptyList(),
    /** Antrean perubahan status (offline) untuk visit yang sudah ada. */
    val pending: List<PendingVisitStatus> = emptyList(),
) {
    val canLoadMore: Boolean get() = page in 1 until totalPages
}

/**
 * Daftar ber-pagination: load · refresh · loadMore, fallback cache saat offline.
 *
 * - [load]: muatan pertama (spinner penuh). [refresh]: tarik-untuk-muat-ulang. [loadMore]: halaman
 *   berikutnya, dipicu `PaginationEffect` saat scroll mendekati akhir. Masing-masing dijaga flag
 *   agar tidak berjalan dobel.
 * - Gagal di halaman 1 → tampilkan cache HP + [VisitListUiState.offlineMessage]; gagal di halaman
 *   berikutnya → daftar dibiarkan, coba lagi saat scroll.
 * - Mengamati antrean sinkron (visit baru) dan memuat ulang begitu ada yang diterima server.
 */
@HiltViewModel
class VisitListViewModel @Inject constructor(
    private val repository: VisitRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(VisitListUiState())
    val uiState: StateFlow<VisitListUiState> = _uiState.asStateFlow()

    init {
        load()
        repository.pendingVisits
            .onEach { list ->
                // Antrean berkurang = visit diterima server (atau dibuang) -> muat ulang agar visit
                // aslinya muncul di daftar server.
                val synced = list.size < _uiState.value.pendingVisits.size
                _uiState.update { it.copy(pendingVisits = list) }
                if (synced) refresh()
            }
            .launchIn(viewModelScope)
        repository.pendingStatuses
            .onEach { pending ->
                _uiState.update { it.copy(pending = pending) }
            }
            .launchIn(viewModelScope)
    }

    fun retryPending(id: String) {
        viewModelScope.launch { repository.retryPending(id) }
    }

    fun discardPending(id: String) {
        viewModelScope.launch { repository.discardPending(id) }
    }

    fun load() {
        if (_uiState.value.isLoading) return
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        viewModelScope.launch {
            val cached = repository.cachedVisits()
            if (cached.isNotEmpty() && _uiState.value.visits.isEmpty()) {
                _uiState.update { it.copy(isLoading = false, isRefreshing = true, visits = cached) }
            }
            fetch(page = 1, replace = true)
        }
    }

    fun refresh() {
        if (_uiState.value.isRefreshing) return
        _uiState.update { it.copy(isRefreshing = true, errorMessage = null) }
        viewModelScope.launch { fetch(page = 1, replace = true) }
    }

    fun loadMore() {
        val s = _uiState.value
        if (s.isLoading || s.isRefreshing || s.isAppending || !s.canLoadMore) return
        _uiState.update { it.copy(isAppending = true) }
        viewModelScope.launch { fetch(page = s.page + 1, replace = false) }
    }

    private suspend fun fetch(page: Int, replace: Boolean) {
        when (val result = repository.getVisits(page = page)) {
            is Result.Success -> _uiState.update { state ->
                val data = result.data
                state.copy(
                    isLoading = false,
                    isRefreshing = false,
                    isAppending = false,
                    visits = if (replace) data.items else state.visits + data.items,
                    page = data.page,
                    totalPages = data.totalPages,
                    errorMessage = null,
                    offlineMessage = null,
                )
            }
            is Result.Error -> {
                val cached = if (replace) repository.cachedVisits() else emptyList()
                _uiState.update { state ->
                    if (cached.isNotEmpty()) {
                        state.copy(
                            isLoading = false,
                            isRefreshing = false,
                            visits = cached,
                            page = 1,
                            totalPages = 1,
                            errorMessage = null,
                            offlineMessage = result.message,
                        )
                    } else {
                        state.copy(
                            isLoading = false,
                            isRefreshing = false,
                            isAppending = false,
                            errorMessage = if (replace && state.visits.isEmpty()) result.message
                            else state.errorMessage,
                        )
                    }
                }
            }
            Result.Loading -> Unit
        }
    }
}
