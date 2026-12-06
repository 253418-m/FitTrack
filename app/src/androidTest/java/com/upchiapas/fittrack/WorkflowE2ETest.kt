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
 private fun fields(label:String)=rule.onAllNodes((hasText(label) or hasContentDescription(label)) and hasSetTextAction())
 private fun field(label:String,value:String){fields(label).onLast().performScrollTo().performTextReplacement(value)}
 private fun clickIcon(label:String){rule.onNode(hasContentDescription(label) and hasClickAction()).performClick()}
 private fun login(data:JSONObject,role:String){
  waitText("Iniciar sesión");field("Correo electrónico",data.getJSONObject(role).getString("email"));field("Contraseña",data.getString("password"));click("Iniciar sesión")
  waitText(if(role=="athlete")"Hoy" else "Nueva rutina")
 }
 private fun logout(){clickIcon("Configuración");click("Cerrar sesión");rule.onAllNodesWithText("Cerrar sesión").onLast().performClick();waitText("Iniciar sesión")}
 @Test fun authenticatedCoachingRoutineAndReview(){
  val args=InstrumentationRegistry.getArguments()
  Assume.assumeTrue("Requires isolated QA owner",args.getString("p02d")=="true")
  val automation=InstrumentationRegistry.getInstrumentation().uiAutomation
  val input=automation.executeShellCommand("cat /data/local/tmp/fittrack-p02d.json")
  val data=input.use{android.os.ParcelFileDescriptor.AutoCloseInputStream(it).use{stream->JSONObject(String(stream.readBytes()))}}
  login(data,"athlete")
  waitText("4 de 4 hábitos completados · 100%")
  rule.onNodeWithText("Rutina asignada").assertDoesNotExist()
  saveCoachingEvidence(rule.onRoot(),"p10b1-hoy-sin-rutina-100")
  click("Entrenador")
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
  val trainerHandle="@"+data.getJSONObject("trainer").getString("username")
  field("Buscar por nombre o @usuario",trainerHandle.drop(1))
  waitText(trainerHandle);click(trainerHandle)
  assertCoachingTab();waitText("Opiniones de atletas")
  clickIcon("Volver");waitText("Catálogo de entrenadores");assertCoachingTab()
  click(trainerHandle);click("Elegir entrenador");click("Confirmar")
  waitText("Vínculo activo")
  click("Hoy")
  waitText("4 de 4 hábitos completados · 100%")
  rule.onNodeWithText("Rutina asignada").assertDoesNotExist()
  logout()
  login(data,"trainer");click("Atletas");waitText(data.getJSONObject("athlete").getString("name"))
  click("Rutinas");click("Nueva rutina");click("Seleccionar atleta")
  click(data.getJSONObject("athlete").getString("name")+" · @"+data.getJSONObject("athlete").getString("username"))
  field("Nombre de rutina","QA Rutina de integracion");field("Grupo muscular","Pierna")
  click("Nivel de dificultad");click("Intermedio");field("Duración en minutos","45")
  field("Nombre del ejercicio","Sentadillas");field("Series","3");field("Repeticiones","12")
  click("Agregar ejercicio");field("Nombre del ejercicio","Zancadas");field("Series","3");field("Repeticiones","10")
  fields("Nombre del ejercicio").onFirst().assertTextContains("Sentadillas")
  fields("Nombre del ejercicio").onLast().assertTextContains("Zancadas")
  fields("Series").onFirst().assertTextContains("3")
  fields("Series").onLast().assertTextContains("3")
  fields("Repeticiones").onFirst().assertTextContains("12")
  fields("Repeticiones").onLast().assertTextContains("10")
  rule.onNodeWithText("Guardar").assertIsEnabled()
  click("Guardar");waitText("Detalle de rutina");clickIcon("Volver");logout()
  login(data,"athlete")
  waitText("4 de 5 tareas completadas · 80%")
  waitText("0 de 2 ejercicios confirmados")
  saveCoachingEvidence(rule.onRoot(),"p10b1-hoy-pendiente")
  click("QA Rutina de integracion")
  click("Confirmar Sentadillas");click("Confirmar");waitText("Ejercicio confirmado")
  clickIcon("Volver")
  waitText("1 de 2 ejercicios confirmados")
  waitText("4 de 5 tareas completadas · 80%")
  saveCoachingEvidence(rule.onRoot(),"p10b1-hoy-parcial")
  click("QA Rutina de integracion")
  click("Confirmar Zancadas");click("Confirmar");waitText("Completada")
  saveCoachingEvidence(rule.onRoot(),"p02d-real-completed")
  clickIcon("Volver")
  waitText("5 de 5 tareas completadas · 100%")
  waitText("2 de 2 ejercicios confirmados")
  saveCoachingEvidence(rule.onRoot(),"p10b1-hoy-completada-100")
  click("QA Rutina de integracion")
  waitText("Detalle de rutina")
  InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
  waitText("5 de 5 tareas completadas · 100%")
  click("Entrenador");click("Valorar entrenador");click("Escribir opinión");waitText("Selecciona tu valoración")
  rule.onNodeWithContentDescription("4 de 5 estrellas").performScrollTo().performClick()
  field("Comentario opcional","Opinion QA de integracion");click("Publicar opinión");waitText("Editar opinión");waitText("Opinion QA de integracion")
  saveCoachingEvidence(rule.onRoot(),"p02d-real-review")
  clickIcon("Volver");click("Hoy");logout()
  login(data,"trainer");click("Rutinas");click("QA Rutina de integracion");waitText("Completada")
  click("Opiniones");waitText("Opinion QA de integracion")
  saveCoachingEvidence(rule.onRoot(),"p02d-real-received-review")
  logout()
 }
}
