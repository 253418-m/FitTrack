package com.upchiapas.fittrack.features.habits.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.res.painterResource
import com.upchiapas.fittrack.R
import com.upchiapas.fittrack.ui.theme.FitTrackColors
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.upchiapas.fittrack.core.designsystem.components.*
import com.upchiapas.fittrack.features.habits.domain.*
import com.upchiapas.fittrack.features.routines.domain.Routine
import com.upchiapas.fittrack.features.routines.domain.RoutineAccess
import com.upchiapas.fittrack.features.routines.presentation.AthleteRoutinePhase
import com.upchiapas.fittrack.features.routines.presentation.AthleteRoutineState
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable fun HabitRoute(vm:HabitViewModel,accountId:String,
 steps:com.upchiapas.fittrack.features.steps.presentation.StepViewModel?=null,openSteps:()->Unit={},routineContent:(@Composable ()->Unit)?=null,
 routineState:AthleteRoutineState?=null, sessionGeneration:Long?=null, onBusinessDate:(LocalDate)->Unit={}){
 val state by vm.state.collectAsStateWithLifecycle()
 val stepState=steps?.state?.collectAsStateWithLifecycle()?.value
 val owner=LocalLifecycleOwner.current
 DisposableEffect(owner){
  vm.refresh()
  var firstResume=true
  val observer=LifecycleEventObserver{_,event->if(event==Lifecycle.Event.ON_RESUME){if(firstResume)firstResume=false else vm.refresh()}}
  owner.lifecycle.addObserver(observer)
  onDispose{owner.lifecycle.removeObserver(observer);vm.leave()}
 }
 val privateState=if(state.accountId==accountId && (sessionGeneration==null || state.sessionGeneration==sessionGeneration))state else HabitUiState(loading=true)
 LaunchedEffect(privateState.civilDate) { privateState.civilDate?.let(onBusinessDate) }
 val scoped = routineState?.takeIf {
  it.ownerId==accountId && it.sessionGeneration==sessionGeneration &&
   it.todayDate!=null && it.todayDate==privateState.confirmed?.date && it.todayDate==privateState.civilDate
 }
 val routines = when {
  routineState==null -> emptyList()
  scoped==null -> null
  scoped.noActiveRelationship -> emptyList()
  scoped.access in setOf(RoutineAccess.OfflineNoCache,RoutineAccess.Revoked) -> null
  scoped.today.phase in setOf(AthleteRoutinePhase.Content,AthleteRoutinePhase.Empty) -> scoped.today.value.orEmpty()
  else -> null
 }
 HabitScreen(privateState,vm::edit,{vm.submit()},vm::refresh,vm::checkResult,vm::acknowledge,
  stepState?.takeIf{it.scope?.accountId==accountId},openSteps,routineContent=routineContent,
  routines=routines,routinesCached=scoped?.access in setOf(RoutineAccess.OfflineCached,RoutineAccess.OfflineCachedEmpty),discardOffline=vm::discardOffline)
}
@Composable fun HabitScreen(state:HabitUiState,edit:(Int,Boolean)->Unit={_,_->},save:()->Unit={},
 refresh:()->Unit={},check:()->Unit={},acknowledge:(Boolean)->Unit={},
 steps:com.upchiapas.fittrack.features.steps.domain.StepState?=null,openSteps:()->Unit={},
 routineContent:(@Composable ()->Unit)?=null,routines:List<Routine>?=emptyList(),routinesCached:Boolean=false,discardOffline:()->Unit={}){
 var saveDialog by remember{mutableStateOf(false)}
 val confirmed=state.confirmed
 LaunchedEffect(confirmed?.date,confirmed?.id){saveDialog=false}
 Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp)){
  (state.civilDate ?: state.summary?.businessDate)?.let{Text(it.format(DateTimeFormatter.ofPattern("EEEE d 'de' MMMM, yyyy",Locale.forLanguageTag("es-MX"))),style=MaterialTheme.typography.bodyMedium,color=FitTrackColors.TextSecondary)}
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)){
   StreakCard("Racha actual", state.summary?.currentStreak, R.drawable.ic_athlete_fire,
    FitTrackColors.Warning, Modifier.weight(1f))
   StreakCard("Mejor racha", state.summary?.bestStreak, R.drawable.ic_athlete_star,
    FitTrackColors.OnPrimaryContainer, Modifier.weight(1f))
  }
  if(state.loading && confirmed==null){LinearProgressIndicator(Modifier.fillMaxWidth());Text("Actualizando tus hábitos…")}
  state.readError?.let{HabitPanel{Text(it,color=MaterialTheme.colorScheme.error);FitTrackButton("Reintentar hábitos",refresh)}}
  if(state.summary!=null && !state.summaryFresh)Text("Último resumen disponible. Pendiente de actualizar.",color=MaterialTheme.colorScheme.onSurfaceVariant)
  val dates=state.civilDate?.let{today->(0L..6L).map{today.minusDays(today.dayOfWeek.value-1L).plusDays(it)}}
  HabitPanel{
   Text("Semana activa",style=MaterialTheme.typography.titleMedium)
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
    listOf("L","M","X","J","V","S","D").forEachIndexed{index,labelDay->
     val date=dates?.get(index) ?: state.summary?.week?.getOrNull(index)?.date
     val day=state.summary?.week?.firstOrNull{it.date==date}
     val status=day?.state
     val reached=status==HabitWeekState.PAST_REACHED || status==HabitWeekState.TODAY_REACHED
     val label=when(status){null->"Sin datos";HabitWeekState.FUTURE->"Futuro";HabitWeekState.TODAY_PENDING->"Hoy pendiente";HabitWeekState.TODAY_REACHED->"Hoy con meta alcanzada";HabitWeekState.PAST_REACHED->"Meta alcanzada";HabitWeekState.PAST_NOT_REACHED->"Meta no alcanzada"}
     Column(Modifier.weight(1f).heightIn(min=48.dp).semantics(mergeDescendants=true){contentDescription="${date ?: labelDay}: $label"},
      horizontalAlignment=Alignment.CenterHorizontally){
      Text(labelDay,style=MaterialTheme.typography.labelMedium)
      Box(Modifier.size(30.dp).background(
       when { reached -> FitTrackColors.Primary; status == HabitWeekState.TODAY_PENDING -> FitTrackColors.PrimaryContainer; else -> FitTrackColors.SurfaceElevated },
       CircleShape), contentAlignment=Alignment.Center) {
       if(reached) Icon(painterResource(R.drawable.ic_athlete_check), null, Modifier.size(16.dp), tint=FitTrackColors.OnPrimary)
       else if(status == HabitWeekState.TODAY_PENDING) Box(Modifier.size(4.dp).background(FitTrackColors.OnPrimaryContainer,CircleShape))
      }
     }
    }
   }
  }
  if(confirmed==null) {
   val local=steps?.takeIf{it.scope?.accountId==state.accountId && it.scope?.date==state.civilDate}
   HabitPanel {
    Text(local?.let{
     val count=java.text.NumberFormat.getIntegerInstance(Locale.forLanguageTag("es-MX")).format(it.observed)
     "$count pasos hoy"
    } ?: "Pasos de hoy aún sin datos")
    FitTrackButton("Ver seguimiento de pasos",openSteps)
   }
  }
  confirmed?.let{day->
   val shown=state.localDraft?.let(day::withPendingDraft) ?: day
   val progress=dailyProgress(shown,state.summary?.totalHabits ?: 4,state.accountId,routines)
   HabitPanel{
    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
     Text("Progreso del día",Modifier.weight(1f),style=MaterialTheme.typography.titleMedium)
     if(progress!=null) Text("${progress.completed} de ${progress.total}",style=MaterialTheme.typography.bodySmall,color=FitTrackColors.TextSecondary)
    }
    if(progress==null) {
     Text("Progreso diario pendiente de verificar las rutinas.",style=MaterialTheme.typography.bodySmall)
    } else {
     LinearProgressIndicator(progress={progress.percent/100f},modifier=Modifier.fillMaxWidth().height(8.dp),
      color=if(day.goalReached)FitTrackColors.Success else FitTrackColors.Primary,trackColor=FitTrackColors.SurfaceElevated)
     val label=if(progress.includesRoutine)"tareas completadas" else "hábitos completados"
     Text("${progress.completed} de ${progress.total} $label · ${progress.percent}%",style=MaterialTheme.typography.bodySmall,color=FitTrackColors.TextSecondary)
     if(routinesCached) Text("Progreso con las rutinas guardadas de la última sincronización.",style=MaterialTheme.typography.bodySmall)
    }
    Text(dailyGoalLabel(day.goalReached, progress?.total, state.summary?.goalCount ?: 3),
     style=MaterialTheme.typography.bodySmall)
    if(state.queued?.date==day.date && state.queued.error==null)Text("Progreso local. Cambios pendientes de sincronización.")
    if(!day.exists && state.queued==null)Text("Aún no hay registro de hoy. Puedes comenzar con tus hábitos.")
   }
  }
  state.queued?.error?.let { error -> HabitPanel {
   Text(error,color=MaterialTheme.colorScheme.error)
   FitTrackButton("Descartar cambios pendientes",discardOffline)
  } }
  routineContent?.invoke()
  if(confirmed?.goalReached == true) FitTrackPreferenceNote("Meta diaria cumplida",
   "Puedes completar los hábitos restantes cuando quieras.",accent=FitTrackColors.Success)
  if(state.phase==HabitPhase.Sending){
   LinearProgressIndicator(Modifier.fillMaxWidth())
   Text("Guardando hábitos…",modifier=Modifier.semantics{liveRegion=LiveRegionMode.Polite})
  }
  if(state.phase==HabitPhase.Conflict || state.phase==HabitPhase.Uncertain || state.phase==HabitPhase.Observed){
   HabitPanel{
    Text(if(state.phase==HabitPhase.Conflict)"Progreso desactualizado" else "Resultado de guardado pendiente",style=MaterialTheme.typography.titleLarge)
    Text(state.notice.orEmpty())
    FitTrackButton("Comprobar resultado",check,enabled=!state.checking)
    if(state.observed){
     FitTrackButton("Ya revisé el estado",{acknowledge(false)})
     if(state.pending?.reset==false && state.pending.source.date==state.confirmed?.date)
      FitTrackButton("Preparar mi borrador con este estado",{acknowledge(true)})
    }
   }
  }else state.notice?.let{HabitPanel{
   Text(it,color=if(state.phase==HabitPhase.SaveError)MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
   if(state.phase==HabitPhase.SaveError && state.canEdit)FitTrackButton("Reintentar guardado",{saveDialog=true})
  }}
  if(state.pending!=null)Text("No puedes guardar cambios hasta revisar el estado.",style=MaterialTheme.typography.bodySmall)
  confirmed?.let{day->
   HabitPanel{
    Text("Hábitos de hoy",style=MaterialTheme.typography.titleMedium)
    if(state.dirty)Text("Borrador sin guardar. Guarda para actualizar el progreso.",color=MaterialTheme.colorScheme.primary)
    val draft=state.draft?:state.localDraft?:day.draft
    val values=listOf(draft.water,draft.sleep,draft.stretching)
    val persisted=listOf(day.draft.water,day.draft.sleep,day.draft.stretching)
    fun status(index:Int)=when {
     values[index]!=persisted[index] -> "Sin confirmar"
     persisted[index] -> "Completado"
     else -> "Pendiente"
    }
    HabitCheck("Beber 8 vasos de agua", R.drawable.ic_athlete_water, status(0), values[0], state.canEdit){edit(0,it)}
    HorizontalDivider()
    val tracking=steps?.takeIf{it.scope?.accountId==state.accountId && it.scope?.date==day.date && it.scope.resetGeneration==day.resetGeneration}
    val dailySteps=maxOf(day.steps,tracking?.observed ?: 0)
    val stepFormat=java.text.NumberFormat.getIntegerInstance(Locale.forLanguageTag("es-MX"))
    Column(Modifier.heightIn(min=64.dp).semantics(mergeDescendants=true){contentDescription="${stepFormat.format(dailySteps)} pasos del día. Solo lectura."}){
     FitTrackPreferenceRow("Caminar 8000 pasos",
      "${stepFormat.format(dailySteps)} pasos hoy · "+if(day.stepsCompleted)"Completado" else "Meta pendiente",
      R.drawable.ic_athlete_steps){
      IconButton(openSteps,Modifier.sizeIn(minWidth=48.dp,minHeight=48.dp)){
       Icon(painterResource(R.drawable.ic_settings_chevron),"Ver seguimiento de pasos",tint=FitTrackColors.TextSecondary)
      }
     }
     Text(when {
      tracking==null->"Consulta el estado del sensor y el seguimiento."
      !tracking.available->"Sensor no disponible en este dispositivo."
      !tracking.permitted->"Permiso de actividad física requerido."
      tracking.active->"Seguimiento automático activo."
      else->"Seguimiento desactivado."
     },style=MaterialTheme.typography.bodySmall)
    }
    HorizontalDivider()
    HabitCheck("Dormir 8 horas", R.drawable.ic_athlete_moon, status(1), values[1], state.canEdit){edit(1,it)}
    HorizontalDivider()
    HabitCheck("Estirar 10 minutos", R.drawable.ic_athlete_stretch, status(2), values[2], state.canEdit){edit(2,it)}
    FitTrackButton("Guardar hábitos",{saveDialog=true},Modifier.fillMaxWidth(),enabled=state.canEdit && state.dirty)
   }
  }
 }
 if(saveDialog)FitTrackDialog("Guardar hábitos","Se guardarán tus hábitos manuales de hoy y se sincronizarán cuando haya conexión. Los pasos se conservan.","Confirmar guardado","Cancelar",
  {saveDialog=false;if(state.canEdit)save()},{saveDialog=false})
}
private fun streakLabel(days:Int)=if(days==1)"1 día" else "$days días"
@Composable private fun HabitPanel(modifier:Modifier=Modifier,color:Color=FitTrackColors.Surface,
 content:@Composable ColumnScope.()->Unit){
 Card(modifier.fillMaxWidth(),shape=MaterialTheme.shapes.large,colors=CardDefaults.cardColors(containerColor=color)){
  Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp),content=content)
 }
}

@Composable private fun StreakCard(label:String,days:Int?,icon:Int,accent:Color,modifier:Modifier){
 HabitPanel(modifier,if(accent==FitTrackColors.Warning)accent.copy(alpha=.12f).compositeOver(FitTrackColors.Background) else FitTrackColors.Surface){
  Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
   Icon(painterResource(icon),null,Modifier.size(16.dp),tint=accent)
   Text(label,style=MaterialTheme.typography.labelMedium,color=accent)
  }
  Text(days?.let(::streakLabel) ?: "—",style=MaterialTheme.typography.headlineMedium)
 }
}

@Composable private fun HabitCheck(label:String,icon:Int,status:String,checked:Boolean,enabled:Boolean,edit:(Boolean)->Unit){
 Row(Modifier.fillMaxWidth().heightIn(min=48.dp),verticalAlignment=Alignment.CenterVertically,
  horizontalArrangement=Arrangement.spacedBy(8.dp)){
  Icon(painterResource(icon),null,Modifier.size(20.dp),tint=FitTrackColors.OnPrimaryContainer)
  Column(Modifier.weight(1f)){
   Text(label,style=MaterialTheme.typography.titleSmall)
   Text(status,style=MaterialTheme.typography.bodySmall,color=if(status=="Completado")FitTrackColors.Success else FitTrackColors.TextSecondary)
  }
  Checkbox(checked,edit,enabled=enabled,modifier=Modifier.semantics{contentDescription=label},
   colors=CheckboxDefaults.colors(checkedColor=FitTrackColors.Primary,checkmarkColor=FitTrackColors.OnPrimary))
 }
}

internal fun dailyGoalLabel(reached: Boolean, total: Int?, goal: Int): String {
 val label = if (reached) "Meta diaria alcanzada" else "Meta diaria"
 val target = if (total == null) "$goal tareas" else "$goal de $total tareas"
 return "$label: al menos $target."
}
