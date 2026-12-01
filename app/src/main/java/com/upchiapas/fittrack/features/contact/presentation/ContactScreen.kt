package com.upchiapas.fittrack.features.contact.presentation

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.net.toUri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.upchiapas.fittrack.core.designsystem.components.FitTrackButton
import com.upchiapas.fittrack.core.designsystem.components.FitTrackButtonVariant
import com.upchiapas.fittrack.core.designsystem.components.FitTrackDialog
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
    var confirmRepeat by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = back, modifier = Modifier.heightIn(min = 48.dp)) { Text("‹ Volver") }
            Text("Contáctame", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 10.dp))
        }
        Text("¿Cómo podemos ayudarte?", style = MaterialTheme.typography.headlineMedium)
        Text("El equipo de FitTrack recibirá los datos de tu cuenta y lo que escribas en este formulario.")
        ContactStatus(state.result, state.rateLimited)

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Datos de la cuenta · Solo lectura", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(user.name, {}, Modifier.fillMaxWidth(), readOnly = true, label = { Text("Nombre completo") })
                OutlinedTextField(user.email, {}, Modifier.fillMaxWidth(), readOnly = true, label = { Text("Correo de la cuenta") })
            }
        }
        ContactField(state.draft.subject, "Asunto", 120, state.showValidation, !state.busy, true) {
            vm.edit(state.draft.copy(subject = it))
        }
        ContactField(state.draft.message, "Mensaje", 2000, state.showValidation, !state.busy, false) {
            vm.edit(state.draft.copy(message = it))
        }
        val uncertain = state.result == ContactResult.Uncertain
        FitTrackButton("Enviar mensaje", vm::submit, modifier = Modifier.fillMaxWidth(),
            enabled = !state.busy && !state.rateLimited && !uncertain, loading = state.busy)
        if (uncertain) {
            TextButton({ confirmRepeat = true }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Volver a enviar") }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Contacto directo por correo", style = MaterialTheme.typography.titleMedium)
                FitTrackButton("Contactar por correo", {
                    emailUnavailable = !openContactEmail(context::startActivity)
                }, modifier = Modifier.fillMaxWidth(), variant = FitTrackButtonVariant.Secondary)
                if (emailUnavailable) {
                    Text("No encontramos una aplicación de correo. Puedes copiar la dirección o usar el formulario.")
                    TextButton({
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("Correo de FitTrack", CONTACT_ADDRESS))
                    }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Copiar correo") }
                }
            }
        }
    }
    if (state.result == ContactResult.Received) {
        AlertDialog(
            onDismissRequest = vm::dismissReceipt,
            title = { Text("¡Mensaje enviado correctamente!") },
            text = { Text("Hemos recibido tu mensaje. Gracias por contactar al equipo de FitTrack.") },
            confirmButton = { TextButton(onClick = vm::dismissReceipt) { Text("Aceptar") } }
        )
    }
    if (confirmRepeat) FitTrackDialog(
        "Volver a enviar", "Es posible que ya hayamos recibido tu mensaje. Volver a enviarlo podría generar un duplicado.",
        "Enviar de nuevo", "Cancelar",
        { confirmRepeat = false; vm.allowResend(); vm.submit() }, { confirmRepeat = false }
    )
}

@Composable
private fun ContactField(value: String, label: String, max: Int, validate: Boolean,
                         enabled: Boolean, singleLine: Boolean, edit: (String) -> Unit) {
    val invalid = validate && !validContactText(value, max)
    OutlinedTextField(value, edit, Modifier.fillMaxWidth(), enabled = enabled,
        isError = invalid, label = { Text(label) }, singleLine = singleLine, minLines = if (singleLine) 1 else 4,
        supportingText = {
            Text(if (invalid) "Escribe de 1 a $max caracteres válidos." else "${contactLength(value)} / $max")
        })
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
    Text(text, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
}
