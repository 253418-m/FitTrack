package com.upchiapas.fittrack
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.*
import com.upchiapas.fittrack.features.coaching.presentation.*
import com.upchiapas.fittrack.features.coaching.domain.*
import com.upchiapas.fittrack.ui.theme.FitTrackTheme
import java.time.Instant

class AthleteCoachingScreenTest {
 @get:Rule val compose=createComposeRule()
 private val t=TrainerProfile("t","Coach","coach",TrainerCapacity(10,1,9),null,0)
 private val a=PublicMember("a","Ana","ana")
 private val member=PublicMember("t","Coach","coach")
 private val rel=CoachingRelationship("link",a,member,Instant.EPOCH,null,null,null)
 private fun ready(p:TrainerProfile=t)=AthleteCoachingState(current=CoachingResource(LoadPhase.Content),profileId=p.id,profile=CoachingResource(LoadPhase.Content,p))
 @Test fun activeRelationshipIsConfirmedIndependently(){
  compose.setContent{FitTrackTheme{AthleteCoachingScreen(AthleteCoachingState(current=CoachingResource(LoadPhase.Content,rel)),"Mi entrenador")}}
  compose.onNodeWithText("Vínculo activo").assertExists()
  compose.onNodeWithText("Cambiar entrenador").assertExists()
  compose.onNodeWithText("Historial de solicitudes").assertDoesNotExist()
 }
 @Test fun validLoginRemainsEnabledWithExpiredSessionMessage(){
  compose.setContent{FitTrackTheme{
   com.upchiapas.fittrack.features.auth.presentation.AuthScreen(
    com.upchiapas.fittrack.features.auth.presentation.AuthUiState(login=com.upchiapas.fittrack.features.auth.domain.LoginInput("qa@example.com","test-password")),
    false,{},{},{},{},com.upchiapas.fittrack.features.auth.domain.AuthError.Expired)
  }}
  compose.onNodeWithText("Iniciar sesión").assertIsEnabled()
 }
 @Test fun unknownStateCannotChoose(){
  compose.setContent{FitTrackTheme{AthleteCoachingScreen(ready().copy(current=CoachingResource(LoadPhase.Error,error="No hay conexión")),"Perfil del entrenador")}}
  compose.onNodeWithText("Elegir entrenador").assertDoesNotExist()
  compose.onNodeWithContentDescription("Actualizar informacion").assertIsEnabled()
 }
 @Test fun chooseRequiresConfirmation(){
  var calls=0
  compose.setContent{FitTrackTheme{AthleteCoachingScreen(ready(),"Perfil del entrenador",choose={calls++})}}
  compose.onNodeWithText("Elegir entrenador").performScrollTo().performClick()
  compose.onNodeWithText("Confirmar").performClick()
  compose.runOnIdle{assertEquals(1,calls)}
 }
 @Test fun cancelledEndDialogDoesNotMutate(){
  var calls=0
  compose.setContent{FitTrackTheme{AthleteCoachingScreen(AthleteCoachingState(current=CoachingResource(LoadPhase.Content,rel)),"Mi entrenador",finish={calls++})}}
  compose.onNodeWithText("Finalizar vínculo").performScrollTo().performClick()
  compose.onAllNodesWithText("Volver").onLast().performClick()
  compose.runOnIdle{assertEquals(0,calls)}
 }
 @Test fun fullTrainerIsReadableButNotSelectable(){
  compose.setContent{FitTrackTheme{AthleteCoachingScreen(ready(t.copy(capacity=TrainerCapacity(0,0,0))),"Perfil del entrenador")}}
  compose.onNodeWithText("Coach").assertExists()
  compose.onNodeWithText("Elegir entrenador").performScrollTo().assertIsNotEnabled()
 }
 @Test fun changingShowsBothTrainersAndConsequences(){
  compose.setContent{FitTrackTheme{AthleteCoachingScreen(ready(t.copy(id="u",name="Destino")).copy(current=CoachingResource(LoadPhase.Content,rel)),"Perfil del entrenador")}}
  compose.onNodeWithText("Cambiar entrenador").performScrollTo().performClick()
  compose.onNodeWithText("Cambiarás de Coach a Destino.",substring=true).assertExists()
 }
 @Test fun checkResultUsesDedicatedCallbackOnEveryCoachingScreen(){
  var checks=0;var reloads=0
  val title=androidx.compose.runtime.mutableStateOf("Mi entrenador")
  val state=ready().copy(pending=PendingCoachingOperation(CoachingMutationKind.Select,t.id),mutation=CoachingMutationPhase.Uncertain)
  compose.setContent{FitTrackTheme{AthleteCoachingScreen(state,title.value,refresh={reloads++},checkResult={checks++})}}
  for(screen in listOf("Mi entrenador","Catálogo de entrenadores","Perfil del entrenador")){
   compose.runOnIdle{title.value=screen}
   compose.onNodeWithText("Comprobar resultado").performScrollTo().performClick()
  }
  compose.runOnIdle{assertEquals(3,checks);assertEquals(0,reloads)}
 }
 @Test fun renderedProfileEvidence(){
  compose.setContent{FitTrackTheme{androidx.compose.material3.Surface(color=androidx.compose.material3.MaterialTheme.colorScheme.background){
   AthleteCoachingScreen(ready().copy(mine=CoachingResource(LoadPhase.Content,MyReview(null,true)),draft=ReviewDraft(t.id),reviews=ReviewFeed(LoadPhase.Content)),"Perfil del entrenador")
  }}}
  saveCoachingEvidence(compose.onRoot(),"profile-top")
  compose.onNodeWithText("Publicar opinión").performScrollTo()
  saveCoachingEvidence(compose.onRoot(),"profile-review")
 }
 @Test fun reviewHasNoSelectedRatingInitially(){
  compose.setContent{FitTrackTheme{AthleteCoachingScreen(ready().copy(mine=CoachingResource(LoadPhase.Content,MyReview(null,true)),draft=ReviewDraft(t.id)),"Perfil del entrenador")}}
  compose.onNodeWithText("Publicar opinión").performScrollTo().assertIsNotEnabled()
  compose.onNodeWithContentDescription("1 de 5 estrellas").performScrollTo().assertExists()
 }
}
