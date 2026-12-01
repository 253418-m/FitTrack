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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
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
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    fun enableTracking() {
        vm.setAutomatic(true)
        if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED)
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        asked = true; denied = !granted; updateRationale()
        vm.refresh()
        if (granted) enableTracking()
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
    StepScreen(state, back, { if (state.permitted) enableTracking() else if (state.available && Build.VERSION.SDK_INT >= 29) permission.launch(Manifest.permission.ACTIVITY_RECOGNITION) }, { vm.setAutomatic(false) }, vm::refresh, vm::retry, vm::checkResult,
        requestPermission = {
            if (state.available) {
                if (Build.VERSION.SDK_INT >= 29) permission.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                else enableTracking()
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
                val statusColor = if (state.active) Color(0xFF08783B) else MaterialTheme.colorScheme.surfaceVariant
                Surface(color = statusColor, shape = MaterialTheme.shapes.large) {
                    Text(
                        when {
                            state.active -> "Seguimiento activo"
                            state.automatic && state.permitted -> "Preparando seguimiento"
                            else -> "Seguimiento desactivado"
                        },
                        Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        color = if (state.active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (state.scope != null) {
                    Box(Modifier.widthIn(max = 216.dp).fillMaxWidth().aspectRatio(1f), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.fillMaxSize().testTag("steps-progress").semantics {
                            contentDescription = "Progreso de pasos del día"
                            progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f)
                        }) {
                            val stroke = 14.dp.toPx()
                            val radius = (size.minDimension - stroke).coerceAtLeast(0f) / 2
                            val red = Color(0xFFDC2626)
                            drawCircle(Color(0xFF535353), radius, style = Stroke(stroke))
                            if (progress == 1f) drawCircle(red, radius, style = Stroke(stroke))
                            else if (progress > 0f) drawArc(
                                red, -90f, progress * 360f, false,
                                topLeft = Offset(center.x - radius, center.y - radius),
                                size = Size(radius * 2, radius * 2),
                                style = Stroke(stroke, cap = StrokeCap.Round)
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            StepSymbol()
                            Text(format.format(state.observed), style = MaterialTheme.typography.headlineLarge)
                            Text("Meta: 8,000 pasos")
                        }
                    }
                    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceVariant) {
                        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StepSymbol(flag = true)
                            Text("${format.format((8000 - state.observed).coerceAtLeast(0))} pasos restantes")
                        }
                    }
                } else if (state.phase != StepPhase.Error) {
                    Text("Cargando tus pasos de hoy…")
                }
                if (state.goalConfirmed) Text("Meta de pasos confirmada", color = MaterialTheme.colorScheme.primary)
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (!state.connected) Text("Sin conexión")
                when {
                    state.phase == StepPhase.Sending -> Text("Sincronizando pasos…")
                    state.phase == StepPhase.Confirmed && state.pending == 0 -> Text("Pasos sincronizados")
                    state.pending > 0 && state.phase == StepPhase.Error -> Text("No se pudieron sincronizar los pasos.")
                    state.pending > 0 -> Text("Pasos guardados en el dispositivo")
                }
            }
        }
        when {
            !state.available -> StepInfo("Sensor no disponible",
                "Este dispositivo no puede contar pasos automáticamente. No es posible registrar los pasos manualmente.")
            !state.permitted -> {
                StepInfo(if (permissionDenied) "Permiso denegado" else "Permiso de actividad requerido",
                    if (permissionRationale) "Permite el acceso a la actividad física para contar tus pasos mientras el seguimiento está activo. Puedes detenerlo cuando quieras."
                    else "FitTrack necesita permiso para contar tus pasos.")
                if (settingsRequired) FitTrackButton("Abrir ajustes", openSettings)
                else FitTrackButton("Permitir actividad física", requestPermission, enabled = !busy)
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Row(Modifier.padding(16.dp).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("Seguimiento automático", style = MaterialTheme.typography.titleMedium)
                    Text("Registra tus pasos durante el día, incluso cuando no estás usando FitTrack.")
                }
                Switch(checked = state.automatic || state.active, onCheckedChange = { if (it) start() else stop() },
                    enabled = state.automatic || state.active || state.available,
                    modifier = Modifier.semantics { contentDescription = "Seguimiento automático" })
            }
        }
        state.error?.let { StepInfo(if (state.phase == StepPhase.NeedsReview) "No pudimos confirmar el resultado" else "Estado de tus pasos", it) }
        if (state.phase == StepPhase.NeedsReview) {
            FitTrackButton("Comprobar resultado", checkResult, enabled = !busy)
            if (state.reviewReady) FitTrackButton("Ya revisé el estado; reintentar", retry, enabled = !busy)
        } else {
            if (state.pending > 0 && state.phase == StepPhase.Error)
                FitTrackButton("Reintentar envío", retry, enabled = !busy)
            if (state.phase == StepPhase.Error && state.pending == 0 || state.phase == StepPhase.Confirmed && !state.summaryFresh)
                FitTrackButton("Actualizar pasos", refresh, enabled = !busy)
        }
    }
}

@Composable
private fun StepSymbol(flag: Boolean = false) {
    val color = MaterialTheme.colorScheme.primary
    Canvas(Modifier.size(if (flag) 16.dp else 24.dp)) {
        fun point(x: Float, y: Float) = Offset(size.width * x, size.height * y)
        fun line(x: Float, y: Float, toX: Float, toY: Float) =
            drawLine(color, point(x, y), point(toX, toY), 2.dp.toPx(), StrokeCap.Round)
        if (flag) {
            line(.25f, .1f, .25f, .9f)
            line(.25f, .15f, .8f, .25f)
            line(.8f, .25f, .8f, .58f)
            line(.8f, .58f, .25f, .48f)
        } else {
            drawCircle(color, size.minDimension * .11f, point(.55f, .13f))
            line(.53f, .34f, .46f, .59f)
            line(.53f, .34f, .7f, .47f)
            line(.7f, .47f, .85f, .48f)
            line(.53f, .34f, .32f, .43f)
            line(.32f, .43f, .3f, .59f)
            line(.46f, .59f, .66f, .73f)
            line(.66f, .73f, .69f, .94f)
            line(.46f, .59f, .31f, .94f)
        }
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
