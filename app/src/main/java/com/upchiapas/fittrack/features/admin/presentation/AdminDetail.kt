package com.upchiapas.fittrack.features.admin.presentation

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.upchiapas.fittrack.R
import com.upchiapas.fittrack.core.designsystem.components.*
import com.upchiapas.fittrack.features.admin.domain.AccountAction
import com.upchiapas.fittrack.features.auth.domain.User
import com.upchiapas.fittrack.ui.theme.FitTrackColors

@Composable
internal fun AdminDetailScreen(
    state: DetailState, retry: () -> Unit, start: (AccountAction) -> Unit,
    reason: (String) -> Unit, confirm: () -> Unit, dismiss: () -> Unit
) = AdminColumn {
    state.message?.let { Text(it) }
    val detail = state.data
    val error = state.error
    if (error != null) AdminErrorState(error, retry)
    when {
        state.loading && !state.refreshing -> AdminLoading()
        detail != null -> {
            val user = detail.user
            UserCard(user)
            Text("Información de la cuenta", style = MaterialTheme.typography.titleSmall)
            FitTrackCard {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Secondary("Nombre de usuario")
                    Text(user.username ?: "Aún no definido")
                    HorizontalDivider()
                    Secondary("Último intento de correo")
                    Text(detail.mail.label())
                }
            }
            Text("Acciones de la cuenta", style = MaterialTheme.typography.titleSmall)
            user.account.status.actions().forEach { action ->
                FitTrackButton(action.label(), { start(action) }, Modifier.fillMaxWidth(),
                    variant = action.variant(), enabled = !state.loading && !state.submitting && error == null)
            }
            state.dialog?.let { dialog ->
                AccountActionDialog(dialog, user.account.name, user.email, state.submitting, reason, confirm, dismiss)
            }
        }
    }
}

@Composable
private fun AccountActionDialog(
    state: ActionState, name: String, email: String, busy: Boolean,
    reason: (String) -> Unit, confirm: () -> Unit, dismiss: () -> Unit
) {
    val action = state.action
    if (action == AccountAction.Resend && !busy && state.error == null) {
        FitTrackDialog(
            "¿Reenviar enlace?", "Se enviará un nuevo enlace a $email. El anterior dejará de funcionar y el nuevo vence en 24 horas.",
            "Reenviar enlace", "Cancelar", confirm, dismiss
        )
        return
    }
    val title = when (action) {
        AccountAction.Resend -> "¿Reenviar enlace?"
        AccountAction.Deactivate -> "¿Desactivar cuenta?"
        AccountAction.Reactivate -> "¿Reactivar cuenta?"
    }
    val explanation = when (action) {
        AccountAction.Resend -> "El enlace anterior dejará de funcionar. El nuevo vence en 24 horas."
        AccountAction.Deactivate -> "$name perderá el acceso y su sesión dejará de ser válida. Se cerrarán sus vínculos activos y se conservará el historial."
        AccountAction.Reactivate -> "Si hay cupo, $name volverá a tener acceso o quedará pendiente de activación. No se enviará un correo automáticamente."
    }
    Dialog(dismiss, properties = DialogProperties(dismissOnBackPress = !busy, dismissOnClickOutside = !busy)) {
        Surface(color = FitTrackColors.SurfaceElevated, shape = MaterialTheme.shapes.extraLarge) {
            Column(
                Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(title, style = MaterialTheme.typography.headlineSmall)
                Text(explanation)
                if (action != AccountAction.Resend) {
                    FitTrackTextField(
                        "Motivo (obligatorio)", state.reason, reason,
                        modifier = Modifier.heightIn(min = 106.dp),
                        supportingText = "De 1 a 500 caracteres",
                        singleLine = false, enabled = !busy
                    )
                }
                state.error?.let { InlineAdminError(it) }
                FitTrackButton(action.label(), confirm, Modifier.fillMaxWidth(), action.variant(), !busy, busy)
                TextButton(dismiss, Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = !busy) {
                    Text("Cancelar")
                }
            }
        }
    }
}

@Composable
internal fun AdminSettingsScreen(user: User, contact: () -> Unit, security: @Composable () -> Unit = {}, logout: () -> Unit) = AdminColumn {
    FitTrackPreferenceCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FitTrackAvatar(initialsOf(user.name), size = 44.dp)
            Column(Modifier.weight(1f)) {
                Text(user.name, style = MaterialTheme.typography.titleMedium)
                Secondary("@${user.username}")
            }
        }
        FitTrackChip("Administrador", variant = FitTrackChipVariant.Information)
    }
    security()
    Secondary("SOPORTE")
    FitTrackPreferenceCard {
        FitTrackPreferenceRow("Contáctame", "Envía una duda, sugerencia o reporte", R.drawable.ic_settings_mail, contact)
    }
    FitTrackButton("Cerrar sesión", logout, Modifier.fillMaxWidth())
}

private fun AccountAction.variant() =
    if (this == AccountAction.Deactivate) FitTrackButtonVariant.Destructive else FitTrackButtonVariant.Primary

private fun AccountAction.label() = when (this) {
    AccountAction.Resend -> "Reenviar enlace de activación"
    AccountAction.Deactivate -> "Desactivar cuenta"
    AccountAction.Reactivate -> "Reactivar cuenta"
}
