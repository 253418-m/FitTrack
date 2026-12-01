package com.upchiapas.fittrack

import com.upchiapas.fittrack.features.habits.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HabitMutationCoordinatorTest {
    private fun key()=HabitMutationKey("a",java.time.LocalDate.of(2026,11,29),"steps")
    @Test fun manualStepsAndResetWritersNeverOverlap() = runTest {
        val coordinator = HabitMutationCoordinator()
        val release = CompletableDeferred<Unit>()
        var active = 0
        var maximum = 0
        val first = launch { coordinator.write(key()) { active++; maximum = maxOf(maximum, active); release.await(); active-- } }
        runCurrent()
        val second = launch { coordinator.write(key()) { active++; maximum = maxOf(maximum, active); active-- } }
        runCurrent()
        assertEquals(1, active)
        release.complete(Unit)
        first.join(); second.join()
        assertEquals(1, maximum)
    }
    @Test fun ambiguousResultBlocksAnotherWriterUntilExplicitReview() = runTest {
        val coordinator = HabitMutationCoordinator()
        runCatching { coordinator.write(key()) { throw HabitFailure("TIMEOUT", true) } }
        var called = false
        val error = runCatching { coordinator.write(key()) { called = true } }.exceptionOrNull() as HabitFailure
        assertEquals("RECONCILIATION_REQUIRED", error.code); assertFalse(called)
        coordinator.reviewed(coordinator.pending.value)
        coordinator.write(key()) { called = true }
        assertTrue(called)
    }
    @Test fun conflictBlocksWritesEvenThoughItIsNotAmbiguous() = runTest {
        val coordinator = HabitMutationCoordinator()
        runCatching { coordinator.write(key()) { throw HabitFailure("VERSION_CONFLICT") } }
        assertTrue(runCatching { coordinator.write(key()) { Unit } }.exceptionOrNull() is HabitFailure)
        coordinator.sessionChanged()
        coordinator.write(key()) { Unit }
    }
    @Test fun resetNoticeContainsOwnerAndNextGenerationWithoutHabitValues() {
        val coordinator = HabitMutationCoordinator()
        val day = habitDay(exists = true, generation = 7)
        coordinator.confirmed("synthetic-owner", day, true)
        val notice = coordinator.changes.value!!
        assertEquals("synthetic-owner", notice.owner)
        assertEquals(day.date, notice.date)
        assertEquals(8, notice.generation)
        assertTrue(notice.reset)
    }
    @Test fun cancellationAtDispatchDoesNotAllowBlindWriteReplay() = runTest {
        val coordinator = HabitMutationCoordinator()
        val entered = CompletableDeferred<Unit>()
        val task = launch { coordinator.write(key()) { entered.complete(Unit); awaitCancellation() } }
        entered.await(); task.cancelAndJoin()
        assertEquals("RECONCILIATION_REQUIRED",
            (runCatching { coordinator.write(key()) { Unit } }.exceptionOrNull() as HabitFailure).code)
    }
}
