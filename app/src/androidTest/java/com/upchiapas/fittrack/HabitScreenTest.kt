package com.upchiapas.fittrack
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.*
import com.upchiapas.fittrack.features.habits.domain.*
import com.upchiapas.fittrack.features.habits.presentation.*
import com.upchiapas.fittrack.features.routines.domain.*
import com.upchiapas.fittrack.features.routines.presentation.*
import com.upchiapas.fittrack.features.coaching.domain.*
import com.upchiapas.fittrack.ui.theme.FitTrackTheme
import java.time.*

class HabitScreenTest {
 @get:Rule val rule=createComposeRule()
 private val date=LocalDate.of(2026,11,25)
 private fun day(exists:Boolean=false,count:Int=0)=HabitDay(exists,if(exists)"id" else null,date,HabitDraft(count>0,count>1,count>2),if(count==4)8000 else 0,count==4,
  if(exists)1 else null,0,if(exists)Instant.EPOCH else null,if(exists)Instant.EPOCH else null,count,count>=3,count*25)
 private fun ready(count:Int=0,exists:Boolean=false):HabitUiState{
  val d=day(exists,count);val monday=date.minusDays(2)
  val s=HabitSummary(date,"America/Merida",d,count,count>=3,count*25,3,4,12,21,
   (0L..6L).map{val date=monday.plusDays(it);HabitWeekDay(date,when(it){0L->HabitWeekState.PAST_NOT_REACHED;1L->HabitWeekState.PAST_REACHED;2L->if(count>=3)HabitWeekState.TODAY_REACHED else HabitWeekState.TODAY_PENDING;else->HabitWeekState.FUTURE},d.copy(date=date))},emptyList())
  return HabitUiState(summary=s,confirmed=d,draft=d.draft,summaryFresh=true)
 }
 @Composable private fun Host(content:@Composable ()->Unit){FitTrackTheme{Surface(color=MaterialTheme.colorScheme.background){Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState())){content()}}}}
 @Test fun streaksWeekAndConfirmedProgress(){
  rule.setContent{Host{HabitScreen(ready())}}
  rule.onNodeWithText("12 días").assertExists();rule.onNodeWithText("21 días").assertExists()
  rule.onAllNodes(hasContentDescription("2026-11-",substring=true)).assertCountEquals(7)
  rule.onNodeWithText("0 de 4 hábitos completados · 0%").assertExists()
 }
 @Test fun onlyThreeHabitsEditableAndStepsReadOnly(){
  rule.setContent{Host{HabitScreen(ready())}}
  rule.onAllNodes(isToggleable()).assertCountEquals(3)
  rule.onNodeWithText("Caminar 8000 pasos").performScrollTo().assert(hasClickAction().not())
  rule.onNodeWithContentDescription("Beber 8 vasos de agua").assertIsEnabled()
  rule.onNodeWithText("Entrenar 30 minutos").assertDoesNotExist()
 }
 @Test fun draftIsNotConfirmed(){
  rule.setContent{Host{HabitScreen(ready().copy(draft=HabitDraft(true,true,true)))}}
  rule.onNodeWithText("0 de 4 hábitos completados · 0%").assertExists()
  rule.onNodeWithText("Borrador sin guardar.",substring=true).performScrollTo().assertExists()
 }
 @Test fun goalAt75IsDifferentFrom100(){
  val count=mutableStateOf(3)
  rule.setContent{Host{HabitScreen(ready(count.value,true))}}
  rule.onNodeWithText("3 de 4 hábitos completados · 75%").assertExists()
  rule.runOnIdle{count.value=4}
  rule.onNodeWithText("4 de 4 hábitos completados · 100%").assertExists()
 }
 @Test fun saveRequiresConfirmationAndCancelDoesNotWrite(){
  var calls=0
  rule.setContent{Host{HabitScreen(ready().copy(draft=HabitDraft(true,true,true)),save={calls++})}}
  rule.onNodeWithText("Guardar hábitos").performScrollTo().performClick();rule.onNodeWithText("Cancelar").performClick()
  assertEquals(0,calls)
  rule.onNodeWithText("Guardar hábitos").performScrollTo().performClick();rule.onNodeWithText("Confirmar guardado").performClick()
  assertEquals(1,calls)
 }
 @Test fun sleepGoalAndNoManualReset(){
  rule.setContent{Host{HabitScreen(ready(3,true))}}
  rule.onNodeWithContentDescription("Dormir 8 horas").performScrollTo().assertExists()
  rule.onNodeWithText("Restablecer progreso de hoy").assertDoesNotExist()
  rule.onNodeWithText("¿Restablecer registro diario?").assertDoesNotExist()
 }
 @Test fun manualResetIsAbsentWithAndWithoutADailyRecord(){
  val exists=mutableStateOf(false)
  rule.setContent{Host{HabitScreen(if(exists.value)ready(3,true) else ready())}}
  for(hasRecord in listOf(false,true)){
   rule.runOnIdle{exists.value=hasRecord}
   rule.onNodeWithText("Restablecer",substring=true).assertDoesNotExist()
   rule.onNodeWithText("Guardar hábitos").assertExists()
   val progress=if(hasRecord)"3 de 4 hábitos completados · 75%" else "0 de 4 hábitos completados · 0%"
   rule.onNodeWithText(progress).assertExists()
  }
 }
 @Test fun errorKeepsDraftAndRetry(){
  var calls=0
  rule.setContent{Host{HabitScreen(ready().copy(draft=HabitDraft(true),phase=HabitPhase.SaveError,notice="Error de guardado"),save={calls++})}}
  rule.onNodeWithText("Error de guardado").performScrollTo().assertExists()
  saveHabitWindowEvidence("p03b-fixture-save-error")
  rule.onNodeWithText("Reintentar guardado").performScrollTo().performClick();rule.onNodeWithText("Confirmar guardado").performClick()
  assertEquals(1,calls)
 }
 @Test fun conflictRequiresRemoteReview(){
  var checked=0;var reviewed=false
  val s=ready().copy(phase=HabitPhase.Conflict,pending=HabitOperation("op","a",day(),HabitDraft(true),false),observed=true,notice="Progreso desactualizado")
  rule.setContent{Host{HabitScreen(s,check={checked++},acknowledge={reviewed=it})}}
  rule.onAllNodesWithText("Progreso desactualizado").onFirst().performScrollTo().assertExists()
  saveHabitWindowEvidence("p03b-fixture-conflict")
  rule.onNodeWithText("Comprobar resultado").performScrollTo().performClick();assertEquals(1,checked)
  rule.onNodeWithText("Preparar mi borrador con este estado").performScrollTo().performClick();assertTrue(reviewed)
  rule.onNodeWithContentDescription("Beber 8 vasos de agua").assertIsNotEnabled()
 }
 @Test fun loadingAndReadErrorAreNotAbsence(){
  val s=mutableStateOf(HabitUiState(loading=true))
  var retries=0
  rule.setContent{Host{HabitScreen(s.value,refresh={retries++})}}
  rule.onNodeWithText("Actualizando tus hábitos…").assertExists()
  rule.onNodeWithText("Aún no hay registro",substring=true).assertDoesNotExist()
  rule.runOnIdle{s.value=HabitUiState(readError="Error de lectura")}
  rule.onNodeWithText("Reintentar hábitos").performScrollTo().performClick();assertEquals(1,retries)
 }
 private fun routineState():AthleteRoutineState{
  val a=PublicMember("a","Ana","ana");val t=PublicMember("t","Coach","coach")
  val r=Routine("r","link",a,t,date,"Rutina autorizada","Pierna","Intermedio",45,RoutineStatus.PENDING,null,Instant.EPOCH,Instant.EPOCH,1,emptyList())
  return AthleteRoutineState(relationship=AthleteResource(AthleteRoutinePhase.Content,CoachingRelationship("link",a,t,Instant.EPOCH,null,null,null)),
   today=AthleteResource(AthleteRoutinePhase.Content,listOf(r)))
 }
 @Test fun habitErrorDoesNotHideAuthorizedRoutine(){
  rule.setContent{FitTrackTheme{AthleteRoutineScreen(routineState(),true,"Ana",habitContent={HabitScreen(HabitUiState(readError="Error de hábitos"))})}}
  rule.onNodeWithText("Rutina autorizada").performScrollTo().assertExists()
 }
 @Test fun routineErrorDoesNotHideConfirmedHabits(){
  rule.setContent{FitTrackTheme{AthleteRoutineScreen(routineState().copy(today=AthleteResource(AthleteRoutinePhase.Error,error="Rutina sin conexión")),true,"Ana",habitContent={HabitScreen(ready(3,true))})}}
  rule.onNodeWithText("3 de 4 hábitos completados · 75%").performScrollTo().assertExists()
 }
}
