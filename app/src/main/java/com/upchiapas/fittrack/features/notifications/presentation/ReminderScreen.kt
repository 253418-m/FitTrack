package com.upchiapas.fittrack.features.notifications.presentation

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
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
    val accent = Color(0xFFFFB4AB)
    val muted = Color(0xFFB3B3B3)
    val foreground = Color(0xFFF5F5F5)
    val formatted = remember(preference.time) {
        preference.time.format(DateTimeFormatter.ofPattern("h:mm a", Locale.forLanguageTag("es-MX")))
    }
    Column(Modifier.fillMaxSize().background(Color(0xFF141414)).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = back) { Text("‹", color = accent) }
            Text("Recordatorio diario", color = foreground, style = MaterialTheme.typography.titleMedium)
        }
        Text("Recordatorio diario", color = foreground, style = MaterialTheme.typography.headlineMedium)
        Text("Recibe un aviso si tu meta de hábitos sigue pendiente.", color = muted)
        Column(Modifier.fillMaxWidth().background(Color(0xFF202020), RoundedCornerShape(16.dp)).padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("◷", color = accent)
                Column(Modifier.weight(1f)) {
                    Text("Recordatorio de hábitos", color = foreground)
                    Text(if (!preference.enabled) "Desactivado" else if (allowed) "Activado" else "Bloqueado por Android", color = muted)
                }
                Switch(preference.enabled, { change(preference.copy(enabled = it)) },
                    colors = SwitchDefaults.colors(checkedTrackColor = Color(0xFFDC2626)))
            }
            HorizontalDivider(color = Color(0xFF353535))
            TextButton(onClick = { selecting = true }, modifier = Modifier.fillMaxWidth()) {
                Text("▦", color = accent)
                Column(Modifier.padding(start = 10.dp).weight(1f)) {
                    Text("Hora del recordatorio", color = foreground)
                    Text(formatted, color = muted)
                }
                Text("›", color = muted)
            }
        }
        Column(Modifier.fillMaxWidth().background(Color(0xFF292929), RoundedCornerShape(12.dp)).padding(12.dp)) {
            Text("ⓘ  Según tu progreso confirmado", color = accent)
            Text("FitTrack comprueba tu registro antes de enviar el aviso.", color = foreground)
            if (!allowed) TextButton(settings) { Text("Abrir ajustes de notificaciones", color = accent) }
        }
    }
    if (selecting) {
        val picker = rememberTimePickerState(preference.time.hour, preference.time.minute, is24Hour = false)
        AlertDialog(onDismissRequest = { selecting = false }, title = { Text("Hora del recordatorio") },
            text = { TimeInput(picker) },
            confirmButton = { TextButton({ change(preference.copy(time = LocalTime.of(picker.hour, picker.minute))); selecting = false }) { Text("Confirmar") } },
            dismissButton = { TextButton({ selecting = false }) { Text("Cancelar") } })
    }
}

@Preview @Composable private fun ReminderActivePreview() = ReminderScreen(ReminderPreference(true), true, {}, {}, {})
@Preview @Composable private fun ReminderOffPreview() = ReminderScreen(ReminderPreference(), true, {}, {}, {})
@Preview @Composable private fun ReminderBlockedPreview() = ReminderScreen(ReminderPreference(true), false, {}, {}, {})
