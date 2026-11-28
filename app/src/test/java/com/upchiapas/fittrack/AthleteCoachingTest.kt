package com.upchiapas.fittrack
import org.junit.Test
import org.junit.Assert.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.test.*
import com.upchiapas.fittrack.features.coaching.domain.*
import com.upchiapas.fittrack.features.coaching.presentation.*
import com.upchiapas.fittrack.features.auth.domain.*
import java.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class AthleteCoachingTest {
    private class Fake : CoachingRepository {
        val a=PublicMember("a","Athlete","athlete");val t=PublicMember("t","Trainer","trainer")
        val relation=CoachingRelationship("relationship",a,t,Instant.EPOCH,null,null,null)
        var reads=0;var readGate: CompletableDeferred<Unit>?=null
        var link: CoachingRelationship?=null
        var history=listOf<CoachingRequest>()
        var conflict=false;var fail=false;var ambiguous=false;var sends=0;var ended="";var queries=mutableListOf<String?>()
        var gate: CompletableDeferred<Unit>?=null
        override suspend fun current(): CoachingRelationship? { reads++;readGate?.await(); if(fail) throw CoachingFailure("OFFLINE");return link }
        override suspend fun sent(): List<CoachingRequest> { if(fail) throw CoachingFailure("OFFLINE");return history }
        override suspend fun trainers(query: String?): List<PublicMember> { queries.add(query);return listOf(t) }
        override suspend fun trainer(id: String)=t
        override suspend fun request(trainerId: String): CoachingRequest {
            sends++;gate?.await()
            if(conflict) throw CoachingFailure("PENDING_REQUEST_EXISTS")
            if(ambiguous) { fail=true;throw CoachingFailure("TIMEOUT") }
            return CoachingRequest("request",a,t,RequestStatus.PENDING,Instant.EPOCH,null).also { history=listOf(it) }
        }
        override suspend fun cancel(id: String)=history.first().copy(status=RequestStatus.CANCELLED).also { history=listOf(it) }
        override suspend fun end(relationshipId: String)=relation.copy(endedAt=Instant.EPOCH).also { ended=relationshipId;link=null }
        override suspend fun received()=history
        override suspend fun accept(id: String)=history.first()
        override suspend fun reject(id: String)=history.first()
        override suspend fun athletes()=listOf(relation)
        override suspend fun athlete(id: String)=relation
    }
    private class Session : SessionRepository {
        override val state=MutableStateFlow<SessionState>(SessionState.Authenticated(User("a","Athlete","athlete","a@example.com",Role.ATHLETE),100))
        override suspend fun restore() {}
        override suspend fun logout() { state.value=SessionState.SignedOut() }
    }
    private fun vm(f: Fake,s: Session)=AthleteCoachingViewModel(GetTrainers(f),GetTrainer(f),SendRequest(f),GetSentRequests(f),CancelRequest(f),GetCurrentCoaching(f),EndRelationship(f),ObserveSession(s))
    @Test fun identicalRefreshDoesNotCancelInitialReadAndManualRefreshWorks()=runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val f=Fake();f.readGate=CompletableDeferred();val session=Session();val v=vm(f,session)
            runCurrent();v.refresh();v.refresh();runCurrent();assertEquals(1,f.reads)
            f.readGate!!.complete(Unit);runCurrent();assertTrue(v.state.value.confirmed)
            v.refresh();runCurrent();assertEquals(2,f.reads);session.logout();runCurrent()
        } finally { Dispatchers.resetMain() }
    }
    @Test fun currentEligibilityAndHistory()=runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val f=Fake();val s=Session();val v=vm(f,s);runCurrent();assertTrue(v.state.value.eligible)
            f.history=listOf(CoachingRequest("r",f.a,f.t,RequestStatus.ACCEPTED,Instant.EPOCH,Instant.EPOCH))
            v.refresh();runCurrent();assertTrue(v.state.value.eligible)
            f.link=f.relation;v.refresh();runCurrent();assertFalse(v.state.value.eligible);assertEquals("relationship",v.state.value.relationship!!.id)
            v.finish();runCurrent();assertEquals("relationship",f.ended);assertTrue(v.state.value.eligible)
            f.fail=true;v.refresh();runCurrent();assertFalse(v.state.value.eligible);s.logout();runCurrent()
        } finally { Dispatchers.resetMain() }
    }
    @Test fun sendDoubleTapCancelAndReconcileFailure()=runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val f=Fake();val s=Session();val v=vm(f,s);runCurrent();v.profile("t");runCurrent()
            f.gate=CompletableDeferred();v.send();v.send();runCurrent();assertEquals(1,f.sends)
            f.gate!!.complete(Unit);runCurrent();assertFalse(v.state.value.eligible);assertNotNull(v.state.value.pending)
            v.cancel("request");runCurrent();assertTrue(v.state.value.eligible)
            f.gate=null;f.ambiguous=true;v.send();runCurrent();assertFalse(v.state.value.confirmed)
            val calls=f.sends;v.send();runCurrent();assertEquals(calls,f.sends)
            f.fail=false;v.refresh();runCurrent();assertTrue(v.state.value.confirmed);s.logout();runCurrent()
        } finally { Dispatchers.resetMain() }
    }
    @Test fun conflictRequiresConfirmedGetAndPendingBlocksSending()=runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val f=Fake();val s=Session();val v=vm(f,s);runCurrent();v.profile("t");runCurrent()
            f.conflict=true;v.send();runCurrent();assertTrue(v.state.value.confirmed)
            f.history=listOf(CoachingRequest("other",f.a,f.t,RequestStatus.PENDING,Instant.EPOCH,null))
            v.refresh();runCurrent();v.send();runCurrent();assertEquals(1,f.sends);assertFalse(v.state.value.eligible)
            s.logout();runCurrent()
        } finally { Dispatchers.resetMain() }
    }
    @Test fun logoutDiscardsPendingMutationResponse()=runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val f=Fake();val s=Session();val v=vm(f,s);runCurrent();v.profile("t");runCurrent()
            f.gate=CompletableDeferred();v.send();runCurrent();s.logout();runCurrent()
            f.gate!!.complete(Unit);runCurrent();assertNull(v.state.value.pending);assertFalse(v.state.value.confirmed)
        } finally { Dispatchers.resetMain() }
    }
    @Test fun debounceAndSameAccountReloginClearState()=runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val f=Fake();val s=Session();val v=vm(f,s);runCurrent()
            v.query("");advanceTimeBy(301);runCurrent();assertNull(f.queries.last())
            v.query("old");advanceTimeBy(100);v.query("@trainer");advanceTimeBy(301);runCurrent()
            assertEquals(listOf(null,"trainer"),f.queries)
            s.logout();runCurrent();assertTrue(v.state.value.catalog.isEmpty())
            s.state.value=SessionState.Authenticated(User("a","Athlete","athlete","a@example.com",Role.ATHLETE),200)
            runCurrent();assertTrue(v.state.value.catalog.isEmpty())
            s.logout();runCurrent()
        } finally { Dispatchers.resetMain() }
    }
}
