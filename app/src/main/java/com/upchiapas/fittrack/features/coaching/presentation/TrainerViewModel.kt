package com.upchiapas.fittrack.features.coaching.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.upchiapas.fittrack.features.coaching.domain.*
import com.upchiapas.fittrack.features.auth.domain.*
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

enum class DetailPhase { Initial, Loading, Content, Unavailable, Error }
data class TrainerState(
 val athletes: CoachingResource<List<CoachingRelationship>> = CoachingResource(),
 val capacity: CoachingResource<TrainerCapacity> = CoachingResource(),
 val detail: CoachingRelationship? = null, val detailAthleteId: String? = null,
 val detailPhase: DetailPhase = DetailPhase.Initial, val detailError: String? = null,
 val reviews: ReviewFeed = ReviewFeed()
)
fun coachingMessage(code:String):String=when(code){
 "UNAUTHENTICATED"->"La sesión ha expirado."
 "FORBIDDEN"->"No tienes permiso para esta operación."
 "MEMBERSHIP_REQUIRED"->"Tu membresía requiere revisión del gimnasio."
 "TRAINER_NOT_FOUND","ATHLETE_NOT_FOUND","RELATIONSHIP_NOT_FOUND","NOT_FOUND"->"El recurso ya no está disponible."
 "TRAINER_CAPACITY_FULL"->"El cupo del entrenador se agotó. El vínculo anterior se conserva; revisa la disponibilidad."
 "VERSION_CONFLICT"->"Tu vínculo cambió. Actualiza el estado antes de tomar otra decisión."
 "ACTIVE_RELATIONSHIP_EXISTS","RELATIONSHIP_NOT_ACTIVE","CONFLICT"->"El estado del vínculo cambió. Actualiza la información."
 "REVIEW_NOT_ELIGIBLE"->"Para valorar necesitas un vínculo activo y una rutina completada de ese entrenador."
 "VALIDATION_ERROR"->"Revisa los datos enviados."
 "TIMEOUT"->"El servicio tardó demasiado."
 "OFFLINE"->"No hay conexión. Reintenta cuando esté disponible."
 "SERVICE_UNAVAILABLE"->"El servicio no está disponible."
 "INVALID_RESPONSE"->"La respuesta del servicio no es válida."
 else->"No se pudo completar la operación."
}
@HiltViewModel class TrainerViewModel @Inject constructor(
 private val athletes:GetAthletes,private val capacity:GetTrainerCapacity,
 private val detail:GetAthlete,private val reviews:GetReceivedReviews,observe:ObserveSession
):ViewModel(){
 private val mutable=MutableStateFlow(TrainerState())
 val state=mutable.asStateFlow()
 private var session:SessionState.Authenticated?=null
 private var epoch=0L
 private var athleteJob:Job?=null
 private var capacityJob:Job?=null
 private var detailJob:Job?=null
 private var reviewsJob:Job?=null
 private var detailVersion=0L
 private var reviewsVersion=0L
 init{viewModelScope.launch{observe().collect{value->
  val next=(value as? SessionState.Authenticated)?.takeIf{it.user.role==Role.TRAINER}
  if(next!=session){
   epoch++;reviewsVersion++;session=next;listOf(athleteJob,capacityJob,detailJob,reviewsJob).forEach{it?.cancel()}
   mutable.value=TrainerState()
   if(next!=null)refresh()
  }
 }}}
 private fun valid(ticket:Long)=ticket==epoch && session!=null
 fun refresh(id:String?=null){
  if(session==null)return
  val ticket=epoch
  if(athleteJob?.isActive!=true){
   mutable.update{it.copy(athletes=it.athletes.copy(phase=LoadPhase.Loading,error=null))}
   athleteJob=viewModelScope.launch{
    try{val result=athletes();if(valid(ticket))mutable.update{it.copy(athletes=CoachingResource(LoadPhase.Content,result))}}
    catch(e:CancellationException){throw e}catch(e:Exception){if(valid(ticket))mutable.update{it.copy(athletes=it.athletes.copy(phase=LoadPhase.Error,error=message(e)))}}
   }
  }
  if(capacityJob?.isActive!=true){
   mutable.update{it.copy(capacity=it.capacity.copy(phase=LoadPhase.Loading,error=null))}
   capacityJob=viewModelScope.launch{
    try{val result=capacity();if(valid(ticket))mutable.update{it.copy(capacity=CoachingResource(LoadPhase.Content,result))}}
    catch(e:CancellationException){throw e}catch(e:Exception){if(valid(ticket))mutable.update{it.copy(capacity=it.capacity.copy(phase=LoadPhase.Error,error=message(e)))}}
   }
  }
  if(id!=null)loadDetail(id)
 }
 private fun loadDetail(id:String){
  if(detailJob?.isActive==true && state.value.detailAthleteId==id)return
  detailJob?.cancel();val ticket=epoch;val version=++detailVersion
  mutable.update{it.copy(detail=null,detailAthleteId=id,detailPhase=DetailPhase.Loading,detailError=null)}
  detailJob=viewModelScope.launch{
   try{val result=detail(id);if(valid(ticket)&&version==detailVersion)mutable.update{
    if(result.athlete.id!=id)it.copy(detailPhase=DetailPhase.Error,detailError="La respuesta no corresponde al atleta solicitado.")
    else it.copy(detail=result,detailPhase=DetailPhase.Content)
   }}catch(e:CancellationException){throw e}catch(e:Exception){if(valid(ticket)&&version==detailVersion)mutable.update{
    it.copy(detail=null,detailPhase=if((e as? CoachingFailure)?.code in setOf("ATHLETE_NOT_FOUND","RELATIONSHIP_NOT_FOUND","NOT_FOUND"))DetailPhase.Unavailable else DetailPhase.Error,detailError=message(e))
   }}
  }
 }
 fun loadReviews(reset:Boolean=false){
  if(session==null || reviewsJob?.isActive==true && !reset)return
  reviewsJob?.cancel();val ticket=epoch;val version=++reviewsVersion
  val offset=if(reset)0 else state.value.reviews.nextOffset
  if(!reset && state.value.reviews.phase==LoadPhase.Content && offset>=state.value.reviews.total)return
  mutable.update{it.copy(reviews=if(reset)ReviewFeed(LoadPhase.Loading) else it.reviews.copy(moreLoading=true,error=null))}
  reviewsJob=viewModelScope.launch{
   try{val page=reviews(20,offset);if(valid(ticket) && version==reviewsVersion)mutable.update{
    it.copy(reviews=ReviewFeed(LoadPhase.Content,((if(reset)emptyList() else it.reviews.items)+page.items).distinctBy{r->r.id},page.total,page.offset+page.items.size))
   }}catch(e:CancellationException){throw e}catch(e:Exception){if(valid(ticket) && version==reviewsVersion)mutable.update{
    it.copy(reviews=it.reviews.copy(phase=if(reset)LoadPhase.Error else it.reviews.phase,moreLoading=false,error=message(e)))
   }}
  }
 }
 private fun message(e:Exception)=coachingMessage((e as? CoachingFailure)?.code?:"UNEXPECTED")
}
