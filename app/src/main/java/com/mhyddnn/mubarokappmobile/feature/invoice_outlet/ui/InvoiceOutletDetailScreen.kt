package com.mhyddnn.mubarokappmobile.feature.invoice_outlet.ui

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mhyddnn.mubarokappmobile.core.common.Formatters
import com.mhyddnn.mubarokappmobile.core.designsystem.AppScaffold
import com.mhyddnn.mubarokappmobile.core.designsystem.AppText
import com.mhyddnn.mubarokappmobile.core.designsystem.EmptyView
import com.mhyddnn.mubarokappmobile.core.designsystem.ErrorView
import com.mhyddnn.mubarokappmobile.core.designsystem.LabeledRow
import com.mhyddnn.mubarokappmobile.core.designsystem.LoadingView
import com.mhyddnn.mubarokappmobile.core.designsystem.NoticeBanner
import com.mhyddnn.mubarokappmobile.core.designsystem.SectionCard
import com.mhyddnn.mubarokappmobile.core.designsystem.StatusChip
import com.mhyddnn.mubarokappmobile.core.designsystem.StatusTone
import com.mhyddnn.mubarokappmobile.feature.invoice_outlet.domain.InvoiceOutlet
import com.mhyddnn.mubarokappmobile.feature.invoice_outlet.domain.InvoiceOutletDetail
import com.mhyddnn.mubarokappmobile.ui.theme.AppTheme
import com.mhyddnn.mubarokappmobile.ui.theme.MubarokAppTheme

/**
 * Layar detail invoice outlet.
 */
@Composable
fun InvoiceOutletDetailScreen(
    onBack: () -> Unit,
    viewModel: InvoiceOutletDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    AppScaffold(title = "Detail Invoice", onBack = onBack) {
        val contentModifier = Modifier
            .fillMaxSize()
            .background(AppTheme.colors.background)
        val invoice = state.invoice
        when {
            state.isLoading -> LoadingView(contentModifier)
            state.errorMessage != null && invoice == null -> ErrorView(
                message = state.errorMessage!!,
                modifier = contentModifier,
                onRetry = viewModel::load,
            )
            invoice == null -> EmptyView(message = "Invoice tidak ditemukan", modifier = contentModifier)
            else -> InvoiceOutletDetailContent(
                invoice = invoice,
                state = state,
                onReload = viewModel::load,
                modifier = contentModifier,
            )
        }
    }
}

@Composable
private fun InvoiceOutletDetailContent(
    invoice: InvoiceOutlet,
    state: InvoiceOutletDetailUiState,
    onReload: () -> Unit,
    modifier: Modifier = Modifier,
) {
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

        // Header Invoice
        SectionCard(
            title = "Invoice #${invoice.id}",
            trailing = {
                if (invoice.status.isNotBlank()) {
                    StatusChip(
                        text = invoice.status,
                        tone = when (invoice.status.uppercase()) {
                            "APPROVED", "SELESAI", "LUNAS" -> StatusTone.Success
                            "PENDING", "DRAFT" -> StatusTone.Warning
                            "REJECTED", "BATAL" -> StatusTone.Danger
                            else -> StatusTone.Neutral
                        },
                    )
                }
            },
        ) {
            LabeledRow("Tanggal", invoice.tanggal.let { Formatters.displayIsoDate(it) })
            LabeledRow("Jenis Transaksi", invoice.jenisTransaksi ?: dash)
        }

        // Informasi Outlet
        SectionCard(title = "Informasi Outlet") {
            LabeledRow("Nama Outlet", invoice.outletName.ifBlank { dash })
            LabeledRow("Alamat", invoice.outletAlamat?.takeIf { it.isNotBlank() } ?: dash)
            LabeledRow("No. HP", invoice.outletNoHp?.takeIf { it.isNotBlank() } ?: dash)
        }

        // Informasi Plan
        SectionCard(title = "Informasi Plan") {
            LabeledRow("Rencana Kanvas", "Plan #${invoice.rencanaId}")
        }

        // Daftar Produk
        SectionCard(title = "Daftar Produk (${invoice.details.size})") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                invoice.details.forEachIndexed { index, detail ->
                    if (index > 0) {
                        Spacer(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(AppTheme.colors.outlineVariant),
                        )
                    }
                    ProductDetailItem(detail = detail)
                }
            }
        }

        // Ringkasan
        SectionCard(title = "Ringkasan") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppText(text = "Total Invoice", style = AppTheme.typography.titleMedium)
                AppText(
                    text = Formatters.rupiahDecimal(invoice.total),
                    style = AppTheme.typography.titleLarge,
                    color = AppTheme.colors.primary,
                )
            }
        }
    }
}

@Composable
private fun ProductDetailItem(detail: InvoiceOutletDetail) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        AppText(
            text = detail.produkName,
            style = AppTheme.typography.titleSmall,
            color = AppTheme.colors.onSurface,
        )
        LabeledRow("Batch", detail.kodeBatch ?: "Batch #${detail.batchId}")
        LabeledRow("Expired", detail.expiredDate.let { if (it.isNotBlank()) Formatters.displayIsoDate(it) else "-" })
        LabeledRow("Kuantitas", "${detail.qty} ${detail.satuan.orEmpty()}")
        LabeledRow("Harga Satuan", Formatters.rupiahDecimal(detail.harga))
        LabeledRow("Subtotal", Formatters.rupiahDecimal(detail.subtotal))
    }
}

@Preview(name = "Terang", heightDp = 1100)
@Preview(name = "Gelap", heightDp = 1100, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun InvoiceOutletDetailPreview() {
    val previewInvoice = InvoiceOutlet(
        id = 1,
        outletId = 101,
        outletName = "Toko Berkah Jaya",
        outletAlamat = "Jl. Jend. Sudirman No. 12",
        outletNoHp = "081234567890",
        rencanaId = 10,
        tanggal = "2026-11-08",
        total = "1500000.00",
        status = "APPROVED",
        jenisTransaksi = "TUNAI",
        details = listOf(
            InvoiceOutletDetail(
                id = 101,
                produkId = 3,
                produkName = "Kue Jenang Mubarok",
                satuan = "Pcs",
                batchId = 31,
                kodeBatch = "B31",
                expiredDate = "2027-12-31",
                qty = 10,
                harga = "150000.00",
                subtotal = "1500000.00",
            ),
        ),
    )
    MubarokAppTheme {
        AppScaffold(title = "Detail Invoice", onBack = {}) {
            InvoiceOutletDetailContent(
                invoice = previewInvoice,
                state = InvoiceOutletDetailUiState(
                    isLoading = false,
                    invoice = previewInvoice,
                    offlineMessage = "Gagal terhubung ke server.",
                ),
                onReload = {},
                modifier = Modifier
                    .fillMaxSize()
                    .background(AppTheme.colors.background),
            )
        }
    }
}
