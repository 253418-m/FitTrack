package com.upchiapas.fittrack

import com.upchiapas.fittrack.features.coaching.domain.*
import com.upchiapas.fittrack.features.auth.domain.*
import java.time.Instant
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow

open class CoachingFake : CoachingRepository {
 val a=PublicMember("a","Ana","ana")
 val t=PublicMember("t","Elena","elena")
 val u=PublicMember("u","Luis","luis")
 val relation=CoachingRelationship("rel",a,t,Instant.EPOCH,null,null,null)
 var link:CoachingRelationship?=null
 var members=listOf(relation)
 val profiles=mutableMapOf("t" to TrainerProfile("t","Elena","elena",TrainerCapacity(10,1,9),null,0),
  "u" to TrainerProfile("u","Luis","luis",TrainerCapacity(10,0,10),null,0))
 var currentReads=0;var writes=0;var lastExpected:String?=null
 val queries=mutableListOf<Triple<String?,Boolean,TrainerSort>>()
 val pageOffsets=mutableListOf<Int>()
 var searchGate:CompletableDeferred<Unit>?=null
 var currentGate:CompletableDeferred<Unit>?=null
 var mutationGate:CompletableDeferred<Unit>?=null
 var mineGate:CompletableDeferred<Unit>?=null
 var profileGate:CompletableDeferred<Unit>?=null
 var detailGate:CompletableDeferred<Unit>?=null
 var uncooperative=false
 var currentError:String?=null
 var mutationError:CoachingFailure?=null
 var capacityError=false
 var membersError=false
 var detailError:String?=null
 var pageError=false
 var pageGate:CompletableDeferred<Unit>?=null
 var failReloadAfterWrite=false
 var applyBeforeError=false
 var own=MyReview(null,true)
 var pageItems=listOf<TrainerReview>()
 var pages:Map<Int,ReviewPage>?=null
 suspend fun waitGate(g:CompletableDeferred<Unit>?){if(uncooperative){try{withContext(NonCancellable){g?.await()}}catch(_:CancellationException){ /* Intentionally return late data to exercise generation guards. */ }}else g?.await()}
 override suspend fun current():CoachingRelationship?{
  currentReads++;waitGate(currentGate);currentError?.let{throw CoachingFailure(it)};return link
 }
 override suspend fun searchTrainers(query:String?,availableOnly:Boolean,sort:TrainerSort):List<TrainerProfile>{
  queries+=Triple(query,availableOnly,sort)
  val captured=profiles.values.toList()
  waitGate(searchGate)
  return captured.filter{!availableOnly || it.capacity.available>0}
 }
 override suspend fun trainerProfile(id:String):TrainerProfile{
  waitGate(profileGate);return profiles[id]?:throw CoachingFailure("TRAINER_NOT_FOUND")
 }
 private suspend fun write(action:()->Unit){
  writes++;waitGate(mutationGate)
  if(applyBeforeError)action()
  mutationError?.let{throw it}
  if(!applyBeforeError)action()
  if(failReloadAfterWrite)currentError="OFFLINE"
 }
 override suspend fun selectTrainer(id:String):CoachingRelationship{
  write{link=relation.copy(id="new",trainer=if(id=="t")t else u)}
  return link!!
 }
 override suspend fun changeTrainer(id:String,expectedRelationshipId:String):CoachingRelationship{
  lastExpected=expectedRelationshipId
  write{link=relation.copy(id="changed",trainer=if(id=="t")t else u)}
  return link!!
 }
 override suspend fun end(relationshipId:String):CoachingRelationship{
  lastExpected=relationshipId
  val previous=link?:relation
  write{link=null}
  return previous.copy(endedAt=Instant.EPOCH)
 }
 override suspend fun athletes():List<CoachingRelationship>{if(membersError)throw CoachingFailure("OFFLINE");return members}
 override suspend fun athlete(id:String):CoachingRelationship{
  waitGate(detailGate);detailError?.let{throw CoachingFailure(it)}
  return relation.copy(athlete=a.copy(id=id))
 }
 override suspend fun capacity():TrainerCapacity{if(capacityError)throw CoachingFailure("OFFLINE");return TrainerCapacity(10,1,9)}
 override suspend fun reviews(id:String,limit:Int,offset:Int)=receivedReviews(limit,offset)
 override suspend fun myReview(id:String):MyReview{
  val captured=own.let{if(it.review!=null && it.review.trainerId!=id)MyReview(null,it.eligible)else it}
  waitGate(mineGate);return captured
 }
 override suspend fun putReview(id:String,input:ReviewInput):TrainerReview{
  write{
   own=MyReview(TrainerReview("review",a,id,input.rating,input.comment,Instant.EPOCH,Instant.EPOCH),true)
   pageItems=listOf(own.review!!)
  }
  return own.review!!
 }
 override suspend fun receivedReviews(limit:Int,offset:Int):ReviewPage{
  pageOffsets+=offset
  val captured=pages?.get(offset)?:ReviewPage(pageItems.drop(offset).take(limit),pageItems.size,limit,offset)
  val failed=pageError
  waitGate(pageGate)
  if(failed)throw CoachingFailure("OFFLINE")
  return captured
 }
 fun review(id:String)=TrainerReview(id,a,t.id,4,"Buen seguimiento",Instant.EPOCH,Instant.EPOCH)
}
class CoachingSession(role:Role=Role.ATHLETE) : SessionRepository {
 private val user=User(if(role==Role.ATHLETE)"a" else "t","Ejemplo","ejemplo","test@example.com",role)
 override val state=MutableStateFlow<SessionState>(SessionState.Authenticated(user,100))
 override suspend fun restore(){}
 override suspend fun logout(){state.value=SessionState.SignedOut()}
 fun relogin(){state.value=SessionState.Authenticated(user,200)}
}
