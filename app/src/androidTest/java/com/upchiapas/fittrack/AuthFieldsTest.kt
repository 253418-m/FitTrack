package com.upchiapas.fittrack

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.runtime.*
import com.upchiapas.fittrack.core.designsystem.components.FitTrackPasswordField
import com.upchiapas.fittrack.core.designsystem.components.FitTrackTextField
import com.upchiapas.fittrack.ui.theme.FitTrackTheme
import org.junit.Rule
import org.junit.Test

class AuthFieldsTest {
    @get:Rule val compose = createComposeRule()

    @Test fun passwordCanBeEditedAndVisibilityToggled() {
        compose.setContent {
            var value by remember { mutableStateOf("") }
            FitTrackTheme { FitTrackPasswordField("Contraseña", value, { value = it }) }
        }
        compose.onNodeWithContentDescription("Mostrar contraseña").assertExists()
        compose.onNodeWithText("Contraseña").performTextInput("clave123")
        compose.onNodeWithContentDescription("Mostrar contraseña").performClick()
        compose.onNodeWithContentDescription("Ocultar contraseña").assertExists().performClick()
        compose.onNodeWithContentDescription("Mostrar contraseña").assertExists()
    }

    @Test fun fieldErrorAndCallbackRemainAvailable() {
        var value = ""
        compose.setContent { FitTrackTheme {
            FitTrackTextField("Correo", "", { value = it }, isError = true, supportingText = "Correo inválido")
        } }
        compose.onNodeWithText("Correo inválido").assertExists()
        compose.onNodeWithText("Correo").performTextInput("a")
        compose.runOnIdle { org.junit.Assert.assertEquals("a", value) }
    }
}
