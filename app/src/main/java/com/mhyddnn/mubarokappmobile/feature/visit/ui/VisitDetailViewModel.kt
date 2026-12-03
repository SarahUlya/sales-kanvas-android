package com.mhyddnn.mubarokappmobile.feature.visit.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.mhyddnn.mubarokappmobile.core.common.Result
import com.mhyddnn.mubarokappmobile.feature.salescanvas.SalesCanvasRoutes
import com.mhyddnn.mubarokappmobile.feature.visit.domain.PendingVisitStatus
import com.mhyddnn.mubarokappmobile.feature.visit.domain.Visit
import com.mhyddnn.mubarokappmobile.feature.visit.domain.VisitRepository
import com.mhyddnn.mubarokappmobile.feature.visit.domain.deliveredVisitStatuses
import com.mhyddnn.mubarokappmobile.feature.visit.domain.withDelivered
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class VisitDetailUiState(
    val isLoading: Boolean = true,
    val visit: Visit? = null,
    val errorMessage: String? = null,
    /** Terisi bila detail dari cache HP karena server tak terjangkau. */
    val offlineMessage: String? = null,
    /** Perubahan status visit ini yang belum diterima server, terbaru dulu. */
    val pending: List<PendingVisitStatus> = emptyList(),
)

/** Tampilkan cache dulu (instan & offline), lalu perbarui dari server bila bisa. */
@HiltViewModel
class VisitDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: VisitRepository,
) : ViewModel() {

    private val visitId = savedStateHandle.toRoute<SalesCanvasRoutes.VisitDetail>().id

    private val _uiState = MutableStateFlow(VisitDetailUiState())
    val uiState: StateFlow<VisitDetailUiState> = _uiState.asStateFlow()

    init {
        load()
        repository.pendingStatuses
            .onEach { all ->
                val list = all.filter { p -> p.visitId == visitId }
                val delivered = deliveredVisitStatuses(before = _uiState.value.pending, after = list)
                _uiState.update { it.copy(pending = list, visit = it.visit?.withDelivered(delivered)) }
                if (delivered.isNotEmpty()) load()
            }
            .launchIn(viewModelScope)
    }

    fun load() {
        viewModelScope.launch {
            val cached = if (_uiState.value.visit == null) repository.cachedVisit(visitId) else null
            _uiState.update {
                val visit = it.visit ?: cached
                it.copy(isLoading = visit == null, visit = visit, errorMessage = null)
            }
            when (val result = repository.getVisit(visitId)) {
                is Result.Success -> _uiState.update {
                    it.copy(isLoading = false, visit = result.data, offlineMessage = null)
                }
                is Result.Error -> _uiState.update {
                    if (it.visit != null) it.copy(isLoading = false, offlineMessage = result.message)
                    else it.copy(isLoading = false, errorMessage = result.message)
                }
                Result.Loading -> Unit
            }
        }
    }

    fun updateStatus(status: String) {
        viewModelScope.launch { repository.updateStatus(visitId, status) }
    }

    fun retryPending(id: String) {
        viewModelScope.launch { repository.retryPending(id) }
    }

    fun discardPending(id: String) {
        viewModelScope.launch { repository.discardPending(id) }
    }
}
