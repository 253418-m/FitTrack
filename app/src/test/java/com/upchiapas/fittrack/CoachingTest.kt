@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
package com.upchiapas.fittrack

import com.upchiapas.fittrack.features.coaching.data.*
import com.upchiapas.fittrack.features.coaching.domain.*
import com.upchiapas.fittrack.features.coaching.presentation.*
import com.upchiapas.fittrack.features.auth.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import kotlinx.serialization.json.Json
import okhttp3.mockwebserver.*
import okhttp3.MediaType.Companion.toMediaType
import org.junit.*
import org.junit.Assert.*
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

class CoachingTest {
 private val a="00000000-0000-4000-8000-000000000001"
 private val t="00000000-0000-4000-8000-000000000002"
 private val r="00000000-0000-4000-8000-000000000003"
 private fun member(id:String)="""{"id":"$id","name":"Ejemplo","username":"ejemplo"}"""
 private fun relation()="""{"id":"$r","athlete":${member(a)},"trainer":${member(t)},"started_at":"2026-11-28T07:00:00Z","ended_at":null,"ended_by":null,"end_reason":null}"""
 private fun repository(server:MockWebServer,client:okhttp3.OkHttpClient=okhttp3.OkHttpClient())=CoachingRepositoryImpl(Retrofit.Builder().baseUrl(server.url("/")).client(client).addConverterFactory(Json.asConverterFactory("application/json".toMediaType())).build().create(CoachingApi::class.java),Json)
 @Before fun before(){Dispatchers.setMain(StandardTestDispatcher())}
 @After fun after(){Dispatchers.resetMain()}
 @Test fun contractIdsNullableAndEndResponse()=runTest{
  MockWebServer().use{s->
   val repo=repository(s)
   s.enqueue(MockResponse().setBody(relation()));val item=repo.athlete(a)
   assertNotEquals(item.athlete.id,item.id);assertNull(item.endedAt);assertNull(item.endReason);s.takeRequest()
   s.enqueue(MockResponse().setBody(relation()));repo.end(item.id)
   assertEquals("/api/v1/coaching/relationships/$r/end",s.takeRequest().path)
   s.enqueue(MockResponse().setBody("""{"relationship":null}"""));assertNull(repo.current())
  }
 }
 @Test fun httpBusinessErrors()=runTest{
  MockWebServer().use{s->
   val repo=repository(s)
   for((status,code) in listOf(401 to "UNAUTHENTICATED",403 to "MEMBERSHIP_REQUIRED",404 to "ATHLETE_NOT_FOUND",409 to "VERSION_CONFLICT",422 to "VALIDATION_ERROR",503 to "SERVICE_UNAVAILABLE")){
    s.enqueue(MockResponse().setResponseCode(status).setBody("""{"error":{"code":"$code","message":"ignored","details":[]}}"""))
    try{repo.athletes();fail()}catch(e:CoachingFailure){assertEquals(code,e.code)}
   }
  }
 }
 @Test fun timeoutIsTypedAndInvalidResponseRejected()=runTest{
  MockWebServer().use{s->
   val client=okhttp3.OkHttpClient.Builder().addInterceptor{throw java.net.SocketTimeoutException()}.build()
   try{repository(s,client).athletes();fail()}catch(e:CoachingFailure){assertEquals("TIMEOUT",e.code)}
   s.enqueue(MockResponse().setBody("invalid-json"))
   try{repository(s).athletes();fail()}catch(e:CoachingFailure){assertEquals("INVALID_RESPONSE",e.code)}
  }
 }
 @Test fun cancellationPropagatesThroughUseCase()=runTest{
  val f=CoachingFake().apply{mutationGate=CompletableDeferred()}
  val op=launch{SelectTrainer(f)("t")};runCurrent();op.cancelAndJoin();assertTrue(op.isCancelled)
 }
 private fun vm(f:CoachingFake,s:CoachingSession)=TrainerViewModel(GetAthletes(f),GetTrainerCapacity(f),GetAthlete(f),GetReceivedReviews(f),ObserveSession(s))
 @Test fun initialDetailLoadingRetryAndLogout()=runTest{
  val f=CoachingFake();val s=CoachingSession(Role.TRAINER);val v=vm(f,s)
  assertEquals(LoadPhase.Initial,v.state.value.athletes.phase);runCurrent()
  assertEquals(1,v.state.value.athletes.value!!.size)
  f.detailGate=CompletableDeferred();v.refresh("a");runCurrent()
  assertEquals(DetailPhase.Loading,v.state.value.detailPhase);assertNull(v.state.value.detail)
  f.detailGate!!.complete(Unit);runCurrent();assertEquals("a",v.state.value.detail!!.athlete.id)
  f.detailError="ATHLETE_NOT_FOUND";v.refresh("a");runCurrent();assertEquals(DetailPhase.Unavailable,v.state.value.detailPhase)
  f.detailError="OFFLINE";v.refresh("a");runCurrent();assertEquals(DetailPhase.Error,v.state.value.detailPhase)
  f.detailError=null;v.refresh("a");runCurrent();assertEquals(DetailPhase.Content,v.state.value.detailPhase)
  s.logout();runCurrent();assertNull(v.state.value.detail);assertNull(v.state.value.athletes.value)
 }
 @Test fun independentCapacityFailureDoesNotEraseAthletes()=runTest{
  val f=CoachingFake().apply{capacityError=true};val s=CoachingSession(Role.TRAINER);val v=vm(f,s);runCurrent()
  assertEquals(LoadPhase.Content,v.state.value.athletes.phase);assertEquals(LoadPhase.Error,v.state.value.capacity.phase)
  f.capacityError=false;f.membersError=true;v.refresh();runCurrent()
  assertEquals(LoadPhase.Content,v.state.value.capacity.phase);assertEquals(LoadPhase.Error,v.state.value.athletes.phase)
  f.membersError=false;f.members=emptyList();v.refresh();runCurrent();assertTrue(v.state.value.athletes.value!!.isEmpty())
  s.logout();runCurrent()
 }
 @Test fun detailCannotShowPreviousAthlete()=runTest{
  val f=CoachingFake().apply{uncooperative=true};val s=CoachingSession(Role.TRAINER);val v=vm(f,s);runCurrent()
  f.detailGate=CompletableDeferred();v.refresh("a");runCurrent();val old=f.detailGate!!
  f.detailGate=null;v.refresh("b");runCurrent();old.complete(Unit);runCurrent()
  assertEquals("b",v.state.value.detail!!.athlete.id)
  s.logout();runCurrent()
 }
 @Test fun reviewPaginationDedupeUsesRemoteOffsetAndRetries()=runTest{
  val f=CoachingFake()
  val page=(0 until 20).map{f.review("r$it")}
  f.pages=mapOf(0 to ReviewPage(page,22,20,0),20 to ReviewPage(listOf(page.last(),f.review("r20")),22,20,20))
  val s=CoachingSession(Role.TRAINER);val v=vm(f,s);runCurrent()
  v.loadReviews(true);runCurrent();assertEquals(20,v.state.value.reviews.nextOffset)
  f.pageError=true;v.loadReviews();runCurrent();assertEquals(20,v.state.value.reviews.nextOffset);assertEquals(20,v.state.value.reviews.items.size)
  f.pageError=false;v.loadReviews();runCurrent()
  assertEquals(listOf(0,20,20),f.pageOffsets);assertEquals(22,v.state.value.reviews.nextOffset)
  assertEquals(21,v.state.value.reviews.items.size);assertEquals(22,v.state.value.reviews.total)
  v.loadReviews(true);runCurrent();assertEquals(20,v.state.value.reviews.nextOffset)
  s.logout();runCurrent()
 }
 @Test fun refreshedTrainerReviewsRejectLatePage()=runTest{
  val f=CoachingFake().apply{uncooperative=true;pageItems=(0 until 25).map{review("old$it")}}
  val s=CoachingSession(Role.TRAINER);val v=vm(f,s);runCurrent();v.loadReviews(true);runCurrent()
  f.pageGate=CompletableDeferred();v.loadReviews();runCurrent();val delayed=f.pageGate!!
  f.pageItems=listOf(f.review("fresh"));f.pageGate=null;v.loadReviews(true);runCurrent()
  delayed.complete(Unit);runCurrent()
  assertEquals(listOf("fresh"),v.state.value.reviews.items.map{it.id});assertEquals(1,v.state.value.reviews.nextOffset)
  s.logout();runCurrent()
 }
 @Test fun pendingReviewPageCannotLeakAcrossAccounts()=runTest{
  val f=CoachingFake().apply{uncooperative=true;pageGate=CompletableDeferred();pageItems=listOf(review("old"))}
  val s=CoachingSession(Role.TRAINER);val v=vm(f,s);runCurrent();v.loadReviews(true);runCurrent()
  s.logout();runCurrent();s.relogin();runCurrent();f.pageGate!!.complete(Unit);runCurrent()
  assertTrue(v.state.value.reviews.items.isEmpty());s.logout();runCurrent()
 }
}
