package com.upchiapas.fittrack.features.admin.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.upchiapas.fittrack.R
import com.upchiapas.fittrack.core.designsystem.components.*
import com.upchiapas.fittrack.features.admin.domain.*
import com.upchiapas.fittrack.ui.theme.FitTrackColors
import com.upchiapas.fittrack.ui.theme.FitTrackTheme
import java.util.UUID

@Composable
internal fun AdminColumn(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        content = content
    )
}

@Composable
internal fun AdminSummaryScreen(
    state: SummaryState, name: String, register: () -> Unit, retry: () -> Unit,
    openUser: (UUID) -> Unit
) = AdminColumn {
    Text("Hola, $name", Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineLarge)
    state.error?.let { AdminErrorState(it, retry) }
    val data = state.data
    if (data == null) {
        if (state.loading) AdminLoading()
    } else {
        if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        Text("Cupos por rol", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CapacityCard("Atletas", data.athletes, data.capacity.getValue(SportRole.ATHLETE), Modifier.weight(1f))
            CapacityCard("Entrenadores", data.trainers, data.capacity.getValue(SportRole.TRAINER), Modifier.weight(1f))
        }
        Secondary("Las cuentas activas y pendientes ocupan cupo.")
        Text("Estado de las cuentas", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CountCard("Activas", data.active, Modifier.weight(1f))
            CountCard("Pendientes", data.pending, Modifier.weight(1f))
            CountCard("Inactivas", data.inactive, Modifier.weight(1f))
        }
    }
    FitTrackButton("Registrar usuario", register, Modifier.fillMaxWidth())
    if (data != null) {
        Text("Recientes", style = MaterialTheme.typography.titleSmall)
        if (data.recent.isEmpty()) Secondary("Todavía no hay usuarios registrados.")
        data.recent.forEach { row ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { openUser(row.id) },
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically
            ) {
                FitTrackAvatar(initialsOf(row.name), size = 36.dp)
                Column(Modifier.weight(1f)) {
                    Text(row.name, style = MaterialTheme.typography.titleSmall)
                    Secondary(row.role.label)
                }
                StatusChip(row.status)
            }
            HorizontalDivider()
        }
    }
}

@Composable
private fun CapacityCard(title: String, registered: Int, capacity: Capacity, modifier: Modifier) =
    FitTrackCard(modifier) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text("${capacity.occupied} de ${capacity.limit}", style = MaterialTheme.typography.headlineMedium)
            Secondary("Cupos ocupados")
            FitTrackProgress(capacity.occupied.toFloat() / capacity.limit)
            Text(
                "${capacity.operationalAvailable} disponibles",
                color = if (capacity.operationalAvailable > 0) FitTrackColors.Success else FitTrackColors.Warning,
                style = MaterialTheme.typography.labelLarge
            )
            Secondary("$registered registros")
            if (capacity.legacyReserved > 0) {
                Secondary("${capacity.legacyReserved} reservas por invitación")
                Secondary("${capacity.targetAvailable} sin reservas heredadas")
            }
        }
    }

@Composable
private fun CountCard(label: String, count: Int, modifier: Modifier) = FitTrackCard(modifier) {
    Column(Modifier.padding(12.dp)) {
        Text(count.toString(), style = MaterialTheme.typography.headlineSmall)
        Secondary(label)
    }
}

@Composable
internal fun AdminUsersScreen(
    state: UsersState, filter: (UserFilter) -> Unit, open: (UUID) -> Unit, reload: () -> Unit,
    more: () -> Unit
) {
    val current = state.filter
    LazyColumn(
        Modifier.fillMaxSize().imePadding(), contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Secondary("Gestiona los miembros de tu gimnasio.")
            Spacer(Modifier.height(8.dp))
            FitTrackTextField(
                "Buscar usuarios", current.query,
                { if (it.codePointCount(0, it.length) <= 100) filter(current.copy(query = it)) },
                placeholder = "Buscar nombre, correo o folio"
            )
            Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(null, SportRole.ATHLETE, SportRole.TRAINER).forEach { role ->
                    val selected = current.role == role
                    val label = when (role) {
                        null -> "Todos"
                        SportRole.ATHLETE -> "Atletas"
                        SportRole.TRAINER -> "Entrenadores"
                    }
                    FilterChip(
                        selected, { filter(current.copy(role = role)) }, { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = FitTrackColors.Surface,
                            selectedContainerColor = FitTrackColors.Primary,
                            selectedLabelColor = FitTrackColors.OnPrimary
                        ), border = null
                    )
                }
            }
            StatusFilter(current.status) { filter(current.copy(status = it)) }
        }
        if (state.items.isNotEmpty()) {
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Secondary("${state.total} usuarios registrados")
                    Secondary("Más recientes")
                }
            }
        }
        items(state.items, key = { it.account.id }) { user -> UserCard(user) { open(user.account.id) } }
        item {
            val error = state.error
            when {
                state.loading -> AdminLoading()
                error != null -> AdminErrorState(error, if (state.offset > 0) more else reload)
                state.items.isEmpty() -> FitTrackStateContent(
                    FitTrackState.Empty, "Sin usuarios", "No hay usuarios que coincidan con la búsqueda y los filtros."
                )
                state.offset < state.total -> FitTrackButton(
                    "Cargar más", more, Modifier.fillMaxWidth(), variant = FitTrackButtonVariant.Secondary
                )
            }
            if (!state.loading && error == null) TextButton(reload) { Text("Actualizar") }
        }
    }
}

@Composable
private fun StatusFilter(current: AccountStatus?, select: (AccountStatus?) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        FitTrackButton(current?.label ?: "Todos los estados", { expanded = true }, Modifier.fillMaxWidth(),
            variant = FitTrackButtonVariant.Secondary)
        DropdownMenu(expanded, { expanded = false }) {
            (listOf(null) + AccountStatus.entries).forEach { status ->
                DropdownMenuItem({ Text(status?.label ?: "Todos los estados") }, {
                    expanded = false
                    select(status)
                })
            }
        }
    }
}

@Composable
internal fun UserCard(user: ManagedUser, open: (() -> Unit)? = null) = FitTrackCard(onClick = open) {
    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            FitTrackAvatar(initialsOf(user.account.name), size = 40.dp)
            Column(Modifier.weight(1f)) {
                Text(user.account.name, style = MaterialTheme.typography.titleSmall)
                Secondary(user.email)
            }
            if (open != null) Icon(painterResource(R.drawable.ic_settings_chevron), contentDescription = null)
        }
        HorizontalDivider()
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(user.folio, style = MaterialTheme.typography.labelLarge)
                Secondary(user.account.role.label)
            }
            StatusChip(user.account.status)
        }
    }
}

@Composable
internal fun StatusChip(status: AccountStatus) = FitTrackChip(
    status.label, variant = when (status) {
        AccountStatus.ACTIVE -> FitTrackChipVariant.Success
        AccountStatus.PENDING_ACTIVATION -> FitTrackChipVariant.Warning
        AccountStatus.INACTIVE -> FitTrackChipVariant.Neutral
    }
)

@Composable
internal fun AdminRegisterScreen(
    state: RegistrationState, edit: (Registration) -> Unit, submit: () -> Unit, open: (UUID) -> Unit
) = AdminColumn {
    Secondary("Crea una cuenta para un miembro del gimnasio.")
    val receipt = state.receipt
    if (receipt != null) {
        FitTrackCard {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Cuenta registrada", style = MaterialTheme.typography.titleLarge)
                Text("Folio: ${receipt.folio}")
                StatusChip(receipt.status)
                Text(receipt.mail.label())
            }
        }
        FitTrackButton("Ver detalle", { open(receipt.userId) }, Modifier.fillMaxWidth())
        FitTrackButton("Registrar otra cuenta", { edit(Registration(role = SportRole.ATHLETE)) },
            Modifier.fillMaxWidth(), variant = FitTrackButtonVariant.Secondary)
    } else {
        val input = state.input
        FitTrackTextField(
            "Nombre completo", input.name, { edit(input.copy(name = it)) },
            placeholder = "Nombre y apellidos", supportingText = state.fields["name"],
            isError = "name" in state.fields, enabled = !state.submitting
        )
        FitTrackTextField(
            "Correo electrónico", input.email, { edit(input.copy(email = it)) },
            placeholder = "usuario@example.com", supportingText = state.fields["email"],
            isError = "email" in state.fields, enabled = !state.submitting,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
        )
        Text("Tipo de usuario", style = MaterialTheme.typography.titleSmall)
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SportRole.entries.forEach { role ->
                val selected = input.role == role
                val shape = MaterialTheme.shapes.medium
                Row(
                    Modifier.fillMaxWidth().background(FitTrackColors.Surface, shape)
                        .border(1.dp, if (selected) FitTrackColors.Primary else FitTrackColors.OutlineVariant, shape)
                        .selectable(selected, enabled = !state.submitting, role = Role.RadioButton) { edit(input.copy(role = role)) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(role.label, style = MaterialTheme.typography.titleSmall)
                        Secondary(if (role == SportRole.ATHLETE) "Miembro del gimnasio" else "Instructor del gimnasio")
                    }
                    RadioButton(selected, onClick = null, enabled = !state.submitting)
                }
            }
        }
        state.fields["role"]?.let { InlineAdminError(it) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(painterResource(R.drawable.ic_settings_info), null, tint = FitTrackColors.TextSecondary)
            Secondary("El folio se generará automáticamente y el enlace de activación se enviará al correo registrado.")
        }
        state.error?.let { InlineAdminError(it) }
        FitTrackButton("Registrar usuario", submit, Modifier.fillMaxWidth(),
            enabled = !state.submitting, loading = state.submitting)
    }
}

@Composable
internal fun Secondary(text: String) =
    Text(text, style = MaterialTheme.typography.bodySmall, color = FitTrackColors.TextSecondary)

@Composable
internal fun InlineAdminError(message: String) = Text(message, color = MaterialTheme.colorScheme.error)

@Composable
internal fun AdminLoading() =
    FitTrackStateContent(FitTrackState.Loading, "Cargando", "Consultando la información de FitTrack.")

@Composable
internal fun AdminErrorState(error: String, retry: () -> Unit) =
    FitTrackStateContent(FitTrackState.Error, "No se pudo cargar", error, actionLabel = "Reintentar", onAction = retry)

@Preview
@Composable
private fun AdminSummaryPreview() = FitTrackTheme {
    Surface {
        AdminSummaryScreen(
            SummaryState(AdminSummary(2, 1, 2, 1, 0,
                mapOf(SportRole.ATHLETE to Capacity(5, 2, 1, 2, 3), SportRole.TRAINER to Capacity(1, 1, 0, 0, 0)),
                emptyList()), loading = false), "Ana", {}, {}, {}
        )
    }
}

@Preview
@Composable
private fun AdminRegistrationPreview() = FitTrackTheme {
    Surface { AdminRegisterScreen(RegistrationState(), {}, {}, {}) }
}
