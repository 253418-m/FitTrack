package com.upchiapas.fittrack.features.habits.domain

import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

data class PendingHabits(val date: LocalDate, val values: HabitDraft, val error: String?)
interface OfflineHabitEdits {
    suspend fun cached(owner: String): HabitSummary?
    fun edits(owner: String, day: HabitDay): Flow<PendingHabits?>
    suspend fun enqueue(owner: String, day: HabitDay, from: HabitDraft, to: HabitDraft)
    suspend fun discard(owner: String, day: LocalDate)
}

fun HabitDay.withPendingDraft(value: HabitDraft): HabitDay {
    val count = listOf(value.water, value.sleep, value.stretching, stepsCompleted).count { it }
    return copy(draft = value, completedCount = count, goalReached = count >= 3, progressPercent = count * 25)
}
