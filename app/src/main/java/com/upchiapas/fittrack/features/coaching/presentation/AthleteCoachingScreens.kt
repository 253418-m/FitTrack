package com.upchiapas.fittrack.features.coaching.presentation

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.compose.*
import androidx.navigation.toRoute
import kotlinx.serialization.Serializable
import com.upchiapas.fittrack.core.designsystem.components.*
import com.upchiapas.fittrack.features.coaching.domain.*
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Serializable data object CoachingHome
@Serializable data object TrainerCatalog
@Serializable data class PublicTrainer(val id: String)
@Serializable data object SentRequests

@Composable
fun AthleteCoachingArea(back: () -> Unit, vm: AthleteCoachingViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val nav=rememberNavController()
    val owner=LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer=LifecycleEventObserver { _, event -> if(event==Lifecycle.Event.ON_RESUME) vm.refresh() }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer); vm.leaveResource() }
    }
    NavHost(nav,CoachingHome) {
        composable<CoachingHome> {
            LaunchedEffect(Unit) { vm.refresh() }
            AthleteCoachingScreen(state,"Mi entrenador",back,vm::refresh,{ nav.navigate(TrainerCatalog) },{ nav.navigate(SentRequests) },{},vm::send,vm::cancel,vm::finish,{})
        }
        composable<TrainerCatalog> {
            LaunchedEffect(Unit) { vm.query(state.query) }
            AthleteCoachingScreen(state,"Catálogo de entrenadores",{ nav.popBackStack(); vm.refresh() },{ vm.query(state.query) },{}, {},{ nav.navigate(PublicTrainer(it)) },vm::send,vm::cancel,vm::finish,vm::query)
        }
        composable<PublicTrainer> { entry ->
            val id=entry.toRoute<PublicTrainer>().id
            LaunchedEffect(id) { vm.profile(id) }
            LaunchedEffect(state.message,state.confirmed) {
                if(state.confirmed && state.message?.startsWith("Solicitud enviada.")==true) {
                    nav.navigate(SentRequests) { popUpTo<PublicTrainer> { inclusive=true } }
                }
            }
            DisposableEffect(id) { onDispose { vm.leaveResource() } }
            AthleteCoachingScreen(state,"Perfil del entrenador",{ nav.popBackStack() },{ vm.profile(id) },{}, { nav.navigate(SentRequests) },{},vm::send,vm::cancel,vm::finish,{},expectedProfileId=id)
        }
        composable<SentRequests> {
            LaunchedEffect(Unit) { vm.refresh() }
            AthleteCoachingScreen(state,"Estado de solicitud",{ nav.popBackStack(); vm.refresh() },vm::refresh,{ nav.navigate(TrainerCatalog) },{}, {},vm::send,vm::cancel,vm::finish,{})
        }
    }
}
@Composable
fun AthleteCoachingScreen(
    state: AthleteCoachingState, title: String, back: () -> Unit = {}, refresh: () -> Unit = {},
    catalog: () -> Unit = {}, history: () -> Unit = {}, profile: (String) -> Unit = {},
    send: () -> Unit = {}, cancel: (String) -> Unit = {}, finish: () -> Unit = {}, query: (String) -> Unit = {}, expectedProfileId: String? = null
) {
    var confirmation by remember(title) { mutableStateOf<String?>(null) }
    var requestId by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
        Text(title,style=MaterialTheme.typography.headlineMedium)
        FitTrackButton("Volver",back)
        FitTrackButton("Actualizar",refresh,enabled=!state.busy)
        if(state.loading || state.busy) CircularProgressIndicator()
        state.message?.let { Text(it) }
        when(title) {
            "Catálogo de entrenadores" -> {
                OutlinedTextField(state.query,query,label={Text("Nombre, usuario o ID")},singleLine=true,modifier=Modifier.fillMaxWidth())
                if(state.catalogLoading) CircularProgressIndicator()
                state.catalogError?.let { Text(it) }
                if(state.catalogConfirmed && !state.catalogLoading && state.catalogError==null && state.catalog.isEmpty()) Text(if(state.query.isBlank()) "No hay entrenadores disponibles." else "No se encontraron coincidencias.")
                state.catalog.forEach { member -> FitTrackButton(member.name+" · @"+member.username,{ profile(member.id) }) }
            }
            "Perfil del entrenador" -> if(state.profileLoading || (expectedProfileId!=null && state.profileId!=expectedProfileId)) { CircularProgressIndicator(); Text("Cargando información del entrenador...") } else state.profile?.let { member ->
                Text(member.name.split(" ").mapNotNull { it.firstOrNull() }.take(2).joinToString(""),style=MaterialTheme.typography.headlineLarge)
                Text(member.name); Text("@"+member.username); Text("Entrenador autorizado de FitTrack Gym")
                if(state.eligible) FitTrackButton("Enviar solicitud",{ confirmation="send" })
                else Text("El estado actual no permite enviar otra solicitud.")
                FitTrackButton("Ver estado de solicitudes",history,enabled=!state.busy)
            }
            "Estado de solicitud" -> {
                if(state.confirmed && state.requests.isEmpty()) Text("No tienes solicitudes.")
                if(state.confirmed) state.requests.forEach { request ->
                    Text(request.trainer.name+" · @"+request.trainer.username)
                    Text(request.status.spanish()+" · "+localDate(request.createdAt))
                    if(request.status==RequestStatus.PENDING) FitTrackButton("Cancelar solicitud",{ requestId=request.id; confirmation="cancel" },enabled=!state.busy)
                    if(request.status==RequestStatus.ACCEPTED) Text("Solicitud histórica; consulta Mi entrenador para conocer el vínculo actual.")
                }
                if(state.eligible) FitTrackButton("Buscar entrenador",catalog)
            }
            else -> if(state.confirmed) {
                val link=state.relationship
                when {
                    link!=null -> {
                        Text(link.trainer.name); Text("@"+link.trainer.username)
                        Text("Vínculo activo desde "+localDate(link.startedAt))
                        FitTrackButton("Finalizar vínculo",{ confirmation="end" },enabled=!state.busy)
                    }
                    state.pending!=null -> {
                        Text("Solicitud pendiente con "+state.pending!!.trainer.name)
                        FitTrackButton("Ver estado de solicitud",history)
                    }
                    else -> { Text("Elige un entrenador del gimnasio para solicitar asesoría."); FitTrackButton("Buscar entrenador",catalog) }
                }
                FitTrackButton("Historial de solicitudes",history)
            }
        }
    }
    confirmation?.let { action ->
        FitTrackDialog(
            if(action=="end") "Finalizar vínculo" else if(action=="cancel") "Cancelar solicitud" else "Enviar solicitud",
            if(action=="end") "Dejarás de recibir nuevas asignaciones de este entrenador." else "¿Confirmas esta operación?",
            "Confirmar","Volver",
            { confirmation=null; when(action) { "end" -> finish(); "cancel" -> requestId?.let(cancel); else -> send() } },
            { confirmation=null },destructive=action!="send"
        )
    }
}
private fun RequestStatus.spanish() = when(this) { RequestStatus.PENDING -> "Pendiente"; RequestStatus.ACCEPTED -> "Aceptada"; RequestStatus.REJECTED -> "Rechazada"; RequestStatus.CANCELLED -> "Cancelada" }
private fun localDate(value: java.time.Instant) = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm",Locale.forLanguageTag("es-MX")).withZone(ZoneId.systemDefault()).format(value)
