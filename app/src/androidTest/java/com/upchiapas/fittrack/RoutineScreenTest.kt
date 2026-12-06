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
 @Test fun completedRoutineShowsFriendlyDateAndTime(){
  val completed=twoExercises().copy(status=RoutineStatus.COMPLETED,completedAt=Instant.parse("2026-11-30T18:24:00-06:00"))
  val state=AthleteRoutineState(access=RoutineAccess.Online,
   relationship=AthleteResource(AthleteRoutinePhase.Content,link),
   detail=AthleteResource(AthleteRoutinePhase.Content,completed),selectedId=completed.id)
  rule.setContent{FitTrackTheme{androidx.compose.material3.Surface{AthleteRoutineScreen(state,false,"Ana",detail=true)}}}
  rule.onNodeWithText("Completada el 30 nov 2026 a las 18:24").assertExists()
  rule.onNodeWithText("Cumplimiento confirmado",substring=true).assertDoesNotExist()
 }

 @Test fun noAthletesCannotSave(){
  rule.setContent{FitTrackTheme{RoutineForm(RoutineState(phase=RoutinePhase.Content,membersConfirmed=true),null,null,{}, {},{}, {})}}
  rule.onNodeWithText("Necesitas un vínculo activo antes de asignar una rutina.",substring=true).assertExists()
  rule.onNodeWithText("Guardar").performScrollTo().assertIsNotEnabled()
  rule.onNodeWithText("Ver solicitudes").assertDoesNotExist()
 }
 @Test fun historicalTrainerRoutineKeepsExercisesWithoutWriteActions(){
  val routine=twoExercises().copy(status=RoutineStatus.CANCELLED)
  rule.setContent{FitTrackTheme{TrainerRoutineDetail(routine,false,true,false,
   {error("No debe permitir edición")},{error("No debe permitir eliminación")})}}
  rule.onNodeWithText("Sentadilla").assertExists()
  rule.onNodeWithText("Rutina cancelada").assertExists()
  rule.onNodeWithText("Editar rutina").assertDoesNotExist()
  rule.onNodeWithText("Eliminar").assertDoesNotExist()
 }
 private fun twoExercises()=Routine("routine","link",a,t,LocalDate.now(ZoneId.of("America/Merida")),
  "Pierna","Pierna","Intermedio",1440,RoutineStatus.PENDING,null,Instant.EPOCH,Instant.EPOCH,1,
  listOf(RoutineExercise("e1","Sentadilla",1,1000,0),RoutineExercise("e2","Zancada",5,9,1)))

 @Test fun validSaveClearsFocusAndPreservesBothExercises(){
  val routine=twoExercises()
  var sent:CreateRoutineInput?=null
  var writes=0
  val state=androidx.compose.runtime.mutableStateOf(RoutineState(membersConfirmed=true,relationships=listOf(link)))
  rule.setContent{FitTrackTheme{RoutineForm(state.value,routine,null,{},
   {sent=it;writes++;state.value=state.value.copy(busy=true)}, {}, {})}}
  val reps=rule.onAllNodes(hasText("Repeticiones") and hasSetTextAction())[1]
  reps.performScrollTo().performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.RequestFocus) { it() }
  reps.assertIsFocused()
  rule.onNodeWithText("Guardar").performScrollTo().assertIsDisplayed().performClick()
  rule.onNodeWithText("Guardando…").assertIsNotEnabled()
  reps.assertIsNotFocused()
  rule.onNodeWithText("De 1 a 1000 repeticiones.").assertDoesNotExist()
  rule.runOnIdle{
   org.junit.Assert.assertEquals(1,writes)
   val input=checkNotNull(sent)
   org.junit.Assert.assertEquals(routine.scheduledDate,input.scheduledDate)
   org.junit.Assert.assertEquals(ExerciseInput("Zancada",5,9,1),input.exercises[1])
  }
  saveCoachingEvidence(rule.onRoot(),"p05b6-form-valid-save")
 }

 @Test fun onlyInvalidRepetitionsReceiveFocusAfterSave(){
  val routine=twoExercises()
  rule.setContent{FitTrackTheme{RoutineForm(RoutineState(membersConfirmed=true,relationships=listOf(link)),
   routine,null,{}, {error("Invalid form sent a write")}, {}, {})}}
  val series=rule.onAllNodes(hasText("Series") and hasSetTextAction())[1]
  val reps=rule.onAllNodes(hasText("Repeticiones") and hasSetTextAction())[1]
  reps.performScrollTo().performTextReplacement("1001")
  series.performClick().assertIsFocused()
  rule.onNodeWithText("Guardar").performScrollTo().performClick()
  reps.assertIsFocused()
  series.assertIsNotFocused()
  rule.onNodeWithText("De 1 a 1000 repeticiones.").assertExists()
  rule.onNodeWithText("De 1 a 100 series.").assertDoesNotExist()
  saveCoachingEvidence(rule.onRoot(),"p05b6-form-invalid-repetitions")
 }

 @Test fun dateOrAthleteChangeClearsConflictWithoutDiscardingDraft(){
  val today=LocalDate.now(ZoneId.of("America/Merida"))
  val another=link.copy(id="link2",athlete=PublicMember("b","Beatriz","bea"))
  val notice="Fecha ocupada"
  val state=androidx.compose.runtime.mutableStateOf(RoutineState(membersConfirmed=true,relationships=listOf(link,another),
   notice=notice,dateConflict=RoutineDateConflict(a.id,today),mutation=MutationPhase.BusinessError))
  rule.setContent{FitTrackTheme{RoutineForm(state.value,null,a.id,{}, {error("Unexpected write")}, {}, {},
   clearDateConflict={state.value=state.value.copy(notice=null,dateConflict=null,mutation=MutationPhase.Idle)})}}
  val draft=rule.onNode(hasContentDescription("Nombre de rutina") and hasSetTextAction())
  draft.performScrollTo().performTextInput("Borrador")
  rule.onNodeWithText(notice).assertExists()
  rule.onNodeWithText("Ana").performScrollTo().performClick()
  rule.onNodeWithText("Beatriz",substring=true).performClick()
  rule.onNodeWithText(notice).assertDoesNotExist()
  draft.assertTextContains("Borrador")
  rule.runOnIdle{state.value=state.value.copy(notice=notice,dateConflict=RoutineDateConflict("b",today))}
  rule.onNodeWithText(notice).assertExists()
  rule.onNodeWithText("Fecha de entrenamiento: $today").performScrollTo().performClick()
  val next=today.plusDays(1)
  if(next.month!=today.month){rule.onNodeWithContentDescription("Cambiar al mes siguiente").performClick()}
  val aria=next.format(java.time.format.DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM 'de' yyyy",java.util.Locale.forLanguageTag("es-MX")))
  rule.onNodeWithText(aria,ignoreCase=true,useUnmergedTree=true).performClick()
  rule.onNodeWithText("Seleccionar").performClick()
  rule.onNodeWithText("Fecha de entrenamiento: $next").assertExists()
  rule.onNodeWithText(notice).assertDoesNotExist()
  draft.assertTextContains("Borrador")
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
