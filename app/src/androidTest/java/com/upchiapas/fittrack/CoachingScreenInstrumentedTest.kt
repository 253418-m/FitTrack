package com.upchiapas.fittrack
import androidx.compose.ui.test.*
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.*
import com.upchiapas.fittrack.features.coaching.presentation.*
import com.upchiapas.fittrack.features.coaching.domain.*
import com.upchiapas.fittrack.ui.theme.FitTrackTheme
import java.time.Instant
internal fun saveCoachingEvidence(node:SemanticsNodeInteraction,name:String){
 val dir=java.io.File(androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null),"r333")
 check(dir.exists() || dir.mkdirs())
 java.io.File(dir,name+".png").outputStream().use{
  node.captureToImage().asAndroidBitmap().compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)
 }
 // Keep fixture-only evidence outside app storage, which Gradle removes after instrumentation.
 val automation=androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation
 for(command in listOf("mkdir -p /data/local/tmp/fittrack-r333-evidence",
  "cp ${java.io.File(dir,name+".png").absolutePath} /data/local/tmp/fittrack-r333-evidence/$name.png")){
  automation.executeShellCommand(command).use{
   android.os.ParcelFileDescriptor.AutoCloseInputStream(it).use{stream->check(stream.readBytes().isEmpty())}
  }
 }
}

class CoachingScreenInstrumentedTest {
 @get:Rule val compose=createComposeRule()
 private val a=PublicMember("athlete","Ana","ana")
 private val t=PublicMember("trainer","Coach","coach")
 private val relation=CoachingRelationship("relationship",a,t,Instant.EPOCH,null,null,null)
 @Test fun initialDetailDoesNotClaimUnavailable(){
  compose.setContent{FitTrackTheme{TrainerScreen(TrainerState(),"Detalle del atleta",expectedAthleteId="new")}}
  compose.onNodeWithText("Cargando información del atleta...").assertExists()
  compose.onNodeWithText("El vínculo no está disponible. Puedes regresar.").assertDoesNotExist()
 }
 @Test fun loadingDifferentAthleteHidesPreviousResource(){
  compose.setContent{FitTrackTheme{TrainerScreen(TrainerState(detail=relation,detailAthleteId=a.id,detailPhase=DetailPhase.Content),"Detalle del atleta",expectedAthleteId="other")}}
  compose.onNodeWithText(a.name).assertDoesNotExist()
  compose.onNodeWithText("Cargando información del atleta...").assertExists()
 }
 @Test fun confirmedUnavailableHasExplicitMessage(){
  compose.setContent{FitTrackTheme{TrainerScreen(TrainerState(detailPhase=DetailPhase.Unavailable),"Detalle del atleta")}}
  compose.onNodeWithText("El vínculo no está disponible. Puedes regresar.").assertExists()
 }
 @Test fun transportErrorIsNotUnavailable(){
  compose.setContent{FitTrackTheme{TrainerScreen(TrainerState(detailPhase=DetailPhase.Error),"Detalle del atleta")}}
  compose.onNodeWithText("El vínculo no está disponible. Puedes regresar.").assertDoesNotExist()
  compose.onNodeWithText("Reintentar").assertIsEnabled()
 }
 @Test fun identityCopiesUsernameAndHidesUuid(){
  val id="12345678-1234-4234-8234-123456789abc"
  var clipboard:androidx.compose.ui.platform.ClipboardManager?=null
  compose.setContent{clipboard=androidx.compose.ui.platform.LocalClipboardManager.current;FitTrackTheme{
   TrainerIdentity(com.upchiapas.fittrack.features.auth.domain.User(id,"Coach","coach","qa@example.com",com.upchiapas.fittrack.features.auth.domain.Role.TRAINER),{})
  }}
  compose.onNodeWithText(id).assertDoesNotExist()
  compose.onNodeWithText("Copiar usuario").performClick()
  compose.runOnIdle{assertEquals("coach",clipboard!!.getText()!!.text)}
  compose.onNodeWithText("Usuario copiado.").assertExists()
 }
 @Test fun errorKeepsRetryAvailable(){
  var calls=0
  compose.setContent{FitTrackTheme{TrainerScreen(TrainerState(athletes=CoachingResource(LoadPhase.Error,error="No hay conexión")),"Mis atletas",{calls++})}}
  compose.onNodeWithText("Reintentar").performClick();compose.runOnIdle{assertEquals(1,calls)}
  compose.onNodeWithText("Aún no tienes atletas vinculados.").assertDoesNotExist()
 }
 @Test fun opinionsAreReadOnly(){
  val review=TrainerReview("r",a,t.id,4,"Buen seguimiento",Instant.EPOCH,Instant.EPOCH)
  compose.setContent{FitTrackTheme{TrainerScreen(TrainerState(reviews=ReviewFeed(LoadPhase.Content,listOf(review),1,1)),"Mis opiniones")}}
  compose.onNodeWithText("1 opinión").assertExists()
  compose.onNodeWithText("Valoración promedio:",substring=true).assertExists()
  compose.onNodeWithContentDescription("Volver").assertDoesNotExist()
  compose.onNodeWithText("Aceptar").assertDoesNotExist();compose.onNodeWithText("Editar").assertDoesNotExist()
 }
 @Test fun trainerCannotEndRelationship(){
  compose.setContent{FitTrackTheme{TrainerScreen(TrainerState(detail=relation,detailAthleteId=a.id,detailPhase=DetailPhase.Content),"Detalle del atleta")}}
  compose.onNodeWithText("Finalizar vínculo").assertDoesNotExist()
  compose.onNodeWithText("Consultar rutinas o asignar nueva").assertExists()
 }
 @Test fun navigationOffersRoutinesAthletesAndOpinions(){
  var selected=""
  compose.setContent{FitTrackTheme{TrainerNavigationBar(null,{selected="calculator"},{selected="routines"},{selected="athletes"},{selected="reviews"})}}
  compose.onNodeWithText("Rutinas").assertExists();compose.onNodeWithText("Atletas").assertExists()
  compose.onNodeWithText("Calculadora").performClick()
  compose.runOnIdle{assertEquals("calculator",selected)}
  compose.onNodeWithText("Opiniones").performClick()
  compose.runOnIdle{assertEquals("reviews",selected)}
  compose.onNodeWithText("Solicitudes").assertDoesNotExist()
 }
 @Test fun debugHealthAndOpenApiUseConfiguredDeviceTcp(){
  val context=androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
  val baseUrl=BuildConfig.API_BASE_URL
  val allowedHosts=setOf("10.0.2.2","127.0.0.1")
  val configured=java.net.URL(baseUrl)
  assertEquals("http",configured.protocol)
  assertEquals(8000,configured.port)
  assertTrue(configured.host in allowedHosts)
  if(android.os.Build.VERSION.SDK_INT>=37){
   androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand("pm grant ${context.packageName} android.permission.ACCESS_LOCAL_NETWORK").use{android.os.ParcelFileDescriptor.AutoCloseInputStream(it).use{stream->stream.readBytes()}}
   assertEquals(android.content.pm.PackageManager.PERMISSION_GRANTED,context.checkSelfPermission("android.permission.ACCESS_LOCAL_NETWORK"))
  }
  for(path in listOf("health","openapi.json")){
   val connection=java.net.URL(baseUrl+path).openConnection() as java.net.HttpURLConnection
   try{
    connection.connectTimeout=10000;connection.readTimeout=10000
    assertEquals(200,connection.responseCode)
    val body=connection.inputStream.bufferedReader().use{it.readText()}
    if(path=="openapi.json")assertTrue(body.contains("/api/v1/trainers/me/reviews"))
   }finally{connection.disconnect()}
  }
 }
 @Test fun renderedAthletesEvidence(){
  compose.setContent{FitTrackTheme{androidx.compose.material3.Surface(color=androidx.compose.material3.MaterialTheme.colorScheme.background){
   TrainerScreen(TrainerState(athletes=CoachingResource(LoadPhase.Content,listOf(relation)),capacity=CoachingResource(LoadPhase.Content,TrainerCapacity(10,1,9))),"Mis atletas")
  }}}
  compose.onNodeWithText("Ana").assertExists()
  saveCoachingEvidence(compose.onRoot(),"athletes")
 }
 @Test fun pullRefreshRequestsOneRead(){
  var calls=0
  compose.setContent{FitTrackTheme{TrainerScreen(TrainerState(athletes=CoachingResource(LoadPhase.Content,listOf(relation))),"Mis atletas",{calls++})}}
  compose.onRoot().performTouchInput{swipeDown(startY=height*0.2f,endY=height*0.85f,durationMillis=600)}
  compose.runOnIdle{assertEquals(1,calls)}
 }
 @Test fun zeroCapacityHasExplicitValues(){
  compose.setContent{FitTrackTheme{TrainerScreen(TrainerState(capacity=CoachingResource(LoadPhase.Content,TrainerCapacity(0,0,0))),"Mis atletas")}}
  compose.onNodeWithText("0 disponibles").assertExists()
  compose.onNodeWithText("0 cupos autorizados por FitTrack Gym").assertExists()
 }
}
