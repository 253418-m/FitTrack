package com.upchiapas.fittrack
import org.junit.Test
import org.junit.Assert.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.test.*
import com.upchiapas.fittrack.features.routines.domain.*
import com.upchiapas.fittrack.features.routines.presentation.*
import com.upchiapas.fittrack.features.coaching.domain.*
import com.upchiapas.fittrack.features.auth.domain.*
import java.time.*

@OptIn(ExperimentalCoroutinesApi::class)
class RoutineViewModelTest {
 private val a=PublicMember("a","Ana","ana")
 private val t=PublicMember("t","Trainer","trainer")
 private val link=CoachingRelationship("link",a,t,Instant.EPOCH,null,null,null)
 private val input=CreateRoutineInput("a",LocalDate.of(2026,11,29),"Pierna","Pierna","Inicial",30,listOf(ExerciseInput("Squat",3,12,0)))
 private fun routine(revision:Int=1)=Routine("routine","link",a,t,input.scheduledDate,input.name,input.muscleGroup,input.level,30,RoutineStatus.SCHEDULED,null,Instant.EPOCH,Instant.EPOCH,revision,listOf(RoutineExercise("e","Squat",3,12,0)))
 private inner class Fake:RoutineRepository{
  var items=listOf<Routine>();var writes=0;var error:String?=null;var failRead=false;var gate:CompletableDeferred<Unit>?=null
  override suspend fun list(date:LocalDate?,athleteId:String?):List<Routine>{if(failRead)throw RoutineFailure("OFFLINE");return items.filter{(date==null||it.scheduledDate==date)&&(athleteId==null||it.athlete.id==athleteId)}}
  override suspend fun get(id:String):Routine {gate?.await();if(failRead)throw RoutineFailure("OFFLINE");return items.firstOrNull{it.id==id}?:throw RoutineFailure("ROUTINE_NOT_FOUND")}
  override suspend fun create(input:CreateRoutineInput):Routine{writes++;gate?.await();items=listOf(routine());error?.let{throw RoutineFailure(it)};return items.first()}
  override suspend fun update(id:String,input:UpdateRoutineInput):Routine{writes++;items=listOf(routine(input.expectedRevision+1));error?.let{throw RoutineFailure(it)};return items.first()}
  override suspend fun delete(id:String,revision:Int){writes++;items=emptyList();error?.let{throw RoutineFailure(it)}}
  override suspend fun complete(id:String)=routine()
 }
 private inner class Coaching:CoachingRepository{
  var fail=false
  override suspend fun athletes():List<CoachingRelationship>{if(fail)throw CoachingFailure("OFFLINE");return listOf(link)}
  override suspend fun athlete(id:String)=link
  override suspend fun trainers(query:String?)=listOf(t)
  override suspend fun trainer(id:String)=t
  override suspend fun current()=link
  override suspend fun sent()=emptyList<CoachingRequest>()
  override suspend fun received()=emptyList<CoachingRequest>()
  override suspend fun request(trainerId:String):CoachingRequest=error("unused")
  override suspend fun accept(id:String):CoachingRequest=error("unused")
  override suspend fun reject(id:String):CoachingRequest=error("unused")
  override suspend fun cancel(id:String):CoachingRequest=error("unused")
  override suspend fun end(relationshipId:String)=link
 }
 private class Session:SessionRepository{
  override val state=MutableStateFlow<SessionState>(SessionState.Authenticated(User("t","Trainer","trainer","t@example.com",Role.TRAINER),100))
  override suspend fun restore(){}
  override suspend fun logout(){state.value=SessionState.SignedOut()}
 }
 private fun vm(f:Fake,c:Coaching,s:Session)=RoutineViewModel(GetRoutines(f),GetRoutine(f),CreateRoutine(f),UpdateRoutine(f),DeleteRoutine(f),GetAthletes(c),ObserveSession(s))
 private fun check(block:suspend TestScope.(Fake,Coaching,Session,RoutineViewModel)->Unit)=runTest{
  Dispatchers.setMain(StandardTestDispatcher(testScheduler))
  try{val f=Fake();val c=Coaching();val s=Session();val v=vm(f,c,s);runCurrent();block(f,c,s,v);s.logout();runCurrent()}finally{Dispatchers.resetMain()}
 }
 @Test fun confirmedCreateUpdateDeleteNavigate()=check{f,_,_,v->
  v.save(input,null);runCurrent();assertEquals("routine",v.state.value.savedId);assertEquals(1L,v.state.value.navigationVersion)
  v.save(input,v.state.value.detail);runCurrent();assertEquals(2,v.state.value.detail!!.revision)
  v.remove(v.state.value.detail!!);runCurrent();assertNull(v.state.value.savedId);assertEquals(3,f.writes)
 }
 @Test fun uncertainSurvivesRefreshAndDoesNotRepeat()=check{f,_,_,v->
  f.error="TIMEOUT";v.save(input,null);runCurrent();assertEquals(MutationPhase.Observed,v.state.value.mutation)
  v.refresh();runCurrent();assertTrue(v.state.value.uncertain);assertNotNull(v.state.value.pending)
  v.save(input,null);assertEquals(1,f.writes);v.acknowledgeObserved();assertFalse(v.state.value.uncertain)
 }
 @Test fun confirmedWriteReloadFailureIsNotWriteFailure()=check{f,_,_,v->
  f.failRead=true;v.save(input,null);runCurrent();assertEquals(MutationPhase.ReloadFailed,v.state.value.mutation);assertEquals("routine",v.state.value.savedId)
 }
 @Test fun doubleSubmitAndLogoutCancel()=check{f,_,s,v->
  f.gate=CompletableDeferred();v.save(input,null);v.save(input,null);runCurrent();assertEquals(1,f.writes)
  s.logout();runCurrent();f.gate!!.complete(Unit);runCurrent();assertTrue(v.state.value.items.isEmpty());assertNull(v.state.value.pending)
 }
 @Test fun historicAndFailedMembershipBlockWrites()=check{f,c,_,v->
  assertFalse(v.editable(routine().copy(relationshipId="old")))
  c.fail=true;v.refresh();runCurrent();assertEquals(RoutinePhase.Error,v.state.value.membersPhase)
  v.save(input,null);v.remove(routine());runCurrent();assertEquals(0,f.writes)
 }
 @Test fun staleDetailCannotReplaceNewSelection()=check{f,_,_,v->
  f.items=listOf(routine());f.gate=CompletableDeferred();v.refresh("routine");runCurrent()
  v.refresh("other");runCurrent();f.gate!!.complete(Unit);runCurrent();assertNull(v.state.value.detail);assertEquals("other",v.state.value.detailId)
 }
 @Test fun ambiguousUpdateAndDeleteObserveWithoutClaimingSuccess()=check{f,_,_,v->
  f.items=listOf(routine());f.error="SERVICE_UNAVAILABLE"
  v.save(input,routine());runCurrent()
  assertTrue(v.state.value.notice!!.contains("versión posterior"));assertEquals(MutationPhase.Observed,v.state.value.mutation)
  v.acknowledgeObserved();v.refresh();runCurrent()
  v.remove(f.items.first());runCurrent()
  assertEquals(MutationPhase.Observed,v.state.value.mutation);assertTrue(v.state.value.notice!!.contains("revocado"))
 }
 @Test fun conflictPreservesOriginalRevisionAndNoNavigation()=check{f,_,_,v->
  f.error="VERSION_CONFLICT";v.save(input,routine());runCurrent()
  assertEquals(MutationPhase.BusinessError,v.state.value.mutation);assertEquals(0L,v.state.value.navigationVersion)
 }
 @Test fun comparisonUsesContentAndOrder() {
  assertTrue(routineMatches(routine(),input.copy(name=" Pierna ")))
  assertFalse(routineMatches(routine(),input.copy(exercises=listOf(ExerciseInput("Other",3,12,0)))))
 }
}
