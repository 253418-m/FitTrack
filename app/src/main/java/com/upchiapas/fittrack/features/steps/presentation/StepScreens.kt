package com.upchiapas.fittrack.features.steps.presentation

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.upchiapas.fittrack.core.designsystem.components.FitTrackButton
import com.upchiapas.fittrack.features.steps.domain.*
import java.text.NumberFormat
import java.util.Locale

private tailrec fun Context.activity(): Activity? =
    when (this) { is Activity -> this; is ContextWrapper -> baseContext.activity(); else -> null }

@Composable
fun StepRoute(vm: StepViewModel, accountId: String, back: () -> Unit) {
    val current by vm.state.collectAsStateWithLifecycle()
    val state = if (current.scope?.accountId == accountId) current else if(current.scope==null)
        current.copy(observed=0,confirmed=0,summary=null) else StepState(phase=StepPhase.Loading)
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var asked by rememberSaveable { mutableStateOf(false) }
    var denied by rememberSaveable { mutableStateOf(false) }
    var rationale by remember { mutableStateOf(false) }
    fun updateRationale() {
        rationale = Build.VERSION.SDK_INT >= 29 &&
            context.activity()?.shouldShowRequestPermissionRationale(Manifest.permission.ACTIVITY_RECOGNITION) == true
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        asked = true; denied = !granted; updateRationale()
        vm.refresh()
        if (granted) vm.start()
    }
    DisposableEffect(owner) {
        vm.refresh()
        var firstResume = true
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                updateRationale()
                if (firstResume) firstResume = false else vm.refresh()
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    BackHandler(onBack = back)
    StepScreen(state, back, vm::start, vm::stop, vm::refresh, vm::retry, vm::checkResult,
        requestPermission = {
            if (state.available) {
                if (Build.VERSION.SDK_INT >= 29) permission.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                else vm.start()
            }
        },
        openSettings = {
            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:" + context.packageName)))
        },
        permissionDenied = denied && !state.permitted,
        permissionRationale = rationale,
        settingsRequired = asked && denied && !rationale && !state.permitted)
}

@Composable
fun StepScreen(
    state: StepState, back: () -> Unit = {}, start: () -> Unit = {}, stop: () -> Unit = {},
    refresh: () -> Unit = {}, retry: () -> Unit = {}, checkResult: () -> Unit = {},
    requestPermission: () -> Unit = {}, openSettings: () -> Unit = {},
    permissionDenied: Boolean = false, permissionRationale: Boolean = false, settingsRequired: Boolean = false
) {
    val format = remember { NumberFormat.getIntegerInstance(Locale.forLanguageTag("es-MX")) }
    val busy = state.phase == StepPhase.Loading || state.phase == StepPhase.Sending
    val progress = (state.observed.toDouble() / 8000).coerceIn(0.0, 1.0).toFloat()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(back, Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                .semantics { contentDescription = "Volver a Hoy" }) { Text("‹", style = MaterialTheme.typography.headlineMedium) }
            Text("Seguimiento de pasos", style = MaterialTheme.typography.titleLarge)
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.large) {
                    Text(if (state.active) "Seguimiento activo" else "Seguimiento detenido",
                        Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                }
                Text("Pasos observados durante el seguimiento activo", style = MaterialTheme.typography.bodySmall)
                Box(Modifier.size(216.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxSize().testTag("steps-progress"),
                        strokeWidth = 14.dp, trackColor = MaterialTheme.colorScheme.surfaceVariant)
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(format.format(state.observed), style = MaterialTheme.typography.headlineLarge)
                        Text("Pasos observados", style = MaterialTheme.typography.labelMedium)
                        Text("Meta: 8000 pasos")
                    }
                }
                Text("${format.format((8000 - state.observed).coerceAtLeast(0))} pasos restantes")
                Text("Confirmados por el servidor: ${format.format(state.confirmed)}")
                if (state.goalConfirmed) Text("Meta de pasos confirmada", color = MaterialTheme.colorScheme.primary)
                if (state.pending > 0) Text("Pendientes de sincronizar: ${format.format(state.pending)}")
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (state.phase == StepPhase.Sending) Text("Sincronizando pasos…")
                else if (state.phase == StepPhase.Loading) Text("Consultando pasos…")
                if (state.phase == StepPhase.Confirmed && !state.summaryFresh)
                    Text("Pasos confirmados. Resumen pendiente de actualizar.")
            }
        }
        when {
            !state.available -> StepInfo("Sensor no disponible",
                "Este dispositivo no dispone de TYPE_STEP_COUNTER. No se pueden registrar pasos manualmente.")
            !state.permitted -> {
                StepInfo(if (permissionDenied) "Permiso denegado" else "Permiso de actividad requerido",
                    if (permissionRationale) "Permite la actividad física para leer el contador mientras el seguimiento está activo. Puedes detenerlo cuando quieras."
                    else "FitTrack necesita el permiso de actividad física para consultar el contador de pasos.")
                if (settingsRequired) FitTrackButton("Abrir ajustes", openSettings)
                else FitTrackButton("Permitir actividad física", requestPermission, enabled = !busy)
            }
        }
        if (state.active) FitTrackButton("Detener seguimiento", stop)
        else FitTrackButton("Iniciar seguimiento", start, enabled = state.available && state.permitted &&
            state.foreground && state.scope != null && state.summaryFresh && !busy && state.phase != StepPhase.NeedsReview)
        state.error?.let { StepInfo(if (state.phase == StepPhase.NeedsReview) "Resultado incierto o en conflicto" else "Información de sincronización", it) }
        if (state.phase == StepPhase.NeedsReview) {
            FitTrackButton("Comprobar resultado", checkResult, enabled = !busy)
            if (state.reviewReady) FitTrackButton("Revisé el estado; reintentar sincronización", retry, enabled = !busy)
        } else {
            if (state.pending > 0) FitTrackButton("Sincronizar pasos", retry, enabled = !busy)
            if (state.phase == StepPhase.Error || !state.summaryFresh)
                FitTrackButton("Reintentar consulta", refresh, enabled = !busy)
        }
        StepInfo("Solo durante el seguimiento activo",
            "Al pasar a segundo plano se detiene el sensor. Los intervalos sin seguimiento no se cuentan.")
        StepInfo("Confirmación remota",
            "El hábito y las rachas se actualizan con datos del servidor. Una observación local no confirma el cumplimiento.")
    }
}

@Composable
private fun StepInfo(title: String, body: String) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(body, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
