package com.mhyddnn.mubarokappmobile.feature.invoice_outlet.ui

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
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
import com.mhyddnn.mubarokappmobile.feature.invoice_outlet.domain.InvoiceOutlet
import com.mhyddnn.mubarokappmobile.feature.invoice_outlet.domain.PendingInvoiceOutlet
import com.mhyddnn.mubarokappmobile.ui.theme.AppTheme
import com.mhyddnn.mubarokappmobile.ui.theme.MubarokAppTheme

/**
 * Daftar invoice outlet: invoice buatan HP yang belum terkirim di atas, lalu invoice dari server (atau cache HP
 * saat offline) dengan pull-to-refresh & infinite scroll.
 */
@Composable
fun InvoiceOutletListScreen(
    onInvoiceClick: ((Int) -> Unit)? = null,
    onAddClick: (() -> Unit)? = null,
    onBack: () -> Unit,
    viewModel: InvoiceOutletListViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    AppScaffold(
        title = "Invoice Outlet",
        onBack = onBack,
        actions = {
            if (onAddClick != null) {
                AppIconButton(onClick = onAddClick) {
                    AppIcon(
                        Icons.Default.Add,
                        contentDescription = "Tambah invoice",
                        tint = AppTheme.colors.onPrimaryContainer,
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
            state.errorMessage != null && state.invoices.isEmpty() && state.pendingInvoices.isEmpty() -> ErrorView(
                message = state.errorMessage!!,
                modifier = contentModifier,
                onRetry = viewModel::load,
            )
            state.invoices.isEmpty() && state.pendingInvoices.isEmpty() ->
                EmptyView(message = "Belum ada invoice outlet", modifier = contentModifier)
            else -> InvoiceOutletList(
                state = state,
                onInvoiceClick = onInvoiceClick,
                onRefresh = viewModel::refresh,
                onLoadMore = viewModel::loadMore,
                onRetryPending = viewModel::retryPending,
                onDiscardPending = viewModel::discardPending,
                modifier = contentModifier,
            )
        }
    }
}

@Composable
private fun InvoiceOutletList(
    state: InvoiceOutletListUiState,
    onInvoiceClick: ((Int) -> Unit)? = null,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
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
            items(state.pendingInvoices, key = { "pending-${it.id}" }) { pending ->
                PendingInvoiceCard(pending, onRetry = onRetryPending, onDiscard = onDiscardPending)
            }
            items(state.invoices, key = { it.id }) { invoice ->
                ListItemCard(
                    title = invoice.outletName.ifBlank { "Outlet #${invoice.outletId}" },
                    subtitle = listOfNotNull(
                        invoice.jenisTransaksi,
                        "Plan #${invoice.rencanaId}",
                    ).joinToString(" · ").ifBlank { null },
                    trailingValue = invoice.total.ifBlank { invoice.tanggal.let { Formatters.displayIsoDate(it) } },
                    trailingLabel = "Total / Tgl",
                    onClick = onInvoiceClick?.let { { it(invoice.id) } },
                    chips = {
                        if (invoice.status.isNotBlank()) {
                            StatusChip(
                                text = invoice.status,
                                tone = when (invoice.status.uppercase()) {
                                    "APPROVED", "SELESAI", "LUNAS", "TUNAI" -> StatusTone.Success
                                    "PENDING", "DRAFT", "KREDIT" -> StatusTone.Warning
                                    "REJECTED", "BATAL" -> StatusTone.Danger
                                    else -> StatusTone.Neutral
                                }
                            )
                        }
                    },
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

/** Invoice buatan HP yang belum diterima server: menunggu sinyal, atau ditolak + aksi kirim ulang/hapus. */
@Composable
private fun PendingInvoiceCard(
    invoice: PendingInvoiceOutlet,
    onRetry: (String) -> Unit,
    onDiscard: (String) -> Unit,
) {
    var confirmDiscard by remember { mutableStateOf(false) }
    val failed = invoice.failedMessage != null

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        ListItemCard(
            title = if (failed) "Ditolak server" else "Menunggu sinkron",
            subtitle = if (failed) {
                listOfNotNull(invoice.outletName.ifBlank { null }, invoice.failedMessage).joinToString(" · ").ifBlank { null }
            } else {
                invoice.outletName.ifBlank { null }
            },
            trailingValue = invoice.total ?: invoice.tanggal.let { Formatters.displayIsoDate(it) },
            trailingLabel = "Total / Tgl",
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
                AppTextButton(text = "Kirim ulang", onClick = { onRetry(invoice.id) })
            }
        }
    }

    if (confirmDiscard) {
        ConfirmDialog(
            title = "Hapus invoice ini?",
            message = "Invoice belum pernah tercatat di server dan akan hilang permanen dari HP.",
            confirmText = "Hapus",
            onConfirm = { onDiscard(invoice.id) },
            onDismiss = { confirmDiscard = false },
            destructive = true,
        )
    }
}

@Preview(name = "Terang")
@Preview(name = "Gelap", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun InvoiceOutletListPreview() {
    MubarokAppTheme {
        AppScaffold(title = "Invoice Outlet", onBack = {}) {
            InvoiceOutletList(
                state = InvoiceOutletListUiState(
                    invoices = listOf(
                        InvoiceOutlet(
                            id = 1,
                            outletId = 101,
                            outletName = "Toko Berkah Jaya",
                            rencanaId = 10,
                            tanggal = "2026-11-08",
                            total = "Rp 1.500.000",
                            status = "APPROVED",
                            jenisTransaksi = "TUNAI",
                            details = emptyList(),
                        ),
                        InvoiceOutlet(
                            id = 2,
                            outletId = 102,
                            outletName = "Minimarket Sejahtera",
                            rencanaId = 11,
                            tanggal = "2026-11-09",
                            total = "Rp 750.000",
                            status = "KREDIT",
                            jenisTransaksi = "KREDIT",
                            details = emptyList(),
                        ),
                    ),
                    pendingInvoices = listOf(
                        PendingInvoiceOutlet(
                            id = "pending-1",
                            outletName = "Warung Madura Abadi",
                            tanggal = "2026-11-10",
                            total = "Rp 500.000",
                            failedMessage = "Stok produk tidak mencukupi",
                        ),
                    ),
                    offlineMessage = "Gagal terhubung ke server.",
                ),
                onRefresh = {},
                onLoadMore = {},
                onRetryPending = {},
                onDiscardPending = {},
                modifier = Modifier
                    .fillMaxSize()
                    .background(AppTheme.colors.background),
            )
        }
    }
}
