package com.upchiapas.fittrack.core.designsystem.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.upchiapas.fittrack.core.presentation.AthleteNavigationBar
import com.upchiapas.fittrack.features.coaching.presentation.TrainerNavigationBar
import com.upchiapas.fittrack.ui.theme.FitTrackTheme

@Preview(showBackground = true)
@Composable
private fun ComponentsPreview() {
    FitTrackTheme {
        Surface {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FitTrackButton("Continuar", {})
                FitTrackButton("Cancelar", {}, variant = FitTrackButtonVariant.Secondary)
                FitTrackButton("Eliminar", {}, variant = FitTrackButtonVariant.Destructive)
                FitTrackTextField("Correo", "", {})
                FitTrackCard { Text("Tarjeta", Modifier.padding(16.dp)) }
                FitTrackStateContent(FitTrackState.Error, "Error", "No se pudo cargar.", actionLabel = "Reintentar", onAction = {})
            }
        }
    }
}

@Preview @Composable private fun MainHeaderPreview() = FitTrackTheme { FitTrackTopBar("Hoy") }
@Preview @Composable private fun SecondaryHeaderPreview() = FitTrackTheme { FitTrackTopBar("Detalle", onBack = {}, backIcon = { Text("‹") }) }
@Preview @Composable private fun AthleteBarPreview() = FitTrackTheme { AthleteNavigationBar(0) {} }
@Preview @Composable private fun TrainerBarPreview() = FitTrackTheme { TrainerNavigationBar("calculator", {}, {}, {}, {}) }
