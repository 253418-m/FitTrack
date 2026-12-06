package com.upchiapas.fittrack
import org.junit.Test
import org.junit.Assert.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.test.*
import com.upchiapas.fittrack.features.auth.domain.*
import com.upchiapas.fittrack.features.coaching.domain.*
import com.upchiapas.fittrack.features.routines.domain.*
import com.upchiapas.fittrack.features.routines.presentation.*
import java.time.*

import com.upchiapas.fittrack.features.haptics.domain.*
@OptIn(ExperimentalCoroutinesApi::class)
class AthleteRoutineTest{
 private val a=PublicMember("a","Ana","ana")
 private val t=PublicMember("t","Luis","luis")
 private val link=CoachingRelationship("link",a,t,Instant.EPOCH,null,null,null)
 private fun row()=Routine("r","link",a,t,gymDate(),"Pecho","Pecho","Intermedio",45,RoutineStatus.PENDING,null,Instant.EPOCH,Instant.EPOCH,1,listOf(RoutineExercise("e","Press",3,12,0)))
 private inner class Repo:RoutineRepository{
  var r=row();var calls=0;var failure:String?=null;var readFail=false;var gate:CompletableDeferred<Unit>?=null
  var dates=mutableListOf<LocalDate?>()
  var lateGet:CompletableDeferred<Unit>?=null;var lateWrite:CompletableDeferred<Unit>?=null;var lateList:CompletableDeferred<Unit>?=null
  var unavailable=false
  private suspend fun late(g:CompletableDeferred<Unit>?){if(g!=null)withContext(NonCancellable){g.await()}}
  override suspend fun list(date:LocalDate?,athleteId:String?):List<Routine>{assertNull(athleteId);dates.add(date);val snapshot=r;late(lateList);if(readFail)throw RoutineFailure("OFFLINE");return listOf(snapshot).filter{date==null||date==it.scheduledDate}}
  override suspend fun get(id:String):Routine{val snapshot=r;late(lateGet);gate?.await();if(unavailable)throw RoutineFailure("FORBIDDEN");if(readFail)throw RoutineFailure("OFFLINE");return if(lateGet!=null)snapshot else r}
  var vibrations = 0
  var completedAtOverride:Instant?=null
  var created=true
  override suspend fun complete(id:String):RoutineCompletionResult{calls++;val snapshot=r;late(lateWrite);gate?.await();failure?.let{throw RoutineFailure(it)};val result=snapshot.copy(status=RoutineStatus.COMPLETED,completedAt=completedAtOverride?:Instant.now(),revision=snapshot.revision+1);if(lateWrite==null)r=result;return RoutineCompletionResult(result,created)}
  override suspend fun create(input:CreateRoutineInput):Routine=error("athlete cannot create")
  override suspend fun update(id:String,input:UpdateRoutineInput):Routine=error("athlete cannot edit")
  override suspend fun delete(id:String,revision:Int):Unit=error("athlete cannot delete")
 }
 private inner class Coach:CoachingFake(){var active:CoachingRelationship?=this@AthleteRoutineTest.link;var offline=false;override suspend fun current():CoachingRelationship?{if(offline)throw CoachingFailure("OFFLINE");return active}}
 private class Session:SessionRepository{
  override val state=MutableStateFlow<SessionState>(SessionState.Authenticated(User("a","Ana","ana","a@example.com",Role.ATHLETE),Long.MAX_VALUE))
  override suspend fun restore(){}
  override suspend fun logout(){state.value=SessionState.SignedOut()}
 }
 private fun check(block:suspend TestScope.(Repo,Coach,Session,AthleteRoutineViewModel)->Unit)=runTest{
  Dispatchers.setMain(StandardTestDispatcher(testScheduler))
  try{val r=Repo();val c=Coach();val s=Session();val v=AthleteRoutineViewModel(GetCurrentCoaching(c),GetRoutines(r),GetRoutine(r),CompleteRoutine(r),ObserveSession(s),
   confirmHaptic=ConfirmHaptic(object:Haptics {
    override val preference=kotlinx.coroutines.flow.MutableStateFlow(VibrationPreference())
    override suspend fun setEnabled(owner:String,enabled:Boolean)=Unit
    override fun confirm(owner:String){r.vibrations++}
   }))
   runCurrent();v.open("r");runCurrent();block(r,c,s,v);s.logout();runCurrent()
  }finally{Dispatchers.resetMain()}
 }
 @Test fun loadsTodayAndListWithoutAthleteParameter()=check{r,_,_,v->assertTrue(r.dates.contains(gymDate()));assertEquals(AthleteRoutinePhase.Content,v.state.value.today.phase)}
 @Test fun noLinkIsConfirmedAbsence()=check{_,c,_,v->c.active=null;v.refresh();runCurrent();assertEquals(AthleteRoutinePhase.Empty,v.state.value.relationship.phase);assertNull(v.state.value.detail.value)}
 @Test fun readErrorIsNotEmpty()=check{r,_,_,v->r.readFail=true;v.refresh();runCurrent();assertEquals(AthleteRoutinePhase.Error,v.state.value.list.phase)}
 @Test fun filterSurvivesRefresh()=check{_,_,_,v->val date=gymDate().minusDays(2);v.filter(date);runCurrent();v.refresh();runCurrent();assertEquals(date,v.state.value.date);assertEquals(AthleteRoutinePhase.Empty,v.state.value.list.phase)}
 @Test fun completeUpdatesEveryResource()=check{r,_,_,v->v.submit();runCurrent();assertEquals(1,r.calls);assertEquals(RoutineStatus.COMPLETED,v.state.value.today.value!!.first().status);assertEquals(CompletionPhase.Confirmed,v.state.value.completion);assertEquals("¡Rutina completada correctamente!",v.state.value.notice);v.submit();runCurrent();assertEquals(1,r.vibrations)}
 @Test fun newCompletionPulsesEvenWhenServerClockIsBehind()=check{r,_,_,v->
  r.completedAtOverride=Instant.now().minusSeconds(60)
  v.submit();runCurrent()
  assertEquals(RoutineStatus.COMPLETED,v.state.value.today.value!!.first().status)
  assertEquals(1,r.vibrations)
 }
 @Test fun existingCompletionConfirmsWithoutPulse()=check{r,_,_,v->
  r.created=false;v.submit();runCurrent()
  assertEquals(CompletionPhase.Confirmed,v.state.value.completion)
  assertEquals(0,r.vibrations)
 }
 @Test fun completionReturningAfterLogoutDoesNotPulse()=check{r,_,s,v->
  r.lateWrite=CompletableDeferred();v.submit();runCurrent()
  s.logout();runCurrent();r.lateWrite!!.complete(Unit);runCurrent()
  assertEquals(0,r.vibrations)
  assertNull(v.state.value.detail.value)
 }
 @Test fun ambiguousBlocksUntilObservationAndReview()=check{r,_,_,v->r.failure="TIMEOUT";v.submit();runCurrent();v.submit();assertEquals(1,r.calls);assertEquals(0,r.vibrations);r.readFail=true;v.checkResult();runCurrent();assertNotNull(v.state.value.pendingId);r.readFail=false;v.checkResult();runCurrent();assertEquals(CompletionPhase.Observed,v.state.value.completion);v.submit();assertEquals(1,r.calls);v.acknowledge();runCurrent();assertNull(v.state.value.pendingId)}
 @Test fun completedRemoteObservationDoesNotResend()=check{r,_,_,v->r.failure="TIMEOUT";v.submit();runCurrent();r.r=r.r.copy(status=RoutineStatus.COMPLETED,completedAt=Instant.now());v.checkResult();runCurrent();assertEquals(RoutineStatus.COMPLETED,v.state.value.detail.value!!.status);assertEquals(1,r.calls)}
 @Test fun doubleSubmitAndLogout()=check{r,_,s,v->r.gate=CompletableDeferred();v.submit();v.submit();runCurrent();assertEquals(1,r.calls);s.logout();runCurrent();r.gate!!.complete(Unit);runCurrent();assertNull(v.state.value.pendingId);assertNull(v.state.value.detail.value)}
 @Test fun changeLinkRevokesOldRows()=check{_,c,_,v->c.active=link.copy(id="new");v.refresh();runCurrent();assertTrue(v.state.value.list.value!!.isEmpty());assertNull(v.state.value.detail.value)}
 @Test fun futurePastAndTerminalStatesAreNotCompletable(){
  val r=row();assertTrue(canCompleteRoutine(r,link,gymDate()))
  for(status in RoutineStatus.entries.filter{it!=RoutineStatus.PENDING})assertFalse(canCompleteRoutine(r.copy(status=status),link,gymDate()))
  assertFalse(canCompleteRoutine(r.copy(scheduledDate=gymDate().plusDays(1)),link,gymDate()))
  assertFalse(canCompleteRoutine(r.copy(scheduledDate=gymDate().minusDays(1)),link,gymDate()))
 }
 @Test fun confirmedWriteAndReloadFailureAreDistinct()=check{r,_,_,v->
  r.gate=CompletableDeferred();v.submit();runCurrent();r.readFail=true;r.gate!!.complete(Unit);runCurrent()
  assertEquals(CompletionPhase.ReloadFailed,v.state.value.completion);assertEquals(1,r.calls);assertNull(v.state.value.pendingId)
 }
 @Test fun businessErrorDoesNotBecomeUncertain()=check{r,_,_,v->
  r.failure="ROUTINE_NOT_COMPLETABLE";v.submit();runCurrent();assertNull(v.state.value.pendingId);assertEquals(CompletionPhase.Idle,v.state.value.completion)
 }
 @Test fun staleDetailAfterLogoutCannotLeakIntoAnotherAccount()=check{r,_,s,v->
  r.gate=CompletableDeferred();v.open("other");runCurrent();s.logout();runCurrent()
  s.state.value=SessionState.Authenticated(User("b","Bea","bea","b@example.com",Role.ATHLETE),101);runCurrent()
  r.gate!!.complete(Unit);runCurrent();assertNull(v.state.value.detail.value);assertTrue(v.state.value.list.value.orEmpty().isEmpty())
 }
 @Test fun failedMutationRetainedAcrossRefresh()=check{r,_,_,v->
  r.failure="OFFLINE";v.submit();runCurrent();v.refresh();runCurrent();assertEquals("r",v.state.value.pendingId);v.submit();assertEquals(1,r.calls)
 }
 @Test fun lateCompletionAfterTrainerChangeDoesNotRestorePrivateData()=check{r,c,_,v->
  r.lateWrite=CompletableDeferred();v.submit();runCurrent();c.active=link.copy(id="new");v.refresh();runCurrent()
  r.lateWrite!!.complete(Unit);runCurrent();assertNull(v.state.value.detail.value);assertTrue(v.state.value.list.value.orEmpty().isEmpty());assertEquals(CompletionPhase.Confirmed,v.state.value.completion)
 }
 @Test fun lateOldDetailCannotRestoreOldLink()=check{r,c,_,v->
  r.lateGet=CompletableDeferred();v.open("r");runCurrent();c.active=link.copy(id="new");v.closeDetail();v.refresh();runCurrent()
  r.lateGet!!.complete(Unit);runCurrent();assertNull(v.state.value.detail.value);assertNull(v.state.value.selectedId)
 }
 @Test fun revokedReconciliationRequiresAcknowledgementAndAllowsAnotherRoutine()=check{r,c,_,v->
  r.failure="TIMEOUT";v.submit();runCurrent();r.unavailable=true;c.active=link.copy(id="new")
  v.checkResult();runCurrent();assertEquals(CompletionPhase.Observed,v.state.value.completion);assertNull(v.state.value.detail.value);assertNotNull(v.state.value.pendingId)
  v.acknowledge();runCurrent();assertNull(v.state.value.pendingId)
  r.unavailable=false;r.failure=null;r.r=row().copy(id="new-r",relationshipId="new");v.open("new-r");runCurrent();v.submit();runCurrent();assertEquals(2,r.calls)
 }
 @Test fun failedRevalidationPreservesUncertainty()=check{r,c,_,v->
  r.failure="TIMEOUT";v.submit();runCurrent();r.unavailable=true;c.offline=true;v.checkResult();runCurrent()
  v.acknowledge();assertEquals("r",v.state.value.pendingId);assertEquals(CompletionPhase.Uncertain,v.state.value.completion)
 }
 @Test fun successfulOldE14StillRequiresCurrentRelationship()=check{r,c,_,v->
  r.failure="TIMEOUT";v.submit();runCurrent();r.lateGet=CompletableDeferred();v.checkResult();runCurrent();c.active=link.copy(id="new")
  r.lateGet!!.complete(Unit);runCurrent();assertEquals(CompletionPhase.Observed,v.state.value.completion);assertNull(v.state.value.detail.value)
 }
 @Test fun preCompletionListCannotOverwriteConfirmedStatus()=check{r,_,_,v->
  r.lateList=CompletableDeferred();v.refresh();runCurrent();v.open("r");runCurrent();v.submit();runCurrent()
  r.lateList!!.complete(Unit);runCurrent();assertEquals(RoutineStatus.COMPLETED,v.state.value.today.value!!.first().status)
 }
 @Test fun closingDetailCancelsReadButRetainsPendingOperation()=check{r,_,_,v->
  r.failure="TIMEOUT";v.submit();runCurrent();v.closeDetail();v.leave();v.show(false);runCurrent()
  assertNull(v.state.value.selectedId);assertEquals("r",v.state.value.pendingId);assertEquals(1,r.calls)
 }
 @Test fun tabRefreshOnlyReadsVisibleResourceAndPreservesFilter()=check{r,_,_,v->
  v.show(false);v.filter(gymDate().minusDays(1));runCurrent();r.dates.clear();v.refresh();runCurrent()
  assertEquals(listOf(gymDate().minusDays(1)),r.dates)
 }
 @Test fun meridaCivilDate(){assertEquals(LocalDate.of(2026,11,27),gymDate(Clock.fixed(Instant.parse("2026-11-28T03:00:00Z"),ZoneOffset.UTC)))}
}
