package com.upchiapas.fittrack

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.navigation.compose.*
import com.upchiapas.fittrack.features.habits.domain.*
import com.upchiapas.fittrack.features.habits.presentation.*
import com.upchiapas.fittrack.features.steps.domain.*
import com.upchiapas.fittrack.features.steps.presentation.StepScreen
import com.upchiapas.fittrack.ui.theme.FitTrackTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

class StepScreenTest {
    @get:Rule val rule=createComposeRule()
    private fun state()=StepState(scope=StepScope("synthetic-athlete",LocalDate.of(2026,11,29),0),
        observed=5420,confirmed=5000,available=true,permitted=true,foreground=true,summaryFresh=true)
    private fun show(state:StepState,denied:Boolean=false,start:()->Unit={},stop:()->Unit={},
        permission:()->Unit={},check:()->Unit={}) {
        rule.setContent { FitTrackTheme { Surface { StepScreen(state,start=start,stop=stop,
            requestPermission=permission,checkResult=check,permissionDenied=denied) } } }
    }
    @Test fun visibleRouteUpdatesObservedStepsWithoutRefreshOrConnection() {
        val repository = object : StepRepository {
            override val state = kotlinx.coroutines.flow.MutableStateFlow(
                state().copy(active = true, automatic = true, connected = false)
            )
            var refreshes = 0
            override suspend fun refresh() { refreshes++ }
            override suspend fun start() = Unit
            override suspend fun stop(sync: Boolean) = Unit
            override suspend fun synchronize(explicitRetry: Boolean) = Unit
            override suspend fun reconcile() = Unit
        }
        lateinit var vm: com.upchiapas.fittrack.features.steps.presentation.StepViewModel
        rule.runOnUiThread {
            vm = com.upchiapas.fittrack.features.steps.presentation.StepViewModel(
                ObserveSteps(repository), RefreshSteps(repository), StartSteps(repository),
                StopSteps(repository), SynchronizeSteps(repository), ReconcileSteps(repository)
            )
        }
        rule.setContent {
            FitTrackTheme {
                com.upchiapas.fittrack.features.steps.presentation.StepRoute(vm, "synthetic-athlete") {}
            }
        }
        rule.onNodeWithText("5,420").assertExists()
        val initialRefreshes = rule.runOnIdle { repository.refreshes }
        rule.runOnIdle {
            repository.state.value = repository.state.value.copy(observed = 5450, phase = StepPhase.Sending)
        }
        rule.onNodeWithText("5,450").assertExists()
        rule.onNodeWithText("Sincronizando pasos…").assertExists()
        rule.onNodeWithText("Sin conexión").assertExists()
        rule.runOnIdle { assertEquals(initialRefreshes, repository.refreshes) }
    }
    @Test fun activeShowsOnlyDailyCountAndStopAction() {
        var calls=0
        show(state().copy(active=true,phase=StepPhase.Tracking),stop={calls++})
        rule.onNodeWithText("Seguimiento activo").assertExists()
        rule.onNodeWithText("Pasos de hoy").assertExists()
        rule.onNodeWithText("5,420").assertExists()
        rule.onNodeWithText("Meta: 8,000 pasos").assertExists()
        rule.onNodeWithText("Confirmados por el servidor").assertDoesNotExist()
        rule.onNodeWithText("Pendientes de sincronizar").assertDoesNotExist()
        rule.onNodeWithText("5,000").assertDoesNotExist()
        rule.onNodeWithText("420").assertDoesNotExist()
        rule.onNodeWithText("Confirmación remota").assertDoesNotExist()
        rule.onNodeWithContentDescription("Seguimiento automático").performScrollTo().performClick()
        assertEquals(1,calls)
        rule.onNodeWithText("Iniciar seguimiento").assertDoesNotExist()
        rule.onNodeWithText("Seguimiento de pasos").performScrollTo()
        saveCoachingEvidence(rule.onRoot(), "v01d-steps-active")
    }
    @Test fun stoppedAllowsExplicitStart() {
        var calls=0;show(state(),start={calls++})
        rule.onNodeWithText("Seguimiento desactivado").assertExists()
        rule.onNodeWithContentDescription("Seguimiento automático").performScrollTo().assertIsEnabled().performClick()
        assertEquals(1,calls)
        rule.onNodeWithText("Seguimiento de pasos").performScrollTo()
        saveStepEvidence("p05a-fixture-stopped",rule.onRoot())
    }
    @Test fun partialProgressIsAccessible() {
        show(state())
        rule.onNodeWithTag("steps-progress").assert(SemanticsMatcher.expectValue(
            SemanticsProperties.ProgressBarRangeInfo,ProgressBarRangeInfo(5420/8000f,0f..1f)))
        rule.onNodeWithText("2,580 pasos restantes").assertExists()
        rule.onNodeWithText("Pasos guardados en el dispositivo").assertDoesNotExist()
        saveStepEvidence("p05a-5-2-synthetic-5420",rule.onRoot())
        rule.onNodeWithText("Seguimiento de pasos").performScrollTo()
        rule.waitForIdle()
        saveStepEvidence("p05a-fixture-partial",rule.onRoot())
    }
    @Test fun emptyDayKeepsTheTrackVisible() {
        show(state().copy(observed=0,confirmed=0))
        rule.onNode(hasText("0") and hasAnyAncestor(hasTestTag("observed-steps"))).assertExists()
        rule.onNodeWithText("8,000 pasos restantes").assertExists()
        rule.onNodeWithTag("steps-progress").assert(SemanticsMatcher.expectValue(
            SemanticsProperties.ProgressBarRangeInfo,ProgressBarRangeInfo(0f,0f..1f)))
        saveStepEvidence("p05a-5-2-synthetic-0",rule.onRoot())
    }

    @Test fun confirmedNinetyShowsTheDailyTotalOffline() {
        show(state().copy(observed=90,confirmed=90,connected=false))
        rule.onNode(hasText("90") and hasAnyAncestor(hasTestTag("observed-steps"))).assertExists()
        rule.onNodeWithText("7,910 pasos restantes").assertExists()
        rule.onNodeWithText("Sin conexión").assertExists()
        saveStepEvidence("p05a-5-2-synthetic-90-offline",rule.onRoot())
    }

    @Test fun overGoalKeepsCountingAndShowsFullProgress() {
        show(state().copy(observed=8120,confirmed=8000,active=true,automatic=true))
        rule.onNodeWithText("8,120").assertExists()
        rule.onNodeWithText("0 pasos restantes").assertExists()
        rule.onNodeWithTag("steps-progress").assert(SemanticsMatcher.expectValue(
            SemanticsProperties.ProgressBarRangeInfo,ProgressBarRangeInfo(1f,0f..1f)))
        saveStepEvidence("p05a-5-2-synthetic-8120",rule.onRoot())
    }

    @Test fun ringIsClampedWithoutTruncatingRealTotal() {
        show(state().copy(observed=12000,confirmed=9000))
        rule.onNodeWithText("12,000").assertExists()
        rule.onNodeWithText("0 pasos restantes").assertExists()
        rule.onNodeWithTag("steps-progress").assert(SemanticsMatcher.expectValue(
            SemanticsProperties.ProgressBarRangeInfo,ProgressBarRangeInfo(1f,0f..1f)))
        rule.onNodeWithText("Meta de pasos confirmada").assertExists()
        saveStepEvidence("p05a-fixture-goal",rule.onRoot())
    }
    @Test fun observationAloneDoesNotConfirmGoal() {
        show(state().copy(observed=8000,confirmed=7999))
        rule.onNodeWithText("Meta de pasos confirmada").assertDoesNotExist()
        rule.onNode(hasText("8,000") and hasAnyAncestor(hasTestTag("observed-steps"))).assertExists()
        rule.onNodeWithText("Pasos guardados en el dispositivo").assertDoesNotExist()
    }
    @Test fun requiredOrDeniedPermissionCannotStartTracking() {
        var calls=0
        show(state().copy(permitted=false),denied=true,permission={calls++})
        rule.onNodeWithText("Permiso denegado").performScrollTo().assertExists()
        rule.onNodeWithText("Permitir actividad física").performScrollTo().performClick()
        rule.onNodeWithContentDescription("Seguimiento automático").performScrollTo().assertIsEnabled()
        assertEquals(1,calls)
        rule.onNodeWithText("Permiso denegado").performScrollTo()
        saveStepEvidence("p05a-fixture-permission",rule.onRoot())
    }
    @Test fun absentSensorNeverOffersPermissionOrManualCompletion() {
        show(state().copy(available=false,permitted=false))
        rule.onNodeWithText("Sensor no disponible").performScrollTo().assertExists()
        rule.onNodeWithText("Permitir actividad física").assertDoesNotExist()
        rule.onNodeWithContentDescription("Seguimiento automático").performScrollTo().assertIsNotEnabled()
        rule.onNodeWithText("Registrar hábito manualmente").assertDoesNotExist()
        rule.onNodeWithText("Sensor no disponible").performScrollTo()
        saveStepEvidence("p05a-fixture-no-sensor",rule.onRoot())
    }
    @Test fun uncertainOutcomeRequiresRemoteCheckBeforeRetry() {
        var checks=0
        show(state().copy(phase=StepPhase.NeedsReview,error="Comprueba el estado remoto."),check={checks++})
        rule.onNodeWithText("Sincronizar pasos").assertDoesNotExist()
        rule.onNodeWithText("Comprobar resultado").performScrollTo().performClick()
        rule.onNodeWithText("Revisé el estado; reintentar sincronización").assertDoesNotExist()
        assertEquals(1,checks)
    }
    @Test fun confirmedTotalSurvivesStaleSummary() {
        show(state().copy(observed=8000,confirmed=8000,phase=StepPhase.Confirmed,summaryFresh=false))
        rule.onNodeWithText("Meta de pasos confirmada").assertExists()
        rule.onNodeWithText("Actualizar pasos").assertHasClickAction()
    }
    @Test fun todayShowsLocalDailyTotalWithoutConfirmedHabitRecord() {
        val tracking = state()
        val scope = checkNotNull(tracking.scope)
        var opens = 0
        rule.setContent { FitTrackTheme { Surface {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                HabitScreen(HabitUiState(accountId = scope.accountId, civilDate = scope.date),
                    steps = tracking, openSteps = { opens++ })
            }
        } } }
        rule.onAllNodesWithText("5,420 pasos hoy").assertCountEquals(1)
        rule.onNodeWithText("5,000", substring = true).assertDoesNotExist()
        rule.onNodeWithText("sincronizar", substring = true).assertDoesNotExist()
        rule.onNodeWithText("guardados en el dispositivo", substring = true).assertDoesNotExist()
        rule.onNodeWithText("Restablecer", substring = true).assertDoesNotExist()
        rule.onNodeWithText("Ver seguimiento de pasos").performScrollTo().performClick()
        rule.runOnIdle { assertEquals(1, opens) }
    }

    @Test fun todayOpensStepsAndBackReturnsToTodayWithoutManualStepsControl() {
        val day=HabitDay(false,null,LocalDate.of(2026,11,29),HabitDraft(),0,false,null,0,null,null,0,false,0)
        rule.setContent { FitTrackTheme { Surface(Modifier.fillMaxSize()) {
            val nav=rememberNavController()
            NavHost(nav,"today") {
                composable("today") {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        Text("Hoy")
                        HabitScreen(HabitUiState(confirmed=day,draft=day.draft,accountId="synthetic-athlete"),
                            steps=state(),openSteps={nav.navigate("steps")})
                    }
                }
                composable("steps") { StepScreen(state(),back={nav.popBackStack()}) }
            }
        } } }
        rule.onNodeWithText("5,420 pasos hoy · Meta pendiente").assertExists()
        rule.onNodeWithText("confirmados",substring=true).assertDoesNotExist()
        rule.onNodeWithText("Pasos guardados en el dispositivo").assertDoesNotExist()
        rule.onNodeWithText("Restablecer",substring=true).assertDoesNotExist()
        rule.onNodeWithContentDescription("Ver seguimiento de pasos").performScrollTo().performClick()
        rule.onNodeWithText("Seguimiento de pasos").assertExists()
        rule.onNodeWithContentDescription("Volver a Hoy").performClick()
        rule.onNodeWithText("Hoy").assertExists()
        rule.onNodeWithContentDescription("Caminar 8000 pasos").assertDoesNotExist()
    }
}
