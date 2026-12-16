package com.mhyddnn.mubarokappmobile.feature.invoice_outlet.data

import com.mhyddnn.mubarokappmobile.core.network.ApiResponse
import com.mhyddnn.mubarokappmobile.feature.plan.data.MasterOptionDto
import com.mhyddnn.mubarokappmobile.feature.plan.data.PlanPageDto
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface InvoiceOutletApi {

    @GET("invoice")
    suspend fun getInvoices(
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 10,
        @Query("search") search: String? = null,
    ): Response<ApiResponse<InvoiceOutletPageDto>>

    @GET("invoice/{id}")
    suspend fun getInvoice(
        @Path("id") id: Int,
    ): Response<ApiResponse<InvoiceOutletDto>>

    @POST("invoice")
    suspend fun createInvoice(
        @Header("Idempotency-Key") idempotencyKey: String,
        @Body body: CreateInvoiceOutletRequest,
    ): Response<ApiResponse<InvoiceOutletDto>>

    @GET("master/outlet")
    suspend fun getOutlets(): Response<ApiResponse<List<InvoiceOutletMasterDto>>>

    @GET("master/product")
    suspend fun getProducts(): Response<ApiResponse<List<InvoiceProdukDto>>>

    @GET("plan")
    suspend fun getPlans(
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 100,
    ): Response<ApiResponse<PlanPageDto>>

    @GET("batch-produk")
    suspend fun getBatches(): Response<ApiResponse<List<InvoiceBatchDto>>>

    @GET("stok-sales")
    suspend fun getStokSales(
        @Query("id_rencana") idRencana: Int? = null,
        @Query("kondisi") kondisi: String = "NORMAL",
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 100,
    ): Response<ApiResponse<StokSalesPageDto>>

    @GET("pembayaran-invoice")
    suspend fun getPembayaranInvoices(
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 100,
    ): Response<ApiResponse<List<PembayaranInvoiceDto>>>

    @POST("pembayaran-invoice")
    suspend fun createPembayaranInvoice(
        @Header("Idempotency-Key") idempotencyKey: String,
        @Body body: CreatePembayaranInvoiceRequest,
    ): Response<ApiResponse<PembayaranInvoiceDto>>
}
