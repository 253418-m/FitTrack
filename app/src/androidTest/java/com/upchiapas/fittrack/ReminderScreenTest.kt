package com.upchiapas.fittrack

import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.semantics.SemanticsProperties
import com.upchiapas.fittrack.features.notifications.data.ReminderPreference
import com.upchiapas.fittrack.features.notifications.presentation.ReminderScreen
import org.junit.Rule
import org.junit.Test

class ReminderScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test fun switchAndTimeEditorReflectPreference() {
        compose.setContent {
            var preference by remember { mutableStateOf(ReminderPreference()) }
            ReminderScreen(preference, true, {}, { preference = it }, {})
        }
        compose.onNodeWithText("Desactivado").assertExists()
        compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.ToggleableState)).performClick()
        compose.onNodeWithText("Activado").assertExists()
        compose.onNodeWithText("Hora del recordatorio").performClick()
        compose.onNodeWithText("Confirmar").assertExists()
        compose.onNodeWithText("Cancelar").performClick()
        compose.onNodeWithText("Confirmar").assertDoesNotExist()
    }

    @Test fun blockedPermissionIsVisible() {
        compose.setContent {
            ReminderScreen(ReminderPreference(enabled = true), false, {}, {}, {})
        }
        compose.onNodeWithText("Bloqueado por Android").assertExists()
        compose.onNodeWithText("Abrir ajustes de notificaciones").assertExists()
    }
}
