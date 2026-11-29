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

enum class HabitPhase { Idle, Sending, Confirmed, SaveError, Conflict, Uncertain, Observed, ReloadFailed }
data class HabitOperation(val key:String,val account:String,val source:HabitDay,val draft:HabitDraft,val reset:Boolean)
data class HabitUiState(
 val summary:HabitSummary?=null,val confirmed:HabitDay?=null,val draft:HabitDraft?=null,
 val loading:Boolean=false,val readError:String?=null,val notice:String?=null,
 val phase:HabitPhase=HabitPhase.Idle,val pending:HabitOperation?=null,
 val checking:Boolean=false,val observed:Boolean=false,val summaryFresh:Boolean=false,
 val resetVersion:Long=0,val accountId:String?=null
){
 val canEdit get()=confirmed!=null && !loading && pending==null && readError==null && (phase!=HabitPhase.Confirmed || summaryFresh)
 val dirty get()=draft!=null && draft!=confirmed?.draft
}
@HiltViewModel
class HabitViewModel @Inject constructor(
 private val getSummary:GetHabitSummary,private val getDay:GetHabitDay,
 private val save:SaveHabits,private val reset:ResetHabits,observe:ObserveSession
):ViewModel(){
 private val mutable=MutableStateFlow(HabitUiState())
 val state:StateFlow<HabitUiState> = mutable.asStateFlow()
 private var account:SessionState.Authenticated?=null
 private var epoch=0L
 private var readVersion=0L
 private var loadJob:Job?=null
 private var mutationJob:Job?=null
 private var checkJob:Job?=null
 init{viewModelScope.launch{observe().collect{value->
  val next=(value as? SessionState.Authenticated)?.takeIf{it.user.role==Role.ATHLETE}
  if(next!=account){
   epoch++;readVersion++;account=next
   listOf(loadJob,mutationJob,checkJob).forEach{it?.cancel()}
   mutable.value=HabitUiState(accountId=next?.user?.id)
   if(next!=null)refresh()
  }
 }}}
 fun leave(){readVersion++;loadJob?.cancel();mutable.update{it.copy(loading=false)}}
 private fun invalidateReads(){readVersion++;loadJob?.cancel()}
 private fun valid(e:Long)=account!=null && epoch==e
 private fun precondition(a:HabitDay,b:HabitDay)=a.date==b.date && a.id==b.id && a.revision==b.revision && a.resetGeneration==b.resetGeneration
 fun refresh(){
  if(account==null || loadJob?.isActive==true || mutationJob?.isActive==true)return
  if(mutable.value.pending!=null){checkResult();return}
  val e=epoch;val v=++readVersion
  mutable.update{it.copy(loading=true,readError=null)}
  loadJob=viewModelScope.launch{
   try{
    val summary=getSummary();ensureActive()
    if(valid(e) && v==readVersion && mutable.value.pending==null)applySummary(summary)
   }catch(ex:CancellationException){throw ex}
   catch(_:Exception){if(valid(e)&&v==readVersion)mutable.update{it.copy(loading=false,readError="No se pudo actualizar hábitos. Reintenta.",summaryFresh=false,
    phase=if(it.phase==HabitPhase.Confirmed)HabitPhase.ReloadFailed else it.phase)}}
  }
 }
 private fun applySummary(s:HabitSummary){
  mutable.update{old->
   val sameDate=old.confirmed?.date==s.businessDate
   old.copy(summary=s,confirmed=s.today,draft=if(sameDate && old.dirty)old.draft else s.today.draft,
    loading=false,readError=null,summaryFresh=true,
    notice=if(!sameDate && old.confirmed!=null)"El día cambió; revisa los hábitos de la fecha actual." else old.notice)
  }
 }
 fun edit(index:Int,value:Boolean){
  if(!mutable.value.canEdit)return
  mutable.update{val d=it.draft?:it.confirmed!!.draft;it.copy(draft=when(index){0->d.copy(water=value);1->d.copy(sleep=value);2->d.copy(stretching=value);else->d})}
 }
 fun submit(resetDay:Boolean=false){
  val current=mutable.value;val who=account?:return
  val source=current.confirmed?:return
  if(mutationJob?.isActive==true || !current.canEdit || (resetDay && !source.exists) || (!resetDay && !current.dirty))return
  val operation=HabitOperation(UUID.randomUUID().toString(),who.user.id,source,current.draft?:source.draft,resetDay)
  val e=epoch
  invalidateReads()
  mutable.update{it.copy(pending=operation,phase=HabitPhase.Sending,notice=null,observed=false,loading=false)}
  mutationJob=viewModelScope.launch{
   var sent=false
   try{
    val remote=getSummary();ensureActive()
    if(!valid(e) || mutable.value.pending?.key!=operation.key)return@launch
    if(remote.businessDate!=source.date || !precondition(remote.today,source)){
     mutable.update{it.copy(phase=HabitPhase.Conflict,notice="El registro cambió. Revisa el estado remoto.",observed=false)}
     reconcile(operation,e);return@launch
    }
    sent=true
    val result=if(resetDay){reset(source);null}else save(source,operation.draft)
    ensureActive()
    if(!valid(e) || mutable.value.pending?.key!=operation.key)return@launch
    if(result!=null && (result.date!=source.date || result.resetGeneration!=source.resetGeneration || !result.exists ||
      (source.id!=null && result.id!=source.id) || result.draft!=operation.draft || result.steps!=source.steps))
     throw HabitFailure("INVALID_RESPONSE",true)
    mutable.update{it.copy(pending=null,confirmed=result,draft=result?.draft,summary=if(resetDay)null else it.summary,
     phase=HabitPhase.Confirmed,notice=if(resetDay)"Registro restablecido por el servidor." else "Hábitos confirmados por el servidor.",
     summaryFresh=false,resetVersion=it.resetVersion+if(resetDay)1 else 0)}
    try{
     val summary=getSummary();ensureActive()
     if(valid(e) && mutable.value.pending==null)applySummary(summary)
    }catch(ex:CancellationException){throw ex}
    catch(_:Exception){if(valid(e))mutable.update{it.copy(phase=HabitPhase.ReloadFailed,readError="Operación confirmada. Falta actualizar el resumen.",summaryFresh=false)}}
   }catch(ex:CancellationException){throw ex}
   catch(ex:Exception){
    if(valid(e) && mutable.value.pending?.key==operation.key){
     val failure=ex as? HabitFailure
     val uncertain=sent && (failure?.ambiguous!=false)
     when{
      failure?.code=="VERSION_CONFLICT"->{
       mutable.update{it.copy(phase=HabitPhase.Conflict,notice="Progreso desactualizado. Revisa el estado remoto.")}
       reconcile(operation,e)
      }
      uncertain->{mutable.update{it.copy(phase=HabitPhase.Uncertain,notice="Resultado incierto. Comprueba el estado antes de volver a guardar.")}}
      else->mutable.update{it.copy(pending=null,phase=HabitPhase.SaveError,notice="No se confirmó el guardado. Se conserva tu borrador.")}
     }
    }
   }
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
   if(summary.businessDate==day.date && summary.today!=day)throw HabitFailure("VERSION_CONFLICT")
   val changedDate=summary.businessDate!=op.source.date
   val coincides=if(op.reset)!day.exists && day.resetGeneration>op.source.resetGeneration else day.draft==op.draft && day.exists && day.resetGeneration==op.source.resetGeneration && (op.source.id==null || day.id==op.source.id)
   mutable.update{it.copy(summary=summary,confirmed=summary.today,draft=if(changedDate)summary.today.draft else op.draft,
    phase=if(it.phase==HabitPhase.Conflict)HabitPhase.Conflict else HabitPhase.Observed,
    observed=true,checking=false,loading=false,readError=null,summaryFresh=true,
    notice=if(changedDate)"El día cambió. Estado remoto observado; revisa antes de continuar."
     else if(coincides)"Estado remoto coincidente observado; no demuestra la causa del cambio."
     else "Estado remoto diferente observado. Revisa antes de continuar.")}
  }catch(ex:CancellationException){throw ex}
  catch(_:Exception){if(valid(e)&&mutable.value.pending?.key==op.key)mutable.update{it.copy(checking=false,observed=false,notice="No se pudo comprobar el resultado. El envío permanece bloqueado.")}}
 }
 fun acknowledge(keepDraft:Boolean=false){
  val state=mutable.value
  if(state.pending==null || !state.observed || state.checking)return
  mutable.update{it.copy(pending=null,observed=false,phase=HabitPhase.Idle,
   resetVersion=it.resetVersion+if(state.pending.reset && it.confirmed?.date==state.pending.source.date && (it.confirmed.resetGeneration>state.pending.source.resetGeneration))1 else 0,
   draft=if(keepDraft && it.confirmed?.date==state.pending.source.date && !state.pending.reset)state.pending.draft else it.confirmed?.draft,
   notice=if(keepDraft)"Borrador preparado sobre el estado remoto. Confirma Guardar para aplicarlo." else "Estado remoto revisado.")}
 }
}
