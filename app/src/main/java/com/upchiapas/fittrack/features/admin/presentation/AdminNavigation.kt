package com.upchiapas.fittrack.features.admin.presentation

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.activity.compose.LocalActivity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.upchiapas.fittrack.R
import com.upchiapas.fittrack.core.designsystem.components.*
import com.upchiapas.fittrack.features.admin.domain.AdminSession
import com.upchiapas.fittrack.features.auth.domain.User
import com.upchiapas.fittrack.features.contact.presentation.ContactScreen
import com.upchiapas.fittrack.ui.theme.FitTrackColors
import java.util.UUID

private const val GRAPH = "admin"
private const val HOME = "admin/home"
private const val USERS = "admin/users"
private const val REGISTER = "admin/register"
private const val DETAIL = "admin/users/{id}"
private const val SETTINGS = "admin/settings"
private const val BIOMETRICS = "admin/biometrics"
private const val CONTACT = "admin/contact"

@Composable
internal fun AdminNavigation(user: User, generation: Long, logout: () -> Unit, forget: () -> Unit,
    biometrics: com.upchiapas.fittrack.features.biometrics.presentation.BiometricViewModel) {
    val access by biometrics.state.collectAsStateWithLifecycle()
    var confirmForget by remember { mutableStateOf(false) }
    val activity = LocalActivity.current
    val session = remember(user.id, generation) { AdminSession(user.id, generation) }
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val back: () -> Unit = { nav.popBackStack() }
    val openUser: (UUID) -> Unit = { nav.navigate("admin/users/$it") { launchSingleTop = true } }
    val register: () -> Unit = { nav.adminTab(REGISTER) }
    var confirmLogout by remember { mutableStateOf(false) }
    DisposableEffect(nav) {
        onDispose { if (activity?.isChangingConfigurations != true) nav.popBackStack(GRAPH, inclusive = true) }
    }
    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            when (route) {
                HOME, USERS, REGISTER -> AdminTopBar(
                    title = when (route) {
                        USERS -> "Usuarios"
                        REGISTER -> "Registrar usuario"
                        else -> "FitTrack"
                    },
                    settings = if (route == HOME) {
                        { nav.navigate(SETTINGS) { launchSingleTop = true } }
                    } else null
                )
                DETAIL -> FitTrackTopBar("Detalle de usuario", onBack = back)
                SETTINGS -> FitTrackTopBar("Configuración", onBack = back)
            }
        },
        bottomBar = {
            if (route in listOf(HOME, USERS, REGISTER, DETAIL)) {
                FitTrackBottomBar(
                    listOf(
                        adminDestination(HOME, "Inicio", R.drawable.ic_nav_home),
                        adminDestination(USERS, "Usuarios", R.drawable.ic_nav_trainer),
                        adminDestination(REGISTER, "Registrar", R.drawable.ic_admin_person)
                    ), if (route == DETAIL) USERS else route.orEmpty(), nav::adminTab
                )
            }
        }
    ) { padding ->
        NavHost(nav, HOME, Modifier.padding(padding), route = GRAPH) {
            composable(HOME) { entry ->
                val vm = adminViewModel(nav, entry)
                val state by vm.summary.collectAsStateWithLifecycle()
                LaunchedEffect(session) { vm.loadSummary(session) }
                val refresh = { vm.refreshSummary(session) }
                AdminRefresh(state.refreshing, refresh) {
                    AdminSummaryScreen(state, user.name, register, refresh, openUser)
                }
            }
            composable(USERS) { entry ->
                val vm = adminViewModel(nav, entry)
                val state by vm.users.collectAsStateWithLifecycle()
                LaunchedEffect(session) { if (state.offset == 0) vm.loadUsers(session) }
                val refresh = { vm.refreshUsers(session) }
                AdminRefresh(state.refreshing, refresh) {
                    AdminUsersScreen(state, { vm.filter(session, it) }, openUser, refresh, { vm.more(session) })
                }
            }
            composable(REGISTER) { entry ->
                val vm = adminViewModel(nav, entry)
                val state by vm.registration.collectAsStateWithLifecycle()
                AdminRegisterScreen(state, vm::editRegistration, { vm.register(session) }, openUser)
            }
            composable(DETAIL) { entry ->
                val vm = adminViewModel(nav, entry)
                val id = UUID.fromString(checkNotNull(entry.arguments?.getString("id")))
                val state by vm.detail.collectAsStateWithLifecycle()
                LaunchedEffect(session, id) { vm.loadDetail(session, id) }
                val detail = state.takeIf { it.id == id } ?: DetailState()
                val refresh = { vm.refreshDetail(session, id) }
                AdminRefresh(detail.refreshing, refresh) {
                    AdminDetailScreen(detail, refresh, vm::showAction, vm::reason,
                        { vm.confirmAction(session) }, vm::dismissAction)
                }
            }
            composable(SETTINGS) {
                AdminSettingsScreen(user, { nav.navigate(CONTACT) { launchSingleTop = true } }, security = {
                    com.upchiapas.fittrack.core.designsystem.components.FitTrackPreferenceCard {
                        com.upchiapas.fittrack.features.haptics.presentation.VibrationSettings(user.id, athlete = false)
                        com.upchiapas.fittrack.core.designsystem.components.FitTrackPreferenceRow(
                            "Configuración biométrica", "Desbloqueo en este dispositivo", R.drawable.ic_biometric,
                            { nav.navigate(BIOMETRICS) { launchSingleTop = true } }
                        )
                    }
                    androidx.compose.material3.TextButton({ confirmForget = true }, enabled = !access.busy) {
                        Text("Olvidar cuenta en este dispositivo")
                    }
                }) { if (!access.busy) confirmLogout = true }
            }
            composable(BIOMETRICS) {
                com.upchiapas.fittrack.features.biometrics.presentation.BiometricSettings(biometrics, back)
            }
            composable(CONTACT) { ContactScreen(user, hiltViewModel(), back) }
        }
    }
    if (confirmForget) com.upchiapas.fittrack.features.biometrics.presentation.ForgetAccountDialog(
        { confirmForget = false; forget() }, { confirmForget = false }
    )
    if (confirmLogout) {
        com.upchiapas.fittrack.core.presentation.SignOutDialog(
            canUnlock = access.enabled && access.availability ==
                com.upchiapas.fittrack.features.biometrics.domain.BiometricAvailability.Ready,
            confirm = { confirmLogout = false; logout() }, cancel = { confirmLogout = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AdminRefresh(refreshing: Boolean, refresh: () -> Unit, content: @Composable () -> Unit) {
    PullToRefreshBox(refreshing, refresh, modifier = Modifier.fillMaxSize()) { content() }
}

@Composable
private fun adminViewModel(nav: NavController, entry: NavBackStackEntry): AdminViewModel =
    hiltViewModel(remember(entry) { nav.getBackStackEntry(GRAPH) })

private fun NavController.adminTab(route: String) {
    navigate(route) {
        popUpTo(HOME)
        launchSingleTop = true
    }
}

private fun adminDestination(id: String, label: String, icon: Int) = FitTrackDestination(id, label) {
    Icon(painterResource(icon), contentDescription = null)
}

@Composable
private fun AdminTopBar(title: String, settings: (() -> Unit)?) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium)
        if (settings != null) IconButton(settings) {
            Icon(painterResource(R.drawable.ic_athlete_settings), "Ajustes", tint = FitTrackColors.TextSecondary)
        }
    }
}
