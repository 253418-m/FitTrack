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
import androidx.compose.foundation.background
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import com.upchiapas.fittrack.R
import com.upchiapas.fittrack.ui.theme.FitTrackColors
import com.upchiapas.fittrack.ui.theme.FitTrackTheme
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
import com.upchiapas.fittrack.core.designsystem.components.*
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
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconButton(
                back, Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    .background(FitTrackColors.Surface, MaterialTheme.shapes.small)
            ) {
                Icon(painterResource(R.drawable.ic_auth_back), "Volver a Hoy", tint = FitTrackColors.OnPrimaryContainer)
            }
            Text("Seguimiento de pasos", style = MaterialTheme.typography.titleMedium)
        }
        FitTrackPreferenceCard {
            Column(
                Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val status = when {
                    state.active -> "Seguimiento activo"
                    state.automatic && state.permitted -> "Preparando seguimiento"
                    !state.available -> "Conteo no disponible"
                    !state.permitted -> "Permiso requerido"
                    else -> "Seguimiento desactivado"
                }
                FitTrackChip(status, variant = when {
                    state.active -> FitTrackChipVariant.Success
                    !state.available || !state.permitted -> FitTrackChipVariant.Warning
                    else -> FitTrackChipVariant.Neutral
                })
                if (state.scope != null) {
                    Text("Pasos de hoy", style = MaterialTheme.typography.bodyMedium, color = FitTrackColors.TextSecondary)
                    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        val centerLabels = LocalDensity.current.fontScale <= 1.3f && maxWidth >= 200.dp
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(Modifier.widthIn(max = 192.dp).fillMaxWidth().aspectRatio(1f), contentAlignment = Alignment.Center) {
                                StepProgressRing(progress)
                                if (centerLabels) ObservedSteps(format.format(state.observed))
                            }
                            if (!centerLabels) ObservedSteps(format.format(state.observed))
                        }
                    }
                    FitTrackChip("${format.format((8000 - state.observed).coerceAtLeast(0))} pasos restantes")
                } else if (state.phase != StepPhase.Error) {
                    Text("Cargando tus pasos de hoy…")
                }
                if (state.goalConfirmed) FitTrackChip("Meta de pasos confirmada", variant = FitTrackChipVariant.Success)
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (!state.connected) FitTrackChip("Sin conexión", variant = FitTrackChipVariant.Warning)
                when {
                    state.phase == StepPhase.Sending -> Text("Sincronizando pasos…")
                    state.pending > 0 && state.phase == StepPhase.Error -> Text("No se pudieron sincronizar los pasos.")
                }
            }
        }
        FitTrackPreferenceCard {
            FitTrackPreferenceRow(
                "Seguimiento automático",
                if (state.automatic || state.active) "Activado para esta cuenta" else "Desactivado para esta cuenta",
                R.drawable.ic_athlete_steps
            ) {
                FitTrackPreferenceSwitch("Seguimiento automático", state.automatic || state.active,
                    { if (it) start() else stop() }, enabled = state.automatic || state.active || state.available)
            }
        }
        when {
            !state.available -> FitTrackPreferenceNote("Sensor no disponible",
                "Este dispositivo no puede contar pasos automáticamente. No es posible registrar los pasos manualmente.",
                accent = FitTrackColors.Warning)
            !state.permitted -> {
                FitTrackPreferenceNote(if (permissionDenied) "Permiso denegado" else "Permiso de actividad requerido",
                    if (permissionRationale) "Permite el acceso a la actividad física para contar tus pasos mientras el seguimiento está activo. Puedes detenerlo cuando quieras."
                    else "FitTrack necesita permiso para contar tus pasos.", accent = FitTrackColors.Warning)
                if (settingsRequired) FitTrackButton("Abrir ajustes", openSettings, Modifier.fillMaxWidth())
                else FitTrackButton("Permitir actividad física", requestPermission, Modifier.fillMaxWidth(), enabled = !busy)
            }
            else -> FitTrackPreferenceNote("Conteo automático",
                "Puede continuar en segundo plano mientras el seguimiento y tu sesión estén activos.")
        }
        state.error?.let {
            FitTrackPreferenceNote(
                if (state.phase == StepPhase.NeedsReview) "No pudimos confirmar el resultado" else "Estado de tus pasos",
                it, accent = FitTrackColors.Warning
            )
        }
        if (state.phase == StepPhase.NeedsReview) {
            FitTrackButton("Comprobar resultado", checkResult, Modifier.fillMaxWidth(), enabled = !busy)
            if (state.reviewReady) FitTrackButton("Ya revisé el estado; reintentar", retry, Modifier.fillMaxWidth(), enabled = !busy)
        } else {
            if (state.pending > 0 && state.phase == StepPhase.Error)
                FitTrackButton("Reintentar envío", retry, Modifier.fillMaxWidth(), enabled = !busy)
            if (state.phase == StepPhase.Error && state.pending == 0 || state.phase == StepPhase.Confirmed && !state.summaryFresh)
                FitTrackButton("Actualizar pasos", refresh, Modifier.fillMaxWidth(), enabled = !busy)
        }
    }
}

@Composable
private fun ObservedSteps(value: String) {
    Column(Modifier.testTag("observed-steps"), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(painterResource(R.drawable.ic_athlete_steps), null, Modifier.size(20.dp), tint = FitTrackColors.OnPrimaryContainer)
        Text(value, style = MaterialTheme.typography.headlineLarge)
        Text("Meta: 8,000 pasos", style = MaterialTheme.typography.bodySmall, color = FitTrackColors.TextSecondary)
    }
}

@Composable
private fun StepProgressRing(progress: Float) {
    Canvas(Modifier.fillMaxSize().testTag("steps-progress").semantics {
        contentDescription = "Progreso de pasos del día"
        progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f)
    }) {
        val stroke = 12.dp.toPx()
        val radius = (size.minDimension - stroke).coerceAtLeast(0f) / 2
        drawCircle(FitTrackColors.OutlineVariant, radius, style = Stroke(stroke))
        if (progress == 1f) drawCircle(FitTrackColors.Primary, radius, style = Stroke(stroke))
        else if (progress > 0f) drawArc(
            FitTrackColors.Primary, -90f, progress * 360f, false,
            topLeft = Offset(center.x - radius, center.y - radius),
            size = Size(radius * 2, radius * 2),
            style = Stroke(stroke, cap = StrokeCap.Round)
        )
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun StepTrackingPreview() = FitTrackTheme {
    Surface(color = FitTrackColors.Background) {
        StepScreen(StepState(
            scope = StepScope("preview", java.time.LocalDate.of(2026, 11, 29), 0),
            observed = 5420, confirmed = 5000, available = true, permitted = true, active = true
        ))
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun StepPermissionPreview() = FitTrackTheme {
    Surface(color = FitTrackColors.Background) {
        StepScreen(StepState(
            scope = StepScope("preview", java.time.LocalDate.of(2026, 11, 29), 0),
            available = true, permitted = false
        ), permissionDenied = true)
    }
}
