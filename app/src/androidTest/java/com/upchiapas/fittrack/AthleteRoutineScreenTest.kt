package com.upchiapas.fittrack
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.*
import com.upchiapas.fittrack.features.coaching.domain.*
import com.upchiapas.fittrack.features.routines.domain.*
import com.upchiapas.fittrack.features.routines.presentation.*
import com.upchiapas.fittrack.ui.theme.FitTrackTheme
import java.time.Instant
@androidx.compose.runtime.Composable
private fun AthleteTestTheme(content:@androidx.compose.runtime.Composable ()->Unit){
 FitTrackTheme{androidx.compose.material3.Surface(color=androidx.compose.material3.MaterialTheme.colorScheme.background,content=content)}
}
class AthleteRoutineScreenTest{
 @get:Rule val rule=createComposeRule()
 private val a=PublicMember("a","Ana","ana")
 private val t=PublicMember("t","Luis","luis")
 private val r=Routine("r","link",a,t,gymDate(),"Pecho y tríceps","Pecho","Intermedio",55,RoutineStatus.PENDING,null,Instant.EPOCH,Instant.EPOCH,1,listOf(RoutineExercise("e","Press de banca",4,10,0)))
 private fun state(row:Routine=r)=AthleteRoutineState(relationship=AthleteResource(AthleteRoutinePhase.Content,CoachingRelationship("link",a,t,Instant.EPOCH,null,null,null)),today=AthleteResource(AthleteRoutinePhase.Content,listOf(row)),list=AthleteResource(AthleteRoutinePhase.Content,listOf(row)),detail=AthleteResource(AthleteRoutinePhase.Content,row),selectedId=row.id)
 @Test fun onlyDetailShowsBackAndReturnsToOrigin(){
  val detail=mutableStateOf(false)
  val today=mutableStateOf(true)
  rule.setContent{AthleteTestTheme{
   AthleteRoutineScreen(state(),today.value,"Ana",detail.value,back={detail.value=false})
  }}
  rule.onNodeWithContentDescription("Volver").assertDoesNotExist()
  rule.runOnIdle{today.value=false}
  rule.onNodeWithContentDescription("Volver").assertDoesNotExist()
  rule.runOnIdle{detail.value=true}
  rule.onNodeWithContentDescription("Volver").performClick()
  rule.onNodeWithText("Mis rutinas").assertExists()
 }
 @Test fun calendarAppliesAndClearsTheSelectedDate(){
  val date=java.time.LocalDate.of(2026,11,28)
  val selected=mutableStateOf<java.time.LocalDate?>(date)
  rule.setContent{AthleteTestTheme{
   AthleteRoutineScreen(state().copy(date=selected.value),false,"Ana",filter={selected.value=it})
  }}
  rule.onNodeWithText("28 nov 2026").performClick()
  rule.onNodeWithText("29 de noviembre de 2026",substring=true,useUnmergedTree=true).performClick()
  rule.onNodeWithText("Aplicar fecha").performClick()
  rule.runOnIdle{assertEquals(date.plusDays(1),selected.value)}
  rule.onNodeWithText("29 nov 2026").performClick()
  rule.onNodeWithText("Todas las fechas").performClick()
  rule.runOnIdle{assertNull(selected.value)}
 }
 @Test fun todayFixture(){rule.setContent{AthleteTestTheme{AthleteRoutineScreen(state(),true,"Ana")}};rule.onNodeWithText("Tu rutina del día").assertExists();saveCoachingEvidence(rule.onRoot(),"p02c-today-fixture")}
 @Test fun listFixture(){rule.setContent{AthleteTestTheme{AthleteRoutineScreen(state(),false,"Ana")}};rule.onNodeWithText("Mis rutinas").assertExists();rule.onNodeWithText("Todas las fechas",substring=true).assertExists();saveCoachingEvidence(rule.onRoot(),"p02c-list-fixture")}
 @Test fun detailConfirmAndCancel(){var calls=0;rule.setContent{AthleteTestTheme{AthleteRoutineScreen(state(),false,"Ana",true,complete={calls++})}};rule.onNodeWithText("Press de banca").assertExists();saveCoachingEvidence(rule.onRoot(),"p02c-detail-fixture");rule.onNodeWithText("Confirmar Press de banca").performScrollTo().performClick();rule.onNodeWithText("Cancelar").performClick();assertEquals(0,calls);rule.onNodeWithText("Confirmar Press de banca").performClick();rule.onNodeWithText("Confirmar").performClick();assertEquals(1,calls)}
 @Test fun cancelledHasNoMutation(){rule.setContent{AthleteTestTheme{AthleteRoutineScreen(state(r.copy(status=RoutineStatus.CANCELLED)),false,"Ana",true)}};rule.onNodeWithText("Confirmar Press de banca").assertDoesNotExist();rule.onNodeWithText("Editar").assertDoesNotExist();rule.onNodeWithText("Eliminar").assertDoesNotExist()}
 @Test fun completedIsReadOnly(){rule.setContent{AthleteTestTheme{AthleteRoutineScreen(state(r.copy(status=RoutineStatus.COMPLETED,completedAt=Instant.now())),false,"Ana",true)}};rule.onNodeWithText("Confirmar Press de banca").assertDoesNotExist()}
 @Test fun androidBackClosesDetailAndPreservesOperation(){
  val detail=androidx.compose.runtime.mutableStateOf(true)
  val s=state().copy(pendingId="r",completion=CompletionPhase.Uncertain)
  rule.setContent{AthleteTestTheme{AthleteRoutineScreen(s,false,"Ana",detail.value,back={detail.value=false})}}
  rule.waitForIdle()
  androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
  rule.waitForIdle()
  rule.onNodeWithText("Mis rutinas").assertExists()
  rule.onNodeWithText("Comprobar resultado").assertExists()
  assertFalse(detail.value)
 }
 @Test fun errorCanRetry(){var calls=0;rule.setContent{AthleteTestTheme{AthleteRoutineScreen(AthleteRoutineState(list=AthleteResource(AthleteRoutinePhase.Error,error="Sin conexión")),false,"Ana",refresh={calls++})}};rule.onNodeWithText("Reintentar").performClick();assertEquals(1,calls)}
}
