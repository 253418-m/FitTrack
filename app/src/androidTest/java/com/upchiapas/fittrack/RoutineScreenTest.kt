package com.upchiapas.fittrack
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.*
import com.upchiapas.fittrack.features.routines.presentation.*
import com.upchiapas.fittrack.ui.theme.FitTrackTheme
import org.junit.Rule
import org.junit.Test
class RoutineScreenTest {
 @get:Rule val rule=createComposeRule()
 @Test fun noAthletesCannotSave(){
  rule.setContent{FitTrackTheme{RoutineForm(RoutineState(phase=RoutinePhase.Content,membersConfirmed=true),null,null,{}, {},{}, {})}}
  rule.onNodeWithText("Necesitas un vínculo activo antes de asignar una rutina.").assertExists()
  rule.onNodeWithText("Guardar").performScrollTo().assertIsNotEnabled()
 }
}
