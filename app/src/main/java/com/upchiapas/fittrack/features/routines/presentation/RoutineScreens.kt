package com.upchiapas.fittrack.features.routines.presentation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import com.upchiapas.fittrack.R
import com.upchiapas.fittrack.ui.theme.FitTrackColors
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.KeyboardType
import kotlinx.coroutines.launch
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
import com.upchiapas.fittrack.core.designsystem.components.*
import com.upchiapas.fittrack.features.routines.domain.*
import java.time.*

fun RoutineStatus.label()=when(this){RoutineStatus.SCHEDULED->"Programada";RoutineStatus.PENDING->"Pendiente";RoutineStatus.COMPLETED->"Completada";RoutineStatus.MISSED->"No realizada";RoutineStatus.CANCELLED->"Cancelada"}
@Composable fun RoutineArea(initialAthlete:String?=null,athletes:()->Unit={},identity:()->Unit={},vm:RoutineViewModel=hiltViewModel(),
 trainerHeader:(@Composable ()->Unit)?=null, onBack:(()->Unit)?=null){
 val state by vm.state.collectAsStateWithLifecycle()
 var selected by remember{mutableStateOf<String?>(null)}
 var form by remember{mutableStateOf(false)}
 var formAthlete by remember{mutableStateOf(initialAthlete)}
 var reloadForm by remember{mutableStateOf(false)}
 var original by remember{mutableStateOf<Routine?>(null)}
 var athlete by remember{mutableStateOf(initialAthlete)}
 var date by remember{mutableStateOf("")}
 var deleting by remember{mutableStateOf(false)}
 val owner=LocalLifecycleOwner.current
 val activeSelected by rememberUpdatedState(selected)
 DisposableEffect(owner,vm){
  val observer=LifecycleEventObserver{_,event->if(event==Lifecycle.Event.ON_RESUME)vm.refresh(activeSelected)}
  owner.lifecycle.addObserver(observer)
  onDispose{owner.lifecycle.removeObserver(observer)}
 }
 LaunchedEffect(selected){vm.refresh(selected)}
 LaunchedEffect(state.navigationVersion){
  if(state.navigationVersion>0){form=false;original=null;selected=state.savedId}
 }
 LaunchedEffect(state.sessionVersion){form=false;original=null}

 fun back(){form=false;original=null;selected=null}
 BackHandler(enabled=selected!=null && !form){back()}
 if(form){
  RoutineForm(state,original,formAthlete,{vm.clearDateConflict();form=false;vm.refresh(selected)},{vm.save(it,original)},athletes,identity,
   refresh={vm.refresh(selected)},review=vm::acknowledgeObserved,reload={reloadForm=true},clearDateConflict=vm::clearDateConflict)
  if(reloadForm)FitTrackDialog("Descartar borrador y recargar","Se perderán los cambios sin guardar.","Recargar","Cancelar",
   {reloadForm=false;vm.clearDateConflict();form=false;original=null;vm.refresh(selected)},{reloadForm=false})
  return
 }
 key(selected) {
 com.upchiapas.fittrack.features.coaching.presentation.RefreshContent(state.refreshing || state.phase==RoutinePhase.Loading,{vm.refresh(selected)},enabled=!state.busy && !state.uncertain){
 Column(Modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
  if(selected!=null)FitTrackTopBar("Detalle de rutina",onBack=::back)
  else {
   if(onBack!=null)FitTrackTopBar("Rutinas del vínculo",onBack=onBack) else trainerHeader?.invoke()
   Text("Mis rutinas",style=MaterialTheme.typography.headlineLarge)
   Text("Asigna rutinas a tus atletas vinculados.",style=MaterialTheme.typography.bodyMedium,color=FitTrackColors.TextSecondary)
  }
  if(state.uncertain)FitTrackButton("Comprobar resultado",{vm.refresh(selected)},enabled=!state.busy)
  state.notice?.let{FitTrackPreferenceNote("Estado de la rutina",it)}
  if(state.mutation==MutationPhase.Observed)FitTrackButton("Ya revisé el estado",vm::acknowledgeObserved)
  when(state.phase){
   RoutinePhase.Initial,RoutinePhase.Loading->{CircularProgressIndicator();Text("Cargando rutinas...")}
   RoutinePhase.Unavailable->Text("La rutina ya no está disponible.")
   RoutinePhase.Error->{Text("No pudimos cargar la información.");FitTrackButton("Reintentar",{vm.refresh(selected)})}
   RoutinePhase.Content->if(selected==null){
    RoutineDateFilter(date,{date=it})
    var pickingAthlete by remember{mutableStateOf(false)}
    val athletesWithRoutines=state.items.map{it.athlete}.distinctBy{it.id}
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
     Box(Modifier.weight(1f)){
      FitTrackButton(athletesWithRoutines.firstOrNull{it.id==athlete}?.name ?: "Todos los atletas",
       {pickingAthlete=true},Modifier.fillMaxWidth(),variant=FitTrackButtonVariant.Secondary)
      DropdownMenu(pickingAthlete,{pickingAthlete=false}){
       DropdownMenuItem(text={Text("Todos los atletas")},onClick={athlete=null;pickingAthlete=false})
       athletesWithRoutines.forEach{a->
        DropdownMenuItem(text={Text(a.name)},onClick={athlete=a.id;pickingAthlete=false})
       }
      }
     }
     FitTrackButton("Nueva rutina",{vm.clearDateConflict();original=null;formAthlete=initialAthlete;form=true},Modifier.weight(1f))
    }
    if(date.isNotEmpty() || athlete!=null)TextButton({athlete=null;date=""},Modifier.heightIn(min=48.dp)){Text("Quitar filtros")}
    LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)){
     val filtered=state.items.filter{(athlete==null || it.athlete.id==athlete) && (date.isEmpty() || it.scheduledDate.toString()==date)}
     if(filtered.isEmpty())item{Text(if(date.isEmpty() && athlete==null)"Aún no tienes rutinas asignadas" else "No hay resultados con estos filtros. Puedes quitar los filtros.")}
     items(filtered,key={it.id}){r->TrainerRoutineCard(r){selected=r.id}}
    }
   }else{
    state.detail?.takeIf{it.id==selected}?.let{r->
     TrainerRoutineDetail(r,vm.editable(r),state.membersConfirmed, state.busy || state.uncertain,
      edit={vm.clearDateConflict();original=r;form=true},remove={deleting=true})
    }?:Text("Cargando información de la rutina...")
   }
  }
 }
 }
 }
 if(deleting)FitTrackDialog("Eliminar rutina","La rutina dejará de estar disponible para el atleta.","Eliminar","Cancelar",{deleting=false;state.detail?.let{vm.remove(it)}},{deleting=false},destructive=true)
}
internal fun pickerDate(millis:Long):LocalDate=Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun RoutineDateFilter(value:String,onChange:(String)->Unit){
 var open by remember{mutableStateOf(false)}
 FitTrackPreferenceCard{
  FitTrackPreferenceRow(if(value.isEmpty())"Todas las fechas" else LocalDate.parse(value).format(shortRoutineDate),
   "Fecha de entrenamiento",R.drawable.ic_settings_calendar,onClick={open=true})
 }
 if(value.isNotEmpty())TextButton({onChange("")}){Text("Quitar fecha")}
 if(open){
  val picker=rememberDatePickerState(initialSelectedDateMillis=value.takeIf{it.isNotEmpty()}?.let{LocalDate.parse(it).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()})
  DatePickerDialog(onDismissRequest={open=false},confirmButton={TextButton({picker.selectedDateMillis?.let{onChange(pickerDate(it).toString())};open=false},enabled=picker.selectedDateMillis!=null){Text("Confirmar")}},
   dismissButton={TextButton({open=false}){Text("Cancelar")}}){DatePicker(picker)}
 }
}
data class ExerciseDraft(val name:String="",val sets:String="",val repetitions:String="",val key:String=java.util.UUID.randomUUID().toString())

private class RoutineFormField {
 val focus=FocusRequester()
 val bringIntoView=BringIntoViewRequester()
 val modifier:Modifier get()=Modifier.bringIntoViewRequester(bringIntoView).focusRequester(focus)
}
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable fun RoutineForm(state:RoutineState,original:Routine?,initialAthlete:String?,back:()->Unit,save:(CreateRoutineInput)->Unit,athletes:()->Unit,identity:()->Unit,refresh:()->Unit={},review:()->Unit={},reload:()->Unit={},clearDateConflict:()->Unit={}){
 var athlete by remember(original?.id){mutableStateOf(original?.athlete?.id?:initialAthlete.orEmpty())}
 var name by remember(original?.id){mutableStateOf(original?.name.orEmpty())}
 var group by remember(original?.id){mutableStateOf(original?.muscleGroup.orEmpty())}
 var level by remember(original?.id){mutableStateOf(original?.level.orEmpty())}
 val today=LocalDate.now(ZoneId.of("America/Merida"))
 var date by remember(original?.id){mutableStateOf(original?.scheduledDate?:today)}
 var duration by remember(original?.id){mutableStateOf(original?.durationMinutes?.toString().orEmpty())}
 var exercises by remember(original?.id){mutableStateOf(original?.exercises?.map{ExerciseDraft(it.name,it.sets.toString(),it.repetitions.toString(),it.id)}?:listOf(ExerciseDraft()))}
 var touched by remember{mutableStateOf(false)}
 var changed by remember{mutableStateOf(false)}
 var leave by remember{mutableStateOf(false)}
 var picker by remember{mutableStateOf(false)}
 BackHandler{if(!state.busy){if(changed)leave=true else back()}}
 fun mark(){changed=true}
 val focus=LocalFocusManager.current
 val keyboard=LocalSoftwareKeyboardController.current
 val scope=rememberCoroutineScope()
 val fields=remember{mutableMapOf<String,RoutineFormField>()}
 fun field(id:String)=fields.getOrPut(id){RoutineFormField()}
 val validAthlete=state.relationships.any{it.athlete.id==athlete && (original==null || it.id==original.relationshipId)}
 val conflict=state.dateConflict==RoutineDateConflict(athlete,date)
 Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
  FitTrackTopBar(if(original==null)"Nueva rutina" else "Editar rutina",onBack={if(!state.busy){if(changed)leave=true else back()}})
  if(state.dateConflict==null)state.notice?.let{Text(it)}
  if(state.uncertain){FitTrackButton("Actualizar estado",refresh,enabled=!state.busy)}
  if(state.mutation==MutationPhase.Observed)FitTrackButton("Ya revisé el estado",review)
  if(original!=null && state.mutation==MutationPhase.BusinessError && state.dateConflict==null)FitTrackButton("Descartar borrador y recargar",reload)
  if(state.membersPhase==RoutinePhase.Loading) {CircularProgressIndicator();Text("Consultando atletas...")}
  else if(!state.membersConfirmed){Text("No se pudieron confirmar los atletas vinculados. Regresa y actualiza.")}
  else if(state.relationships.isEmpty()){Text("Necesitas un vínculo activo antes de asignar una rutina. Los atletas eligen entrenador directamente desde el catálogo.");FitTrackButton("Mis atletas",athletes);FitTrackButton("Mi identificación",identity)}
  if(original!=null)Text("Atleta: "+original.athlete.name)
  else {
   var expanded by remember{mutableStateOf(false)}
   Box{
    OutlinedButton({expanded=true},modifier=field("athlete").modifier.fillMaxWidth().heightIn(min=56.dp),enabled=!state.busy){
     Text(state.relationships.firstOrNull{it.athlete.id==athlete}?.athlete?.name?:"Seleccionar atleta")
    }
    DropdownMenu(expanded,{expanded=false}){state.relationships.forEach{link->
     DropdownMenuItem(text={Text(link.athlete.name+" · @"+link.athlete.username)},onClick={if(athlete!=link.athlete.id){athlete=link.athlete.id;clearDateConflict();mark()};expanded=false})
    }}
   }
   Text("Solo atletas con vínculo activo.",style=MaterialTheme.typography.bodySmall)
  }
  FitTrackButton("Fecha de entrenamiento: "+date,{picker=true},modifier=field("date").modifier.fillMaxWidth(),
   variant=FitTrackButtonVariant.Secondary,enabled=!state.busy)
  if(touched && !validAthlete)Text("Selecciona un atleta vinculado.",color=MaterialTheme.colorScheme.error)
  if(touched && date<today)Text("Selecciona la fecha de hoy o una posterior.",color=MaterialTheme.colorScheme.error)
  fun error(value:String,max:Int)=touched && value.trim().length !in 1..max
  FitTrackTextField("Nombre de rutina",name,{name=it;mark()},modifier=field("name").modifier,enabled=!state.busy,
   externalLabel=true,isError=error(name,100),supportingText=if(error(name,100))"Escribe entre 1 y 100 caracteres." else null)
  FitTrackTextField("Grupo muscular",group,{group=it;mark()},modifier=field("group").modifier,enabled=!state.busy,
   externalLabel=true,isError=error(group,100),supportingText=if(error(group,100))"Escribe entre 1 y 100 caracteres." else null)
  var levelExpanded by remember { mutableStateOf(false) }
  ExposedDropdownMenuBox(expanded=levelExpanded,onExpandedChange={if(!state.busy)levelExpanded=it}) {
   OutlinedTextField(value=level,onValueChange={},readOnly=true,label={Text("Nivel de dificultad")},
    trailingIcon={ExposedDropdownMenuDefaults.TrailingIcon(levelExpanded)},
    modifier=field("level").modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled = !state.busy).fillMaxWidth(),
    isError=touched && RoutineDifficulty.entries.none{it.label==level},
    supportingText={if(touched && level.isBlank())Text("Selecciona un nivel.")})
   ExposedDropdownMenu(expanded=levelExpanded,onDismissRequest={levelExpanded=false}) {
    RoutineDifficulty.entries.forEach { difficulty ->
     DropdownMenuItem(text={Text(difficulty.label)},onClick={level=difficulty.label;levelExpanded=false;mark()})
    }
   }
  }
  FitTrackTextField("Duración en minutos",duration,{duration=it;mark()},modifier=field("duration").modifier,
    keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),isError=touched && duration.toIntOrNull() !in 1..1440,
    supportingText=if(touched && duration.toIntOrNull() !in 1..1440)"De 1 a 1440 minutos." else null)
  Text("Ejercicios",style=MaterialTheme.typography.titleMedium)
  exercises.forEachIndexed{index,e-> key(e.key){
   FitTrackPreferenceCard{Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp)){
   Text("Ejercicio ${index+1}",style=MaterialTheme.typography.titleMedium,color=MaterialTheme.colorScheme.primary)
   fun edit(next:ExerciseDraft){exercises=exercises.toMutableList().apply{set(index,next)};mark()}
   FitTrackTextField("Nombre del ejercicio",e.name,{edit(e.copy(name=it))},modifier=field(e.key+"-name").modifier,
    isError=error(e.name,100),supportingText=if(error(e.name,100))"Escribe entre 1 y 100 caracteres." else null)
   FitTrackTextField("Series",e.sets,{edit(e.copy(sets=it))},modifier=field(e.key+"-sets").modifier,
    keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),isError=touched && e.sets.toIntOrNull() !in 1..100,
    supportingText=if(touched && e.sets.toIntOrNull() !in 1..100)"De 1 a 100 series." else null)
   FitTrackTextField("Repeticiones",e.repetitions,{edit(e.copy(repetitions=it))},modifier=field(e.key+"-reps").modifier,
    keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),isError=touched && e.repetitions.toIntOrNull() !in 1..1000,
    supportingText=if(touched && e.repetitions.toIntOrNull() !in 1..1000)"De 1 a 1000 repeticiones." else null)
   androidx.compose.foundation.layout.FlowRow{
    TextButton({exercises=exercises.toMutableList().apply{add(index-1,removeAt(index))};mark()},enabled=!state.busy && index>0){Text("Subir")}
    TextButton({exercises=exercises.toMutableList().apply{add(index+1,removeAt(index))};mark()},enabled=!state.busy && index<exercises.lastIndex){Text("Bajar")}
    TextButton({exercises=exercises.filterIndexed{i,_->i!=index};mark()},enabled=!state.busy && exercises.size>1){Text("Quitar")}
   }
  } }
  }}
  FitTrackButton("Agregar ejercicio",{exercises=exercises+ExerciseDraft();mark()},Modifier.fillMaxWidth(),
   variant=FitTrackButtonVariant.Secondary,enabled=!state.busy && exercises.size<100)
  if(conflict)state.notice?.let{Text(it,color=MaterialTheme.colorScheme.error)}
  FitTrackButton(if(state.busy)"Guardando…" else "Guardar",{
   touched=true
   val invalid=when{
    !validAthlete->"athlete"
    date<today->"date"
    name.trim().length !in 1..100->"name"
    group.trim().length !in 1..100->"group"
    RoutineDifficulty.entries.none{it.label==level}->"level"
    duration.toIntOrNull() !in 1..1440->"duration"
    else->exercises.firstNotNullOfOrNull{e->
     when{
      e.name.trim().length !in 1..100->e.key+"-name"
      e.sets.toIntOrNull() !in 1..100->e.key+"-sets"
      e.repetitions.toIntOrNull() !in 1..1000->e.key+"-reps"
      else->null
     }
    }
   }
   if(invalid!=null){
    val target=field(invalid)
    scope.launch{target.focus.requestFocus();target.bringIntoView.bringIntoView()}
   }else{
    focus.clearFocus()
    keyboard?.hide()
    val input=CreateRoutineInput(athlete,date,name,group,level,duration.toInt(),
     exercises.mapIndexed{i,e->ExerciseInput(e.name,e.sets.toInt(),e.repetitions.toInt(),i)})
    save(input)
   }
  },modifier=Modifier.fillMaxWidth(),enabled=!state.busy && !state.uncertain && state.membersConfirmed &&
   (validAthlete || original==null && state.relationships.isNotEmpty()))
 }
 if(leave && !state.busy)FitTrackDialog("Descartar cambios","Se perderán los cambios sin guardar.","Descartar","Seguir editando",{leave=false;back()},{leave=false})
 if(picker){
  val dp=rememberDatePickerState(initialSelectedDateMillis=date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
  DatePickerDialog(onDismissRequest={picker=false},confirmButton={TextButton({dp.selectedDateMillis?.let{val selected=pickerDate(it);if(selected>=today){if(date!=selected){date=selected;clearDateConflict();mark()};picker=false}}}){Text("Seleccionar")}},dismissButton={TextButton({picker=false}){Text("Cancelar")}}){DatePicker(dp)}
 }
}

@Composable
internal fun TrainerRoutineCard(routine:Routine,open:()->Unit){
 Card(onClick=open,modifier=Modifier.fillMaxWidth(),shape=MaterialTheme.shapes.large,
  colors=CardDefaults.cardColors(containerColor=FitTrackColors.Surface)){
  Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
   Row(verticalAlignment=Alignment.CenterVertically){
    Text(routine.name,Modifier.weight(1f),style=MaterialTheme.typography.titleMedium)
    Icon(painterResource(R.drawable.ic_settings_chevron),null,tint=FitTrackColors.TextSecondary)
   }
   RoutineTags(routine)
   Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
    Text(routine.scheduledDate.format(shortRoutineDate),Modifier.weight(1f),style=MaterialTheme.typography.bodySmall,color=FitTrackColors.TextSecondary)
    RoutineStatusChip(routine.status)
   }
   Text(if(routine.status==RoutineStatus.CANCELLED)"Vínculo anterior · ${routine.athlete.name}" else "Atleta: ${routine.athlete.name}",
    style=MaterialTheme.typography.bodySmall,color=FitTrackColors.TextSecondary)
  }
 }
}

@Composable
internal fun TrainerRoutineDetail(routine:Routine,editable:Boolean,membersConfirmed:Boolean,busy:Boolean,edit:()->Unit,remove:()->Unit){
 Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)){
  Text(routine.name,style=MaterialTheme.typography.headlineLarge)
  Text(routine.scheduledDate.format(shortRoutineDate),color=FitTrackColors.TextSecondary)
  RoutineTags(routine)
  Text("Atleta: ${routine.athlete.name}",color=FitTrackColors.TextSecondary)
  RoutineStatusChip(routine.status)
  if(routine.status==RoutineStatus.CANCELLED)FitTrackPreferenceNote("Rutina cancelada","El vínculo finalizó. La rutina se conserva en el historial.")
  routine.completedAt?.let{
   Text("Completada: "+it.atZone(ZoneId.of("America/Merida")).format(
    java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy 'a las' HH:mm",java.util.Locale.forLanguageTag("es-MX"))))
  }
  Text("Ejercicios",style=MaterialTheme.typography.titleMedium)
  routine.exercises.sortedBy{it.position}.forEach{exercise->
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
   }
  }
  if(editable)Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
   FitTrackButton("Editar rutina",edit,Modifier.weight(1f),variant=FitTrackButtonVariant.Secondary,enabled=!busy)
   FitTrackButton("Eliminar",remove,Modifier.weight(1f),variant=FitTrackButtonVariant.Destructive,enabled=!busy)
  }
  if(!membersConfirmed)Text("Actualiza para confirmar el vínculo antes de modificar.")
 }
}
