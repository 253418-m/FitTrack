package com.upchiapas.fittrack.features.haptics.domain

import com.upchiapas.fittrack.features.habits.domain.HabitDay
import kotlinx.coroutines.flow.StateFlow
import java.time.LocalDate
import javax.inject.Inject

data class VibrationPreference(
    val owner: String? = null,
    val enabled: Boolean? = null,
    val available: Boolean = false,
    val readFailed: Boolean = false,
    val saveFailed: Boolean = false,
    val saving: Boolean = false
)

internal fun HabitDay.crossedDailyGoal(previous: HabitDay): Boolean =
    date == previous.date && resetGeneration == previous.resetGeneration &&
        exists && (previous.id == null || id == previous.id) &&
        (revision ?: 0) > (previous.revision ?: 0) &&
        previous.completedCount < 3 && completedCount >= 3

interface Haptics {
    val preference: StateFlow<VibrationPreference>
    suspend fun setEnabled(owner: String, enabled: Boolean)
    fun confirm(owner: String)
    fun retryPreference(owner: String) = Unit
    fun confirmDailyGoal(owner: String, date: LocalDate, generation: Int, stepsReached: Boolean, isCurrent: () -> Boolean) {
        if (isCurrent()) confirm(owner)
    }
}

class ObserveVibration @Inject constructor(private val haptics: Haptics) {
    operator fun invoke() = haptics.preference
}

class SetVibration @Inject constructor(private val haptics: Haptics) {
    suspend operator fun invoke(owner: String, enabled: Boolean) = haptics.setEnabled(owner, enabled)
    fun retry(owner: String) = haptics.retryPreference(owner)
}

class ConfirmHaptic @Inject constructor(private val haptics: Haptics) {
    fun dailyGoal(owner: String, day: HabitDay, stepsReached: Boolean = false, isCurrent: () -> Boolean) {
        runCatching { haptics.confirmDailyGoal(owner, day.date, day.resetGeneration, stepsReached, isCurrent) }
    }

    operator fun invoke(owner: String) {
        runCatching { haptics.confirm(owner) }
    }
}
