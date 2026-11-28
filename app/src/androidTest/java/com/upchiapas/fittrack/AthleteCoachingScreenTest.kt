package com.upchiapas.fittrack
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.*
import com.upchiapas.fittrack.features.coaching.presentation.*
import com.upchiapas.fittrack.features.coaching.domain.*
import com.upchiapas.fittrack.ui.theme.FitTrackTheme
import java.time.Instant
class AthleteCoachingScreenTest {
    @get:Rule val compose=createComposeRule()
    @Test fun acceptedHistoryDoesNotClaimCurrentLinkToSameTrainer() {
        val member=PublicMember("t","Coach","coach")
        val request=CoachingRequest("old-request",member,member,RequestStatus.ACCEPTED,Instant.EPOCH,Instant.EPOCH)
        val link=CoachingRelationship("new-link",member,member,Instant.now(),null,null,null)
        compose.setContent { FitTrackTheme { AthleteCoachingScreen(AthleteCoachingState(loading=false,confirmed=true,requests=listOf(request),relationship=link),"Estado de solicitud") } }
        compose.onNodeWithText("Vínculo activo confirmado.").assertDoesNotExist()
        compose.onNodeWithText("Solicitud histórica; consulta Mi entrenador para conocer el vínculo actual.").assertExists()
    }
    @Test fun validLoginRemainsEnabledWithExpiredSessionMessage() {
        compose.setContent { FitTrackTheme {
            com.upchiapas.fittrack.features.auth.presentation.AuthScreen(
                com.upchiapas.fittrack.features.auth.presentation.AuthUiState(login=com.upchiapas.fittrack.features.auth.domain.LoginInput("qa@example.com","test-password")),
                false,{},{},{},{},com.upchiapas.fittrack.features.auth.domain.AuthError.Expired)
        } }
        compose.onNodeWithText("Iniciar sesión").assertIsEnabled()
    }
    @Test fun unknownStateCannotSend() {
        compose.setContent { FitTrackTheme { AthleteCoachingScreen(AthleteCoachingState(loading=false,profile=PublicMember("t","Coach","coach")),"Perfil del entrenador") } }
        compose.onNodeWithText("Enviar solicitud").assertDoesNotExist()
        compose.onNodeWithText("Actualizar").assertIsEnabled()
    }
    @Test fun sendRequiresConfirmation() {
        var calls=0
        compose.setContent { FitTrackTheme { AthleteCoachingScreen(AthleteCoachingState(loading=false,confirmed=true,profile=PublicMember("t","Coach","coach")),"Perfil del entrenador",send={calls++}) } }
        compose.onNodeWithText("Enviar solicitud").performScrollTo().performClick()
        compose.onNodeWithText("Confirmar").performClick()
        compose.runOnIdle { assertEquals(1,calls) }
    }
    @Test fun cancelEndDialogDoesNotMutate() {
        var calls=0
        val member=PublicMember("t","Coach","coach")
        compose.setContent { FitTrackTheme { AthleteCoachingScreen(AthleteCoachingState(loading=false,confirmed=true,relationship=CoachingRelationship("link",member,member,Instant.EPOCH,null,null,null)),"Mi entrenador",finish={calls++}) } }
        compose.onNodeWithText("Finalizar vínculo").performScrollTo().performClick()
        compose.onNodeWithText("Volver",useUnmergedTree=true).let { compose.onAllNodesWithText("Volver").onLast().performClick() }
        compose.runOnIdle { assertEquals(0,calls) }
    }
}
