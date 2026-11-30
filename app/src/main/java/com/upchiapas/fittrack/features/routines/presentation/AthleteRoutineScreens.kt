package com.upchiapas.fittrack.features.routines.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.upchiapas.fittrack.features.routines.domain.*
import com.upchiapas.fittrack.features.coaching.presentation.RefreshAction
import com.upchiapas.fittrack.features.coaching.presentation.RefreshContent
import com.upchiapas.fittrack.core.designsystem.components.*
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale

private fun LocalDate.spanish()=format(DateTimeFormatter.ofPattern("EEEE d 'de' MMMM, yyyy",Locale.forLanguageTag("es-MX")))
@Composable fun AthleteRoutineRoute(vm:AthleteRoutineViewModel,today:Boolean,name:String,settings:()->Unit,habitContent:(@Composable ()->Unit)?=null,refreshHabits:()->Unit={},viewTrainer:()->Unit={}){
 val state by vm.state.collectAsStateWithLifecycle()
 val owner=LocalLifecycleOwner.current
 val detail=state.selectedId!=null
 DisposableEffect(owner,today){
  vm.show(today)
  var firstResume=true
  val observer=LifecycleEventObserver{_,event->if(event==Lifecycle.Event.ON_RESUME){
   if(firstResume)firstResume=false else vm.resume()
  }}
  owner.lifecycle.addObserver(observer)
  onDispose{owner.lifecycle.removeObserver(observer);vm.leave()}
 }
 AthleteRoutineScreen(state,today,name,detail,{vm.refresh();if(today)refreshHabits()}, {vm.filter(it)}, vm::open, vm::closeDetail,vm::submit,vm::checkResult,vm::acknowledge,settings,habitContent,viewTrainer)
}
@Composable fun AthleteRoutineScreen(
 state:AthleteRoutineState,today:Boolean,name:String,detail:Boolean=false,refresh:()->Unit={},filter:(LocalDate?)->Unit={},
 open:(String)->Unit={},back:()->Unit={},complete:()->Unit={},check:()->Unit={},acknowledge:()->Unit={},settings:()->Unit={},habitContent:(@Composable ()->Unit)?=null,viewTrainer:()->Unit={}
){
 androidx.activity.compose.BackHandler(enabled=detail,onBack=back)
 var confirm by remember(state.detail.value?.id){mutableStateOf(false)}
 val resource=if(today)state.today else state.list
 RefreshContent(!detail && (state.refreshing || resource.phase==AthleteRoutinePhase.Loading),{if(!detail)refresh()}){
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),verticalArrangement=Arrangement.spacedBy(16.dp)){
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
   Text("Atleta · "+name,style=MaterialTheme.typography.labelLarge)
   TextButton(settings){Text("Configuración")}
  }
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
   Text(if(detail)"Detalle de rutina" else if(today)"Hoy" else "Mis rutinas",style=MaterialTheme.typography.headlineLarge)
   RefreshAction(refresh)
  }
  if(detail)TextButton(back){Text("Volver a rutinas")}
  if(state.refreshing){LinearProgressIndicator(Modifier.fillMaxWidth());Text("Consultando y actualizando rutinas…")}
  if(state.access in setOf(RoutineAccess.OfflineCached,RoutineAccess.OfflineCachedEmpty)){
   Card(Modifier.fillMaxWidth()){Column(Modifier.padding(20.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
    Text(if(detail)"Copia sin conexión" else "Sin conexión · Modo caché",style=MaterialTheme.typography.titleLarge)
    Text("Solo lectura. El acceso remoto no puede comprobarse sin conexión.")
    state.syncedAt?.let{Text("Última sincronización: "+it.atZone(ZoneId.of("America/Merida")).format(DateTimeFormatter.ofPattern("d MMM yyyy HH:mm",Locale.forLanguageTag("es-MX"))))}
    if(!detail)Text(if(state.access==RoutineAccess.OfflineCachedEmpty)"La última consulta autorizada no contenía rutinas." else "${resource.value.orEmpty().size} rutinas guardadas en este dispositivo")
   }}
  }
  if(state.pendingId!=null){
   Text(state.notice?:"Confirmando cumplimiento…")
   if(state.completion!=CompletionPhase.Sending)FitTrackButton("Comprobar resultado",check,enabled=!state.checking)
   if(state.completion==CompletionPhase.Observed)FitTrackButton("He revisado el estado",acknowledge)
  }else state.notice?.let{Text(it)}
  if(!detail && today){if(habitContent!=null)habitContent() else Text(gymDate().spanish(),style=MaterialTheme.typography.titleMedium)}
  if(!detail && !today)RoutineDateFilter(state.date?.toString().orEmpty()){filter(it.takeIf(String::isNotEmpty)?.let(LocalDate::parse))}
  when{
   state.access==RoutineAccess.OfflineNoCache->{
    Card(Modifier.fillMaxWidth()){Column(Modifier.padding(24.dp),verticalArrangement=Arrangement.spacedBy(16.dp)){
     Text("Sin conexión",style=MaterialTheme.typography.headlineMedium)
     Text("No hay rutinas guardadas en este dispositivo.",style=MaterialTheme.typography.titleLarge)
     Text("Conéctate a FitTrack para descargar una copia autorizada. Este estado no confirma ausencia de rutinas remotas.")
     FitTrackButton("Reintentar conexión",refresh)
    }}
   }
   state.access==RoutineAccess.Revoked || detail && state.detail.phase==AthleteRoutinePhase.Unavailable->{
    Card(Modifier.fillMaxWidth()){Column(Modifier.padding(24.dp),verticalArrangement=Arrangement.spacedBy(16.dp)){
     Text("Esta rutina ya no está disponible.",style=MaterialTheme.typography.headlineMedium)
     Text("Por protección de datos, los detalles no se muestran. Actualiza el estado de tu entrenador.")
     FitTrackButton("Volver a mis rutinas",back)
     FitTrackButton("Ver estado de mi entrenador",viewTrainer)
    }}
   }
   state.relationship.phase==AthleteRoutinePhase.Empty->Text("No tienes entrenador confirmado. Elige uno en Mi entrenador.")
   state.relationship.phase==AthleteRoutinePhase.Error->{Text("No se pudo consultar tu vínculo.");FitTrackButton("Reintentar",refresh)}
   detail->{
    val r=state.detail.value
    if(state.detail.phase==AthleteRoutinePhase.Content && r!=null){
     Text(r.name,style=MaterialTheme.typography.headlineMedium)
     RoutineFacts(r)
     r.exercises.sortedBy{it.position}.forEach{exercise->
      Card(Modifier.fillMaxWidth()){Row(Modifier.padding(16.dp),horizontalArrangement=Arrangement.spacedBy(16.dp)){
       FilledTonalIconButton(onClick={},enabled=false){Text((exercise.position+1).toString())}
       Column{Text(exercise.name,style=MaterialTheme.typography.titleMedium);Text("${exercise.sets} series × ${exercise.repetitions} repeticiones")}
      }}
     }
     r.completedAt?.let{Text("Cumplimiento confirmado: "+it.atZone(ZoneId.of("America/Merida")).format(DateTimeFormatter.ofPattern("d MMM yyyy HH:mm",Locale.forLanguageTag("es-MX"))))}
     if(r.status==RoutineStatus.CANCELLED)Text("Cancelada por finalización del vínculo.")
     if(state.access==RoutineAccess.Online && !state.refreshing && canCompleteRoutine(r,state.relationship.value,gymDate()))FitTrackButton("Completar rutina",{confirm=true},enabled=state.pendingId==null)
    }else ResourceMessage(state.detail.phase,state.detail.error,refresh)
   }
   resource.phase==AthleteRoutinePhase.Content->{
    if(today)Text("Tu rutina del día",style=MaterialTheme.typography.titleLarge)
    resource.value.orEmpty().forEach{r->Card(Modifier.fillMaxWidth().clickable{open(r.id)}){
     Column(Modifier.padding(20.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
      Text(r.name,style=MaterialTheme.typography.titleLarge);RoutineFacts(r)
      Text("${r.exercises.size} ejercicios  ›",color=MaterialTheme.colorScheme.primary)
     }
    }}
   }
   resource.phase==AthleteRoutinePhase.Empty->Text(if(today)"No tienes rutina asignada para hoy." else if(state.date!=null)"No hay resultados para esta fecha." else "Todavía no tienes rutinas asignadas.")
   else->ResourceMessage(resource.phase,resource.error,refresh)
  }
 }
 }
 if(confirm)FitTrackDialog("Completar rutina","¿Confirmas que realizaste esta rutina?","Confirmar","Cancelar",{confirm=false;complete()},{confirm=false})
}
@Composable private fun RoutineFacts(r:Routine){
 Text("${r.muscleGroup} · ${r.level} · ${r.durationMinutes} min",style=MaterialTheme.typography.bodyMedium)
 Text(r.scheduledDate.spanish(),style=MaterialTheme.typography.bodyMedium)
 Text("Entrenador: "+r.trainer.name,style=MaterialTheme.typography.bodyMedium)
 SuggestionChip(onClick={},label={Text(r.status.label())})
}
@Composable private fun ResourceMessage(phase:AthleteRoutinePhase,error:String?,retry:()->Unit){
 when(phase){
  AthleteRoutinePhase.Initial,AthleteRoutinePhase.Loading->CircularProgressIndicator()
  AthleteRoutinePhase.Unavailable->Text("Esta información ya no está disponible. Actualiza tu vínculo.")
  AthleteRoutinePhase.Error->{Text(error?:"No se pudo cargar.");FitTrackButton("Reintentar",retry)}
  else->Unit
 }
}
