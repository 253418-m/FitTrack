package com.upchiapas.fittrack.features.contact.presentation

import android.content.ActivityNotFoundException
import androidx.activity.compose.BackHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import com.upchiapas.fittrack.R
import com.upchiapas.fittrack.features.auth.domain.Role
import com.upchiapas.fittrack.core.designsystem.components.*
import com.upchiapas.fittrack.ui.theme.FitTrackColors
import com.upchiapas.fittrack.ui.theme.FitTrackTheme
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.net.toUri
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.upchiapas.fittrack.features.auth.domain.User
import com.upchiapas.fittrack.features.contact.domain.*

internal fun contactMailIntent() = Intent(
    Intent.ACTION_SENDTO,
    ("mailto:$CONTACT_ADDRESS?subject=" + Uri.encode("Contacto - FitTrack")).toUri()
)

internal fun openContactEmail(launch: (Intent) -> Unit): Boolean = try {
    launch(contactMailIntent())
    true
} catch (_: ActivityNotFoundException) {
    false
} catch (_: SecurityException) {
    false
}

@Composable
internal fun ContactScreen(user: User, vm: ContactViewModel, back: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var emailUnavailable by remember { mutableStateOf(false) }
    ContactScreenContent(
        user, state, back, vm::edit, vm::submit, vm::dismissReceipt,
        resend = { vm.allowResend(); vm.submit() },
        openEmail = { emailUnavailable = !openContactEmail(context::startActivity) },
        emailUnavailable = emailUnavailable,
        copyEmail = {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("Correo de FitTrack", CONTACT_ADDRESS))
        }
    )
}

@Composable
internal fun ContactScreenContent(
    user: User,
    state: ContactUiState,
    back: () -> Unit,
    edit: (ContactDraft) -> Unit,
    submit: () -> Unit,
    dismissReceipt: () -> Unit,
    resend: () -> Unit,
    openEmail: () -> Unit,
    emailUnavailable: Boolean,
    copyEmail: () -> Unit
) {
    var confirmRepeat by remember { mutableStateOf(false) }
    val received = state.result == ContactResult.Received
    val uncertain = state.result == ContactResult.Uncertain
    val editable = !state.busy && !received
    BackHandler(enabled = received, onBack = dismissReceipt)
    FitTrackSecondaryScreen("Contáctame", if (received) dismissReceipt else back, Modifier.imePadding()) {
        Text("¿Cómo podemos ayudarte?", style = MaterialTheme.typography.headlineLarge)
        Text("Envía una duda, sugerencia o reporte a FitTrack Gym. El equipo recibirá los datos de tu cuenta junto con el formulario.",
            style = MaterialTheme.typography.bodyMedium, color = FitTrackColors.TextSecondary)
        ContactStatus(state.result, state.rateLimited)
        if (received) {
            TextButton(dismissReceipt, Modifier.heightIn(min = 48.dp)) { Text("Aceptar") }
        }
        FitTrackPreferenceCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Datos de la cuenta", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Text("Solo lectura", style = MaterialTheme.typography.bodySmall, color = FitTrackColors.TextSecondary)
            }
            FitTrackTextField("Nombre completo", user.name, {}, readOnly = true, externalLabel = true, trailingIcon = { AccountLock() })
            FitTrackTextField("Correo de la cuenta", user.email, {}, readOnly = true, externalLabel = true, trailingIcon = { AccountLock() })
        }
        ContactField(state.draft.subject, "Asunto", "Ej. Duda con el seguimiento de pasos", 120,
            state.showValidation, editable, true) { edit(state.draft.copy(subject = it)) }
        ContactField(state.draft.message, "Mensaje", "Escribe tu consulta, comentario o sugerencia.", 2000,
            state.showValidation, editable, false) { edit(state.draft.copy(message = it)) }
        FitTrackButton("Enviar mensaje", submit, Modifier.fillMaxWidth(),
            enabled = editable && !state.rateLimited && !uncertain, loading = state.busy)
        if (state.busy) Text("Enviando mensaje…", style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        if (uncertain) {
            TextButton({ confirmRepeat = true }, Modifier.heightIn(min = 48.dp)) { Text("Volver a enviar") }
        }

        FitTrackPreferenceCard {
            FitTrackPreferenceRow("Contacto directo por correo", CONTACT_ADDRESS, R.drawable.ic_settings_mail)
            FitTrackButton("Contactar por correo", openEmail, Modifier.fillMaxWidth(),
                variant = FitTrackButtonVariant.Secondary, enabled = !received)
            if (emailUnavailable) {
                Text("No encontramos una aplicación de correo. Puedes copiar la dirección o usar el formulario.",
                    style = MaterialTheme.typography.bodySmall)
                TextButton(copyEmail, Modifier.heightIn(min = 48.dp), enabled = !received) { Text("Copiar correo") }
            }
        }
    }
    if (confirmRepeat) FitTrackDialog(
        "Volver a enviar", "Es posible que ya hayamos recibido tu mensaje. Volver a enviarlo podría generar un duplicado.",
        "Enviar de nuevo", "Cancelar",
        { confirmRepeat = false; resend() }, { confirmRepeat = false }
    )
}

@Composable
private fun AccountLock() {
    Icon(painterResource(R.drawable.ic_settings_lock), null, Modifier.size(18.dp),
        tint = FitTrackColors.TextSecondary)
}

@Composable
private fun ContactField(value: String, label: String, placeholder: String, max: Int,
                         validate: Boolean, enabled: Boolean, singleLine: Boolean, edit: (String) -> Unit) {
    val invalid = validate && !validContactText(value, max)
    FitTrackTextField(
        label, value, edit, placeholder = placeholder, enabled = enabled, externalLabel = true,
        isError = invalid, singleLine = singleLine, minLines = if (singleLine) 1 else 4,
        supportingText = if (invalid) "Escribe de 1 a $max caracteres válidos." else "${contactLength(value)} / $max"
    )
}

@Composable
private fun ContactStatus(result: ContactResult?, limited: Boolean) {
    val text = when (result) {
        null -> return
        ContactResult.Received -> "Recibimos tu mensaje correctamente."
        ContactResult.Invalid -> "Revisa el asunto y el mensaje antes de enviar."
        ContactResult.Expired -> "Tu sesión ha terminado. Inicia sesión nuevamente."
        ContactResult.Forbidden -> "Tu cuenta no tiene permiso para enviar mensajes."
        ContactResult.Offline -> "No pudimos conectarnos. Revisa tu conexión e inténtalo de nuevo."
        ContactResult.Unavailable -> "No pudimos recibir tu mensaje. Inténtalo más tarde."
        ContactResult.Uncertain -> "No pudimos confirmar si tu mensaje se recibió. Es posible que ya se haya enviado."
        is ContactResult.Limited -> if (limited) "Enviaste demasiados mensajes. Espera antes de volver a intentarlo."
            else "Ya puedes volver a enviar tu mensaje."
    }
    val received = result == ContactResult.Received
    FitTrackPreferenceNote(
        if (received) "Mensaje enviado" else "Estado del envío",
        text, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        accent = if (received) FitTrackColors.Success else FitTrackColors.OnPrimaryContainer
    )
}

@Preview(widthDp = 390, heightDp = 930)
@Composable private fun ContactInitialPreview() = ContactPreview(ContactUiState())

@Preview(widthDp = 390, heightDp = 930)
@Composable private fun ContactErrorPreview() =
    ContactPreview(ContactUiState(showValidation = true, result = ContactResult.Invalid))

@Preview(widthDp = 390, heightDp = 930)
@Composable private fun ContactReceivedPreview() = ContactPreview(ContactUiState(result = ContactResult.Received))

@Composable
private fun ContactPreview(state: ContactUiState) = FitTrackTheme {
    ContactScreenContent(User("preview", "Ana López", "ana_lopez", "ana@example.com", Role.ATHLETE),
        state, {}, {}, {}, {}, {}, {}, false, {})
}
