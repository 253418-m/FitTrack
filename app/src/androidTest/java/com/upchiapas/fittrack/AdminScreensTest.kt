package com.upchiapas.fittrack

import androidx.compose.material3.Surface
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.upchiapas.fittrack.features.admin.domain.*
import com.upchiapas.fittrack.features.admin.presentation.*
import com.upchiapas.fittrack.ui.theme.FitTrackTheme
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class AdminScreensTest {
    @get:Rule val compose = createComposeRule()

    @Test fun summaryShowsDistinctCapacityAndDoesNotCountInvitationsAsAvailable() {
        val data = AdminSummary(8, 2, 6, 3, 1,
            mapOf(SportRole.ATHLETE to Capacity(8, 7, 1, 0, 1), SportRole.TRAINER to Capacity(4, 2, 0, 2, 2)),
            emptyList())
        compose.setContent { FitTrackTheme { Surface {
            AdminSummaryScreen(SummaryState(data, loading = false), "Ana", {}, {}, {})
        } } }
        compose.onNodeWithText("7 de 8").assertExists()
        compose.onNodeWithText("0 disponibles").assertExists()
        compose.onNodeWithText("1 reservas por invitación").assertExists()
        compose.onNodeWithText("2 disponibles").assertExists()
        compose.onNodeWithText("Registrar usuario").assertHasClickAction()
    }

    @Test fun pendingDetailOffersResendAndDesactivateWithoutShowingCredentials() {
        val id = UUID.randomUUID()
        val user = ManagedUser(RecentUser(id, "Ana", SportRole.ATHLETE, AccountStatus.PENDING_ACTIVATION),
            "ana@example.com", null, "MEM-001")
        compose.setContent { FitTrackTheme { Surface {
            AdminDetailScreen(DetailState(id, UserDetail(user, null), loading = false), {}, {}, {}, {}, {})
        } } }
        compose.onNodeWithText("Aún no definido").assertExists()
        compose.onNodeWithText("Sin intento registrado.").assertExists()
        compose.onNodeWithText("Reenviar enlace de activación").assertHasClickAction()
        compose.onNodeWithText("Desactivar cuenta").assertHasClickAction()
        compose.onNodeWithText("Reactivar cuenta").assertDoesNotExist()
    }

    @Test fun listEmptyKeepsFiltersWithoutARegisterButton() {
        compose.setContent { FitTrackTheme { Surface {
            AdminUsersScreen(UsersState(loading = false), {}, {}, {}, {})
        } } }
        compose.onNodeWithText("Sin usuarios").assertExists()
        compose.onNodeWithText("Todos los estados").assertHasClickAction()
        compose.onNodeWithText("Registrar usuario").assertDoesNotExist()
    }

    @Test fun pullDownRefreshesAnEmptyFilteredListWithoutShowingARefreshButton() {
        var requests = 0
        val filter = UserFilter("Ana", SportRole.ATHLETE, AccountStatus.ACTIVE)
        compose.setContent { FitTrackTheme { Surface {
            AdminRefresh(false, { requests++ }) {
                AdminUsersScreen(UsersState(filter = filter, loading = false), {}, {}, {}, {})
            }
        } } }
        compose.onNodeWithText("Sin usuarios").assertExists()
        compose.onNodeWithText("Actualizar", substring = false).assertDoesNotExist()
        compose.onRoot().performTouchInput { swipeDown(startY = height * 0.2f, endY = height * 0.7f) }
        compose.runOnIdle { assertEquals(1, requests) }
        compose.onNodeWithText("Ana").assertExists()
    }
}
