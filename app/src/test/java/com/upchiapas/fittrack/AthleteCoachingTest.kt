package com.upchiapas.fittrack

import com.upchiapas.fittrack.features.coaching.domain.*
import com.upchiapas.fittrack.features.coaching.presentation.*
import com.upchiapas.fittrack.features.auth.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import org.junit.*
import org.junit.Assert.*

@OptIn(ExperimentalCoroutinesApi::class)
class AthleteCoachingTest {
 @Before fun before(){Dispatchers.setMain(StandardTestDispatcher())}
 @After fun after(){Dispatchers.resetMain()}
 private fun vm(f:CoachingFake,s:CoachingSession)=AthleteCoachingViewModel(SearchTrainers(f),GetTrainerProfile(f),GetCurrentCoaching(f),
  SelectTrainer(f),ChangeTrainer(f),EndRelationship(f),GetTrainerReviews(f),GetMyReview(f),PutReview(f),ObserveSession(s))
 @Test fun selectionConfirmedAndDoubleTap()=runTest{
  val f=CoachingFake();val s=CoachingSession();val v=vm(f,s);runCurrent()
  assertEquals(LoadPhase.Content,v.state.value.current.phase);assertNull(v.state.value.current.value)
  v.profile("t");runCurrent();f.mutationGate=CompletableDeferred()
  v.choose();v.choose();runCurrent();assertEquals(1,f.writes)
  f.mutationGate!!.complete(Unit);runCurrent()
  assertEquals("t",v.state.value.current.value!!.trainer.id)
  assertEquals(CoachingMutationPhase.Confirmed,v.state.value.mutation);assertEquals(1L,v.state.value.relationshipVersion)
  s.logout();runCurrent()
 }
 @Test fun changeUsesOriginalRelationshipAndFinishUsesRelationshipId()=runTest{
  val f=CoachingFake().apply{link=relation};val s=CoachingSession();val v=vm(f,s);runCurrent()
  v.profile("u");runCurrent();v.choose();runCurrent()
  assertEquals("rel",f.lastExpected);assertEquals("u",v.state.value.current.value!!.trainer.id)
  v.finish();runCurrent();assertEquals("changed",f.lastExpected);assertNull(v.state.value.current.value)
  s.logout();runCurrent()
 }
 @Test fun fullDestinationPreservesCurrentTrainer()=runTest{
  val f=CoachingFake().apply{link=relation;mutationError=CoachingFailure("TRAINER_CAPACITY_FULL")};val s=CoachingSession();val v=vm(f,s);runCurrent()
  v.profile("u");runCurrent();v.choose();runCurrent()
  assertEquals("rel",v.state.value.current.value!!.id);assertEquals(CoachingMutationPhase.BusinessError,v.state.value.mutation)
  assertNull(v.state.value.pending);s.logout();runCurrent()
 }
 @Test fun obsoleteRelationshipReloadsRemoteState()=runTest{
  val f=CoachingFake().apply{link=relation;mutationError=CoachingFailure("VERSION_CONFLICT")};val s=CoachingSession();val v=vm(f,s);runCurrent()
  v.profile("u");runCurrent();f.link=f.relation.copy(id="external");v.choose();runCurrent()
  assertEquals("external",v.state.value.current.value!!.id);assertTrue(f.currentReads>=2);s.logout();runCurrent()
 }
 @Test fun ambiguousMutationPersistsUntilObservedAndAcknowledged()=runTest{
  val f=CoachingFake().apply{applyBeforeError=true;mutationError=CoachingFailure("TIMEOUT",true)}
  val s=CoachingSession();val v=vm(f,s);runCurrent();v.profile("t");runCurrent();v.choose();runCurrent()
  assertEquals(CoachingMutationPhase.Observed,v.state.value.mutation);assertNotNull(v.state.value.pending)
  v.choose();runCurrent();assertEquals(1,f.writes)
  v.query("new");advanceTimeBy(301);runCurrent();assertNotNull(v.state.value.pending)
  v.acknowledgeObserved();runCurrent();assertNull(v.state.value.pending);s.logout();runCurrent()
 }
 @Test fun failedReconciliationKeepsWriteBlocked()=runTest{
  val f=CoachingFake().apply{mutationError=CoachingFailure("OFFLINE",true)}
  val s=CoachingSession();val v=vm(f,s);runCurrent();v.profile("t");runCurrent();f.currentError="OFFLINE"
  v.choose();runCurrent();assertEquals(CoachingMutationPhase.Uncertain,v.state.value.mutation)
  v.refresh();runCurrent();assertNotNull(v.state.value.pending)
  v.choose();runCurrent();assertEquals(1,f.writes)
  f.currentError=null;v.refresh();runCurrent();assertEquals(CoachingMutationPhase.Observed,v.state.value.mutation)
  s.logout();runCurrent()
 }
 @Test fun confirmedWriteAndFailedReloadAreDistinct()=runTest{
  val f=CoachingFake().apply{failReloadAfterWrite=true};val s=CoachingSession();val v=vm(f,s);runCurrent();v.profile("t");runCurrent()
  v.choose();runCurrent()
  assertEquals(CoachingMutationPhase.ReloadFailed,v.state.value.mutation);assertNotNull(v.state.value.current.value)
  assertNull(v.state.value.pending);s.logout();runCurrent()
 }
 @Test fun logoutDuringUncooperativeMutationDiscardsLateResponse()=runTest{
  val f=CoachingFake().apply{uncooperative=true};val s=CoachingSession();val v=vm(f,s);runCurrent();v.profile("t");runCurrent()
  f.mutationGate=CompletableDeferred();v.choose();runCurrent();s.logout();runCurrent()
  f.mutationGate!!.complete(Unit);runCurrent()
  assertNull(v.state.value.current.value);assertNull(v.state.value.draft);assertNull(v.state.value.pending)
 }
 @Test fun debounceFilterAndInitialLoadsDoNotDuplicate()=runTest{
  val f=CoachingFake();val s=CoachingSession();val v=vm(f,s);runCurrent()
  v.query("old");advanceTimeBy(100);v.query(" @elena ");advanceTimeBy(301);runCurrent()
  assertEquals(listOf(Triple("elena",false,TrainerSort.NAME)),f.queries)
  v.filter(CatalogFilter.AVAILABLE);advanceTimeBy(301);runCurrent();assertTrue(f.queries.last().second)
  v.filter(CatalogFilter.RATING);advanceTimeBy(301);runCurrent();assertEquals(TrainerSort.RATING,f.queries.last().third)
  s.logout();runCurrent();s.relogin();runCurrent();assertNull(v.state.value.catalog.value)
 }
 @Test fun lateProfileCannotReplaceSelectedResource()=runTest{
  val f=CoachingFake().apply{uncooperative=true;profileGate=CompletableDeferred()};val s=CoachingSession();val v=vm(f,s);runCurrent()
  v.profile("t");runCurrent();val old=f.profileGate!!;f.profileGate=null;v.profile("u");runCurrent()
  old.complete(Unit);runCurrent();assertEquals("u",v.state.value.profile.value!!.id)
  s.logout();runCurrent()
 }
 @Test fun currentFailureBlocksSelectionAndEmptyIsConfirmedOnlyOnSuccess()=runTest{
  val f=CoachingFake().apply{currentError="OFFLINE"};val s=CoachingSession();val v=vm(f,s);runCurrent();v.profile("t");runCurrent()
  v.choose();assertEquals(0,f.writes);assertEquals(LoadPhase.Error,v.state.value.current.phase)
  f.currentError=null;v.refresh();runCurrent();assertEquals(LoadPhase.Content,v.state.value.current.phase);s.logout();runCurrent()
 }
 @Test fun realEligibilityRequiredAndDraftSurvivesBusinessError()=runTest{
  val f=CoachingFake().apply{own=MyReview(null,false)};val s=CoachingSession();val v=vm(f,s);runCurrent();v.profile("t");runCurrent()
  v.beginReview();v.editReview(5,"texto");v.saveReview();runCurrent();assertEquals(0,f.writes);assertNull(v.state.value.draft)
  f.own=MyReview(null,true);v.profile("t");runCurrent();v.beginReview();v.editReview(5,"texto")
  f.mutationError=CoachingFailure("REVIEW_NOT_ELIGIBLE");f.own=MyReview(null,false)
  v.saveReview();runCurrent();assertEquals("texto",v.state.value.draft!!.comment);assertFalse(v.state.value.mine.value!!.eligible)
  s.logout();runCurrent()
 }
 @Test fun ratingMustBeSelectedUnicodeLimitAndEditing()=runTest{
  val f=CoachingFake();val s=CoachingSession();val v=vm(f,s);runCurrent();v.profile("t");runCurrent()
  assertNull(v.state.value.draft)
  v.beginReview()
  assertEquals(ReviewDraft("t"),v.state.value.draft);v.saveReview();assertEquals(0,f.writes)
  v.editReview(4,"😀".repeat(501));v.saveReview();assertEquals(0,f.writes)
  val origin=Any()
  val events=mutableListOf<CoachingConfirmation>()
  backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)){v.confirmations.collect{events.add(it)}}
  f.mutationGate=CompletableDeferred()
  v.editReview(comment="😀".repeat(500));v.saveReview(origin);runCurrent()
  assertEquals(CoachingMutationPhase.Sending,v.state.value.mutation)
  assertEquals(500,reviewCharacterCount(v.state.value.draft!!.comment))
  assertTrue(events.isEmpty())
  v.saveReview(origin);runCurrent();assertEquals(1,f.writes)
  f.mutationGate!!.complete(Unit);runCurrent()
  val published=v.state.value.mine.value!!.review!!
  assertEquals(500,reviewCharacterCount(published.comment!!));assertNull(v.state.value.draft)
  assertNull(v.state.value.message)
  assertEquals(listOf(CoachingConfirmation(origin,"Opinión guardada correctamente.")),events)
  assertTrue(v.confirmations.replayCache.isEmpty())
  v.beginReview()
  assertEquals(ReviewDraft("t",published.rating,published.comment),v.state.value.draft)
  v.editReview(3,"editado");v.saveReview(origin);runCurrent()
  assertEquals(3,v.state.value.mine.value!!.review!!.rating)
  assertEquals(published.id,v.state.value.mine.value!!.review!!.id)
  assertEquals(2,f.writes);assertNull(v.state.value.draft)
  assertEquals("Opinión actualizada correctamente.",events.last().message)
  assertEquals(2,events.size)
  s.logout();runCurrent()
 }
 @Test fun obsoleteSearchCannotReplaceNewResults()=runTest{
  val f=CoachingFake().apply{uncooperative=true;searchGate=CompletableDeferred()};val s=CoachingSession();val v=vm(f,s);runCurrent()
  v.query("old");advanceTimeBy(301);runCurrent();val old=f.searchGate!!
  f.searchGate=null;f.profiles.remove("t");v.query("new");advanceTimeBy(301);runCurrent()
  old.complete(Unit);runCurrent()
  assertEquals(listOf("u"),v.state.value.catalog.value!!.map{it.id});s.logout();runCurrent()
 }
 @Test fun athletePaginationKeepsPageOnFailureAndReviewAmbiguityNeedsAcknowledgement()=runTest{
  val f=CoachingFake()
  val rows=(0 until 20).map{f.review("r$it")}
  f.pages=mapOf(0 to ReviewPage(rows,22,20,0),20 to ReviewPage(listOf(rows.last(),f.review("r20")),22,20,20))
  val s=CoachingSession();val v=vm(f,s);runCurrent();v.profile("t");runCurrent()
  f.pageError=true;v.loadReviews();runCurrent();assertEquals(20,v.state.value.reviews.nextOffset)
  assertEquals(20,v.state.value.reviews.items.size)
  f.pageError=false;v.loadReviews();runCurrent();assertEquals(21,v.state.value.reviews.items.size);assertEquals(22,v.state.value.reviews.nextOffset)
  v.beginReview();v.editReview(5,"texto");f.applyBeforeError=true;f.mutationError=CoachingFailure("TIMEOUT",true)
  v.saveReview();runCurrent();assertEquals(CoachingMutationPhase.Observed,v.state.value.mutation)
  assertEquals("texto",v.state.value.mine.value!!.review!!.comment)
  assertEquals("texto",v.state.value.draft!!.comment)
  v.saveReview();assertEquals(1,f.writes)
  v.acknowledgeObserved();runCurrent();assertNull(v.state.value.pending);assertNull(v.state.value.draft)
  v.beginReview();assertEquals(ReviewDraft("t",5,"texto"),v.state.value.draft);s.logout();runCurrent()
 }
 @Test fun unmatchedReviewKeepsDraftAfterAcknowledgementWithoutPublishingSuccess()=runTest{
  val f=CoachingFake().apply{mutationError=CoachingFailure("TIMEOUT",true)}
  val s=CoachingSession();val v=vm(f,s);runCurrent();v.profile("t");runCurrent()
  v.beginReview();v.editReview(2,"Mi borrador")
  val events=mutableListOf<CoachingConfirmation>()
  backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)){v.confirmations.collect{events.add(it)}}
  v.saveReview(Any());runCurrent()
  assertEquals(CoachingMutationPhase.Observed,v.state.value.mutation)
  assertEquals(ReviewDraft("t",2,"Mi borrador"),v.state.value.draft)
  v.profile("u");runCurrent();v.beginReview()
  assertNull(v.state.value.mine.value!!.review)
  assertEquals("t",v.state.value.draft!!.trainerId)
  v.profile("t");runCurrent();v.acknowledgeObserved();runCurrent()
  assertNull(v.state.value.pending)
  assertEquals(ReviewDraft("t",2,"Mi borrador"),v.state.value.draft)
  assertTrue(events.isEmpty());assertEquals(1,f.writes)
  s.logout();runCurrent();assertNull(v.state.value.draft)
 }
 @Test fun duplicateInitialRefreshUsesOneQuery()=runTest{
  val f=CoachingFake().apply{currentGate=CompletableDeferred()};val s=CoachingSession();val v=vm(f,s);runCurrent()
  v.refresh();v.refresh();runCurrent();assertEquals(1,f.currentReads)
  f.currentGate!!.complete(Unit);runCurrent();assertEquals(LoadPhase.Content,v.state.value.current.phase)
  s.logout();runCurrent()
 }
 @Test fun reconciliationIsSingleFlightAndNavigationEventConsumedOnce()=runTest{
  val f=CoachingFake().apply{mutationError=CoachingFailure("TIMEOUT",true);applyBeforeError=true}
  val s=CoachingSession();val v=vm(f,s);runCurrent();v.profile("t");runCurrent()
  f.currentGate=CompletableDeferred();v.choose();runCurrent()
  assertTrue(v.state.value.checking);val reads=f.currentReads
  repeat(5){v.refresh()};runCurrent();assertEquals(reads,f.currentReads)
  f.currentGate!!.complete(Unit);runCurrent()
  assertEquals("t",v.state.value.current.value!!.trainer.id)
  v.acknowledgeObserved();runCurrent()
  val version=v.state.value.relationshipVersion
  assertTrue(v.consumeRelationshipNavigation(version))
  assertFalse(v.consumeRelationshipNavigation(version))
  assertFalse(v.consumeRelationshipNavigation(0))
  assertFalse(v.consumeRelationshipNavigation(version+1))
  s.logout();runCurrent();assertFalse(v.consumeRelationshipNavigation(version))
 }
 @Test fun reloadCannotOverwriteDifferentProfileOrOpinionAndBlocksSecondWrite()=runTest{
  val f=CoachingFake().apply{uncooperative=true}
  val s=CoachingSession();val v=vm(f,s);runCurrent();v.profile("t");runCurrent();v.beginReview();v.editReview(5,"primera")
  f.currentGate=CompletableDeferred();v.saveReview();runCurrent()
  assertTrue(v.state.value.reloading);v.saveReview();assertEquals(1,f.writes)
  val delayed=f.currentGate!!;f.currentGate=null
  v.profile("u");runCurrent()
  assertEquals("u",v.state.value.profile.value!!.id);assertNull(v.state.value.mine.value!!.review)
  delayed.complete(Unit);runCurrent()
  assertEquals("u",v.state.value.profile.value!!.id);assertNull(v.state.value.mine.value!!.review)
  assertFalse(v.state.value.reloading);assertNull(v.state.value.draft)
  v.beginReview();assertEquals(ReviewDraft("u"),v.state.value.draft)
  s.logout();runCurrent()
 }
 @Test fun cancelledOwnReviewReadCannotReplaceConfirmedWrite()=runTest{
  val f=CoachingFake().apply{uncooperative=true;own=MyReview(review("previous"),true)}
  val s=CoachingSession();val v=vm(f,s);runCurrent();v.profile("t");runCurrent()
  v.beginReview();v.editReview(5,"Opinión actualizada")
  val staleRead=CompletableDeferred<Unit>()
  f.mineGate=staleRead;v.profile("t");runCurrent()
  f.mineGate=null
  v.saveReview();runCurrent()
  assertEquals("Opinión actualizada",v.state.value.mine.value?.review?.comment)
  assertNull(v.state.value.draft)
  staleRead.complete(Unit);runCurrent()
  assertEquals("Opinión actualizada",v.state.value.mine.value?.review?.comment)
  assertNull(v.state.value.draft)
  s.logout();runCurrent()
  assertNull(v.state.value.mine.value)
 }
 @Test fun paginationResetRejectsLatePageForSameProfile()=runTest{
  val f=CoachingFake().apply{uncooperative=true;pageItems=(0 until 25).map{review("old$it")}}
  val s=CoachingSession();val v=vm(f,s);runCurrent();v.profile("t");runCurrent()
  f.pageGate=CompletableDeferred();v.loadReviews();runCurrent();val delayed=f.pageGate!!
  f.pageItems=listOf(f.review("fresh"));f.pageGate=null;v.loadReviews(true);runCurrent()
  delayed.complete(Unit);runCurrent()
  assertEquals(listOf("fresh"),v.state.value.reviews.items.map{it.id})
  assertEquals(1,v.state.value.reviews.nextOffset);s.logout();runCurrent()
 }
 @Test fun sharedOwnerRetainsPendingOperationAndLogoutStillClearsIt()=runTest{
  val f=CoachingFake();val s=CoachingSession()
  val owner=object:androidx.lifecycle.ViewModelStoreOwner{override val viewModelStore=androidx.lifecycle.ViewModelStore()}
  val factory=object:androidx.lifecycle.ViewModelProvider.Factory{
   @Suppress("UNCHECKED_CAST")
   override fun <T:androidx.lifecycle.ViewModel> create(modelClass:Class<T>):T=vm(f,s) as T
  }
  val original=androidx.lifecycle.ViewModelProvider(owner,factory)[AthleteCoachingViewModel::class.java]
  runCurrent();original.profile("t");runCurrent()
  f.mutationGate=CompletableDeferred();original.choose();runCurrent()
  val returned=androidx.lifecycle.ViewModelProvider(owner,factory)[AthleteCoachingViewModel::class.java]
  assertSame(original,returned);assertNotNull(returned.state.value.pending)
  s.logout();runCurrent();assertNull(returned.state.value.pending)
  f.mutationGate!!.complete(Unit);runCurrent();owner.viewModelStore.clear()
 }
 @Test fun ownHistoricalOpinionRemainsReadable()=runTest{
  val f=CoachingFake().apply{own=MyReview(review("previous"),false)}
  val s=CoachingSession();val v=vm(f,s);runCurrent();v.profile("t");runCurrent()
  assertEquals("previous",v.state.value.mine.value!!.review!!.id);v.saveReview();assertEquals(0,f.writes)
  s.logout();runCurrent()
 }
}
