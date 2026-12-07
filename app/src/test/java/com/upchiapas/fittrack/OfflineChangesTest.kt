package com.upchiapas.fittrack

import com.upchiapas.fittrack.features.coaching.domain.PublicMember
import com.upchiapas.fittrack.features.habits.data.HabitPatch
import com.upchiapas.fittrack.features.habits.domain.HabitDraft
import com.upchiapas.fittrack.features.habits.domain.withPendingDraft
import com.upchiapas.fittrack.features.routines.data.QueuedExercise
import com.upchiapas.fittrack.features.routines.data.syncStructure
import com.upchiapas.fittrack.features.routines.domain.*
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class OfflineChangesTest {
    @Test fun consecutiveHabitEditsKeepExplicitReversalsAndUntouchedRemoteFields() {
        val base = HabitDraft()
        val water = base.copy(water = true)
        val sleep = base.copy(sleep = true)
        val edits = HabitPatch(record = null, reset = 0).edit(base, water).edit(water, sleep)
        val remote = base.copy(water = true, stretching = true)
        assertEquals(HabitDraft(water = false, sleep = true, stretching = true), edits.apply(remote))
        assertFalse(edits.matches(habitDay(generation = 1)))
        val afterSteps = habitDay(exists = true, draft = remote, steps = 8000)
        assertTrue(edits.matches(afterSteps))
        val local = afterSteps.withPendingDraft(edits.apply(remote))
        assertEquals(8000, local.steps)
        assertEquals(3, local.completedCount)
        assertEquals(false, afterSteps.draft.sleep)
        assertFalse(HabitPatch("different", 0).matches(afterSteps))
    }

    @Test fun routineIdentityAllowsOtherConfirmedExercisesButRejectsEditedAndReassignedWork() {
        val date = LocalDate.of(2026, 12, 7)
        val athlete = PublicMember("athlete", "Atleta", "atleta")
        val trainer = PublicMember("trainer", "Coach", "coach")
        val routine = Routine("routine", "link", athlete, trainer, date, "Pierna", "Pierna",
            "Intermedio", 15, RoutineStatus.PENDING, null, Instant.EPOCH, Instant.EPOCH, 1,
            listOf(RoutineExercise("one", "Ejercicio 1", 1, 1, 0), RoutineExercise("two", "Ejercicio 2", 1, 1, 1)))
        val pending = QueuedExercise(routine.id, "two", date.toString(), routine.relationshipId, routine.syncStructure())
        val partial = routine.copy(revision = 2, exercises = listOf(
            routine.exercises.first().copy(completedAt = Instant.EPOCH), routine.exercises.last()))
        assertTrue(pending.matches(partial, athlete.id))
        assertFalse(pending.matches(partial, "other-athlete"))
        assertFalse(pending.matches(partial.copy(relationshipId = "new-link"), athlete.id))
        assertFalse(pending.matches(partial.copy(scheduledDate = date.plusDays(1)), athlete.id))
        assertFalse(pending.matches(partial.copy(exercises = routine.exercises.map { it.copy(sets = 2) }), athlete.id))
    }
}
