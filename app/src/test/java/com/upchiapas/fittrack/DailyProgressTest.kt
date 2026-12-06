package com.upchiapas.fittrack

import com.upchiapas.fittrack.features.coaching.domain.PublicMember
import com.upchiapas.fittrack.features.habits.domain.*
import com.upchiapas.fittrack.features.habits.presentation.dailyGoalLabel
import com.upchiapas.fittrack.features.routines.domain.*
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class DailyProgressTest {
    private val date = LocalDate.of(2026, 12, 5)
    private val athlete = PublicMember("owner", "Atleta", "atleta")
    private val trainer = PublicMember("trainer", "Entrenador", "entrenador")
    private val routine = Routine("routine", "link", athlete, trainer, date, "QA", "Pierna",
        "Intermedio", 15, RoutineStatus.PENDING, null, Instant.EPOCH, Instant.EPOCH, 1,
        listOf(RoutineExercise("one", "Ejercicio 1", 1, 1, 0), RoutineExercise("two", "Ejercicio 2", 1, 1, 1)))

    private fun habits(count: Int, day: LocalDate = date) = HabitDay(true, "habits", day, HabitDraft(),
        0, false, 1, 0, null, null, count, count >= 3, count * 25)

    private fun progress(habits: HabitDay, vararg rows: Routine) = dailyProgress(habits, 4, athlete.id, rows.toList())

    @Test fun noApplicableRoutineKeepsFourHabits() {
        assertEquals(100, progress(habits(4))?.percent)
        assertEquals(DailyProgress(4, 4, false), progress(habits(4),
            routine.copy(scheduledDate = date.minusDays(1)),
            routine.copy(scheduledDate = date.plusDays(1)),
            routine.copy(status = RoutineStatus.CANCELLED, cancelledAt = Instant.EPOCH),
            routine.copy(athlete = trainer)))
        assertEquals(4, progress(habits(4, date.plusDays(1)), routine)?.total)
    }

    @Test fun assignedAndPartialCountAsPendingUntilServerConfirmsRoutine() {
        val partial = routine.copy(exercises = listOf(routine.exercises.first().copy(completedAt = Instant.EPOCH),
            routine.exercises.last()))
        assertEquals(80, progress(habits(4), routine)?.percent)
        assertEquals(DailyProgress(4, 5, true), progress(habits(4), partial))
        val complete = routine.copy(status = RoutineStatus.COMPLETED, completedAt = Instant.EPOCH)
        assertEquals(100, progress(habits(4), complete)?.percent)
        assertEquals(20, progress(habits(0), complete)?.percent)
        assertEquals(80, progress(habits(4), complete, partial.copy(id = "other"))?.percent)
    }

    @Test fun dailyGoalUsesTheProgressDenominatorAndKeepsTheThreeTaskTarget() {
        val day = habits(3)
        val future = routine.copy(scheduledDate = date.plusDays(1))
        for (rows in listOf(emptyList(), listOf(future))) {
            val total = progress(day, *rows.toTypedArray())?.total
            assertEquals(4, total)
            assertEquals("Meta diaria alcanzada: al menos 3 de 4 tareas.",
                dailyGoalLabel(day.goalReached, total, goal = 3))
        }
        val assigned = progress(day, routine)
        assertEquals(5, assigned?.total)
        assertEquals("Meta diaria alcanzada: al menos 3 de 5 tareas.",
            dailyGoalLabel(day.goalReached, assigned?.total, goal = 3))
        assertEquals("Meta diaria: al menos 3 de 5 tareas.",
            dailyGoalLabel(habits(2).goalReached, assigned?.total, goal = 3))
    }

    @Test fun unavailableSnapshotDoesNotClaimThereAreNoRoutines() {
        assertNull(dailyProgress(habits(4), 4, athlete.id, null))
        assertEquals(4, dailyProgress(habits(4), 4, athlete.id, emptyList())?.total)
    }
}
