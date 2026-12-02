package com.upchiapas.fittrack

import androidx.compose.material3.Text
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.upchiapas.fittrack.core.designsystem.components.FitTrackTopBar
import com.upchiapas.fittrack.core.presentation.AthleteNavigationBar
import com.upchiapas.fittrack.features.coaching.presentation.TrainerNavigationBar
import com.upchiapas.fittrack.features.coaching.presentation.TrainerAthletes
import com.upchiapas.fittrack.ui.theme.FitTrackTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class DesignNavigationTest {
    @get:Rule val compose = createComposeRule()

    @Test fun athleteTabsHaveOrderSelectionAndCallbacks() {
        var clicked = -1
        compose.setContent { FitTrackTheme { AthleteNavigationBar(1) { clicked = it } } }
        val labels = listOf("Hoy", "Calculadora", "Rutinas", "Entrenador")
        val positions = labels.map { compose.onNodeWithText(it).fetchSemanticsNode().boundsInRoot.left }
        assertTrue(positions.zipWithNext().all { (a, b) -> a < b })
        compose.onNodeWithText("Calculadora").assertIsSelected()
        labels.forEachIndexed { index, label ->
            compose.onNodeWithText(label).performClick()
            compose.runOnIdle { assertEquals(index, clicked) }
        }
    }

    @Test fun trainerTabsHaveOrderSelectionAndCallbacks() {
        var clicked = ""
        compose.setContent { FitTrackTheme { TrainerNavigationBar(TrainerAthletes::class.qualifiedName, { clicked = "Calculadora" }, { clicked = "Rutinas" }, { clicked = "Atletas" }, { clicked = "Opiniones" }) } }
        val labels = listOf("Rutinas", "Calculadora", "Atletas", "Opiniones")
        val positions = labels.map { compose.onNodeWithText(it).fetchSemanticsNode().boundsInRoot.left }
        assertTrue(positions.zipWithNext().all { (a, b) -> a < b })
        compose.onNodeWithText("Atletas").assertIsSelected()
        labels.forEach { label ->
            compose.onNodeWithText(label).performClick()
            compose.runOnIdle { assertEquals(label, clicked) }
        }
    }

    @Test fun headersExposeBackOnlyForSecondary() {
        var back = 0
        compose.setContent { FitTrackTheme {
            androidx.compose.foundation.layout.Column {
                FitTrackTopBar("Hoy")
                FitTrackTopBar("Detalle", onBack = { back++ }, backIcon = { Text("‹") })
            }
        } }
        compose.onAllNodesWithContentDescription("Volver").assertCountEquals(1)
        compose.onNodeWithContentDescription("Volver").performClick()
        compose.runOnIdle { assertEquals(1, back) }
    }
}
