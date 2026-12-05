
package com.mhyddnn.mubarokappmobile.feature.invoice_outlet.data

import com.mhyddnn.mubarokappmobile.core.network.ApiResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

interface InvoiceOutletApi {

    @GET("invoice")
    suspend fun getInvoices(): Response<ApiResponse<List<InvoiceOutletDto>>>

    @GET("invoice/{id}")
    suspend fun getInvoice(
        @Path("id") id: Int
    ): Response<ApiResponse<InvoiceOutletDto>>

    @POST("invoice")
    suspend fun createInvoice(
        @Body body: CreateInvoiceOutletRequest
    ): Response<ApiResponse<InvoiceOutletDto>>
}
