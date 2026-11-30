package com.upchiapas.fittrack.features.steps.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.upchiapas.fittrack.features.steps.domain.*
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Ready for the upcoming Route; permission requests remain an Activity/Compose responsibility. */
@HiltViewModel
class StepViewModel @Inject constructor(
    observe: ObserveSteps, private val refreshSteps: RefreshSteps, private val startSteps: StartSteps,
    private val stopSteps: StopSteps, private val syncSteps: SynchronizeSteps,
    private val reconcileSteps: ReconcileSteps,
    private val setAutomaticSteps: SetAutomaticSteps? = null
) : ViewModel() {
    val state = observe().stateIn(viewModelScope, SharingStarted.Eagerly, observe().value)
    fun refresh() { viewModelScope.launch { refreshSteps() } }
    fun setAutomatic(enabled: Boolean) {
        viewModelScope.launch {
            if (setAutomaticSteps != null) setAutomaticSteps(enabled)
            else if (enabled) startSteps() else stopSteps()
        }
    }
    fun start() { viewModelScope.launch { startSteps() } }
    fun stop() { viewModelScope.launch { stopSteps() } }
    fun retry() { viewModelScope.launch { syncSteps(true) } }
    fun checkResult() { viewModelScope.launch { reconcileSteps() } }
}
