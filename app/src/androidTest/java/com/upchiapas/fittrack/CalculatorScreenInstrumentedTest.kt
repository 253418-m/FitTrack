package com.upchiapas.fittrack

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.*
import androidx.compose.runtime.*
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.upchiapas.fittrack.features.calculator.domain.CalculatorInput
import com.upchiapas.fittrack.features.calculator.domain.EvaluateCalculator
import com.upchiapas.fittrack.features.calculator.domain.FormulaSex
import com.upchiapas.fittrack.features.calculator.presentation.CalculatorScreen
import com.upchiapas.fittrack.features.calculator.presentation.CalculatorUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CalculatorScreenInstrumentedTest {
    @get:Rule val compose = createComposeRule()

    @Test fun calculatorHasNoBackControl() {
        val input = CalculatorInput()
        compose.setContent { CalculatorScreen(CalculatorUiState(input, EvaluateCalculator()(input), attempted = false), {}) }
        compose.onNodeWithContentDescription("Volver").assertDoesNotExist()
    }

    @Test fun blankFieldsAcceptFreeInputAndCalculate() {
        var calls = 0
        compose.setContent {
            var input by remember { mutableStateOf(CalculatorInput()) }
            CalculatorScreen(CalculatorUiState(input, EvaluateCalculator()(input), attempted = false), { input = it }, { calls++ })
        }
        val weight = compose.onNode(hasContentDescription("Peso") and hasSetTextAction())
        weight.assert(SemanticsMatcher.expectValue(
            androidx.compose.ui.semantics.SemanticsProperties.EditableText,
            androidx.compose.ui.text.AnnotatedString("")
        )).performTextInput("71.5")
        weight.assert(SemanticsMatcher.expectValue(
            androidx.compose.ui.semantics.SemanticsProperties.EditableText,
            androidx.compose.ui.text.AnnotatedString("71.5")
        ))
        compose.onNodeWithText("Calcular").performScrollTo().performClick()
        compose.runOnIdle { org.junit.Assert.assertEquals(1, calls) }
    }

    @Test fun invalidInputShowsErrors() {
        val input = CalculatorInput()
        compose.setContent { CalculatorScreen(CalculatorUiState(input, EvaluateCalculator()(input), attempted = true), {}) }
        compose.onAllNodesWithText("Ingresa un valor válido.").assertCountEquals(3)
    }

    @Test fun nineteenYearOldMarkerUsesCdcCategory() {
        val input = CalculatorInput(weight = "60", height = "166", age = "19", months = "0", sex = FormulaSex.WOMAN)
        val state = CalculatorUiState(input, EvaluateCalculator()(input), attempted = true)
        compose.setContent { CalculatorScreen(state, {}, {}) }
        compose.onNodeWithContentDescription("Indicador IMC: Peso normal").assertExists()
    }

    @Test fun infantMarkerUsesWeightForLengthWording() {
        val input = CalculatorInput(weight = "3.5", height = "50", age = "0", months = "0")
        val state = CalculatorUiState(input, EvaluateCalculator()(input), attempted = true)
        compose.setContent { CalculatorScreen(state, {}, {}) }
        compose.onNodeWithContentDescription("Indicador peso para longitud: Peso adecuado para longitud").assertExists()
    }
}