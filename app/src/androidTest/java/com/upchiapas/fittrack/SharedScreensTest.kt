package com.upchiapas.fittrack

import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.test.junit4.createComposeRule
import com.upchiapas.fittrack.core.presentation.SettingsScreen
import com.upchiapas.fittrack.core.presentation.SignOutDialog
import com.upchiapas.fittrack.features.auth.domain.Role
import com.upchiapas.fittrack.features.auth.domain.User
import com.upchiapas.fittrack.features.biometrics.domain.BiometricAvailability
import com.upchiapas.fittrack.features.biometrics.presentation.BiometricSettingsContent
import com.upchiapas.fittrack.features.biometrics.presentation.BiometricUiState
import com.upchiapas.fittrack.features.contact.domain.ContactResult
import com.upchiapas.fittrack.features.contact.presentation.ContactScreenContent
import com.upchiapas.fittrack.features.contact.presentation.ContactUiState
import com.upchiapas.fittrack.features.notifications.presentation.*
import com.upchiapas.fittrack.ui.theme.FitTrackTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class SharedScreensTest {
    @get:Rule val compose = createComposeRule()

    @Test fun settingsShowRoleSpecificActionsAndBack() {
        var role by mutableStateOf(Role.ATHLETE)
        var opened = ""
        compose.setContent { FitTrackTheme {
            SettingsScreen(User("test", "Persona", "persona", "test@example.com", role),
                back = { opened = "back" }, notifications = { opened = "notifications" },
                reminder = { opened = "reminder" }, biometrics = {}, identity = {}, contact = {},
                logout = {}, forget = {}, securityBusy = false, vibration = {})
        } }
        compose.onNodeWithText("Recordatorio diario").performScrollTo().performClick()
        compose.runOnIdle { assertEquals("reminder", opened); role = Role.TRAINER }
        compose.onNodeWithText("Recordatorio diario").assertDoesNotExist()
        compose.onNodeWithText("Mi identificación").assertExists()
        compose.onNodeWithText("Preferencias de notificaciones").performScrollTo().performClick()
        compose.runOnIdle { assertEquals("notifications", opened) }
        compose.onNodeWithContentDescription("Volver").performClick()
        compose.runOnIdle { assertEquals("back", opened) }
    }

    @Test fun logoutAsksBeforeExecuting() {
        var visible by mutableStateOf(true)
        var confirmations = 0
        compose.setContent { FitTrackTheme {
            if (visible) SignOutDialog(false, { confirmations++; visible = false }, { visible = false })
        } }
        compose.onNodeWithText("Cancelar").performClick()
        compose.runOnIdle { assertEquals(0, confirmations); visible = true }
        compose.onNodeWithText("Cerrar sesión").performClick()
        compose.runOnIdle { assertEquals(1, confirmations) }
    }

    @Test fun deniedNotificationsExposeSettingsWithoutAnEnabledSwitch() {
        var opens = 0
        compose.setContent { FitTrackTheme {
            NotificationPreferencesScreen(
                NotificationPreferencesState(NotificationAccess.PermissionDenied,
                    NotificationChannelAccess.Blocked, NotificationChannelAccess.Blocked),
                {}, null, {}, { opens++ }
            )
        } }
        compose.onNodeWithText("Notificaciones bloqueadas en Android").assertExists()
        compose.onNodeWithText("Recordatorio de hábitos").assertDoesNotExist()
        compose.onNodeWithText("Abrir Ajustes de Android").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(1, opens) }
    }

    @Test fun unsupportedBiometricsExplainWhySwitchIsDisabled() {
        compose.setContent { FitTrackTheme {
            BiometricSettingsContent(BiometricUiState(availability = BiometricAvailability.NoHardware), {}) {
                error("Switch must be disabled")
            }
        } }
        compose.onNodeWithContentDescription("Desbloqueo biométrico").assertIsOff().assertIsNotEnabled()
        compose.onNodeWithText("Tu dispositivo no admite esta opción.").assertExists()
    }

    @Test fun contactShowsValidationSendingAndConfirmedReceipt() {
        var state by mutableStateOf(ContactUiState(showValidation = true, result = ContactResult.Invalid))
        var dismissed = 0
        compose.setContent { FitTrackTheme {
            ContactScreenContent(User("test", "Persona", "persona", "test@example.com", Role.TRAINER),
                state, {}, {}, {}, { dismissed++ }, {}, {}, false, {})
        } }
        compose.onNodeWithText("Asunto").assertExists()
        compose.onNodeWithText("Mensaje").assertExists()
        compose.onNodeWithText("Escribe tu consulta, comentario o sugerencia.").assertExists()
        compose.onNode(hasContentDescription("Mensaje") and hasSetTextAction())
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("")))
        compose.onNodeWithText("Escribe de 1 a 120 caracteres válidos.").assertExists()
        compose.runOnIdle { state = ContactUiState(busy = true) }
        compose.onNodeWithText("Enviando mensaje…").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Mensaje enviado").assertDoesNotExist()
        compose.runOnIdle { state = ContactUiState(result = ContactResult.Received) }
        compose.onNodeWithText("Mensaje enviado").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Aceptar").performClick()
        compose.runOnIdle { assertEquals(1, dismissed) }
    }
}
