package com.upchiapas.fittrack.features.coaching.presentation

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.upchiapas.fittrack.features.coaching.domain.*
import com.upchiapas.fittrack.core.designsystem.components.FitTrackButton
import com.upchiapas.fittrack.core.designsystem.components.FitTrackButtonVariant
import com.upchiapas.fittrack.core.designsystem.components.FitTrackChip
import com.upchiapas.fittrack.core.designsystem.components.FitTrackChipVariant
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.flow.first

@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun RefreshContent(loading:Boolean,refresh:()->Unit,enabled:Boolean=true,content:@Composable ()->Unit){
 var requested by remember { mutableStateOf(false) }
 val currentLoading by rememberUpdatedState(loading)
 val request: () -> Unit = {
  if(enabled && !requested && !loading) {
   requested = true
   refresh()
  }
 }
 LaunchedEffect(requested) {
  if(requested) {
   withFrameNanos { }
   if(currentLoading) snapshotFlow { currentLoading }.first { !it }
   requested = false
  }
 }
 val modifier = Modifier.fillMaxSize().semantics {
  if(enabled) customActions = listOf(CustomAccessibilityAction("Actualizar información") {
   request()
   true
  })
 }
 if(enabled) {
  androidx.compose.material3.pulltorefresh.PullToRefreshBox(
   isRefreshing=requested && loading,onRefresh=request,modifier=modifier
  ){content()}
 } else Box(modifier){content()}
}
@Composable internal fun CoachingRefreshOnResume(action:()->Unit) {
 val owner=LocalLifecycleOwner.current
 val current by rememberUpdatedState(action)
 DisposableEffect(owner) {
  val observer=LifecycleEventObserver{_,event->if(event==Lifecycle.Event.ON_RESUME)current()}
  owner.lifecycle.addObserver(observer)
  onDispose{owner.lifecycle.removeObserver(observer)}
 }
}
internal fun coachingDate(value:Instant)=DateTimeFormatter.ofPattern("d MMM yyyy",Locale.forLanguageTag("es-MX")).withZone(ZoneId.of("America/Merida")).format(value)
@Composable internal fun CoachingNavigationIcon(kind:Int) {
 val color=LocalContentColor.current
 androidx.compose.foundation.Canvas(Modifier.size(24.dp)) {
  val unit=size.width/24f
  if(kind==0){
   drawLine(color,androidx.compose.ui.geometry.Offset(5*unit,12*unit),androidx.compose.ui.geometry.Offset(19*unit,12*unit),3*unit)
   for(x in listOf(3f,7f,17f,21f))drawLine(color,androidx.compose.ui.geometry.Offset(x*unit,if(x==3f||x==21f)8*unit else 5*unit),
    androidx.compose.ui.geometry.Offset(x*unit,if(x==3f||x==21f)16*unit else 19*unit),2*unit)
  }else if(kind==1){
   drawCircle(color,3.5f*unit,androidx.compose.ui.geometry.Offset(9*unit,6*unit))
   drawCircle(color,2.5f*unit,androidx.compose.ui.geometry.Offset(18*unit,8*unit))
   drawRoundRect(color,androidx.compose.ui.geometry.Offset(2*unit,12*unit),androidx.compose.ui.geometry.Size(14*unit,9*unit),androidx.compose.ui.geometry.CornerRadius(4*unit))
   drawRoundRect(color,androidx.compose.ui.geometry.Offset(16*unit,13*unit),androidx.compose.ui.geometry.Size(6*unit,8*unit),androidx.compose.ui.geometry.CornerRadius(2*unit))
  }else{
   val path=androidx.compose.ui.graphics.Path()
   for(i in 0..9){
    val angle=-Math.PI/2+i*Math.PI/5
    val radius=if(i%2==0)11f else 5f
    val x=12*unit+kotlin.math.cos(angle).toFloat()*radius*unit
    val y=12*unit+kotlin.math.sin(angle).toFloat()*radius*unit
    if(i==0)path.moveTo(x,y)else path.lineTo(x,y)
   }
   path.close();drawPath(path,color)
  }
 }
}
@Composable internal fun MemberHeading(name:String,username:String,subtitle:String?=null) {
 Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(16.dp)){
  Surface(shape=MaterialTheme.shapes.extraLarge,color=MaterialTheme.colorScheme.primaryContainer){
   Box(Modifier.size(64.dp),contentAlignment=Alignment.Center){
    Text(name.split(" ").mapNotNull{it.firstOrNull()}.take(2).joinToString(""),style=MaterialTheme.typography.headlineSmall)
   }
  }
  Column(Modifier.weight(1f)){
   Text(name,style=MaterialTheme.typography.titleLarge)
   Text("@"+username,color=MaterialTheme.colorScheme.onSurfaceVariant)
   subtitle?.let{Text(it,style=MaterialTheme.typography.bodySmall)}
  }
 }
}
@Composable internal fun CoachingCard(content:@Composable ColumnScope.()->Unit){
 Card(Modifier.fillMaxWidth()){
  Column(Modifier.padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp),content=content)
 }
}
@Composable internal fun LoadNotice(phase:LoadPhase,error:String?,loading:String="Cargando información...",retry:()->Unit){
 when(phase){
  LoadPhase.Initial,LoadPhase.Loading->{CircularProgressIndicator();Text(loading)}
  LoadPhase.Error->{Text(error?:"No se pudo cargar la información.");FitTrackButton("Reintentar",retry)}
  LoadPhase.Unavailable->Text("El recurso ya no está disponible.")
  LoadPhase.Content->Unit
 }
}
@Composable internal fun ReviewCards(feed:ReviewFeed,more:()->Unit,retry:()->Unit,athleteStyle:Boolean=false){
 LoadNotice(feed.phase,feed.error,"Cargando opiniones...",retry)
 if(feed.phase==LoadPhase.Content){
  Text(if(feed.total==1)"1 opinión" else "${feed.total} opiniones",style=MaterialTheme.typography.titleMedium)
  if(feed.items.isEmpty()){
   val empty: @Composable ColumnScope.()->Unit = {
    Text("Aún no hay opiniones")
    Text("Las valoraciones aparecerán cuando los atletas compartan su experiencia.")
   }
   if(athleteStyle)AthleteCoachingCard(empty) else CoachingCard(empty)
  }
  feed.items.forEach{r->
   val content: @Composable ColumnScope.()->Unit = {
    if(athleteStyle){
     AthleteMemberHeading(r.author.name,r.author.username)
     FitTrackChip("${r.rating} de 5 estrellas",variant=FitTrackChipVariant.Warning)
    }else{
     MemberHeading(r.author.name,r.author.username)
     Text("★".repeat(r.rating)+"☆".repeat(5-r.rating),color=MaterialTheme.colorScheme.primary,
      modifier=Modifier.semantics{contentDescription="${r.rating} de 5 estrellas"})
    }
    r.comment?.let{Text(it)}
    Text("Actualizada el "+coachingDate(r.updatedAt),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
   }
   if(athleteStyle)AthleteCoachingCard(content) else CoachingCard(content)
  }
  if(feed.moreLoading)CircularProgressIndicator()
  feed.error?.let{Text(it);FitTrackButton("Reintentar página",more)}
  if(!feed.moreLoading && feed.error==null && feed.nextOffset<feed.total){
   if(athleteStyle)FitTrackButton("Cargar más opiniones",more,Modifier.fillMaxWidth(),variant=FitTrackButtonVariant.Secondary)
   else FitTrackButton("Cargar más opiniones",more)
  }
 }
}
@Composable internal fun CapacityPanel(capacity:TrainerCapacity){
 CoachingCard{
  Text("Capacidad del entrenador",style=MaterialTheme.typography.titleMedium)
  Text("${capacity.occupied} / ${capacity.total} atletas",style=MaterialTheme.typography.headlineMedium)
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
   Text(if(capacity.occupied==1)"1 ocupado" else "${capacity.occupied} ocupados",modifier=Modifier.weight(1f))
   Text(if(capacity.available==1)"1 disponible" else "${capacity.available} disponibles",modifier=Modifier.weight(1f),textAlign=androidx.compose.ui.text.style.TextAlign.End)
  }
  LinearProgressIndicator(progress={if(capacity.total==0)0f else (capacity.occupied.toFloat()/capacity.total).coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth())
  Text(if(capacity.total==1)"1 cupo autorizado por FitTrack Gym" else "${capacity.total} cupos autorizados por FitTrack Gym",
   style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
 }
}
