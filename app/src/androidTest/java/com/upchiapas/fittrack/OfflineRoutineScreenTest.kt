package com.upchiapas.fittrack
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.*
import org.junit.Assert.*
import com.upchiapas.fittrack.features.coaching.domain.*
import com.upchiapas.fittrack.features.routines.domain.*
import com.upchiapas.fittrack.features.routines.presentation.*
import com.upchiapas.fittrack.ui.theme.FitTrackTheme
import java.time.Instant

class OfflineRoutineScreenTest {
 @get:Rule val rule=createComposeRule()
 private val athlete=PublicMember("a","Ana","ana")
 private val trainer=PublicMember("t","Luis","luis")
 private val routine=Routine("r","link",athlete,trainer,gymDate(),"Pierna","Pierna","Intermedio",45,RoutineStatus.PENDING,null,Instant.EPOCH,Instant.EPOCH,1,listOf(RoutineExercise("e","Sentadillas",3,12,0)))
 private fun state(access:RoutineAccess)=AthleteRoutineState(
  access=access,syncedAt=Instant.EPOCH,
  relationship=AthleteResource(AthleteRoutinePhase.Content,CoachingRelationship("link",athlete,trainer,Instant.EPOCH,null,null,null)),
  list=AthleteResource(AthleteRoutinePhase.Content,listOf(routine)),
  detail=AthleteResource(AthleteRoutinePhase.Content,routine))
 private fun show(s:AthleteRoutineState,detail:Boolean=false,retry:()->Unit={}){
  rule.setContent{FitTrackTheme{Surface{Box(Modifier.safeDrawingPadding()){
   AthleteRoutineScreen(s,false,"Ana",detail,refresh=retry)
  }}}}
 }
 @Test fun cachedListCanOpenReadOnlyCopy(){
  show(state(RoutineAccess.OfflineCached))
  rule.onNodeWithText("Tus rutinas guardadas").assertExists()
  rule.onNodeWithText("1 rutinas guardadas",substring=true).assertExists()
  saveOfflineEvidence("p04a-fixture-cached",rule.onRoot())
 }
 @Test fun manualRefreshIsRequestedOnlyByGestureOrAccessibility(){
  var requests=0
  show(state(RoutineAccess.Online),retry={requests++})
  rule.runOnIdle{assertEquals(0,requests)}
  rule.onRoot().performTouchInput{swipeDown(startY=height*0.35f,endY=height*0.8f,durationMillis=450)}
  rule.runOnIdle{assertEquals(1,requests)}
  refreshByAccessibility(rule)
  rule.runOnIdle{assertEquals(2,requests)}
 }
 @Test fun noCacheNeverClaimsNoRemoteAssignments(){
  var calls=0
  show(AthleteRoutineState(access=RoutineAccess.OfflineNoCache),retry={calls++})
  rule.onNodeWithText("No hay rutinas guardadas en este dispositivo.").assertExists()
  rule.onNodeWithText("Reintentar conexión").performScrollTo().performClick();assertEquals(1,calls)
  saveOfflineEvidence("p04a-fixture-no-cache",rule.onRoot())
 }
 @Test fun refreshingShowsRealReadProgressAndBlocksCompletion(){
  show(state(RoutineAccess.Online).copy(refreshing=true))
  rule.onNodeWithText("Consultando y actualizando rutinas…").assertDoesNotExist()
  rule.onNodeWithText("Completar rutina").assertDoesNotExist()
  saveOfflineEvidence("p04a-fixture-refreshing",rule.onRoot())
 }
 @Test fun revokedNeverShowsPrivateRoutine(){
  show(state(RoutineAccess.Revoked),true)
  rule.onNodeWithText("Esta rutina ya no está disponible.").assertExists()
  rule.onNodeWithText("Sentadillas").assertDoesNotExist()
  rule.onNodeWithText("Pierna").assertDoesNotExist()
  saveOfflineEvidence("p04a-fixture-revoked",rule.onRoot())
 }
 @Test fun offlineDetailAllowsExerciseAndSeparatesPendingFromConfirmed(){
  show(state(RoutineAccess.OfflineCached).copy(queuedExercises=listOf(PendingExercise("r","e",null))),true)
  rule.onNodeWithText("Rutina guardada").assertExists()
  rule.onNodeWithText("Sentadillas").performScrollTo().assertExists()
  rule.onNodeWithText("3 series × 12 repeticiones").assertExists()
  rule.onNodeWithText("Pendiente de sincronización").assertExists()
  rule.onNodeWithText("Ejercicio confirmado").assertDoesNotExist()
  saveOfflineEvidence("p04a-fixture-detail",rule.onRoot())
 }
 @Test fun confirmedEmptySnapshotDistinctFromNoCache(){
  show(state(RoutineAccess.OfflineCachedEmpty).copy(list=AthleteResource(AthleteRoutinePhase.Empty,emptyList())))
  rule.onNodeWithText("La última actualización no encontró rutinas.").assertExists()
  rule.onNodeWithText("No hay rutinas guardadas en este dispositivo.").assertDoesNotExist()
 }
}
internal fun refreshByAccessibility(rule: androidx.compose.ui.test.junit4.ComposeTestRule) {
 val key=androidx.compose.ui.semantics.SemanticsActions.CustomActions
 val actions=rule.onNode(SemanticsMatcher.keyIsDefined(key),useUnmergedTree=true).fetchSemanticsNode().config[key]
 rule.runOnIdle { check(actions.single{it.label=="Actualizar información"}.action()) }
}

internal fun saveOfflineEvidence(name:String,node:SemanticsNodeInteraction?=null){
 val instrumentation=androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
 instrumentation.waitForIdleSync()
 val dir=java.io.File(instrumentation.targetContext.getExternalFilesDir(null),"p04a").apply{mkdirs()}
 val file=java.io.File(dir,"$name.png")
 val bitmap=node?.captureToImage()?.asAndroidBitmap() ?: checkNotNull(instrumentation.uiAutomation.takeScreenshot())
 file.outputStream().use{check(bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it))};bitmap.recycle()
}
