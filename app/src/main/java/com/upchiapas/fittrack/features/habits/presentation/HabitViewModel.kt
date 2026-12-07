package com.upchiapas.fittrack.features.habits.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.upchiapas.fittrack.features.habits.domain.*
import com.upchiapas.fittrack.features.auth.domain.*
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.util.UUID
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import com.upchiapas.fittrack.features.routines.domain.RoutineConnectivity

enum class HabitPhase { Idle, Sending, Confirmed, SaveError, Conflict, Uncertain, Observed, ReloadFailed }
data class HabitOperation(val key:String,val account:String,val source:HabitDay,val draft:HabitDraft,val reset:Boolean)
data class HabitUiState(
 val summary:HabitSummary?=null,val confirmed:HabitDay?=null,val draft:HabitDraft?=null,
 val loading:Boolean=false,val readError:String?=null,val notice:String?=null,
 val phase:HabitPhase=HabitPhase.Idle,val pending:HabitOperation?=null,
 val checking:Boolean=false,val observed:Boolean=false,val summaryFresh:Boolean=false,
 val resetVersion:Long=0,val accountId:String?=null,
 val writeKey:HabitMutationKey?=null,val civilDate:LocalDate?=null,val sessionGeneration:Long?=null,
 val offlineEditing:Boolean=false,val queued:PendingHabits?=null
){
 val localDraft get()=queued?.takeIf{it.date==confirmed?.date && it.error==null}?.values ?: confirmed?.draft
 val canEdit get()=confirmed!=null && !loading && pending==null &&
  (readError==null && (phase!=HabitPhase.Confirmed || summaryFresh) || offlineEditing) && queued?.takeIf{it.date==confirmed?.date}?.error==null
 val dirty get()=draft!=null && draft!=localDraft
}
@HiltViewModel
class HabitViewModel @Inject constructor(
 private val getSummary:GetHabitSummary,private val getDay:GetHabitDay,
 private val save:SaveHabits,private val reset:ResetHabits,observe:ObserveSession,
 private val review:ReviewHabitMutation?=null,
 private val changes:HabitMutationCoordinator?=null,
 private val clock:Clock=Clock.systemUTC(),
 private val connectivity:RoutineConnectivity?=null,
 private val offline:OfflineHabitEdits?=null
):ViewModel(){
 private val mutable=MutableStateFlow(HabitUiState())
 val state:StateFlow<HabitUiState> = mutable.asStateFlow()
 private var account:SessionState.Authenticated?=null
 private var epoch=0L
 private var readVersion=0L
 private var loadJob:Job?=null
 private var mutationJob:Job?=null
 private var checkJob:Job?=null
 private val zone=ZoneId.of("America/Merida")
 private var dateJob:Job?=null
 private var lastCivilDate:LocalDate?=null
 private var minimumDate:LocalDate?=null
 private var offlineJob:Job?=null
 private var connected=true

 private fun civilDate()=LocalDate.now(clock.withZone(zone))

 private fun scheduleMidnight(){
  dateJob?.cancel()
  val midnight=civilDate().plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
  dateJob=viewModelScope.launch {
   delay((midnight-clock.millis()).coerceAtLeast(1L))
   dateJob=null
   refresh()
   if(dateJob==null && account!=null)scheduleMidnight()
  }
 }

 private fun advanceDate(){
  val today=civilDate()
  val previous=lastCivilDate
  if(today==previous)return
  lastCivilDate=today
  if(previous!=null && today>previous){
   minimumDate=today
   invalidateReads()
   loadJob=null
   mutable.update { old ->
    old.copy(confirmed=null,draft=null,loading=false,readError=null,summaryFresh=false,offlineEditing=false,queued=null,
     phase=if(old.pending==null)HabitPhase.Idle else old.phase,
     notice=if(old.pending==null)null else old.notice)
   }
  }
  mutable.update { it.copy(civilDate=today) }
  scheduleMidnight()
 }

 private fun accepts(summary:HabitSummary):Boolean {
  advanceDate()
  val earliest=listOfNotNull(minimumDate,mutable.value.confirmed?.date).maxOrNull()
  return earliest==null || summary.businessDate>=earliest
 }

 init {
  connectivity?.let { monitor -> viewModelScope.launch {
   var wasOffline=false
   monitor.available.collect { online ->
    connected=online
    if(!online && offline!=null)mutable.update{it.copy(offlineEditing=it.confirmed?.date==civilDate())}
    if(online && wasOffline)refresh()
    wasOffline=!online
   }
  } }
 }
 init{viewModelScope.launch{observe().collect{value->
  val next=(value as? SessionState.Authenticated)?.takeIf{it.user.role==Role.ATHLETE}
  if(next!=account){
   epoch++;readVersion++;account=next
   listOf(loadJob,mutationJob,checkJob,dateJob,offlineJob).forEach{it?.cancel()}
   lastCivilDate=null;minimumDate=null
   mutable.value=HabitUiState(accountId=next?.user?.id,sessionGeneration=next?.generation)
   if(next!=null){
    val owner=next.user.id
    if(offline!=null)offlineJob=viewModelScope.launch {
     mutable.map{it.confirmed}.distinctUntilChanged().collectLatest { day ->
      if(day==null)return@collectLatest
      offline.edits(owner,day).collect { row ->
       mutable.update { old ->
        if(account!==next || old.confirmed!=day) old else old.copy(queued=row,
         draft=if(old.dirty)old.draft else row?.takeIf{it.date==day.date && it.error==null}?.values ?: day.draft)
       }
      }
     }
    }
    refresh()
   }
  }
 }}}
 init { changes?.let { coordinator -> viewModelScope.launch {
  coordinator.changes.collect { notice ->
   if(notice!=null && notice.owner==account?.user?.id) {
    invalidateReads()
    val confirmed=notice.confirmedDay
    if(notice.reset && mutable.value.confirmed?.date==notice.date &&
      (mutable.value.confirmed?.resetGeneration?:0)<notice.generation) {
     mutable.update{it.copy(confirmed=null,draft=null,summary=null,summaryFresh=false)}
    }
    if(notice.action in setOf("steps","offline-manual") && confirmed!=null && mutable.value.pending==null &&
      mutable.value.confirmed?.date==confirmed.date && mutable.value.confirmed?.resetGeneration==confirmed.resetGeneration &&
      (mutable.value.confirmed?.revision?:0)<=(confirmed.revision?:0)) {
     mutable.update{old->old.copy(confirmed=confirmed,draft=if(old.dirty)old.draft else confirmed.draft,
      summaryFresh=false,notice=if(notice.action=="steps")"Pasos guardados. Actualizando tu progreso." else "Hábitos sincronizados.")}
    }
    if(mutable.value.pending==null)refresh()
   }
  }
 } } }
 fun leave(){readVersion++;loadJob?.cancel();mutable.update{it.copy(loading=false)}}
 private fun invalidateReads(){readVersion++;loadJob?.cancel()}
 private fun valid(e:Long)=account!=null && epoch==e
 private fun precondition(a:HabitDay,b:HabitDay)=a.date==b.date && a.id==b.id && a.revision==b.revision && a.resetGeneration==b.resetGeneration
 fun refresh(){
  if(account==null)return
  advanceDate()
  if(loadJob?.isActive==true || mutationJob?.isActive==true)return
  if(mutable.value.pending!=null){checkResult();return}
  val e=epoch;val v=++readVersion
  mutable.update{it.copy(loading=true,readError=null)}
  loadJob=viewModelScope.launch{
   try{
    val summary=getSummary();ensureActive()
    if(valid(e) && v==readVersion && mutable.value.pending==null) {
     if(accepts(summary))applySummary(summary)
     else mutable.update{it.copy(loading=false,readError="No pudimos comprobar tus hábitos de hoy. Inténtalo de nuevo.")}
    }
   }catch(ex:CancellationException){throw ex}
   catch(ex:Exception){if(valid(e)&&v==readVersion) {
    val temporary=ex.isTemporaryHabitReadFailure()
    val cached=if(temporary)getSummary.cached() ?: mutable.value.summary ?: try {
     offline?.cached(account!!.user.id)
    } catch(cancelled:CancellationException){throw cancelled} catch(_:Exception){null} else null
    ensureActive()
    if(!valid(e)||v!=readVersion)return@launch
    val today=cached?.today?.takeIf{it.date==civilDate()}
    mutable.update { old -> old.copy(
     summary=cached,confirmed=if(temporary)old.confirmed ?: today else null,
     draft=if(temporary)old.draft ?: today?.draft else null,loading=false,summaryFresh=false,
     offlineEditing=offline!=null && temporary && (old.confirmed?.date==civilDate() || today!=null),
     readError="No se pudo actualizar hábitos. Reintenta.",
     phase=if(old.phase==HabitPhase.Confirmed)HabitPhase.ReloadFailed else old.phase)
    }
   }}
  }
 }
 private fun applySummary(s:HabitSummary){
  mutable.update{old->
   val sameDate=old.confirmed?.date==s.businessDate
   old.copy(summary=s,confirmed=s.today,draft=if(sameDate && old.dirty)old.draft else old.queued?.takeIf{sameDate && it.date==s.businessDate && it.error==null}?.values ?: s.today.draft,
    loading=false,readError=null,summaryFresh=true,offlineEditing=false,
    notice=if(!sameDate && old.confirmed!=null)"Cambió el día. Revisa tus hábitos de hoy." else old.notice)
  }
 }
 fun edit(index:Int,value:Boolean){
  if(!mutable.value.canEdit)return
  mutable.update{val d=it.draft?:it.localDraft?:it.confirmed!!.draft;it.copy(draft=when(index){0->d.copy(water=value);1->d.copy(sleep=value);2->d.copy(stretching=value);else->d})}
 }
 fun submit(resetDay:Boolean=false){
  val who=account?:return
  advanceDate()
  val current=mutable.value
  val source=current.confirmed?:return
  if(mutationJob?.isActive==true || !current.canEdit || (resetDay && !source.exists) || (!resetDay && !current.dirty))return
  if(resetDay && (!connected || current.offlineEditing || current.queued?.date==source.date))return
  if(!resetDay && offline!=null && (!connected || current.offlineEditing || current.queued!=null)){
   queue(who,source,current.localDraft ?: source.draft,requireNotNull(current.draft))
   return
  }
  val operation=HabitOperation(UUID.randomUUID().toString(),who.user.id,source,current.draft?:source.draft,resetDay)
  val e=epoch
  invalidateReads()
  mutable.update{it.copy(pending=operation,phase=HabitPhase.Sending,notice=null,observed=false,loading=false,writeKey=null)}
  mutationJob=viewModelScope.launch{
   var sent=false
   try{
    val remote=getSummary();ensureActive()
    if(!valid(e) || mutable.value.pending?.key!=operation.key)return@launch
    if(!accepts(remote) || remote.businessDate!=source.date || !precondition(remote.today,source)){
     mutable.update{it.copy(phase=HabitPhase.Conflict,notice="El registro cambió. Revisa el estado antes de continuar.",observed=false)}
     reconcile(operation,e);return@launch
    }
    sent=true
    val result=if(resetDay){reset(source);null}else save(source,operation.draft)
    ensureActive()
    if(!valid(e) || mutable.value.pending?.key!=operation.key)return@launch
    if(result!=null && (result.date!=source.date || result.resetGeneration!=source.resetGeneration || !result.exists ||
      (source.id!=null && result.id!=source.id) || result.draft!=operation.draft || result.steps!=source.steps))
     throw HabitFailure("INVALID_RESPONSE",true)
    advanceDate()
    val currentDayResult=result?.takeIf{minimumDate?.let{minimum->it.date>=minimum}!=false}
    mutable.update{it.copy(pending=null,confirmed=currentDayResult,draft=currentDayResult?.draft,summary=if(resetDay)null else it.summary,
     phase=HabitPhase.Confirmed,notice=if(resetDay)"Registro de hoy restablecido." else "Hábitos guardados.",
     summaryFresh=false,resetVersion=it.resetVersion+if(resetDay)1 else 0)}
    try{
     val summary=getSummary();ensureActive()
     if(valid(e) && mutable.value.pending==null){
      if(!accepts(summary))throw HabitFailure("INVALID_RESPONSE")
      applySummary(summary)
     }
    }catch(ex:CancellationException){throw ex}
    catch(_:Exception){if(valid(e))mutable.update{it.copy(phase=HabitPhase.ReloadFailed,readError="Cambios guardados. No pudimos actualizar tu progreso.",summaryFresh=false)}}
   }catch(ex:CancellationException){throw ex}
   catch(ex:Exception){
    if(valid(e) && mutable.value.pending?.key==operation.key){
     val failure=ex as? HabitFailure
     mutable.update{it.copy(writeKey=failure?.operation)}
     val uncertain=sent && (failure?.ambiguous!=false)
     if(!sent && !resetDay && offline!=null && ex.isTemporaryHabitReadFailure()){
      mutable.update{it.copy(pending=null,offlineEditing=true)}
      queue(who,source,source.draft,operation.draft)
      return@launch
     }
     when{
      failure?.code=="VERSION_CONFLICT"->{
       mutable.update{it.copy(phase=HabitPhase.Conflict,notice="El progreso cambió. Revisa el estado antes de continuar.")}
       reconcile(operation,e)
      }
      uncertain->{mutable.update{it.copy(phase=HabitPhase.Uncertain,notice="Resultado incierto. Comprueba el estado antes de volver a guardar.")}}
      else->mutable.update{it.copy(pending=null,phase=HabitPhase.SaveError,notice="No se confirmó el guardado. Se conserva tu borrador.")}
     }
    }
   }
  }
 }
 private fun queue(owner:SessionState.Authenticated, day:HabitDay, from:HabitDraft, to:HabitDraft){
  val ticket=epoch
  invalidateReads()
  mutable.update{it.copy(loading=true,phase=HabitPhase.Sending,notice=null)}
  mutationJob=viewModelScope.launch{
   try{
    checkNotNull(offline).enqueue(owner.user.id,day,from,to)
    ensureActive()
    if(valid(ticket) && mutable.value.confirmed?.date==day.date)
     mutable.update{it.copy(draft=to,loading=false,phase=HabitPhase.Idle)}
   }catch(cancelled:CancellationException){throw cancelled}
   catch(_:Exception){if(valid(ticket))mutable.update{it.copy(loading=false,phase=HabitPhase.SaveError,notice="No pudimos guardar los cambios en este dispositivo.")}}
  }
 }
 fun discardOffline(){
  val owner=account?:return
  val entry=mutable.value.queued?.takeIf{it.error!=null}?:return
  viewModelScope.launch{
   offline?.discard(owner.user.id,entry.date)
   if(account===owner)mutable.update{it.copy(queued=null,draft=it.confirmed?.draft)}
   refresh()
  }
 }
 fun checkResult(){
  val op=mutable.value.pending?:return
  if(checkJob?.isActive==true || mutable.value.checking || mutable.value.phase==HabitPhase.Sending)return
  val e=epoch
  checkJob=viewModelScope.launch{reconcile(op,e)}
 }
 private suspend fun reconcile(op:HabitOperation,e:Long){
  if(!valid(e)||mutable.value.pending?.key!=op.key)return
  mutable.update{it.copy(checking=true,observed=false)}
  try{
   val day=getDay(op.source.date);val summary=getSummary();currentCoroutineContext().ensureActive()
   if(!valid(e)||mutable.value.pending?.key!=op.key)return
   if(!accepts(summary))throw HabitFailure("INVALID_RESPONSE")
   if(summary.businessDate==day.date && summary.today!=day)throw HabitFailure("VERSION_CONFLICT")
   val changedDate=summary.businessDate!=op.source.date
   val coincides=if(op.reset)!day.exists && day.resetGeneration>op.source.resetGeneration else day.draft==op.draft && day.exists && day.resetGeneration==op.source.resetGeneration && (op.source.id==null || day.id==op.source.id)
   mutable.update{it.copy(summary=summary,confirmed=summary.today,draft=if(changedDate)summary.today.draft else op.draft,
    phase=if(it.phase==HabitPhase.Conflict)HabitPhase.Conflict else HabitPhase.Observed,
    observed=true,checking=false,loading=false,readError=null,summaryFresh=true,
    notice=if(changedDate)"Cambió el día. Revisa el registro de hoy antes de continuar."
     else if(coincides)"El registro coincide con los cambios enviados, pero no pudimos confirmar quién los guardó."
     else "El registro es diferente de tus cambios. Revisa antes de continuar.")}
  }catch(ex:CancellationException){throw ex}
  catch(_:Exception){if(valid(e)&&mutable.value.pending?.key==op.key)mutable.update{it.copy(checking=false,observed=false,notice="No pudimos comprobar el resultado. No vuelvas a guardar todavía.")}}
 }
 fun acknowledge(keepDraft:Boolean=false){
  val state=mutable.value
  if(state.pending==null || !state.observed || state.checking)return
  val ticket=epoch
  fun finish() {
   if(!valid(ticket) || mutable.value.pending?.key!=state.pending.key)return
   mutable.update{it.copy(pending=null,observed=false,phase=HabitPhase.Idle,writeKey=null,
    resetVersion=it.resetVersion+if(state.pending.reset && it.confirmed?.date==state.pending.source.date && (it.confirmed.resetGeneration>state.pending.source.resetGeneration))1 else 0,
    draft=if(keepDraft && it.confirmed?.date==state.pending.source.date && !state.pending.reset)state.pending.draft else it.confirmed?.draft,
    notice=if(keepDraft)"Borrador preparado con este estado. Confirma Guardar para aplicarlo." else "Estado revisado.")}
  }
  if(review==null)finish() else viewModelScope.launch {
   if(review.invoke(state.writeKey))finish()
   else if(valid(ticket))mutable.update{it.copy(notice="Hay otra operación pendiente de comprobar y revisar.")}
  }
 }
}
