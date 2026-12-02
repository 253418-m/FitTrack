package com.upchiapas.fittrack

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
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