package com.upchiapas.fittrack.features.biometrics.presentation

import android.content.Intent
import androidx.compose.ui.tooling.preview.Preview
import com.upchiapas.fittrack.R
import com.upchiapas.fittrack.core.designsystem.components.*
import com.upchiapas.fittrack.ui.theme.FitTrackColors
import com.upchiapas.fittrack.ui.theme.FitTrackTheme
import android.os.Build
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.upchiapas.fittrack.features.biometrics.data.KeystoreOperation
import com.upchiapas.fittrack.features.biometrics.domain.*

@Composable
internal fun BiometricHost(vm: BiometricViewModel, initializing: Boolean, authenticated: Boolean) {
    val state by vm.state.collectAsStateWithLifecycle()
    val host = LocalActivity.current as? FragmentActivity
    val secure = initializing || !authenticated || state.busy
    DisposableEffect(host) {
        if (Build.VERSION.SDK_INT >= 33) host?.setRecentsScreenshotEnabled(false)
        onDispose { }
    }
    DisposableEffect(host, secure) {
        val flag = WindowManager.LayoutParams.FLAG_SECURE
        val hadFlag = host?.window?.attributes?.flags?.and(flag) == flag
        if (secure && !hadFlag) host?.window?.addFlags(flag)
        onDispose { if (secure && !hadFlag) host?.window?.clearFlags(flag) }
    }
    DisposableEffect(host, vm) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> vm.cancelPrompt()
                Lifecycle.Event.ON_RESUME -> vm.refreshAvailability()
                else -> Unit
            }
        }
        host?.lifecycle?.addObserver(observer)
        onDispose { host?.lifecycle?.removeObserver(observer) }
    }
    state.request?.let { BiometricPromptEffect(host, it, vm) }
}

@Composable
private fun BiometricPromptEffect(host: FragmentActivity?, request: BiometricRequest, vm: BiometricViewModel) {
    DisposableEffect(host, request) {
        val operation = request.operation as? KeystoreOperation
        var prompt: BiometricPrompt? = null
        if (host == null || operation == null) {
            vm.fail(request, BiometricFailure.Failed)
        } else {
            try {
                prompt = BiometricPrompt(host, androidx.core.content.ContextCompat.getMainExecutor(host),
                    object : BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                            if (result.cryptoObject?.cipher === operation.cipher) vm.complete(request)
                            else vm.fail(request, BiometricFailure.Failed)
                        }

                        override fun onAuthenticationError(code: Int, message: CharSequence) {
                            val failure = when (code) {
                                BiometricPrompt.ERROR_NEGATIVE_BUTTON,
                                BiometricPrompt.ERROR_USER_CANCELED,
                                BiometricPrompt.ERROR_CANCELED -> BiometricFailure.Cancelled
                                BiometricPrompt.ERROR_LOCKOUT,
                                BiometricPrompt.ERROR_LOCKOUT_PERMANENT -> BiometricFailure.LockedOut
                                else -> BiometricFailure.Failed
                            }
                            vm.fail(request, failure)
                        }
                        // Android keeps the prompt open on a single unrecognized scan.
                    })
                val info = BiometricPrompt.PromptInfo.Builder()
                    .setTitle(if (request.purpose == BiometricPurpose.Enable) "Activar acceso biométrico" else "Desbloquear FitTrack")
                    .setSubtitle("Confirma tu identidad para continuar.")
                    .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
                    .setNegativeButtonText("Cancelar")
                    .build()
                prompt.authenticate(info, BiometricPrompt.CryptoObject(operation.cipher))
            } catch (_: Exception) {
                vm.fail(request, BiometricFailure.Failed)
            }
        }
        onDispose {
            vm.fail(request, BiometricFailure.Cancelled)
            prompt?.cancelAuthentication()
        }
    }
}

@Composable
internal fun BiometricSettings(vm: BiometricViewModel, back: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    BiometricSettingsContent(state, back) {
        if (it) vm.request(BiometricPurpose.Enable) else vm.disable()
    }
}

@Composable
internal fun BiometricSettingsContent(state: BiometricUiState, back: () -> Unit, change: (Boolean) -> Unit) {
    FitTrackSecondaryScreen("Biometría", back) {
        Text("Configuración biométrica", style = MaterialTheme.typography.headlineLarge)
        Text("Desbloquea FitTrack con la biometría de este dispositivo.",
            style = MaterialTheme.typography.bodyMedium, color = FitTrackColors.TextSecondary)
        FitTrackPreferenceCard {
            FitTrackPreferenceRow(
                "Desbloqueo biométrico",
                if (state.enabled) "Activado" else "Desactivado",
                R.drawable.ic_biometric
            ) {
                FitTrackPreferenceSwitch("Desbloqueo biométrico", state.enabled, change,
                    enabled = !state.busy && (state.enabled || state.availability == BiometricAvailability.Ready))
            }
            if (state.working) LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        if (state.availability != BiometricAvailability.Ready) {
            FitTrackPreferenceCard { BiometricAvailabilityMessage(state.availability) }
        }
        state.failure?.let {
            FitTrackPreferenceNote("Acceso biométrico", it.userMessage(), accent = FitTrackColors.Error)
        }
        FitTrackPreferenceNote("Protección de la sesión",
            "Si tu sesión vence, vuelve a iniciar sesión con tu correo y contraseña de FitTrack.")
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun BiometricsEnabledPreview() = FitTrackTheme {
    BiometricSettingsContent(BiometricUiState(enabled = true, availability = BiometricAvailability.Ready), {}, {})
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun BiometricsUnavailablePreview() = FitTrackTheme {
    BiometricSettingsContent(BiometricUiState(availability = BiometricAvailability.NoHardware), {}, {})
}

@Composable
internal fun BiometricLoginActions(state: BiometricUiState, unlock: () -> Unit, forget: () -> Unit, loading: Boolean) {
    var confirmForget by remember { mutableStateOf(false) }
    FitTrackButton("Acceder con biometría", unlock, enabled = !state.busy && !loading &&
        state.availability == BiometricAvailability.Ready && state.failure != BiometricFailure.InvalidKey,
        modifier = Modifier.fillMaxWidth(), icon = {
            Icon(androidx.compose.ui.res.painterResource(com.upchiapas.fittrack.R.drawable.ic_biometric),
                contentDescription = null, modifier = Modifier.size(20.dp))
        })
    if (state.working) LinearProgressIndicator(Modifier.fillMaxWidth())
    BiometricAvailabilityMessage(state.availability)
    state.failure?.let { Text(it.userMessage()) }
    TextButton({ confirmForget = true }, enabled = !loading && !state.busy,
        modifier = Modifier.heightIn(min = 48.dp)) { Text("Olvidar cuenta en este dispositivo") }
    if (confirmForget) ForgetAccountDialog({ confirmForget = false; forget() }, { confirmForget = false })
}

@Composable
internal fun ForgetAccountDialog(confirm: () -> Unit, cancel: () -> Unit) {
    com.upchiapas.fittrack.core.designsystem.components.FitTrackDialog(
        "Olvidar cuenta en este dispositivo",
        "Se eliminará el acceso guardado en este dispositivo. Para volver a entrar, necesitarás tu correo y contraseña.",
        "Olvidar cuenta", "Cancelar", confirm, cancel, destructive = true
    )
}

@Composable
private fun BiometricAvailabilityMessage(availability: BiometricAvailability) {
    val host = LocalActivity.current
    var settingsFailed by remember { mutableStateOf(false) }
    when (availability) {
        BiometricAvailability.Ready -> Unit
        BiometricAvailability.NoHardware, BiometricAvailability.Unsupported -> Text("Tu dispositivo no admite esta opción.")
        BiometricAvailability.NotEnrolled -> {
            Text("Configura tu huella digital o un método compatible en los ajustes del dispositivo.")
            FitTrackButton("Abrir ajustes", {
                val intent = if (Build.VERSION.SDK_INT >= 30) {
                    Intent(Settings.ACTION_BIOMETRIC_ENROLL).putExtra(
                        Settings.EXTRA_BIOMETRIC_AUTHENTICATORS_ALLOWED, BiometricManager.Authenticators.BIOMETRIC_STRONG
                    )
                } else Intent(Settings.ACTION_SECURITY_SETTINGS)
                settingsFailed = try {
                    if (host != null && intent.resolveActivity(host.packageManager) != null) {
                        host.startActivity(intent)
                        false
                    } else true
                } catch (_: Exception) { true }
            })
            if (settingsFailed) Text("Abre los ajustes de seguridad directamente desde tu dispositivo.")
        }
        BiometricAvailability.Unavailable -> Text("La biometría no está disponible por ahora.")
        BiometricAvailability.SecurityUpdate -> Text("Actualiza el software del dispositivo para usar esta opción.")
        BiometricAvailability.Unknown -> Text("No pudimos comprobar la disponibilidad de la biometría.")
    }
}

private fun BiometricFailure.userMessage() = when (this) {
    BiometricFailure.Cancelled -> "Cancelaste la comprobación de identidad."
    BiometricFailure.LockedOut -> "El dispositivo bloqueó los intentos. Puedes iniciar sesión con tu contraseña."
    BiometricFailure.InvalidKey -> "El acceso biométrico ya no es válido. Inicia sesión con tu contraseña."
    BiometricFailure.Failed -> "No pudimos confirmar tu identidad. Inténtalo nuevamente."
}
