package com.mhyddnn.mubarokappmobile.feature.invoice_outlet.ui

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
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mhyddnn.mubarokappmobile.core.common.Formatters
import com.mhyddnn.mubarokappmobile.core.designsystem.AppDatePickerField
import com.mhyddnn.mubarokappmobile.core.designsystem.AppDropdown
import com.mhyddnn.mubarokappmobile.core.designsystem.AppPrimaryButton
import com.mhyddnn.mubarokappmobile.core.designsystem.AppScaffold
import com.mhyddnn.mubarokappmobile.core.designsystem.AppSecondaryButton
import com.mhyddnn.mubarokappmobile.core.designsystem.AppText
import com.mhyddnn.mubarokappmobile.core.designsystem.CardShape
import com.mhyddnn.mubarokappmobile.core.designsystem.EmptyView
import com.mhyddnn.mubarokappmobile.core.designsystem.ErrorView
import com.mhyddnn.mubarokappmobile.core.designsystem.LabeledRow
import com.mhyddnn.mubarokappmobile.core.designsystem.LoadingView
import com.mhyddnn.mubarokappmobile.core.designsystem.MoneyInputField
import com.mhyddnn.mubarokappmobile.core.designsystem.NoticeBanner
import com.mhyddnn.mubarokappmobile.core.designsystem.SectionCard
import com.mhyddnn.mubarokappmobile.core.designsystem.StatusChip
import com.mhyddnn.mubarokappmobile.core.designsystem.StatusTone
import com.mhyddnn.mubarokappmobile.feature.invoice_outlet.domain.InvoiceOutlet
import com.mhyddnn.mubarokappmobile.feature.invoice_outlet.domain.InvoiceOutletDetail
import com.mhyddnn.mubarokappmobile.feature.invoice_outlet.domain.PembayaranInvoice
import com.mhyddnn.mubarokappmobile.feature.invoice_outlet.domain.PendingPembayaranInvoice
import com.mhyddnn.mubarokappmobile.ui.theme.AppTheme
import java.math.BigDecimal

/**
 * Layar detail invoice outlet beserta riwayat dan form pembayaran.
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
                onUpdateTanggal = viewModel::updateFormTanggal,
                onUpdateJumlah = viewModel::updateFormJumlah,
                onUpdateMetode = viewModel::updateFormMetode,
                onSubmitPayment = viewModel::submitPayment,
                onRetryPayment = viewModel::retryPayment,
                onDiscardPayment = viewModel::discardPayment,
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
    onUpdateTanggal: (String) -> Unit,
    onUpdateJumlah: (Long) -> Unit,
    onUpdateMetode: (String) -> Unit,
    onSubmitPayment: () -> Unit,
    onRetryPayment: (String) -> Unit,
    onDiscardPayment: (String) -> Unit,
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
                            "APPROVED", "SELESAI", "LUNAS", "TUNAI" -> StatusTone.Success
                            "PENDING", "DRAFT", "KREDIT" -> StatusTone.Warning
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

        // Ringkasan Tagihan & Pembayaran
        SectionCard(title = "Ringkasan Tagihan") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppText(text = "Total Invoice", style = AppTheme.typography.bodyLarge)
                    AppText(
                        text = Formatters.rupiahDecimal(invoice.total),
                        style = AppTheme.typography.titleMedium,
                        color = AppTheme.colors.onSurface,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppText(text = "Total Dibayar", style = AppTheme.typography.bodyLarge)
                    AppText(
                        text = Formatters.rupiahDecimal(state.totalDibayar.toPlainString()),
                        style = AppTheme.typography.titleMedium,
                        color = AppTheme.colors.primary,
                    )
                }
                Spacer(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(AppTheme.colors.outlineVariant),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppText(text = "Sisa Tagihan", style = AppTheme.typography.titleMedium)
                    AppText(
                        text = Formatters.rupiahDecimal(state.sisaTagihan.toPlainString()),
                        style = AppTheme.typography.titleLarge,
                        color = AppTheme.colors.primary,
                    )
                }
            }
        }

        // Pending / Gagal Pembayaran (Antrean Offline)
        val invoicePending = state.pendingPayments.filter { it.invoiceId == invoice.id }
        if (invoicePending.isNotEmpty()) {
            SectionCard(title = "Pembayaran Menunggu Sinkronisasi (${invoicePending.size})") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    invoicePending.forEach { pending ->
                        PendingPaymentItem(
                            pending = pending,
                            onRetry = { onRetryPayment(pending.id) },
                            onDiscard = { onDiscardPayment(pending.id) },
                        )
                    }
                }
            }
        }

        // Riwayat Pembayaran
        val invoicePayments = state.payments.filter { it.invoiceId == invoice.id }
        SectionCard(title = "Riwayat Pembayaran (${invoicePayments.size})") {
            if (invoicePayments.isEmpty()) {
                AppText(
                    text = "Belum ada riwayat pembayaran tercatat.",
                    style = AppTheme.typography.bodyMedium,
                    color = AppTheme.colors.onSurfaceVariant,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    invoicePayments.forEachIndexed { index, payment ->
                        if (index > 0) {
                            Spacer(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(AppTheme.colors.outlineVariant),
                            )
                        }
                        PaymentHistoryItem(payment = payment)
                    }
                }
            }
        }

        // Form Pembayaran
        SectionCard(title = "Form Pembayaran") {
            if (!state.canPay) {
                NoticeBanner(
                    text = "Pembayaran hanya dapat dilakukan jika status invoice KREDIT (Status saat ini: ${invoice.status}).",
                    tone = StatusTone.Warning,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    AppDatePickerField(
                        label = "Tanggal Pembayaran",
                        value = state.formTanggal,
                        onValueChange = onUpdateTanggal,
                    )
                    MoneyInputField(
                        label = "Jumlah Pembayaran (Maks: ${Formatters.rupiahDecimal(state.sisaTagihan.toPlainString())})",
                        value = state.formJumlah,
                        onValueChange = onUpdateJumlah,
                    )
                    AppDropdown(
                        label = "Metode Pembayaran",
                        items = listOf("TUNAI", "TRANSFER", "QRIS", "GIRO"),
                        selected = state.formMetode,
                        onSelected = onUpdateMetode,
                        itemLabel = { it },
                    )

                    if (state.paymentError != null) {
                        NoticeBanner(text = state.paymentError, tone = StatusTone.Danger)
                    }
                    if (state.paymentSuccessMessage != null) {
                        NoticeBanner(text = state.paymentSuccessMessage, tone = StatusTone.Success)
                    }

                    AppPrimaryButton(
                        text = if (state.isSubmittingPayment) "Menyimpan..." else "Bayar Invoice",
                        onClick = onSubmitPayment,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !state.isSubmittingPayment && state.sisaTagihan > BigDecimal.ZERO,
                    )
                }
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

@Composable
private fun PaymentHistoryItem(payment: PembayaranInvoice) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            AppText(
                text = Formatters.rupiahDecimal(payment.jumlah),
                style = AppTheme.typography.titleSmall,
                color = AppTheme.colors.primary,
            )
            AppText(
                text = payment.metode,
                style = AppTheme.typography.bodySmall,
                color = AppTheme.colors.onSurfaceVariant,
            )
        }
        LabeledRow("Tanggal", Formatters.displayIsoDate(payment.tanggal))
    }
}

@Composable
private fun PendingPaymentItem(
    pending: PendingPembayaranInvoice,
    onRetry: () -> Unit,
    onDiscard: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(AppTheme.colors.surface, shape = CardShape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            AppText(
                text = Formatters.rupiahDecimal(pending.jumlah),
                style = AppTheme.typography.titleSmall,
                color = AppTheme.colors.onSurface,
            )
            StatusChip(
                text = if (pending.failedMessage != null) "Gagal" else "Menunggu",
                tone = if (pending.failedMessage != null) StatusTone.Danger else StatusTone.Warning,
            )
        }
        LabeledRow("Tanggal", Formatters.displayIsoDate(pending.tanggal))
        LabeledRow("Metode", pending.metode)
        if (pending.failedMessage != null) {
            AppText(
                text = pending.failedMessage,
                style = AppTheme.typography.bodySmall,
                color = AppTheme.colors.error,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AppSecondaryButton(text = "Hapus", onClick = onDiscard, modifier = Modifier.weight(1f))
            AppPrimaryButton(text = "Coba Lagi", onClick = onRetry, modifier = Modifier.weight(1f))
        }
    }
}
