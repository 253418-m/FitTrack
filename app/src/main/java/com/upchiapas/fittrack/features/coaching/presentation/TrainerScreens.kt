package com.upchiapas.fittrack.features.coaching.presentation

import androidx.compose.foundation.layout.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import com.upchiapas.fittrack.R
import com.upchiapas.fittrack.features.coaching.domain.*
import com.upchiapas.fittrack.ui.theme.FitTrackColors
import java.util.Locale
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
  Box(Modifier.weight(1f)){
   NavHost(nav,TrainerRoutines){
    composable<TrainerRoutines>{
     com.upchiapas.fittrack.features.routines.presentation.RoutineArea(athletes={nav.navigate(TrainerAthletes)},identity={nav.navigate(RoutineIdentity)},
      trainerHeader={FitTrackAccountHeader(user.name,"Entrenador",settings)})
    }
    composable<AthleteRoutines>{e->com.upchiapas.fittrack.features.routines.presentation.RoutineArea(
     initialAthlete=e.toRoute<AthleteRoutines>().athleteId,athletes={nav.navigate(TrainerAthletes)},identity={nav.navigate(RoutineIdentity)},
     onBack={nav.popBackStack()})}
    composable<RoutineIdentity>{TrainerIdentity(user){nav.popBackStack()}}
    composable<TrainerAthletes>{
     CoachingRefreshOnResume{vm.refresh()}
     TrainerScreen(state,"Mis atletas",{vm.refresh()},{nav.navigate(TrainerDetail(it))},
      header={FitTrackAccountHeader(user.name,"Entrenador",settings)})
    }
    composable<TrainerReviews>{
     CoachingRefreshOnResume{vm.loadReviews(true)}
     TrainerScreen(state,"Mis opiniones",{vm.loadReviews(true)},more={vm.loadReviews()},
      header={FitTrackAccountHeader(user.name,"Entrenador",settings)})
    }
    composable<TrainerDetail>{e->
     val id=e.toRoute<TrainerDetail>().athleteId
     CoachingRefreshOnResume{vm.refresh(id)}
     TrainerScreen(state,"Detalle del atleta",{vm.refresh(id)},expectedAthleteId=id,
      routines={nav.navigate(AthleteRoutines(id))},header={FitTrackTopBar("Detalle del atleta",onBack={nav.popBackStack()})})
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
 val destinations = listOf(
  FitTrackDestination(TrainerRoutines::class.qualifiedName!!, "Rutinas") { CoachingNavigationIcon(0) },
  FitTrackDestination("calculator", "Calculadora") { Icon(androidx.compose.ui.res.painterResource(com.upchiapas.fittrack.R.drawable.ic_nav_calculator), contentDescription=null) },
  FitTrackDestination(TrainerAthletes::class.qualifiedName!!, "Atletas") { CoachingNavigationIcon(1) },
  FitTrackDestination(TrainerReviews::class.qualifiedName!!, "Opiniones") { CoachingNavigationIcon(2) }
 )
 FitTrackBottomBar(destinations, selected.orEmpty(), { id ->
  when(id) {
   TrainerRoutines::class.qualifiedName -> routines()
   "calculator" -> calculator()
   TrainerAthletes::class.qualifiedName -> athletes()
   TrainerReviews::class.qualifiedName -> reviews()
  }
 })
}
@Composable fun TrainerScreen(state:TrainerState,title:String,refresh:()->Unit={},open:(String)->Unit={},
 expectedAthleteId:String?=null,routines:()->Unit={},more:()->Unit={},header:(@Composable ()->Unit)?=null){
 RefreshContent(when(title){"Mis opiniones"->state.reviews.refreshing || state.reviews.phase==LoadPhase.Loading;"Mis atletas"->state.athletes.refreshing || state.capacity.refreshing || state.athletes.phase==LoadPhase.Loading;else->state.detailRefreshing || state.detailPhase==DetailPhase.Loading},refresh){
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
  header?.invoke()
  if(expectedAthleteId==null || header==null)Text(if(title=="Mis opiniones")"Opiniones recibidas" else title,style=MaterialTheme.typography.headlineLarge)
  when(title){
   "Mis atletas"->{
    Text("Atletas con un vínculo activo.",style=MaterialTheme.typography.bodyMedium,color=FitTrackColors.TextSecondary)
    LoadNotice(state.capacity.phase,state.capacity.error,"Consultando capacidad...",refresh)
    if(state.capacity.phase==LoadPhase.Content)state.capacity.value?.let{CapacityPanel(it)}
    LoadNotice(state.athletes.phase,state.athletes.error,"Consultando atletas...",refresh)
    if(state.athletes.phase==LoadPhase.Content){
     val items=state.athletes.value.orEmpty()
     Text(if(items.size==1)"1 atleta vinculado" else "${items.size} atletas vinculados",style=MaterialTheme.typography.titleMedium)
     if(items.isEmpty())CoachingCard{Text("Aún no tienes atletas vinculados.");Text("Los atletas pueden encontrarte y elegirte directamente si tienes cupos disponibles. Comparte tu identificación.")}
     items.forEach{item->
      Card(onClick={open(item.athlete.id)},modifier=Modifier.fillMaxWidth(),shape=MaterialTheme.shapes.large,
       colors=CardDefaults.cardColors(containerColor=FitTrackColors.Surface)){
       Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
        Row(verticalAlignment=Alignment.CenterVertically){
         Column(Modifier.weight(1f)){AthleteMemberHeading(item.athlete.name,item.athlete.username)}
         Icon(painterResource(R.drawable.ic_settings_chevron),null,tint=FitTrackColors.TextSecondary)
        }
        Text("Desde "+coachingDate(item.startedAt),style=MaterialTheme.typography.bodySmall,color=FitTrackColors.TextSecondary)
       }
      }
     }
    }
   }
   "Mis opiniones"->{
    Text("Valoraciones compartidas por tus atletas",color=MaterialTheme.colorScheme.onSurfaceVariant)
    val feed=state.reviews
    if(feed.phase==LoadPhase.Content && feed.items.isNotEmpty() && feed.items.size==feed.total){
     val average=String.format(Locale.forLanguageTag("es-MX"),"%.1f",feed.items.map{it.rating}.average())
     FitTrackPreferenceCard{
      Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
       Icon(painterResource(R.drawable.ic_athlete_star),null,tint=FitTrackColors.Warning)
       Text("Valoración promedio: $average de 5",style=MaterialTheme.typography.titleMedium)
      }
     }
    }
    ReviewCards(feed,more,refresh,athleteStyle=true)
   }
   else->{
    val phase=if(expectedAthleteId!=null && state.detailAthleteId!=expectedAthleteId)DetailPhase.Initial else state.detailPhase
    when(phase){
     DetailPhase.Initial,DetailPhase.Loading->{CircularProgressIndicator();Text("Cargando información del atleta...")}
     DetailPhase.Unavailable->Text("El vínculo no está disponible. Puedes regresar.")
     DetailPhase.Error->{Text(state.detailError?:"No se pudo cargar la información.");FitTrackButton("Reintentar",refresh)}
     DetailPhase.Content->state.detail?.let{item->
      Text(item.athlete.name,style=MaterialTheme.typography.headlineLarge)
      Text("Atleta vinculado",style=MaterialTheme.typography.bodyMedium,color=FitTrackColors.TextSecondary)
      AthleteCoachingCard{
       AthleteMemberHeading(item.athlete.name,item.athlete.username)
       Text("Vínculo activo desde "+coachingDate(item.startedAt),style=MaterialTheme.typography.bodySmall,color=FitTrackColors.TextSecondary)
      }
      FitTrackPreferenceNote("Privacidad del atleta","Puedes consultar tus asignaciones de rutinas. Sus hábitos personales son privados.")
      FitTrackButton("Consultar rutinas o asignar nueva",routines,Modifier.fillMaxWidth())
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
    TrainerIdentityContent(user, back, {clipboard.setText(AnnotatedString(user.username));copied="Usuario copiado."}, copied)
}

@Composable
private fun TrainerIdentityContent(user: User, back: ()->Unit, copy: ()->Unit, copied: String?) {
 FitTrackSecondaryScreen("Mi identificación",back){
  Text("Los atletas pueden encontrarte con tu nombre o usuario.",color=FitTrackColors.TextSecondary)
  FitTrackPreferenceCard{
   Column(Modifier.fillMaxWidth().padding(8.dp),horizontalAlignment=Alignment.CenterHorizontally,
    verticalArrangement=Arrangement.spacedBy(8.dp)){
    FitTrackAvatar(initialsOf(user.name),size=44.dp)
    Text(user.name,style=MaterialTheme.typography.headlineMedium,textAlign=TextAlign.Center)
    Text("@"+user.username,color=FitTrackColors.OnPrimaryContainer,textAlign=TextAlign.Center)
    Text("Entrenador · FitTrack Gym",style=MaterialTheme.typography.bodySmall,color=FitTrackColors.TextSecondary)
   }
  }
  FitTrackButton("Copiar usuario",copy,Modifier.fillMaxWidth())
  copied?.let{FitTrackPreferenceNote(it,"Puedes compartirlo con tus atletas.",
   Modifier.semantics{liveRegion=LiveRegionMode.Polite},accent=FitTrackColors.Success)}
 }
}
