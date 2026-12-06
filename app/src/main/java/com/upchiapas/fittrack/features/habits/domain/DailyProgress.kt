package com.upchiapas.fittrack.features.habits.domain

import com.upchiapas.fittrack.features.routines.domain.Routine
import com.upchiapas.fittrack.features.routines.domain.RoutineStatus
import java.time.LocalDate

data class DailyProgress(val completed: Int, val total: Int, val includesRoutine: Boolean) {
    val percent: Int get() = completed * 100 / total
}

fun Routine.appliesToDay(owner: String, date: LocalDate): Boolean =
    athlete.id == owner && scheduledDate == date && cancelledAt == null &&
        status in setOf(RoutineStatus.PENDING, RoutineStatus.SCHEDULED, RoutineStatus.COMPLETED)

/** The caller supplies an authorized snapshot; null means that routine availability is unknown. */
fun dailyProgress(habits: HabitDay, totalHabits: Int, owner: String?, routines: List<Routine>?): DailyProgress? {
    if (routines == null) return null
    val today = routines.filter { owner != null && it.appliesToDay(owner, habits.date) }
    val routineComplete = today.isNotEmpty() &&
        today.all { it.status == RoutineStatus.COMPLETED && it.completedAt != null }
    return DailyProgress(
        habits.completedCount + if (routineComplete) 1 else 0,
        totalHabits + if (today.isNotEmpty()) 1 else 0,
        today.isNotEmpty()
    )
}
