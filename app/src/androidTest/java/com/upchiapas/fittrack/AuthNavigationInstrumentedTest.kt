package com.upchiapas.fittrack

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.activity.compose.setContent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.lifecycle.viewmodel.initializer
import com.upchiapas.fittrack.core.presentation.FitTrackApp
import com.upchiapas.fittrack.features.auth.domain.*
import com.upchiapas.fittrack.features.biometrics.domain.*
import com.upchiapas.fittrack.features.biometrics.presentation.BiometricViewModel
import com.upchiapas.fittrack.features.auth.presentation.RootViewModel
import com.upchiapas.fittrack.features.auth.presentation.AuthViewModel
import com.upchiapas.fittrack.ui.theme.FitTrackTheme
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AuthNavigationInstrumentedTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private class Fake(private val role: Role, private val remembered: Boolean = false) : SessionRepository {
        override val state = MutableStateFlow<SessionState>(SessionState.Restoring)
        override suspend fun restore() {
            state.value = if (remembered) SessionState.Remembered(RememberedAccount("id", Long.MAX_VALUE, "record"), 1)
            else SessionState.Authenticated(User("id", "Ana", "ana", "ana@example.com", role), Long.MAX_VALUE)
        }
        override suspend fun logout() { state.value = SessionState.SignedOut() }
    }
    private fun show(fake: Fake) {
        val auth = object : AuthRepository {
            override suspend fun login(input: LoginInput) = Unit
        }
        val factory = androidx.lifecycle.viewmodel.viewModelFactory {
            initializer { RootViewModel(ObserveSession(fake), RestoreSession(fake), Logout(fake)) }
            initializer { AuthViewModel(LoginUseCase(auth)) }
            initializer {
                BiometricViewModel(ObserveSession(fake), ManageBiometricSession(fake), BiometricAccess(object : BiometricRepository {
                    override fun availability() = BiometricAvailability.NoHardware
                    override fun remembered() = null
                    override fun prepare(account: String, purpose: BiometricPurpose): BiometricOperation =
                        error("Hardware is unavailable")
                    override fun seal(operation: BiometricOperation, account: String, token: String, expiresAt: Long) = Unit
                    override fun open(operation: BiometricOperation): RecoveredCredential = error("Unavailable")
                    override fun checkKey(account: RememberedAccount) = Unit
                    override fun forget() = Unit
                }))
            }
        }
        compose.activity.setContent { FitTrackTheme {
            FitTrackApp(androidx.lifecycle.viewmodel.compose.viewModel(key = "qa-root", factory = factory),
                authViewModel = { androidx.lifecycle.viewmodel.compose.viewModel(key = "qa-auth", factory = factory) },
                biometricViewModel = { androidx.lifecycle.viewmodel.compose.viewModel(key = "qa-biometrics", factory = factory) })
        } }
    }

    @Test fun protectedTrainerCannotSeePrivateGraphAndPasswordFallbackSignsOut() {
        val fake = Fake(Role.TRAINER, remembered = true)
        show(fake)
        compose.onNodeWithText("Iniciar sesión").assertIsDisplayed()
        compose.onNodeWithText("Mis atletas").assertDoesNotExist()
        compose.onNodeWithText("Olvidar cuenta en este dispositivo").performScrollTo().performClick()
        compose.onNodeWithText("Olvidar cuenta").performClick()
        compose.waitUntil { fake.state.value is SessionState.SignedOut }
        compose.onNodeWithText("Iniciar sesión").assertExists()
    }

    @Test fun activeAthleteRemainsInPrivateNavigationAfterActivityRecreation() {
        assertActiveAfterRecreation(Role.ATHLETE, "Hoy")
    }

    @Test fun activeTrainerRemainsInPrivateNavigationAfterActivityRecreation() {
        assertActiveAfterRecreation(Role.TRAINER, "Atletas")
    }

    private fun assertActiveAfterRecreation(role: Role, destination: String) {
        val fake = Fake(role)
        show(fake)
        compose.onAllNodesWithText(destination).onFirst().assertIsDisplayed()
        compose.activityRule.scenario.recreate()
        show(fake)
        compose.onAllNodesWithText(destination).onFirst().assertIsDisplayed()
        compose.onNodeWithText("Acceder con biometría").assertDoesNotExist()
    }

    @Test fun loginRootAndBackDoNotExposeRetiredRegister() {
        val fake = Fake(Role.ATHLETE)
        show(fake)
        compose.runOnIdle { fake.state.value = SessionState.SignedOut() }
        compose.onNodeWithText("Iniciar sesión").assertExists()
        compose.activityRule.scenario.recreate()
        show(fake)
        compose.onNodeWithText("Iniciar sesión").assertExists()
        compose.onNodeWithText("Crear cuenta", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Código de invitación").assertDoesNotExist()
    }

    @Test fun logoutRemovesPrivateGraph() {
        val fake = Fake(Role.ATHLETE)
        show(fake)
        compose.onAllNodesWithText("Hoy").onFirst().assertIsDisplayed()
        compose.onNodeWithText("Mis atletas").assertDoesNotExist()
        compose.onNodeWithContentDescription("Configuración").assertHasClickAction().performClick()
        compose.onNodeWithText("Configuración").assertIsDisplayed()
        compose.onNodeWithText("Mi identificación").assertDoesNotExist()
        compose.onNodeWithText("Cerrar sesión").performScrollTo().performClick()
        compose.onNodeWithText("Para volver a entrar, necesitarás tu correo y contraseña.").assertIsDisplayed()
        compose.onAllNodesWithText("Cerrar sesión").onLast().performClick()
        compose.waitUntil { fake.state.value is SessionState.SignedOut }
        compose.onNodeWithText("Iniciar sesión").assertExists()
        compose.onNodeWithText("Hoy").assertDoesNotExist()
    }
}
