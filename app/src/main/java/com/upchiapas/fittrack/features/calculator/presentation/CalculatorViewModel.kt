package com.upchiapas.fittrack.features.calculator.presentation

import androidx.lifecycle.ViewModel
import com.upchiapas.fittrack.features.calculator.domain.*
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class CalculatorUiState(val input: CalculatorInput, val evaluation: CalculatorEvaluation, val attempted: Boolean = false)
@HiltViewModel
class CalculatorViewModel @Inject constructor(private val evaluate: EvaluateCalculator) : ViewModel() {
    private val mutable = MutableStateFlow(CalculatorUiState(CalculatorInput(), CalculatorEvaluation(false, false, false, null)))
    val state = mutable.asStateFlow()
    fun update(input: CalculatorInput) {
        mutable.update { old ->
            if (input == old.input) old
            else CalculatorUiState(input, if (old.attempted) evaluate(input).copy(result = null)
                else CalculatorEvaluation(false, false, false, null), old.attempted)
        }
    }
    fun calculate() { mutable.update { it.copy(evaluation = evaluate(it.input), attempted = true) } }
}