package com.upchiapas.fittrack

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.onRoot
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.upchiapas.fittrack.features.haptics.domain.VibrationPreference
import com.upchiapas.fittrack.features.haptics.presentation.VibrationOption
import org.junit.Rule
import org.junit.Test

class VibrationSettingsTest {
    @get:Rule val compose = createComposeRule()

    @Test fun displaysAndChangesPreferenceEvenWithoutHardware() {
        val enabled = mutableStateOf(true)
        compose.setContent {
            Column { VibrationOption(VibrationPreference("athlete", enabled.value, false)) { enabled.value = it } }
        }
        compose.onNodeWithText("Vibración no disponible en este dispositivo.").assertExists()
        saveStepEvidence("p05b-vibration-settings", compose.onRoot())
        compose.onNodeWithContentDescription("Configuración de vibración").assertIsOn().performClick().assertIsOff()
    }
}
