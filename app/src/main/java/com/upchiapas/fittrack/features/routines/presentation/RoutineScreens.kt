package com.upchiapas.fittrack.features.routines.presentation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
@Composable fun RoutineArea(initialAthlete:String?=null,athletes:()->Unit={},identity:()->Unit={},vm:RoutineViewModel=hiltViewModel()){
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

 fun back(){form=false;original=null;selected=null;vm.refresh()}
 BackHandler(enabled=selected!=null && !form){back()}
 if(form){
  RoutineForm(state,original,formAthlete,{form=false;vm.refresh(selected)},{vm.save(it,original)},athletes,identity,
   refresh={vm.refresh(selected)},review=vm::acknowledgeObserved,reload={reloadForm=true})
  if(reloadForm)FitTrackDialog("Descartar borrador y recargar","Se perderán los cambios sin guardar.","Recargar","Cancelar",
   {reloadForm=false;form=false;original=null;vm.refresh(selected)},{reloadForm=false})
  return
 }
 com.upchiapas.fittrack.features.coaching.presentation.RefreshContent(state.phase==RoutinePhase.Loading,{if(selected==null)vm.refresh()}){
 Column(Modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
  Text(if(selected==null)"Rutinas" else "Detalle de rutina",style=MaterialTheme.typography.headlineMedium)
  if(state.uncertain)FitTrackButton("Comprobar resultado",{vm.refresh(selected)},enabled=!state.busy)
  else com.upchiapas.fittrack.features.coaching.presentation.RefreshAction({vm.refresh(selected)},enabled=!state.busy)
  state.notice?.let{Text(it)}
  if(state.mutation==MutationPhase.Observed)FitTrackButton("He revisado el estado remoto",vm::acknowledgeObserved)
  when(state.phase){
   RoutinePhase.Initial,RoutinePhase.Loading->{CircularProgressIndicator();Text("Cargando rutinas...")}
   RoutinePhase.Unavailable->Text("La rutina ya no está disponible.")
   RoutinePhase.Error->Text("No se pudo cargar la información. Pulsa Actualizar.")
   RoutinePhase.Content->if(selected==null){
    FitTrackButton("Nueva rutina",{original=null;formAthlete=initialAthlete;form=true})
    RoutineDateFilter(date,{date=it})
    Row{TextButton({athlete=null;date=""}){Text("Quitar filtros")}}
    LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)){
     item{Text("Atleta");TextButton({athlete=null}){Text("Todos")}}
     items(state.items.map{it.athlete}.distinctBy{it.id},key={ "filter-"+it.id}){a->TextButton({athlete=a.id}){Text(a.name)}}
     val filtered=state.items.filter{(athlete==null || it.athlete.id==athlete) && (date.isEmpty() || it.scheduledDate.toString()==date)}
     if(filtered.isEmpty())item{Text(if(date.isEmpty() && athlete==null)"Aún no tienes rutinas asignadas" else "No hay resultados con estos filtros. Puedes quitar los filtros.")}
     items(filtered,key={it.id}){r->Card(onClick={selected=r.id}){Column(Modifier.padding(16.dp)){Text(r.name);Text(r.athlete.name);Text(r.scheduledDate.toString()+" · "+r.status.label());Text(r.muscleGroup+" · "+r.level);Text("${r.durationMinutes} minutos · ${r.exercises.size} ejercicios")}}}
    }
   }else{
    state.detail?.takeIf{it.id==selected}?.let{r->
     Column(Modifier.verticalScroll(rememberScrollState())){
      Text(r.name,style=MaterialTheme.typography.titleLarge);Text(r.athlete.name);Text(r.scheduledDate.toString());Text(r.status.label());Text(r.muscleGroup+" · "+r.level+" · "+r.durationMinutes+" minutos")
      if(r.status==RoutineStatus.CANCELLED)Text("Cancelada por finalización del vínculo. Se conserva como historial.")
      r.completedAt?.let{Text("Completada: "+it.atZone(ZoneId.of("America/Merida")).toLocalDateTime())}
      r.exercises.forEach{e->Card(Modifier.fillMaxWidth().padding(vertical=6.dp)){Row(Modifier.padding(16.dp),horizontalArrangement=Arrangement.spacedBy(16.dp)){
       Surface(color=MaterialTheme.colorScheme.primary,shape=MaterialTheme.shapes.large){Text("${e.position+1}",Modifier.padding(12.dp))}
       Column{Text(e.name,style=MaterialTheme.typography.titleMedium);Text("${e.sets} series × ${e.repetitions} repeticiones")}
      }}}
      if(vm.editable(r)){FitTrackButton("Editar",{original=r;form=true},enabled=!state.busy && !state.uncertain);FitTrackButton("Eliminar",{deleting=true},enabled=!state.busy && !state.uncertain)}
      if(!state.membersConfirmed)Text("Actualiza para confirmar el vínculo antes de modificar.")
      FitTrackButton("Volver",{back()})
     }
    }?:Text("Cargando información de la rutina...")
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
 OutlinedButton({open=true},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){
  Text("▦ "+if(value.isEmpty())"Todas las fechas" else LocalDate.parse(value).format(java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy",java.util.Locale.forLanguageTag("es-MX"))))
 }
 if(value.isNotEmpty())TextButton({onChange("")}){Text("Quitar fecha")}
 if(open){
  val picker=rememberDatePickerState(initialSelectedDateMillis=value.takeIf{it.isNotEmpty()}?.let{LocalDate.parse(it).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()})
  DatePickerDialog(onDismissRequest={open=false},confirmButton={TextButton({picker.selectedDateMillis?.let{onChange(pickerDate(it).toString())};open=false},enabled=picker.selectedDateMillis!=null){Text("Confirmar")}},
   dismissButton={TextButton({open=false}){Text("Cancelar")}}){DatePicker(picker)}
 }
}
data class ExerciseDraft(val name:String="",val sets:String="",val repetitions:String="")
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun RoutineForm(state:RoutineState,original:Routine?,initialAthlete:String?,back:()->Unit,save:(CreateRoutineInput)->Unit,athletes:()->Unit,identity:()->Unit,refresh:()->Unit={},review:()->Unit={},reload:()->Unit={}){
 var athlete by remember(original?.id){mutableStateOf(original?.athlete?.id?:initialAthlete.orEmpty())}
 var name by remember(original?.id){mutableStateOf(original?.name.orEmpty())}
 var group by remember(original?.id){mutableStateOf(original?.muscleGroup.orEmpty())}
 var level by remember(original?.id){mutableStateOf(original?.level.orEmpty())}
 val today=LocalDate.now(ZoneId.of("America/Merida"))
 var date by remember(original?.id){mutableStateOf(original?.scheduledDate?:today)}
 var duration by remember(original?.id){mutableStateOf(original?.durationMinutes?.toString().orEmpty())}
 var exercises by remember(original?.id){mutableStateOf(original?.exercises?.map{ExerciseDraft(it.name,it.sets.toString(),it.repetitions.toString())}?:listOf(ExerciseDraft()))}
 var touched by remember{mutableStateOf(false)}
 var changed by remember{mutableStateOf(false)}
 var leave by remember{mutableStateOf(false)}
 var picker by remember{mutableStateOf(false)}
 BackHandler{if(!state.busy){if(changed)leave=true else back()}}
 fun mark(){changed=true}
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
  Text(if(original==null)"Nueva rutina" else "Editar rutina",style=MaterialTheme.typography.headlineMedium)
  state.notice?.let{Text(it)}
  if(state.uncertain){FitTrackButton("Actualizar estado",refresh,enabled=!state.busy)}
  if(state.mutation==MutationPhase.Observed)FitTrackButton("He revisado el estado remoto",review)
  if(original!=null && state.mutation==MutationPhase.BusinessError)FitTrackButton("Descartar borrador y recargar",reload)
  if(state.membersPhase==RoutinePhase.Loading) {CircularProgressIndicator();Text("Consultando atletas...")}
  else if(!state.membersConfirmed){Text("No se pudieron confirmar los atletas vinculados. Regresa y actualiza.")}
  else if(state.relationships.isEmpty()){Text("Necesitas un vínculo activo antes de asignar una rutina. Los atletas eligen entrenador directamente desde el catálogo.");FitTrackButton("Mis atletas",athletes);FitTrackButton("Mi identificación",identity)}
  if(original!=null)Text("Atleta: "+original.athlete.name)
  else {
   var expanded by remember{mutableStateOf(false)}
   Box{
    OutlinedButton({expanded=true},modifier=Modifier.fillMaxWidth().heightIn(min=56.dp),enabled=!state.busy){
     Text(state.relationships.firstOrNull{it.athlete.id==athlete}?.athlete?.name?:"Seleccionar atleta")
    }
    DropdownMenu(expanded,{expanded=false}){state.relationships.forEach{link->
     DropdownMenuItem(text={Text(link.athlete.name+" · @"+link.athlete.username)},onClick={athlete=link.athlete.id;expanded=false;mark()})
    }}
   }
   Text("Solo atletas con vínculo activo.",style=MaterialTheme.typography.bodySmall)
  }
  FitTrackButton("Fecha de entrenamiento: "+date,{picker=true})
  fun error(value:String,max:Int)=touched && value.trim().length !in 1..max
  OutlinedTextField(name,{name=it;mark()},label={Text("Nombre de rutina")},isError=error(name,100),supportingText={if(error(name,100))Text("Escribe entre 1 y 100 caracteres.")})
  OutlinedTextField(group,{group=it;mark()},label={Text("Grupo muscular")},isError=error(group,100),supportingText={if(error(group,100))Text("Escribe entre 1 y 100 caracteres.")})
  var levelExpanded by remember { mutableStateOf(false) }
  ExposedDropdownMenuBox(expanded=levelExpanded,onExpandedChange={if(!state.busy)levelExpanded=it}) {
   OutlinedTextField(value=level,onValueChange={},readOnly=true,label={Text("Nivel de dificultad")},
    trailingIcon={ExposedDropdownMenuDefaults.TrailingIcon(levelExpanded)},
    modifier=Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled = !state.busy).fillMaxWidth(),
    isError=touched && RoutineDifficulty.entries.none{it.label==level},
    supportingText={if(touched && level.isBlank())Text("Selecciona un nivel.")})
   ExposedDropdownMenu(expanded=levelExpanded,onDismissRequest={levelExpanded=false}) {
    RoutineDifficulty.entries.forEach { difficulty ->
     DropdownMenuItem(text={Text(difficulty.label)},onClick={level=difficulty.label;levelExpanded=false;mark()})
    }
   }
  }
  OutlinedTextField(duration,{duration=it;mark()},label={Text("Duración en minutos")},isError=touched && duration.toIntOrNull() !in 1..1440,supportingText={if(touched)Text("De 1 a 1440 minutos.")})
  exercises.forEachIndexed{index,e->
   Card(Modifier.fillMaxWidth()){Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
   Text("Ejercicio ${index+1}",style=MaterialTheme.typography.titleMedium,color=MaterialTheme.colorScheme.primary)
   fun edit(next:ExerciseDraft){exercises=exercises.toMutableList().apply{set(index,next)};mark()}
   OutlinedTextField(e.name,{edit(e.copy(name=it))},label={Text("Nombre del ejercicio")},isError=error(e.name,100))
   OutlinedTextField(e.sets,{edit(e.copy(sets=it))},label={Text("Series")},isError=touched && e.sets.toIntOrNull() !in 1..100,supportingText={if(touched)Text("De 1 a 100 series.")})
   OutlinedTextField(e.repetitions,{edit(e.copy(repetitions=it))},label={Text("Repeticiones")},isError=touched && e.repetitions.toIntOrNull() !in 1..1000,supportingText={if(touched)Text("De 1 a 1000 repeticiones.")})
   Row{
    TextButton({exercises=exercises.toMutableList().apply{add(index-1,removeAt(index))};mark()},enabled=index>0){Text("Subir")}
    TextButton({exercises=exercises.toMutableList().apply{add(index+1,removeAt(index))};mark()},enabled=index<exercises.lastIndex){Text("Bajar")}
    TextButton({exercises=exercises.filterIndexed{i,_->i!=index};mark()},enabled=exercises.size>1){Text("Quitar")}
   }
  } }
  }
  FitTrackButton("Agregar ejercicio",{exercises=exercises+ExerciseDraft();mark()},enabled=exercises.size<100)
  FitTrackButton("Guardar",{
   touched=true
   val input=CreateRoutineInput(athlete,date,name,group,level,duration.toIntOrNull()?:0,exercises.mapIndexed{i,e->ExerciseInput(e.name,e.sets.toIntOrNull()?:0,e.repetitions.toIntOrNull()?:0,i)})
   if(date>=today && runCatching{validateRoutine(name,group,level,input.durationMinutes,input.exercises)}.isSuccess)save(input)
  },enabled=!state.busy && !state.uncertain && state.membersConfirmed && state.relationships.any{it.athlete.id==athlete && (original==null || it.id==original.relationshipId)})
  FitTrackButton("Volver",{if(changed)leave=true else back()},enabled=!state.busy)
 }
 if(leave && !state.busy)FitTrackDialog("Descartar cambios","Se perderán los cambios sin guardar.","Descartar","Seguir editando",{leave=false;back()},{leave=false})
 if(picker){
  val dp=rememberDatePickerState(initialSelectedDateMillis=date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
  DatePickerDialog(onDismissRequest={picker=false},confirmButton={TextButton({dp.selectedDateMillis?.let{val selected=Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate();if(selected>=today){date=selected;mark();picker=false}}}){Text("Seleccionar")}},dismissButton={TextButton({picker=false}){Text("Cancelar")}}){DatePicker(dp)}
 }
}
