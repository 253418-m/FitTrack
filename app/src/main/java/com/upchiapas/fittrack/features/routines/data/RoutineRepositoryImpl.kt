package com.upchiapas.fittrack.features.routines.data
import com.upchiapas.fittrack.features.routines.domain.*
import com.upchiapas.fittrack.features.auth.data.ErrorBody
import kotlinx.serialization.json.Json
import kotlinx.coroutines.*
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException
import java.time.LocalDate
class RoutineRepositoryImpl(private val api:RoutineApi,private val json:Json):RoutineRepository {
 private suspend fun <T> call(block:suspend ()->T):T=try{block()}catch(e:CancellationException){throw e}
 catch(e:HttpException){val code=try{json.decodeFromString<ErrorBody>(e.response()?.errorBody()?.string().orEmpty()).error.code}catch(_:Exception){""};throw RoutineFailure(if(e.code()>=500) "SERVICE_UNAVAILABLE" else code.ifBlank{when(e.code()){401->"UNAUTHENTICATED";403->"FORBIDDEN";404->"ROUTINE_NOT_FOUND";409->"VERSION_CONFLICT";422->"VALIDATION_ERROR";in 500..599->"SERVICE_UNAVAILABLE";else->"UNEXPECTED"}})}
 catch(e:SocketTimeoutException){currentCoroutineContext().ensureActive();throw RoutineFailure("TIMEOUT")}
 catch(e:IOException){currentCoroutineContext().ensureActive();throw RoutineFailure("OFFLINE")}
 catch(e:Exception){throw RoutineFailure("INVALID_RESPONSE")}
 override suspend fun list(date:LocalDate?,athleteId:String?)=call{api.list(date?.toString(),athleteId).map{it.domain()}}
 override suspend fun get(id:String)=call{api.get(id).domain()}
 private fun List<ExerciseInput>.body()=map{ExerciseBody(it.name.trim(),it.sets,it.repetitions,it.position)}
 override suspend fun create(input:CreateRoutineInput)=call{with(input){api.create(CreateBody(athleteId,scheduledDate.toString(),name.trim(),muscleGroup.trim(),level.trim(),durationMinutes,exercises.body())).domain()}}
 override suspend fun update(id:String,input:UpdateRoutineInput)=call{with(input){api.update(id,UpdateBody(scheduledDate.toString(),name.trim(),muscleGroup.trim(),level.trim(),durationMinutes,exercises.body(),expectedRevision)).domain()}}
 override suspend fun delete(id:String,revision:Int)=call{api.delete(id,revision)}
 override suspend fun complete(id:String)=call{ completion(api.complete(id)) }
 override suspend fun completeExercise(id:String, exerciseId:String)=call{ completion(api.completeExercise(id, exerciseId)) }
 private fun completion(response:retrofit2.Response<RoutineDto>):RoutineCompletionResult {
  if(!response.isSuccessful)throw HttpException(response)
  val created=response.headers().values("X-Routine-Completion-Created").singleOrNull()=="true"
  return RoutineCompletionResult(requireNotNull(response.body()).domain(),created)
 }
}
