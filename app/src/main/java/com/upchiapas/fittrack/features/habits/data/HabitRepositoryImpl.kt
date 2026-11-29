package com.upchiapas.fittrack.features.habits.data
import com.upchiapas.fittrack.features.habits.domain.*
import com.upchiapas.fittrack.features.auth.data.ErrorBody
import kotlinx.serialization.json.Json
import kotlinx.coroutines.*
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException
import java.time.LocalDate

class HabitRepositoryImpl(private val api:HabitApi,private val json:Json):HabitRepository {
 private suspend fun <T> call(write:Boolean=false,block:suspend ()->T):T=try{block()}catch(e:CancellationException){throw e}
 catch(e:HttpException){
  val code=try{json.decodeFromString<ErrorBody>(e.response()?.errorBody()?.string().orEmpty()).error.code}catch(_:Exception){""}
  throw HabitFailure(code.ifBlank{when(e.code()){401->"UNAUTHENTICATED";403->"FORBIDDEN";409->"VERSION_CONFLICT";422->"VALIDATION_ERROR";else->"SERVICE_UNAVAILABLE"}},write && e.code()>=500)
 }
 catch(e:SocketTimeoutException){currentCoroutineContext().ensureActive();throw HabitFailure("TIMEOUT",write)}
 catch(e:IOException){currentCoroutineContext().ensureActive();throw HabitFailure("OFFLINE",write)}
 catch(e:Exception){currentCoroutineContext().ensureActive();throw HabitFailure("INVALID_RESPONSE",write)}
 override suspend fun daily(date:LocalDate)=call{api.daily(date.toString()).domain().also{require(it.date==date)}}
 override suspend fun summary()=call{api.summary().domain()}
 override suspend fun save(day:HabitDay,draft:HabitDraft)=call(true){
  api.save(day.date.toString(),HabitWrite(day.id,day.revision,day.resetGeneration,draft.water,draft.sleep,draft.stretching)).domain()
 }
 override suspend fun steps(day:HabitDay,total:Int)=call(true){api.steps(day.date.toString(),HabitStepsWrite(day.id,day.revision,day.resetGeneration,total)).domain()}
 override suspend fun reset(day:HabitDay)=call(true){api.reset(day.date.toString(),requireNotNull(day.id),requireNotNull(day.revision))}
}
