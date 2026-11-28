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

data class TrainerState(val loading: Boolean = true, val loadFailed: Boolean = false, val busy: Boolean = false, val athletes: List<CoachingRelationship> = emptyList(), val requests: List<CoachingRequest> = emptyList(), val detail: CoachingRelationship? = null, val message: String? = null, val detailAthleteId: String? = detail?.athlete?.id, val detailPhase: DetailPhase = if(detail != null) DetailPhase.Content else DetailPhase.Initial)
fun coachingMessage(code: String): String = when(code) {
    "UNAUTHENTICATED" -> "La sesión ha expirado."
    "FORBIDDEN" -> "No tienes permiso para esta operación."
    "MEMBERSHIP_REQUIRED" -> "Tu membresía requiere revisión del gimnasio."
    "TRAINER_NOT_FOUND", "REQUEST_NOT_FOUND", "ATHLETE_NOT_FOUND", "RELATIONSHIP_NOT_FOUND", "NOT_FOUND" -> "El recurso ya no está disponible."
    "PENDING_REQUEST_EXISTS", "ACTIVE_RELATIONSHIP_EXISTS", "REQUEST_NOT_PENDING", "RELATIONSHIP_NOT_ACTIVE", "CONFLICT" -> "El estado cambió. Se consultará la información actual."
    "VALIDATION_ERROR" -> "Revisa los datos enviados."
    "TIMEOUT" -> "El servicio tardó demasiado. Se comprobará el estado antes de permitir otro intento."
    "OFFLINE" -> "No hay conexión. Reintenta cuando esté disponible."
    "SERVICE_UNAVAILABLE" -> "El servicio no está disponible."
    "INVALID_RESPONSE" -> "La respuesta del servicio no es válida."
    else -> "No se pudo completar la operación."
}
@HiltViewModel class TrainerViewModel @Inject constructor(private val athletes: GetAthletes, private val requests: GetRequests, private val detail: GetAthlete, private val resolve: ResolveRequest, private val end: EndRelationship, observe: ObserveSession) : ViewModel() {
    private val mutable = MutableStateFlow(TrainerState())
    val state = mutable.asStateFlow()
    private var job: Job? = null
    private var account: String? = null
    private var session: SessionState.Authenticated? = null
    private var selected: String? = null
    private var reconciled = true
    private var generation = 0L
    init { viewModelScope.launch { observe().collect { session ->
        val authenticated = (session as? SessionState.Authenticated)?.takeIf { it.user.role==Role.TRAINER }
        val next = authenticated?.user?.id
        if(authenticated != this@TrainerViewModel.session) { this@TrainerViewModel.session=authenticated; generation++; job?.cancel(); account=next; selected=null; mutable.value=TrainerState(); if(next!=null) refresh() }
    } } }
    fun refresh(id: String? = null) {
        if(mutable.value.busy || (job?.isActive == true && selected == id)) return
        selected=id; job?.cancel()
        val owner=account ?: return
        val ticket=++generation
        mutable.update { it.copy(loading=true, loadFailed=false, detail=null, message=null,detailAthleteId=id,detailPhase=DetailPhase.Loading) }
        job=viewModelScope.launch { try {
            val a=athletes(); val r=requests(); val d=id?.let { detail(it) }
            if(account==owner && ticket==generation) { reconciled=true; mutable.value=TrainerState(loading=false,athletes=a,requests=r,detail=d,detailAthleteId=id,detailPhase=if(d!=null) DetailPhase.Content else DetailPhase.Initial) }
        } catch(e: CancellationException) { throw e } catch(e: CoachingFailure) {
            if(account==owner && ticket==generation) mutable.update { it.copy(loading=false,loadFailed=true,detail=null,message=coachingMessage(e.code),detailPhase=if(id!=null && e.code in setOf("ATHLETE_NOT_FOUND","RELATIONSHIP_NOT_FOUND","NOT_FOUND")) DetailPhase.Unavailable else DetailPhase.Error) }
        } }
    }
    fun resolve(id: String, accept: Boolean) { mutate { resolve.invoke(id,accept); "Solicitud actualizada." } }
    fun finish() { val id=mutable.value.detail?.id ?: return; mutate(clearSelection=true) { end(id); "Vínculo finalizado." } }
    private fun mutate(clearSelection: Boolean = false, operation: suspend () -> String) {
        if(mutable.value.busy || !reconciled || account==null) return
        job?.cancel(); val owner=account; val ticket=++generation
        mutable.update { it.copy(busy=true,message=null) }
        job=viewModelScope.launch {
            var notice: String
            try { notice=operation() } catch(e: CancellationException) { throw e }
            catch(e: CoachingFailure) { notice=coachingMessage(e.code) }
            if(account!=owner || ticket!=generation) return@launch
            if(clearSelection) selected=null
            reconciled=false
            try {
                val a=athletes(); val r=requests(); val d=selected?.let { detail(it) }
                if(account==owner && ticket==generation) { reconciled=true; mutable.value=TrainerState(loading=false,athletes=a,requests=r,detail=d,message=notice,detailAthleteId=selected,detailPhase=if(d!=null) DetailPhase.Content else DetailPhase.Initial) }
            } catch(e: CancellationException) { throw e }
            catch(e: CoachingFailure) { if(account==owner && ticket==generation) mutable.update { it.copy(loading=false,loadFailed=true,busy=false,detail=null,detailPhase=DetailPhase.Error,message=notice+" No se pudo recargar: "+coachingMessage(e.code)+ " Pulsa Actualizar.") } }
        }
    }
}
