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
import androidx.compose.ui.semantics.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.compose.*
import androidx.navigation.toRoute
import kotlinx.serialization.Serializable
import com.upchiapas.fittrack.features.auth.domain.User
import com.upchiapas.fittrack.core.designsystem.components.*

@Serializable data object TrainerRoutines
@Serializable data object TrainerAthletes
@Serializable data object TrainerReviews
@Serializable data class TrainerDetail(val athleteId:String)
@Serializable data class AthleteRoutines(val athleteId:String)
@Serializable data object RoutineIdentity

@Composable fun TrainerArea(user:User,settings:()->Unit,vm:TrainerViewModel=hiltViewModel(), noticeRequest:Int=0, onNoticeHandled:()->Unit={}, initialTab:Int?=null, onTabConsumed:()->Unit={}, calculator:()->Unit={}){
 val state by vm.state.collectAsStateWithLifecycle()
 val nav=rememberNavController()
 val entry by nav.currentBackStackEntryAsState()
 LaunchedEffect(initialTab) {
  if (initialTab != null) {
   if (noticeRequest == 0) when(initialTab) {
    0 -> nav.popBackStack<TrainerRoutines>(inclusive = false)
    1 -> nav.navigate(TrainerAthletes) { popUpTo<TrainerRoutines>(); launchSingleTop = true }
    2 -> nav.navigate(TrainerReviews) { popUpTo<TrainerRoutines>(); launchSingleTop = true }
   }
   onTabConsumed()
  }
 }
 LaunchedEffect(noticeRequest) {
  if(noticeRequest != 0) {
   nav.navigate(TrainerAthletes) { popUpTo<TrainerRoutines>(); launchSingleTop = true }
   onNoticeHandled()
  }
 }
 Column(Modifier.fillMaxSize()){
  Row(Modifier.fillMaxWidth().padding(horizontal=16.dp),horizontalArrangement=Arrangement.SpaceBetween){
   TextButton({nav.navigate(RoutineIdentity)},modifier=Modifier.heightIn(min=48.dp)){Text("Mi identificación")}
   TextButton(settings,modifier=Modifier.heightIn(min=48.dp)){Text("Configuración")}
  }
  Box(Modifier.weight(1f)){
   NavHost(nav,TrainerRoutines){
    composable<TrainerRoutines>{
     com.upchiapas.fittrack.features.routines.presentation.RoutineArea(athletes={nav.navigate(TrainerAthletes)},identity={nav.navigate(RoutineIdentity)})
    }
    composable<AthleteRoutines>{e->com.upchiapas.fittrack.features.routines.presentation.RoutineArea(
     initialAthlete=e.toRoute<AthleteRoutines>().athleteId,athletes={nav.navigate(TrainerAthletes)},identity={nav.navigate(RoutineIdentity)})}
    composable<RoutineIdentity>{TrainerIdentity(user){nav.popBackStack()}}
    composable<TrainerAthletes>{
     CoachingRefreshOnResume{vm.refresh()}
     TrainerScreen(state,"Mis atletas",{vm.refresh()},{nav.navigate(TrainerDetail(it))})
    }
    composable<TrainerReviews>{
     CoachingRefreshOnResume{vm.loadReviews(true)}
     TrainerScreen(state,"Mis opiniones",{vm.loadReviews(true)},more={vm.loadReviews()})
    }
    composable<TrainerDetail>{e->
     val id=e.toRoute<TrainerDetail>().athleteId
     CoachingRefreshOnResume{vm.refresh(id)}
     Column{
      TextButton({nav.popBackStack()},modifier=Modifier.heightIn(min=48.dp)){Text("Volver")}
      TrainerScreen(state,"Detalle del atleta",{vm.refresh(id)},expectedAthleteId=id,routines={nav.navigate(AthleteRoutines(id))})
     }
    }
   }
  }
  TrainerNavigationBar(entry?.destination?.route,
   calculator,
   {if(nav.currentDestination?.route!=TrainerRoutines::class.qualifiedName)nav.popBackStack<TrainerRoutines>(inclusive=false)},
   {if(nav.currentDestination?.route!=TrainerAthletes::class.qualifiedName)nav.navigate(TrainerAthletes){popUpTo<TrainerRoutines>()}},
   {if(nav.currentDestination?.route!=TrainerReviews::class.qualifiedName)nav.navigate(TrainerReviews){popUpTo<TrainerRoutines>()}})
 }
}
@Composable internal fun TrainerNavigationBar(selected:String?,calculator:()->Unit,routines:()->Unit,athletes:()->Unit,reviews:()->Unit){
 NavigationBar{
  NavigationBarItem(selected=selected==TrainerRoutines::class.qualifiedName,onClick=routines,icon={CoachingNavigationIcon(0)},label={Text("Rutinas")})
  NavigationBarItem(selected=selected=="calculator",onClick=calculator,icon={Icon(androidx.compose.ui.res.painterResource(com.upchiapas.fittrack.R.drawable.ic_nav_calculator),contentDescription=null)},label={Text("Calculadora")})
  NavigationBarItem(selected=selected==TrainerAthletes::class.qualifiedName,onClick=athletes,icon={CoachingNavigationIcon(1)},label={Text("Atletas")})
  NavigationBarItem(selected=selected==TrainerReviews::class.qualifiedName,onClick=reviews,icon={CoachingNavigationIcon(2)},label={Text("Opiniones")})
 }
}
@Composable fun TrainerScreen(state:TrainerState,title:String,refresh:()->Unit={},open:(String)->Unit={},
 expectedAthleteId:String?=null,routines:()->Unit={},more:()->Unit={}){
 RefreshContent(when(title){"Mis opiniones"->state.reviews.refreshing || state.reviews.phase==LoadPhase.Loading;"Mis atletas"->state.athletes.refreshing || state.capacity.refreshing || state.athletes.phase==LoadPhase.Loading;else->state.detailRefreshing || state.detailPhase==DetailPhase.Loading},refresh){
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),verticalArrangement=Arrangement.spacedBy(16.dp)){
  Text(title,style=MaterialTheme.typography.headlineMedium)
  when(title){
   "Mis atletas"->{
    LoadNotice(state.capacity.phase,state.capacity.error,"Consultando capacidad...",refresh)
    if(state.capacity.phase==LoadPhase.Content)state.capacity.value?.let{CapacityPanel(it)}
    LoadNotice(state.athletes.phase,state.athletes.error,"Consultando atletas...",refresh)
    if(state.athletes.phase==LoadPhase.Content){
     val items=state.athletes.value.orEmpty()
     Text(if(items.size==1)"1 atleta vinculado" else "${items.size} atletas vinculados",style=MaterialTheme.typography.titleMedium)
     if(items.isEmpty())CoachingCard{Text("Aún no tienes atletas vinculados.");Text("Los atletas pueden encontrarte y elegirte directamente si tienes cupos disponibles. Comparte tu identificación.")}
     items.forEach{item->CoachingCard{
      MemberHeading(item.athlete.name,item.athlete.username)
      Text("Desde "+coachingDate(item.startedAt),style=MaterialTheme.typography.bodySmall)
      TextButton({open(item.athlete.id)},modifier=Modifier.heightIn(min=48.dp)){Text("Ver atleta →")}
     }}
    }
   }
   "Mis opiniones"->{
    Text("Valoraciones compartidas por tus atletas",color=MaterialTheme.colorScheme.onSurfaceVariant)
    ReviewCards(state.reviews,more,refresh)
   }
   else->{
    val phase=if(expectedAthleteId!=null && state.detailAthleteId!=expectedAthleteId)DetailPhase.Initial else state.detailPhase
    when(phase){
     DetailPhase.Initial,DetailPhase.Loading->{CircularProgressIndicator();Text("Cargando información del atleta...")}
     DetailPhase.Unavailable->Text("El vínculo no está disponible. Puedes regresar.")
     DetailPhase.Error->{Text(state.detailError?:"No se pudo cargar la información.");FitTrackButton("Reintentar",refresh)}
     DetailPhase.Content->state.detail?.let{item->
      CoachingCard{MemberHeading(item.athlete.name,item.athlete.username);Text("Vínculo activo desde "+coachingDate(item.startedAt))}
      CoachingCard{Text("Privacidad del atleta",style=MaterialTheme.typography.titleMedium);Text("Puedes consultar tus asignaciones de rutinas. Sus hábitos personales son privados.")}
      FitTrackButton("Consultar rutinas o asignar nueva",routines)
     }
    }
   }
  }
 }
}
}
@Composable fun TrainerIdentity(user: User, back: ()->Unit) {
    val clipboard=LocalClipboardManager.current
    var copied by remember { mutableStateOf<String?>(null) }
    Column(Modifier.padding(24.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
        Text("Mi identificación",style=MaterialTheme.typography.headlineMedium)
        Text(user.name); Text("@"+user.username); Text("Entrenador")
        Text("Comparte tu nombre de usuario para que puedan encontrarte.")
        FitTrackButton("Copiar usuario",{clipboard.setText(AnnotatedString(user.username));copied="Usuario copiado."})
        copied?.let { Text(it, modifier=Modifier.semantics { liveRegion=androidx.compose.ui.semantics.LiveRegionMode.Polite }) }
        FitTrackButton("Volver",back)
    }
}
