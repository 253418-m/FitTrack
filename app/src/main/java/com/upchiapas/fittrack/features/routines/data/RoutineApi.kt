package com.upchiapas.fittrack.features.routines.data
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerialName
import retrofit2.http.*
import com.upchiapas.fittrack.features.routines.domain.*
import com.upchiapas.fittrack.features.coaching.domain.PublicMember
import java.time.*

@Serializable data class MemberDto(val id:String,val name:String,val username:String){fun domain()=PublicMember(id,name,username)}
@Serializable data class ExerciseDto(val id:String,val name:String,val sets:Int,val repetitions:Int,val position:Int,@SerialName("completed_at") val completedAt:String?=null)
@Serializable data class RoutineDto(val id:String,@SerialName("relationship_id")val relationshipId:String,val athlete:MemberDto,val trainer:MemberDto,@SerialName("scheduled_date")val scheduledDate:String,val name:String,@SerialName("muscle_group")val muscleGroup:String,val level:String,@SerialName("duration_minutes")val durationMinutes:Int,val status:String,@SerialName("completed_at")val completedAt:String?,@SerialName("created_at")val createdAt:String,@SerialName("updated_at")val updatedAt:String,val revision:Int,val exercises:List<ExerciseDto>,@SerialName("cancelled_at") val cancelledAt:String?=null,@SerialName("cancellation_reason") val cancellationReason:String?=null){
 fun domain():Routine {
    listOf(id,relationshipId,athlete.id,trainer.id).forEach{require(java.util.UUID.fromString(it).toString()==it)}
    require(revision>0 && durationMinutes in 1..1440 && exercises.isNotEmpty())
    val ordered=exercises.sortedBy{it.position};require(ordered.map{it.position}==ordered.indices.toList())
    return Routine(id,relationshipId,athlete.domain(),trainer.domain(),LocalDate.parse(scheduledDate),name,muscleGroup,level,durationMinutes,RoutineStatus.valueOf(status),completedAt?.let(Instant::parse),Instant.parse(createdAt),Instant.parse(updatedAt),revision,ordered.map{RoutineExercise(it.id,it.name,it.sets,it.repetitions,it.position,it.completedAt?.let(Instant::parse))},cancelledAt?.let(Instant::parse),cancellationReason)
 }
}
@Serializable data class ExerciseBody(val name:String,val sets:Int,val repetitions:Int,val position:Int)
@Serializable data class CreateBody(@SerialName("athlete_id")val athleteId:String,@SerialName("scheduled_date")val scheduledDate:String,val name:String,@SerialName("muscle_group")val muscleGroup:String,val level:String,@SerialName("duration_minutes")val durationMinutes:Int,val exercises:List<ExerciseBody>)
@Serializable data class UpdateBody(@SerialName("scheduled_date")val scheduledDate:String,val name:String,@SerialName("muscle_group")val muscleGroup:String,val level:String,@SerialName("duration_minutes")val durationMinutes:Int,val exercises:List<ExerciseBody>,@SerialName("expected_revision")val expectedRevision:Int)
interface RoutineApi {
 @GET("api/v1/routines") suspend fun list(@Query("scheduled_date")date:String?,@Query("athlete_id")athleteId:String?):List<RoutineDto>
 @GET("api/v1/routines/{id}") suspend fun get(@Path("id")id:String):RoutineDto
 @POST("api/v1/routines") suspend fun create(@Body input:CreateBody):RoutineDto
 @PUT("api/v1/routines/{id}") suspend fun update(@Path("id")id:String,@Body input:UpdateBody):RoutineDto
 @DELETE("api/v1/routines/{id}") suspend fun delete(@Path("id")id:String,@Query("expected_revision")revision:Int)
 @PUT("api/v1/routines/{id}/exercises/{exerciseId}/complete")
 suspend fun completeExercise(@Path("id") id:String,@Path("exerciseId") exerciseId:String,
  @Tag lease:com.upchiapas.fittrack.core.network.AuthorizedSession?=null):retrofit2.Response<RoutineDto>
 @POST("api/v1/routines/{id}/complete") suspend fun complete(@Path("id")id:String):retrofit2.Response<RoutineDto>
}
