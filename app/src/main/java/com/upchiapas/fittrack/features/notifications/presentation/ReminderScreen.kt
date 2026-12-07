package com.upchiapas.fittrack.features.notifications.presentation

import android.Manifest
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.upchiapas.fittrack.R
import com.upchiapas.fittrack.core.designsystem.components.*
import com.upchiapas.fittrack.ui.theme.FitTrackColors
import com.upchiapas.fittrack.ui.theme.FitTrackTheme
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.upchiapas.fittrack.core.network.SessionSnapshot
import com.upchiapas.fittrack.features.notifications.data.NoticePublisher
import com.upchiapas.fittrack.features.notifications.data.ReminderPreference
import com.upchiapas.fittrack.features.notifications.data.ReminderWork
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@HiltViewModel
class ReminderViewModel @Inject constructor(
    private val snapshot: SessionSnapshot, private val work: ReminderWork,
    private val publisher: NoticePublisher
) : ViewModel() {
    private val active = snapshot.current
    private val mutable = MutableStateFlow(active?.ownerId?.let(work::read) ?: ReminderPreference())
    val state = mutable.asStateFlow()
    private val error = MutableStateFlow(false)
    val saveFailed = error.asStateFlow()

    fun change(value: ReminderPreference) {
        val owner = active ?: return
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) { work.change(owner, value) }
            if (saved) mutable.value = value
            error.value = !saved
        }
    }

    fun allowed() = publisher.allowed(NoticePublisher.REMINDERS)
}

@Composable
fun ReminderRoute(vm: ReminderViewModel, back: () -> Unit) {
    val context = LocalContext.current
    val preference by vm.state.collectAsStateWithLifecycle()
    val failed by vm.saveFailed.collectAsStateWithLifecycle()
    var allowed by remember { mutableStateOf(vm.allowed()) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) allowed = vm.allowed() }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    ReminderScreen(preference, allowed, back, vm::change) { openNotificationSettings(context) }
    if (failed) AlertDialog(onDismissRequest = back, confirmButton = { TextButton(back) { Text("Volver") } },
        title = { Text("No se pudo guardar el recordatorio") })
}

@Composable
fun NotificationPermissionPrompt() {
    if (Build.VERSION.SDK_INT < 33) return
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("notice_permission", Context.MODE_PRIVATE) }
    var visible by remember { mutableStateOf(!prefs.getBoolean("asked", false) &&
        !NotificationManagerCompat.from(context).areNotificationsEnabled()) }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    fun dismiss() { prefs.edit().putBoolean("asked", true).apply(); visible = false }
    if (visible) AlertDialog(
        onDismissRequest = ::dismiss,
        title = { Text("Activar notificaciones") },
        text = { Text("Activa las notificaciones para recibir avisos sobre tus rutinas, entrenadores y recordatorios de hábitos.") },
        confirmButton = { TextButton({ dismiss(); request.launch(Manifest.permission.POST_NOTIFICATIONS) }) {
            Text("Activar notificaciones")
        } },
        dismissButton = { TextButton(::dismiss) { Text("Ahora no") } }
    )
}

private fun openNotificationSettings(context: Context) {
    context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReminderScreen(preference: ReminderPreference, allowed: Boolean, back: () -> Unit,
                           change: (ReminderPreference) -> Unit, settings: () -> Unit) {
    var selecting by remember { mutableStateOf(false) }
    var requestedTime by remember { mutableStateOf<LocalTime?>(null) }
    val formatted = remember(preference.time) {
        preference.time.format(DateTimeFormatter.ofPattern("h:mm a", Locale.forLanguageTag("es-MX")))
    }
    FitTrackSecondaryScreen("Recordatorio diario", back) {
        Text("Recibe un aviso si tu meta de hábitos sigue pendiente.", color = FitTrackColors.TextSecondary,
            style = MaterialTheme.typography.bodyMedium)
        FitTrackPreferenceCard {
            val status = when {
                !preference.enabled -> "Desactivado"
                !allowed -> "Bloqueado por Android"
                else -> "Activado"
            }
            FitTrackPreferenceRow("Recordatorio de hábitos", status, R.drawable.ic_settings_clock) {
                FitTrackPreferenceSwitch("Recordatorio de hábitos", preference.enabled,
                    { change(preference.copy(enabled = it)) })
            }
            HorizontalDivider()
            FitTrackPreferenceRow("Hora del recordatorio", formatted, R.drawable.ic_settings_calendar,
                onClick = { selecting = true })
        }
        if (requestedTime == preference.time) FitTrackPreferenceNote(
            "Horario actualizado", if (preference.enabled) "Hora del recordatorio: $formatted"
            else "Hora guardada: $formatted. Activa el recordatorio para recibir avisos.",
            Modifier.semantics { liveRegion = LiveRegionMode.Polite }, accent = FitTrackColors.Success
        )
        FitTrackPreferenceNote("Según tu progreso confirmado",
            "FitTrack comprueba el progreso del día. Android puede retrasar el aviso según la batería y la actividad del dispositivo.")
        if (!allowed) FitTrackButton("Abrir ajustes de notificaciones", settings, Modifier.fillMaxWidth())
    }
    if (selecting) {
        val picker = rememberTimePickerState(preference.time.hour, preference.time.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { selecting = false },
            title = { Text("Seleccionar hora") },
            text = { TimeInput(picker) },
            containerColor = FitTrackColors.SurfaceElevated,
            confirmButton = {
                TextButton({
                    val time = LocalTime.of(picker.hour, picker.minute)
                    requestedTime = time.takeIf { it != preference.time }
                    change(preference.copy(time = time))
                    selecting = false
                }, Modifier.heightIn(min = 48.dp)) { Text("Confirmar") }
            },
            dismissButton = {
                TextButton({ selecting = false }, Modifier.heightIn(min = 48.dp)) { Text("Cancelar") }
            }
        )
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable private fun ReminderActivePreview() = FitTrackTheme {
    ReminderScreen(ReminderPreference(true), true, {}, {}, {})
}

@Preview(widthDp = 390, heightDp = 844)
@Composable private fun ReminderOffPreview() = FitTrackTheme {
    ReminderScreen(ReminderPreference(), true, {}, {}, {})
}

@Preview(widthDp = 390, heightDp = 844)
@Composable private fun ReminderBlockedPreview() = FitTrackTheme {
    ReminderScreen(ReminderPreference(true), false, {}, {}, {})
}
