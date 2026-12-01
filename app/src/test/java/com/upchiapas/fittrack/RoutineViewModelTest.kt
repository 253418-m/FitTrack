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
import com.upchiapas.fittrack.features.haptics.domain.*

@OptIn(ExperimentalCoroutinesApi::class)
class RoutineViewModelTest {
 private val a=PublicMember("a","Ana","ana")
 private val t=PublicMember("t","Trainer","trainer")
 private val link=CoachingRelationship("link",a,t,Instant.EPOCH,null,null,null)
 private val input=CreateRoutineInput("a",LocalDate.of(2026,11,29),"Pierna","Pierna","Principiante",30,listOf(ExerciseInput("Squat",3,12,0)))
 private fun routine(revision:Int=1)=Routine("routine","link",a,t,input.scheduledDate,input.name,input.muscleGroup,input.level,30,RoutineStatus.SCHEDULED,null,Instant.EPOCH,Instant.EPOCH,revision,listOf(RoutineExercise("e","Squat",3,12,0)))
 private inner class Fake:RoutineRepository{
  var pulses=0;var vibrationEnabled=true
  var items=listOf<Routine>();var writes=0;var error:String?=null;var failRead=false;var gate:CompletableDeferred<Unit>?=null
  override suspend fun list(date:LocalDate?,athleteId:String?):List<Routine>{if(failRead)throw RoutineFailure("OFFLINE");return items.filter{(date==null||it.scheduledDate==date)&&(athleteId==null||it.athlete.id==athleteId)}}
  override suspend fun get(id:String):Routine {gate?.await();if(failRead)throw RoutineFailure("OFFLINE");return items.firstOrNull{it.id==id}?:throw RoutineFailure("ROUTINE_NOT_FOUND")}
  override suspend fun create(input:CreateRoutineInput):Routine{writes++;gate?.await();items=listOf(routine());error?.let{throw RoutineFailure(it)};return items.first()}
  override suspend fun update(id:String,input:UpdateRoutineInput):Routine{writes++;items=listOf(routine(input.expectedRevision+1).copy(name=input.name));error?.let{throw RoutineFailure(it)};return items.first()}
  override suspend fun delete(id:String,revision:Int){writes++;items=emptyList();error?.let{throw RoutineFailure(it)}}
  override suspend fun complete(id:String)=RoutineCompletionResult(routine(),false)
 }
 private inner class Coaching:CoachingFake(){
  var fail=false
  override suspend fun athletes():List<CoachingRelationship>{if(fail)throw CoachingFailure("OFFLINE");return listOf(this@RoutineViewModelTest.link)}
 }
 private class Session:SessionRepository{
  override val state=MutableStateFlow<SessionState>(SessionState.Authenticated(User("t","Trainer","trainer","t@example.com",Role.TRAINER),100))
  override suspend fun restore(){}
  override suspend fun logout(){state.value=SessionState.SignedOut()}
 }
 private fun vm(f:Fake,c:Coaching,s:Session)=RoutineViewModel(GetRoutines(f),GetRoutine(f),CreateRoutine(f),UpdateRoutine(f),DeleteRoutine(f),GetAthletes(c),ObserveSession(s),ConfirmHaptic(object:Haptics {
  override val preference=MutableStateFlow(VibrationPreference())
  override suspend fun setEnabled(owner:String,enabled:Boolean){f.vibrationEnabled=enabled}
  override fun confirm(owner:String){assertEquals("t",owner);if(f.vibrationEnabled)f.pulses++}
 }))
 private fun check(block:suspend TestScope.(Fake,Coaching,Session,RoutineViewModel)->Unit)=runTest{
  Dispatchers.setMain(StandardTestDispatcher(testScheduler))
  try{val f=Fake();val c=Coaching();val s=Session();val v=vm(f,c,s);runCurrent();block(f,c,s,v);s.logout();runCurrent()}finally{Dispatchers.resetMain()}
 }
 @Test fun confirmedCreateUpdateDeleteNavigate()=check{f,_,_,v->
  v.save(input,null);runCurrent();assertEquals("routine",v.state.value.savedId);assertEquals(1L,v.state.value.navigationVersion)
  v.save(input,v.state.value.detail);runCurrent();assertEquals(2,v.state.value.detail!!.revision)
  v.remove(v.state.value.detail!!);runCurrent();assertNull(v.state.value.savedId);assertEquals(3,f.writes)
 }
 @Test fun trainerHapticsFollowConfirmedChangesOnly()=check{f,_,_,v->
  v.save(input,null);runCurrent();assertEquals(1,f.pulses)
  v.save(input,null);runCurrent();assertEquals(1,f.pulses)
  val original=v.state.value.detail!!
  v.save(input,original);runCurrent();assertEquals(1,f.pulses)
  val edited=input.copy(name="Rutina modificada")
  val beforeEdit=v.state.value.detail!!
  v.save(edited,beforeEdit);runCurrent();assertEquals(2,f.pulses)
  v.save(edited,beforeEdit);runCurrent();assertEquals(2,f.pulses)
  v.remove(v.state.value.detail!!);runCurrent();assertEquals(3,f.pulses)
  v.remove(beforeEdit);runCurrent();assertEquals(3,f.pulses)
 }
 @Test fun trainerHapticsRespectPreferenceAndFailures()=check{f,_,_,v->
  f.vibrationEnabled=false
  v.save(input,null);runCurrent();assertEquals(0,f.pulses)
  f.vibrationEnabled=true
  f.error="VERSION_CONFLICT"
  v.save(input.copy(name="Cambio"),v.state.value.detail);runCurrent();assertEquals(0,f.pulses)
  f.error="TIMEOUT"
  v.save(input,null);runCurrent();assertEquals(0,f.pulses)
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
  s.logout();runCurrent();f.gate!!.complete(Unit);runCurrent();assertTrue(v.state.value.items.isEmpty());assertNull(v.state.value.pending);assertEquals(0,f.pulses)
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
 @Test fun dateConflictBelongsToSubmittedSelectionAndClearingDoesNotWrite()=check{f,_,_,v->
  f.error="ROUTINE_DATE_CONFLICT"
  v.save(input,null);runCurrent()
  assertEquals(RoutineDateConflict(input.athleteId,input.scheduledDate),v.state.value.dateConflict)
  assertEquals(0,f.pulses)
  v.clearDateConflict()
  assertNull(v.state.value.dateConflict)
  assertNull(v.state.value.notice)
  assertEquals(1,f.writes)
 }
 @Test fun cancelledCannotEditOrDelete()=check{f,_,_,v->
  val cancelled=routine().copy(status=RoutineStatus.CANCELLED,cancelledAt=Instant.EPOCH,cancellationReason="RELATIONSHIP_ENDED")
  assertFalse(v.editable(cancelled))
  v.save(input,cancelled);v.remove(cancelled);runCurrent();assertEquals(0,f.writes)
 }
 @Test fun comparisonUsesContentAndOrder() {
  assertTrue(routineMatches(routine(),input.copy(name=" Pierna ")))
  assertFalse(routineMatches(routine(),input.copy(exercises=listOf(ExerciseInput("Other",3,12,0)))))
 }
}
