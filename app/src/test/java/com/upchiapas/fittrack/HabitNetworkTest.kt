package com.upchiapas.fittrack
import org.junit.Test
import com.upchiapas.fittrack.core.network.SessionSnapshot
import com.upchiapas.fittrack.core.network.TokenSnapshot
import com.upchiapas.fittrack.features.haptics.domain.*
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.ZoneId
import org.junit.Assert.*
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*
import okhttp3.OkHttpClient
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.mockwebserver.*
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import com.upchiapas.fittrack.features.habits.data.*
import com.upchiapas.fittrack.features.habits.domain.*

class HabitNetworkTest {
 private fun dto(r:HabitDay)=HabitDayDto(r.exists,r.id,r.date.toString(),r.draft.water,r.draft.sleep,r.draft.stretching,r.steps,r.stepsCompleted,r.revision,r.resetGeneration,r.createdAt?.toString(),r.updatedAt?.toString(),r.completedCount,r.goalReached,r.progressPercent)
 private fun repo(s: MockWebServer, session: SessionSnapshot? = null, haptics: ConfirmHaptic? = null) =
  HabitRepositoryImpl(Retrofit.Builder().baseUrl(s.url("/")).client(OkHttpClient.Builder().retryOnConnectionFailure(false).build())
   .addConverterFactory(Json.asConverterFactory("application/json".toMediaType())).build().create(HabitApi::class.java),
   Json, session = session, confirmHaptic = haptics) {
    habitDay().date.atStartOfDay(ZoneId.of("America/Merida")).toInstant().toEpochMilli()
  }

 @Test fun queuedHabitWriteRejectsOldSessionBeforeNetworkDispatch() = runTest {
  MockWebServer().use { server ->
   val session = SessionSnapshot().apply { current = TokenSnapshot("synthetic", Long.MAX_VALUE, 2, "athlete") }
   val repository = repo(server, session)
   val result = runCatching { repository.saveQueued(habitDay(), HabitDraft(water=true), "athlete", 1) }
   assertTrue(result.exceptionOrNull() is CancellationException)
   assertEquals(0, server.requestCount)
  }
 }

 @Test fun manualMutationPulsesOnlyOnConfirmedDailyGoalCrossing() = runTest {
  MockWebServer().use { server ->
   var pulses = 0
   val haptics = ConfirmHaptic(object : Haptics {
    override val preference = MutableStateFlow(VibrationPreference())
    override suspend fun setEnabled(owner: String, enabled: Boolean) = Unit
    override fun confirm(owner: String) { pulses++ }
   })
   val session = SessionSnapshot().apply { current = TokenSnapshot("synthetic", Long.MAX_VALUE, 1, "a") }
   val repository = repo(server, session, haptics)
   val one = habitDay(exists = true, steps = 8000)
   val two = habitDay(exists = true, steps = 8000, draft = HabitDraft(true), revision = 2)
   val three = habitDay(exists = true, steps = 8000, draft = HabitDraft(true, true), revision = 3)
   val four = habitDay(exists = true, steps = 8000, draft = HabitDraft(true, true, true), revision = 4)
   fun respond(day: HabitDay) = server.enqueue(MockResponse().setBody(Json.encodeToString(dto(day))))
   respond(two)
   repository.save(one, two.draft)
   assertEquals(0, pulses)
   respond(three)
   repository.save(two, three.draft)
   assertEquals(1, pulses)
   respond(four)
   repository.save(three, four.draft)
   respond(four)
   repository.daily(four.date)
   server.enqueue(MockResponse().setResponseCode(503))
   assertTrue((runCatching { repository.save(two, three.draft) }.exceptionOrNull() as HabitFailure).ambiguous)
   assertEquals(1, pulses)
  }
 }
 @Test fun creationSendsExplicitNullAndOnlyManualFields()=runTest{
  MockWebServer().use{s->s.enqueue(MockResponse().setResponseCode(201).setBody(Json.encodeToString(dto(habitDay(exists=true,draft=HabitDraft(true,true,true))))))
   val r=SaveHabits(repo(s))(habitDay(),HabitDraft(true,true,true));assertEquals(75,r.progressPercent)
   val q=s.takeRequest();assertEquals("PUT",q.method);assertEquals("/api/v1/habits/daily/2026-11-29",q.path)
   val b=Json.parseToJsonElement(q.body.readUtf8()).jsonObject
   assertEquals(JsonNull,b["expected_id"]);assertEquals(JsonNull,b["expected_revision"]);assertEquals(JsonPrimitive(0),b["expected_reset_generation"])
   assertEquals(setOf("expected_id","expected_revision","expected_reset_generation","water_completed","sleep_completed","stretching_completed"),b.keys)
  }
 }
 @Test fun updateAndStepsUseIndependentBodies()=runTest{
  MockWebServer().use{s->val r=repo(s);val day=habitDay(exists=true,steps=8000,generation=2)
   s.enqueue(MockResponse().setBody(Json.encodeToString(dto(day))));r.save(day,day.draft)
   var q=s.takeRequest();assertFalse(q.body.readUtf8().contains("\"steps\""))
   s.enqueue(MockResponse().setBody(Json.encodeToString(dto(day))));SyncHabitSteps(r)(day,8000)
   q=s.takeRequest();assertEquals("/api/v1/habits/daily/2026-11-29/steps",q.path)
   val b=Json.parseToJsonElement(q.body.readUtf8()).jsonObject
   assertEquals(JsonPrimitive(2),b["expected_reset_generation"]);assertEquals(JsonPrimitive(8000),b["steps"]);assertFalse(b.containsKey("water_completed"))
  }
 }
 @Test fun resetUsesQueryAndConsumes204()=runTest{
  MockWebServer().use{s->s.enqueue(MockResponse().setResponseCode(204));val day=habitDay(exists=true)
   ResetHabits(repo(s))(day);val q=s.takeRequest();assertEquals("DELETE",q.method)
   assertEquals(day.id,q.requestUrl!!.queryParameter("expected_id"));assertEquals("1",q.requestUrl!!.queryParameter("expected_revision"));assertEquals(0L,q.bodySize)
  }
 }
 @Test fun absentGetAndSummaryPreserveServerStreaks()=runTest{
  MockWebServer().use{s->val row=habitDay();val api=repo(s)
   s.enqueue(MockResponse().setBody(Json.encodeToString(dto(row))));assertFalse(GetHabitDay(api)(row.date).exists);assertEquals("/api/v1/habits/daily/2026-11-29",s.takeRequest().path)
   val sum=habitSummary(row)
   val wire=HabitSummaryDto(sum.businessDate.toString(),sum.timeZone,dto(row),sum.completedCount,sum.goalReached,sum.progressPercent,3,4,11,21,
    sum.week.map{HabitWeekDto(it.date.toString(),it.state.name,dto(it.record))},emptyList())
   s.enqueue(MockResponse().setBody(Json.encodeToString(wire)));val result=GetHabitSummary(api)()
   assertEquals(11,result.currentStreak);assertEquals(21,result.bestStreak);assertEquals(7,result.week.size);assertEquals("/api/v1/habits/history",s.takeRequest().path)
  }
 }
 @Test fun conflictIsControlledAndNotAmbiguous()=runTest{
  MockWebServer().use{s->s.enqueue(MockResponse().setResponseCode(409).setBody("""{"error":{"code":"VERSION_CONFLICT","message":"Changed","details":[]}}"""))
   val e=runCatching{repo(s).save(habitDay(),HabitDraft())}.exceptionOrNull() as HabitFailure
   assertEquals("VERSION_CONFLICT",e.code);assertFalse(e.ambiguous);assertEquals(1,s.requestCount)
  }
 }
 @Test fun serverFailureIsAmbiguousAndNotRetried()=runTest{
  MockWebServer().use{s->s.enqueue(MockResponse().setResponseCode(503))
   val e=runCatching{repo(s).save(habitDay(),HabitDraft())}.exceptionOrNull() as HabitFailure
   assertTrue(e.ambiguous);assertEquals(1,s.requestCount)
  }
 }
 @Test fun malformedWriteResponseIsAmbiguous()=runTest{
  MockWebServer().use{s->s.enqueue(MockResponse().setBody("{}"))
   val e=runCatching{repo(s).save(habitDay(),HabitDraft())}.exceptionOrNull() as HabitFailure
   assertEquals("INVALID_RESPONSE",e.code);assertTrue(e.ambiguous)
  }
 }
 @Test fun cancellationPropagates()=runTest{
  MockWebServer().use{s->s.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))
   val job=launch(Dispatchers.IO){repo(s).daily(habitDay().date)}
   withContext(Dispatchers.IO){s.takeRequest()};job.cancelAndJoin();assertTrue(job.isCancelled)
  }
 }
 @Test fun wrongDateReadIsRejected()=runTest{
  MockWebServer().use{s->s.enqueue(MockResponse().setBody(Json.encodeToString(dto(habitDay().copy(date=habitDay().date.plusDays(1))))))
   assertEquals("INVALID_RESPONSE",(runCatching{repo(s).daily(habitDay().date)}.exceptionOrNull() as HabitFailure).code)
  }
 }
}
