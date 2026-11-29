package com.upchiapas.fittrack.features.routines.presentation
import androidx.compose.runtime.Composable
import androidx.compose.material3.Surface
import androidx.compose.ui.tooling.preview.Preview
import com.upchiapas.fittrack.ui.theme.FitTrackTheme
@Preview @Composable fun RoutineNoAthletesPreview(){FitTrackTheme{Surface{RoutineForm(RoutineState(phase=RoutinePhase.Content,membersConfirmed=true),null,null,{}, {},{}, {})}}}
@Preview @Composable fun RoutineFormLoadingPreview(){FitTrackTheme{Surface{RoutineForm(RoutineState(),null,null,{}, {},{}, {})}}}
