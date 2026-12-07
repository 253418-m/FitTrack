package com.upchiapas.fittrack

import com.upchiapas.fittrack.features.auth.domain.*
import com.upchiapas.fittrack.features.coaching.domain.*
import com.upchiapas.fittrack.features.routines.domain.*
import com.upchiapas.fittrack.features.routines.presentation.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.test.*
import org.junit.*
import org.junit.Assert.*
import java.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class OfflineRoutineViewModelTest {
 private val athlete=PublicMember("a","Ana","ana")
 private val trainer=PublicMember("t","Luis","luis")
 private val link=CoachingRelationship("link",athlete,trainer,Instant.EPOCH,null,null,null)
 private val row=Routine("r","link",athlete,trainer,gymDate(),"Pierna","Pierna","Intermedio",45,RoutineStatus.PENDING,null,Instant.EPOCH,Instant.EPOCH,1,listOf(RoutineExercise("e","Sentadillas",3,12,0)))
 private class Session:SessionRepository {
  override val state=MutableStateFlow<SessionState>(SessionState.Authenticated(User("a","Ana","ana","qa@example.com",Role.ATHLETE),Long.MAX_VALUE))
  override suspend fun restore(){}
  override suspend fun logout(){state.value=SessionState.SignedOut()}
 }
 private inner class Store:AthleteRoutineStore {
  var result=AthleteSnapshot(RoutineAccess.Online,link,listOf(row),Instant.EPOCH)
  var calls=0;var details=0;var fail=false;var detailDenied=false;var deferred:CompletableDeferred<Unit>?=null
  override suspend fun refresh(owner:String):AthleteSnapshot {calls++;val value=result;deferred?.let{withContext(NonCancellable){it.await()}};if(fail)throw RoutineFailure("FORBIDDEN");return value}
  override suspend fun detail(owner:String,id:String,offline:Boolean):Routine?{details++;if(detailDenied)throw RoutineFailure("FORBIDDEN");return result.routines.firstOrNull{it.id==id}}
  override suspend fun invalidate(owner:String){}
 }
 private inner class Remote:RoutineRepository {
  var writes=0
  override suspend fun list(date:java.time.LocalDate?,athleteId:String?)=error("Use specialized snapshot")
  override suspend fun get(id:String)=row
  override suspend fun complete(id:String):RoutineCompletionResult {writes++;return RoutineCompletionResult(row,false)}
  override suspend fun create(input:CreateRoutineInput)=error("unsupported")
  override suspend fun update(id:String,input:UpdateRoutineInput)=error("unsupported")
  override suspend fun delete(id:String,revision:Int)=error("unsupported")
 }
 private fun scenario(block:suspend TestScope.(Store,Session,AthleteRoutineViewModel,Remote)->Unit)=runTest {
  Dispatchers.setMain(StandardTestDispatcher(testScheduler))
  try {
   val s=Session();val store=Store();val remote=Remote()
   val coach=object:CoachingFake(){override suspend fun current()=link}
   val vm=AthleteRoutineViewModel(GetCurrentCoaching(coach),GetRoutines(remote),GetRoutine(remote),CompleteRoutine(remote),ObserveSession(s),SyncAthleteRoutines(store))
   runCurrent();block(store,s,vm,remote);s.logout();runCurrent()
  }finally{Dispatchers.resetMain()}
 }
 @Test fun authorizedFullSnapshotAndFilters()=scenario{store,_,vm,_->
  vm.filter(gymDate().plusDays(1));runCurrent()
  assertTrue(vm.state.value.list.value!!.isEmpty());assertEquals(1,vm.state.value.today.value!!.size)
  assertEquals(2,store.calls)
 }
 @Test fun offlineDetailIsReadOnly()=scenario{store,_,vm,remote->
  store.result=store.result.copy(access=RoutineAccess.OfflineCached);vm.refresh();runCurrent();vm.open("r");runCurrent();vm.submit();runCurrent()
  assertEquals("r",vm.state.value.detail.value!!.id);assertEquals(0,remote.writes)
 }
 @Test fun cachedExerciseQueuesOnceWithoutClaimingServerCompletion()=runTest {
  Dispatchers.setMain(StandardTestDispatcher(testScheduler))
  val session=Session()
  val store=Store().apply{result=result.copy(access=RoutineAccess.OfflineCached)}
  val remote=Remote()
  val queued=MutableStateFlow<List<PendingExercise>>(emptyList())
  var writes=0
  val edits=object:OfflineExerciseEdits {
   override fun observe(owner:String)=queued
   override suspend fun enqueue(owner:String,routine:Routine,exerciseId:String){
    assertEquals("a",owner)
    writes++
    queued.value=listOf(PendingExercise(routine.id,exerciseId,null))
   }
   override suspend fun dismissFailures(owner:String)=Unit
  }
  try{
   val coach=object:CoachingFake(){override suspend fun current()=link}
   val vm=AthleteRoutineViewModel(GetCurrentCoaching(coach),GetRoutines(remote),GetRoutine(remote),
    CompleteRoutine(remote),ObserveSession(session),SyncAthleteRoutines(store),exerciseEdits=edits)
   runCurrent();vm.open("r");runCurrent();vm.submit("e");vm.submit("e");runCurrent()
   assertEquals(1,writes)
   assertEquals(0,remote.writes)
   assertEquals("e",vm.state.value.queuedExercises.single().exerciseId)
   assertEquals(RoutineStatus.PENDING,vm.state.value.detail.value?.status)
   assertNull(vm.state.value.detail.value?.exercises?.single()?.completedAt)
   session.logout();runCurrent();assertTrue(vm.state.value.queuedExercises.isEmpty())
  }finally{Dispatchers.resetMain()}
 }
 @Test fun noCacheIsNotConfirmedRemoteAbsence()=scenario{store,_,vm,_->
  store.result=AthleteSnapshot(RoutineAccess.OfflineNoCache,null,emptyList(),null);vm.refresh();runCurrent()
  assertEquals(RoutineAccess.OfflineNoCache,vm.state.value.access);assertNull(vm.state.value.syncedAt)
 }
 @Test fun emptyCachedSnapshotHasTimestamp()=scenario{store,_,vm,_->
  store.result=store.result.copy(access=RoutineAccess.OfflineCachedEmpty,routines=emptyList());vm.refresh();runCurrent()
  assertEquals(RoutineAccess.OfflineCachedEmpty,vm.state.value.access);assertEquals(Instant.EPOCH,vm.state.value.syncedAt)
 }
 @Test fun revocationClearsPrivateContent()=scenario{store,_,vm,_->
  store.result=AthleteSnapshot(RoutineAccess.Revoked,null,emptyList(),null);vm.refresh();runCurrent()
  assertTrue(vm.state.value.list.value!!.isEmpty());assertNull(vm.state.value.detail.value)
 }
 @Test fun duplicateRefreshIsCoalesced()=scenario{store,_,vm,_->
  store.deferred=CompletableDeferred();vm.refresh();runCurrent();vm.refresh();vm.resume();runCurrent()
  assertEquals(2,store.calls);store.deferred!!.complete(Unit);runCurrent()
 }
 @Test fun logoutRejectsLateSnapshot()=scenario{store,s,vm,_->
  store.deferred=CompletableDeferred();vm.refresh();runCurrent();s.logout();runCurrent()
  store.deferred!!.complete(Unit);runCurrent();assertNull(vm.state.value.list.value);assertNull(vm.state.value.relationship.value)
 }
 @Test fun revokedDetailAlsoHidesListRow()=scenario{store,_,vm,_->
  store.detailDenied=true;vm.open("r");runCurrent()
  assertNull(vm.state.value.detail.value);assertTrue(vm.state.value.list.value!!.isEmpty());assertTrue(vm.state.value.today.value!!.isEmpty())
 }
 @Test fun authorizationErrorNeverBecomesOfflineCache()=scenario{store,_,vm,_->
  store.fail=true;vm.refresh();runCurrent();assertEquals(RoutineAccess.Revoked,vm.state.value.access);assertNull(vm.state.value.list.value)
 }
}
