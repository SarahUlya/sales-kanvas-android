package com.mhyddnn.mubarokappmobile.feature.invoice_outlet.ui

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import com.mhyddnn.mubarokappmobile.core.common.Formatters
import com.mhyddnn.mubarokappmobile.core.designsystem.AppDatePickerField
import com.mhyddnn.mubarokappmobile.core.designsystem.AppDropdown
import com.mhyddnn.mubarokappmobile.core.designsystem.AppIcon
import com.mhyddnn.mubarokappmobile.core.designsystem.AppIconButton
import com.mhyddnn.mubarokappmobile.core.designsystem.AppPrimaryButton
import com.mhyddnn.mubarokappmobile.core.designsystem.AppScaffold
import com.mhyddnn.mubarokappmobile.core.designsystem.AppSpinner
import com.mhyddnn.mubarokappmobile.core.designsystem.AppText
import com.mhyddnn.mubarokappmobile.core.designsystem.AppTextButton
import com.mhyddnn.mubarokappmobile.core.designsystem.ErrorView
import com.mhyddnn.mubarokappmobile.core.designsystem.LoadingView
import com.mhyddnn.mubarokappmobile.core.designsystem.MoneyInputField
import com.mhyddnn.mubarokappmobile.core.designsystem.NoticeBanner
import com.mhyddnn.mubarokappmobile.core.designsystem.QuantityInputField
import com.mhyddnn.mubarokappmobile.core.designsystem.SectionCard
import com.mhyddnn.mubarokappmobile.core.designsystem.StatusTone
import com.mhyddnn.mubarokappmobile.feature.invoice_outlet.domain.InvoiceOutletMasterData
import com.mhyddnn.mubarokappmobile.feature.invoice_outlet.domain.InvoiceOutletOption
import com.mhyddnn.mubarokappmobile.feature.invoice_outlet.domain.InvoicePlanOption
import com.mhyddnn.mubarokappmobile.feature.invoice_outlet.domain.InvoiceProductOption
import com.mhyddnn.mubarokappmobile.feature.invoice_outlet.domain.InvoiceStokSales
import com.mhyddnn.mubarokappmobile.ui.theme.AppTheme
import com.mhyddnn.mubarokappmobile.ui.theme.MubarokAppTheme

/**
 * Form tambah invoice outlet. [onCreated] (id invoice dari server) dan [onQueued] (tersimpan di antrean).
 */
@Composable
fun InvoiceOutletFormScreen(
    onCreated: (Int) -> Unit = {},
    onQueued: () -> Unit = {},
    onBack: () -> Unit,
    viewModel: InvoiceOutletFormViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.createdInvoiceId) { state.createdInvoiceId?.let(onCreated) }
    LaunchedEffect(state.queued) { if (state.queued) onQueued() }

    AppScaffold(title = "Tambah Invoice Outlet", onBack = onBack) {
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
            else -> InvoiceOutletFormContent(
                state = state,
                master = master,
                onSelectRencana = viewModel::selectRencana,
                onEdit = viewModel::edit,
                onAddDetail = viewModel::addDetailRow,
                onRemoveDetail = viewModel::removeDetailRow,
                onUpdateDetail = viewModel::updateDetailRow,
                onSubmit = viewModel::submit,
                onRetryStokSales = viewModel::retryLoadStokSales,
                modifier = contentModifier,
            )
        }
    }
}

@Composable
private fun InvoiceOutletFormContent(
    state: InvoiceOutletFormUiState,
    master: InvoiceOutletMasterData,
    onSelectRencana: (Int?) -> Unit,
    onEdit: ((InvoiceOutletFormUiState) -> InvoiceOutletFormUiState) -> Unit,
    onAddDetail: () -> Unit,
    onRemoveDetail: (Int) -> Unit,
    onUpdateDetail: (Int, InvoiceDetailRow) -> Unit,
    onSubmit: () -> Unit,
    onRetryStokSales: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val err = state.fieldErrors
    val selectedPlan = master.plans.firstOrNull { it.id == state.rencanaId }
    val availableOutlets = if (selectedPlan != null) {
        master.outlets.filter { it.id in selectedPlan.outletIds }
    } else {
        emptyList()
    }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        master.offlineMessage?.let { reason ->
            NoticeBanner(
                text = "Pilihan dari data tersimpan di HP. Invoice dikirim otomatis saat ada sinyal. $reason",
                tone = StatusTone.Warning,
            )
        }
        state.errorMessage?.let { NoticeBanner(text = it, tone = StatusTone.Danger) }

        SectionCard(title = "Informasi invoice") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppDropdown(
                    label = "Rencana",
                    items = master.plans,
                    selected = selectedPlan,
                    onSelected = { p -> onSelectRencana(p.id) },
                    itemLabel = InvoicePlanOption::label,
                    errorText = err["id_rencana"],
                )
                AppDropdown(
                    label = "Outlet",
                    items = availableOutlets,
                    selected = availableOutlets.firstOrNull { it.id == state.outletId },
                    onSelected = { o -> onEdit { it.copy(outletId = o.id) } },
                    itemLabel = InvoiceOutletOption::name,
                    errorText = err["id_outlet"],
                    enabled = state.rencanaId != null && state.rencanaId > 0,
                )
                AppDatePickerField(
                    label = "Tanggal",
                    value = state.tanggal,
                    onValueChange = { v -> onEdit { it.copy(tanggal = v) } },
                    errorText = err["tanggal"],
                )
                AppDropdown(
                    label = "Status",
                    items = listOf("DRAFT"),
                    selected = state.status,
                    onSelected = { s -> onEdit { it.copy(status = s) } },
                    itemLabel = { it },
                    errorText = err["status"],
                )
                AppDropdown(
                    label = "Jenis Transaksi",
                    items = listOf("TUNAI", "KREDIT", "SAMPLE"),
                    selected = state.jenisTransaksi,
                    onSelected = { t -> onEdit { it.copy(jenisTransaksi = t) } },
                    itemLabel = { it },
                    errorText = err["jenis_transaksi"],
                )
            }
        }

        // Stok Sales Section
        if (state.rencanaId != null && state.rencanaId > 0) {
            SectionCard(title = "Stok Sales") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    when {
                        state.isLoadingStokSales -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                AppSpinner(color = AppTheme.colors.actionPrimary, strokeWidth = 2.dp)
                            }
                        }
                        state.stokSalesError != null -> {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                AppText(text = state.stokSalesError, color = AppTheme.colors.error)
                                AppTextButton(text = "Coba muat ulang stok", onClick = onRetryStokSales)
                            }
                        }
                        state.stokSalesList.isEmpty() -> {
                            AppText(text = "Tidak ada stok sales untuk rencana ini.", color = AppTheme.colors.onSurfaceVariant)
                        }
                        else -> {
                            state.stokSalesList.filter { it.kondisi == "NORMAL" }.forEach { stok ->
                                AppText(
                                    text = "• ${stok.namaProduk} (${stok.kodeBatch ?: "Batch #${stok.idBatch}"}) - Sisa: ${stok.stok} ${stok.satuan ?: ""}",
                                    style = AppTheme.typography.bodyMedium,
                                    color = AppTheme.colors.onSurface,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Details Section
        val normalStokSales = state.stokSalesList.filter { it.kondisi == "NORMAL" }
        val availableProductIds = normalStokSales.map { it.idProduk }.toSet()
        val availableProducts = if (state.rencanaId != null && state.rencanaId > 0 && !state.isLoadingStokSales && normalStokSales.isNotEmpty()) {
            val masterProds = master.products.filter { it.id in availableProductIds }
            val missingIds = availableProductIds - masterProds.map { it.id }.toSet()
            val extraProds = missingIds.mapNotNull { id ->
                normalStokSales.firstOrNull { it.idProduk == id }?.let { s ->
                    InvoiceProductOption(id = s.idProduk, name = s.namaProduk, unit = s.satuan)
                }
            }
            masterProds + extraProds
        } else {
            emptyList()
        }

        RowsSection(
            rows = state.details,
            onAdd = onAddDetail,
            onRemove = onRemoveDetail,
        ) { i, row ->
            val productDropdownEnabled = state.rencanaId != null && state.rencanaId > 0 && !state.isLoadingStokSales && availableProducts.isNotEmpty()
            val productPlaceholder = when {
                state.rencanaId == null || state.rencanaId <= 0 -> "Pilih Rencana terlebih dahulu"
                state.isLoadingStokSales -> "Memuat stok sales..."
                availableProducts.isEmpty() -> "Stok sales tidak tersedia"
                else -> "Pilih produk…"
            }

            AppDropdown(
                label = "Produk",
                items = availableProducts,
                selected = availableProducts.firstOrNull { it.id == row.produkId },
                onSelected = { p ->
                    onUpdateDetail(i, row.copy(produkId = p.id, batchId = null))
                },
                itemLabel = InvoiceProductOption::name,
                placeholder = productPlaceholder,
                errorText = err["detailInvoice.$i.id_produk"],
                enabled = productDropdownEnabled,
            )

            val availableBatches = if (productDropdownEnabled && row.produkId != null) {
                normalStokSales.filter { it.idProduk == row.produkId }
            } else {
                emptyList()
            }

            val batchDropdownEnabled = productDropdownEnabled && row.produkId != null && availableBatches.isNotEmpty()
            val batchPlaceholder = when {
                state.rencanaId == null || state.rencanaId <= 0 -> "Pilih Rencana terlebih dahulu"
                state.isLoadingStokSales -> "Memuat stok sales..."
                row.produkId == null -> "Pilih produk terlebih dahulu"
                availableBatches.isEmpty() -> "Stok batch tidak tersedia"
                else -> "Pilih batch…"
            }

            AppDropdown(
                label = "Batch",
                items = availableBatches,
                selected = availableBatches.firstOrNull { it.idBatch == row.batchId },
                onSelected = { b ->
                    onUpdateDetail(i, row.copy(batchId = b.idBatch, produkId = row.produkId ?: b.idProduk))
                },
                itemLabel = InvoiceStokSales::displayLabel,
                placeholder = batchPlaceholder,
                errorText = err["detailInvoice.$i.id_batch"],
                enabled = batchDropdownEnabled,
            )

            QuantityInputField(
                label = "Kuantitas",
                value = row.qty,
                onValueChange = { q -> onUpdateDetail(i, row.copy(qty = q)) },
                errorText = err["detailInvoice.$i.qty"],
                enabled = batchDropdownEnabled,
            )

            MoneyInputField(
                label = "Harga",
                value = row.harga.toLong(),
                onValueChange = { h -> onUpdateDetail(i, row.copy(harga = h.toDouble())) },
                errorText = err["detailInvoice.$i.harga"],
                enabled = productDropdownEnabled,
            )

            AppText(
                text = "Subtotal: ${Formatters.rupiah(row.subtotal.toLong())}",
                style = AppTheme.typography.bodyMedium,
                color = AppTheme.colors.primary,
            )
        }

        // Summary Section
        SectionCard(title = "Ringkasan") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppText(text = "Total Invoice", style = AppTheme.typography.titleMedium)
                AppText(
                    text = Formatters.rupiah(state.totalInvoice.toLong()),
                    style = AppTheme.typography.titleLarge,
                    color = AppTheme.colors.primary,
                )
            }
        }

        AppPrimaryButton(
            text = "Simpan Invoice",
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
    rows: List<T>,
    onAdd: () -> Unit,
    onRemove: (Int) -> Unit,
    rowContent: @Composable (Int, T) -> Unit,
) {
    SectionCard(title = "Detail Invoice") {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            rows.forEachIndexed { i, row ->
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppText(text = "Item #${i + 1}", style = AppTheme.typography.titleMedium)
                        if (rows.size > 1) {
                            AppIconButton(onClick = { onRemove(i) }) {
                                AppIcon(Icons.Default.Delete, contentDescription = "Hapus", tint = AppTheme.colors.error)
                            }
                        }
                    }
                    rowContent(i, row)
                }
            }
            AppTextButton(text = "+ Tambah item", onClick = onAdd)
        }
    }
}

@Preview(name = "Terang", heightDp = 1100)
@Preview(name = "Gelap", heightDp = 1100, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun InvoiceOutletFormPreview() {
    val master = InvoiceOutletMasterData(
        outlets = listOf(InvoiceOutletOption(1, "Toko Berkah Jaya")),
        plans = listOf(InvoicePlanOption(10, "Plan #10 - Area Kota", "2026-11-08", listOf(1))),
        products = listOf(InvoiceProductOption(3, "Produk A", "Pcs")),
        batches = emptyList(),
        offlineMessage = "Gagal terhubung ke server.",
    )
    MubarokAppTheme {
        AppScaffold(title = "Tambah Invoice Outlet", onBack = {}) {
            InvoiceOutletFormContent(
                state = InvoiceOutletFormUiState(
                    isLoading = false,
                    master = master,
                    rencanaId = 10,
                    outletId = 1,
                    stokSalesList = listOf(
                        InvoiceStokSales(10, 31, 3, "Produk A", "Pcs", "B31", "2027-12-31", 50, "NORMAL"),
                    ),
                    details = listOf(
                        InvoiceDetailRow(produkId = 3, batchId = 31, qty = 2, harga = 50000.0),
                    ),
                ),
                master = master,
                onSelectRencana = {},
                onEdit = {},
                onAddDetail = {},
                onRemoveDetail = {},
                onUpdateDetail = { _, _ -> },
                onSubmit = {},
                onRetryStokSales = {},
                modifier = Modifier
                    .fillMaxSize()
                    .background(AppTheme.colors.background),
            )
        }
    }
}
