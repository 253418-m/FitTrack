package com.upchiapas.fittrack.features.routines.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.upchiapas.fittrack.core.designsystem.components.FitTrackAccountHeader
import com.upchiapas.fittrack.core.designsystem.components.FitTrackTopBar
import com.upchiapas.fittrack.features.coaching.domain.CoachingRelationship
import com.upchiapas.fittrack.features.coaching.domain.PublicMember
import com.upchiapas.fittrack.features.routines.domain.Routine
import com.upchiapas.fittrack.features.routines.domain.RoutineExercise
import com.upchiapas.fittrack.features.routines.domain.RoutineStatus
import com.upchiapas.fittrack.ui.theme.FitTrackTheme
import java.time.Instant
import java.time.LocalDate

private val previewAthlete = PublicMember("athlete", "Ana López", "ana_lopez")
private val previewCoach = PublicMember("trainer", "Luis Mendoza", "luis_mendoza")
private val previewRelationship = CoachingRelationship("link", previewAthlete, previewCoach, Instant.EPOCH, null, null, null)
private val previewRoutine = Routine(
    "routine", previewRelationship.id, previewAthlete, previewCoach, LocalDate.of(2026, 12, 4),
    "Fuerza de piernas", "Piernas", "Intermedio", 40, RoutineStatus.SCHEDULED, null,
    Instant.EPOCH, Instant.EPOCH, 1, listOf(RoutineExercise("squat", "Sentadilla", 3, 12, 0))
)

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun TrainerRoutineListPreview() = FitTrackTheme {
    Surface {
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            FitTrackAccountHeader(previewCoach.name, "Entrenador", {})
            RoutineDateFilter("", {})
            TrainerRoutineCard(previewRoutine, {})
        }
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun TrainerRoutineDetailPreview() = FitTrackTheme {
    Surface {
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            FitTrackTopBar("Detalle de rutina", onBack = {})
            TrainerRoutineDetail(previewRoutine, editable = true, membersConfirmed = true, busy = false, edit = {}, remove = {})
        }
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun TrainerNewRoutinePreview() = FitTrackTheme {
    Surface {
        RoutineForm(
            RoutineState(membersConfirmed = true, relationships = listOf(previewRelationship)),
            original = null, initialAthlete = null, back = {}, save = {}, athletes = {}, identity = {}
        )
    }
}
