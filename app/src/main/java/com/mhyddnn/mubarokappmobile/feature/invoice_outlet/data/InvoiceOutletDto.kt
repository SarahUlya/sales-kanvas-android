
package com.mhyddnn.mubarokappmobile.feature.invoice_outlet.data

import com.google.gson.annotations.SerializedName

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
    val expiredDate: String,

    @SerializedName("stok")
    val stok: Int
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

    @SerializedName("jenis_transaksi")
    val jenisTransaksi: String,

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
