package com.upchiapas.fittrack

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.upchiapas.fittrack.features.biometrics.domain.BiometricAvailability
import com.upchiapas.fittrack.features.biometrics.presentation.BiometricUiState
import com.upchiapas.fittrack.features.biometrics.presentation.BiometricLoginActions
import com.upchiapas.fittrack.ui.theme.FitTrackTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class BiometricScreenTest {
    @get:Rule val rule = createComposeRule()

    @Test fun absentHardwareOffersOnlyPasswordRecovery() {
        var exits = 0
        rule.setContent {
            FitTrackTheme {
                BiometricLoginActions(
                    BiometricUiState(enabled = true, availability = BiometricAvailability.NoHardware),
                    unlock = { error("No compatible hardware") },
                    forget = { exits++ }, loading = false
                )
            }
        }
        rule.onNodeWithText("Acceder con biometría").assertIsNotEnabled()
        rule.onNodeWithText("Olvidar cuenta en este dispositivo").performClick()
        rule.onNodeWithText("Olvidar cuenta").performClick()
        rule.runOnIdle { assertEquals(1, exits) }
    }

    @Test fun keystoreRejectsEncryptionWithoutPromptAuthorization() {
        val context = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        val repository = com.upchiapas.fittrack.features.biometrics.data.KeystoreBiometricRepository(context)
        org.junit.Assume.assumeTrue(repository.availability() == BiometricAvailability.Ready && repository.remembered() == null)
        val account = "instrumentation-" + java.util.UUID.randomUUID()
        try {
            val operation = repository.prepare(account, com.upchiapas.fittrack.features.biometrics.domain.BiometricPurpose.Enable)
            org.junit.Assert.assertTrue(runCatching { repository.seal(operation, account, "test-only", Long.MAX_VALUE) }.isFailure)
            org.junit.Assert.assertNull(repository.remembered())
        } finally {
            repository.forget()
        }
    }

    @Test fun eligibleScreenWaitsForExplicitAction() {
        var requests = 0
        rule.setContent {
            FitTrackTheme {
                Column(Modifier.safeDrawingPadding()) {
                    BiometricLoginActions(
                        BiometricUiState(enabled = true, availability = BiometricAvailability.Ready),
                        unlock = { requests++ },
                        forget = {}, loading = false
                    )
                }
            }
        }
        rule.runOnIdle { assertEquals(0, requests) }
        rule.onNodeWithText("Acceder con biometría").assertIsEnabled().performClick()
        rule.runOnIdle { assertEquals(1, requests) }
    }
}
