package com.upchiapas.fittrack.core.presentation

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.upchiapas.fittrack.R
import com.upchiapas.fittrack.core.designsystem.components.*
import com.upchiapas.fittrack.features.auth.domain.Role
import com.upchiapas.fittrack.features.auth.domain.User
import com.upchiapas.fittrack.features.haptics.domain.VibrationPreference
import com.upchiapas.fittrack.features.haptics.presentation.VibrationOption
import com.upchiapas.fittrack.ui.theme.FitTrackColors
import com.upchiapas.fittrack.ui.theme.FitTrackTheme

@Composable
internal fun SettingsScreen(
    user: User,
    back: () -> Unit,
    notifications: () -> Unit,
    reminder: () -> Unit,
    biometrics: () -> Unit,
    identity: () -> Unit,
    contact: () -> Unit,
    logout: () -> Unit,
    forget: () -> Unit,
    securityBusy: Boolean,
    vibration: @Composable () -> Unit
) {
    val athlete = user.role == Role.ATHLETE
    FitTrackSecondaryScreen("Configuración", back) {
        FitTrackPreferenceCard {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FitTrackAvatar(initialsOf(user.name), size = 44.dp)
                Column(Modifier.weight(1f)) {
                    Text(user.name, style = MaterialTheme.typography.titleMedium)
                    Text("@${user.username}", style = MaterialTheme.typography.bodySmall, color = FitTrackColors.TextSecondary)
                }
                FitTrackChip(if (athlete) "Atleta" else "Entrenador", variant = FitTrackChipVariant.Information)
            }
            Text("Tu tipo de cuenta lo asigna FitTrack Gym.", Modifier.padding(top = 8.dp),
                style = MaterialTheme.typography.bodySmall, color = FitTrackColors.TextSecondary)
        }
        SettingsSectionLabel("NOTIFICACIONES Y EXPERIENCIA")
        FitTrackPreferenceCard {
            FitTrackPreferenceRow("Preferencias de notificaciones", "Alertas de FitTrack", R.drawable.ic_settings_bell, notifications)
            if (athlete) {
                HorizontalDivider()
                FitTrackPreferenceRow("Recordatorio diario", "Aviso de hábitos pendientes", R.drawable.ic_settings_clock, reminder)
            }
            HorizontalDivider()
            vibration()
        }
        SettingsSectionLabel("SEGURIDAD Y HERRAMIENTAS")
        FitTrackPreferenceCard {
            FitTrackPreferenceRow("Configuración biométrica", "Desbloqueo en este dispositivo", R.drawable.ic_biometric, biometrics)
            if (!athlete) {
                HorizontalDivider()
                FitTrackPreferenceRow("Mi identificación", "Tu usuario en el catálogo", R.drawable.ic_nav_trainer, identity)
            }
        }
        SettingsSectionLabel("SOPORTE")
        FitTrackPreferenceCard {
            FitTrackPreferenceRow("Contáctame", "Envía una duda, sugerencia o reporte", R.drawable.ic_settings_mail, contact)
        }
        FitTrackButton("Cerrar sesión", logout, Modifier.fillMaxWidth(), enabled = !securityBusy)
        TextButton(forget, Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = !securityBusy) {
            Text("Olvidar cuenta en este dispositivo", textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun SettingsSectionLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelMedium, color = FitTrackColors.TextSecondary)
}

@Composable
internal fun SignOutDialog(canUnlock: Boolean, confirm: () -> Unit, cancel: () -> Unit) {
    Dialog(onDismissRequest = cancel) {
        Surface(color = FitTrackColors.SurfaceElevated, shape = MaterialTheme.shapes.extraLarge) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(color = FitTrackColors.PrimaryContainer, shape = androidx.compose.foundation.shape.CircleShape) {
                    Box(Modifier.size(60.dp), contentAlignment = Alignment.Center) {
                        Icon(painterResource(R.drawable.ic_settings_exit), null, tint = FitTrackColors.OnPrimaryContainer)
                    }
                }
                Text("¿Cerrar sesión?", style = MaterialTheme.typography.titleLarge)
                Text(
                    if (canUnlock) "Podrás volver a acceder con tu huella mientras tu sesión siga vigente."
                    else "Para volver a entrar, necesitarás tu correo y contraseña.",
                    style = MaterialTheme.typography.bodyMedium, color = FitTrackColors.TextSecondary,
                    textAlign = TextAlign.Center
                )
                FitTrackButton("Cerrar sesión", confirm, Modifier.fillMaxWidth(), variant = FitTrackButtonVariant.Destructive)
                TextButton(cancel, Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text("Cancelar", color = FitTrackColors.TextPrimary)
                }
            }
        }
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun AthleteSettingsPreview() = SettingsPreview(Role.ATHLETE)

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun TrainerSettingsPreview() = SettingsPreview(Role.TRAINER)

@Composable
private fun SettingsPreview(role: Role) {
    FitTrackTheme {
        SettingsScreen(User("preview", "Ana López", "ana_lopez", "ana@example.com", role),
            {}, {}, {}, {}, {}, {}, {}, {}, false) {
            VibrationOption(VibrationPreference("preview", true, true), role == Role.ATHLETE) {}
        }
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun SignOutPreview() = FitTrackTheme { SignOutDialog(false, {}, {}) }
