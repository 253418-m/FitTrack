package com.upchiapas.fittrack.features.calculator.presentation

import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import com.upchiapas.fittrack.core.presentation.AthleteNavigationBar
import com.upchiapas.fittrack.features.coaching.presentation.TrainerNavigationBar
import androidx.compose.ui.tooling.preview.Preview
import com.upchiapas.fittrack.features.calculator.domain.*
import com.upchiapas.fittrack.ui.theme.FitTrackTheme

@Preview(widthDp=390,heightDp=1054) @Composable private fun AthletePreview() = PreviewCalculator(CalculatorInput(), true)
@Preview(widthDp=390,heightDp=1054) @Composable private fun TrainerPreview() = PreviewCalculator(CalculatorInput(), false)
@Preview @Composable private fun UnderweightPreview() = PreviewCalculator(CalculatorInput(height="172",age="25",weight="45"))
@Preview @Composable private fun NormalPreview() = PreviewCalculator(CalculatorInput(weight="70",height="172",age="25"))
@Preview @Composable private fun OverweightPreview() = PreviewCalculator(CalculatorInput(weight="80",height="172",age="25"))
@Preview @Composable private fun ObesityPreview() = PreviewCalculator(CalculatorInput(weight="100",height="172",age="25"))
@Preview @Composable private fun InvalidPreview() = PreviewCalculator(CalculatorInput(weight="",height="172",age="25"))
@Preview @Composable private fun PediatricPreview() = PreviewCalculator(CalculatorInput(weight="32",height="140",age="10",months="0"))
@Preview @Composable private fun InfantPreview() = PreviewCalculator(CalculatorInput(weight="3.5",height="50",age="0",months="0"))

@Composable private fun PreviewCalculator(input:CalculatorInput, athlete:Boolean=true) {
 FitTrackTheme { Scaffold(bottomBar = {
  if (athlete) AthleteNavigationBar(1) {} else TrainerNavigationBar("calculator",{},{},{},{})
 }) { padding ->
  Box(Modifier.padding(padding)) { CalculatorScreen(CalculatorUiState(input,if(input == CalculatorInput()) CalculatorEvaluation(false,false,false,null) else EvaluateCalculator()(input),input != CalculatorInput()),{}, {}) }
 } }
}