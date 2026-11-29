package com.upchiapas.fittrack
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.*
import com.upchiapas.fittrack.features.routines.presentation.*
import com.upchiapas.fittrack.features.routines.domain.*
import com.upchiapas.fittrack.features.coaching.domain.*
import com.upchiapas.fittrack.ui.theme.FitTrackTheme
import java.time.*
import org.junit.Rule
import org.junit.Test

class RoutineScreenTest {
 @get:Rule val rule=createComposeRule()
 @Test fun dateFilterCancelConfirmAndClear(){
  val date=LocalDate.of(2026,11,28)
  var value=""
  rule.setContent{FitTrackTheme{val selected=androidx.compose.runtime.remember{androidx.compose.runtime.mutableStateOf("")};RoutineDateFilter(selected.value){selected.value=it;value=it}}}
  org.junit.Assert.assertEquals(date,pickerDate(date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()))
  rule.onNodeWithText("Todas las fechas",substring=true).performClick()
  rule.onNodeWithText("Cancelar").performClick()
  org.junit.Assert.assertEquals("",value)
  rule.onNodeWithText("Todas las fechas",substring=true).assertExists()
 }

 @Test fun dateFilterConfirmsCivilDateAndClears(){
  var value="2026-11-28"
  rule.setContent{FitTrackTheme{val selected=androidx.compose.runtime.remember{androidx.compose.runtime.mutableStateOf(value)};RoutineDateFilter(selected.value){selected.value=it;value=it}}}
  rule.onNodeWithText("28 nov",substring=true).performClick()
  rule.onNodeWithText("29 de noviembre de 2026",substring=true,useUnmergedTree=true).performClick()
  rule.onNodeWithText("Confirmar").performClick()
  org.junit.Assert.assertEquals("2026-11-29",value)
  rule.onNodeWithText("Quitar fecha").performClick()
  rule.onNodeWithText("Todas las fechas",substring=true).assertExists()
  org.junit.Assert.assertEquals("",value)
 }
 private val a=PublicMember("a","Ana","ana")
 private val t=PublicMember("t","Coach","coach")
 private val link=CoachingRelationship("link",a,t,Instant.EPOCH,null,null,null)
 @Test fun noAthletesCannotSave(){
  rule.setContent{FitTrackTheme{RoutineForm(RoutineState(phase=RoutinePhase.Content,membersConfirmed=true),null,null,{}, {},{}, {})}}
  rule.onNodeWithText("Necesitas un vínculo activo antes de asignar una rutina.",substring=true).assertExists()
  rule.onNodeWithText("Guardar").performScrollTo().assertIsNotEnabled()
  rule.onNodeWithText("Ver solicitudes").assertDoesNotExist()
 }
 @Test fun editingPreloadsDifficultyAndSelectorOffersApprovedValues(){
  val routine=Routine("routine","link",a,t,LocalDate.now(ZoneId.of("America/Merida")),"Pierna","Pierna","Intermedio",30,
   RoutineStatus.PENDING,null,Instant.EPOCH,Instant.EPOCH,1,listOf(RoutineExercise("e","Sentadilla",3,12,0)))
  rule.setContent{FitTrackTheme{androidx.compose.material3.Surface(color=androidx.compose.material3.MaterialTheme.colorScheme.background){RoutineForm(RoutineState(phase=RoutinePhase.Content,membersConfirmed=true,relationships=listOf(link)),
   routine,null,{}, {},{}, {})}}}
  rule.onNodeWithText("Intermedio").performScrollTo().assertExists()
  saveCoachingEvidence(rule.onRoot(),"routine-form")
  rule.onNodeWithText("Intermedio").performClick()
  rule.onNodeWithText("Principiante").assertExists()
  rule.onNodeWithText("Avanzado").performClick()
  rule.onNodeWithText("Avanzado").assertExists()
 }
}
