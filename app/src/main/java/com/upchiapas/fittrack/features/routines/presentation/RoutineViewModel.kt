package com.upchiapas.fittrack.features.routines.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.upchiapas.fittrack.features.routines.domain.*
import com.upchiapas.fittrack.features.coaching.domain.*
import com.upchiapas.fittrack.features.auth.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

enum class RoutinePhase { Initial, Loading, Content, Unavailable, Error }
enum class MutationPhase { Idle, Sending, Confirmed, BusinessError, Uncertain, Observed, ReloadFailed }
enum class MutationKind { Create, Update, Delete }
data class PendingRoutineOperation(val kind:MutationKind,val input:CreateRoutineInput?,val original:Routine?)
data class RoutineState(
 val phase:RoutinePhase=RoutinePhase.Initial,val items:List<Routine> = emptyList(),
 val detail:Routine?=null,val relationships:List<CoachingRelationship> = emptyList(),
 val membersConfirmed:Boolean=false,val busy:Boolean=false,val notice:String?=null,val uncertain:Boolean=false,
 val detailId:String?=null,val membersPhase:RoutinePhase=RoutinePhase.Initial,
 val mutation:MutationPhase=MutationPhase.Idle,val pending:PendingRoutineOperation?=null,
 val navigationVersion:Long=0,val savedId:String?=null,val sessionVersion:Long=0
)
fun routineMessage(code:String)=when(code){
 "ROUTINE_DATE_CONFLICT"->"Este atleta ya tiene una rutina asignada para la fecha seleccionada."
 "VERSION_CONFLICT"->"La rutina cambió desde que la abriste. Conserva tu borrador o descártalo para recargar."
 "RELATIONSHIP_NOT_ACTIVE"->"El vínculo ya no está activo. Actualiza los atletas."
 "ROUTINE_NOT_EDITABLE","ROUTINE_NOT_DELETABLE"->"Esta rutina ya no permite modificaciones."
 "ROUTINE_NOT_FOUND"->"La rutina ya no está disponible."
 "UNAUTHENTICATED"->"Tu sesión ha expirado."
 "FORBIDDEN","MEMBERSHIP_REQUIRED"->"No tienes autorización para esta operación."
 "VALIDATION_ERROR"->"Revisa los campos del formulario."
 "OFFLINE"->"No hay conexión. Puedes actualizar para volver a consultar."
 "TIMEOUT"->"El servicio tardó demasiado."
 else->"No se pudo consultar el servicio. Inténtalo de nuevo."
}
fun routineMatches(r:Routine,i:CreateRoutineInput):Boolean =
 r.athlete.id==i.athleteId && r.scheduledDate==i.scheduledDate && r.name==i.name.trim() &&
 r.muscleGroup==i.muscleGroup.trim() && r.level==i.level.trim() && r.durationMinutes==i.durationMinutes &&
 r.exercises.sortedBy{it.position}.map{ExerciseInput(it.name,it.sets,it.repetitions,it.position)}==
 i.exercises.sortedBy{it.position}.map{it.copy(name=it.name.trim())}

@HiltViewModel class RoutineViewModel @Inject constructor(
 private val list:GetRoutines,private val get:GetRoutine,private val create:CreateRoutine,
 private val update:UpdateRoutine,private val delete:DeleteRoutine,private val athletes:GetAthletes,
 observe:ObserveSession
):ViewModel(){
 private val mutable=MutableStateFlow(RoutineState())
 val state=mutable.asStateFlow()
 private var generation=0L
 private var job:Job?=null
 private var session:SessionState.Authenticated?=null
 private var selected:String?=null
 init{viewModelScope.launch{observe().collect{value->
  val next=(value as? SessionState.Authenticated)?.takeIf{it.user.role==Role.TRAINER}
  if(next!=session){session=next;generation++;job?.cancel();selected=null
   mutable.value=RoutineState(sessionVersion=generation)
   if(next!=null)refresh()
  }
 }}}
 fun refresh(id:String?=null){
  if(session==null || state.value.busy || job?.isActive==true && selected==id)return
  selected=id;job?.cancel();val ticket=++generation
  mutable.update{it.copy(phase=RoutinePhase.Loading,detail=null,detailId=id,membersConfirmed=false,membersPhase=RoutinePhase.Loading)}
  job=viewModelScope.launch{reload(ticket,id)}
 }
 private suspend fun reload(ticket:Long,id:String?){
  try{
   val items=list()
   var d:Routine?=null;var phase=RoutinePhase.Content
   if(id!=null)try{d=get(id)}catch(e:RoutineFailure){if(e.code=="ROUTINE_NOT_FOUND")phase=RoutinePhase.Unavailable else throw e}
   var links=emptyList<CoachingRelationship>();var members=RoutinePhase.Content
   try{links=athletes()}catch(e:CancellationException){throw e}catch(_:Exception){members=RoutinePhase.Error}
   if(ticket!=generation)return
   mutable.update{it.copy(phase=phase,items=items,detail=d,detailId=id,relationships=links,membersConfirmed=members==RoutinePhase.Content,membersPhase=members)}
   state.value.pending?.takeIf{state.value.uncertain}?.let{reconcile(it,ticket)}
  }catch(e:CancellationException){throw e}catch(e:RoutineFailure){
   if(ticket==generation)mutable.update{it.copy(phase=RoutinePhase.Error,notice=if(it.mutation==MutationPhase.Confirmed || it.mutation==MutationPhase.ReloadFailed)"Cambio confirmado; no se pudo recargar. Actualiza." else routineMessage(e.code),mutation=if(it.mutation==MutationPhase.Confirmed)MutationPhase.ReloadFailed else it.mutation)}
  }
 }
 fun editable(r:Routine)=state.value.membersConfirmed && r.trainer.id==session?.user?.id && r.completedAt==null &&
  r.status in setOf(RoutineStatus.PENDING,RoutineStatus.SCHEDULED) && state.value.relationships.any{it.id==r.relationshipId && it.endedAt==null}
 fun save(input:CreateRoutineInput,original:Routine?){
  if(original==null){
   if(!state.value.membersConfirmed || state.value.relationships.none{it.athlete.id==input.athleteId && it.endedAt==null})return
  }else if(!editable(original) || original.athlete.id!=input.athleteId)return
  val frozen=input.copy(exercises=input.exercises.toList())
  mutate(PendingRoutineOperation(if(original==null)MutationKind.Create else MutationKind.Update,frozen,original))
 }
 fun remove(r:Routine){if(editable(r))mutate(PendingRoutineOperation(MutationKind.Delete,null,r))}
 private fun mutate(op:PendingRoutineOperation){
  if(session==null || state.value.busy || state.value.uncertain)return
  job?.cancel();val ticket=++generation
  mutable.update{it.copy(busy=true,notice=null,pending=op,mutation=MutationPhase.Sending)}
  job=viewModelScope.launch{
   try{
    val saved=when(op.kind){
     MutationKind.Create->create(op.input!!)
     MutationKind.Update->with(op.input!!){update(op.original!!.id,UpdateRoutineInput(scheduledDate,name,muscleGroup,level,durationMinutes,exercises,op.original.revision))}
     MutationKind.Delete->{delete(op.original!!.id,op.original.revision);null}
    }
    if(ticket!=generation)return@launch
    selected=saved?.id
    mutable.update{it.copy(busy=false,uncertain=false,pending=null,mutation=MutationPhase.Confirmed,notice="Cambio confirmado.",savedId=saved?.id,detail=saved,detailId=saved?.id,navigationVersion=it.navigationVersion+1)}
    reload(ticket,selected)
   }catch(e:CancellationException){throw e}catch(e:RoutineFailure){
    if(ticket!=generation)return@launch
    val ambiguous=e.code in setOf("OFFLINE","TIMEOUT","INVALID_RESPONSE","SERVICE_UNAVAILABLE","UNEXPECTED")
    mutable.update{it.copy(busy=false,uncertain=ambiguous,mutation=if(ambiguous)MutationPhase.Uncertain else MutationPhase.BusinessError,pending=if(ambiguous)op else null,notice=if(ambiguous)"Resultado incierto. Actualiza para comprobar el estado; no vuelvas a guardar." else routineMessage(e.code))}
    if(ambiguous)reconcile(op,ticket)
    else if(e.code=="RELATIONSHIP_NOT_ACTIVE"){mutable.update{it.copy(membersConfirmed=false,membersPhase=RoutinePhase.Error)}}
   }
  }
 }
 private suspend fun reconcile(op:PendingRoutineOperation,ticket:Long){
  try{
   val description=when(op.kind){
    MutationKind.Create->{
     val i=op.input!!;val found=list(i.scheduledDate,i.athleteId)
     if(found.any{routineMatches(it,i)})"Se observa una asignación con el contenido enviado."
     else if(found.isEmpty())"No se observa una asignación para esa fecha."
     else "La fecha está ocupada por una asignación con contenido diferente."
    }
    MutationKind.Update->{
     val r=get(op.original!!.id)
     if(ticket==generation)mutable.update{it.copy(detail=if(it.detailId==r.id)r else it.detail)}
     if(r.revision>op.original.revision && routineMatches(r,op.input!!))"Se observa la rutina con el contenido enviado y una versión posterior."
     else "La rutina remota no coincide con el cambio enviado."
    }
    MutationKind.Delete->{
     try{get(op.original!!.id);"La rutina sigue accesible."}catch(e:RoutineFailure){
      if(e.code!="ROUTINE_NOT_FOUND")throw e
      val found=list()
      if(ticket==generation)mutable.update{it.copy(items=found,detail=null,phase=if(it.detailId==op.original!!.id)RoutinePhase.Unavailable else it.phase)}
      if(found.any{it.id==op.original!!.id})"La lista aún contiene la rutina. Actualiza nuevamente."
      else "La rutina no está accesible ni aparece en tus asignaciones. Puede haberse eliminado o revocado tu acceso."
     }
    }
   }
   if(ticket==generation)mutable.update{it.copy(mutation=MutationPhase.Observed,notice=description+" Esto no confirma quién realizó el cambio. Revisa el estado antes de decidir un nuevo intento.")}
  }catch(e:CancellationException){throw e}catch(_:RoutineFailure){
   if(ticket==generation)mutable.update{it.copy(mutation=MutationPhase.Uncertain,notice="No se pudo comprobar el resultado. Actualiza; las escrituras permanecen bloqueadas.")}
  }
 }
 fun acknowledgeObserved(){
  if(state.value.mutation==MutationPhase.Observed)mutable.update{it.copy(uncertain=false,pending=null,mutation=MutationPhase.Idle,notice="Estado revisado. Comprueba la información antes de volver a guardar.")}
 }
}
