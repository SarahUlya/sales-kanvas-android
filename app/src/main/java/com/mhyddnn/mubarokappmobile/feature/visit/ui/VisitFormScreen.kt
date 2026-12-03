package com.mhyddnn.mubarokappmobile.feature.visit.ui

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mhyddnn.mubarokappmobile.core.designsystem.AppDatePickerField
import com.mhyddnn.mubarokappmobile.core.designsystem.AppDropdown
import com.mhyddnn.mubarokappmobile.core.designsystem.AppPrimaryButton
import com.mhyddnn.mubarokappmobile.core.designsystem.AppScaffold
import com.mhyddnn.mubarokappmobile.core.designsystem.AppTextField
import com.mhyddnn.mubarokappmobile.core.designsystem.ErrorView
import com.mhyddnn.mubarokappmobile.core.designsystem.LoadingView
import com.mhyddnn.mubarokappmobile.core.designsystem.NoticeBanner
import com.mhyddnn.mubarokappmobile.core.designsystem.SectionCard
import com.mhyddnn.mubarokappmobile.core.designsystem.StatusTone
import com.mhyddnn.mubarokappmobile.feature.visit.domain.VisitMasterData
import com.mhyddnn.mubarokappmobile.feature.visit.domain.VisitOption
import com.mhyddnn.mubarokappmobile.ui.theme.AppTheme
import com.mhyddnn.mubarokappmobile.ui.theme.MubarokAppTheme

@Composable
fun VisitFormScreen(
    onCreated: (Int) -> Unit,
    onQueued: () -> Unit,
    onBack: () -> Unit,
    viewModel: VisitFormViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.createdId) {
        state.createdId?.let(onCreated)
    }

    LaunchedEffect(state.queued) {
        if (state.queued) onQueued()
    }

    AppScaffold(title = "Tambah Visit", onBack = onBack) {
        val contentModifier = Modifier
            .fillMaxSize()
            .background(AppTheme.colors.background)

        val master = state.master

        when {
            state.isLoading -> LoadingView(contentModifier)

            master == null -> ErrorView(
                message = state.loadError ?: "Gagal memuat data outlet",
                modifier = contentModifier,
                onRetry = viewModel::loadMaster,
            )

            else -> VisitFormContent(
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
private fun VisitFormContent(
    state: VisitFormUiState,
    master: VisitMasterData,
    onEdit: ((VisitFormUiState) -> VisitFormUiState) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val err = state.fieldErrors

    fun List<VisitOption>.find(id: Int?) =
        firstOrNull { it.id == id }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        master.offlineMessage?.let { reason ->
            NoticeBanner(
                text = "Pilihan outlet dari data tersimpan di HP. Visit akan dikirim saat ada sinyal. $reason",
                tone = StatusTone.Warning,
            )
        }

        state.errorMessage?.let {
            NoticeBanner(
                text = it,
                tone = StatusTone.Danger,
            )
        }

        SectionCard(title = "Data kunjungan") {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppDropdown(
                    label = "Outlet",
                    items = master.outlets,
                    selected = master.outlets.find(state.outletId),
                    onSelected = { outlet ->
                        onEdit { it.copy(outletId = outlet.id) }
                    },
                    itemLabel = VisitOption::label,
                    errorText = err["id_outlet"],
                )

                AppDatePickerField(
                    label = "Tanggal",
                    value = state.tanggal,
                    onValueChange = { tanggal ->
                        onEdit { it.copy(tanggal = tanggal) }
                    },
                    errorText = err["tanggal"],
                )

                AppTextField(
                    value = state.catatan,
                    onValueChange = { catatan ->
                        onEdit { it.copy(catatan = catatan) }
                    },
                    label = "Catatan (opsional)",
                    singleLine = false,
                    errorText = err["catatan"],
                )
            }
        }

        AppPrimaryButton(
            text = "Simpan kunjungan",
            onClick = onSubmit,
            loading = state.isSaving,
            enabled = !state.isSaving,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Preview(
    name = "Terang",
    heightDp = 700,
)
@Preview(
    name = "Gelap",
    heightDp = 700,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun VisitFormPreview() {
    val master = VisitMasterData(
        outlets = listOf(
            VisitOption(
                id = 1,
                label = "Toko Maju Jaya",
                wilayahName = "Kudus",
            ),
            VisitOption(
                id = 2,
                label = "Toko Berkah",
                wilayahName = "Pati",
            ),
        ),
    )

    MubarokAppTheme {
        AppScaffold(
            title = "Tambah Visit",
            onBack = {},
        ) {
            VisitFormContent(
                state = VisitFormUiState(
                    isLoading = false,
                    master = master,
                    outletId = 1,
                    tanggal = "2026-11-25",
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