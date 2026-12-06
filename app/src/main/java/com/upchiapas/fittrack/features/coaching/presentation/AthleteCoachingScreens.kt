package com.upchiapas.fittrack.features.coaching.presentation

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import com.upchiapas.fittrack.R
import com.upchiapas.fittrack.ui.theme.FitTrackColors
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filter
import androidx.navigation.compose.*
import androidx.navigation.toRoute
import kotlinx.serialization.Serializable
import com.upchiapas.fittrack.core.designsystem.components.*
import com.upchiapas.fittrack.features.coaching.domain.*

@Serializable data object CoachingHome
@Serializable data object TrainerCatalog
@Serializable data class PublicTrainer(val id:String)

@Composable fun AthleteCoachingArea(back:()->Unit,vm:AthleteCoachingViewModel=hiltViewModel(),
 athleteName:String?=null,settings:()->Unit={}){
 val state by vm.state.collectAsStateWithLifecycle()
 val nav=rememberNavController()
 LaunchedEffect(state.relationshipVersion){
  if(vm.consumeRelationshipNavigation(state.relationshipVersion))nav.navigate(CoachingHome){popUpTo<CoachingHome>{inclusive=true};launchSingleTop=true}
 }
 NavHost(nav,CoachingHome){
  composable<CoachingHome>{
   val origin=remember{Any()}
   CoachingRefreshOnResume{vm.refresh()}
   AthleteCoachingScreen(state,"Mi entrenador",back,vm::refresh, showBack = false, athleteName = athleteName, settings = settings,
    catalog={nav.navigate(TrainerCatalog){launchSingleTop=true}},profile={nav.navigate(PublicTrainer(it)){launchSingleTop=true}},finish={vm.finish(origin)},acknowledge=vm::acknowledgeObserved,checkResult=vm::refresh,
    confirmations=vm.confirmations,confirmationOrigin=origin)
  }
  composable<TrainerCatalog>{
   CoachingRefreshOnResume{vm.query(state.query)}
   AthleteCoachingScreen(state,"Catálogo de entrenadores",{nav.popBackStack()},{vm.query(state.query)},
    profile={nav.navigate(PublicTrainer(it)){launchSingleTop=true}},query=vm::query,filter=vm::filter,acknowledge=vm::acknowledgeObserved,checkResult=vm::refresh)
  }
  composable<PublicTrainer>{entry->
   val id=entry.toRoute<PublicTrainer>().id
   val origin=remember{Any()}
   CoachingRefreshOnResume{vm.profile(id)}
   AthleteCoachingScreen(state,"Perfil del entrenador",{nav.popBackStack()},{vm.profile(id)},
    choose={vm.choose(origin)},expectedProfileId=id,more={vm.loadReviews()},reviewsRetry={vm.loadReviews(true)},
    editRating={vm.editReview(rating=it)},editComment={vm.editReview(comment=it)},saveReview={vm.saveReview(origin)},
    acknowledge=vm::acknowledgeObserved,checkResult=vm::refresh,beginReview=vm::beginReview,cancelReview=vm::cancelReview,
    confirmations=vm.confirmations,confirmationOrigin=origin)
  }
 }
}
@OptIn(ExperimentalLayoutApi::class)
@Composable fun AthleteCoachingScreen(
 state:AthleteCoachingState,title:String,back:()->Unit={},refresh:()->Unit={},
 catalog:()->Unit={},profile:(String)->Unit={},choose:()->Unit={},finish:()->Unit={},
 query:(String)->Unit={},filter:(CatalogFilter)->Unit={},expectedProfileId:String?=null,
 more:()->Unit={},reviewsRetry:()->Unit={},editRating:(Int)->Unit={},editComment:(String)->Unit={},
 saveReview:()->Unit={},acknowledge:()->Unit={},checkResult:()->Unit=refresh, showBack:Boolean=true,
 athleteName:String?=null,settings:()->Unit={},beginReview:()->Unit={},cancelReview:()->Unit={},
 confirmations:Flow<CoachingConfirmation> = emptyFlow(),confirmationOrigin:Any?=null
){
 var confirmation by remember(title,expectedProfileId){mutableStateOf<String?>(null)}
 val snackbar=remember{SnackbarHostState()}
 val lifecycle=LocalLifecycleOwner.current.lifecycle
 LaunchedEffect(confirmations,confirmationOrigin,lifecycle){
  if(confirmationOrigin!=null)lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED){
   confirmations.filter{it.origin===confirmationOrigin}.collectLatest{
    snackbar.showSnackbar(it.message,duration=SnackbarDuration.Short)
   }
  }
 }
 val loading = when(title) {
  "Catálogo de entrenadores" -> state.catalog.refreshing || state.catalog.phase==LoadPhase.Loading
  "Perfil del entrenador" -> state.profile.refreshing || state.profile.phase==LoadPhase.Loading ||
   state.reviews.refreshing || state.reviews.phase==LoadPhase.Loading
  else -> state.current.refreshing || state.current.phase==LoadPhase.Loading
 }
 Box(Modifier.fillMaxSize()){
 RefreshContent(loading,refresh,enabled=!state.writesBlocked){
 Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())){
  if(showBack) FitTrackTopBar(if(title=="Catálogo de entrenadores")"Buscar entrenador" else title,onBack=back)
  Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
  if(!showBack && athleteName!=null)FitTrackAthleteHeader(athleteName,settings)
  if(!showBack || title=="Catálogo de entrenadores")Text(title,style=MaterialTheme.typography.headlineLarge)
  if(state.busy){
   LinearProgressIndicator(Modifier.fillMaxWidth())
   Text(if(state.pending?.kind==CoachingMutationKind.Review)"Guardando opinión…" else "Confirmando operación...",style=MaterialTheme.typography.bodySmall)
  }
  state.message?.let{
   FitTrackPreferenceNote(if(state.pending!=null)"Resultado por verificar" else "Estado de la operación",
    it,Modifier.semantics{liveRegion=LiveRegionMode.Polite},
    accent=if(state.pending!=null)FitTrackColors.Warning else FitTrackColors.OnPrimaryContainer)
  }
  if(state.pending!=null){
   FitTrackButton(if(state.checking)"Comprobando resultado..." else "Comprobar resultado",checkResult,enabled=!state.busy && !state.checking)
   if(state.mutation==CoachingMutationPhase.Observed)FitTrackButton("Ya revisé el estado",acknowledge,enabled=!state.checking)
  }
  when(title){
   "Catálogo de entrenadores"->{
    Text("Consulta disponibilidad y opiniones del gimnasio.",style=MaterialTheme.typography.bodyMedium,color=FitTrackColors.TextSecondary)
    FitTrackTextField("Buscar por nombre o @usuario",state.query,query,placeholder="Nombre o @usuario",externalLabel=true)
    FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){
     CatalogFilter.entries.forEach{f->
      FilterChip(selected=state.filter==f,onClick={filter(f)},label={Text(when(f){CatalogFilter.ALL->"Todos";CatalogFilter.AVAILABLE->"Disponibles";CatalogFilter.RATING->"Mejor valorados"})},
       modifier=Modifier.heightIn(min=48.dp))
     }
    }
    LoadNotice(state.catalog.phase,state.catalog.error,"Buscando entrenadores...",refresh)
    if(state.catalog.phase==LoadPhase.Content){
     val items=state.catalog.value.orEmpty()
     Row(verticalAlignment=Alignment.CenterVertically){
      Text("Entrenadores",Modifier.weight(1f),style=MaterialTheme.typography.titleMedium)
      Text(if(items.size==1)"1 resultado" else "${items.size} resultados",style=MaterialTheme.typography.bodySmall,color=FitTrackColors.TextSecondary)
     }
     if(items.isEmpty())CoachingCard{Text("No se encontraron coincidencias.");Text("Prueba otro nombre o cambia los filtros.")}
     items.forEach{p->
      Card(onClick={profile(p.id)},modifier=Modifier.fillMaxWidth(),shape=MaterialTheme.shapes.large,
       colors=CardDefaults.cardColors(containerColor=FitTrackColors.Surface)){
       Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Row(verticalAlignment=Alignment.CenterVertically){
         Column(Modifier.weight(1f)){AthleteMemberHeading(p.name,p.username)}
         Icon(painterResource(R.drawable.ic_settings_chevron),"Ver perfil",tint=FitTrackColors.TextSecondary)
        }
        HorizontalDivider()
        FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
         Text(if(p.capacity.available==0)"Sin cupos disponibles" else "${p.capacity.available} de ${p.capacity.total} cupos disponibles",
          style=MaterialTheme.typography.bodySmall,color=if(p.capacity.available==0)FitTrackColors.Warning else FitTrackColors.TextPrimary)
         RatingSummary(p)
        }
       }
      }
     }
    }
   }
   "Perfil del entrenador"->{
    val correct=expectedProfileId==null || state.profileId==expectedProfileId
    LoadNotice(if(correct)state.profile.phase else LoadPhase.Loading,state.profile.error,"Cargando información del entrenador...",refresh)
    val p=state.profile.value?.takeIf{correct && state.profile.phase==LoadPhase.Content}
    if(p!=null){
     FitTrackPreferenceCard{
      Column(Modifier.fillMaxWidth().padding(vertical=4.dp),horizontalAlignment=Alignment.CenterHorizontally,
       verticalArrangement=Arrangement.spacedBy(6.dp)){
       FitTrackAvatar(initialsOf(p.name),size=44.dp)
       Text(p.name,style=MaterialTheme.typography.headlineMedium,textAlign=TextAlign.Center)
       Text("@"+p.username,color=FitTrackColors.TextSecondary)
       Text("Entrenador de FitTrack Gym",color=FitTrackColors.TextSecondary,style=MaterialTheme.typography.bodySmall)
      }
     }
     FitTrackPreferenceCard{
      Row(Modifier.fillMaxWidth().padding(vertical=6.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)){
       listOf("Capacidad" to p.capacity.total,"Ocupados" to p.capacity.occupied,"Disponibles" to p.capacity.available).forEach{(label,count)->
        Column(Modifier.weight(1f)){
         Text(count.toString(),style=MaterialTheme.typography.headlineSmall)
         Text(label,style=MaterialTheme.typography.bodySmall,color=FitTrackColors.TextSecondary)
        }
       }
      }
      HorizontalDivider(Modifier.padding(vertical=8.dp))
      RatingSummary(p)
     }
     LoadNotice(state.current.phase,state.current.error,"Confirmando tu vínculo...",refresh)
     val current=state.current.value
     when{
      state.current.phase!=LoadPhase.Content->Text("Confirma tu estado antes de elegir entrenador.")
      current?.trainer?.id==p.id->FitTrackChip("Tu entrenador",variant=FitTrackChipVariant.Success)
      else->{
       if(p.capacity.available==0)Text("Sin cupos disponibles")
       FitTrackButton(if(current==null)"Elegir entrenador" else "Cambiar entrenador",{confirmation=if(current==null)"select" else "change"},
        modifier=Modifier.fillMaxWidth(),enabled=!state.writesBlocked && p.capacity.available>0)
      }
     }
     AthleteCoachingCard{
      Text("Tu opinión",style=MaterialTheme.typography.titleMedium)
      LoadNotice(state.mine.phase,state.mine.error,"Consultando tu elegibilidad...",refresh)
      val draft=state.draft?.takeIf{it.trainerId==p.id}
      if(state.mine.phase==LoadPhase.Content || draft!=null){
       val own=state.mine.value
       val published=own?.review?.takeIf{it.trainerId==p.id}
       if(draft!=null){
        Text("Selecciona tu valoración",style=MaterialTheme.typography.titleSmall)
        val editable=own?.eligible==true && !state.writesBlocked
        ReviewRating(draft.rating,editable,editRating)
        val characters=reviewCharacterCount(draft.comment)
        FitTrackTextField("Comentario opcional",draft.comment,editComment,enabled=editable,
         placeholder="Cuéntanos cómo ha sido tu experiencia.",minLines=3,singleLine=false,externalLabel=true,
         isError=characters>500,supportingText="$characters/500 caracteres")
        Text("Tu nombre y usuario aparecerán junto a tu opinión.",style=MaterialTheme.typography.bodySmall,color=FitTrackColors.TextSecondary)
        if(draft.rating==0)Text("Elige de 1 a 5 estrellas.")
        FitTrackButton(if(published==null)"Publicar opinión" else "Guardar cambios",saveReview,
         modifier=Modifier.fillMaxWidth(),enabled=editable && draft.rating in 1..5 && characters<=500)
        FitTrackButton("Cancelar",cancelReview,Modifier.fillMaxWidth(),
         variant=FitTrackButtonVariant.Secondary,enabled=!state.writesBlocked)
       }else{
        published?.let{
         FitTrackChip("Valoración publicada: ${it.rating} de 5",variant=FitTrackChipVariant.Warning)
         it.comment?.let{comment->Text(comment,style=MaterialTheme.typography.bodyMedium)}
        }
        if(own?.eligible==true)FitTrackButton(if(published==null)"Escribir opinión" else "Editar opinión",beginReview,
         Modifier.fillMaxWidth(),variant=FitTrackButtonVariant.Secondary,enabled=!state.writesBlocked)
       }
       if(state.mine.phase==LoadPhase.Content && own?.eligible!=true)Text("Para publicar o editar necesitas un vínculo activo y al menos una rutina completada de este entrenador.")
      }
     }
     Text("Opiniones de atletas",style=MaterialTheme.typography.titleLarge)
     ReviewCards(state.reviews,more,reviewsRetry,athleteStyle=true)
    }
   }
   else->{
    Text(if(state.current.value==null)"Encuentra a un entrenador de FitTrack Gym." else "Vínculo de entrenamiento",
     style=MaterialTheme.typography.bodyMedium,color=FitTrackColors.TextSecondary)
    LoadNotice(state.current.phase,state.current.error,"Consultando tu entrenador...",refresh)
    if(state.current.phase==LoadPhase.Content){
     val link=state.current.value
     if(link==null)AthleteCoachingCard{
      Column(Modifier.fillMaxWidth().padding(8.dp),horizontalAlignment=Alignment.CenterHorizontally,
       verticalArrangement=Arrangement.spacedBy(12.dp)){
       CoachSymbol()
       Text("Aún no tienes entrenador",style=MaterialTheme.typography.headlineSmall,textAlign=TextAlign.Center)
       Text("Consulta el catálogo y elige un entrenador con cupo disponible.",
        style=MaterialTheme.typography.bodyMedium,color=FitTrackColors.TextSecondary,textAlign=TextAlign.Center)
       FitTrackButton("Buscar entrenador",catalog,modifier=Modifier.fillMaxWidth())
      }
     }else{
      AthleteCoachingCard{
       AthleteMemberHeading(link.trainer.name,link.trainer.username)
       HorizontalDivider()
       FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
        Text("Desde "+coachingDate(link.startedAt),style=MaterialTheme.typography.bodySmall,color=FitTrackColors.TextSecondary)
        FitTrackChip("Vínculo activo",variant=FitTrackChipVariant.Success)
       }
       state.profile.value?.takeIf{it.id==link.trainer.id}?.let{RatingSummary(it)}
      }
      FitTrackButton("Ver perfil",{profile(link.trainer.id)},modifier=Modifier.fillMaxWidth(),enabled=!state.busy)
      FitTrackButton("Cambiar entrenador",catalog,modifier=Modifier.fillMaxWidth(),
       variant=FitTrackButtonVariant.Secondary,enabled=!state.writesBlocked)
      FitTrackButton("Valorar entrenador",{profile(link.trainer.id)},modifier=Modifier.fillMaxWidth(),
       variant=FitTrackButtonVariant.Secondary,enabled=!state.busy)
      FitTrackButton("Finalizar vínculo",{confirmation="end"},Modifier.fillMaxWidth(),
       variant=FitTrackButtonVariant.Destructive,enabled=!state.writesBlocked)
     }
    }
   }
  }
 }
 }
 }
 SnackbarHost(snackbar,Modifier.align(Alignment.BottomCenter).imePadding())
 }
 confirmation?.let{action->
  val old=state.current.value?.trainer?.name.orEmpty();val target=state.profile.value?.name.orEmpty()
  AthleteCoachingDialog(when(action){"end"->"¿Finalizar vínculo?";"change"->"¿Cambiar entrenador?";else->"¿Seleccionar a $target?"},
   when(action){
    "change"->"Cambiarás de $old a $target. Perderás acceso a las rutinas del vínculo anterior y se cancelarán sus asignaciones pendientes de hoy y futuras."
    "end"->"Perderás acceso a las rutinas de este vínculo y se cancelarán las asignaciones pendientes de hoy y futuras. Tu historial y opiniones se conservarán."
    else->"¿Quieres elegir a $target como tu entrenador? Confirmaremos si tiene un lugar disponible."
   },{confirmation=null;if(action=="end")finish() else choose()},{confirmation=null},destructive=action=="end")
 }
}
@Composable
private fun RatingSummary(profile:TrainerProfile) {
 Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)){
  Icon(painterResource(R.drawable.ic_athlete_star),null,Modifier.size(16.dp),tint=FitTrackColors.Warning)
  Text(profile.ratingAverage?.let{
   val rating=String.format(java.util.Locale.forLanguageTag("es-MX"),"%.1f",it)
   val opinions=if(profile.reviewCount==1)"1 opinión" else "${profile.reviewCount} opiniones"
   "$rating de 5 · $opinions"
  } ?: "Sin opiniones",style=MaterialTheme.typography.bodySmall)
 }
}

@Composable
internal fun AthleteMemberHeading(name:String,username:String) {
 Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
  FitTrackAvatar(initialsOf(name),size=44.dp)
  Column(Modifier.weight(1f)){
   Text(name,style=MaterialTheme.typography.titleMedium)
   Text("@"+username,style=MaterialTheme.typography.bodySmall,color=FitTrackColors.TextSecondary)
  }
 }
}

@Composable
internal fun AthleteCoachingCard(content:@Composable ColumnScope.()->Unit) {
 Card(Modifier.fillMaxWidth(),shape=MaterialTheme.shapes.large,colors=CardDefaults.cardColors(containerColor=FitTrackColors.Surface)){
  Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp),content=content)
 }
}

@Composable
private fun CoachSymbol(){
 Box(Modifier.size(60.dp).background(FitTrackColors.PrimaryContainer,CircleShape),contentAlignment=Alignment.Center){
  Icon(painterResource(R.drawable.ic_nav_trainer),null,tint=FitTrackColors.OnPrimaryContainer)
 }
}

@Composable
private fun ReviewRating(rating:Int,enabled:Boolean,select:(Int)->Unit) {
 BoxWithConstraints(Modifier.fillMaxWidth()){
  val rows=if(maxWidth<260.dp)listOf(1..3,4..5) else listOf(1..5)
  Column(Modifier.selectableGroup(),verticalArrangement=Arrangement.spacedBy(6.dp)){
   rows.forEach{values->
    Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
     values.forEach{value->
      val highlighted=value<=rating
      Surface(
       modifier=Modifier.weight(1f).heightIn(min=48.dp)
        .selectable(selected=rating==value,enabled=enabled,role=Role.RadioButton,onClick={select(value)})
        .semantics{contentDescription="$value de 5 estrellas"},
       color=if(highlighted) FitTrackColors.PrimaryContainer else FitTrackColors.SurfaceElevated,
       shape=MaterialTheme.shapes.small
      ){
       Column(Modifier.padding(vertical=4.dp),horizontalAlignment=Alignment.CenterHorizontally,
        verticalArrangement=Arrangement.Center){
        Icon(painterResource(R.drawable.ic_athlete_star),null,Modifier.size(18.dp),
         tint=if(highlighted)FitTrackColors.Warning else FitTrackColors.TextSecondary)
        Text(value.toString(),style=MaterialTheme.typography.labelSmall)
       }
      }
     }
    }
   }
  }
 }
}

@Composable
private fun AthleteCoachingDialog(title:String,message:String,confirm:()->Unit,cancel:()->Unit,destructive:Boolean) {
 androidx.compose.ui.window.Dialog(onDismissRequest=cancel){
  Surface(color=FitTrackColors.SurfaceElevated,shape=MaterialTheme.shapes.extraLarge){
   Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
    horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(12.dp)){
    CoachSymbol()
    Text(title,style=MaterialTheme.typography.titleLarge,textAlign=TextAlign.Center)
    Text(message,style=MaterialTheme.typography.bodyMedium,color=FitTrackColors.TextSecondary,textAlign=TextAlign.Center)
    FitTrackButton("Confirmar",confirm,Modifier.fillMaxWidth(),
     variant=if(destructive)FitTrackButtonVariant.Destructive else FitTrackButtonVariant.Primary)
    TextButton(cancel,Modifier.fillMaxWidth().heightIn(min=48.dp)){Text("Cancelar")}
   }
  }
 }
}
