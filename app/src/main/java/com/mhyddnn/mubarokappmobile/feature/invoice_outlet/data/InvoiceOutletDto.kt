package com.mhyddnn.mubarokappmobile.feature.invoice_outlet.data

import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import com.mhyddnn.mubarokappmobile.core.common.Page
import com.mhyddnn.mubarokappmobile.core.network.Meta
import com.mhyddnn.mubarokappmobile.core.sync.SyncQueueEntity
import com.mhyddnn.mubarokappmobile.feature.invoice_outlet.domain.*
import com.mhyddnn.mubarokappmobile.feature.plan.data.MasterOptionDto
import com.mhyddnn.mubarokappmobile.feature.plan.data.PlanDto
import java.math.BigDecimal

// ==================== INVOICE PAGINATION RESPONSE ====================

data class InvoiceOutletPageDto(
    val items: List<InvoiceOutletDto>? = null,
    val meta: Meta? = null,
)

// ==================== INVOICE RESPONSE ====================

data class InvoiceOutletDto(
    @SerializedName("id_invoice")
    val idInvoice: Int,

    @SerializedName("id_outlet")
    val idOutlet: Int,

    @SerializedName("id_rencana")
    val idRencana: Int,

    @SerializedName("tanggal")
    val tanggal: String,

    // Decimal dari Prisma disimpan sebagai String pada DTO respons.
    @SerializedName("total")
    val total: String,

    @SerializedName("status")
    val status: String,

    @SerializedName("jenis_transaksi")
    val jenisTransaksi: String?,

    @SerializedName("outlet")
    val outlet: InvoiceOutletRelationDto,

    @SerializedName("rencanaKanvas")
    val rencanaKanvas: InvoiceRencanaDto,

    @SerializedName("detailInvoice")
    val detailInvoice: List<InvoiceDetailDto>
)

// ==================== DETAIL INVOICE ====================

data class InvoiceDetailDto(
    @SerializedName("id_detail_invoice")
    val idDetailInvoice: Int,

    @SerializedName("id_invoice")
    val idInvoice: Int,

    @SerializedName("id_produk")
    val idProduk: Int,

    @SerializedName("id_batch")
    val idBatch: Int,

    @SerializedName("qty")
    val qty: Int,

    @SerializedName("harga")
    val harga: String,

    @SerializedName("subtotal")
    val subtotal: String,

    @SerializedName("produk")
    val produk: InvoiceProdukDto,

    @SerializedName("batch")
    val batch: InvoiceBatchDto
)

// ==================== RELATION DTO ====================

data class InvoiceOutletRelationDto(
    @SerializedName("id_outlet")
    val idOutlet: Int,

    @SerializedName("id_wilayah")
    val idWilayah: Int,

    @SerializedName("nama_outlet")
    val namaOutlet: String,

    @SerializedName("alamat")
    val alamat: String?,

    @SerializedName("no_hp")
    val noHp: String?
)

data class InvoiceRencanaDto(
    @SerializedName("id_rencana")
    val idRencana: Int,

    @SerializedName("id_karyawan")
    val idKaryawan: Int,

    @SerializedName("id_kendaraan")
    val idKendaraan: Int,

    @SerializedName("id_wilayah")
    val idWilayah: Int,

    @SerializedName("tanggal")
    val tanggal: String,

    @SerializedName("status")
    val status: String
)

data class InvoiceProdukDto(
    @SerializedName("id_produk")
    val idProduk: Int,

    @SerializedName("nama_produk")
    val namaProduk: String,

    @SerializedName("barcode")
    val barcode: String?,

    @SerializedName("satuan")
    val satuan: String?,

    @SerializedName("status")
    val status: String?
)

data class InvoiceBatchDto(
    @SerializedName("id_batch")
    val idBatch: Int,

    @SerializedName("id_produk")
    val idProduk: Int,

    @SerializedName("kode_batch")
    val kodeBatch: String?,

    @SerializedName("expired_date")
    val expiredDate: String?,

    @SerializedName("stok")
    val stok: Int
)

// ==================== STOK SALES RESPONSE ====================

data class StokSalesPageDto(
    val items: List<StokSalesDto>? = null,
    val meta: Meta? = null,
)

data class StokSalesDto(
    @SerializedName("id_stok_sales")
    val idStokSales: Int,

    @SerializedName("id_rencana")
    val idRencana: Int,

    @SerializedName("id_batch")
    val idBatch: Int,

    @SerializedName("kondisi")
    val kondisi: String,

    @SerializedName("stok")
    val stok: Int,

    @SerializedName("batch")
    val batch: StokSalesBatchDto? = null,
)

data class StokSalesBatchDto(
    @SerializedName("id_batch")
    val idBatch: Int,

    @SerializedName("kode_batch")
    val kodeBatch: String? = null,

    @SerializedName("expired_date")
    val expiredDate: String? = null,

    @SerializedName("produk")
    val produk: InvoiceProdukDto? = null,
)

// ==================== CREATE INVOICE REQUEST ====================

data class CreateInvoiceOutletRequest(
    @SerializedName("id_outlet")
    val idOutlet: Int,

    @SerializedName("id_rencana")
    val idRencana: Int,

    @SerializedName("tanggal")
    val tanggal: String,

    @SerializedName("status")
    val status: String,

    @SerializedName("detailInvoice")
    val detailInvoice: List<CreateInvoiceDetailRequest>
)

data class CreateInvoiceDetailRequest(
    @SerializedName("id_produk")
    val idProduk: Int,

    @SerializedName("id_batch")
    val idBatch: Int,

    @SerializedName("qty")
    val qty: Int,

    // Request backend menggunakan z.number(), bukan String.
    @SerializedName("harga")
    val harga: Double
)

// ==================== MAPPERS ====================

fun InvoiceOutletPageDto.toPage(): Page<InvoiceOutletDto> {
    val list = items.orEmpty()
    return Page(
        items = list,
        page = meta?.page ?: 1,
        limit = meta?.limit ?: 10,
        total = meta?.total ?: list.size,
        totalPages = meta?.totalPages ?: 1,
    )
}

fun StokSalesPageDto.toPage(): Page<StokSalesDto> {
    val list = items.orEmpty()
    return Page(
        items = list,
        page = meta?.page ?: 1,
        limit = meta?.limit ?: 10,
        total = meta?.total ?: list.size,
        totalPages = meta?.totalPages ?: 1,
    )
}

fun StokSalesDto.toDomain(): InvoiceStokSales {
    val prod = batch?.produk
    val prodId = prod?.idProduk ?: 0
    val prodName = prod?.namaProduk.orEmpty().ifBlank { if (prodId > 0) "Produk #$prodId" else "Produk" }
    return InvoiceStokSales(
        idRencana = idRencana,
        idBatch = idBatch,
        idProduk = prodId,
        namaProduk = prodName,
        satuan = prod?.satuan,
        kodeBatch = batch?.kodeBatch,
        expiredDate = batch?.expiredDate?.take(10).orEmpty(),
        stok = stok,
        kondisi = kondisi,
    )
}

fun InvoiceOutletDto.toDomain(): InvoiceOutlet = InvoiceOutlet(
    id = idInvoice,
    outletId = idOutlet,
    outletName = outlet.namaOutlet,
    outletAlamat = outlet.alamat,
    outletNoHp = outlet.noHp,
    rencanaId = idRencana,
    tanggal = (tanggal as String?).orEmpty().take(10),
    total = (total as String?).orEmpty(),
    status = (status as String?).orEmpty(),
    jenisTransaksi = jenisTransaksi,
    details = (detailInvoice as List<InvoiceDetailDto>?).orEmpty().map { detail ->
        InvoiceOutletDetail(
            id = detail.idDetailInvoice,
            produkId = detail.idProduk,
            produkName = detail.produk.namaProduk,
            satuan = detail.produk.satuan,
            batchId = detail.idBatch,
            kodeBatch = detail.batch.kodeBatch,
            expiredDate = detail.batch.expiredDate?.take(10).orEmpty(),
            qty = detail.qty,
            harga = (detail.harga as String?).orEmpty(),
            subtotal = (detail.subtotal as String?).orEmpty(),
        )
    },
)

fun NewInvoiceOutlet.toRequest(): CreateInvoiceOutletRequest = CreateInvoiceOutletRequest(
    idOutlet = outletId,
    idRencana = rencanaId,
    tanggal = tanggal,
    status = status,
    detailInvoice = details.map { detail ->
        CreateInvoiceDetailRequest(
            idProduk = detail.produkId,
            idBatch = detail.batchId,
            qty = detail.qty,
            harga = detail.harga,
        )
    },
)

private val gson = Gson()

fun SyncQueueEntity.toPendingInvoiceOutlet(): PendingInvoiceOutlet {
    val request = runCatching {
        gson.fromJson(body, CreateInvoiceOutletRequest::class.java)
    }.getOrNull()

    val outletId = request?.idOutlet
    val outletName = if (outletId != null) "Outlet #$outletId" else "Outlet"
    val tanggal = request?.tanggal.orEmpty()

    val totalStr = runCatching {
        val details = request?.detailInvoice?.takeIf { it.isNotEmpty() }
        details?.fold(BigDecimal.ZERO) { acc, item ->
            acc.add(BigDecimal.valueOf(item.harga).multiply(BigDecimal.valueOf(item.qty.toLong())))
        }?.stripTrailingZeros()?.toPlainString()
    }.getOrNull()

    return PendingInvoiceOutlet(
        id = id,
        outletName = outletName,
        tanggal = tanggal,
        total = totalStr,
        failedMessage = error.takeIf { status == SyncQueueEntity.STATUS_FAILED },
    )
}

// ==================== MASTER DATA CACHE DTO & MAPPER ====================

data class InvoiceOutletMasterCacheDto(
    val outlets: List<InvoiceOutletMasterDto>? = null,
    val plans: List<PlanDto>? = null,
    val products: List<InvoiceProdukDto>? = null,
    val batches: List<InvoiceBatchDto>? = null,
)

fun InvoiceOutletMasterCacheDto.toDomain(offlineMessage: String? = null): InvoiceOutletMasterData =
    InvoiceOutletMasterData(
        outlets = outlets.orEmpty().map { dto ->
            InvoiceOutletOption(
                id = dto.id,
                name = dto.name ?: "#${dto.id}"
            )
        },
        plans = plans.orEmpty().map { dto ->
            val outletIds = dto.detailRencana.orEmpty().mapNotNull { detail -> detail.idOutlet }
            val labelDate = dto.tanggal?.take(10) ?: "-"
            InvoicePlanOption(
                id = dto.idRencana,
                label = "Rencana #${dto.idRencana} ($labelDate)",
                tanggal = dto.tanggal?.take(10),
                outletIds = outletIds,
            )
        },
        products = products.orEmpty().map { dto ->
            InvoiceProductOption(
                id = dto.idProduk,
                name = dto.namaProduk,
                unit = dto.satuan,
            )
        },
        batches = batches.orEmpty().map { dto ->
            InvoiceBatchOption(
                id = dto.idBatch,
                produkId = dto.idProduk,
                kodeBatch = dto.kodeBatch,
                expiredDate = dto.expiredDate?.take(10).orEmpty(),
                stok = dto.stok,
            )
        },
        offlineMessage = offlineMessage,
    )

// ==================== PEMBAYARAN INVOICE DTO & MAPPER ====================

data class PembayaranInvoiceDto(
    @SerializedName("id_pembayaran")
    val idPembayaran: Int,

    @SerializedName("id_invoice")
    val idInvoice: Int,

    @SerializedName("tanggal")
    val tanggal: String,

    @SerializedName("jumlah")
    val jumlah: String,

    @SerializedName("metode")
    val metode: String,

    @SerializedName("invoice")
    val invoice: PembayaranInvoiceRelationDto? = null,
)

data class PembayaranInvoiceRelationDto(
    @SerializedName("id_invoice")
    val idInvoice: Int,

    @SerializedName("total")
    val total: String?,

    @SerializedName("status")
    val status: String?,
)

data class CreatePembayaranInvoiceRequest(
    @SerializedName("id_invoice")
    val idInvoice: Int,

    @SerializedName("tanggal")
    val tanggal: String,

    @SerializedName("jumlah")
    val jumlah: BigDecimal,

    @SerializedName("metode")
    val metode: String,
)

data class InvoiceOutletMasterDto(
    @SerializedName("id_outlet")
    val id: Int = 0,

    @SerializedName("nama_outlet")
    val name: String? = null,
)

fun PembayaranInvoiceDto.toDomain(): PembayaranInvoice = PembayaranInvoice(
    id = idPembayaran,
    invoiceId = idInvoice,
    tanggal = (tanggal as String?).orEmpty().take(10),
    jumlah = (jumlah as String?).orEmpty(),
    metode = metode,
    invoiceTotal = invoice?.total,
    invoiceStatus = invoice?.status,
)

fun NewPembayaranInvoice.toRequest(): CreatePembayaranInvoiceRequest = CreatePembayaranInvoiceRequest(
    idInvoice = invoiceId,
    tanggal = tanggal,
    jumlah = jumlah,
    metode = metode,
)

fun SyncQueueEntity.toPendingPembayaran(): PendingPembayaranInvoice {
    val request = runCatching {
        Gson().fromJson(body, CreatePembayaranInvoiceRequest::class.java)
    }.getOrNull()

    return PendingPembayaranInvoice(
        id = id,
        invoiceId = request?.idInvoice ?: 0,
        tanggal = request?.tanggal.orEmpty(),
        jumlah = request?.jumlah?.toPlainString().orEmpty(),
        metode = request?.metode.orEmpty(),
        failedMessage = error.takeIf { status == SyncQueueEntity.STATUS_FAILED },
    )
}
