package com.mhyddnn.mubarokappmobile.feature.plan.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mhyddnn.mubarokappmobile.core.common.Formatters
import com.mhyddnn.mubarokappmobile.core.common.Result
import com.mhyddnn.mubarokappmobile.feature.plan.domain.CreatePlanOutcome
import com.mhyddnn.mubarokappmobile.feature.plan.domain.NewPlan
import com.mhyddnn.mubarokappmobile.feature.plan.domain.NewPlanRoute
import com.mhyddnn.mubarokappmobile.feature.plan.domain.PlanMasterData
import com.mhyddnn.mubarokappmobile.feature.plan.domain.PlanRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class RouteRow(val outletId: Int? = null, val order: Int = 1)

data class PlanFormUiState(
    val isLoading: Boolean = true,
    val loadError: String? = null,
    val master: PlanMasterData? = null,
    val employeeId: Int? = null,
    val vehicleId: Int? = null,
    val marketAreaId: Int? = null,
    val tanggal: String = Formatters.toApiDate(LocalDate.now()),
    val routes: List<RouteRow> = listOf(RouteRow()),
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    /** Kunci = path field BE (`id_karyawan`, `id_kendaraan`, `id_wilayah`, `tanggal`, `detailRencana.0.id_outlet`, dll.). */
    val fieldErrors: Map<String, String> = emptyMap(),
    /** Terisi setelah server menerima → layar pindah ke detail. */
    val createdPlanId: Int? = null,
    /** true = tanpa sinyal, plan masuk antrean → layar kembali ke daftar (plan tampil "Belum terkirim"). */
    val queued: Boolean = false,
)

private const val REQUIRED = "Wajib diisi"

internal fun PlanFormUiState.toNewPlan(): Pair<NewPlan?, Map<String, String>> {
    val errors = buildMap {
        if (employeeId == null) put("id_karyawan", REQUIRED)
        if (vehicleId == null) put("id_kendaraan", REQUIRED)
        if (marketAreaId == null) put("id_wilayah", REQUIRED)
        if (tanggal.isBlank()) put("tanggal", REQUIRED)
        routes.forEachIndexed { i, r ->
            if (r.outletId == null) put("detailRencana.$i.id_outlet", REQUIRED)
            if (r.order <= 0) put("detailRencana.$i.urutan", "Harus > 0")
        }
    }
    if (errors.isNotEmpty()) return null to errors
    return NewPlan(
        employeeId = employeeId!!,
        vehicleId = vehicleId!!,
        wilayahId = marketAreaId!!,
        tanggal = tanggal,
        routes = routes.map { NewPlanRoute(it.outletId!!, it.order) },
    ) to emptyMap()
}

@HiltViewModel
class PlanFormViewModel @Inject constructor(
    private val repository: PlanRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PlanFormUiState())
    val uiState: StateFlow<PlanFormUiState> = _uiState.asStateFlow()

    init {
        loadMaster()
    }

    fun loadMaster() {
        _uiState.update { it.copy(isLoading = it.master == null, loadError = null) }
        viewModelScope.launch {
            if (_uiState.value.master == null) {
                repository.cachedMasterData()?.let { cached ->
                    _uiState.update { it.copy(isLoading = false, master = cached) }
                }
            }
            when (val result = repository.getMasterData()) {
                is Result.Success -> _uiState.update { it.copy(isLoading = false, master = result.data) }
                is Result.Error -> _uiState.update { it.copy(isLoading = false, loadError = result.message) }
                Result.Loading -> Unit
            }
        }
    }

    fun edit(transform: (PlanFormUiState) -> PlanFormUiState) = _uiState.update(transform)

    fun submit() {
        val state = _uiState.value
        if (state.isSaving) return
        val (plan, errors) = state.toNewPlan()
        if (plan == null) {
            _uiState.update { it.copy(fieldErrors = errors, errorMessage = "Lengkapi isian yang ditandai.") }
            return
        }
        _uiState.update { it.copy(isSaving = true, fieldErrors = emptyMap(), errorMessage = null) }
        viewModelScope.launch {
            when (val result = repository.createPlan(plan)) {
                is Result.Success -> _uiState.update {
                    when (val outcome = result.data) {
                        is CreatePlanOutcome.Created -> it.copy(isSaving = false, createdPlanId = outcome.plan.id)
                        CreatePlanOutcome.Queued -> it.copy(queued = true)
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
