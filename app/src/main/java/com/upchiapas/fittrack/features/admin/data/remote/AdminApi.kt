package com.upchiapas.fittrack.features.admin.data.remote

import com.upchiapas.fittrack.core.network.AuthorizedSession
import retrofit2.http.*

interface AdminApi {
    @GET("api/v1/admin/summary")
    suspend fun summary(@Tag session: AuthorizedSession): SummaryDto

    @GET("api/v1/admin/users")
    suspend fun users(@Tag session: AuthorizedSession, @Query("query") query: String?,
                      @Query("role") role: String?, @Query("status") status: String?,
                      @Query("limit") limit: Int, @Query("offset") offset: Int): PageDto

    @GET("api/v1/admin/users/{id}")
    suspend fun detail(@Tag session: AuthorizedSession, @Path("id") id: String): UserDto

    @POST("api/v1/admin/users")
    suspend fun register(@Tag session: AuthorizedSession, @Header("Idempotency-Key") key: String,
                         @Body body: RegistrationDto): ReceiptDto

    @POST("api/v1/admin/users/{id}/activation/resend")
    suspend fun resend(@Tag session: AuthorizedSession, @Path("id") id: String,
                       @Header("Idempotency-Key") key: String): ReceiptDto

    @POST("api/v1/admin/users/{id}/deactivate")
    suspend fun deactivate(@Tag session: AuthorizedSession, @Path("id") id: String,
                           @Header("Idempotency-Key") key: String, @Body reason: ReasonDto): ReceiptDto

    @POST("api/v1/admin/users/{id}/reactivate")
    suspend fun reactivate(@Tag session: AuthorizedSession, @Path("id") id: String,
                           @Header("Idempotency-Key") key: String, @Body reason: ReasonDto): ReceiptDto
}
