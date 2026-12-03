package com.mhyddnn.mubarokappmobile.feature.visit.ui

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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mhyddnn.mubarokappmobile.core.common.Formatters
import com.mhyddnn.mubarokappmobile.core.designsystem.AppScaffold
import com.mhyddnn.mubarokappmobile.core.designsystem.AppSecondaryButton
import com.mhyddnn.mubarokappmobile.core.designsystem.AppTextButton
import com.mhyddnn.mubarokappmobile.core.designsystem.ConfirmDialog
import com.mhyddnn.mubarokappmobile.core.designsystem.ErrorView
import com.mhyddnn.mubarokappmobile.core.designsystem.LabeledRow
import com.mhyddnn.mubarokappmobile.core.designsystem.LoadingView
import com.mhyddnn.mubarokappmobile.core.designsystem.NoticeBanner
import com.mhyddnn.mubarokappmobile.core.designsystem.SectionCard
import com.mhyddnn.mubarokappmobile.core.designsystem.StatusChip
import com.mhyddnn.mubarokappmobile.core.designsystem.StatusTone
import com.mhyddnn.mubarokappmobile.feature.visit.domain.PendingVisitStatus
import com.mhyddnn.mubarokappmobile.feature.visit.domain.Visit
import com.mhyddnn.mubarokappmobile.feature.visit.domain.VisitStatus
import com.mhyddnn.mubarokappmobile.feature.visit.domain.displayStatus
import com.mhyddnn.mubarokappmobile.ui.theme.AppTheme
import com.mhyddnn.mubarokappmobile.ui.theme.MubarokAppTheme

/**
 * Detail visit + ubah status
 */
@Composable
fun VisitDetailScreen(
    onBack: () -> Unit,
    viewModel: VisitDetailViewModel = hiltViewModel(),
    canWriteVisit: Boolean = false,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    AppScaffold(title = "Detail Visit", onBack = onBack) {
        val contentModifier = Modifier
            .fillMaxSize()
            .background(AppTheme.colors.background)
        val visit = state.visit
        when {
            state.isLoading -> LoadingView(contentModifier)
            visit == null -> ErrorView(
                message = state.errorMessage ?: "Visit tidak ditemukan",
                modifier = contentModifier,
                onRetry = viewModel::load,
            )
            else -> VisitDetailContent(
                visit = visit,
                state = state,
                onReload = viewModel::load,
                onChangeStatus = viewModel::updateStatus,
                onRetryPending = viewModel::retryPending,
                onDiscardPending = viewModel::discardPending,
                canWriteVisit = canWriteVisit,
                modifier = contentModifier,
            )
        }
    }
}

@Composable
private fun VisitDetailContent(
    visit: Visit,
    state: VisitDetailUiState,
    onReload: () -> Unit,
    onChangeStatus: (String) -> Unit,
    onRetryPending: (String) -> Unit,
    onDiscardPending: (String) -> Unit,
    canWriteVisit: Boolean,
    modifier: Modifier = Modifier,
) {
    val status = visit.displayStatus(state.pending)
    val dash = "-"

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        state.offlineMessage?.let { reason ->
            NoticeBanner(
                text = "Menampilkan data tersimpan di HP. $reason",
                tone = StatusTone.Warning,
                actionText = "Muat ulang",
                onAction = onReload,
            )
        }
        state.pending.forEach { PendingStatusBanner(it, onRetryPending, onDiscardPending) }

        SectionCard(
            title = "Visit #${visit.id}",
            trailing = {
                StatusChip(VisitStatusUi.status(status))
            },
        ) {
            LabeledRow("Outlet", visit.outletName.ifBlank { "Outlet #${visit.outletId}" })
            LabeledRow("Wilayah", visit.wilayahName ?: dash)
            LabeledRow("Tanggal", visit.tanggal.let { Formatters.displayIsoDate(it) })
            visit.catatan?.takeIf { it.isNotBlank() }?.let {
                LabeledRow("Catatan", it)
            }
        }

        if (canWriteVisit && status != VisitStatus.CANCELLED) {
            StatusActions(current = status, onChangeStatus = onChangeStatus)
        }
    }
}

@Composable
private fun StatusActions(current: String, onChangeStatus: (String) -> Unit) {
    var target by remember { mutableStateOf<String?>(null) }

    SectionCard(title = "Ubah status") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            VisitStatus.selectable.filter { it != current }.forEach { status ->
                val isCancel = status == VisitStatus.CANCELLED
                AppSecondaryButton(
                    text = VisitStatusUi.status(status).text,
                    onClick = { target = status },
                    modifier = Modifier.fillMaxWidth(),
                    contentColor = if (isCancel) AppTheme.colors.error else null,
                )
            }
        }
    }

    target?.let { status ->
        val cancel = status == VisitStatus.CANCELLED
        ConfirmDialog(
            title = "Ubah status ke ${VisitStatusUi.status(status).text}?",
            message = if (cancel) "Visit yang dibatalkan tidak bisa diubah lagi. Dikirim otomatis saat ada sinyal."
            else "Dikirim otomatis saat ada sinyal.",
            confirmText = "Ubah",
            onConfirm = { onChangeStatus(status) },
            onDismiss = { target = null },
            destructive = cancel,
        )
    }
}

@Composable
private fun PendingStatusBanner(
    pending: PendingVisitStatus,
    onRetry: (String) -> Unit,
    onDiscard: (String) -> Unit,
) {
    val label = VisitStatusUi.status(pending.status).text
    val failed = pending.failedMessage
    if (failed == null) {
        NoticeBanner(text = "Status : $label menunggu sinkron.", tone = StatusTone.Warning)
        return
    }
    val canRetry = pending.status in VisitStatus.selectable
    Column {
        NoticeBanner(
            text = if (!canRetry) "Status '$label' sudah tidak didukung server. Silakan buang antrean ini."
            else "Status : $label ditolak server: $failed",
            tone = StatusTone.Danger,
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            AppTextButton(text = "Buang", onClick = { onDiscard(pending.id) }, color = AppTheme.colors.error)
            if (canRetry) {
                AppTextButton(text = "Kirim ulang", onClick = { onRetry(pending.id) })
            }
        }
    }
}

internal val previewVisit = Visit(
    id = 1,
    outletId = 101,
    outletName = "Toko Maju Jaya",
    wilayahName = "Kudus",
    tanggal = "2026-11-25",
    status = VisitStatus.DIRENCANAKAN,
    catatan = "Kunjungan rutin dan pengecekan stok.",
)

@Preview(name = "Terang", heightDp = 800)
@Preview(name = "Gelap", heightDp = 800, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun VisitDetailPreview() {
    MubarokAppTheme {
        AppScaffold(title = "Detail Visit", onBack = {}) {
            VisitDetailContent(
                visit = previewVisit,
                state = VisitDetailUiState(
                    isLoading = false,
                    visit = previewVisit,
                    offlineMessage = "Gagal terhubung ke server.",
                    pending = listOf(
                        PendingVisitStatus(id = "status-1", visitId = 1, status = VisitStatus.SELESAI, failedMessage = null),
                    ),
                ),
                onReload = {},
                onChangeStatus = {},
                onRetryPending = {},
                onDiscardPending = {},
                canWriteVisit = true,
                modifier = Modifier
                    .fillMaxSize()
                    .background(AppTheme.colors.background),
            )
        }
    }
}
