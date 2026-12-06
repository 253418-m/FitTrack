package com.upchiapas.fittrack

import androidx.compose.ui.test.*
import com.upchiapas.fittrack.features.auth.presentation.message
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import androidx.room.Room
import com.upchiapas.fittrack.core.database.RoutineDatabase
import com.upchiapas.fittrack.features.auth.presentation.RootViewModel
import com.upchiapas.fittrack.features.auth.domain.SessionState
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.*
import org.junit.Assert.*

/** Enabled only by the isolated QA supervisor; no mock HTTP or in-memory Room. */
class OfflineWorkflowE2ETest {
 @get:Rule val rule=createAndroidComposeRule<MainActivity>()
 private val instrumentation get()=InstrumentationRegistry.getInstrumentation()
 private fun enabled()=InstrumentationRegistry.getArguments().getString("p04a")=="true"
 private fun shell(command:String)=instrumentation.uiAutomation.executeShellCommand(command).use{
  android.os.ParcelFileDescriptor.AutoCloseInputStream(it).use{s->String(s.readBytes())}
 }
 @Before fun begin(){if(enabled())signOut()}
 @After fun end(){if(enabled())signOut()}
 private fun signOut(){
  lateinit var root:RootViewModel
  rule.runOnIdle{root=ViewModelProvider(rule.activity)[RootViewModel::class.java];root.signOut()}
  rule.waitUntil(30000){root.state.value is SessionState.SignedOut}
 }
 private fun waitText(text:String){try{
  rule.waitUntil(40000){rule.onAllNodesWithText(text,substring=true).fetchSemanticsNodes().isNotEmpty()}
 }catch(_:ComposeTimeoutException){
  val root=ViewModelProvider(rule.activity)[RootViewModel::class.java]
  val errors=com.upchiapas.fittrack.features.auth.domain.AuthError.entries.filter { error ->
   val label=error.message()
   rule.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty()
  }
  throw AssertionError("Waiting for QA state: "+text+"; session="+root.state.value.javaClass.simpleName+"; errors="+errors)
 }}
 private fun click(text:String){
  val matcher=hasText(text) and hasClickAction()
  rule.waitUntil(30000){rule.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()}
  val node=rule.onAllNodes(matcher).onFirst()
  runCatching{node.performScrollTo()};node.assertIsEnabled().performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick){it()}
 }
 private fun checkpoint(name:String){
  shell("touch /data/local/tmp/p04a-"+name)
  rule.waitUntil(40000){shell("stat -c %s /data/local/tmp/p04a-"+name+"-ack").trim()=="0"}
 }
 private fun refresh(){refreshByAccessibility(rule)}
 private fun login(member:JSONObject,password:String){
  waitText("Iniciar sesión")
  rule.onNodeWithText("Correo electrónico").performTextReplacement(member.getString("email"))
  rule.onNodeWithText("Contraseña").performTextReplacement(password)
  click("Iniciar sesión");waitText("Hoy");click("Rutinas")
 }
 private fun roomCount(owner:String):Int=runBlocking{
  val db=Room.databaseBuilder(instrumentation.targetContext,RoutineDatabase::class.java,"private_routines.db").build()
  try{db.routines().routines(owner).size}finally{db.close()}
 }
 @Test fun authenticatedOfflineReadRevocationAndIsolation(){
  Assume.assumeTrue("Requires isolated QA supervisor",enabled())
  val data=JSONObject(shell("cat /data/local/tmp/fittrack-p04a.json"))
  val athlete=data.getJSONObject("athlete");val other=data.getJSONObject("other")
  login(athlete,data.getString("password"));waitText("QA Rutina offline")
  assertEquals(1,roomCount(athlete.getString("id")))
  checkpoint("downloaded") // supervisor stops QA TCP server
  refresh();waitText("Tus rutinas guardadas")
  saveOfflineEvidence("p04a-real-cached")
  click("QA Rutina offline")
  waitText("Rutina guardada")
  rule.onNodeWithText("Sentadillas").performScrollTo().assertExists()
  rule.onNodeWithText("Completar rutina").assertDoesNotExist()
  saveOfflineEvidence("p04a-real-detail")
  rule.onNode(hasContentDescription("Volver") and hasClickAction()).performClick()
  checkpoint("reconnect") // supervisor restores the same test database server
  val cached=rule.onAllNodesWithText("Tus rutinas guardadas")
  refresh()
  // A reconnect can race with a request already in flight when the server was stopped.
  try { rule.waitUntil(6000){cached.fetchSemanticsNodes().isEmpty()} }
  catch (_:ComposeTimeoutException) { refresh() }
  rule.waitUntil(40000){cached.fetchSemanticsNodes().isEmpty()}
  waitText("QA Rutina offline")
  checkpoint("revoke") // authorized athlete API ends its own QA relationship
  refresh();waitText("Esta rutina ya no está disponible.")
  rule.onNodeWithText("QA Rutina offline").assertDoesNotExist()
  assertEquals(0,roomCount(athlete.getString("id")))
  saveOfflineEvidence("p04a-real-revoked")
  signOut();assertEquals(0,roomCount(athlete.getString("id")))
  login(other,data.getString("password"))
  checkpoint("other-offline")
  refresh();waitText("No hay rutinas guardadas en este dispositivo.")
  assertEquals(0,roomCount(other.getString("id")))
  rule.onNodeWithText("QA Rutina offline").assertDoesNotExist()
  saveOfflineEvidence("p04a-real-no-cache")
  signOut()
  assertEquals(0,roomCount(athlete.getString("id")))
  assertEquals(0,roomCount(other.getString("id")))
 }
}
