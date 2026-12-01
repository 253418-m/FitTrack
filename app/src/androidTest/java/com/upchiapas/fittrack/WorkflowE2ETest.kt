package com.upchiapas.fittrack
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import org.junit.*
import com.upchiapas.fittrack.features.auth.presentation.RootViewModel
import com.upchiapas.fittrack.features.auth.domain.SessionState
import androidx.lifecycle.ViewModelProvider

/** Opt-in: a PostgreSQL QA owner supplies temporary credentials; never use development accounts. */
class WorkflowE2ETest {
 @get:Rule val rule=createAndroidComposeRule<MainActivity>()
 @Before fun beginQaSession(){removeQaSession()}
 @After fun removeQaSession(){
  if(InstrumentationRegistry.getArguments().getString("p02d")=="true"){
   lateinit var root:RootViewModel
   rule.runOnIdle{root=ViewModelProvider(rule.activity)[RootViewModel::class.java];root.signOut()}
   rule.waitUntil(30000){root.state.value is SessionState.SignedOut}
  }
 }
 private fun waitText(text:String){
  try{rule.waitUntil(30000){rule.onAllNodesWithText(text,substring=true).fetchSemanticsNodes().isNotEmpty()}}
  catch(_:ComposeTimeoutException){throw AssertionError("QA waiting for: "+text)}
 }
 private fun click(text:String){
  val matcher=hasText(text) and hasClickAction()
  rule.waitUntil(30000){rule.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()}
  val node=rule.onAllNodes(matcher).onFirst()
  runCatching{node.performScrollTo()}
  node.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick){it()}
 }
 private fun field(label:String,value:String){rule.onAllNodesWithText(label).onLast().performScrollTo().performTextReplacement(value)}
 private fun login(data:JSONObject,role:String){
  waitText("Iniciar sesión");field("Correo electrónico",data.getJSONObject(role).getString("email"));field("Contraseña",data.getString("password"));click("Iniciar sesión")
  waitText(if(role=="athlete")"Hoy" else "Nueva rutina")
 }
 private fun logout(){click("Configuración");click("Cerrar sesión");rule.onAllNodesWithText("Cerrar sesión").onLast().performClick();waitText("Iniciar sesión")}
 @Test fun authenticatedCoachingRoutineAndReview(){
  val args=InstrumentationRegistry.getArguments()
  Assume.assumeTrue("Requires isolated QA owner",args.getString("p02d")=="true")
  val automation=InstrumentationRegistry.getInstrumentation().uiAutomation
  val input=automation.executeShellCommand("cat /data/local/tmp/fittrack-p02d.json")
  val data=input.use{android.os.ParcelFileDescriptor.AutoCloseInputStream(it).use{stream->JSONObject(String(stream.readBytes()))}}
  login(data,"athlete");click("Entrenador")
  fun assertCoachingTab() {
   rule.onNode(hasText("Entrenador") and hasClickAction()).assertIsSelected()
   rule.onNode(hasText("Hoy") and hasClickAction()).assertIsDisplayed()
   rule.onNode(hasText("Rutinas") and hasClickAction()).assertIsDisplayed()
  }
  assertCoachingTab()
  click("Entrenador");waitText("Mi entrenador")
  click("Rutinas");waitText("Mis rutinas")
  click("Hoy");click("Entrenador");click("Buscar entrenador")
  assertCoachingTab()
  field("Nombre o usuario",data.getJSONObject("trainer").getString("username"));waitText("Ver perfil →");click("Ver perfil →")
  assertCoachingTab();waitText("Opiniones de atletas")
  click("Volver");waitText("Catálogo de entrenadores");assertCoachingTab()
  click("Ver perfil →");click("Elegir entrenador");click("Confirmar")
  waitText("Vínculo activo")
  // Home of coaching -> authenticated athlete home.
  click("Volver");logout()
  login(data,"trainer");click("Atletas");waitText(data.getJSONObject("athlete").getString("name"))
  click("Rutinas");click("Nueva rutina");click("Seleccionar atleta")
  click(data.getJSONObject("athlete").getString("name")+" · @"+data.getJSONObject("athlete").getString("username"))
  field("Nombre de rutina","QA Rutina de integracion");field("Grupo muscular","Pierna")
  click("Nivel de dificultad");click("Intermedio");field("Duración en minutos","45")
  field("Nombre del ejercicio","Sentadillas");field("Series","3");field("Repeticiones","12")
  click("Agregar ejercicio");field("Nombre del ejercicio","Zancadas");field("Series","3");field("Repeticiones","10")
  rule.onAllNodesWithText("Nombre del ejercicio").onFirst().assertTextContains("Sentadillas")
  rule.onAllNodesWithText("Nombre del ejercicio").onLast().assertTextContains("Zancadas")
  rule.onAllNodesWithText("Series").onFirst().assertTextContains("3")
  rule.onAllNodesWithText("Series").onLast().assertTextContains("3")
  rule.onAllNodesWithText("Repeticiones").onFirst().assertTextContains("12")
  rule.onAllNodesWithText("Repeticiones").onLast().assertTextContains("10")
  rule.onNodeWithText("Guardar").assertIsEnabled()
  click("Guardar");waitText("Detalle de rutina");logout()
  login(data,"athlete");waitText("QA Rutina de integracion")
  saveCoachingEvidence(rule.onRoot(),"p02d-real-today")
  click("Rutinas");waitText("QA Rutina de integracion");click("QA Rutina de integracion")
  click("Completar rutina");click("Confirmar");waitText("Completada")
  saveCoachingEvidence(rule.onRoot(),"p02d-real-completed")
  // Leave detail through Android Back; visit active trainer and fresh eligibility.
  InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
  click("Entrenador");click("Valorar entrenador");waitText("Selecciona tu valoración")
  rule.onNodeWithContentDescription("4 de 5 estrellas").performScrollTo().performClick()
  field("Comentario opcional","Opinion QA de integracion");click("Publicar opinión");waitText("Guardar cambios")
  saveCoachingEvidence(rule.onRoot(),"p02d-real-review")
  click("Volver");click("Volver");logout()
  login(data,"trainer");click("Rutinas");click("QA Rutina de integracion");waitText("Completada")
  click("Opiniones");waitText("Opinion QA de integracion")
  saveCoachingEvidence(rule.onRoot(),"p02d-real-received-review")
  logout()
 }
}
