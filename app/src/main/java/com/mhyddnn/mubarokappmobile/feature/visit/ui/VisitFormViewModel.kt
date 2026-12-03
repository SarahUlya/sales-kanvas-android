package com.mhyddnn.mubarokappmobile.feature.visit.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mhyddnn.mubarokappmobile.core.common.Formatters
import com.mhyddnn.mubarokappmobile.core.common.Result
import com.mhyddnn.mubarokappmobile.feature.visit.domain.CreateVisitOutcome
import com.mhyddnn.mubarokappmobile.feature.visit.domain.NewVisit
import com.mhyddnn.mubarokappmobile.feature.visit.domain.VisitMasterData
import com.mhyddnn.mubarokappmobile.feature.visit.domain.VisitRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class VisitFormUiState(
    val isLoading: Boolean = true,
    val loadError: String? = null,
    val master: VisitMasterData? = null,
    val outletId: Int? = null,
    val tanggal: String = Formatters.toApiDate(LocalDate.now()),
    val catatan: String = "",
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val fieldErrors: Map<String, String> = emptyMap(),
    val createdId: Int? = null,
    val queued: Boolean = false,
)

private const val REQUIRED = "Wajib diisi"

internal fun VisitFormUiState.toNewVisit(): Pair<NewVisit?, Map<String, String>> {
    val errors = buildMap {
        if (outletId == null) put("id_outlet", REQUIRED)
        if (tanggal.isBlank()) put("tanggal", REQUIRED)
    }

    if (errors.isNotEmpty()) return null to errors

    return NewVisit(
        outletId = outletId!!,
        tanggal = tanggal,
        catatan = catatan.trim().ifBlank { null },
    ) to emptyMap()
}

@HiltViewModel
class VisitFormViewModel @Inject constructor(
    private val repository: VisitRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(VisitFormUiState())
    val uiState: StateFlow<VisitFormUiState> = _uiState.asStateFlow()

    init {
        loadMaster()
    }

    fun loadMaster() {
        _uiState.update {
            it.copy(isLoading = it.master == null, loadError = null)
        }

        viewModelScope.launch {
            if (_uiState.value.master == null) {
                repository.cachedMasterData()?.let { cached ->
                    _uiState.update {
                        it.copy(isLoading = false, master = cached)
                    }
                }
            }

            when (val result = repository.getMasterData()) {
                is Result.Success -> _uiState.update {
                    it.copy(isLoading = false, master = result.data)
                }

                is Result.Error -> _uiState.update {
                    it.copy(isLoading = false, loadError = result.message)
                }

                Result.Loading -> Unit
            }
        }
    }

    fun edit(transform: (VisitFormUiState) -> VisitFormUiState) {
        _uiState.update(transform)
    }

    fun submit() {
        val state = _uiState.value
        if (state.isSaving) return

        val (visit, errors) = state.toNewVisit()

        if (visit == null) {
            _uiState.update {
                it.copy(
                    fieldErrors = errors,
                    errorMessage = "Lengkapi isian yang ditandai.",
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                isSaving = true,
                fieldErrors = emptyMap(),
                errorMessage = null,
            )
        }

        viewModelScope.launch {
            when (val result = repository.createVisit(visit)) {
                is Result.Success -> _uiState.update {
                    when (val outcome = result.data) {
                        is CreateVisitOutcome.Created -> it.copy(
                            isSaving = false,
                            createdId = outcome.visit.id,
                        )

                        CreateVisitOutcome.Queued -> it.copy(
                            queued = true,
                        )
                    }
                }

                is Result.Error -> _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = result.message,
                        fieldErrors = result.fieldErrors.orEmpty(),
                    )
                }

                Result.Loading -> Unit
            }
        }
    }
}

