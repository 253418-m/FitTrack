package com.upchiapas.fittrack.features.habits.domain

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.util.UUID

data class HabitMutationKey(val owner: String?, val date: LocalDate, val action: String,
    val id: String = UUID.randomUUID().toString())
data class HabitMutationNotice(val sequence: Long, val owner: String, val date: LocalDate,
    val generation: Int, val reset: Boolean, val confirmedDay: HabitDay? = null, val action: String? = null)

/** E23, E25 and E34 share a writer; review receipts identify exactly one unresolved dispatch. */
class HabitMutationCoordinator {
    private val mutex = Mutex()
    private val blocked = MutableStateFlow<HabitMutationKey?>(null)
    val pending = blocked.asStateFlow()
    private var sequence = 0L
    private val updates = MutableStateFlow<HabitMutationNotice?>(null)
    val changes = updates.asStateFlow()

    suspend fun <T> write(key: HabitMutationKey, validate: () -> Unit = {}, block: suspend () -> T): T =
        mutex.withLock {
            currentCoroutineContext().ensureActive()
            // A queued operation must still own its original live session before dispatch.
            validate()
            if (blocked.value != null) throw HabitFailure("RECONCILIATION_REQUIRED", true)
            try {
                block().also { currentCoroutineContext().ensureActive() }
            } catch (e: CancellationException) {
                blocked.value = key
                throw e
            } catch (e: HabitFailure) {
                if (e.ambiguous || e.code == "VERSION_CONFLICT") blocked.value = key
                throw HabitFailure(e.code, e.ambiguous, if (blocked.value == key) key else null)
            }
        }
    fun confirmed(owner: String, day: HabitDay, reset: Boolean = false, action: String? = null) {
        updates.value = HabitMutationNotice(++sequence, owner, day.date,
            day.resetGeneration + if (reset) 1 else 0, reset, if (reset) null else day, action)
    }
    /** E22/E24 must have reconciled this exact key before an explicit review action. */
    suspend fun reviewed(expected: HabitMutationKey?): Boolean = mutex.withLock {
        if (blocked.value == null) true
        else if (expected != null && blocked.value == expected) { blocked.value = null; true }
        else false
    }
    suspend fun sessionChanged() = mutex.withLock { blocked.value = null; updates.value = null }
}
class ReviewHabitMutation(private val coordinator: HabitMutationCoordinator) {
    suspend operator fun invoke(key: HabitMutationKey?) = coordinator.reviewed(key)
}
