package com.upchiapas.fittrack.features.coaching.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.upchiapas.fittrack.features.auth.domain.*
import com.upchiapas.fittrack.features.coaching.domain.*
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

data class AthleteCoachingState(
    val loading: Boolean = true, val confirmed: Boolean = false,
    val relationship: CoachingRelationship? = null, val requests: List<CoachingRequest> = emptyList(),
    val query: String = "", val catalog: List<PublicMember> = emptyList(), val catalogLoading: Boolean = false,
    val catalogConfirmed: Boolean = false, val catalogError: String? = null, val profile: PublicMember? = null,
    val profileId: String? = profile?.id, val profileLoading: Boolean = false,
    val busy: Boolean = false, val message: String? = null
) {
    val pending get() = requests.firstOrNull { it.status == RequestStatus.PENDING }
    val eligible get() = confirmed && !loading && !busy && relationship == null && pending == null
}
@HiltViewModel
class AthleteCoachingViewModel @Inject constructor(
    private val trainers: GetTrainers, private val trainer: GetTrainer,
    private val send: SendRequest, private val sent: GetSentRequests,
    private val cancel: CancelRequest, private val current: GetCurrentCoaching,
    private val end: EndRelationship, observe: ObserveSession
) : ViewModel() {
    private val mutable = MutableStateFlow(AthleteCoachingState())
    val state = mutable.asStateFlow()
    private var session: SessionState.Authenticated? = null
    private var epoch = 0L
    private var work: Job? = null
    private var search: Job? = null
    private var profileWork: Job? = null
    private var searchEpoch = 0L
    private var profileEpoch = 0L
    init { viewModelScope.launch { observe().collect { value ->
        val next = (value as? SessionState.Authenticated)?.takeIf { it.user.role == Role.ATHLETE }
        if(next != session) {
            epoch++; work?.cancel(); search?.cancel(); profileWork?.cancel()
            session=next; mutable.value=AthleteCoachingState()
            if(next!=null) refresh()
        }
    } } }
    private suspend fun reconcile(ticket: Long, notice: String? = null) {
        try {
            val link=current(); val history=sent()
            if(ticket==epoch) mutable.update { it.copy(loading=false, confirmed=true, busy=false, relationship=link, requests=history, message=notice) }
        } catch(e: CancellationException) { throw e }
        catch(e: Exception) { if(ticket==epoch) mutable.update { it.copy(loading=false,confirmed=false,busy=false,relationship=null,requests=emptyList(),message=listOfNotNull(notice,"No se pudo confirmar el estado. "+message(e)+" Pulsa Actualizar.").joinToString(" ")) } }
    }
    fun refresh() {
        if(session==null || state.value.busy || work?.isActive==true) return
        work?.cancel(); val ticket=epoch
        mutable.update { it.copy(loading=true,confirmed=false,message=null) }
        work=viewModelScope.launch { reconcile(ticket) }
    }
    fun query(value: String) {
        if(session==null) return
        search?.cancel(); val revision=++searchEpoch; val ticket=epoch
        val q=value.take(100)
        mutable.update { it.copy(query=q,catalog=emptyList(),catalogLoading=true,catalogConfirmed=false,catalogError=null) }
        search=viewModelScope.launch {
            delay(300)
            try {
                val result=trainers(q.trim().removePrefix("@").takeIf { it.isNotBlank() })
                if(ticket==epoch && revision==searchEpoch) mutable.update { it.copy(catalog=result,catalogLoading=false,catalogConfirmed=true) }
            } catch(e: CancellationException) { throw e }
            catch(e: Exception) { if(ticket==epoch && revision==searchEpoch) mutable.update { it.copy(catalogLoading=false,catalogError=message(e)) } }
        }
    }
    fun profile(id: String) {
        profileWork?.cancel(); val revision=++profileEpoch; val ticket=epoch
        mutable.update { it.copy(profile=null,profileId=id,profileLoading=true) }; refresh()
        profileWork=viewModelScope.launch {
            try { val member=trainer(id); if(ticket==epoch && revision==profileEpoch) mutable.update { it.copy(profile=member,profileLoading=false) } }
            catch(e: CancellationException) { throw e }
            catch(e: Exception) { if(ticket==epoch && revision==profileEpoch) mutable.update { it.copy(profile=null,profileLoading=false,message=message(e)) } }
        }
    }
    fun leaveResource() { profileEpoch++; profileWork?.cancel(); searchEpoch++; search?.cancel(); mutable.update { it.copy(profile=null) } }
    fun send() { val id=state.value.profile?.id ?: return; if(state.value.eligible) mutate("Solicitud enviada.") { send(id) } }
    fun cancel(id: String) { if(state.value.confirmed && state.value.pending?.id==id) mutate("Solicitud cancelada.") { cancel.invoke(id) } }
    fun finish() { val id=state.value.relationship?.id ?: return; if(state.value.confirmed) mutate("Vínculo finalizado.") { end(id) } }
    private fun mutate(success: String, operation: suspend () -> Any) {
        if(session==null || state.value.busy || !state.value.confirmed) return
        work?.cancel(); val ticket=epoch
        mutable.update { it.copy(busy=true,confirmed=false,message=null) }
        work=viewModelScope.launch {
            val notice=try { operation(); success } catch(e: CancellationException) { throw e }
            catch(e: Exception) { "Resultado no confirmado. "+message(e) }
            if(ticket==epoch) reconcile(ticket,notice)
        }
    }
    private fun message(e: Exception) = coachingMessage((e as? CoachingFailure)?.code ?: "UNEXPECTED")
}
