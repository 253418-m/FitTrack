package com.upchiapas.fittrack.features.coaching.presentation
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.compose.*
import androidx.navigation.toRoute
import kotlinx.serialization.Serializable
import com.upchiapas.fittrack.features.auth.domain.User
import com.upchiapas.fittrack.features.coaching.domain.*
import com.upchiapas.fittrack.core.designsystem.components.*
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import androidx.compose.ui.semantics.*

@Serializable data object TrainerRoutines
@Serializable data object TrainerAthletes
@Serializable data object TrainerRequests
@Serializable data class TrainerDetail(val athleteId: String)
@Serializable data class AthleteRoutines(val athleteId:String)
@Serializable data object RoutineIdentity
@Composable fun TrainerArea(user: User, settings: () -> Unit, vm: TrainerViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val nav=rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal=16.dp), horizontalArrangement=Arrangement.SpaceBetween) {
            TextButton(onClick={nav.popBackStack()}, modifier=Modifier.heightIn(min=48.dp)) { Text("Volver") }
            TextButton(onClick=settings, modifier=Modifier.heightIn(min=48.dp)) { Text("Configuración") }
        }
        Box(Modifier.weight(1f)) { NavHost(nav,TrainerRoutines) {
            composable<TrainerRoutines> {
                com.upchiapas.fittrack.features.routines.presentation.RoutineArea(requests={nav.navigate(TrainerRequests)},identity={nav.navigate(RoutineIdentity)})
            }
            composable<RoutineIdentity> { TrainerIdentity(user){nav.popBackStack()} }
            composable<AthleteRoutines> { entry -> com.upchiapas.fittrack.features.routines.presentation.RoutineArea(initialAthlete=entry.toRoute<AthleteRoutines>().athleteId,requests={nav.navigate(TrainerRequests)},identity={nav.navigate(RoutineIdentity)}) }
            composable<TrainerAthletes> { RefreshOnResume { vm.refresh() }; TrainerScreen(state,"Mis atletas", {vm.refresh()}, {nav.navigate(TrainerDetail(it))}, {nav.navigate(TrainerRequests)}, vm::resolve, vm::finish) }
            composable<TrainerRequests> { RefreshOnResume { vm.refresh() }; TrainerScreen(state,"Solicitudes recibidas", {vm.refresh()}, {}, {}, vm::resolve, vm::finish) }
            composable<TrainerDetail> { entry ->
                val id=entry.toRoute<TrainerDetail>().athleteId
                RefreshOnResume { vm.refresh(id) }
                TrainerScreen(state,"Detalle del atleta", {vm.refresh(id)}, {}, {}, vm::resolve, vm::finish, expectedAthleteId=id, routines={nav.navigate(AthleteRoutines(id))})
                if(!state.loading && state.message=="Vínculo finalizado.") LaunchedEffect(state.message) { nav.popBackStack() }
            }
        } }
        NavigationBar {
            NavigationBarItem(selected=nav.currentBackStackEntryAsState().value?.destination?.route==TrainerRoutines::class.qualifiedName,onClick={nav.navigate(TrainerRoutines){popUpTo<TrainerRoutines>();launchSingleTop=true}},icon={Text("R")},label={Text("Rutinas")})
            NavigationBarItem(selected=entry?.destination?.route!=TrainerRoutines::class.qualifiedName,onClick={nav.navigate(TrainerAthletes){launchSingleTop=true}},icon={Text("A")},label={Text("Atletas")})
        }
    }
}
@Composable private fun RefreshOnResume(action: () -> Unit) {
    val owner=LocalLifecycleOwner.current
    val current by rememberUpdatedState(action)
    DisposableEffect(owner) {
        val observer=LifecycleEventObserver { _,event -> if(event==Lifecycle.Event.ON_RESUME) current() }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
}
private fun date(value: java.time.Instant) = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm",Locale.forLanguageTag("es-MX")).withZone(ZoneId.systemDefault()).format(value)
@Composable fun TrainerScreen(state: TrainerState, title: String, refresh: () -> Unit, open: (String)->Unit, requests: ()->Unit, resolve: (String,Boolean)->Unit, finish: ()->Unit, expectedAthleteId: String? = null, routines:()->Unit = {}) {
    var reject by remember { mutableStateOf<String?>(null) }
    var ending by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Text(title,style=MaterialTheme.typography.headlineMedium)
        FitTrackButton("Actualizar",refresh,enabled=!state.busy)
        state.message?.let { Text(it, modifier=Modifier, color=MaterialTheme.colorScheme.primary) }
        val phase=if(expectedAthleteId!=null && state.detailAthleteId!=expectedAthleteId) DetailPhase.Initial else state.detailPhase
        if(title=="Detalle del atleta" && phase!=DetailPhase.Content) {
            when(phase) {
                DetailPhase.Initial, DetailPhase.Loading -> { CircularProgressIndicator(); Text("Cargando información del atleta...") }
                DetailPhase.Unavailable -> Text("El vínculo no está disponible. Puedes regresar.")
                else -> Text("No se pudo cargar la información. Pulsa Actualizar.")
            }
        } else if(state.loading) CircularProgressIndicator()
        else if(!state.loadFailed) when(title) {
            "Mis atletas" -> {
                FitTrackButton("Solicitudes pendientes: "+state.requests.count { it.status==RequestStatus.PENDING },requests)
                if(state.athletes.isEmpty()) Text("No tienes atletas vinculados.")
                state.athletes.forEach { item -> FitTrackButton(item.athlete.name+" · @"+item.athlete.username,{open(item.athlete.id)}) }
            }
            "Solicitudes recibidas" -> {
                if(state.requests.isEmpty()) Text("No hay solicitudes recibidas.")
                state.requests.forEach { item ->
                    Text(item.athlete.name+" · @"+item.athlete.username)
                    Text(when(item.status){RequestStatus.PENDING->"Pendiente";RequestStatus.ACCEPTED->"Aceptada";RequestStatus.REJECTED->"Rechazada";RequestStatus.CANCELLED->"Cancelada"}+" · "+date(item.createdAt))
                    if(item.status==RequestStatus.PENDING) {
                        FitTrackButton("Aceptar",{resolve(item.id,true)},enabled=!state.busy && !state.loadFailed)
                        FitTrackButton("Rechazar",{reject=item.id},enabled=!state.busy && !state.loadFailed)
                    }
                }
            }
            else -> state.detail?.let { item ->
                Text(item.athlete.name);Text("@"+item.athlete.username);Text("Vinculado desde "+date(item.startedAt));Text("Estado activo")
                FitTrackButton("Consultar rutinas o asignar nueva",routines)
                FitTrackButton("Finalizar vínculo",{ending=true},enabled=!state.busy && !state.loadFailed)
            }
        }
    }
    reject?.let { id -> FitTrackDialog("Rechazar solicitud","¿Quieres rechazar esta solicitud?","Rechazar","Cancelar",{reject=null;resolve(id,false)},{reject=null},destructive=true) }
    if(ending) FitTrackDialog("Finalizar vínculo","Finalizarás el permiso para nuevas asignaciones a este atleta.","Finalizar","Cancelar",{ending=false;finish()},{ending=false},destructive=true)
}
@Composable fun TrainerIdentity(user: User, back: ()->Unit) {
    val clipboard=LocalClipboardManager.current
    var copied by remember { mutableStateOf<String?>(null) }
    Column(Modifier.padding(24.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
        Text("Mi identificación",style=MaterialTheme.typography.headlineMedium)
        Text("Nombre completo"); Text(user.name); Text("Nombre de usuario"); Text("@"+user.username); Text("ID de miembro"); Text(user.id)
        Text("Comparte tu ID o nombre de usuario para que puedan encontrarte.")
        FitTrackButton("Copiar nombre de usuario",{clipboard.setText(AnnotatedString(user.username));copied="Nombre de usuario copiado."})
        FitTrackButton("Copiar ID",{clipboard.setText(AnnotatedString(user.id));copied="ID copiado."})
        copied?.let { Text(it, modifier=Modifier.semantics { liveRegion=androidx.compose.ui.semantics.LiveRegionMode.Polite }) }
        FitTrackButton("Volver",back)
    }
}
