package com.upchiapas.fittrack
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import androidx.lifecycle.ViewModelProvider
import com.upchiapas.fittrack.features.auth.presentation.RootViewModel
import com.upchiapas.fittrack.features.auth.domain.SessionState
import org.json.JSONObject
import org.junit.*

/** Real UI, Retrofit and PostgreSQL. Only the isolated QA supervisor enables this case. */
class HabitWorkflowE2ETest {
 @get:Rule val rule=createAndroidComposeRule<MainActivity>()
 @Before fun begin(){signOutQa()}
 @After fun end(){signOutQa()}
 private fun signOutQa(){
  if(InstrumentationRegistry.getArguments().getString("p03b")!="true")return
  lateinit var root:RootViewModel
  rule.runOnIdle{root=ViewModelProvider(rule.activity)[RootViewModel::class.java];root.signOut()}
  rule.waitUntil(30000){root.state.value is SessionState.SignedOut}
 }
 private fun waitText(text:String){try{rule.waitUntil(30000){rule.onAllNodesWithText(text,substring=true).fetchSemanticsNodes().isNotEmpty()}}catch(_:ComposeTimeoutException){throw AssertionError("QA waiting for "+text)}}
 private fun click(text:String){
  val matcher=hasText(text) and hasClickAction()
  rule.waitUntil(30000){rule.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()}
  val node=rule.onAllNodes(matcher).onFirst();runCatching{node.performScrollTo()}
  node.assertIsEnabled().performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick){it()}
 }
 private fun capture(name:String){
  rule.onAllNodesWithText("Hoy").onFirst().performScrollTo()
  saveHabitWindowEvidence(name)
 }
 @Test fun dailyHabitsRealBackendWorkflow(){
  Assume.assumeTrue("Requires isolated PostgreSQL QA owner",InstrumentationRegistry.getArguments().getString("p03b")=="true")
  val fd=InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand("cat /data/local/tmp/fittrack-p03b.json")
  val data=fd.use{android.os.ParcelFileDescriptor.AutoCloseInputStream(it).use{s->JSONObject(String(s.readBytes()))}}
  waitText("Iniciar sesión")
  rule.onNodeWithText("Correo electrónico").performTextReplacement(data.getJSONObject("athlete").getString("email"))
  rule.onNodeWithText("Contraseña").performTextReplacement(data.getString("password"))
  click("Iniciar sesión")
  waitText("Aún no hay registro de hoy.")
  capture("p03b-real-empty")
  for(label in listOf("Beber 8 vasos de agua","Dormir 7 horas","Estirar 10 minutos")){
   rule.onNodeWithContentDescription(label).performScrollTo().assertIsEnabled().performClick()
  }
  click("Guardar hábitos");click("Confirmar guardado")
  waitText("Hábitos confirmados por el servidor.")
  waitText("3 de 4 hábitos confirmados · 75%")
  capture("p03b-real-goal")
  val automation=InstrumentationRegistry.getInstrumentation().uiAutomation
  fun shell(command:String)=automation.executeShellCommand(command).use{android.os.ParcelFileDescriptor.AutoCloseInputStream(it).use{s->String(s.readBytes())}}
  shell("touch /data/local/tmp/fittrack-p03b-goal")
  rule.waitUntil(30000){shell("stat -c %s /data/local/tmp/fittrack-p03b-goal-ack").trim()=="0"}
  rule.onNodeWithContentDescription("Actualizar informacion").performScrollTo().performClick()
  rule.waitUntil(30000){rule.onAllNodesWithText("Consultando hábitos…").fetchSemanticsNodes().isEmpty()}
  waitText("3 de 4 hábitos confirmados · 75%")
  click("Restablecer progreso de hoy")
  waitText("¿Restablecer registro diario?")
  saveHabitWindowEvidence("p03b-real-reset-dialog")
  click("Restablecer")
  waitText("Registro restablecido por el servidor.")
  waitText("Aún no hay registro de hoy.")
  waitText("0 de 4 hábitos confirmados · 0%")
  capture("p03b-real-after-reset")
  click("Configuración");click("Cerrar sesión")
  rule.onAllNodesWithText("Cerrar sesión").onLast().performClick()
  waitText("Iniciar sesión")
 }
}
