package com.upchiapas.fittrack.features.auth.presentation

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import com.upchiapas.fittrack.features.biometrics.presentation.BiometricLoginActions
import com.upchiapas.fittrack.features.biometrics.presentation.BiometricUiState
import com.upchiapas.fittrack.features.biometrics.domain.BiometricAvailability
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
    AuthError.CapacityReached -> "No hay cupo disponible para completar el registro."
    AuthError.InvalidCredentials -> "Correo o contraseña incorrectos."
    AuthError.Expired -> "Tu sesión ha terminado. Inicia sesión nuevamente."
    AuthError.UsernameConflict -> "Este nombre de usuario ya está registrado."
    AuthError.EmailConflict -> "Este correo ya está registrado."
    AuthError.Validation -> "Introduce un correo válido y tu contraseña."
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
fun AuthScreen(
    state: AuthUiState,
    onLogin: (LoginInput) -> Unit,
    onSubmit: () -> Unit,
    sessionError: AuthError? = null,
    biometricBusy: Boolean = false,
    biometricActions: @Composable () -> Unit = {}
) {
    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Spacer(Modifier.height(36.dp))
        FitTrackBrandMark(size = 60.dp)
        Text("FitTrack", style = MaterialTheme.typography.headlineLarge)
        Text("Tus rutinas y hábitos, sin ruido.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(20.dp))
        (state.error ?: sessionError)?.let {
            Text(it.message(), color = FitTrackColors.OnPrimaryContainer, style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.fillMaxWidth().background(FitTrackColors.PrimaryContainer, RoundedCornerShape(12.dp)).semantics { liveRegion = LiveRegionMode.Polite }.padding(16.dp))
        }
        FitTrackTextField("Correo electrónico", state.login.email,
            { onLogin(state.login.copy(email = it)) }, enabled = !state.loading,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
        FitTrackPasswordField("Contraseña", state.login.password,
            { onLogin(state.login.copy(password = it)) }, enabled = !state.loading)
        FitTrackButton("Iniciar sesión", onSubmit, Modifier.fillMaxWidth(),
            enabled = !biometricBusy && AuthValidation.valid(state.login), loading = state.loading)
        biometricActions()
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
@Preview @Composable private fun LoginPreview() { FitTrackTheme { Surface(color = MaterialTheme.colorScheme.background) { AuthScreen(AuthUiState(), {}, {}) } } }
@Preview @Composable private fun LoginLoadingPreview() { FitTrackTheme { Surface(color = MaterialTheme.colorScheme.background) { AuthScreen(AuthUiState(loading = true), {}, {}) } } }
@Preview @Composable private fun LoginErrorPreview() { FitTrackTheme { Surface(color = MaterialTheme.colorScheme.background) { AuthScreen(AuthUiState(error = AuthError.InvalidCredentials), {}, {}) } } }
@Preview @Composable private fun RestorePreview() { FitTrackTheme { Surface(color = MaterialTheme.colorScheme.background) { SessionScreen(true) } } }
@Preview @Composable private fun ConnectionPreview() { FitTrackTheme { Surface(color = MaterialTheme.colorScheme.background) { SessionScreen(false, AuthError.Offline) } } }
@Preview @Composable private fun ExpiredPreview() { FitTrackTheme { Surface(color = MaterialTheme.colorScheme.background) { AuthScreen(AuthUiState(), {}, {}, AuthError.Expired) } } }
@Preview @Composable private fun LogoutPreview() { FitTrackTheme { FitTrackDialog("Cerrar sesión", "¿Quieres cerrar tu sesión en este dispositivo?", "Cerrar sesión", "Cancelar", {}, {}) } }

@Preview @Composable private fun BiometricLoginPreview() { FitTrackTheme { Surface(color = MaterialTheme.colorScheme.background) { AuthScreen(AuthUiState(), {}, {}) { BiometricLoginActions(BiometricUiState(enabled = true, availability = BiometricAvailability.Ready), {}, {}, false) } } } }
