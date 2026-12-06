package com.upchiapas.fittrack.features.routines.domain

import com.upchiapas.fittrack.features.coaching.domain.PublicMember
import java.time.*

enum class RoutineStatus { SCHEDULED, PENDING, COMPLETED, MISSED, CANCELLED }
enum class RoutineDifficulty(val label: String) { BEGINNER("Principiante"), INTERMEDIATE("Intermedio"), ADVANCED("Avanzado") }
data class RoutineExercise(val id:String,val name:String,val sets:Int,val repetitions:Int,val position:Int,val completedAt:Instant?=null)
data class ExerciseInput(val name:String,val sets:Int,val repetitions:Int,val position:Int)
data class Routine(val id:String,val relationshipId:String,val athlete:PublicMember,val trainer:PublicMember,val scheduledDate:LocalDate,val name:String,val muscleGroup:String,val level:String,val durationMinutes:Int,val status:RoutineStatus,val completedAt:Instant?,val createdAt:Instant,val updatedAt:Instant,val revision:Int,val exercises:List<RoutineExercise>,val cancelledAt:Instant?=null,val cancellationReason:String?=null)
data class CreateRoutineInput(val athleteId:String,val scheduledDate:LocalDate,val name:String,val muscleGroup:String,val level:String,val durationMinutes:Int,val exercises:List<ExerciseInput>)
data class UpdateRoutineInput(val scheduledDate:LocalDate,val name:String,val muscleGroup:String,val level:String,val durationMinutes:Int,val exercises:List<ExerciseInput>,val expectedRevision:Int)
class RoutineFailure(val code:String):Exception(code)
interface RoutineRepository {
    suspend fun list(date:LocalDate?=null,athleteId:String?=null):List<Routine>
    suspend fun get(id:String):Routine
    suspend fun create(input:CreateRoutineInput):Routine
    suspend fun update(id:String,input:UpdateRoutineInput):Routine
    suspend fun delete(id:String,revision:Int)
    suspend fun complete(id:String):RoutineCompletionResult
    suspend fun completeExercise(id:String, exerciseId:String):RoutineCompletionResult = throw RoutineFailure("UNEXPECTED")
}
fun validateRoutine(name:String,group:String,level:String,duration:Int,exercises:List<ExerciseInput>) {
    if(name.trim().length !in 1..100 || group.trim().length !in 1..100 || RoutineDifficulty.entries.none { it.label == level } || duration !in 1..1440 || exercises.size !in 1..100 || exercises.map{it.position}!=exercises.indices.toList() || exercises.any{it.name.trim().length !in 1..100 || it.sets !in 1..100 || it.repetitions !in 1..1000}) throw RoutineFailure("VALIDATION_ERROR")
}
class GetRoutines(private val r:RoutineRepository){suspend operator fun invoke(date:LocalDate?=null,athleteId:String?=null)=r.list(date,athleteId)}
class GetRoutine(private val r:RoutineRepository){suspend operator fun invoke(id:String)=r.get(id)}
class CreateRoutine(private val r:RoutineRepository){suspend operator fun invoke(i:CreateRoutineInput):Routine {validateRoutine(i.name,i.muscleGroup,i.level,i.durationMinutes,i.exercises);return r.create(i)}}
class UpdateRoutine(private val r:RoutineRepository){suspend operator fun invoke(id:String,i:UpdateRoutineInput):Routine {validateRoutine(i.name,i.muscleGroup,i.level,i.durationMinutes,i.exercises);require(i.expectedRevision>0);return r.update(id,i)}}
class DeleteRoutine(private val r:RoutineRepository){suspend operator fun invoke(id:String,revision:Int)=r.delete(id,revision)}
data class RoutineCompletionResult(val routine:Routine,val created:Boolean)

class CompleteRoutine(private val r:RoutineRepository){suspend operator fun invoke(id:String)=r.complete(id)}

class CompleteRoutineExercise(private val repository: RoutineRepository) {
    suspend operator fun invoke(id: String, exerciseId: String) = repository.completeExercise(id, exerciseId)
}
