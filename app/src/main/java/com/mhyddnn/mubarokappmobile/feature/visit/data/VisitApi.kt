package com.mhyddnn.mubarokappmobile.feature.visit.data

import com.mhyddnn.mubarokappmobile.core.network.ApiResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/** Baca butuh `visit:read`, buat & ubah status `visit:write`. Ubah status lewat antrean (SyncWorker), bukan di sini. */
interface VisitApi {

    @GET("visit")
    suspend fun getVisits(
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 10,
    ): Response<ApiResponse<VisitPageDto>>

    @GET("visit/{id}")
    suspend fun getVisit(
        @Path("id") id: Int,
    ): Response<ApiResponse<VisitDto>>

    @POST("visit")
    suspend fun createVisit(
        @Header("Idempotency-Key") idempotencyKey: String,
        @Body body: CreateVisitRequest,
    ): Response<ApiResponse<VisitDto>>

    @PATCH("visit/{id}/update-status")
    suspend fun updateVisitStatus(
        @Path("id") id: Int,
        @Body body: UpdateVisitStatusRequest,
    ): Response<ApiResponse<VisitDto>>

    @GET("master/outlet")
    suspend fun getOutlets(): Response<ApiResponse<List<VisitOptionDto>>>
}