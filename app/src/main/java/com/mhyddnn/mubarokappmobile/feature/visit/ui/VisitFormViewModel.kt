import com.mhyddnn.mubarokappmobile.core.common.Formatters
import com.mhyddnn.mubarokappmobile.feature.visit.domain.NewVisit
import com.mhyddnn.mubarokappmobile.feature.visit.domain.VisitMasterData
import java.time.LocalDate

data class VisitFormUiState(
    val isLoading: Boolean = true,
    val loadError: String? = null,
    val master: VisitMasterData? = null,
    val storeName: String = "",
    val visitDate: String = Formatters.toApiDate(LocalDate.now()),
    val marketAreaId: Int? = null,
    val note: String = "",
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    /** Kunci = path field BE (mis. `market_area_id`); dari validasi lokal maupun server. */
    val fieldErrors: Map<String, String> = emptyMap(),
    /** Terisi setelah server menerima → layar pindah ke detail. */
    val createdId: Int? = null,
    /** true = tanpa sinyal, masuk antrean → kembali ke daftar. */
    val queued: Boolean = false,
)

private const val REQUIRED = "Wajib diisi"

internal fun VisitFormUiState.toNewVisit(): Pair<NewVisit?, Map<String, String>> {
    val errors = buildMap {
        if (storeName.isBlank()) put("store_name", REQUIRED)
        if (visitDate.isBlank()) put("visit_date", REQUIRED)
        if (marketAreaId == null) put("market_area_id", REQUIRED)
    }
    if (errors.isNotEmpty()) return null to errors
    return NewVisit(storeName.trim(), visitDate, marketAreaId!!, note.trim().ifBlank { null }) to emptyMap()
}

// loadMaster() & submit(): salin dari PlanFormViewModel, ganti getMasterData/cachedMasterData milik
// VisitRepository, toNewPlan → toNewVisit, createPlan → createVisit, outcome.plan.id → outcome.visit.id.