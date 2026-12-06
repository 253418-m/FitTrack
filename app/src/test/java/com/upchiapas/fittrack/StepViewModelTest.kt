package com.upchiapas.fittrack

import com.upchiapas.fittrack.features.steps.domain.*
import com.upchiapas.fittrack.features.steps.presentation.StepViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class StepViewModelTest {
    private class Repository : StepRepository {
        override val state = MutableStateFlow(StepState())
        val actions = mutableListOf<String>()
        override suspend fun refresh() { actions += "refresh" }
        override suspend fun start() { actions += "start"; state.value = state.value.copy(active = true) }
        override suspend fun stop(sync: Boolean) { actions += "stop"; state.value = state.value.copy(active = false) }
        override suspend fun synchronize(explicitRetry: Boolean) { actions += "retry:$explicitRetry" }
        override suspend fun reconcile() { actions += "read" }
    }
    @Test fun viewModelDelegatesOnlyToUseCasesAndExposesConfirmedState() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val r = Repository()
            val vm = StepViewModel(ObserveSteps(r), RefreshSteps(r), StartSteps(r), StopSteps(r),
                SynchronizeSteps(r), ReconcileSteps(r))
            vm.refresh(); vm.start(); runCurrent()
            assertTrue(vm.state.value.active)
            vm.stop(); vm.checkResult(); vm.retry(); runCurrent()
            assertEquals(listOf("refresh", "start", "stop", "read", "retry:true"), r.actions)
            r.state.value = StepState(observed = 8000, confirmed = 7999)
            runCurrent()
            assertFalse(vm.state.value.goalConfirmed)
            r.state.value = r.state.value.copy(confirmed = 8000)
            runCurrent()
            assertTrue(vm.state.value.goalConfirmed)
        } finally { Dispatchers.resetMain() }
    }
}
