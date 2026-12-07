package com.upchiapas.fittrack.features.routines.presentation

import com.upchiapas.fittrack.features.haptics.domain.ConfirmHaptic
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.upchiapas.fittrack.features.auth.domain.*
import com.upchiapas.fittrack.features.coaching.domain.*
import com.upchiapas.fittrack.features.routines.domain.*
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.time.*

enum class AthleteRoutinePhase { Initial, Loading, Content, Empty, Unavailable, Error }
data class AthleteResource<T>(val phase:AthleteRoutinePhase=AthleteRoutinePhase.Initial,val value:T?=null,val error:String?=null)
enum class CompletionPhase { Idle, Sending, Confirmed, Uncertain, Observed, ReloadFailed }
data class AthleteRoutineState(
 val relationship:AthleteResource<CoachingRelationship> = AthleteResource(),
 val today:AthleteResource<List<Routine>> = AthleteResource(),
 val list:AthleteResource<List<Routine>> = AthleteResource(),
 val detail:AthleteResource<Routine> = AthleteResource(),
 val date:LocalDate?=null,val selectedId:String?=null,
 val completion:CompletionPhase=CompletionPhase.Idle,val pendingId:String?=null,val notice:String?=null,
 val checking:Boolean=false, val access:RoutineAccess=RoutineAccess.Online,
 val syncedAt:Instant?=null,val refreshing:Boolean=false,
 val todayDate:LocalDate?=null,val ownerId:String?=null,val sessionGeneration:Long?=null,
 val noActiveRelationship:Boolean=false,val queuedExercises:List<PendingExercise> = emptyList()
)
fun gymDate(clock:Clock=Clock.systemUTC()):LocalDate=LocalDate.now(clock.withZone(ZoneId.of("America/Merida")))
fun canCompleteRoutine(r:Routine,relationship:CoachingRelationship?,date:LocalDate):Boolean =
 relationship?.endedAt==null && relationship!=null && r.relationshipId==relationship.id &&
 r.scheduledDate==date && r.status==RoutineStatus.PENDING

@HiltViewModel
class AthleteRoutineViewModel @Inject constructor(
 private val current:GetCurrentCoaching,private val routines:GetRoutines,private val routine:GetRoutine,
 private val complete:CompleteRoutine,observe:ObserveSession,
 private val sync:SyncAthleteRoutines?=null,
 private val connectivity:RoutineConnectivity?=null,
 private val confirmHaptic:ConfirmHaptic?=null,
 private val completeExercise:CompleteRoutineExercise?=null,
 assignments:RoutineAssignments?=null,
 private val exerciseEdits:OfflineExerciseEdits?=null
):ViewModel(){
 private val mutable=MutableStateFlow(AthleteRoutineState())
 val state=mutable.asStateFlow()
 private var session:SessionState.Authenticated?=null
 private var epoch=0L
 private var refreshVersion=0L
 private var detailVersion=0L
 private var refreshJob:Job?=null
 private var detailJob:Job?=null
 private var mutationJob:Job?=null
 private var checkJob:Job?=null
 private var pendingRoutine:Routine?=null
 private var queueJob:Job?=null
 private var connected=true
 private var visibleToday:Boolean?=null
 private var active=true
 fun closeDetail(){
  detailVersion++;detailJob?.cancel()
  mutable.update{it.copy(selectedId=null,detail=AthleteResource())}
 }
 fun show(today:Boolean){val initial=visibleToday==null;val reenter=!active;active=true;if(visibleToday!=today || reenter){visibleToday=today;closeDetail();if(!initial && refreshJob?.isActive!=true)refresh()}}
 fun leave(){active=false;refreshVersion++;refreshJob?.cancel();closeDetail()}
 fun resume(){if(refreshJob?.isActive!=true)refresh()}
 private fun invalidateReads(){refreshVersion++;detailVersion++;refreshJob?.cancel();detailJob?.cancel()}
 private fun owns(r:Routine,source:Routine)=r.id==source.id && r.athlete.id==source.athlete.id &&
  r.athlete.id==session?.user?.id && r.trainer.id==source.trainer.id && r.relationshipId==source.relationshipId
 private fun hide(id:String){mutable.update{it.copy(
  today=it.today.copy(value=it.today.value?.filterNot{r->r.id==id}),
  list=it.list.copy(value=it.list.value?.filterNot{r->r.id==id}),
  detail=if(it.selectedId==id)AthleteResource(AthleteRoutinePhase.Unavailable)else it.detail)}}

 private val sessions=observe()
 private val hapticCompletions=mutableSetOf<String>()
 init{viewModelScope.launch{sessions.collect{value->
  val next=(value as? SessionState.Authenticated)?.takeIf{it.user.role==Role.ATHLETE}
  if(next!=session){epoch++;session=next;hapticCompletions.clear();listOf(refreshJob,detailJob,mutationJob,checkJob,queueJob).forEach{it?.cancel()}
   pendingRoutine=null;mutable.value=AthleteRoutineState(ownerId=next?.user?.id,sessionGeneration=next?.generation);if(next!=null){
    if(exerciseEdits!=null)queueJob=viewModelScope.launch {
     exerciseEdits.observe(next.user.id).collect { rows ->
      if(session===next)mutable.update{it.copy(queuedExercises=rows)}
     }
    }
    refresh()
   }
  }
 }}}
 private fun valid(ticket:Long)=ticket==epoch && session?.expiresAt?.let{it>System.currentTimeMillis()}==true
 init { connectivity?.let { monitor -> viewModelScope.launch {
  var previous:Boolean?=null
  monitor.available.collect { available ->
   connected=available
   if(previous==false && available && active)refresh()
   previous=available
  }
 } } }
 init { assignments?.let { updates -> viewModelScope.launch {
  updates.received.collect { signal ->
   val owner=session
   if(active && owner!=null && owner.user.id==signal.owner && owner.generation==signal.generation)refresh(force=true)
  }
 } } }
 private fun syncRefresh(){
  if(refreshJob?.isActive==true)return
  val owner=session?.user?.id?:return
  val ticket=epoch;val version=++refreshVersion
  mutable.update{it.copy(refreshing=true)}
  detailVersion++;detailJob?.cancel()
  refreshJob=viewModelScope.launch{
   try{
    val snapshot=sync!!(owner)
    if(!valid(ticket)||version!=refreshVersion)return@launch
    val link=snapshot.relationship
    fun rows(date:LocalDate?)=snapshot.routines.filter{date==null || it.scheduledDate==date}
    fun resource(rows:List<Routine>)=AthleteResource(if(rows.isEmpty())AthleteRoutinePhase.Empty else AthleteRoutinePhase.Content,rows)
    val snapshotDate=gymDate()
    val revoked=snapshot.access==RoutineAccess.Revoked
    mutable.update{it.copy(access=snapshot.access,syncedAt=snapshot.syncedAt,refreshing=false,
     relationship=AthleteResource(if(link==null)AthleteRoutinePhase.Empty else AthleteRoutinePhase.Content,link),
     today=resource(rows(snapshotDate)),todayDate=snapshotDate,list=resource(rows(it.date)),
     noActiveRelationship=snapshot.noActiveRelationship,
     detail=if(revoked)AthleteResource(AthleteRoutinePhase.Unavailable)else it.detail)}
    if(!revoked)state.value.selectedId?.let{open(it)}
   }catch(e:CancellationException){throw e}
   catch(e:Exception){if(valid(ticket)&&version==refreshVersion){
    val denied=(e as? RoutineFailure)?.code in setOf("UNAUTHENTICATED","FORBIDDEN","ROUTINE_NOT_FOUND")
    mutable.update{it.copy(refreshing=false,
     access=if(denied)RoutineAccess.Revoked else it.access,noActiveRelationship=false,
     relationship=if(denied)AthleteResource(AthleteRoutinePhase.Unavailable)else it.relationship,
     list=AthleteResource(AthleteRoutinePhase.Error,error=message(e)),
     today=AthleteResource(AthleteRoutinePhase.Error,error=message(e)),
     detail=AthleteResource(AthleteRoutinePhase.Unavailable))}
   }}
  }
 }
 fun filter(date:LocalDate?){mutable.update{it.copy(date=date)};refresh(force=true)}
 fun refresh(force:Boolean=false){
  if(session==null || refreshJob?.isActive==true && !force)return
  if(sync!=null){if(force)refreshJob?.cancel();if(force)refreshJob=null;syncRefresh();return}
  refreshJob?.cancel();val ticket=epoch;val version=++refreshVersion;val date=state.value.date
  mutable.update{it.copy(relationship=AthleteResource(AthleteRoutinePhase.Loading),today=AthleteResource(AthleteRoutinePhase.Loading),list=AthleteResource(AthleteRoutinePhase.Loading),detail=AthleteResource())}
  detailJob?.cancel();detailVersion++
  refreshJob=viewModelScope.launch{
   try{
    val link=current()
    if(!valid(ticket)||version!=refreshVersion)return@launch
    if(link==null){mutable.update{it.copy(relationship=AthleteResource(AthleteRoutinePhase.Empty),todayDate=gymDate(),today=AthleteResource(AthleteRoutinePhase.Empty),list=AthleteResource(AthleteRoutinePhase.Unavailable),detail=AthleteResource(AthleteRoutinePhase.Unavailable))};return@launch}
    mutable.update{it.copy(relationship=AthleteResource(AthleteRoutinePhase.Content,link))}
    supervisorScope{
     if(active && visibleToday!=false)launch{loadList(ticket,version,true,gymDate(),link.id)}
     if(active && visibleToday!=true)launch{loadList(ticket,version,false,date,link.id)}
    }
    if(valid(ticket)&&version==refreshVersion)state.value.selectedId?.let{open(it)}
   }catch(e:CancellationException){throw e}catch(e:Exception){
    if(valid(ticket)&&version==refreshVersion)mutable.update{it.copy(relationship=AthleteResource(AthleteRoutinePhase.Error,error=message(e)),today=AthleteResource(AthleteRoutinePhase.Error,error=message(e)),list=AthleteResource(AthleteRoutinePhase.Error,error=message(e)))}
   }
  }
 }
 private suspend fun loadList(ticket:Long,version:Long,today:Boolean,date:LocalDate?,link:String){
  val result=try{val rows=routines(date).filter{it.relationshipId==link && it.athlete.id==session?.user?.id};AthleteResource(if(rows.isEmpty())AthleteRoutinePhase.Empty else AthleteRoutinePhase.Content,rows)}
  catch(e:CancellationException){throw e}catch(e:Exception){AthleteResource<List<Routine>>(AthleteRoutinePhase.Error,error=message(e))}
  if(valid(ticket)&&version==refreshVersion)mutable.update{ val next=if(today)it.copy(today=result,todayDate=date)else it.copy(list=result); if(result.phase==AthleteRoutinePhase.Error && next.completion==CompletionPhase.Confirmed)next.copy(completion=CompletionPhase.ReloadFailed,notice="Rutina completada. No pudimos actualizar la información. Inténtalo de nuevo.")else next }
 }
 fun open(id:String){
  if(session==null)return
  if(detailJob?.isActive==true && state.value.selectedId==id)return
  detailJob?.cancel();val ticket=epoch;val version=++detailVersion
  mutable.update{it.copy(selectedId=id,detail=if(it.selectedId==id && it.detail.phase==AthleteRoutinePhase.Content)it.detail else AthleteResource(AthleteRoutinePhase.Loading))}
  detailJob=viewModelScope.launch{
   try{val r=if(sync!=null)sync.detail(session!!.user.id,id,state.value.access!=RoutineAccess.Online)
    ?:throw RoutineFailure("ROUTINE_NOT_FOUND") else routine(id);if(valid(ticket)&&version==detailVersion)mutable.update{
    if(r.id==id && r.athlete.id==session?.user?.id && r.relationshipId==it.relationship.value?.id)
     it.copy(detail=AthleteResource(AthleteRoutinePhase.Content,r))
    else it.copy(detail=AthleteResource(AthleteRoutinePhase.Unavailable))
   }}catch(e:CancellationException){throw e}catch(e:Exception){if(valid(ticket)&&version==detailVersion){if((e as? RoutineFailure)?.code in setOf("FORBIDDEN","ROUTINE_NOT_FOUND","RELATIONSHIP_NOT_ACTIVE"))hide(id);mutable.update{it.copy(detail=AthleteResource(if((e as? RoutineFailure)?.code in setOf("FORBIDDEN","ROUTINE_NOT_FOUND","RELATIONSHIP_NOT_ACTIVE"))AthleteRoutinePhase.Unavailable else AthleteRoutinePhase.Error,error=message(e))) }}}
  }
 }
 fun submit(exerciseId:String?=null){
  val s=state.value;val r=s.detail.value?:return
  val owner=session?:return
  if(exerciseId!=null && r.exercises.none{it.id==exerciseId && it.completedAt==null})return
  if(sessions.value!==owner || s.refreshing || s.pendingId!=null || !canCompleteRoutine(r,s.relationship.value,gymDate()))return
  if(exerciseId!=null && s.queuedExercises.any{it.routineId==r.id && it.exerciseId==exerciseId})return
  if(exerciseId!=null && exerciseEdits!=null && (s.access==RoutineAccess.OfflineCached || !connected ||
      s.queuedExercises.any{it.routineId==r.id && it.error==null})){
   queueExercise(owner,r,exerciseId)
   return
  }
  if(s.access!=RoutineAccess.Online)return
  val ticket=epoch
  pendingRoutine=r
  mutable.update{it.copy(pendingId=r.id,completion=CompletionPhase.Sending,notice=null)}
  mutationJob=viewModelScope.launch{
   try{
    val receipt=if(exerciseId==null)complete(r.id) else checkNotNull(completeExercise)(r.id,exerciseId)
    ensureActive()
    if(!valid(ticket) || sessions.value!==owner || pendingRoutine!==r)return@launch
    val result=receipt.routine
    require(owns(result,r) && if(exerciseId==null) result.status==RoutineStatus.COMPLETED && result.completedAt!=null
     else result.exercises.any{it.id==exerciseId && it.completedAt!=null})
    if(valid(ticket) && pendingRoutine===r){
     invalidateReads()
     try{sync?.confirmed(owner.user.id,result)}catch(e:CancellationException){throw e}catch(_:Exception){sync?.invalidate(owner.user.id)}
     ensureActive()
     if(!valid(ticket) || sessions.value!==owner || pendingRoutine!==r)return@launch
     if(state.value.relationship.value?.id==r.relationshipId)applyResult(result)else hide(r.id)
     pendingRoutine=null
     mutable.update{it.copy(pendingId=null,completion=CompletionPhase.Confirmed,notice=if(result.status==RoutineStatus.COMPLETED)"¡Rutina completada correctamente!" else "Ejercicio confirmado.")}
     if(receipt.created && result.status==RoutineStatus.COMPLETED && state.value.relationship.value?.id==r.relationshipId && hapticCompletions.add(r.id)){
      confirmHaptic?.invoke(r.athlete.id)
     }
     refresh(force=true)
    }
   }catch(e:CancellationException){throw e}catch(e:Exception){if(valid(ticket)){
    val code=(e as? RoutineFailure)?.code
    if(exerciseId!=null && exerciseEdits!=null && code in setOf("TIMEOUT","OFFLINE","SERVICE_UNAVAILABLE")){
     pendingRoutine=null
     queueExercise(owner,r,exerciseId)
     return@launch
    }
    val ambiguous=code==null || code in setOf("TIMEOUT","OFFLINE","SERVICE_UNAVAILABLE","INVALID_RESPONSE","UNEXPECTED")
    mutable.update{it.copy(completion=if(ambiguous)CompletionPhase.Uncertain else CompletionPhase.Idle,pendingId=if(ambiguous)r.id else null,notice=if(ambiguous)"Resultado incierto. Comprueba el estado antes de continuar." else message(e))}
    if(!ambiguous){pendingRoutine=null;refresh(force=true)}
   }}
  }
 }
 private fun queueExercise(owner:SessionState.Authenticated,routine:Routine,exerciseId:String){
  val ticket=epoch
  mutable.update{it.copy(pendingId=routine.id,completion=CompletionPhase.Sending,notice=null)}
  mutationJob=viewModelScope.launch {
   try {
    checkNotNull(exerciseEdits).enqueue(owner.user.id,routine,exerciseId)
    ensureActive()
    if(valid(ticket))mutable.update{it.copy(pendingId=null,completion=CompletionPhase.Idle,notice=null)}
   }catch(cancelled:CancellationException){throw cancelled}
   catch(_:Exception){if(valid(ticket))mutable.update{it.copy(pendingId=null,completion=CompletionPhase.Idle,
    notice="No se pudo guardar el ejercicio en este dispositivo. Actualiza la rutina.")}}
  }
 }
 fun dismissOfflineFailures(){
  val owner=session?:return
  viewModelScope.launch{exerciseEdits?.dismissFailures(owner.user.id)}
 }
 private fun applyResult(r:Routine){if(r.relationshipId!=state.value.relationship.value?.id || r.athlete.id!=session?.user?.id)return;mutable.update{s->
  fun replace(resource:AthleteResource<List<Routine>>)=resource.copy(value=resource.value?.map{if(it.id==r.id)r else it})
  s.copy(detail=if(s.selectedId==r.id)AthleteResource(AthleteRoutinePhase.Content,r)else s.detail,today=replace(s.today),list=replace(s.list))
 }}
 fun checkResult(){
  val source=pendingRoutine?:return
  if(state.value.completion==CompletionPhase.Sending || checkJob?.isActive==true)return
  val ticket=epoch
  mutable.update{it.copy(checking=true)}
  checkJob=viewModelScope.launch{
   try{
    val observed=try{routine(source.id)}catch(e:RoutineFailure){
     if(e.code in setOf("FORBIDDEN","ROUTINE_NOT_FOUND","RELATIONSHIP_NOT_ACTIVE"))null else throw e
    }
    if(!valid(ticket)||pendingRoutine!==source)return@launch
    if(observed==null)hide(source.id)
    if(observed!=null)require(owns(observed,source) && (observed.status!=RoutineStatus.COMPLETED || observed.completedAt!=null))
    // A read of the current relationship is required even after a successful E14:
    // authorization may have changed while that read was in flight.
    val link=current()
    if(!valid(ticket)||pendingRoutine!==source)return@launch
    invalidateReads()
    val accessible=observed!=null && link?.id==source.relationshipId && link.endedAt==null
    mutable.update{it.copy(relationship=if(link==null)AthleteResource(AthleteRoutinePhase.Empty)else AthleteResource(AthleteRoutinePhase.Content,link))}
    if(accessible)applyResult(observed!!)else{
     sync?.invalidate(session!!.user.id)
     hide(source.id)
     mutable.update{it.copy(today=AthleteResource(),list=AthleteResource(),detail=AthleteResource(AthleteRoutinePhase.Unavailable))}
    }
    mutable.update{it.copy(completion=CompletionPhase.Observed,checking=false,notice=when{
     !accessible->"Ya no puedes consultar esta rutina. No pudimos confirmar el resultado del envío. Revisa el estado antes de continuar."
     observed!!.status==RoutineStatus.COMPLETED->"La rutina aparece como completada, pero no pudimos confirmar si este envío la completó."
     else->"La rutina aparece como "+observed.status.label()+". Revisa su estado antes de volver a intentarlo."
    })}
   }catch(e:CancellationException){throw e}catch(_:Exception){if(valid(ticket)&&pendingRoutine===source)mutable.update{it.copy(checking=false,notice="No se pudo comprobar. La operación sigue bloqueada.")}}
  }
 }
 fun acknowledge(){
  if(state.value.completion==CompletionPhase.Observed && !state.value.checking){
   pendingRoutine=null;mutable.update{it.copy(pendingId=null,completion=CompletionPhase.Idle)};refresh(force=true)
  }
 }
 private fun message(e:Exception)=when((e as? RoutineFailure)?.code){
  "ROUTINE_NOT_COMPLETABLE"->"Esta rutina no puede completarse."
  "ROUTINE_NOT_FOUND","RELATIONSHIP_NOT_ACTIVE","FORBIDDEN"->"El recurso ya no está disponible. Actualiza el vínculo."
  "UNAUTHENTICATED"->"Tu sesión ha terminado. Inicia sesión nuevamente."
  "VERSION_CONFLICT"->"La rutina cambió. Consulta su estado actual."
  else->"No pudimos cargar la información. Inténtalo de nuevo."
 }
}
