package com.upchiapas.fittrack.features.haptics.presentation

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.painterResource
import com.upchiapas.fittrack.R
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
    Text("NOTIFICACIONES Y EXPERIENCIA", style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
    Card {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(painterResource(R.drawable.ic_vibration), contentDescription = null,
                tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Column(Modifier.weight(1f)) {
                Text("Configuración de vibración")
                Text(if (athlete) "Respuesta háptica al alcanzar la meta" else "Respuesta háptica en FitTrack",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (preference.readFailed) {
                    Text("No se pudo leer la preferencia.", style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = retry) { Text("Reintentar") }
                }
                if (preference.saveFailed) {
                    Text("No se guardó el cambio. Vuelve a intentarlo.", style = MaterialTheme.typography.bodySmall)
                }
                if (!preference.available) Text("Vibración no disponible en este dispositivo.", style = MaterialTheme.typography.bodySmall)
            }
            Switch(checked = preference.enabled == true, enabled = preference.enabled != null && !preference.saving,
                onCheckedChange = change, modifier = Modifier.semantics { contentDescription = "Configuración de vibración" })
        }
    }
}
