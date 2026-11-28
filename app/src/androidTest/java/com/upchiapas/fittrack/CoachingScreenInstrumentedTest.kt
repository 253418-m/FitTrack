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

class CoachingScreenInstrumentedTest {
    @get:Rule val compose=createComposeRule()
    private val a=PublicMember("athlete","Ana","ana")
    private val t=PublicMember("trainer","Coach","coach")
    private val relation=CoachingRelationship("relationship",a,t,Instant.parse("2026-11-28T07:00:00Z"),null,null,null)
    @Test fun initialDetailDoesNotClaimUnavailable() {
        compose.setContent { FitTrackTheme { TrainerScreen(TrainerState(loading=false),"Detalle del atleta",{},{},{},{_,_->},{},expectedAthleteId="new") } }
        compose.onNodeWithText("Cargando información del atleta...").assertExists()
        compose.onNodeWithText("El vínculo no está disponible. Puedes regresar.").assertDoesNotExist()
    }
    @Test fun loadingDifferentAthleteHidesPreviousResource() {
        compose.setContent { FitTrackTheme { TrainerScreen(TrainerState(loading=false,detail=relation),"Detalle del atleta",{},{},{},{_,_->},{},expectedAthleteId="different") } }
        compose.onNodeWithText(a.name).assertDoesNotExist()
        compose.onNodeWithText("Finalizar vínculo").assertDoesNotExist()
        compose.onNodeWithText("Cargando información del atleta...").assertExists()
    }
    @Test fun confirmedUnavailableHasExplicitMessage() {
        compose.setContent { FitTrackTheme { TrainerScreen(TrainerState(loading=false,detailPhase=DetailPhase.Unavailable),"Detalle del atleta",{},{},{},{_,_->},{}) } }
        compose.onNodeWithText("El vínculo no está disponible. Puedes regresar.").assertExists()
    }
    @Test fun transportErrorIsNotUnavailable() {
        compose.setContent { FitTrackTheme { TrainerScreen(TrainerState(loading=false,loadFailed=true,detailPhase=DetailPhase.Error),"Detalle del atleta",{},{},{},{_,_->},{}) } }
        compose.onNodeWithText("El vínculo no está disponible. Puedes regresar.").assertDoesNotExist()
        compose.onNodeWithText("Actualizar").assertIsEnabled()
    }
    @Test fun identityCopiesFullIdUsingFriendlyText() {
        val id="12345678-1234-4234-8234-123456789abc"
        var clipboard: androidx.compose.ui.platform.ClipboardManager?=null
        compose.setContent { clipboard=androidx.compose.ui.platform.LocalClipboardManager.current; FitTrackTheme { TrainerIdentity(com.upchiapas.fittrack.features.auth.domain.User(id,"Coach","coach","qa@example.com",com.upchiapas.fittrack.features.auth.domain.Role.TRAINER),{}) } }
        compose.onNodeWithText("Copiar ID").performClick()
        compose.runOnIdle { assertEquals(id,clipboard!!.getText()!!.text) }
        compose.onNodeWithText("ID copiado.").assertExists()
        compose.onNodeWithText("Copiar UUID").assertDoesNotExist()
    }
    @Test fun errorKeepsRetryAvailable() {
        var retries=0
        compose.setContent { FitTrackTheme { TrainerScreen(TrainerState(loading=false,loadFailed=true,message="No hay conexión"),"Mis atletas",{retries++},{},{},{_,_->},{}) } }
        compose.onNodeWithText("Actualizar").assertIsEnabled().performClick()
        compose.runOnIdle { assertEquals(1,retries) }
        compose.onNodeWithText("No tienes atletas vinculados.").assertDoesNotExist()
    }
    @Test fun onlyPendingHasActions() {
        val pending=CoachingRequest("request",a,t,RequestStatus.PENDING,relation.startedAt,null)
        val resolved=pending.copy(id="resolved",status=RequestStatus.ACCEPTED,resolvedAt=relation.startedAt)
        compose.setContent { FitTrackTheme { TrainerScreen(TrainerState(loading=false,requests=listOf(pending,resolved)),"Solicitudes recibidas",{},{},{},{_,_->},{}) } }
        compose.onAllNodesWithText("Aceptar").assertCountEquals(1)
        compose.onAllNodesWithText("Rechazar").assertCountEquals(1)
    }
    @Test fun cancellingEndDoesNotMutate() {
        var calls=0
        compose.setContent { FitTrackTheme { TrainerScreen(TrainerState(loading=false,detail=relation),"Detalle del atleta",{},{},{},{_,_->},{calls++}) } }
        compose.onNodeWithText("Finalizar vínculo").performClick()
        compose.onNodeWithText("Cancelar").performClick()
        compose.runOnIdle { assertEquals(0,calls) }
    }
    @Test fun confirmingEndMutatesOnce() {
        var calls=0
        compose.setContent { FitTrackTheme { TrainerScreen(TrainerState(loading=false,detail=relation),"Detalle del atleta",{},{},{},{_,_->},{calls++}) } }
        compose.onNodeWithText("Finalizar vínculo").performClick()
        compose.onNodeWithText("Finalizar",useUnmergedTree=true).performClick()
        compose.runOnIdle { assertEquals(1,calls) }
    }
}
