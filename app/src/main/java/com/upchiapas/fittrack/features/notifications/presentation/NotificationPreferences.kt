package com.upchiapas.fittrack.features.notifications.presentation

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.upchiapas.fittrack.R
import com.upchiapas.fittrack.core.designsystem.components.*
import com.upchiapas.fittrack.features.notifications.data.NoticePublisher
import com.upchiapas.fittrack.ui.theme.FitTrackColors
import com.upchiapas.fittrack.ui.theme.FitTrackTheme

internal enum class NotificationAccess { Allowed, PermissionDenied, AppDisabled }
internal enum class NotificationChannelAccess(val label: String) {
    Allowed("Activados"), Blocked("Bloqueados en Android"),
    Disabled("Desactivados en Android"), Missing("Canal no disponible")
}

internal data class NotificationPreferencesState(
    val access: NotificationAccess,
    val activity: NotificationChannelAccess,
    val reminders: NotificationChannelAccess
)

private fun Context.readNotificationPreferences(): NotificationPreferencesState {
    val manager = getSystemService(NotificationManager::class.java)
    val access = when {
        Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(
            this, Manifest.permission.POST_NOTIFICATIONS
        ) != PackageManager.PERMISSION_GRANTED -> NotificationAccess.PermissionDenied
        !NotificationManagerCompat.from(this).areNotificationsEnabled() -> NotificationAccess.AppDisabled
        else -> NotificationAccess.Allowed
    }
    fun channel(id: String): NotificationChannelAccess = when (access) {
        NotificationAccess.PermissionDenied -> NotificationChannelAccess.Blocked
        NotificationAccess.AppDisabled -> NotificationChannelAccess.Disabled
        NotificationAccess.Allowed -> {
            val channel = manager?.getNotificationChannel(id)
            when {
                channel == null -> NotificationChannelAccess.Missing
                channel.importance == NotificationManager.IMPORTANCE_NONE -> NotificationChannelAccess.Disabled
                else -> NotificationChannelAccess.Allowed
            }
        }
    }
    return NotificationPreferencesState(access, channel(NoticePublisher.ACTIVITY), channel(NoticePublisher.REMINDERS))
}

@Composable
internal fun NotificationPreferencesRoute(back: () -> Unit, reminder: (() -> Unit)?) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var state by remember(context) { mutableStateOf(context.readNotificationPreferences()) }
    var settingsUnavailable by remember { mutableStateOf(false) }
    DisposableEffect(lifecycle, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) state = context.readNotificationPreferences()
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    fun openSettings(channel: String? = null) {
        val appSettings = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        val opened = if (channel == null) false else runCatching {
            context.startActivity(Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                .putExtra(Settings.EXTRA_CHANNEL_ID, channel))
        }.isSuccess
        settingsUnavailable = !opened && runCatching { context.startActivity(appSettings) }.isFailure
    }
    NotificationPreferencesScreen(
        state, back, reminder,
        activitySettings = {
            openSettings(NoticePublisher.ACTIVITY.takeIf {
                state.access == NotificationAccess.Allowed && state.activity != NotificationChannelAccess.Missing
            })
        },
        appSettings = { openSettings() },
        settingsUnavailable = settingsUnavailable
    )
}

@Composable
internal fun NotificationPreferencesScreen(
    state: NotificationPreferencesState,
    back: () -> Unit,
    reminder: (() -> Unit)?,
    activitySettings: () -> Unit,
    appSettings: () -> Unit,
    settingsUnavailable: Boolean = false
) {
    FitTrackSecondaryScreen("Notificaciones", back) {
        Text("Preferencias de notificaciones", style = MaterialTheme.typography.headlineLarge)
        Text("Administra cómo recibes avisos de FitTrack.", color = FitTrackColors.TextSecondary,
            style = MaterialTheme.typography.bodyMedium)
        FitTrackPreferenceCard {
            FitTrackPreferenceRow("Avisos de FitTrack", state.activity.label, R.drawable.ic_settings_bell, activitySettings)
            if (reminder != null) {
                HorizontalDivider()
                FitTrackPreferenceRow("Recordatorio de hábitos",
                    if (state.reminders == NotificationChannelAccess.Allowed) "Opcional · Configura un horario"
                    else state.reminders.label,
                    R.drawable.ic_settings_clock, reminder)
            }
        }
        when (state.access) {
            NotificationAccess.Allowed -> FitTrackPreferenceNote(
                "Permiso de Android concedido", "Puedes administrar los canales desde Ajustes."
            )
            NotificationAccess.PermissionDenied -> FitTrackPreferenceNote(
                "Notificaciones bloqueadas en Android",
                "FitTrack seguirá funcionando. Puedes habilitar el permiso desde Ajustes.",
                accent = FitTrackColors.Warning
            )
            NotificationAccess.AppDisabled -> FitTrackPreferenceNote(
                "Avisos desactivados en Android", "Puedes volver a activarlos desde Ajustes.",
                accent = FitTrackColors.Warning
            )
        }
        FitTrackButton("Abrir Ajustes de Android", appSettings, Modifier.fillMaxWidth(),
            variant = if (state.access == NotificationAccess.Allowed) FitTrackButtonVariant.Secondary else FitTrackButtonVariant.Primary)
        if (settingsUnavailable) Text("No se pudieron abrir los ajustes de notificaciones.",
            color = FitTrackColors.Error)
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun NotificationsPreview() = FitTrackTheme {
    NotificationPreferencesScreen(NotificationPreferencesState(NotificationAccess.Allowed,
        NotificationChannelAccess.Allowed, NotificationChannelAccess.Allowed), {}, {}, {}, {})
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun NotificationsDeniedPreview() = FitTrackTheme {
    NotificationPreferencesScreen(NotificationPreferencesState(NotificationAccess.PermissionDenied,
        NotificationChannelAccess.Blocked, NotificationChannelAccess.Blocked), {}, {}, {}, {})
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun TrainerNotificationsPreview() = FitTrackTheme {
    NotificationPreferencesScreen(NotificationPreferencesState(NotificationAccess.Allowed,
        NotificationChannelAccess.Disabled, NotificationChannelAccess.Allowed), {}, null, {}, {})
}
