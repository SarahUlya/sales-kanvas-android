package com.mhyddnn.mubarokappmobile.feature.invoice_outlet.data

import com.mhyddnn.mubarokappmobile.core.network.ApiResponse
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
}
