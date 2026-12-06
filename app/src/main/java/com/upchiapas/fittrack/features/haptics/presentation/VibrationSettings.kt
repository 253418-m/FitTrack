package com.upchiapas.fittrack.features.haptics.presentation

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.upchiapas.fittrack.R
import com.upchiapas.fittrack.core.designsystem.components.FitTrackPreferenceRow
import com.upchiapas.fittrack.core.designsystem.components.FitTrackPreferenceSwitch
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.upchiapas.fittrack.features.haptics.domain.*
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.launch

@HiltViewModel
class VibrationViewModel @Inject constructor(observe: ObserveVibration, private val set: SetVibration) : ViewModel() {
    val preference = observe()
    fun retry(owner: String) = set.retry(owner)
    fun change(owner: String, enabled: Boolean) {
        viewModelScope.launch { set(owner, enabled) }
    }
}

@Composable
fun VibrationSettings(owner: String, athlete: Boolean, vm: VibrationViewModel = hiltViewModel()) {
    val current by vm.preference.collectAsStateWithLifecycle()
    val preference = current.takeIf { it.owner == owner } ?: VibrationPreference(available = current.available)
    VibrationOption(preference, athlete, retry = { vm.retry(owner) }) {
        vm.change(owner, it)
    }
}

@Composable
fun VibrationOption(
    preference: VibrationPreference,
    athlete: Boolean = true,
    retry: () -> Unit = {},
    change: (Boolean) -> Unit
) {
    FitTrackPreferenceRow(
        "Configuración de vibración",
        if (athlete) "Respuesta háptica al alcanzar la meta" else "Respuesta háptica en FitTrack",
        R.drawable.ic_vibration
    ) {
        FitTrackPreferenceSwitch(
            "Configuración de vibración", preference.enabled == true, change,
            enabled = preference.enabled != null && !preference.saving
        )
    }
    if (preference.readFailed) {
        Text("No se pudo leer la preferencia.", style = MaterialTheme.typography.bodySmall)
        TextButton(onClick = retry, modifier = Modifier.heightIn(min = 48.dp)) { Text("Reintentar") }
    }
    if (preference.saveFailed) {
        Text("No se guardó el cambio. Vuelve a intentarlo.", style = MaterialTheme.typography.bodySmall)
    }
    if (!preference.available) Text("Vibración no disponible en este dispositivo.", style = MaterialTheme.typography.bodySmall)
}
