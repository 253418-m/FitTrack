package com.upchiapas.fittrack.features.habits.data
import com.upchiapas.fittrack.features.habits.domain.*
import com.upchiapas.fittrack.features.auth.data.ErrorBody
import com.upchiapas.fittrack.core.network.AuthorizedSession
import com.upchiapas.fittrack.features.haptics.domain.ConfirmHaptic
import com.upchiapas.fittrack.features.haptics.domain.crossedDailyGoal
import java.time.Instant
import java.time.ZoneId
import kotlinx.serialization.json.Json
import kotlinx.coroutines.*
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException
import java.time.LocalDate

class HabitRepositoryImpl(private val api:HabitApi,private val json:Json,
 private val coordinator:HabitMutationCoordinator=HabitMutationCoordinator(),
 private val session:com.upchiapas.fittrack.core.network.SessionSnapshot?=null,
 private val confirmHaptic:ConfirmHaptic?=null,
 private val now:()->Long=System::currentTimeMillis):HabitRepository {
 private suspend fun <T> write(day:HabitDay,action:String,block:suspend (AuthorizedSession?)->T):T {
  val lease=session?.current
  fun validate() {
   if(session!=null && (lease==null || lease.ownerId==null || session.current!=lease || lease.expiresAt<=now()))
    throw CancellationException("Authorized session changed")
  }
  validate()
  val key=HabitMutationKey(lease?.ownerId,day.date,action)
  return coordinator.write(key,::validate) {
   val result=block(lease?.let(::AuthorizedSession))
   currentCoroutineContext().ensureActive()
   validate()
   if(result is HabitDay && (result.date!=day.date || result.resetGeneration!=day.resetGeneration ||
     !result.exists || (day.id!=null && result.id!=day.id) || (result.revision?:0)<(day.revision?:0))) throw HabitFailure("INVALID_RESPONSE",true)
   if (action == "reset" && lastSummary?.first == lease) lastSummary = null
   lease?.ownerId?.let { owner ->
    coordinator.confirmed(owner, if (result is HabitDay) result else day, action == "reset", action)
    if (action == "manual" && result is HabitDay && result.crossedDailyGoal(day) &&
        day.date == Instant.ofEpochMilli(now()).atZone(ZoneId.of("America/Merida")).toLocalDate()) {
     confirmHaptic?.dailyGoal(owner, result) {
      val latest = coordinator.changes.value
      session?.current == lease && latest?.owner == owner && latest.date == result.date &&
          latest.generation == result.resetGeneration
     }
    }
   }
   result
  }
 }
 private suspend fun <T> call(write:Boolean=false,block:suspend ()->T):T=try{block()}catch(e:CancellationException){throw e}
 catch(e:HttpException){
  val code=try{json.decodeFromString<ErrorBody>(e.response()?.errorBody()?.string().orEmpty()).error.code}catch(_:Exception){""}
  throw HabitFailure(code.ifBlank{when(e.code()){401->"UNAUTHENTICATED";403->"FORBIDDEN";409->"VERSION_CONFLICT";422->"VALIDATION_ERROR";else->"SERVICE_UNAVAILABLE"}},write && e.code()>=500)
 }
 catch(e:SocketTimeoutException){currentCoroutineContext().ensureActive();throw HabitFailure("TIMEOUT",write)}
 catch(e:IOException){currentCoroutineContext().ensureActive();throw HabitFailure("OFFLINE",write)}
 catch(e:Exception){currentCoroutineContext().ensureActive();throw HabitFailure("INVALID_RESPONSE",write)}
 override suspend fun daily(date:LocalDate)=call{api.daily(date.toString()).domain().also{require(it.date==date)}}
 @Volatile private var lastSummary: Pair<com.upchiapas.fittrack.core.network.TokenSnapshot, HabitSummary>? = null

 override fun cachedSummary(): HabitSummary? = lastSummary?.let { (owner, summary) ->
  summary.takeIf { session?.current == owner && owner.expiresAt > now() }
 }

 override suspend fun summary(): HabitSummary {
  val owner = session?.current
  try {
   val summary = call { api.summary().domain() }
   if (owner != null && owner.ownerId != null && owner == session.current && owner.expiresAt > now())
    lastSummary = owner to summary
   return summary
  } catch (e: HabitFailure) {
   if (!e.isTemporaryHabitReadFailure() && lastSummary?.first == owner) lastSummary = null
   throw e
  }
 }
 override suspend fun save(day:HabitDay,draft:HabitDraft)=write(day,"manual"){lease->call(true){
  api.save(day.date.toString(),HabitWrite(day.id,day.revision,day.resetGeneration,draft.water,draft.sleep,draft.stretching),lease).domain().also{
   require(it.draft==draft && it.steps==day.steps)
  }
 }}
 override suspend fun steps(day:HabitDay,total:Int)=write(day,"steps"){lease->call(true){
  api.steps(day.date.toString(),HabitStepsWrite(day.id,day.revision,day.resetGeneration,total),lease).domain().also{
   require(it.draft==day.draft && it.steps>=maxOf(total,day.steps))
  }
 }}
 override suspend fun reset(day:HabitDay)=write(day,"reset"){lease->call(true){
  api.reset(day.date.toString(),requireNotNull(day.id),requireNotNull(day.revision),lease)
 }}
}
