package com.upchiapas.fittrack.features.steps.domain

import com.upchiapas.fittrack.features.habits.domain.HabitSummary
import kotlinx.coroutines.flow.StateFlow

enum class StepPhase { Idle, Loading, Tracking, Sending, Confirmed, NeedsReview, Error }
data class StoredSteps(val scope: StepScope, val observed: Int, val uncertain: Boolean = false)
data class StepState(
    val scope: StepScope? = null, val observed: Int = 0, val confirmed: Int = 0,
    val active: Boolean = false, val available: Boolean = false, val permitted: Boolean = false,
    val foreground: Boolean = false, val phase: StepPhase = StepPhase.Idle,
    val summary: HabitSummary? = null, val summaryFresh: Boolean = false,
    val automatic: Boolean = false, val lastSyncMillis: Long? = null,
    val connected: Boolean = true,
    val error: String? = null, val reviewReady: Boolean = false
) {
    val pending get() = (observed - confirmed).coerceAtLeast(0)
    val goalConfirmed get() = confirmed >= 8000
}
interface StepPersistence {
    suspend fun read(scope: StepScope): StoredSteps?
    suspend fun write(record: StoredSteps)
    suspend fun clear()
}
interface StepForeground { val foreground: kotlinx.coroutines.flow.Flow<Boolean> }
interface StepRepository {
    val state: StateFlow<StepState>
    suspend fun refresh()
    suspend fun setAutomatic(enabled: Boolean) { if (enabled) start() else stop() }
    suspend fun start()
    suspend fun stop(sync: Boolean = true)
    suspend fun synchronize(explicitRetry: Boolean = false)
    suspend fun reconcile()
}
class ObserveSteps(private val repository: StepRepository) { operator fun invoke() = repository.state }
class RefreshSteps(private val repository: StepRepository) { suspend operator fun invoke() = repository.refresh() }
class StartSteps(private val repository: StepRepository) { suspend operator fun invoke() = repository.start() }
class StopSteps(private val repository: StepRepository) { suspend operator fun invoke() = repository.stop() }
class SynchronizeSteps(private val repository: StepRepository) {
    suspend operator fun invoke(explicitRetry: Boolean = false) = repository.synchronize(explicitRetry)
}
class ReconcileSteps(private val repository: StepRepository) { suspend operator fun invoke() = repository.reconcile() }

class SetAutomaticSteps(private val repository: StepRepository) {
    suspend operator fun invoke(enabled: Boolean) = repository.setAutomatic(enabled)
}

interface AutomaticStepTracking {
    val running: StateFlow<Boolean>
    fun enabled(owner: String): Boolean
    fun setEnabled(owner: String, enabled: Boolean)
    fun start()
    fun stop()
}
