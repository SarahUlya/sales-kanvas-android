package com.mhyddnn.mubarokappmobile.feature.visit.ui

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mhyddnn.mubarokappmobile.core.common.Formatters
import com.mhyddnn.mubarokappmobile.core.designsystem.AppIcon
import com.mhyddnn.mubarokappmobile.core.designsystem.AppIconButton
import com.mhyddnn.mubarokappmobile.core.designsystem.AppScaffold
import com.mhyddnn.mubarokappmobile.core.designsystem.AppSpinner
import com.mhyddnn.mubarokappmobile.core.designsystem.AppTextButton
import com.mhyddnn.mubarokappmobile.core.designsystem.ConfirmDialog
import com.mhyddnn.mubarokappmobile.core.designsystem.EmptyView
import com.mhyddnn.mubarokappmobile.core.designsystem.ErrorView
import com.mhyddnn.mubarokappmobile.core.designsystem.ListItemCard
import com.mhyddnn.mubarokappmobile.core.designsystem.LoadingView
import com.mhyddnn.mubarokappmobile.core.designsystem.NoticeBanner
import com.mhyddnn.mubarokappmobile.core.designsystem.PaginationEffect
import com.mhyddnn.mubarokappmobile.core.designsystem.RefreshableBox
import com.mhyddnn.mubarokappmobile.core.designsystem.StatusChip
import com.mhyddnn.mubarokappmobile.core.designsystem.StatusTone
import com.mhyddnn.mubarokappmobile.feature.visit.domain.PendingVisit
import com.mhyddnn.mubarokappmobile.feature.visit.domain.Visit
import com.mhyddnn.mubarokappmobile.feature.visit.domain.displayStatus
import com.mhyddnn.mubarokappmobile.ui.theme.AppTheme
import com.mhyddnn.mubarokappmobile.ui.theme.MubarokAppTheme

/**
 * Daftar visit: visit buatan HP yang belum terkirim di atas, lalu visit dari server (atau cache HP
 * saat offline) dengan pull-to-refresh & infinite scroll. Tombol + membuka form tambah visit.
 */
@Composable
fun VisitListScreen(
    onVisitClick: (Int) -> Unit,
    onAddClick: () -> Unit,
    onBack: () -> Unit,
    viewModel: VisitListViewModel = hiltViewModel(),
    canWriteVisit: Boolean = false,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    AppScaffold(
        title = "Visit",
        onBack = onBack,
        actions = {
            if (canWriteVisit) {
                AppIconButton(onClick = onAddClick) {
                    AppIcon(
                        Icons.Default.Add,
                        contentDescription = "Tambah visit",
                        tint = AppTheme.colors.onPrimaryContainer
                    )
                }
            }
        },
    ) {
        val contentModifier = Modifier
            .fillMaxSize()
            .background(AppTheme.colors.background)
        when {
            state.isLoading -> LoadingView(contentModifier)
            state.errorMessage != null && state.visits.isEmpty() && state.pendingVisits.isEmpty() -> ErrorView(
                message = state.errorMessage!!,
                modifier = contentModifier,
                onRetry = viewModel::load,
            )
            state.visits.isEmpty() && state.pendingVisits.isEmpty() ->
                EmptyView(message = "Belum ada visit", modifier = contentModifier)
            else -> VisitList(
                state = state,
                onRefresh = viewModel::refresh,
                onLoadMore = viewModel::loadMore,
                onVisitClick = onVisitClick,
                onRetryPending = viewModel::retryPending,
                onDiscardPending = viewModel::discardPending,
                modifier = contentModifier,
            )
        }
    }
}

@Composable
private fun VisitList(
    state: VisitListUiState,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onVisitClick: (Int) -> Unit,
    onRetryPending: (String) -> Unit,
    onDiscardPending: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    PaginationEffect(listState = listState, onLoadMore = onLoadMore)
    RefreshableBox(isRefreshing = state.isRefreshing, onRefresh = onRefresh, modifier = modifier) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            state.offlineMessage?.let { reason ->
                item(key = "offline") {
                    NoticeBanner(
                        text = "Menampilkan data tersimpan di HP. $reason",
                        tone = StatusTone.Warning,
                        actionText = "Muat ulang",
                        onAction = onRefresh,
                    )
                }
            }
            items(state.pendingVisits, key = { "pending-${it.id}" }) { pending ->
                PendingVisitCard(pending, onRetry = onRetryPending, onDiscard = onDiscardPending)
            }
            items(state.visits, key = { it.id }) { visit ->
                val pending = state.pending.filter { it.visitId == visit.id }
                ListItemCard(
                    title = visit.outletName.ifBlank { "Outlet #${visit.outletId}" },
                    subtitle = listOfNotNull(visit.wilayahName, visit.catatan).joinToString(" · ").ifBlank { null },
                    trailingValue = visit.tanggal.let {
                        Formatters.displayIsoDate(it)
                    },
                    trailingLabel = "Tanggal",
                    chips = {
                        val currentStatus = visit.displayStatus(pending)
                        if (currentStatus.isNotBlank()) {
                            StatusChip(VisitStatusUi.status(currentStatus))
                        }

                        if (pending.any { it.failedMessage != null }) {
                            StatusChip(text = "Gagal kirim", tone = StatusTone.Danger)
                        } else if (pending.isNotEmpty()) {
                            StatusChip(text = "Belum terkirim", tone = StatusTone.Warning)
                        }
                    },
                    onClick = { onVisitClick(visit.id) },
                )
            }
            if (state.isAppending) {
                item(key = "append-loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        AppSpinner(color = AppTheme.colors.actionPrimary, strokeWidth = 2.dp)
                    }
                }
            }
        }
    }
}

/** Visit buatan HP yang belum diterima server: menunggu sinyal, atau ditolak + aksi kirim ulang/hapus. */
@Composable
private fun PendingVisitCard(
    visit: PendingVisit,
    onRetry: (String) -> Unit,
    onDiscard: (String) -> Unit,
) {
    var confirmDiscard by remember { mutableStateOf(false) }
    val failed = visit.failedMessage != null

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        ListItemCard(
            title = if (failed) "Ditolak server" else "Menunggu sinkron",
            subtitle = if (failed) {
                listOfNotNull(visit.outletName.ifBlank { null }, visit.failedMessage).joinToString(" · ").ifBlank { null }
            } else {
                visit.outletName.ifBlank { null }
            },
            trailingValue = Formatters.displayIsoDate(visit.tanggal),
            trailingLabel = "Tanggal",
            chips = {
                StatusChip(
                    text = if (failed) "Gagal" else "Belum terkirim",
                    tone = if (failed) StatusTone.Danger else StatusTone.Warning,
                )
            },
        )
        if (failed) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                AppTextButton(text = "Hapus", onClick = { confirmDiscard = true }, color = AppTheme.colors.error)
                AppTextButton(text = "Kirim ulang", onClick = { onRetry(visit.id) })
            }
        }
    }

    if (confirmDiscard) {
        ConfirmDialog(
            title = "Hapus visit ini?",
            message = "Visit belum pernah tercatat di server dan akan hilang permanen dari HP.",
            confirmText = "Hapus",
            onConfirm = { onDiscard(visit.id) },
            onDismiss = { confirmDiscard = false },
            destructive = true,
        )
    }
}

@Preview(name = "Terang")
@Preview(name = "Gelap", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun VisitListPreview() {
    MubarokAppTheme {
        AppScaffold(title = "Visit", onBack = {}) {
            VisitList(
                state = VisitListUiState(
                    visits = listOf(
                        Visit(
                            id = 1,
                            outletId = 101,
                            outletName = "Toko Maju Jaya",
                            wilayahName = "Kudus",
                            tanggal = "2026-11-25",
                            status = "DRAFT",
                            catatan = "Kunjungan rutin",
                        ),
                    ),
                    pendingVisits = listOf(
                        PendingVisit("visit-1", "Toko Berkah", "2026-11-26", null),
                    ),
                    offlineMessage = "Gagal terhubung ke server.",
                ),
                onRefresh = {},
                onLoadMore = {},
                onVisitClick = {},
                onRetryPending = {},
                onDiscardPending = {},
                modifier = Modifier
                    .fillMaxSize()
                    .background(AppTheme.colors.background),
            )
        }
    }
}
