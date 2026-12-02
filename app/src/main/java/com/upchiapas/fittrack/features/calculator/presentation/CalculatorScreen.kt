package com.upchiapas.fittrack.features.calculator.presentation

import androidx.compose.foundation.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.upchiapas.fittrack.features.calculator.domain.*
import com.upchiapas.fittrack.core.designsystem.components.FitTrackButton
import java.text.NumberFormat
import java.util.Locale

private val bg=Color(0xFF141414)
private val card=Color(0xFF202020)
private val option=Color(0xFF292929)
private val pink=Color(0xFFFFB4AB)
private val border=Color(0xFF777777)
private val dim=Color(0xFFB3B3B3)
private val segments=listOf(Color(0xFF60A5FA),Color(0xFF22C55E),Color(0xFFF59E0B),Color(0xFFFF7777))

@Composable
fun CalculatorRoute(vm: CalculatorViewModel, back:()->Unit){
 val state by vm.state.collectAsStateWithLifecycle()
 CalculatorScreen(state,vm::update,back,vm::calculate)
}

@Composable
fun CalculatorScreen(state:CalculatorUiState, update:(CalculatorInput)->Unit, back:()->Unit, calculate:()->Unit = {}){
 val input=state.input
 val inputAge=input.age.toIntOrNull()
 val activityEnabled=inputAge == null || inputAge >= 3
 val evaluation=state.evaluation
 val result=evaluation.result
 val infant=result != null && result.age < 2
 val shownSegments=if(infant) segments.take(3) else segments
 val focus=LocalFocusManager.current
 val keyboard=LocalSoftwareKeyboardController.current
 val resultsRequester=remember { BringIntoViewRequester() }
 LaunchedEffect(result) { if(result!=null) resultsRequester.bringIntoView() }
 val integer=remember { NumberFormat.getIntegerInstance(Locale.forLanguageTag("es-MX")) }
 val decimal=remember { NumberFormat.getNumberInstance(Locale.forLanguageTag("es-MX")).apply { minimumFractionDigits=1; maximumFractionDigits=1 } }
 Column(Modifier.fillMaxSize().background(bg).imePadding().verticalScroll(rememberScrollState()).padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
  Row(verticalAlignment=Alignment.CenterVertically){
   IconButton(back,modifier=Modifier.sizeIn(minWidth=48.dp,minHeight=48.dp).background(card,RoundedCornerShape(12.dp))){ Icon(painterResource(com.upchiapas.fittrack.R.drawable.ic_calc_back),contentDescription="Volver",tint=pink) }
   Text("Calculadora corporal",fontWeight=FontWeight.SemiBold,fontSize=18.sp,color=Color.White)
  }
  Text("Calculadora",fontWeight=FontWeight.Bold,fontSize=28.sp,color=Color.White)
  Text("Ingresa tus datos para calcular tus resultados",fontSize=14.sp,color=dim)
  Column(Modifier.fillMaxWidth().background(card,RoundedCornerShape(16.dp)).padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
   Text("Sexo para la fórmula",color=Color.White,fontSize=18.sp,fontWeight=FontWeight.SemiBold)
   Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){ Choice("Hombre",input.sex==FormulaSex.MAN,Modifier.weight(1f)){update(input.copy(sex=FormulaSex.MAN))}; Choice("Mujer",input.sex==FormulaSex.WOMAN,Modifier.weight(1f)){update(input.copy(sex=FormulaSex.WOMAN))} }
   Text("Nivel de actividad",color=Color.White,fontSize=18.sp,fontWeight=FontWeight.SemiBold)
   val names=listOf("Sedentaria","Ligera","Moderada","Intensa")
   val levels=ActivityLevel.entries
   repeat(2){row->Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){repeat(2){col->val i=row*2+col;Choice(names[i],input.activity==levels[i],Modifier.weight(1f),activityEnabled){update(input.copy(activity=levels[i]))}}}}
   if(!activityEnabled) Text("La estimación para menores de 3 años no utiliza nivel de actividad.",fontSize=12.sp,color=dim)
   else if(inputAge != null && inputAge < 19) Text("Selecciona la categoría de actividad habitual apropiada para su edad.",fontSize=12.sp,color=dim)
   else Text(when(input.activity){ActivityLevel.SEDENTARY->"Sedentaria: poca o ninguna actividad física.";ActivityLevel.LIGHT->"Ligera: ejercicio de 1 a 2 días por semana.";ActivityLevel.MODERATE->"Moderada: ejercicio de 3 a 5 días por semana.";ActivityLevel.INTENSE->"Intensa: ejercicio de 6 a 7 días por semana."},fontSize=12.sp,color=dim)
  }
  Entry("Peso",input.weight,"kg","Ej. 50",evaluation.weightError,KeyboardType.Decimal){update(input.copy(weight=it))}
  Entry(if(inputAge != null && inputAge < 2) "Longitud recostada" else "Estatura",input.height,"cm","Ej. 170",evaluation.heightError,KeyboardType.Decimal){update(input.copy(height=it))}
  Entry("Edad",input.age,"años","Ej. 25",evaluation.ageError,KeyboardType.Number){update(input.copy(age=it))}
  if(inputAge != null && inputAge < 20) Entry("Meses cumplidos",input.months,"meses","Ej. 6",evaluation.monthsError,KeyboardType.Number){update(input.copy(months=it))}
  FitTrackButton("Calcular", { focus.clearFocus(); keyboard?.hide(); calculate() }, modifier=Modifier.fillMaxWidth())
  if(result==null) Text("Ingresa tus datos para conocer tus resultados.",fontSize=14.sp,color=dim)
  Column(Modifier.fillMaxWidth().bringIntoViewRequester(resultsRequester),verticalArrangement=Arrangement.spacedBy(10.dp)) {
  Column(Modifier.fillMaxWidth().background(card,RoundedCornerShape(16.dp)).padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
   Text(if(infant) "Peso para longitud" else "IMC",color=dim,fontSize=12.sp)
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
    Text(result?.bmi?.let{decimal.format(it)} ?: "—",fontSize=36.sp,fontWeight=FontWeight.Bold,color=Color.White)
    result?.category?.let { Text(if(infant) when(it){BmiCategory.UNDERWEIGHT->"Peso bajo para longitud";BmiCategory.NORMAL->"Peso adecuado para longitud";BmiCategory.OVERWEIGHT->"Peso alto para longitud";BmiCategory.OBESITY->"No disponible"} else when(it){BmiCategory.UNDERWEIGHT->"Bajo peso";BmiCategory.NORMAL->"Peso normal";BmiCategory.OVERWEIGHT->"Sobrepeso";BmiCategory.OBESITY->"Obesidad"},color=segments[it.ordinal],modifier=Modifier.background(segments[it.ordinal].copy(alpha=.15f),RoundedCornerShape(8.dp)).padding(8.dp),fontSize=12.sp) }
   }
   Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){shownSegments.forEach { Spacer(Modifier.weight(1f).height(7.dp).background(it,RoundedCornerShape(4.dp))) }}
   Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
    shownSegments.forEachIndexed { index, _ ->
     Box(Modifier.weight(1f).height(12.dp),contentAlignment=Alignment.Center) {
      if(result?.category?.ordinal==index) {
       val category = if(infant) when(result.category) {
        BmiCategory.UNDERWEIGHT -> "Peso bajo para longitud"
        BmiCategory.NORMAL -> "Peso adecuado para longitud"
        BmiCategory.OVERWEIGHT -> "Peso alto para longitud"
        BmiCategory.OBESITY -> "No disponible"
       } else when(result.category) {
        BmiCategory.UNDERWEIGHT -> "Bajo peso"
        BmiCategory.NORMAL -> "Peso normal"
        BmiCategory.OVERWEIGHT -> "Sobrepeso"
        BmiCategory.OBESITY -> "Obesidad"
       }
       Canvas(Modifier.size(width=10.dp,height=8.dp).semantics { contentDescription="Indicador ${if(infant) "peso para longitud" else "IMC"}: $category" }) {
        val marker=Path().apply { moveTo(size.width/2,0f); lineTo(size.width,size.height); lineTo(0f,size.height); close() }
        drawPath(marker,Color.White)
       }
      }
     }
    }
   }
   Row { (if(infant) listOf("Bajo","Adecuado","Alto") else listOf("Bajo peso","Normal","Sobrepeso","Obesidad")).forEachIndexed { index, label -> Box(Modifier.weight(1f),contentAlignment=Alignment.Center){Text(label,fontSize=11.sp,color=if(result?.category?.ordinal==index) Color.White else dim,maxLines=1)} } }
   if(infant && result.category == null) Text("No hay referencia OMS disponible para estos datos (longitud: 45 a 110 cm).",fontSize=12.sp,color=dim)
   else if(result!=null && result.age in 2..19 && result.category == null)Text("La interpretación requiere percentiles por edad y sexo; referencia no disponible.",fontSize=12.sp,color=dim)
  }
  Row(Modifier.fillMaxWidth().background(card,RoundedCornerShape(16.dp)).padding(16.dp),horizontalArrangement=Arrangement.spacedBy(12.dp)){
   Column(Modifier.weight(1f)){Text(result?.basal?.let{integer.format(it)} ?: "—",fontSize=24.sp,fontWeight=FontWeight.Bold,color=Color.White);Text("Metabolismo basal · kcal/día",fontSize=12.sp,color=dim)}
   Column(Modifier.weight(1f)){Text(result?.maintenance?.let{integer.format(it)} ?: "—",fontSize=24.sp,fontWeight=FontWeight.Bold,color=Color.White);Text(if(result != null && result.age < 19) "Energía diaria · kcal/día" else "Mantenimiento · kcal/día",fontSize=12.sp,color=dim)}
  }
  }
  if(result!=null && result.age<19)Text("Estimación para crecimiento; no es una meta de peso ni un límite de consumo. Consulta a un profesional de salud.",fontSize=12.sp,color=dim)
  if(result!=null && result.age>78)Text("Metabolismo basal estimado mediante FAO/OMS/UNU; no es una medición directa.",fontSize=12.sp,color=dim)
  Text("Resultados orientativos. No constituyen un diagnóstico médico.",fontSize=12.sp,color=dim)
  Spacer(Modifier.height(12.dp))
 }
}

@Composable private fun Choice(label:String,selected:Boolean,modifier:Modifier=Modifier,enabled:Boolean=true,click:()->Unit){
 Box(modifier.heightIn(min=48.dp).background(if(selected)bg else option,RoundedCornerShape(12.dp)).border(1.dp,if(selected)border else Color.Transparent,RoundedCornerShape(12.dp)).clickable(enabled=enabled,onClick=click),contentAlignment=Alignment.Center){Text(label,color=if(selected)pink else Color.White,fontSize=14.sp)}
}
@Composable private fun Entry(label:String,value:String,unit:String,example:String,error:Boolean,keyboard:KeyboardType,change:(String)->Unit){
 Column(verticalArrangement=Arrangement.spacedBy(4.dp)){
  Text(label,color=Color.White,fontSize=14.sp)
  OutlinedTextField(value,change,Modifier.fillMaxWidth(),singleLine=true,isError=error,keyboardOptions=KeyboardOptions(keyboardType=keyboard),placeholder={Text(example,color=dim)},trailingIcon={Text(unit,color=dim)},shape=RoundedCornerShape(12.dp),colors=OutlinedTextFieldDefaults.colors(focusedContainerColor=card,unfocusedContainerColor=card,focusedBorderColor=border,unfocusedBorderColor=border,focusedTextColor=Color.White,unfocusedTextColor=Color.White))
  if(error) Text("Ingresa un valor válido.",color=MaterialTheme.colorScheme.error,fontSize=12.sp)
 }
}