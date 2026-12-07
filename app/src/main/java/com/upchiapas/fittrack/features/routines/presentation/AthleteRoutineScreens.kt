package com.upchiapas.fittrack.features.routines.presentation

import androidx.compose.foundation.layout.FlowRow
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import com.upchiapas.fittrack.R
import com.upchiapas.fittrack.ui.theme.FitTrackColors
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
import com.upchiapas.fittrack.features.habits.domain.appliesToDay
import com.upchiapas.fittrack.features.coaching.presentation.RefreshContent
import com.upchiapas.fittrack.core.designsystem.components.*
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale

private fun LocalDate.spanish()=format(DateTimeFormatter.ofPattern("EEEE d 'de' MMMM, yyyy",Locale.forLanguageTag("es-MX")))
@Composable fun AthleteRoutineRoute(vm:AthleteRoutineViewModel,today:Boolean,name:String,settings:()->Unit,habitContent:(@Composable ()->Unit)?=null,refreshHabits:()->Unit={},viewTrainer:()->Unit={},
 accountId:String, generation:Long,
 todayContent:(@Composable (AthleteRoutineState, @Composable ()->Unit)->Unit)?=null){
 val observed by vm.state.collectAsStateWithLifecycle()
 val state=observed.takeIf{it.ownerId==accountId && it.sessionGeneration==generation} ?: AthleteRoutineState()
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
 AthleteRoutineScreen(state,today,name,detail,{vm.refresh();if(today)refreshHabits()}, {vm.filter(it)}, vm::open, vm::closeDetail,{vm.submit(it)},vm::checkResult,vm::acknowledge,settings,habitContent,viewTrainer,
  todayContent = if(todayContent==null)null else { section -> todayContent(state,section) },dismissOffline=vm::dismissOfflineFailures)
}
@Composable fun AthleteRoutineScreen(
 state:AthleteRoutineState,today:Boolean,name:String,detail:Boolean=false,refresh:()->Unit={},filter:(LocalDate?)->Unit={},
 open:(String)->Unit={},back:()->Unit={},complete:(String)->Unit={},check:()->Unit={},acknowledge:()->Unit={},settings:()->Unit={},habitContent:(@Composable ()->Unit)?=null,viewTrainer:()->Unit={},
 todayContent:(@Composable (@Composable ()->Unit)->Unit)?=null,dismissOffline:()->Unit={}
){
 androidx.activity.compose.BackHandler(enabled=detail,onBack=back)
 var exerciseToConfirm by remember(state.detail.value?.id){mutableStateOf<RoutineExercise?>(null)}
 val resource=if(today)state.today else state.list
 key(today,state.selectedId) {
 RefreshContent(state.refreshing || (if(detail)state.detail else resource).phase==AthleteRoutinePhase.Loading,refresh,enabled=state.pendingId==null){
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())){
  if(detail)FitTrackTopBar("Detalle de rutina",onBack=back)
  Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
   if(!detail){
    FitTrackAthleteHeader(name,settings)
    Text(if(today)"Hoy" else "Mis rutinas",style=MaterialTheme.typography.headlineLarge)
    if(!today)Text("Rutinas asignadas por tu entrenador",style=MaterialTheme.typography.bodyMedium,color=FitTrackColors.TextSecondary)
   }
   val routineSection: @Composable () -> Unit = {
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(12.dp)){
     if(state.access in setOf(RoutineAccess.OfflineCached,RoutineAccess.OfflineCachedEmpty)){
      FitTrackPreferenceCard{
       Text(if(detail)"Rutina guardada" else "Tus rutinas guardadas",style=MaterialTheme.typography.titleLarge)
       Text("Puedes registrar ejercicios de hoy en este dispositivo. Se sincronizarán al recuperar la conexión.")
       state.syncedAt?.let{Text("Última sincronización: "+it.atZone(ZoneId.of("America/Merida")).format(DateTimeFormatter.ofPattern("d MMM yyyy HH:mm",Locale.forLanguageTag("es-MX"))))}
       if(!detail)Text(if(state.access==RoutineAccess.OfflineCachedEmpty)"La última actualización no encontró rutinas." else "${resource.value.orEmpty().size} rutinas guardadas en este dispositivo")
      }
     }
     if(state.refreshing && state.access==RoutineAccess.Online){
      LinearProgressIndicator(Modifier.fillMaxWidth())
      Text("Actualizando rutinas…",style=MaterialTheme.typography.bodySmall,color=FitTrackColors.TextSecondary)
     }
     if(state.pendingId!=null){
      Text(state.notice?:"Confirmando cumplimiento…")
      if(state.completion!=CompletionPhase.Sending)FitTrackButton("Comprobar resultado",check,enabled=!state.checking)
      if(state.completion==CompletionPhase.Observed)FitTrackButton("He revisado el estado",acknowledge)
     }else state.notice?.let{Text(it)}
     if(state.queuedExercises.any{it.error==null})
      Text("Hay ejercicios guardados localmente pendientes de sincronización.")
     val errors=state.queuedExercises.mapNotNull{it.error}.distinct()
     if(errors.isNotEmpty())FitTrackPreferenceCard {
      errors.forEach{Text(it,color=MaterialTheme.colorScheme.error)}
      FitTrackButton("Cerrar avisos de sincronización",dismissOffline)
     }
     if(!detail && !today)AthleteDateFilter(state.date,filter)
     when{
      state.access==RoutineAccess.OfflineNoCache->{
       FitTrackPreferenceCard{
        Text("Sin conexión",style=MaterialTheme.typography.headlineMedium)
        Text("No hay rutinas guardadas en este dispositivo.",style=MaterialTheme.typography.titleLarge)
        Text("Conéctate para cargar tus rutinas. No pudimos comprobar si tienes rutinas asignadas.")
        FitTrackButton("Reintentar conexión",refresh)
       }
      }
      state.access==RoutineAccess.Revoked || detail && state.detail.phase==AthleteRoutinePhase.Unavailable->{
       FitTrackPreferenceCard{
        Text("Esta rutina ya no está disponible.",style=MaterialTheme.typography.headlineMedium)
        Text("Por protección de datos, los detalles no se muestran. Actualiza el estado de tu entrenador.")
        FitTrackButton("Ver estado de mi entrenador",viewTrainer)
       }
      }
      state.relationship.phase==AthleteRoutinePhase.Empty->Text("No tienes entrenador confirmado. Elige uno en Mi entrenador.")
      state.relationship.phase==AthleteRoutinePhase.Error->{Text("No se pudo consultar tu vínculo.");FitTrackButton("Reintentar",refresh)}
      detail->{
       val r=state.detail.value
       if(state.detail.phase==AthleteRoutinePhase.Content && r!=null){
        Text(r.name,style=MaterialTheme.typography.headlineMedium)
        Text(r.scheduledDate.spanish(),style=MaterialTheme.typography.bodyMedium,color=FitTrackColors.TextSecondary)
        RoutineTags(r)
        Text("Entrenador: "+r.trainer.name,style=MaterialTheme.typography.bodyMedium,color=FitTrackColors.TextSecondary)
        RoutineStatusChip(r.status)
        Row(verticalAlignment=Alignment.CenterVertically){
         Text("Ejercicios",Modifier.weight(1f),style=MaterialTheme.typography.titleMedium)
         Text(if(r.exercises.size==1)"1 programado" else "${r.exercises.size} programados",
       style=MaterialTheme.typography.bodySmall,color=FitTrackColors.TextSecondary)
        }
        r.exercises.sortedBy{it.position}.forEach{exercise->
         FitTrackPreferenceCard{
          Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
           Surface(shape=androidx.compose.foundation.shape.CircleShape,color=FitTrackColors.PrimaryContainer){
         Box(Modifier.sizeIn(minWidth=36.dp,minHeight=36.dp).padding(6.dp),contentAlignment=Alignment.Center){
          Text((exercise.position+1).toString(),color=FitTrackColors.OnPrimaryContainer)
         }
        }
           Column(Modifier.weight(1f)){
            Text(exercise.name,style=MaterialTheme.typography.titleSmall)
            Text("${exercise.sets} series × ${exercise.repetitions} repeticiones",style=MaterialTheme.typography.bodySmall,color=FitTrackColors.TextSecondary)
           }
          }
          if(exercise.completedAt!=null || r.status==RoutineStatus.COMPLETED){
           Text("Ejercicio confirmado",style=MaterialTheme.typography.bodySmall,color=FitTrackColors.Success)
          }else if(state.queuedExercises.any{it.routineId==r.id && it.exerciseId==exercise.id}){
           val failed=state.queuedExercises.any{it.routineId==r.id && it.exerciseId==exercise.id && it.error!=null}
           Text(if(failed)"Sincronización rechazada" else "Pendiente de sincronización",style=MaterialTheme.typography.bodySmall)
          }else if(state.access in setOf(RoutineAccess.Online,RoutineAccess.OfflineCached) &&
            !state.refreshing && canCompleteRoutine(r,state.relationship.value,gymDate())){
           Spacer(Modifier.height(16.dp))
           FitTrackButton("Confirmar ${exercise.name}",{exerciseToConfirm=exercise},
            Modifier.fillMaxWidth(),enabled=state.pendingId==null)
          }
         }
        }
        r.completedAt?.let{Text("Completada el "+it.atZone(ZoneId.of("America/Merida")).format(DateTimeFormatter.ofPattern("d MMM yyyy 'a las' HH:mm",Locale.forLanguageTag("es-MX"))))}
        if(r.status==RoutineStatus.CANCELLED)Text("Cancelada por finalización del vínculo.")
       }else ResourceMessage(state.detail.phase,state.detail.error,refresh)
      }
      resource.phase==AthleteRoutinePhase.Content && today && todayContent!=null->{
       val date=state.todayDate
       val ownerId=state.ownerId
       if(ownerId!=null && date!=null && date==gymDate()) {
        resource.value.orEmpty().filter{it.appliesToDay(ownerId,date)}.forEach{r->
         val pending=state.queuedExercises.count{it.routineId==r.id && it.error==null}
         TodayRoutineCard(r,pending) {open(r.id)}
        }
       }
      }
      resource.phase==AthleteRoutinePhase.Content->{
       if(today)Text("Tu rutina del día",style=MaterialTheme.typography.titleMedium)
       resource.value.orEmpty().forEach{r->
        Card(
         onClick={open(r.id)},modifier=Modifier.fillMaxWidth(),shape=MaterialTheme.shapes.large,
         colors=CardDefaults.cardColors(containerColor=FitTrackColors.Surface)
        ){
         Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
          Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
           Text(r.name,Modifier.weight(1f),style=MaterialTheme.typography.titleMedium)
           Icon(painterResource(R.drawable.ic_settings_chevron),null,tint=FitTrackColors.TextSecondary)
          }
          RoutineTags(r)
          Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
           Text(r.scheduledDate.format(shortRoutineDate),Modifier.weight(1f),style=MaterialTheme.typography.bodySmall,color=FitTrackColors.TextSecondary)
           RoutineStatusChip(r.status)
          }
          Text("Entrenador: "+r.trainer.name,style=MaterialTheme.typography.bodySmall,color=FitTrackColors.TextSecondary)
         }
        }
       }
      }
      resource.phase==AthleteRoutinePhase.Empty->FitTrackPreferenceNote(
       if(today)"Rutina de hoy" else "Mis rutinas",
       if(today)"No tienes rutina asignada para hoy." else if(state.date!=null)"No hay resultados para esta fecha." else "Todavía no tienes rutinas asignadas.")
      else->ResourceMessage(resource.phase,resource.error,refresh)
     }
    }
   }
   if(!detail && today){
    if(todayContent!=null)todayContent(routineSection)
    else {
     if(habitContent!=null)habitContent() else Text(gymDate().spanish(),style=MaterialTheme.typography.bodyMedium,color=FitTrackColors.TextSecondary)
     routineSection()
    }
   }else routineSection()
  }
 }
 }
 }
 exerciseToConfirm?.let { exercise ->
  FitTrackDialog("Confirmar ejercicio","¿Realizaste ${exercise.name}?","Confirmar","Cancelar",
   {exerciseToConfirm=null;complete(exercise.id)},{exerciseToConfirm=null})
 }
}
@Composable private fun TodayRoutineCard(routine:Routine,pending:Int,open:()->Unit){
 val complete=routine.status==RoutineStatus.COMPLETED && routine.completedAt!=null
 val confirmed=if(complete)routine.exercises.size else routine.exercises.count{it.completedAt!=null}
 Card(onClick=open,modifier=Modifier.fillMaxWidth(),shape=MaterialTheme.shapes.large,
  colors=CardDefaults.cardColors(containerColor=FitTrackColors.Surface)){
  Row(Modifier.padding(16.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
   Icon(painterResource(R.drawable.ic_nav_routine),null,tint=FitTrackColors.OnPrimaryContainer)
   Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)){
    Text("Rutina asignada",style=MaterialTheme.typography.titleMedium)
    Text(routine.name,style=MaterialTheme.typography.bodyMedium)
    Text("$confirmed de ${routine.exercises.size} ejercicios confirmados",style=MaterialTheme.typography.bodySmall)
    if(pending>0)Text("$pending pendientes de sincronización",style=MaterialTheme.typography.bodySmall)
   }
   RoutineStatusChip(if(complete)RoutineStatus.COMPLETED else RoutineStatus.PENDING)
  }
 }
}
internal val shortRoutineDate=DateTimeFormatter.ofPattern("d MMM yyyy",Locale.forLanguageTag("es-MX"))

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun RoutineTags(r:Routine){
 FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
  listOf(r.muscleGroup,r.level,"${r.durationMinutes} min").forEach{
   FitTrackChip(it,variant=FitTrackChipVariant.Information)
  }
 }
}

@Composable internal fun RoutineStatusChip(status:RoutineStatus){
 FitTrackChip(status.label(),variant=when(status){
  RoutineStatus.COMPLETED -> FitTrackChipVariant.Success
  RoutineStatus.PENDING -> FitTrackChipVariant.Warning
  else -> FitTrackChipVariant.Neutral
 })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun AthleteDateFilter(date:LocalDate?,filter:(LocalDate?)->Unit){
 var open by remember{mutableStateOf(false)}
 FitTrackPreferenceCard{
  FitTrackPreferenceRow(date?.format(shortRoutineDate) ?: "Todas las fechas",
   "Fecha de entrenamiento",R.drawable.ic_settings_calendar,onClick={open=true})
 }
 if(open){
  val picker=rememberDatePickerState(initialSelectedDateMillis=date?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli())
  DatePickerDialog(
   onDismissRequest={open=false},
   confirmButton={TextButton({
    picker.selectedDateMillis?.let{filter(pickerDate(it))}
    open=false
   },enabled=picker.selectedDateMillis!=null,modifier=Modifier.heightIn(min=48.dp)){Text("Aplicar fecha")}},
   dismissButton={TextButton({filter(null);open=false},Modifier.heightIn(min=48.dp)){Text("Todas las fechas")}},
   colors=DatePickerDefaults.colors(containerColor=FitTrackColors.SurfaceElevated)
  ){DatePicker(picker,showModeToggle=false)}
 }
}
@Composable private fun ResourceMessage(phase:AthleteRoutinePhase,error:String?,retry:()->Unit){
 when(phase){
  AthleteRoutinePhase.Initial,AthleteRoutinePhase.Loading->CircularProgressIndicator()
  AthleteRoutinePhase.Unavailable->Text("Esta información ya no está disponible. Actualiza tu vínculo.")
  AthleteRoutinePhase.Error->{Text(error?:"No se pudo cargar.");FitTrackButton("Reintentar",retry)}
  else->Unit
 }
}
