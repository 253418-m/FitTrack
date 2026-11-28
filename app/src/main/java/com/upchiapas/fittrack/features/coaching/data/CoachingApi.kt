package com.upchiapas.fittrack.features.coaching.data

import kotlinx.serialization.Serializable
import retrofit2.http.*
import com.upchiapas.fittrack.features.coaching.domain.*
import java.time.Instant
import java.util.UUID

@Serializable data class MemberDto(val id: String, val name: String, val username: String)
@Serializable data class RequestDto(val id: String, val athlete: MemberDto, val trainer: MemberDto, val status: String, val created_at: String, val resolved_at: String?)
@Serializable data class RelationshipDto(val id: String, val athlete: MemberDto, val trainer: MemberDto, val started_at: String, val ended_at: String?, val ended_by: String?, val end_reason: String?)
@Serializable data class CurrentDto(val relationship: RelationshipDto?)
@Serializable data class RequestBody(val trainer_id: String)
private fun uuid(id: String) = id.also { require(UUID.fromString(it).toString()==it.lowercase()) }
fun MemberDto.domain() = PublicMember(uuid(id), name, username)
fun RequestDto.domain() = CoachingRequest(uuid(id), athlete.domain(), trainer.domain(), RequestStatus.valueOf(status), Instant.parse(created_at), resolved_at?.let(Instant::parse))
fun RelationshipDto.domain() = CoachingRelationship(uuid(id), athlete.domain(), trainer.domain(), Instant.parse(started_at), ended_at?.let(Instant::parse), ended_by?.let(::uuid), end_reason?.let(RelationshipEndReason::valueOf))
interface CoachingApi {
    @GET("api/v1/trainers") suspend fun trainers(@Query("query") query: String?): List<MemberDto>
    @GET("api/v1/trainers/{id}") suspend fun trainer(@Path("id") id: String): MemberDto
    @POST("api/v1/coaching/requests") suspend fun request(@Body body: RequestBody): RequestDto
    @GET("api/v1/coaching/requests/sent") suspend fun sent(): List<RequestDto>
    @GET("api/v1/coaching/requests/received") suspend fun received(): List<RequestDto>
    @POST("api/v1/coaching/requests/{id}/accept") suspend fun accept(@Path("id") id: String): RequestDto
    @POST("api/v1/coaching/requests/{id}/reject") suspend fun reject(@Path("id") id: String): RequestDto
    @POST("api/v1/coaching/requests/{id}/cancel") suspend fun cancel(@Path("id") id: String): RequestDto
    @GET("api/v1/coaching/me") suspend fun current(): CurrentDto
    @GET("api/v1/coaching/athletes") suspend fun athletes(): List<RelationshipDto>
    @GET("api/v1/coaching/athletes/{id}") suspend fun athlete(@Path("id") id: String): RelationshipDto
    @POST("api/v1/coaching/relationships/{id}/end") suspend fun end(@Path("id") id: String): RelationshipDto
}
