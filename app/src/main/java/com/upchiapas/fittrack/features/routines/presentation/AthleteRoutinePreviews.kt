package com.upchiapas.fittrack.features.routines.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.upchiapas.fittrack.core.presentation.AthleteNavigationBar
import com.upchiapas.fittrack.features.coaching.domain.CoachingRelationship
import com.upchiapas.fittrack.features.coaching.domain.PublicMember
import com.upchiapas.fittrack.features.habits.domain.*
import com.upchiapas.fittrack.features.habits.presentation.HabitScreen
import com.upchiapas.fittrack.features.habits.presentation.HabitUiState
import com.upchiapas.fittrack.features.routines.domain.*
import com.upchiapas.fittrack.ui.theme.FitTrackTheme
import java.time.Instant
import java.time.LocalDate

private val date = LocalDate.of(2026, 11, 29)
private val athlete = PublicMember("athlete", "Ana López", "ana_lopez")
private val trainer = PublicMember("trainer", "Elena García", "elena")
private val relationship = CoachingRelationship("link", athlete, trainer, Instant.EPOCH, null, null, null)
private val scheduled = Routine("routine", relationship.id, athlete, trainer, date, "Pecho y tríceps",
    "Pecho", "Intermedio", 55, RoutineStatus.PENDING, null, Instant.EPOCH, Instant.EPOCH, 1,
    listOf(RoutineExercise("exercise", "Press de banca", 4, 10, 0)))
private val completed = scheduled.copy(id = "completed", scheduledDate = date.minusDays(1),
    name = "Espalda y bíceps", status = RoutineStatus.COMPLETED, completedAt = Instant.parse("2026-11-29T00:00:00Z"))

@Composable
private fun AthletePreview(today: Boolean, detail: Boolean = false, access: RoutineAccess = RoutineAccess.Online,
                           routine: Routine = scheduled, goal: Boolean = false) {
    val draft = HabitDraft(water = true, sleep = true, stretching = goal)
    val count = if (goal) 3 else 2
    val day = HabitDay(true, "day", date, draft, 0, false, 1, 0, Instant.EPOCH, Instant.EPOCH,
        count, goal, count * 25)
    val week = (0L..6L).map { offset ->
        val dayDate = date.minusDays(6L - offset)
        HabitWeekDay(dayDate, when {
            dayDate != date -> HabitWeekState.PAST_REACHED
            goal -> HabitWeekState.TODAY_REACHED
            else -> HabitWeekState.TODAY_PENDING
        }, day.copy(date = dayDate))
    }
    val summary = HabitSummary(date, "America/Merida", day, count, goal, count * 25, 3, 4, 12, 21, week, emptyList())
    val habits = HabitUiState(summary = summary, confirmed = day, draft = draft, summaryFresh = true, civilDate = date)
    val state = AthleteRoutineState(
        relationship = AthleteResource(AthleteRoutinePhase.Content, relationship),
        today = AthleteResource(AthleteRoutinePhase.Content, listOf(routine)),
        list = AthleteResource(AthleteRoutinePhase.Content, listOf(scheduled, completed)),
        detail = AthleteResource(AthleteRoutinePhase.Content, routine),
        selectedId = routine.id.takeIf { detail }, access = access, syncedAt = Instant.EPOCH.takeIf { access != RoutineAccess.Online }
    )
    FitTrackTheme {
        Scaffold(bottomBar = { AthleteNavigationBar(if (today) 0 else 2) {} }) { padding ->
            Box(Modifier.padding(padding)) {
                AthleteRoutineScreen(state, today, athlete.name, detail = detail,
                    todayContent = { routineContent -> HabitScreen(habits, routineContent = routineContent) })
            }
        }
    }
}

@Preview(widthDp = 390, heightDp = 1192)
@Composable private fun TodayPendingPreview() = AthletePreview(today = true)

@Preview(widthDp = 390, heightDp = 1192)
@Composable private fun TodayReachedPreview() = AthletePreview(today = true, goal = true)

@Preview(widthDp = 390, heightDp = 844)
@Composable private fun AthleteRoutinesPreview() = AthletePreview(today = false)

@Preview(widthDp = 390, heightDp = 844)
@Composable private fun AthleteOfflineRoutinesPreview() = AthletePreview(today = false, access = RoutineAccess.OfflineCached)

@Preview(widthDp = 390, heightDp = 844)
@Composable private fun AthleteRoutineDetailPreview() = AthletePreview(today = false, detail = true, routine = scheduled.copy(scheduledDate = gymDate()))

@Preview(widthDp = 390, heightDp = 844)
@Composable private fun AthleteCompletedRoutinePreview() = AthletePreview(today = false, detail = true, routine = completed)
