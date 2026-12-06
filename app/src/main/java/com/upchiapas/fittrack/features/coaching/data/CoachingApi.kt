package com.upchiapas.fittrack.features.coaching.data

import kotlinx.serialization.Serializable
import retrofit2.http.*
import com.upchiapas.fittrack.features.coaching.domain.*
import java.time.Instant
import java.util.UUID

@Serializable data class MemberDto(val id: String, val name: String, val username: String)
@Serializable data class RelationshipDto(val id: String, val athlete: MemberDto, val trainer: MemberDto, val started_at: String, val ended_at: String?, val ended_by: String?, val end_reason: String?)
@Serializable data class CurrentDto(val relationship: RelationshipDto?)
@Serializable data class RequestBody(val trainer_id: String)
@Serializable data class ChangeBody(val trainer_id: String, val expected_relationship_id: String)
@Serializable data class CapacityDto(val capacity_total: Int, val capacity_occupied: Int, val capacity_available: Int)
@Serializable data class TrainerProfileDto(val id: String, val name: String, val username: String, val capacity_total: Int, val capacity_occupied: Int, val capacity_available: Int, val rating_average: Double?, val review_count: Int)
@Serializable data class ReviewDto(val id: String, val author: MemberDto, val trainer_id: String, val rating: Int, val comment: String?, val created_at: String, val updated_at: String)
@Serializable data class ReviewPageDto(val items: List<ReviewDto>, val total: Int, val limit: Int, val offset: Int)
@Serializable data class MyReviewDto(val review: ReviewDto?, val eligible: Boolean)
@Serializable data class ReviewBody(val rating: Int, val comment: String?)
private fun uuid(id: String) = id.also { require(UUID.fromString(it).toString()==it) }
fun MemberDto.domain() = PublicMember(uuid(id), name, username)
fun RelationshipDto.domain() = CoachingRelationship(uuid(id), athlete.domain(), trainer.domain(), Instant.parse(started_at), ended_at?.let(Instant::parse), ended_by?.let(::uuid), end_reason?.let(RelationshipEndReason::valueOf))
fun CapacityDto.domain(): TrainerCapacity {
    require(capacity_total>=0 && capacity_occupied>=0 && capacity_available>=0 && capacity_available==capacity_total-capacity_occupied)
    return TrainerCapacity(capacity_total,capacity_occupied,capacity_available)
}
fun TrainerProfileDto.domain(): TrainerProfile {
    require(review_count>=0 && (if(review_count==0) rating_average==null else rating_average!=null && rating_average.isFinite() && rating_average in 1.0..5.0))
    return TrainerProfile(uuid(id),name,username,CapacityDto(capacity_total,capacity_occupied,capacity_available).domain(),rating_average,review_count)
}
fun ReviewDto.domain(): TrainerReview {
    require(rating in 1..5 && (comment?.let(::reviewCharacterCount) ?: 0)<=500)
    val created=Instant.parse(created_at); val updated=Instant.parse(updated_at)
    require(updated>=created)
    return TrainerReview(uuid(id),author.domain(),uuid(trainer_id),rating,comment,created,updated)
}
fun ReviewPageDto.domain(): ReviewPage {
    require(total>=0 && limit in 1..50 && offset>=0 && items.size<=limit && items.size<=total && items.map{it.id}.distinct().size==items.size)
    return ReviewPage(items.map{it.domain()},total,limit,offset)
}
fun MyReviewDto.domain() = MyReview(review?.domain(),eligible)
interface CoachingApi {
    @GET("api/v1/trainers") suspend fun trainers(@Query("query") query: String?, @Query("available_only") availableOnly: Boolean = false, @Query("sort") sort: String = "name"): List<TrainerProfileDto>
    @GET("api/v1/trainers/{id}") suspend fun trainer(@Path("id") id: String): TrainerProfileDto
    @POST("api/v1/coaching/relationships") suspend fun select(@Body body: RequestBody): RelationshipDto
    @POST("api/v1/coaching/relationships/change") suspend fun change(@Body body: ChangeBody): RelationshipDto
    @GET("api/v1/coaching/me") suspend fun current(): CurrentDto
    @GET("api/v1/coaching/athletes") suspend fun athletes(): List<RelationshipDto>
    @GET("api/v1/coaching/athletes/{id}") suspend fun athlete(@Path("id") id: String): RelationshipDto
    @POST("api/v1/coaching/relationships/{id}/end") suspend fun end(@Path("id") id: String): RelationshipDto
    @GET("api/v1/coaching/capacity") suspend fun capacity(): CapacityDto
    @GET("api/v1/trainers/{id}/reviews") suspend fun reviews(@Path("id") id: String, @Query("limit") limit: Int, @Query("offset") offset: Int): ReviewPageDto
    @GET("api/v1/trainers/{id}/reviews/me") suspend fun myReview(@Path("id") id: String): MyReviewDto
    @PUT("api/v1/trainers/{id}/reviews/me") suspend fun putReview(@Path("id") id: String, @Body body: ReviewBody): ReviewDto
    @GET("api/v1/trainers/me/reviews") suspend fun receivedReviews(@Query("limit") limit: Int, @Query("offset") offset: Int): ReviewPageDto
}
