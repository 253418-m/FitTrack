package com.upchiapas.fittrack

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorManager
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.upchiapas.fittrack.features.auth.domain.*
import com.upchiapas.fittrack.features.auth.presentation.RootViewModel
import com.upchiapas.fittrack.features.habits.domain.*
import com.upchiapas.fittrack.features.routines.domain.RoutineConnectivity
import com.upchiapas.fittrack.features.steps.data.StepRepositoryImpl
import com.upchiapas.fittrack.features.steps.domain.*
import com.upchiapas.fittrack.features.steps.presentation.StepViewModel
import dagger.hilt.EntryPoint
import dagger.hilt.EntryPoints
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.json.JSONObject
import org.junit.*
import org.junit.Assert.*

/** Test-only sensor substitution on the real Hilt repository; HTTP and storage remain real. */
class StepWorkflowE2ETest {
    @get:Rule val rule=createAndroidComposeRule<MainActivity>()
    private val instrumentation get()=InstrumentationRegistry.getInstrumentation()
    private val enabled get()=InstrumentationRegistry.getArguments().getString("p05a")=="true"
    private var originalSensor: StepSensor? = null
    private var repository:StepRepository?=null
    private val sensor=object:StepSensor {
        var collectors=0
        val events=MutableSharedFlow<StepReading>(extraBufferCapacity=10)
        override fun available()=true
        override fun permitted()=true
        override fun readings()=flow {
            collectors++
            try{emitAll(events)}finally{collectors--}
        }
    }
    private fun shell(command:String)=instrumentation.uiAutomation.executeShellCommand(command).use {
        android.os.ParcelFileDescriptor.AutoCloseInputStream(it).use{s->String(s.readBytes())}
    }
    private fun signOut() {
        lateinit var root:RootViewModel
        rule.runOnIdle {root=ViewModelProvider(rule.activity)[RootViewModel::class.java];root.signOut()}
        rule.waitUntil(30000){root.state.value is SessionState.SignedOut}
    }
    @Before fun begin(){if(enabled)signOut()}
    @After fun end(){if(enabled){signOut(); originalSensor?.let { old ->
        StepRepositoryImpl::class.java.getDeclaredField("sensor").apply { isAccessible=true }.set(repository,old)
    }}}
    private fun waitText(text:String){
        rule.waitUntil(40000){rule.onAllNodesWithText(text,substring=true).fetchSemanticsNodes().isNotEmpty()}
    }
    private fun click(text:String){
        val matcher=hasText(text) and hasClickAction()
        rule.waitUntil(30000){rule.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()}
        val node=rule.onAllNodes(matcher).onFirst()
        runCatching{node.performScrollTo()}
        node.assertIsEnabled().performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick){it()}
    }
    private fun toggleAutomatic() {
        rule.onNodeWithContentDescription("Seguimiento automático").performScrollTo().performClick()
    }

    private fun checkpoint(name:String){
        shell("touch /data/local/tmp/p05a-"+name)
        rule.waitUntil(40000){shell("stat -c %s /data/local/tmp/p05a-"+name+"-ack").trim()=="0"}
    }
    private fun sample(value:Long,time:Long){
        rule.runOnIdle{check(sensor.events.tryEmit(StepReading(value,time)))}
    }
    private fun awaitState(predicate:(StepState)->Boolean){
        rule.waitUntil(40000){repository?.state?.value?.let(predicate)==true}
    }
    @Test fun authenticatedFakeSensorRealE34AndReset(){
        Assume.assumeTrue("Requires isolated test PostgreSQL supervisor",enabled)
        val context=instrumentation.targetContext
        val hardware=context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        println("Emulator TYPE_STEP_COUNTER available: "+(hardware.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)!=null))
        rule.runOnIdle {
            val vm=ViewModelProvider(rule.activity)[StepViewModel::class.java]
            val start=StepViewModel::class.java.getDeclaredField("startSteps").apply { isAccessible=true }.get(vm)
            repository=StartSteps::class.java.getDeclaredField("repository").apply { isAccessible=true }.get(start) as StepRepository
            val field=StepRepositoryImpl::class.java.getDeclaredField("sensor").apply { isAccessible=true }
            originalSensor=field.get(repository) as StepSensor
            field.set(repository,sensor)
            check(vm.state.value.scope==null)
        }
        val data=JSONObject(shell("cat /data/local/tmp/fittrack-p05a.json"))
        waitText("Iniciar sesión")
        rule.onNodeWithText("Correo electrónico").performTextReplacement(data.getJSONObject("athlete").getString("email"))
        rule.onNodeWithText("Contraseña").performTextReplacement(data.getString("password"))
        click("Iniciar sesión");waitText("Aún no hay registro de hoy.")
        for(label in listOf("Beber 8 vasos de agua","Dormir 7 horas")){
            rule.onNodeWithContentDescription(label).performScrollTo().performClick()
        }
        click("Guardar hábitos");click("Confirmar guardado")
        waitText("2 de 4 hábitos confirmados · 50%")
        click("Ver seguimiento de pasos");waitText("Seguimiento de pasos")
        awaitState{it.scope!=null && it.summaryFresh}
        toggleAutomatic();awaitState{it.active && sensor.collectors==1}
        sample(10000,1);awaitState{it.observed==0}
        sample(17999,2);awaitState{it.observed==7999}
        awaitState{it.active && it.confirmed==7999}
        assertFalse(repository!!.state.value.goalConfirmed)
        assertEquals(1,sensor.collectors)
        checkpoint("7999")
        saveStepEvidence("p05a-e2e-fake-sensor-7999",rule.onRoot())
        sample(18000,4);awaitState{it.confirmed==8000 && it.goalConfirmed}
        waitText("Meta de pasos confirmada")
        checkpoint("8000")
        saveStepEvidence("p05a-e2e-fake-sensor-goal",rule.onRoot())
        sample(18120,5)
        awaitState{it.observed==8120 && it.active}
        waitText("8,120")
        awaitState{it.confirmed==8120 && it.active}
        assertEquals(1,sensor.collectors)
        checkpoint("8120")
        rule.onNodeWithContentDescription("Volver a Hoy").performClick()
        waitText("3 de 4 hábitos confirmados · 75%")
        rule.onAllNodesWithText("Hoy").onFirst().performScrollTo()
        saveStepEvidence("p05a-e2e-fake-sensor-today",rule.onRoot())
        click("Restablecer progreso de hoy");waitText("¿Restablecer registro diario?");click("Restablecer")
        waitText("Aún no hay registro de hoy.")
        waitText("0 de 4 hábitos confirmados · 0%")
        checkpoint("reset")
        click("Ver seguimiento de pasos")
        awaitState{it.scope?.resetGeneration==1 && it.summaryFresh && it.observed==0 && it.confirmed==0}
        awaitState{it.active && sensor.collectors==1}
        sample(90000,6);awaitState{it.observed==0}
        toggleAutomatic();awaitState{!it.active}
        assertEquals(0,repository!!.state.value.observed)
        saveStepEvidence("p05a-e2e-fake-sensor-after-reset",rule.onRoot())
        rule.onNodeWithContentDescription("Volver a Hoy").performClick();click("Configuración");click("Cerrar sesión")
        rule.onAllNodesWithText("Cerrar sesión").onLast().performClick()
        waitText("Iniciar sesión");awaitState{it.scope==null && it.observed==0}
        rule.waitUntil(30000){context.getSharedPreferences("private_steps",Context.MODE_PRIVATE).all.isEmpty()}
        assertEquals(0,sensor.collectors)
        checkpoint("logout")
    }
}
