package com.upchiapas.fittrack.features.auth.presentation

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import com.upchiapas.fittrack.R
import com.upchiapas.fittrack.features.biometrics.presentation.BiometricLoginActions
import com.upchiapas.fittrack.features.biometrics.presentation.BiometricUiState
import com.upchiapas.fittrack.features.biometrics.domain.BiometricAvailability
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import com.upchiapas.fittrack.ui.theme.FitTrackColors
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import com.upchiapas.fittrack.features.auth.domain.*
import com.upchiapas.fittrack.core.designsystem.components.*
import com.upchiapas.fittrack.ui.theme.FitTrackTheme

fun AuthError.message(): String = when(this) {
    AuthError.InvalidInvitation -> "Invitación no válida. Solicita ayuda al gimnasio."
    AuthError.CapacityReached -> "No hay cupo disponible para completar el registro."
    AuthError.InvalidCredentials -> "Correo o contraseña incorrectos."
    AuthError.Expired -> "Tu sesión ha terminado. Inicia sesión nuevamente."
    AuthError.UsernameConflict -> "Este nombre de usuario ya está registrado."
    AuthError.EmailConflict -> "Este correo ya está registrado."
    AuthError.Validation -> "Revisa los campos: correo válido y contraseñas coincidentes dentro de los límites indicados."
    AuthError.Forbidden -> "No tienes permiso para realizar esta operación."
    AuthError.Offline -> "No pudimos conectarnos. Inténtalo de nuevo."
    AuthError.Timeout -> "No pudimos conectarnos. Inténtalo de nuevo."
    AuthError.Unavailable -> "No pudimos conectarnos. Inténtalo de nuevo más tarde."
    AuthError.InvalidResponse -> "Algo salió mal. Inténtalo de nuevo."
    AuthError.Storage -> "No pudimos mantener tu sesión segura. Inicia sesión nuevamente."
    AuthError.RateLimited -> "Demasiados intentos. Espera un momento e inténtalo de nuevo."
    AuthError.Unexpected -> "Algo salió mal. Inténtalo de nuevo."
}
@Composable
fun AuthScreen(state: AuthUiState, registration: Boolean, onLogin: (LoginInput) -> Unit, onRegister: (RegisterInput) -> Unit, onSubmit: () -> Unit, onSwitch: () -> Unit, sessionError: AuthError? = null, biometricBusy: Boolean = false,
               biometricActions: @Composable () -> Unit = {}) {
    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (registration) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onSwitch, enabled = !state.loading && !biometricBusy, modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).background(FitTrackColors.Surface, RoundedCornerShape(12.dp))) { Icon(painterResource(R.drawable.ic_auth_back), contentDescription = "Volver al inicio de sesión", tint = FitTrackColors.OnPrimaryContainer) }
                Text("FitTrack Gym", style = MaterialTheme.typography.titleMedium)
            }
            Text("Crear cuenta", style = MaterialTheme.typography.headlineLarge)
            Text("Usa el código de invitación que te entregó FitTrack Gym.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Spacer(Modifier.height(36.dp))
            FitTrackBrandMark(size = 60.dp)
            Text("FitTrack", style = MaterialTheme.typography.headlineLarge)
            Text("Tus rutinas y hábitos, sin ruido.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(20.dp))
        }
        (state.error ?: sessionError)?.let {
            Text(it.message(), color = FitTrackColors.OnPrimaryContainer, style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.fillMaxWidth().background(FitTrackColors.PrimaryContainer, RoundedCornerShape(12.dp)).semantics { liveRegion = LiveRegionMode.Polite }.padding(16.dp))
        }
        val r = state.register
        val touched = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateMapOf<String, Boolean>() }
        val errors = AuthValidation.registrationErrors(r)
        fun fieldError(key: String) = if (touched[key] == true) errors[key] else null
        if (registration) {
            // Inline feedback uses the same rules as the ViewModel and use case.
            val values = listOf("invitationCode" to r.invitationCode, "name" to r.name, "username" to r.username, "email" to r.email, "password" to r.password, "confirmation" to r.confirmation)
            androidx.compose.runtime.LaunchedEffect(r) { values.filter { it.second.isNotEmpty() }.forEach { touched[it.first] = true } }
        }
        if (registration) {
            FitTrackTextField("Código de invitación", r.invitationCode, { onRegister(r.copy(invitationCode = it)) }, enabled = !state.loading, supportingText = fieldError("invitationCode") ?: "Código individual proporcionado por FitTrack Gym", isError = fieldError("invitationCode") != null)
            FitTrackTextField("Nombre completo", r.name, { onRegister(r.copy(name = it)) }, enabled = !state.loading, supportingText = fieldError("name") ?: "De 1 a 100 caracteres", isError = fieldError("name") != null)
            FitTrackTextField("Nombre de usuario", r.username, { onRegister(r.copy(username = it)) }, enabled = !state.loading, supportingText = fieldError("username") ?: "3–30: letras ASCII, números, punto y guion bajo", isError = fieldError("username") != null)
        }
        FitTrackTextField("Correo electrónico", if (registration) r.email else state.login.email,
            { if (registration) onRegister(r.copy(email = it)) else onLogin(state.login.copy(email = it)) },
            enabled = !state.loading, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), isError = registration && fieldError("email") != null, supportingText = if (registration) fieldError("email") else null)
        FitTrackPasswordField("Contraseña", if (registration) r.password else state.login.password,
            { if (registration) onRegister(r.copy(password = it)) else onLogin(state.login.copy(password = it)) },
            enabled = !state.loading, supportingText = if (registration) fieldError("password") ?: "De 8 a 128 caracteres" else null, isError = registration && fieldError("password") != null)
        if (registration) FitTrackPasswordField("Confirmar contraseña", r.confirmation, { onRegister(r.copy(confirmation = it)) }, enabled = !state.loading,
            isError = r.confirmation.isNotEmpty() && r.confirmation != r.password, supportingText = fieldError("confirmation"))
        FitTrackButton(if (registration) "Crear cuenta" else "Iniciar sesión",
            onSubmit, Modifier.fillMaxWidth(), enabled = !biometricBusy && (if (registration) AuthValidation.valid(r) else AuthValidation.valid(state.login)), loading = state.loading)
        if (!registration) biometricActions()
        TextButton(onClick = onSwitch, enabled = !state.loading && !biometricBusy, modifier = Modifier.align(Alignment.CenterHorizontally).heightIn(min = 48.dp)) { Text(if (registration) "Ya tengo cuenta: iniciar sesión" else "¿No tienes cuenta? Crear cuenta") }
    }
}
@Composable
fun SessionScreen(restoring: Boolean, error: AuthError? = null, onRetry: () -> Unit = {}, onLogout: () -> Unit = {}) {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        FitTrackStateContent(if (restoring) FitTrackState.Loading else FitTrackState.Error,
            if (restoring) "Iniciando sesión" else "No pudimos validar tu sesión",
            if (restoring) "Comprobando tu sesión…" else error?.message().orEmpty(),
            actionLabel = if (restoring) null else "Reintentar", onAction = onRetry)
        if (!restoring) FitTrackButton("Cerrar sesión", onLogout)
    }
}
@Preview @Composable private fun LoginPreview() { FitTrackTheme { Surface(color = MaterialTheme.colorScheme.background) { AuthScreen(AuthUiState(), false, {}, {}, {}, {}) } } }
@Preview @Composable private fun LoginLoadingPreview() { FitTrackTheme { Surface(color = MaterialTheme.colorScheme.background) { AuthScreen(AuthUiState(loading = true), false, {}, {}, {}, {}) } } }
@Preview @Composable private fun LoginErrorPreview() { FitTrackTheme { Surface(color = MaterialTheme.colorScheme.background) { AuthScreen(AuthUiState(error = AuthError.InvalidCredentials), false, {}, {}, {}, {}) } } }
@Preview @Composable private fun RegisterConflictPreview() { FitTrackTheme { Surface(color = MaterialTheme.colorScheme.background) { AuthScreen(AuthUiState(error = AuthError.EmailConflict), true, {}, {}, {}, {}) } } }
@Preview @Composable private fun RegisterValidationPreview() { FitTrackTheme { Surface(color = MaterialTheme.colorScheme.background) { AuthScreen(AuthUiState(error = AuthError.Validation), true, {}, {}, {}, {}) } } }
@Preview @Composable private fun RestorePreview() { FitTrackTheme { Surface(color = MaterialTheme.colorScheme.background) { SessionScreen(true) } } }
@Preview @Composable private fun ConnectionPreview() { FitTrackTheme { Surface(color = MaterialTheme.colorScheme.background) { SessionScreen(false, AuthError.Offline) } } }
@Preview @Composable private fun ExpiredPreview() { FitTrackTheme { Surface(color = MaterialTheme.colorScheme.background) { AuthScreen(AuthUiState(), false, {}, {}, {}, {}, AuthError.Expired) } } }
@Preview @Composable private fun LogoutPreview() { FitTrackTheme { FitTrackDialog("Cerrar sesión", "¿Quieres cerrar tu sesión en este dispositivo?", "Cerrar sesión", "Cancelar", {}, {}) } }

@Preview @Composable private fun BiometricLoginPreview() { FitTrackTheme { Surface(color = MaterialTheme.colorScheme.background) { AuthScreen(AuthUiState(), false, {}, {}, {}, {}) { BiometricLoginActions(BiometricUiState(enabled = true, availability = BiometricAvailability.Ready), {}, {}, false) } } } }
@Preview @Composable private fun GymRegisterPreview() { FitTrackTheme { Surface(color = MaterialTheme.colorScheme.background) { AuthScreen(AuthUiState(), true, {}, {}, {}, {}) } } }
