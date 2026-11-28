@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
package com.upchiapas.fittrack
import com.upchiapas.fittrack.features.coaching.data.*
import com.upchiapas.fittrack.features.coaching.domain.*
import com.upchiapas.fittrack.features.coaching.presentation.*
import com.upchiapas.fittrack.features.auth.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.*
import kotlinx.serialization.json.Json
import okhttp3.mockwebserver.*
import okhttp3.MediaType.Companion.toMediaType
import org.junit.Test
import org.junit.Assert.*
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

class CoachingTest {
    private val a="00000000-0000-4000-8000-000000000001"
    private val t="00000000-0000-4000-8000-000000000002"
    private val r="00000000-0000-4000-8000-000000000003"
    private fun member(id: String)="""{"id":"$id","name":"Ejemplo","username":"ejemplo"}"""
    private fun request(status: String)="""{"id":"$r","athlete":${member(a)},"trainer":${member(t)},"status":"$status","created_at":"2026-11-28T07:00:00Z","resolved_at":null}"""
    private fun relation()="""{"id":"$r","athlete":${member(a)},"trainer":${member(t)},"started_at":"2026-11-28T07:00:00Z","ended_at":null,"ended_by":null,"end_reason":null}"""
    private fun repository(server: MockWebServer, client: okhttp3.OkHttpClient = okhttp3.OkHttpClient()) = CoachingRepositoryImpl(Retrofit.Builder().baseUrl(server.url("/")).client(client).addConverterFactory(Json.asConverterFactory("application/json".toMediaType())).build().create(CoachingApi::class.java),Json)
    @Test fun contractIdsNullableAndAcceptResponse() = runTest {
        MockWebServer().use { server ->
            val repo=repository(server)
            server.enqueue(MockResponse().setBody(request("ACCEPTED")))
            assertEquals(RequestStatus.ACCEPTED,repo.accept(r).status)
            assertEquals("/api/v1/coaching/requests/$r/accept",server.takeRequest().path)
            server.enqueue(MockResponse().setBody(relation()))
            val item=repo.athlete(a)
            assertNotEquals(item.athlete.id,item.id); assertNull(item.endedAt); assertNull(item.endReason)
            server.takeRequest()
            server.enqueue(MockResponse().setBody(relation()))
            repo.end(item.id)
            assertEquals("/api/v1/coaching/relationships/$r/end",server.takeRequest().path)
            server.enqueue(MockResponse().setBody("""{"relationship":null}"""))
            assertNull(repo.current())
        }
    }
    @Test fun httpBusinessErrors() = runTest {
        MockWebServer().use { server ->
            val repo=repository(server)
            for((status,code) in listOf(401 to "UNAUTHENTICATED",403 to "MEMBERSHIP_REQUIRED",404 to "ATHLETE_NOT_FOUND",409 to "REQUEST_NOT_PENDING",422 to "VALIDATION_ERROR",503 to "SERVICE_UNAVAILABLE")) {
                server.enqueue(MockResponse().setResponseCode(status).setBody("""{"error":{"code":"$code","message":"ignored","details":[]}}"""))
                try { repo.athletes(); fail() } catch(e: CoachingFailure) { assertEquals(code,e.code) }
            }
        }
    }
    @Test fun timeoutIsTypedAndInvalidResponseRejected() = runTest {
        MockWebServer().use { server ->
            val client=okhttp3.OkHttpClient.Builder().addInterceptor { throw java.net.SocketTimeoutException() }.build()
            try { repository(server,client).athletes(); fail() } catch(e: CoachingFailure) { assertEquals("TIMEOUT",e.code) }
            server.enqueue(MockResponse().setBody("invalid-json"))
            try { repository(server).athletes(); fail() } catch(e: CoachingFailure) { assertEquals("INVALID_RESPONSE",e.code) }
        }
    }
    @Test fun cancellationPropagatesThroughUseCase() = runTest {
        val f=Fake().apply { gate=CompletableDeferred() }
        val operation=launch { ResolveRequest(f)(r,true) }
        runCurrent(); operation.cancelAndJoin()
        assertTrue(operation.isCancelled)
    }
    private inner class Fake : CoachingRepository {
        var failRead=false
        var empty=false
        var conflict=false
        var resolves=0
        var ended: String?=null
        var gate: CompletableDeferred<Unit>?=null
        val relation=Json.decodeFromString<RelationshipDto>(relation()).domain()
        override suspend fun athletes(): List<CoachingRelationship> { if(failRead) throw CoachingFailure("OFFLINE");return if(empty) emptyList() else listOf(relation) }
        override suspend fun received()= if(empty) emptyList() else listOf(Json.decodeFromString<RequestDto>(this@CoachingTest.request("PENDING")).domain())
        var detailGate: CompletableDeferred<Unit>?=null
        var detailFailure: String?=null
        override suspend fun athlete(id: String): CoachingRelationship { detailGate?.await();detailFailure?.let { throw CoachingFailure(it) }; if(failRead) throw CoachingFailure("ATHLETE_NOT_FOUND");return relation }
        override suspend fun accept(id: String): CoachingRequest { resolves++;gate?.await();if(conflict) throw CoachingFailure("REQUEST_NOT_PENDING");return received().first() }
        override suspend fun reject(id: String)=accept(id)
        override suspend fun end(relationshipId: String): CoachingRelationship { ended=relationshipId;return relation }
        override suspend fun trainers(query: String?)=emptyList<PublicMember>()
        override suspend fun trainer(id: String)=relation.trainer
        override suspend fun request(trainerId: String)=received().first()
        override suspend fun sent()=received()
        override suspend fun cancel(id: String)=received().first()
        override suspend fun current()=relation
    }
    private class Session : SessionRepository {
        override val state=MutableStateFlow<SessionState>(SessionState.Authenticated(User("owner","Coach","coach","example@example.com",Role.TRAINER),Long.MAX_VALUE))
        override suspend fun restore() {}
        override suspend fun logout() { state.value=SessionState.SignedOut() }
    }
    @Test fun viewModelLoadingDoubleActionReconciliationAndLogout() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val fake=Fake();val session=Session()
            val vm=TrainerViewModel(GetAthletes(fake),GetRequests(fake),GetAthlete(fake),ResolveRequest(fake),EndRelationship(fake),ObserveSession(session))
            runCurrent();assertEquals(1,vm.state.value.athletes.size)
            fake.gate=CompletableDeferred()
            vm.resolve(r,true);vm.resolve(r,true);runCurrent()
            assertEquals(1,fake.resolves)
            fake.gate!!.complete(Unit);runCurrent()
            assertEquals("Solicitud actualizada.",vm.state.value.message)
            vm.refresh(a);runCurrent();vm.finish();runCurrent();assertEquals(r,fake.ended)
            fake.conflict=true;vm.resolve(r,true);runCurrent();assertFalse(vm.state.value.busy)
            fake.failRead=true;vm.refresh(a);runCurrent();assertNull(vm.state.value.detail);assertTrue(vm.state.value.loadFailed)
            session.logout();runCurrent();assertTrue(vm.state.value.athletes.isEmpty())
        } finally { Dispatchers.resetMain() }
    }
    @Test fun detailTransitionsOnlyAfterConfirmedResponse() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val f=Fake();val session=Session()
            val vm=TrainerViewModel(GetAthletes(f),GetRequests(f),GetAthlete(f),ResolveRequest(f),EndRelationship(f),ObserveSession(session))
            runCurrent();f.detailGate=CompletableDeferred();vm.refresh(a);runCurrent()
            assertEquals(DetailPhase.Loading,vm.state.value.detailPhase);assertNull(vm.state.value.detail)
            f.detailGate!!.complete(Unit);runCurrent();assertEquals(DetailPhase.Content,vm.state.value.detailPhase)
            assertEquals(a,vm.state.value.detail!!.athlete.id)
            f.detailFailure="ATHLETE_NOT_FOUND";vm.refresh(a);runCurrent()
            assertEquals(DetailPhase.Unavailable,vm.state.value.detailPhase)
            f.detailFailure="OFFLINE";vm.refresh(a);runCurrent()
            assertEquals(DetailPhase.Error,vm.state.value.detailPhase);assertNull(vm.state.value.detail)
            session.logout();runCurrent()
        } finally { Dispatchers.resetMain() }
    }
    @Test fun emptyStateThenRecoverableReadError() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val f=Fake().apply { empty=true };val s=Session()
            val vm=TrainerViewModel(GetAthletes(f),GetRequests(f),GetAthlete(f),ResolveRequest(f),EndRelationship(f),ObserveSession(s))
            assertTrue(vm.state.value.loading);runCurrent()
            assertFalse(vm.state.value.loading);assertTrue(vm.state.value.athletes.isEmpty());assertFalse(vm.state.value.loadFailed)
            f.failRead=true;vm.refresh();runCurrent();assertTrue(vm.state.value.loadFailed)
            f.failRead=false;vm.refresh();runCurrent();assertFalse(vm.state.value.loadFailed)
            s.logout();runCurrent()
        } finally { Dispatchers.resetMain() }
    }
    @Test fun confirmedMutationAndFailedReloadAreDistinct() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val f=Fake();val s=Session();val vm=TrainerViewModel(GetAthletes(f),GetRequests(f),GetAthlete(f),ResolveRequest(f),EndRelationship(f),ObserveSession(s))
            runCurrent();f.gate=CompletableDeferred();vm.resolve(r,false);runCurrent();f.failRead=true;f.gate!!.complete(Unit);runCurrent()
            assertTrue(vm.state.value.message!!.startsWith("Solicitud actualizada."))
            assertTrue(vm.state.value.loadFailed);s.logout();runCurrent()
        } finally { Dispatchers.resetMain() }
    }
}
