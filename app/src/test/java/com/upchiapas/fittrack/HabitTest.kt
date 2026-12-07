package com.upchiapas.fittrack
import org.junit.Test
import org.junit.Assert.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.test.*
import com.upchiapas.fittrack.features.auth.domain.*
import com.upchiapas.fittrack.features.habits.domain.*
import com.upchiapas.fittrack.features.habits.presentation.*
import java.time.*

fun habitDay(date:LocalDate=LocalDate.of(2026,11,29),exists:Boolean=false,draft:HabitDraft=HabitDraft(),steps:Int=0,generation:Int=0,revision:Int=1):HabitDay{
 val count=listOf(draft.water,draft.sleep,draft.stretching,steps>=8000).count{it}
 return HabitDay(exists,if(exists)"00000000-0000-4000-8000-000000000001" else null,date,draft,steps,steps>=8000,
  if(exists)revision else null,generation,if(exists)Instant.EPOCH else null,if(exists)Instant.EPOCH.plusSeconds(revision.toLong()) else null,count,count>=3,count*25)
}
fun habitSummary(day:HabitDay):HabitSummary{
 val monday=day.date.minusDays(day.date.dayOfWeek.value-1L)
 return HabitSummary(day.date,"America/Merida",day,day.completedCount,day.goalReached,day.progressPercent,3,4,if(day.goalReached)12 else 11,21,
  (0L..6L).map{val d=monday.plusDays(it);HabitWeekDay(d,when{d>day.date->HabitWeekState.FUTURE;d==day.date->if(day.goalReached)HabitWeekState.TODAY_REACHED else HabitWeekState.TODAY_PENDING;else->HabitWeekState.PAST_REACHED},if(d==day.date)day else habitDay(d))},listOf(day).filter{it.exists})
}
@OptIn(ExperimentalCoroutinesApi::class)
class HabitTest{
 private class Session:SessionRepository{
  override val state=MutableStateFlow<SessionState>(SessionState.Authenticated(User("a","Ana","ana","a@example.com",Role.ATHLETE),100))
  override suspend fun restore(){}
  override suspend fun logout(){state.value=SessionState.SignedOut()}
 }
 private class Repo:HabitRepository{
  var row=habitDay();var summaries=0;var reads=0;var writes=0;var resets=0
  var readFail=false;var afterSaveFail=false;var failure:HabitFailure?=null;var committedLost=false
  var readGate:CompletableDeferred<Unit>?=null;var writeGate:CompletableDeferred<Unit>?=null;var checkGate:CompletableDeferred<Unit>?=null
  override suspend fun summary():HabitSummary{summaries++;val snapshot=row;val gate=readGate;if(gate!=null)withContext(NonCancellable){gate.await()};if(readFail)throw HabitFailure("OFFLINE");return habitSummary(snapshot)}
  override suspend fun daily(date:LocalDate):HabitDay{reads++;val gate=checkGate;if(gate!=null)gate.await();if(readFail)throw HabitFailure("OFFLINE");return if(row.date==date)row else habitDay(date)}
  override suspend fun save(day:HabitDay,draft:HabitDraft):HabitDay{
   writes++;val result=habitDay(day.date,true,draft,day.steps,day.resetGeneration,(day.revision?:0)+1)
   val gate=writeGate;if(gate!=null)withContext(NonCancellable){gate.await()}
   if(failure==null || committedLost)row=result
   failure?.let{throw it};if(afterSaveFail)readFail=true
   return result
  }
  override suspend fun reset(day:HabitDay){resets++;failure?.let{throw it};row=habitDay(day.date,generation=day.resetGeneration+1);if(afterSaveFail)readFail=true}
  override suspend fun steps(day:HabitDay,total:Int):HabitDay{row=habitDay(day.date,true,day.draft,maxOf(day.steps,total),day.resetGeneration,(day.revision?:0)+1);return row}
 }
 private fun test(block:suspend TestScope.(Repo,Session,HabitViewModel)->Unit)=runTest{
  Dispatchers.setMain(StandardTestDispatcher(testScheduler))
  try{val r=Repo();val s=Session();val v=HabitViewModel(GetHabitSummary(r),GetHabitDay(r),SaveHabits(r),ResetHabits(r),ObserveSession(s))
   runCurrent();block(r,s,v);s.logout();runCurrent()
  }finally{Dispatchers.resetMain()}
 }
 @Test fun midnightClearsYesterdayOfflineAndLoadsNewDayOnRetry()=runTest{
  Dispatchers.setMain(StandardTestDispatcher(testScheduler))
  val scheduler=testScheduler
  val start=Instant.parse("2026-11-30T05:59:59Z")
  val clock=object:Clock(){
   override fun getZone():ZoneId=ZoneOffset.UTC
   override fun withZone(zone:ZoneId):Clock=Clock.fixed(instant(),zone)
   override fun instant():Instant=start.plusMillis(scheduler.currentTime)
  }
  val r=Repo()
  val session=Session()
  val yesterday=r.row.date
  r.row=habitDay(yesterday,true,HabitDraft(true,true,true),8000)
  try {
   val vm=HabitViewModel(GetHabitSummary(r),GetHabitDay(r),SaveHabits(r),ResetHabits(r),ObserveSession(session),clock=clock)
   runCurrent()
   assertEquals(4,vm.state.value.confirmed?.completedCount)
   r.readFail=true
   advanceTimeBy(1000)
   runCurrent()
   assertNull(vm.state.value.confirmed)
   assertNull(vm.state.value.draft)
   assertEquals(12,vm.state.value.summary?.currentStreak)
   assertFalse(vm.state.value.summaryFresh)
   assertEquals(7,vm.state.value.summary?.week?.size)
   assertNotNull(vm.state.value.readError)
   advanceTimeBy(Duration.ofHours(2).toMillis())
   repeat(2) { vm.refresh(); runCurrent() }
   assertNull(vm.state.value.confirmed)
   assertEquals(12,vm.state.value.summary?.currentStreak)
   assertFalse(vm.state.value.canEdit)
   r.readFail=false
   vm.refresh()
   runCurrent()
   assertNull("Yesterday's response must stay hidden",vm.state.value.confirmed)
   r.row=habitDay(yesterday.plusDays(1))
   vm.refresh()
   runCurrent()
   assertEquals(yesterday.plusDays(1),vm.state.value.confirmed?.date)
   assertEquals(0,vm.state.value.confirmed?.completedCount)
   assertEquals(0,r.writes)
   assertEquals(0,r.resets)
  } finally {
   session.logout()
   runCurrent()
   Dispatchers.resetMain()
  }
 }
 @Test fun offlineSaveQueuesTwoConsecutiveDraftsAndKeepsTheConfirmedDay()=runTest{
  Dispatchers.setMain(StandardTestDispatcher(testScheduler))
  val repo=Repo().apply{readFail=true}
  val session=Session()
  val rows=MutableStateFlow<PendingHabits?>(null)
  val edits=object:OfflineHabitEdits{
   override suspend fun cached(owner:String)=habitSummary(repo.row)
   override fun edits(owner:String,day:HabitDay)=rows
   override suspend fun enqueue(owner:String,day:HabitDay,from:HabitDraft,to:HabitDraft){
    rows.value=PendingHabits(day.date,to,null)
   }
   override suspend fun discard(owner:String,day:LocalDate){rows.value=null}
  }
  try{
   val clock=Clock.fixed(Instant.parse("2026-11-29T18:00:00Z"),ZoneOffset.UTC)
   val vm=HabitViewModel(GetHabitSummary(repo),GetHabitDay(repo),SaveHabits(repo),ResetHabits(repo),
    ObserveSession(session),clock=clock,offline=edits)
   runCurrent()
   assertTrue(vm.state.value.canEdit)
   vm.edit(0,true);vm.submit();runCurrent()
   assertEquals(HabitDraft(water=true),vm.state.value.queued?.values)
   vm.edit(1,true);vm.edit(2,true);vm.submit();runCurrent()
   assertEquals(HabitDraft(true,true,true),vm.state.value.queued?.values)
   assertEquals(0,vm.state.value.confirmed?.completedCount)
   assertEquals(0,repo.writes)
   session.logout();runCurrent()
   assertNull(vm.state.value.queued)
  }finally{Dispatchers.resetMain()}
 }
 private fun HabitViewModel.all(){edit(0,true);edit(1,true);edit(2,true)}
 @Test fun absentAndStreakAreConfirmedBackendValues()=test{r,_,v->assertFalse(v.state.value.confirmed!!.exists);assertEquals(11,v.state.value.summary!!.currentStreak);assertEquals(21,v.state.value.summary!!.bestStreak);assertEquals(1,r.summaries)}
 @Test fun draftDoesNotChangeConfirmedProgress()=test{_,_,v->v.all();assertTrue(v.state.value.dirty);assertEquals(0,v.state.value.confirmed!!.completedCount)}
 @Test fun savesThreeAndPreservesSteps()=test{r,_,v->r.row=habitDay(exists=true,steps=8000);v.refresh();runCurrent();v.all();v.submit();runCurrent();assertEquals(4,v.state.value.confirmed!!.completedCount);assertEquals(8000,r.row.steps);assertEquals(1,r.writes)}
 @Test fun threeOfFourIsSeventyFive()=test{r,_,v->v.all();v.submit();runCurrent();assertEquals(75,r.row.progressPercent);assertTrue(r.row.goalReached);assertEquals(12,v.state.value.summary!!.currentStreak)}
 @Test fun businessErrorPreservesDraft()=test{r,_,v->r.failure=HabitFailure("VALIDATION_ERROR");v.all();v.submit();runCurrent();assertEquals(HabitPhase.SaveError,v.state.value.phase);assertTrue(v.state.value.draft!!.water);assertNull(v.state.value.pending)}
 @Test fun uncertainNeverResendsUntilObservationAndReview()=test{r,_,v->
  r.failure=HabitFailure("TIMEOUT",true);r.committedLost=true;v.all();v.submit();runCurrent();assertEquals(HabitPhase.Uncertain,v.state.value.phase)
  v.submit();assertEquals(1,r.writes);r.readFail=true;v.checkResult();runCurrent();assertNotNull(v.state.value.pending);assertFalse(v.state.value.observed)
  r.readFail=false;v.checkResult();runCurrent();assertEquals(HabitPhase.Observed,v.state.value.phase);assertEquals(3,v.state.value.confirmed!!.completedCount)
  v.submit();assertEquals(1,r.writes);v.acknowledge();assertNull(v.state.value.pending)
 }
 @Test fun conflictRequiresExplicitRebase()=test{r,_,v->
  r.failure=HabitFailure("VERSION_CONFLICT");v.all();v.submit();runCurrent()
  assertEquals(HabitPhase.Conflict,v.state.value.phase);assertTrue(v.state.value.observed);assertNotNull(v.state.value.pending)
  r.failure=null;v.acknowledge(true);assertTrue(v.state.value.dirty);assertEquals(1,r.writes);v.submit();runCurrent();assertEquals(2,r.writes)
 }
 @Test fun doubleSubmitAndNavigationKeepOperation()=test{r,_,v->
  r.writeGate=CompletableDeferred();v.all();v.submit();v.submit();runCurrent();assertEquals(1,r.writes)
  v.leave();assertNotNull(v.state.value.pending);r.writeGate!!.complete(Unit);runCurrent();assertNull(v.state.value.pending);assertEquals(3,v.state.value.confirmed!!.completedCount)
 }
 @Test fun logoutDropsLateMutation()=test{r,s,v->
  r.writeGate=CompletableDeferred();v.all();v.submit();runCurrent();s.logout();runCurrent();r.writeGate!!.complete(Unit);runCurrent()
  assertNull(v.state.value.confirmed);assertNull(v.state.value.pending)
 }
 @Test fun differentAccountNeverReceivesOldWrite()=test{r,s,v->
  r.writeGate=CompletableDeferred();v.all();v.submit();runCurrent()
  r.row=habitDay(steps=12);s.state.value=SessionState.Authenticated(User("b","B","b","b@example.com",Role.ATHLETE),200);runCurrent()
  r.writeGate!!.complete(Unit);runCurrent();assertEquals(12,v.state.value.confirmed!!.steps);assertEquals(0,v.state.value.confirmed!!.completedCount)
 }
 @Test fun dateChangeBlocksOldDraft()=test{r,_,v->
  v.all();r.row=habitDay(date=r.row.date.plusDays(1));v.submit();runCurrent()
  assertEquals(0,r.writes);assertEquals(HabitPhase.Conflict,v.state.value.phase);assertEquals(r.row.date,v.state.value.confirmed!!.date)
  v.acknowledge(true);assertFalse(v.state.value.dirty)
 }
 @Test fun oldReadCannotOverwriteConfirmedWrite()=test{r,_,v->
  r.readGate=CompletableDeferred();val gate=r.readGate!!;v.refresh();runCurrent();v.leave();r.readGate=null
  v.all();v.submit();runCurrent();assertEquals(3,v.state.value.confirmed!!.completedCount)
  gate.complete(Unit);runCurrent();assertEquals(3,v.state.value.confirmed!!.completedCount)
 }
 @Test fun confirmedWriteSurvivesReloadFailure()=test{r,_,v->
  r.afterSaveFail=true;v.all();v.submit();runCurrent()
  assertEquals(HabitPhase.ReloadFailed,v.state.value.phase);assertEquals(3,v.state.value.confirmed!!.completedCount);assertNull(v.state.value.pending)
  r.readFail=false;v.refresh();runCurrent();assertTrue(v.state.value.summaryFresh)
 }
 @Test fun resetIsConfirmedAndRecalculatesSummary()=test{r,_,v->
  r.row=habitDay(exists=true,draft=HabitDraft(true,true,true));v.refresh();runCurrent();v.submit(true);runCurrent()
  assertEquals(1,r.resets);assertFalse(v.state.value.confirmed!!.exists);assertEquals(1,v.state.value.confirmed!!.resetGeneration);assertEquals(1L,v.state.value.resetVersion)
 }
 @Test fun cannotResetAbsent()=test{r,_,v->v.submit(true);runCurrent();assertEquals(0,r.resets)}
 @Test fun resetReloadFailureDoesNotRestoreOldValues()=test{r,_,v->
  r.row=habitDay(exists=true);v.refresh();runCurrent();r.afterSaveFail=true;v.submit(true);runCurrent()
  assertNull(v.state.value.confirmed);assertNull(v.state.value.draft);assertEquals(HabitPhase.ReloadFailed,v.state.value.phase)
 }
 @Test fun readErrorIsNotConfirmedAbsence()=test{r,_,v->r.readFail=true;v.refresh();runCurrent();assertNotNull(v.state.value.readError);assertFalse(v.state.value.canEdit)}
 @Test fun refreshDoesNotDuplicateActiveQuery()=test{r,_,v->
  r.readGate=CompletableDeferred();val before=r.summaries;v.refresh();v.refresh();runCurrent();assertEquals(before+1,r.summaries)
  r.readGate!!.complete(Unit);runCurrent()
 }
 @Test fun checkResultIsSerialized()=test{r,_,v->
  r.failure=HabitFailure("OFFLINE",true);v.all();v.submit();runCurrent();r.checkGate=CompletableDeferred()
  v.checkResult();v.checkResult();runCurrent();assertEquals(1,r.reads);r.checkGate!!.complete(Unit);runCurrent()
 }
 @Test fun stepsUseCaseIsSeparateAndRejectsNegative()=test{r,_,_->var code="";try{SyncHabitSteps(r)(r.row,-1)}catch(e:HabitFailure){code=e.code};assertEquals("VALIDATION_ERROR",code);assertEquals(0,r.row.steps)}
}
