package com.upchiapas.fittrack.core.presentation

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.*
import androidx.navigation.NavDestination.Companion.hasRoute
import com.upchiapas.fittrack.core.designsystem.components.*
import com.upchiapas.fittrack.features.auth.domain.*
import com.upchiapas.fittrack.features.auth.presentation.*
import kotlinx.serialization.Serializable
import com.upchiapas.fittrack.features.coaching.presentation.*
import com.upchiapas.fittrack.features.biometrics.presentation.BiometricSettings
import com.upchiapas.fittrack.features.biometrics.presentation.BiometricViewModel
import com.upchiapas.fittrack.features.biometrics.presentation.BiometricHost
import com.upchiapas.fittrack.features.biometrics.presentation.BiometricLoginActions
import com.upchiapas.fittrack.features.biometrics.presentation.ForgetAccountDialog
import com.upchiapas.fittrack.features.biometrics.domain.BiometricPurpose
import com.upchiapas.fittrack.features.biometrics.domain.BiometricAvailability
import com.upchiapas.fittrack.features.contact.presentation.ContactScreen
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll

@Serializable data object LoginDestination
@Serializable data object RegisterDestination
@Serializable data object AthleteCoachingDestination
@Serializable data object StepDestination
@Serializable data object AthleteHome
@Serializable data object TrainerHome
@Serializable data object TrainerIdentityDestination
@Serializable data object CalculatorDestination
@Serializable data object SettingsDestination
@Serializable data object ReminderDestination
@Serializable data object ContactDestination

@Composable
internal fun FitTrackApp(
    root: RootViewModel = hiltViewModel(),
    authViewModel: @Composable () -> AuthViewModel = { hiltViewModel() },
    biometricViewModel: @Composable () -> BiometricViewModel = { hiltViewModel() }
) {
    val session by root.state.collectAsStateWithLifecycle()
    val biometrics = biometricViewModel()
    val ready by root.ready.collectAsStateWithLifecycle()
    BiometricHost(biometrics, initializing = !ready, authenticated = session is SessionState.Authenticated)
    Surface(Modifier.fillMaxSize().safeDrawingPadding(), color = MaterialTheme.colorScheme.background) {
        if (!ready) SessionScreen(true) else when (val current = session) {
            SessionState.Restoring -> SessionScreen(true)
            is SessionState.Recovery -> SessionScreen(false, current.error, root::retry, root::signOut)
            is SessionState.SignedOut -> key("public") {
                PublicNavigation(current.error, authViewModel, biometrics, false, root::signOut)
            }
            is SessionState.Remembered -> key("public") {
                PublicNavigation(current.error, authViewModel, biometrics, true, root::signOut)
            }
            is SessionState.Authenticated -> key(current.user.id, current.generation) {
                PrivateNavigation(current.user, root::closeSession, root::signOut, biometrics)
            }
        }
    }
}
@Composable
internal fun AthleteNavigationBar(selected:Int,onSelect:(Int)->Unit) {
    NavigationBar {
        listOf("Hoy","Calculadora","Rutinas","Entrenador").forEachIndexed { index,label ->
            NavigationBarItem(selected=selected==index,onClick={onSelect(index)},
                icon={Icon(androidx.compose.ui.res.painterResource(listOf(com.upchiapas.fittrack.R.drawable.ic_nav_home,com.upchiapas.fittrack.R.drawable.ic_nav_calculator,com.upchiapas.fittrack.R.drawable.ic_nav_routine,com.upchiapas.fittrack.R.drawable.ic_nav_trainer)[index]),contentDescription=null)},label={Text(label)})
        }
    }
}
@Composable
private fun PublicNavigation(
    error: AuthError?,
    authViewModel: @Composable () -> AuthViewModel,
    biometrics: BiometricViewModel,
    remembered: Boolean,
    forget: () -> Unit
) {
    val access by biometrics.state.collectAsStateWithLifecycle()
    val nav = rememberNavController()
    NavHost(nav, LoginDestination) {
        composable<LoginDestination> {
            val vm = authViewModel()
            val state by vm.state.collectAsStateWithLifecycle()
            DisposableEffect(Unit) { onDispose { vm.clear() } }
            AuthScreen(state, false, vm::editLogin, vm::editRegister, { vm.submit(false) },
                { vm.clear(); nav.navigate(RegisterDestination) }, error, biometricBusy = access.busy) {
                if (remembered) BiometricLoginActions(access, { biometrics.request(BiometricPurpose.Unlock) }, forget, state.loading)
            }
        }
        composable<RegisterDestination> {
            val vm = authViewModel()
            val state by vm.state.collectAsStateWithLifecycle()
            DisposableEffect(Unit) { onDispose { vm.clear() } }
            AuthScreen(state, true, vm::editLogin, vm::editRegister, { vm.submit(true) }, { vm.clear(); nav.popBackStack() })
        }
    }
}
@Composable
private fun PrivateNavigation(user: User, onLogout: () -> Unit, forget: () -> Unit, biometrics: BiometricViewModel) {
    com.upchiapas.fittrack.features.notifications.presentation.NotificationPermissionPrompt()
    val biometricState by biometrics.state.collectAsStateWithLifecycle()
    var confirmForget by remember { mutableStateOf(false) }
    // Parent owner retains pending coaching operations when its destination is popped.
    // ObserveSession still cancels work and clears private state on logout/account change.
    val coachingOwner = checkNotNull(androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner.current)
    val nav = rememberNavController()
    val context = androidx.compose.ui.platform.LocalContext.current
    val activity = context as? androidx.activity.ComponentActivity
    if (user.role == Role.ATHLETE && activity != null) {
        DisposableEffect(activity, nav) {
            val openSteps = com.upchiapas.fittrack.features.steps.data.StepTrackingService.OPEN
            fun handle(intent: android.content.Intent) {
                if (intent.action == openSteps) {
                    intent.action = null
                    nav.navigate(StepDestination) { launchSingleTop = true }
                }
            }
            val listener = androidx.core.util.Consumer<android.content.Intent> { handle(it) }
            activity.addOnNewIntentListener(listener)
            activity.intent?.let(::handle)
            onDispose { activity.removeOnNewIntentListener(listener) }
        }
    }
    var confirm by remember { mutableStateOf(false) }
    var athleteTab by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(0) }
    var trainerNotice by remember { mutableIntStateOf(0) }
    var trainerTab by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<Int?>(null) }
    if (activity != null) DisposableEffect(activity, nav, user) {
        fun handle(intent: android.content.Intent) {
            if (intent.action != com.upchiapas.fittrack.features.notifications.data.NoticePublisher.TAP) return
            val deps = dagger.hilt.android.EntryPointAccessors.fromApplication(
                activity.applicationContext, com.upchiapas.fittrack.features.notifications.data.ReminderEntryPoint::class.java
            )
            val notice = deps.publisher().consume(intent, user)
            intent.action = null
            when (notice?.destination) {
                "TODAY", "ROUTINES" -> {
                    athleteTab = if (notice.destination == "TODAY") 0 else 1
                    nav.popBackStack<AthleteHome>(inclusive = false)
                }
                "ATHLETES" -> {
                    trainerTab = null
                    trainerNotice++
                    nav.popBackStack<TrainerHome>(inclusive = false)
                }
            }
        }
        val listener = androidx.core.util.Consumer<android.content.Intent> { handle(it) }
        activity.addOnNewIntentListener(listener)
        activity.intent?.let(::handle)
        onDispose { activity.removeOnNewIntentListener(listener) }
    }
    val entry by nav.currentBackStackEntryAsState()
    val destination = entry?.destination
    val inCoaching = destination?.hasRoute<AthleteCoachingDestination>() == true
    val inSteps = destination?.hasRoute<StepDestination>() == true
    val inCalculator = destination?.hasRoute<CalculatorDestination>() == true
    val showBar = user.role == Role.ATHLETE &&
        (destination == null || destination.hasRoute<AthleteHome>() || inCoaching || inSteps || inCalculator)
    fun openCoaching() {
        nav.navigate(AthleteCoachingDestination) {
            popUpTo<AthleteHome>()
            launchSingleTop = true
        }
    }
    Scaffold(bottomBar = {
        if (showBar) AthleteNavigationBar(if (inCalculator) 1 else if (inCoaching) 3 else if (inSteps) 0 else if (athleteTab == 1) 2 else 0) { index ->
            when (index) {
                1 -> if (!inCalculator) nav.navigate(CalculatorDestination) { launchSingleTop = true }
                3 -> if (!inCoaching) openCoaching()
                else -> {
                    val tab = if (index == 2) 1 else 0
                    if (inCoaching || inSteps || inCalculator || tab != athleteTab) {
                        athleteTab = tab
                        if (inCoaching || inSteps || inCalculator) nav.popBackStack<AthleteHome>(inclusive = false)
                    }
                }
            }
        }
        if (user.role == Role.TRAINER && inCalculator) {
            com.upchiapas.fittrack.features.coaching.presentation.TrainerNavigationBar("calculator",
                {},
                { trainerTab = 0; nav.popBackStack<TrainerHome>(false) },
                { trainerTab = 1; nav.popBackStack<TrainerHome>(false) },
                { trainerTab = 2; nav.popBackStack<TrainerHome>(false) })
        }
    }) { padding ->
    NavHost(nav, if (user.role == Role.ATHLETE) AthleteHome else TrainerHome,
        modifier = Modifier.fillMaxSize().padding(padding)) {
        if (user.role == Role.ATHLETE) composable<AthleteHome> {
            val routineVm: com.upchiapas.fittrack.features.routines.presentation.AthleteRoutineViewModel = hiltViewModel(viewModelStoreOwner = coachingOwner)
            val habitVm: com.upchiapas.fittrack.features.habits.presentation.HabitViewModel = hiltViewModel(viewModelStoreOwner = coachingOwner)
            val stepVm: com.upchiapas.fittrack.features.steps.presentation.StepViewModel = hiltViewModel(viewModelStoreOwner = coachingOwner)
            key(athleteTab) {
                com.upchiapas.fittrack.features.routines.presentation.AthleteRoutineRoute(
                    routineVm, athleteTab == 0, user.name, { nav.navigate(SettingsDestination) },
                    habitContent = { com.upchiapas.fittrack.features.habits.presentation.HabitRoute(habitVm,user.id,stepVm) { nav.navigate(StepDestination) { launchSingleTop=true } } },
                    refreshHabits = habitVm::refresh, viewTrainer = ::openCoaching)
            }
        }
        if (user.role == Role.ATHLETE) composable<StepDestination> {
            val vm: com.upchiapas.fittrack.features.steps.presentation.StepViewModel = hiltViewModel(viewModelStoreOwner = coachingOwner)
            com.upchiapas.fittrack.features.steps.presentation.StepRoute(vm,user.id) { nav.popBackStack() }
        }
        if (user.role == Role.ATHLETE) composable<AthleteCoachingDestination> {
            AthleteCoachingArea({ nav.popBackStack() }, vm = hiltViewModel(viewModelStoreOwner = coachingOwner))
        }
        if (user.role == Role.TRAINER) composable<TrainerHome> {
            TrainerArea(user, { nav.navigate(SettingsDestination) }, noticeRequest = trainerNotice, onNoticeHandled = { trainerNotice = 0 }, initialTab = trainerTab, onTabConsumed = { trainerTab = null }, calculator = { nav.navigate(CalculatorDestination) { launchSingleTop = true } })
        }
        if (user.role == Role.TRAINER) composable<TrainerIdentityDestination> { TrainerIdentity(user) { nav.popBackStack() } }
        composable<CalculatorDestination> {
            com.upchiapas.fittrack.features.calculator.presentation.CalculatorRoute(hiltViewModel()) { nav.popBackStack() }
        }
        composable<ContactDestination> {
            ContactScreen(user, hiltViewModel()) { nav.popBackStack() }
        }
        if (user.role == Role.ATHLETE) composable<ReminderDestination> {
            com.upchiapas.fittrack.features.notifications.presentation.ReminderRoute(hiltViewModel()) { nav.popBackStack() }
        }
        composable<SettingsDestination> {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("Configuración", style = MaterialTheme.typography.headlineMedium)
                Text(user.name)
                Text("@${user.username}")
                com.upchiapas.fittrack.features.haptics.presentation.VibrationSettings(user.id, athlete = user.role == Role.ATHLETE)
                BiometricSettings(biometrics)
                if (user.role == Role.ATHLETE) FitTrackButton("Recordatorio diario", { nav.navigate(ReminderDestination) { launchSingleTop = true } })
                FitTrackButton("Contáctame", { nav.navigate(ContactDestination) { launchSingleTop = true } })
                Text("Rol de la cuenta: ${if (user.role == Role.ATHLETE) "Atleta" else "Entrenador"}")
                if (user.role == Role.TRAINER) FitTrackButton("Mi identificación", { nav.navigate(TrainerIdentityDestination) })
                FitTrackButton("Volver", { nav.popBackStack() })
                FitTrackButton("Cerrar sesión", { confirm = true }, enabled = !biometricState.busy)
                TextButton({ confirmForget = true }, enabled = !biometricState.busy,
                    modifier = Modifier.heightIn(min = 48.dp)) { Text("Olvidar cuenta en este dispositivo") }
            }
        }
    }
    }
    if (confirmForget) ForgetAccountDialog({ confirmForget = false; forget() }, { confirmForget = false })
    if (confirm) FitTrackDialog("Cerrar sesión",
        if (biometricState.enabled && biometricState.availability == BiometricAvailability.Ready)
            "Podrás volver a acceder con tu huella mientras tu sesión siga vigente."
        else "Para volver a entrar, necesitarás tu correo y contraseña.", "Cerrar sesión", "Cancelar",
        { confirm = false; onLogout() }, { confirm = false }, destructive = true)
}
