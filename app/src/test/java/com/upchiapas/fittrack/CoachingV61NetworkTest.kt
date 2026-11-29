package com.upchiapas.fittrack

import com.upchiapas.fittrack.features.coaching.data.*
import com.upchiapas.fittrack.features.coaching.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.mockwebserver.*
import org.junit.Assert.*
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

class CoachingV61NetworkTest {
 private val id="00000000-0000-4000-8000-000000000001"
 private val link="00000000-0000-4000-8000-000000000002"
 private val member get()="""{"id":"$id","name":"Ana","username":"ana"}"""
 private val relationship get()="""{"id":"$link","athlete":$member,"trainer":$member,"started_at":"2026-11-28T07:00:00Z","ended_at":null,"ended_by":null,"end_reason":null}"""
 private val profile get()="""{"id":"$id","name":"Ana","username":"ana","capacity_total":10,"capacity_occupied":2,"capacity_available":8,"rating_average":null,"review_count":0}"""
 private val review get()="""{"id":"$link","author":$member,"trainer_id":"$id","rating":4,"comment":null,"created_at":"2026-11-28T07:00:00Z","updated_at":"2026-11-28T07:00:00Z"}"""
 private fun repo(s:MockWebServer, client:OkHttpClient=OkHttpClient()):CoachingRepository = CoachingRepositoryImpl(
  Retrofit.Builder().baseUrl(s.url("/")).client(client)
   .addConverterFactory(Json.asConverterFactory("application/json".toMediaType())).build().create(CoachingApi::class.java),Json)
 @Test fun catalogFiltersAndNullableRating()=runTest {
  MockWebServer().use { s->
   s.enqueue(MockResponse().setBody("[$profile]"))
   val result=SearchTrainers(repo(s))(" Ana ",true,TrainerSort.RATING)
   assertNull(result.single().ratingAverage)
   assertEquals(8,result.single().capacity.available)
   val q=s.takeRequest()
   assertEquals("/api/v1/trainers",q.requestUrl!!.encodedPath)
   assertEquals("Ana",q.requestUrl!!.queryParameter("query"))
   assertEquals("true",q.requestUrl!!.queryParameter("available_only"))
   assertEquals("rating",q.requestUrl!!.queryParameter("sort"))
   s.enqueue(MockResponse().setBody(profile))
   assertEquals(id,GetTrainerProfile(repo(s))(id).id)
   assertEquals("/api/v1/trainers/$id",s.takeRequest().path)
  }
 }
 @Test fun assignmentAndAtomicChangeBodies()=runTest {
  MockWebServer().use { s->
   val r=repo(s)
   s.enqueue(MockResponse().setResponseCode(201).setBody(relationship));SelectTrainer(r)(id)
   val create=s.takeRequest();assertEquals("/api/v1/coaching/relationships",create.path)
   assertEquals("""{"trainer_id":"$id"}""",create.body.readUtf8())
   s.enqueue(MockResponse().setBody(relationship));ChangeTrainer(r)(id,link)
   val change=s.takeRequest();assertEquals("/api/v1/coaching/relationships/change",change.path)
   assertEquals("""{"trainer_id":"$id","expected_relationship_id":"$link"}""",change.body.readUtf8())
  }
 }
 @Test fun reviewsNullablePaginationCapacityAndWrite()=runTest {
  MockWebServer().use { s->
   val r=repo(s)
   s.enqueue(MockResponse().setBody("""{"review":null,"eligible":true}"""))
   assertNull(GetMyReview(r)(id).review);assertEquals("/api/v1/trainers/$id/reviews/me",s.takeRequest().path)
   s.enqueue(MockResponse().setBody("""{"items":[$review],"total":7,"limit":2,"offset":4}"""))
   val page=GetTrainerReviews(r)(id,2,4);assertEquals(7,page.total)
   assertEquals("/api/v1/trainers/$id/reviews?limit=2&offset=4",s.takeRequest().path)
   s.enqueue(MockResponse().setBody("""{"items":[],"total":0,"limit":20,"offset":0}"""))
   GetReceivedReviews(r)();assertEquals("/api/v1/trainers/me/reviews?limit=20&offset=0",s.takeRequest().path)
   s.enqueue(MockResponse().setBody("""{"capacity_total":10,"capacity_occupied":2,"capacity_available":8}"""))
   assertEquals(8,GetTrainerCapacity(r)().available);assertEquals("/api/v1/coaching/capacity",s.takeRequest().path)
   s.enqueue(MockResponse().setBody(review));PutReview(r)(id,ReviewInput(4,"  "))
   val put=s.takeRequest();assertEquals("PUT",put.method)
   assertEquals("""{"rating":4,"comment":null}""",put.body.readUtf8())
  }
 }
 @Test fun businessErrorsAndAmbiguousWrites()=runTest {
  MockWebServer().use { s->
   val r=repo(s)
   for(code in listOf("TRAINER_CAPACITY_FULL","ACTIVE_RELATIONSHIP_EXISTS","VERSION_CONFLICT","RELATIONSHIP_NOT_ACTIVE","REVIEW_NOT_ELIGIBLE","TRAINER_NOT_FOUND","ATHLETE_NOT_FOUND","RELATIONSHIP_NOT_FOUND","FORBIDDEN","MEMBERSHIP_REQUIRED","VALIDATION_ERROR","FEATURE_RETIRED")) {
    s.enqueue(MockResponse().setResponseCode(409).setBody("""{"error":{"code":"$code","message":"ignored","details":[]}}"""))
    try {r.selectTrainer(id);fail()}catch(e:CoachingFailure){assertEquals(code,e.code);assertFalse(e.potentiallyAmbiguous)}
   }
   s.enqueue(MockResponse().setResponseCode(500))
   try {r.selectTrainer(id);fail()}catch(e:CoachingFailure){assertTrue(e.potentiallyAmbiguous)}
   s.enqueue(MockResponse().setBody("invalid"))
   try {r.selectTrainer(id);fail()}catch(e:CoachingFailure){assertEquals("INVALID_RESPONSE",e.code);assertTrue(e.potentiallyAmbiguous)}
   val client=OkHttpClient.Builder().addInterceptor{throw java.net.SocketTimeoutException()}.build()
   try {repo(s,client).selectTrainer(id);fail()}catch(e:CoachingFailure){assertTrue(e.potentiallyAmbiguous)}
  }
 }
 @Test fun cancellationPropagatesAndRetrofitHasNoRetiredRoutes()=runTest {
  MockWebServer().use { s->
   val api=Retrofit.Builder().baseUrl(s.url("/")).addConverterFactory(Json.asConverterFactory("application/json".toMediaType())).build().create(CoachingApi::class.java)
   val cancelled=object:CoachingApi by api {
    override suspend fun select(body:RequestBody):RelationshipDto = throw CancellationException("test")
   }
   try {CoachingRepositoryImpl(cancelled,Json).selectTrainer(id);fail()}catch(_:CancellationException){}
   val routes=CoachingApi::class.java.methods.flatMap { method -> method.annotations.mapNotNull { annotation ->
    when(annotation) {
     is retrofit2.http.GET -> annotation.value
     is retrofit2.http.POST -> annotation.value
     is retrofit2.http.PUT -> annotation.value
     else -> null
    }
   } }
   assertTrue(routes.isNotEmpty())
   assertTrue(routes.none { it.contains("coaching/requests") })
   assertEquals(0,s.requestCount)
  }
 }
 @Test fun reviewAndDtoValidation() {
  assertEquals(ReviewInput(1,null),ReviewInput(1,"  ").normalized())
  assertEquals(500,ReviewInput(5,"x".repeat(500)).normalized().comment!!.length)
  for(i in listOf(ReviewInput(0),ReviewInput(6),ReviewInput(3,"x".repeat(501)))){
   assertThrows(CoachingFailure::class.java){i.normalized()}
  }
  assertThrows(IllegalArgumentException::class.java){CapacityDto(10,2,9).domain()}
  assertThrows(IllegalArgumentException::class.java){MemberDto("bad","a","b").domain()}
  assertThrows(Exception::class.java){Json.decodeFromString<ReviewDto>(review.replace("2026-11-28T07:00:00Z","bad")).domain()}
 }
}
