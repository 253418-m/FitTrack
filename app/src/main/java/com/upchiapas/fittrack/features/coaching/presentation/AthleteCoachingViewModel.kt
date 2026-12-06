package com.upchiapas.fittrack.features.coaching.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.upchiapas.fittrack.features.auth.domain.*
import com.upchiapas.fittrack.features.coaching.domain.*
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

enum class LoadPhase { Initial, Loading, Content, Error, Unavailable }
data class CoachingResource<T>(val phase: LoadPhase = LoadPhase.Initial, val value: T? = null, val error: String? = null,val refreshing:Boolean=false)
data class ReviewFeed(val phase: LoadPhase = LoadPhase.Initial, val items: List<TrainerReview> = emptyList(), val total: Int = 0, val nextOffset: Int = 0, val moreLoading: Boolean = false, val error: String? = null, val refreshing:Boolean=false)
enum class CatalogFilter { ALL, AVAILABLE, RATING }
enum class CoachingMutationPhase { Idle, Sending, Confirmed, BusinessError, Uncertain, Observed, ReloadFailed }
enum class CoachingMutationKind { Select, Change, End, Review }
data class PendingCoachingOperation(val kind: CoachingMutationKind, val trainerId: String, val relationshipId: String? = null, val review: ReviewInput? = null, val editingReview: Boolean = false)
data class ReviewDraft(val trainerId: String, val rating: Int = 0, val comment: String = "")
data class CoachingConfirmation(val origin: Any, val message: String)
data class AthleteCoachingState(
 val current: CoachingResource<CoachingRelationship> = CoachingResource(),
 val query: String = "", val filter: CatalogFilter = CatalogFilter.ALL,
 val catalog: CoachingResource<List<TrainerProfile>> = CoachingResource(),
 val profileId: String? = null, val profile: CoachingResource<TrainerProfile> = CoachingResource(),
 val reviews: ReviewFeed = ReviewFeed(), val mine: CoachingResource<MyReview> = CoachingResource(),
 val draft: ReviewDraft? = null, val mutation: CoachingMutationPhase = CoachingMutationPhase.Idle,
 val pending: PendingCoachingOperation? = null, val message: String? = null,
 val relationshipVersion: Long = 0, val reloading: Boolean = false, val checking: Boolean = false
) {
 val busy get() = mutation == CoachingMutationPhase.Sending
 val writesBlocked get() = busy || pending != null || reloading
}
@HiltViewModel
class AthleteCoachingViewModel @Inject constructor(
 private val trainers: SearchTrainers, private val trainer: GetTrainerProfile,
 private val current: GetCurrentCoaching, private val select: SelectTrainer,
 private val change: ChangeTrainer, private val end: EndRelationship,
 private val reviews: GetTrainerReviews, private val mine: GetMyReview,
 private val put: PutReview, observe: ObserveSession
): ViewModel() {
 private val mutable = MutableStateFlow(AthleteCoachingState())
 val state = mutable.asStateFlow()
 private val confirmed = MutableSharedFlow<CoachingConfirmation>(extraBufferCapacity = 1)
 val confirmations = confirmed.asSharedFlow()
 private var mutationOrigin: Any? = null
 private var observedReviewMatches = false
 private var session: SessionState.Authenticated? = null
 private var epoch = 0L
 private var currentJob: Job? = null
 private var searchJob: Job? = null
 private var profileJob: Job? = null
 private var mineJob: Job? = null
 private var reviewsJob: Job? = null
 private var mutationJob: Job? = null
 private var searchVersion = 0L
 private var profileVersion = 0L
 private var mineVersion = 0L
 private var reviewsVersion = 0L
 private var operationVersion = 0L
 private var currentVersion = 0L
 private var reconcilingOperation: Long? = null
 private var consumedRelationshipVersion = 0L
 init { viewModelScope.launch { observe().collect { value ->
  val next = (value as? SessionState.Authenticated)?.takeIf { it.user.role == Role.ATHLETE }
  if(next != session) {
   epoch++; operationVersion++; currentVersion++; reviewsVersion++; reconcilingOperation=null; consumedRelationshipVersion=0L
   listOf(currentJob,searchJob,profileJob,mineJob,reviewsJob,mutationJob).forEach { it?.cancel() }
   mutationOrigin=null; observedReviewMatches=false
   session=next; mutable.value=AthleteCoachingState()
   if(next!=null) refresh()
  }
 } } }
 private fun valid(ticket: Long) = ticket==epoch && session!=null
 private fun profileValid(ticket: Long, version: Long, id: String) = valid(ticket) && version==profileVersion && state.value.profileId==id
 fun refresh() {
  if(session==null || state.value.busy || state.value.checking || currentJob?.isActive==true) return
  val ticket=epoch; val readVersion=++currentVersion
  currentJob=viewModelScope.launch {
   if(state.value.pending!=null) { reconcile(ticket); return@launch }
   mutable.update { it.copy(current=it.current.copy(phase=if(it.current.phase==LoadPhase.Content)LoadPhase.Content else LoadPhase.Loading,error=null,refreshing=true)) }
   try { val link=current(); if(valid(ticket) && readVersion==currentVersion) mutable.update { it.copy(current=CoachingResource(LoadPhase.Content,link)) } }
   catch(e:CancellationException){throw e}
   catch(e:Exception){if(valid(ticket) && readVersion==currentVersion)mutable.update{it.copy(current=CoachingResource(LoadPhase.Error,error=message(e)))}}
  }
 }
 fun query(value: String) { search(value.take(100),state.value.filter) }
 fun filter(value: CatalogFilter) { search(state.value.query,value) }
 private fun search(value: String, filter: CatalogFilter) {
  if(session==null)return
  val same=state.value.query==value && state.value.filter==filter
  if(same && searchJob?.isActive==true)return
  searchJob?.cancel();val version=++searchVersion;val ticket=epoch
  mutable.update{it.copy(query=value,filter=filter,catalog=if(same && it.catalog.phase==LoadPhase.Content)it.catalog.copy(refreshing=true) else CoachingResource(LoadPhase.Loading))}
  searchJob=viewModelScope.launch{
   delay(300)
   try{
    val q=value.trim().removePrefix("@").trim().takeIf{it.isNotEmpty()}
    val result=trainers(q,filter==CatalogFilter.AVAILABLE,if(filter==CatalogFilter.RATING)TrainerSort.RATING else TrainerSort.NAME)
    if(valid(ticket)&&version==searchVersion)mutable.update{it.copy(catalog=CoachingResource(LoadPhase.Content,result))}
   }catch(e:CancellationException){throw e}catch(e:Exception){
    if(valid(ticket)&&version==searchVersion)mutable.update{it.copy(catalog=CoachingResource(LoadPhase.Error,error=message(e)))}
   }
  }
 }
 fun profile(id: String) {
  if(session==null)return
  val same=state.value.profileId==id
  if(same && profileJob?.isActive==true)return
  profileJob?.cancel();mineJob?.cancel();reviewsJob?.cancel()
  val version=++profileVersion;val ticket=epoch
  mutable.update{it.copy(profileId=id,profile=if(same && it.profile.phase==LoadPhase.Content)it.profile.copy(refreshing=true) else CoachingResource(LoadPhase.Loading),
   mine=if(same)it.mine else CoachingResource(),reviews=if(same)it.reviews else ReviewFeed())}
  profileJob=viewModelScope.launch{
   try{val result=trainer(id);if(profileValid(ticket,version,id))mutable.update{it.copy(profile=CoachingResource(LoadPhase.Content,result))}}
   catch(e:CancellationException){throw e}catch(e:Exception){
    if(profileValid(ticket,version,id))mutable.update{it.copy(profile=CoachingResource(if((e as? CoachingFailure)?.code=="TRAINER_NOT_FOUND")LoadPhase.Unavailable else LoadPhase.Error,error=message(e)))}
   }
  }
  loadMine(id,ticket,version);loadReviews(reset=true)
  refresh()
 }
 private fun cancelMineRead() {
  mineVersion++
  mineJob?.cancel()
 }
 private fun loadMine(id:String,ticket:Long=epoch,version:Long=profileVersion) {
  cancelMineRead()
  val readVersion=mineVersion
  mutable.update{it.copy(mine=it.mine.copy(phase=if(it.mine.phase==LoadPhase.Content)LoadPhase.Content else LoadPhase.Loading,error=null))}
  mineJob=viewModelScope.launch{
   try{val result=mine(id);if(profileValid(ticket,version,id) && readVersion==mineVersion)mutable.update{
    it.copy(mine=CoachingResource(LoadPhase.Content,result))
   }}catch(e:CancellationException){throw e}catch(e:Exception){
    if(profileValid(ticket,version,id) && readVersion==mineVersion)mutable.update{it.copy(mine=CoachingResource(LoadPhase.Error,error=message(e)))}
   }
  }
 }
 fun loadReviews(reset:Boolean=false) {
  val id=state.value.profileId?:return
  if(session==null || reviewsJob?.isActive==true && !reset)return
  reviewsJob?.cancel();val ticket=epoch;val version=profileVersion;val pageVersion=++reviewsVersion
  val offset=if(reset)0 else state.value.reviews.nextOffset
  if(!reset && state.value.reviews.phase==LoadPhase.Content && offset>=state.value.reviews.total)return
  mutable.update{it.copy(reviews=if(reset && it.reviews.phase!=LoadPhase.Content)ReviewFeed(phase=LoadPhase.Loading) else it.reviews.copy(moreLoading=!reset,error=null,refreshing=reset))}
  reviewsJob=viewModelScope.launch{
   try{val page=reviews(id,20,offset);if(profileValid(ticket,version,id) && pageVersion==reviewsVersion)mutable.update{
    it.copy(reviews=ReviewFeed(LoadPhase.Content,((if(reset)emptyList() else it.reviews.items)+page.items).distinctBy{r->r.id},page.total,page.offset+page.items.size))
   }}catch(e:CancellationException){throw e}catch(e:Exception){if(profileValid(ticket,version,id) && pageVersion==reviewsVersion)mutable.update{
    it.copy(reviews=it.reviews.copy(phase=if(reset)LoadPhase.Error else it.reviews.phase,moreLoading=false,refreshing=false,error=message(e)))
   }}
  }
 }
 fun beginReview() {
  val s=state.value
  val id=s.profileId?:return
  val own=s.mine.value?:return
  if(s.writesBlocked || s.mine.phase!=LoadPhase.Content || !own.eligible || s.draft?.trainerId==id)return
  mutable.update{it.copy(draft=ReviewDraft(id,own.review?.rating?:0,own.review?.comment.orEmpty()))}
 }
 fun cancelReview() {
  val s=state.value
  if(!s.writesBlocked && s.draft!=null && s.draft.trainerId==s.profileId)
   mutable.update{it.copy(draft=null)}
 }
 fun editReview(rating:Int?=null,comment:String?=null) {
  val draft=state.value.draft?:return
  if(state.value.writesBlocked || draft.trainerId!=state.value.profileId)return
  mutable.update{it.copy(draft=draft.copy(rating=rating?:draft.rating,comment=comment?:draft.comment))}
 }
 fun choose(origin:Any?=null) {
  val s=state.value;val p=s.profile.value?:return
  if(s.current.phase!=LoadPhase.Content || p.id!=s.profileId || p.capacity.available<=0)return
  val old=s.current.value
  if(old?.trainer?.id==p.id)return
  mutate(PendingCoachingOperation(if(old==null)CoachingMutationKind.Select else CoachingMutationKind.Change,p.id,old?.id),origin)
 }
 fun finish(origin:Any?=null) {
  val s=state.value;val link=s.current.value?:return
  if(s.current.phase!=LoadPhase.Content || link.athlete.id!=session?.user?.id)return
  mutate(PendingCoachingOperation(CoachingMutationKind.End,link.trainer.id,link.id),origin)
 }
 fun saveReview(origin:Any?=null) {
  val s=state.value;val draft=s.draft?:return
  if(s.mine.phase!=LoadPhase.Content || s.mine.value?.eligible!=true || draft.trainerId!=s.profileId)return
  val input=try{ReviewInput(draft.rating,draft.comment).normalized()}catch(e:CoachingFailure){mutable.update{it.copy(message=coachingMessage(e.code))};return}
  mutate(PendingCoachingOperation(CoachingMutationKind.Review,draft.trainerId,review=input,editingReview=s.mine.value.review!=null),origin)
 }
 private fun mutate(op:PendingCoachingOperation,origin:Any?) {
  if(session==null || state.value.writesBlocked)return
  currentJob?.cancel();mutationJob?.cancel();currentVersion++
  mutationOrigin=origin;observedReviewMatches=false
  val ticket=epoch;val operation=++operationVersion
  mutable.update{it.copy(reloading=false,mutation=CoachingMutationPhase.Sending,pending=op,message=null)}
  mutationJob=viewModelScope.launch{
   try{
    var savedReview:TrainerReview?=null
    when(op.kind){
     CoachingMutationKind.Select -> confirmedLink(select(op.trainerId),ticket)
     CoachingMutationKind.Change -> confirmedLink(change(op.trainerId,op.relationshipId!!),ticket)
     CoachingMutationKind.End -> {end(op.relationshipId!!);confirmedLink(null,ticket)}
     CoachingMutationKind.Review -> {
      savedReview=put(op.trainerId,op.review!!)
     }
    }
    if(!valid(ticket))return@launch
    if(savedReview!=null && state.value.profileId==op.trainerId)cancelMineRead()
    mutable.update{it.copy(
     mine=if(savedReview!=null && it.profileId==op.trainerId)CoachingResource(LoadPhase.Content,MyReview(savedReview,true)) else it.mine,
     draft=if(savedReview!=null && it.draft?.trainerId==op.trainerId)null else it.draft,
     reloading=true,mutation=CoachingMutationPhase.Confirmed,pending=null,message=null)}
    publishConfirmation(op)
    reloadAfterMutation(op,ticket,operation,savedReview)
   }catch(e:CancellationException){throw e}catch(e:Exception){
    if(!valid(ticket))return@launch
    if((e as? CoachingFailure)?.potentiallyAmbiguous==true){
     mutable.update{it.copy(mutation=CoachingMutationPhase.Uncertain,message="Resultado incierto. Actualiza para comprobar el estado antes de volver a enviar.")}
     reconcile(ticket)
    }else{
     mutable.update{it.copy(mutation=CoachingMutationPhase.BusinessError,pending=null,message=message(e))}
     refresh()
     mutationOrigin=null
     if(op.kind==CoachingMutationKind.Review){
      if(state.value.profileId==op.trainerId)loadMine(op.trainerId)
     }else state.value.profileId?.let{profile(it)}
    }
   }
  }
 }
 private fun confirmedLink(link:CoachingRelationship?,ticket:Long) {
  if(!valid(ticket))return
  profileVersion++;profileJob?.cancel();mineJob?.cancel();reviewsJob?.cancel()
  if(valid(ticket))mutable.update{it.copy(current=CoachingResource(LoadPhase.Content,link),relationshipVersion=it.relationshipVersion+1,
   profileId=null,profile=CoachingResource(),mine=CoachingResource(),reviews=ReviewFeed(),draft=null)}
 }
 private fun validOperation(ticket:Long,operation:Long)=valid(ticket) && operation==operationVersion
 private fun publishConfirmation(op:PendingCoachingOperation, recovered:Boolean=false) {
  val origin=mutationOrigin?:return
  mutationOrigin=null
  val message=when(op.kind){
   CoachingMutationKind.Select -> "Entrenador seleccionado."
   CoachingMutationKind.Change -> "Entrenador actualizado."
   CoachingMutationKind.End -> "Vínculo finalizado."
   CoachingMutationKind.Review -> when {
    recovered -> "Tu opinión guardada ya está disponible."
    op.editingReview -> "Opinión actualizada correctamente."
    else -> "Opinión guardada correctamente."
   }
  }
  confirmed.tryEmit(CoachingConfirmation(origin,message))
 }
 private suspend fun reloadAfterMutation(op:PendingCoachingOperation,ticket:Long,operation:Long,savedReview:TrainerReview?) {
  val id=state.value.profileId
  val version=profileVersion
  val catalogVersion=searchVersion
  val readVersion=++currentVersion
  try{
   val link=current()
   val p=id?.let{trainer(it)}
   val m=if(savedReview!=null && id==op.trainerId)mine(op.trainerId).let{fresh->
    if(fresh.review==null || fresh.review.updatedAt<=savedReview.updatedAt)fresh.copy(review=savedReview) else fresh
   }else null
   if(!validOperation(ticket,operation))return
   mutable.update{it.copy(
    current=if(readVersion==currentVersion)CoachingResource(LoadPhase.Content,link) else it.current,
    profile=if(p!=null && profileValid(ticket,version,id!!))CoachingResource(LoadPhase.Content,p) else it.profile,
    mine=if(m!=null && profileValid(ticket,version,op.trainerId))CoachingResource(LoadPhase.Content,m) else it.mine)}
   if(catalogVersion==searchVersion)query(state.value.query)
   if(id!=null && profileValid(ticket,version,id))loadReviews(true)
  }catch(e:CancellationException){throw e}catch(_:Exception){
   if(validOperation(ticket,operation))mutable.update{it.copy(mutation=CoachingMutationPhase.ReloadFailed,message="Cambios guardados. No pudimos actualizar la información. Inténtalo de nuevo.")}
  }finally{
   if(validOperation(ticket,operation))mutable.update{it.copy(reloading=false)}
  }
 }
 private suspend fun reconcile(ticket:Long) {
  val op=state.value.pending?:return
  val operation=operationVersion
  if(reconcilingOperation!=null)return
  reconcilingOperation=operation
  val version=profileVersion
  val readVersion=++currentVersion
  mutable.update{it.copy(checking=true)}
  try{
   val notice=if(op.kind==CoachingMutationKind.Review){
    val observed=mine(op.trainerId)
    if(!validOperation(ticket,operation))return
    if(profileValid(ticket,version,op.trainerId)){
     cancelMineRead()
     mutable.update{it.copy(mine=CoachingResource(LoadPhase.Content,observed))}
    }
    observedReviewMatches=observed.review?.let{it.trainerId==op.trainerId && it.author.id==session?.user?.id && it.rating==op.review?.rating && it.comment==op.review.comment}==true
    if(observedReviewMatches)
     "La opinión coincide con los datos enviados." else "La opinión no coincide con los datos enviados."
   }else{
    val observed=current()
    if(!validOperation(ticket,operation))return
    if(readVersion==currentVersion)mutable.update{it.copy(current=CoachingResource(LoadPhase.Content,observed))}
    when(op.kind){
     CoachingMutationKind.End -> if(observed==null || observed.id!=op.relationshipId)"El vínculo anterior ya no está activo." else "El vínculo anterior sigue activo."
     else -> if(observed?.trainer?.id==op.trainerId && (op.relationshipId==null || observed.id!=op.relationshipId))"Se observa un vínculo con el entrenador elegido." else "El vínculo no coincide con el cambio que intentaste hacer."
    }
   }
   if(validOperation(ticket,operation))mutable.update{it.copy(mutation=CoachingMutationPhase.Observed,message=notice+" Esto no confirma quién realizó el cambio. Revisa el estado antes de volver a intentarlo.")}
  }catch(e:CancellationException){throw e}catch(_:Exception){
   if(validOperation(ticket,operation))mutable.update{it.copy(mutation=CoachingMutationPhase.Uncertain,message="No pudimos comprobar el resultado. Las acciones siguen pausadas; toca Actualizar.")}
  }finally{
   if(reconcilingOperation==operation)reconcilingOperation=null
   if(validOperation(ticket,operation))mutable.update{it.copy(checking=false)}
  }
 }
 fun acknowledgeObserved(){
  if(state.value.mutation!=CoachingMutationPhase.Observed || state.value.checking)return
  operationVersion++
  val op=state.value.pending?:return
  val changed=op.kind!=CoachingMutationKind.Review
  val saved=!changed && observedReviewMatches
  observedReviewMatches=false
  mutable.update{it.copy(pending=null,mutation=CoachingMutationPhase.Idle,
   draft=if(saved && it.draft?.trainerId==op.trainerId)null else it.draft,
   relationshipVersion=it.relationshipVersion+if(changed)1 else 0,message=null)}
  if(saved)publishConfirmation(op,recovered=true)
  mutationOrigin=null
  state.value.profileId?.let{profile(it)}
 }
 fun consumeRelationshipNavigation(version:Long):Boolean {
  if(session==null || version!=state.value.relationshipVersion || version<=0 || version<=consumedRelationshipVersion)return false
  consumedRelationshipVersion=version
  return true
 }
 private fun message(e:Exception)=coachingMessage((e as? CoachingFailure)?.code?:"UNEXPECTED")
}
