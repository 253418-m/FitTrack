package com.upchiapas.fittrack.features.habits.presentation

import androidx.compose.foundation.layout.*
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
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable fun HabitRoute(vm:HabitViewModel,accountId:String,
 steps:com.upchiapas.fittrack.features.steps.presentation.StepViewModel?=null,openSteps:()->Unit={}){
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
 HabitScreen(if(state.accountId==accountId)state else HabitUiState(loading=true),vm::edit,{vm.submit()},vm::refresh,vm::checkResult,vm::acknowledge,stepState?.takeIf{it.scope?.accountId==accountId},openSteps)
}
@Composable fun HabitScreen(state:HabitUiState,edit:(Int,Boolean)->Unit={_,_->},save:()->Unit={},
 refresh:()->Unit={},check:()->Unit={},acknowledge:(Boolean)->Unit={},
 steps:com.upchiapas.fittrack.features.steps.domain.StepState?=null,openSteps:()->Unit={}){
 var saveDialog by remember{mutableStateOf(false)}
 val confirmed=state.confirmed
 LaunchedEffect(confirmed?.date,confirmed?.id){saveDialog=false}
 Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(16.dp)){
  (state.civilDate ?: state.summary?.businessDate)?.let{Text(it.format(DateTimeFormatter.ofPattern("EEEE d 'de' MMMM, yyyy",Locale.forLanguageTag("es-MX"))),style=MaterialTheme.typography.titleMedium)}
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)){
   HabitPanel(Modifier.weight(1f)){Text("RACHA ACTUAL",style=MaterialTheme.typography.labelMedium)
    Text(state.summary?.currentStreak?.let(::streakLabel) ?: "—",style=MaterialTheme.typography.headlineSmall)}
   HabitPanel(Modifier.weight(1f)){Text("MEJOR RACHA",style=MaterialTheme.typography.labelMedium)
    Text(state.summary?.bestStreak?.let(::streakLabel) ?: "—",style=MaterialTheme.typography.headlineSmall)}
  }
  if(state.loading && confirmed==null){LinearProgressIndicator(Modifier.fillMaxWidth());Text("Actualizando tus hábitos…")}
  state.readError?.let{HabitPanel{Text(it,color=MaterialTheme.colorScheme.error);FitTrackButton("Reintentar hábitos",refresh)}}
  if(state.summary!=null && !state.summaryFresh)Text("Último resumen disponible. Pendiente de actualizar.",color=MaterialTheme.colorScheme.onSurfaceVariant)
  val dates=state.civilDate?.let{today->(0L..6L).map{today.minusDays(today.dayOfWeek.value-1L).plusDays(it)}}
  HabitPanel{
   Text("Semana activa",style=MaterialTheme.typography.titleLarge)
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
    listOf("L","M","X","J","V","S","D").forEachIndexed{index,labelDay->
     val date=dates?.get(index) ?: state.summary?.week?.getOrNull(index)?.date
     val day=state.summary?.week?.firstOrNull{it.date==date}
     val status=day?.state
     val reached=status==HabitWeekState.PAST_REACHED || status==HabitWeekState.TODAY_REACHED
     val label=when(status){null->"Sin datos";HabitWeekState.FUTURE->"Futuro";HabitWeekState.TODAY_PENDING->"Hoy pendiente";HabitWeekState.TODAY_REACHED->"Hoy con meta alcanzada";HabitWeekState.PAST_REACHED->"Meta alcanzada";HabitWeekState.PAST_NOT_REACHED->"Meta no alcanzada"}
     Column(Modifier.weight(1f).heightIn(min=48.dp).semantics(mergeDescendants=true){contentDescription="${date ?: labelDay}: $label"},
      horizontalAlignment=androidx.compose.ui.Alignment.CenterHorizontally){
      Text(labelDay,style=MaterialTheme.typography.labelMedium)
      Text(if(reached)"✓" else if(status==null || status==HabitWeekState.FUTURE)"–" else "○",
       color=if(reached)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
       style=MaterialTheme.typography.titleLarge)
     }
    }
   }
  }
  if(confirmed==null) {
   val local=steps?.takeIf{it.scope?.accountId==state.accountId && it.scope?.date==state.civilDate}
   HabitPanel {
    Text(local?.let{"${it.observed} pasos guardados en el dispositivo"} ?: "Pasos de hoy aún sin datos")
    FitTrackButton("Ver seguimiento de pasos",openSteps)
   }
  }
  confirmed?.let{day->
   HabitPanel{
    Text("Progreso del día",style=MaterialTheme.typography.titleLarge)
    Text("${day.completedCount} de 4 hábitos completados · ${day.progressPercent}%")
    LinearProgressIndicator(progress={day.progressPercent/100f},modifier=Modifier.fillMaxWidth().height(8.dp))
    Text(if(day.goalReached)"Meta diaria alcanzada: al menos 3 de 4." else "Meta diaria: al menos 3 de 4 hábitos.")
    if(!day.exists)Text("Aún no hay registro de hoy. Puedes comenzar con tus hábitos.")
   }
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
    Text("Hábitos de hoy",style=MaterialTheme.typography.titleLarge)
    if(state.dirty)Text("Borrador sin guardar. El progreso muestra únicamente valores confirmados.",color=MaterialTheme.colorScheme.primary)
    val draft=state.draft?:day.draft
    val values=listOf(draft.water,draft.sleep,draft.stretching)
    val persisted=listOf(day.draft.water,day.draft.sleep,day.draft.stretching)
    listOf("Beber 8 vasos de agua","Dormir 8 horas","Estirar 10 minutos").forEachIndexed{index,label->
     Row(Modifier.fillMaxWidth().heightIn(min=64.dp),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){
      Checkbox(values[index],{edit(index,it)},enabled=state.canEdit,modifier=Modifier.semantics{contentDescription=label})
      Column{Text(label,style=MaterialTheme.typography.titleMedium)
       Text(if(values[index]!=persisted[index])"Sin confirmar" else if(persisted[index])"Completado" else "Pendiente",style=MaterialTheme.typography.bodySmall)}
     }
    }
    HorizontalDivider()
    val tracking=steps?.takeIf{it.scope?.accountId==state.accountId && it.scope?.date==day.date && it.scope.resetGeneration==day.resetGeneration}
    val dailySteps=maxOf(day.steps,tracking?.observed ?: 0)
    val stepFormat=java.text.NumberFormat.getIntegerInstance(Locale.forLanguageTag("es-MX"))
    Column(Modifier.heightIn(min=64.dp).semantics(mergeDescendants=true){contentDescription="${stepFormat.format(dailySteps)} pasos del día. Solo lectura."}){
     Text("Caminar 8000 pasos",style=MaterialTheme.typography.titleMedium)
     Text("${stepFormat.format(dailySteps)} de 8,000 · "+if(day.stepsCompleted)"Completado" else "Pendiente")
     Text(when {
      tracking==null->"Consulta el estado del sensor y el seguimiento."
      !tracking.available->"Sensor no disponible en este dispositivo."
      !tracking.permitted->"Permiso de actividad física requerido."
      tracking.active->"Seguimiento automático activo."
      else->"Seguimiento desactivado."
     },style=MaterialTheme.typography.bodySmall)
     if(dailySteps>maxOf(day.steps,tracking?.confirmed ?: 0))
      Text("Pasos guardados en el dispositivo",style=MaterialTheme.typography.bodySmall)
     FitTrackButton("Ver seguimiento de pasos",openSteps)
    }
    FitTrackButton("Guardar hábitos",{saveDialog=true},enabled=state.canEdit && state.dirty)
   }
  }
 }
 if(saveDialog)FitTrackDialog("Guardar hábitos","Se enviarán tus tres hábitos manuales de hoy. Los pasos se conservan.","Confirmar guardado","Cancelar",
  {saveDialog=false;if(state.canEdit)save()},{saveDialog=false})
}
private fun streakLabel(days:Int)=if(days==1)"1 día" else "$days días"
@Composable private fun HabitPanel(modifier:Modifier=Modifier,content:@Composable ColumnScope.()->Unit){
 Card(modifier.fillMaxWidth()){Column(Modifier.padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp),content=content)}
}
