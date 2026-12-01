package com.upchiapas.fittrack.features.coaching.presentation

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.*
import androidx.navigation.toRoute
import kotlinx.serialization.Serializable
import com.upchiapas.fittrack.core.designsystem.components.*
import com.upchiapas.fittrack.features.coaching.domain.*

@Serializable data object CoachingHome
@Serializable data object TrainerCatalog
@Serializable data class PublicTrainer(val id:String)

@Composable fun AthleteCoachingArea(back:()->Unit,vm:AthleteCoachingViewModel=hiltViewModel()){
 val state by vm.state.collectAsStateWithLifecycle()
 val nav=rememberNavController()
 LaunchedEffect(state.relationshipVersion){
  if(vm.consumeRelationshipNavigation(state.relationshipVersion))nav.navigate(CoachingHome){popUpTo<CoachingHome>{inclusive=true};launchSingleTop=true}
 }
 NavHost(nav,CoachingHome){
  composable<CoachingHome>{
   CoachingRefreshOnResume{vm.refresh()}
   AthleteCoachingScreen(state,"Mi entrenador",back,vm::refresh,
    catalog={nav.navigate(TrainerCatalog){launchSingleTop=true}},profile={nav.navigate(PublicTrainer(it)){launchSingleTop=true}},finish=vm::finish,acknowledge=vm::acknowledgeObserved,checkResult=vm::refresh)
  }
  composable<TrainerCatalog>{
   CoachingRefreshOnResume{vm.query(state.query)}
   AthleteCoachingScreen(state,"Catálogo de entrenadores",{nav.popBackStack()},{vm.query(state.query)},
    profile={nav.navigate(PublicTrainer(it)){launchSingleTop=true}},query=vm::query,filter=vm::filter,acknowledge=vm::acknowledgeObserved,checkResult=vm::refresh)
  }
  composable<PublicTrainer>{entry->
   val id=entry.toRoute<PublicTrainer>().id
   CoachingRefreshOnResume{vm.profile(id)}
   AthleteCoachingScreen(state,"Perfil del entrenador",{nav.popBackStack()},{vm.profile(id)},
    choose=vm::choose,expectedProfileId=id,more={vm.loadReviews()},reviewsRetry={vm.loadReviews(true)},
    editRating={vm.editReview(rating=it)},editComment={vm.editReview(comment=it)},saveReview=vm::saveReview,acknowledge=vm::acknowledgeObserved,checkResult=vm::refresh)
  }
 }
}
@Composable fun AthleteCoachingScreen(
 state:AthleteCoachingState,title:String,back:()->Unit={},refresh:()->Unit={},
 catalog:()->Unit={},profile:(String)->Unit={},choose:()->Unit={},finish:()->Unit={},
 query:(String)->Unit={},filter:(CatalogFilter)->Unit={},expectedProfileId:String?=null,
 more:()->Unit={},reviewsRetry:()->Unit={},editRating:(Int)->Unit={},editComment:(String)->Unit={},
 saveReview:()->Unit={},acknowledge:()->Unit={},checkResult:()->Unit=refresh
){
 var confirmation by remember(title,expectedProfileId){mutableStateOf<String?>(null)}
 val loading = when(title) {
  "Catálogo de entrenadores" -> state.catalog.refreshing || state.catalog.phase==LoadPhase.Loading
  "Perfil del entrenador" -> state.profile.refreshing || state.profile.phase==LoadPhase.Loading ||
   state.reviews.refreshing || state.reviews.phase==LoadPhase.Loading
  else -> state.current.refreshing || state.current.phase==LoadPhase.Loading
 }
 RefreshContent(loading,refresh,enabled=!state.writesBlocked){
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(20.dp),verticalArrangement=Arrangement.spacedBy(16.dp)){
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
   TextButton(back,modifier=Modifier.heightIn(min=48.dp)){Text("Volver")}
  }
  Text(title,style=MaterialTheme.typography.headlineMedium)
  if(state.busy){CircularProgressIndicator();Text("Confirmando operación...")}
  state.message?.let{Text(it,modifier=Modifier.semantics{liveRegion=LiveRegionMode.Polite})}
  if(state.pending!=null){
   FitTrackButton(if(state.checking)"Comprobando resultado..." else "Comprobar resultado",checkResult,enabled=!state.busy && !state.checking)
   if(state.mutation==CoachingMutationPhase.Observed)FitTrackButton("Ya revisé el estado",acknowledge,enabled=!state.checking)
  }
  when(title){
   "Catálogo de entrenadores"->{
    OutlinedTextField(state.query,query,label={Text("Nombre o usuario")},singleLine=true,modifier=Modifier.fillMaxWidth())
    Column{
     CatalogFilter.entries.forEach{f->
      FilterChip(selected=state.filter==f,onClick={filter(f)},label={Text(when(f){CatalogFilter.ALL->"Todos";CatalogFilter.AVAILABLE->"Disponibles";CatalogFilter.RATING->"Mejor valorados"})},
       modifier=Modifier.heightIn(min=48.dp))
     }
    }
    LoadNotice(state.catalog.phase,state.catalog.error,"Buscando entrenadores...",refresh)
    if(state.catalog.phase==LoadPhase.Content){
     val items=state.catalog.value.orEmpty()
     Text("${items.size} resultados",style=MaterialTheme.typography.labelLarge)
     if(items.isEmpty())CoachingCard{Text("No se encontraron coincidencias.");Text("Prueba otro nombre o cambia los filtros.")}
     items.forEach{p->CoachingCard{
      MemberHeading(p.name,p.username)
      Text(if(p.capacity.available==0)"Sin cupos disponibles" else "${p.capacity.available} de ${p.capacity.total} cupos disponibles")
      Text(ratingSummary(p),color=MaterialTheme.colorScheme.onSurfaceVariant)
      TextButton({profile(p.id)},modifier=Modifier.heightIn(min=48.dp)){Text("Ver perfil →")}
     }}
    }
   }
   "Perfil del entrenador"->{
    val correct=expectedProfileId==null || state.profileId==expectedProfileId
    LoadNotice(if(correct)state.profile.phase else LoadPhase.Loading,state.profile.error,"Cargando información del entrenador...",refresh)
    val p=state.profile.value?.takeIf{correct && state.profile.phase==LoadPhase.Content}
    if(p!=null){
     CoachingCard{MemberHeading(p.name,p.username,"Entrenador de FitTrack Gym");Text(ratingSummary(p),style=MaterialTheme.typography.titleMedium)}
     CapacityPanel(p.capacity)
     LoadNotice(state.current.phase,state.current.error,"Confirmando tu vínculo...",refresh)
     val current=state.current.value
     when{
      state.current.phase!=LoadPhase.Content->Text("Confirma tu estado antes de elegir entrenador.")
      current?.trainer?.id==p.id->Text("Tu entrenador",style=MaterialTheme.typography.titleMedium,color=MaterialTheme.colorScheme.primary)
      else->{
       if(p.capacity.available==0)Text("Sin cupos disponibles")
       FitTrackButton(if(current==null)"Elegir entrenador" else "Cambiar entrenador",{confirmation=if(current==null)"select" else "change"},
        modifier=Modifier.fillMaxWidth(),enabled=!state.writesBlocked && p.capacity.available>0)
      }
     }
     CoachingCard{
      Text("Tu opinión",style=MaterialTheme.typography.titleLarge)
      LoadNotice(state.mine.phase,state.mine.error,"Consultando tu elegibilidad...",refresh)
      if(state.mine.phase==LoadPhase.Content){
       if(state.mine.value?.eligible==true){
        val d=state.draft
        if(d!=null && d.trainerId==p.id){
         Text("Selecciona tu valoración")
         Row{
          (1..5).forEach{n->
           TextButton({editRating(n)},enabled=!state.writesBlocked,modifier=Modifier.sizeIn(minWidth=48.dp,minHeight=48.dp).weight(1f).semantics{
            contentDescription="$n de 5 estrellas";selected=d.rating==n
           }){Text(if(n<=d.rating)"★" else "☆",style=MaterialTheme.typography.headlineSmall)}
          }
         }
         OutlinedTextField(d.comment,editComment,label={Text("Comentario opcional")},enabled=!state.writesBlocked,
          modifier=Modifier.fillMaxWidth(),minLines=3,isError=reviewCharacterCount(d.comment)>500,
          supportingText={Text("${reviewCharacterCount(d.comment)}/500 caracteres")})
         if(d.rating==0)Text("Elige de 1 a 5 estrellas.")
         FitTrackButton(if(state.mine.value?.review==null)"Publicar opinión" else "Guardar cambios",saveReview,
          modifier=Modifier.fillMaxWidth(),enabled=!state.writesBlocked && d.rating in 1..5 && reviewCharacterCount(d.comment)<=500)
        }
       }else{
        Text("Para publicar o editar necesitas un vínculo activo y al menos una rutina completada de este entrenador.")
        state.mine.value?.review?.let{r->Text("Tu valoración anterior: ${r.rating} de 5");r.comment?.let{Text(it)}}
       }
      }
     }
     Text("Opiniones de atletas",style=MaterialTheme.typography.titleLarge)
     ReviewCards(state.reviews,more,reviewsRetry)
    }
   }
   else->{
    LoadNotice(state.current.phase,state.current.error,"Consultando tu entrenador...",refresh)
    if(state.current.phase==LoadPhase.Content){
     val link=state.current.value
     if(link==null)CoachingCard{
      Text("Encuentra tu acompañamiento",style=MaterialTheme.typography.titleLarge)
      Text("Elige un entrenador con lugares disponibles para comenzar. Confirmaremos tu elección.")
      FitTrackButton("Buscar entrenador",catalog,modifier=Modifier.fillMaxWidth())
     }else{
      CoachingCard{
       MemberHeading(link.trainer.name,link.trainer.username)
       Text("Vínculo activo",color=MaterialTheme.colorScheme.primary)
       Text("Desde "+coachingDate(link.startedAt))
      }
      FitTrackButton("Ver perfil",{profile(link.trainer.id)},modifier=Modifier.fillMaxWidth(),enabled=!state.busy)
      FitTrackButton("Cambiar entrenador",catalog,modifier=Modifier.fillMaxWidth(),enabled=!state.writesBlocked)
      FitTrackButton("Valorar entrenador",{profile(link.trainer.id)},modifier=Modifier.fillMaxWidth(),enabled=!state.busy)
      CoachingCard{Text("Las opiniones son voluntarias.");FitTrackButton("Finalizar vínculo",{confirmation="end"},enabled=!state.writesBlocked)}
     }
    }
   }
  }
 }
 }
 confirmation?.let{action->
  val old=state.current.value?.trainer?.name.orEmpty();val target=state.profile.value?.name.orEmpty()
  FitTrackDialog(when(action){"end"->"Finalizar vínculo";"change"->"Cambiar entrenador";else->"Elegir entrenador"},
   when(action){
    "change"->"Cambiarás de $old a $target. Perderás acceso a las rutinas del vínculo anterior y se cancelarán sus asignaciones pendientes de hoy y futuras."
    "end"->"Perderás acceso a las rutinas de este vínculo y se cancelarán las asignaciones pendientes de hoy y futuras. Tu historial y opiniones se conservarán."
    else->"¿Quieres elegir a $target como tu entrenador? Confirmaremos si tiene un lugar disponible."
   },"Confirmar","Volver",{confirmation=null;if(action=="end")finish() else choose()},{confirmation=null},destructive=action=="end")
 }
}
private fun ratingSummary(p:TrainerProfile)=p.ratingAverage?.let{String.format(java.util.Locale.forLanguageTag("es-MX"),"★ %.1f · %d opiniones",it,p.reviewCount)}?:"Sin opiniones"
