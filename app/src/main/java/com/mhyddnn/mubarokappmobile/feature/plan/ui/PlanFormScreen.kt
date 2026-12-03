package com.mhyddnn.mubarokappmobile.feature.plan.ui

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mhyddnn.mubarokappmobile.core.designsystem.AppDatePickerField
import com.mhyddnn.mubarokappmobile.core.designsystem.AppDropdown
import com.mhyddnn.mubarokappmobile.core.designsystem.AppIcon
import com.mhyddnn.mubarokappmobile.core.designsystem.AppIconButton
import com.mhyddnn.mubarokappmobile.core.designsystem.AppPrimaryButton
import com.mhyddnn.mubarokappmobile.core.designsystem.AppScaffold
import com.mhyddnn.mubarokappmobile.core.designsystem.AppTextButton
import com.mhyddnn.mubarokappmobile.core.designsystem.ErrorView
import com.mhyddnn.mubarokappmobile.core.designsystem.LoadingView
import com.mhyddnn.mubarokappmobile.core.designsystem.NoticeBanner
import com.mhyddnn.mubarokappmobile.core.designsystem.QuantityInputField
import com.mhyddnn.mubarokappmobile.core.designsystem.SectionCard
import com.mhyddnn.mubarokappmobile.core.designsystem.StatusTone
import com.mhyddnn.mubarokappmobile.feature.plan.domain.PlanMasterData
import com.mhyddnn.mubarokappmobile.feature.plan.domain.PlanOption
import com.mhyddnn.mubarokappmobile.ui.theme.AppTheme
import com.mhyddnn.mubarokappmobile.ui.theme.MubarokAppTheme

/**
 * Form tambah plan. [onCreated] (id plan dari server) dan [onQueued] (tersimpan di antrean).
 */
@Composable
fun PlanFormScreen(
    onCreated: (Int) -> Unit,
    onQueued: () -> Unit,
    onBack: () -> Unit,
    viewModel: PlanFormViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.createdPlanId) { state.createdPlanId?.let(onCreated) }
    LaunchedEffect(state.queued) { if (state.queued) onQueued() }

    AppScaffold(title = "Tambah Plan", onBack = onBack) {
        val contentModifier = Modifier
            .fillMaxSize()
            .background(AppTheme.colors.background)
        val master = state.master
        when {
            state.isLoading -> LoadingView(contentModifier)
            master == null -> ErrorView(
                message = state.loadError ?: "Gagal memuat data",
                modifier = contentModifier,
                onRetry = viewModel::loadMaster,
            )
            else -> PlanFormContent(
                state = state,
                master = master,
                onEdit = viewModel::edit,
                onSubmit = viewModel::submit,
                modifier = contentModifier,
            )
        }
    }
}

@Composable
private fun PlanFormContent(
    state: PlanFormUiState,
    master: PlanMasterData,
    onEdit: ((PlanFormUiState) -> PlanFormUiState) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val err = state.fieldErrors
    fun List<PlanOption>.find(id: Int?) = firstOrNull { it.id == id }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        master.offlineMessage?.let { reason ->
            NoticeBanner(
                text = "Pilihan dari data tersimpan di HP. Plan dikirim otomatis saat ada sinyal. $reason",
                tone = StatusTone.Warning,
            )
        }
        state.errorMessage?.let { NoticeBanner(text = it, tone = StatusTone.Danger) }

        SectionCard(title = "Data plan") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppDropdown(
                    label = "Karyawan / Sales",
                    items = master.employees,
                    selected = master.employees.find(state.employeeId),
                    onSelected = { o -> onEdit { it.copy(employeeId = o.id) } },
                    itemLabel = PlanOption::label,
                    errorText = err["id_karyawan"],
                )
                AppDropdown(
                    label = "Wilayah / Market Area",
                    items = master.marketAreas,
                    selected = master.marketAreas.find(state.marketAreaId),
                    onSelected = { o -> onEdit { it.copy(marketAreaId = o.id) } },
                    itemLabel = PlanOption::label,
                    errorText = err["id_wilayah"],
                )
                AppDropdown(
                    label = "Kendaraan",
                    items = master.vehicles,
                    selected = master.vehicles.find(state.vehicleId),
                    onSelected = { o -> onEdit { it.copy(vehicleId = o.id) } },
                    itemLabel = PlanOption::label,
                    errorText = err["id_kendaraan"],
                )
                AppDatePickerField(
                    label = "Tanggal",
                    value = state.tanggal,
                    onValueChange = { v -> onEdit { it.copy(tanggal = v) } },
                    errorText = err["tanggal"],
                )
            }
        }

        RowsSection(
            title = "Rute Outlet",
            addText = "Tambah outlet",
            rows = state.routes,
            onAdd = { onEdit { it.copy(routes = it.routes + RouteRow(order = it.routes.size + 1)) } },
            onRemove = { i -> onEdit { it.copy(routes = it.routes.without(i)) } },
        ) { i, row ->
            val set: (RouteRow) -> Unit = { r -> onEdit { it.copy(routes = it.routes.with(i, r)) } }
            AppDropdown(
                label = "Outlet",
                items = master.outlets,
                selected = master.outlets.find(row.outletId),
                onSelected = { set(row.copy(outletId = it.id)) },
                itemLabel = PlanOption::label,
                errorText = err["detailRencana.$i.id_outlet"],
            )
            QuantityInputField(
                label = "Urutan",
                value = row.order,
                onValueChange = { set(row.copy(order = it)) },
                errorText = err["detailRencana.$i.urutan"],
            )
        }

        AppPrimaryButton(
            text = "Simpan plan",
            onClick = onSubmit,
            loading = state.isSaving,
            enabled = !state.isSaving,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** Kartu berisi baris dinamis (tambah/hapus). */
@Composable
private fun <T> RowsSection(
    title: String,
    addText: String,
    rows: List<T>,
    onAdd: () -> Unit,
    onRemove: (Int) -> Unit,
    rowContent: @Composable (Int, T) -> Unit,
) {
    SectionCard(title = title) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            rows.forEachIndexed { i, row ->
                Row(verticalAlignment = Alignment.Top) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowContent(i, row)
                    }
                    AppIconButton(onClick = { onRemove(i) }) {
                        AppIcon(Icons.Default.Delete, contentDescription = "Hapus", tint = AppTheme.colors.error)
                    }
                }
            }
            AppTextButton(text = "+ $addText", onClick = onAdd)
        }
    }
}

private fun <T> List<T>.with(index: Int, item: T): List<T> = toMutableList().also { it[index] = item }

private fun <T> List<T>.without(index: Int): List<T> = filterIndexed { i, _ -> i != index }

@Preview(name = "Terang", heightDp = 900)
@Preview(name = "Gelap", heightDp = 900, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun PlanFormPreview() {
    val master = PlanMasterData(
        marketAreas = listOf(PlanOption(1, "Area Kota")),
        vehicles = listOf(PlanOption(1, "B 1234 XY")),
        employees = listOf(PlanOption(1, "Budi")),
        outlets = listOf(PlanOption(1, "Toko Maju Jaya")),
        offlineMessage = "Gagal terhubung ke server.",
    )
    MubarokAppTheme {
        AppScaffold(title = "Tambah Plan", onBack = {}) {
            PlanFormContent(
                state = PlanFormUiState(
                    isLoading = false,
                    master = master,
                    employeeId = 1,
                    marketAreaId = 1,
                    vehicleId = 1,
                    fieldErrors = mapOf("tanggal" to "Wajib diisi", "id_kendaraan" to "Wajib diisi"),
                ),
                master = master,
                onEdit = {},
                onSubmit = {},
                modifier = Modifier
                    .fillMaxSize()
                    .background(AppTheme.colors.background),
            )
        }
    }
}
