package com.upchiapas.fittrack
import com.upchiapas.fittrack.features.routines.data.*
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.mockwebserver.*
import okhttp3.MediaType.Companion.toMediaType
import org.junit.Assert.*
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
class RoutineNetworkTest{
 @Test fun delete204AndBodylessComplete()=runTest{
  MockWebServer().use{s->s.start()
   val api=Retrofit.Builder().baseUrl(s.url("/")).addConverterFactory(Json.asConverterFactory("application/json".toMediaType())).build().create(RoutineApi::class.java)
   s.enqueue(MockResponse().setResponseCode(204));api.delete("routine",7)
   assertEquals("/api/v1/routines/routine?expected_revision=7",s.takeRequest().path)
   s.enqueue(MockResponse().setResponseCode(404))
   runCatching{api.complete("routine")}
   val request=s.takeRequest();assertEquals(0L,request.bodySize);assertEquals("POST",request.method)
  }
 }
 @Test fun athleteFilterAndDetailRoutes()=runTest{
  MockWebServer().use{s->s.start()
   val api=Retrofit.Builder().baseUrl(s.url("/")).addConverterFactory(Json.asConverterFactory("application/json".toMediaType())).build().create(RoutineApi::class.java)
   s.enqueue(MockResponse().setBody("[]"));assertTrue(api.list("2026-11-28",null).isEmpty())
   assertEquals("/api/v1/routines?scheduled_date=2026-11-28",s.takeRequest().path)
   s.enqueue(MockResponse().setResponseCode(404));runCatching{api.get("routine")}
   assertEquals("/api/v1/routines/routine",s.takeRequest().path)
  }
 }
 @Test fun createAndUpdateHaveSeparateOwnershipFields(){
  val e=listOf(ExerciseBody("Sentadillas",3,12,0))
  val create=Json.encodeToString(CreateBody.serializer(),CreateBody("athlete","2026-11-28","Pierna","Pierna","Inicial",30,e))
  val update=Json.encodeToString(UpdateBody.serializer(),UpdateBody("2026-11-28","Pierna","Pierna","Inicial",30,e,2))
  assertTrue(create.contains("athlete_id"));assertFalse(create.contains("trainer_id"))
  assertFalse(update.contains("athlete_id"));assertTrue(update.contains("expected_revision"))
 }
}
