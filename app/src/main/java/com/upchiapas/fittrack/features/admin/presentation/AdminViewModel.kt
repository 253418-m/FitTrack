package com.upchiapas.fittrack.features.admin.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.upchiapas.fittrack.features.admin.domain.*
import com.upchiapas.fittrack.features.auth.domain.AuthError
import com.upchiapas.fittrack.features.auth.domain.AuthFailure
import com.upchiapas.fittrack.features.auth.domain.AuthValidation
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SummaryState(val data: AdminSummary? = null, val loading: Boolean = true, val error: String? = null,
    val refreshing: Boolean = false
)
data class UsersState(
    val filter: UserFilter = UserFilter(), val items: List<ManagedUser> = emptyList(),
    val offset: Int = 0, val total: Int = 0, val loading: Boolean = true, val error: String? = null,
    val refreshing: Boolean = false, val paginationFailed: Boolean = false
)
data class RegistrationState(
    val input: Registration = Registration(role = SportRole.ATHLETE), val fields: Map<String, String> = emptyMap(),
    val submitting: Boolean = false, val error: String? = null, val receipt: AccountReceipt? = null
)
data class ActionState(
    val action: AccountAction, val reason: String = "", val error: String? = null
)
data class DetailState(
    val id: UUID? = null, val data: UserDetail? = null, val loading: Boolean = true,
    val submitting: Boolean = false, val error: String? = null, val dialog: ActionState? = null,
    val message: String? = null, val refreshing: Boolean = false
)

@HiltViewModel
class AdminViewModel @Inject constructor(
    private val getSummary: GetAdminSummary, private val listUsers: ListAdminUsers,
    private val getUser: GetAdminUser, private val registerUser: RegisterAdminUser,
    private val resend: ResendAdminActivation, private val deactivate: DeactivateAdminUser,
    private val reactivate: ReactivateAdminUser,
    private val confirmHaptic: com.upchiapas.fittrack.features.haptics.domain.ConfirmHaptic? = null
) : ViewModel() {
    private val _summary = MutableStateFlow(SummaryState())
    private val _users = MutableStateFlow(UsersState())
    private val _registration = MutableStateFlow(RegistrationState())
    private val _detail = MutableStateFlow(DetailState())
    val summary = _summary.asStateFlow()
    val users = _users.asStateFlow()
    val registration = _registration.asStateFlow()
    val detail = _detail.asStateFlow()

    private var summaryJob: Job? = null
    private var listJob: Job? = null
    private var detailJob: Job? = null
    private var actionJob: Job? = null

    // Kept for the life of this authenticated graph, including navigation between tabs.
    private data class ActionRequest(val id: UUID, val action: AccountAction, val reason: String)
    private val acknowledgedRegistrations = mutableSetOf<UUID>()
    private val registrationKeys = mutableMapOf<Registration, UUID>()
    private val actionKeys = mutableMapOf<ActionRequest, UUID>()

    fun refreshSummary(session: AdminSession) {
        if (summaryJob?.isActive != true) loadSummary(session, refreshing = true)
    }

    fun loadSummary(session: AdminSession, refreshing: Boolean = false) {
        summaryJob?.cancel()
        _summary.update { it.copy(loading = true, error = null, refreshing = refreshing) }
        summaryJob = viewModelScope.launch {
            try {
                val result = getSummary(session)
                ensureActive()
                _summary.value = SummaryState(result, loading = false)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                ensureActive()
                _summary.update { it.copy(loading = false, refreshing = false, error = adminMessage(error)) }
            }
        }
    }

    fun filter(session: AdminSession, value: UserFilter) {
        if (value == _users.value.filter) return
        loadUsers(session, value, debounce = value.query != _users.value.filter.query)
    }

    fun loadUsers(session: AdminSession, filter: UserFilter = _users.value.filter, debounce: Boolean = false) {
        listJob?.cancel()
        _users.value = UsersState(filter = filter)
        requestPage(session, _users.value, debounce)
    }

    fun refreshUsers(session: AdminSession) {
        if (listJob?.isActive == true) return
        val before = _users.value
        _users.value = before.copy(loading = true, refreshing = true, error = null, paginationFailed = false)
        requestPage(session, before, debounce = false, replace = true)
    }

    fun more(session: AdminSession) {
        val state = _users.value
        if (state.loading || state.offset >= state.total) return
        _users.value = state.copy(loading = true, error = null)
        requestPage(session, state, debounce = false)
    }

    private fun requestPage(session: AdminSession, before: UsersState, debounce: Boolean, replace: Boolean = false) {
        listJob = viewModelScope.launch {
            try {
                if (debounce) delay(300)
                val offset = if (replace) 0 else before.offset
                val page = listUsers(session, before.filter, offset)
                ensureActive()
                val next = if (page.items.isEmpty()) page.total else offset + page.items.size
                val items = if (replace) page.items else before.items + page.items
                _users.value = before.copy(
                    items = items.distinctBy { it.account.id },
                    offset = next, total = page.total, loading = false, error = null,
                    refreshing = false, paginationFailed = false
                )
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                ensureActive()
                _users.value = before.copy(loading = false, error = adminMessage(error),
                    refreshing = false, paginationFailed = !replace && before.offset > 0)
            }
        }
    }

    fun editRegistration(input: Registration) {
        _registration.update { if (it.submitting) it else RegistrationState(input) }
    }

    fun register(session: AdminSession) {
        val current = _registration.value
        if (current.submitting || current.receipt != null) return
        val fields = AdminValidation.registration(current.input)
        if (fields.isNotEmpty()) {
            _registration.value = current.copy(fields = fields, error = null)
            return
        }
        val input = current.input.copy(name = current.input.name.trim(), email = AuthValidation.email(current.input.email))
        val key = registrationKeys.getOrPut(input, UUID::randomUUID)
        _registration.value = current.copy(submitting = true, fields = emptyMap(), error = null)
        viewModelScope.launch {
            try {
                val result = registerUser(session, input, key)
                ensureActive()
                if (acknowledgedRegistrations.add(result.userId)) confirmHaptic?.invoke(session.ownerId)
                registrationKeys.remove(input)
                _registration.value = RegistrationState(receipt = result)
                refreshAccounts(session)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (error.definitive()) registrationKeys.remove(input)
                _registration.value = current.copy(error = adminMessage(error))
            }
        }
    }

    fun refreshDetail(session: AdminSession, id: UUID) {
        val current = _detail.value
        if (detailJob?.isActive == true || actionJob?.isActive == true || current.dialog != null) return
        loadDetail(session, id, current.message, refreshing = true)
    }

    fun loadDetail(session: AdminSession, id: UUID, message: String? = null, refreshing: Boolean = false) {
        detailJob?.cancel()
        val previous = _detail.value.takeIf { refreshing && it.id == id }?.data
        _detail.value = DetailState(id = id, data = previous, message = message, refreshing = refreshing)
        detailJob = viewModelScope.launch {
            try {
                val result = getUser(session, id)
                ensureActive()
                _detail.value = DetailState(id, result, loading = false, message = message)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                ensureActive()
                val retained = previous.takeUnless { error is AdminFailure && error.error == AdminError.Missing }
                _detail.value = DetailState(id, retained, loading = false, error = adminMessage(error), message = message)
            }
        }
    }

    fun showAction(action: AccountAction) {
        _detail.update { current ->
            val status = current.data?.user?.account?.status
            if (current.loading || current.submitting || actionJob?.isActive == true || status == null || action !in status.actions()) current
            else current.copy(dialog = ActionState(action))
        }
    }

    fun reason(value: String) {
        _detail.update { current ->
            if (current.submitting) current else current.copy(dialog = current.dialog?.copy(reason = value, error = null))
        }
    }

    fun dismissAction() {
        _detail.update { if (it.submitting) it else it.copy(dialog = null) }
    }

    fun confirmAction(session: AdminSession) {
        val before = _detail.value
        val id = before.id ?: return
        val dialog = before.dialog ?: return
        if (before.submitting || actionJob?.isActive == true) return
        if (dialog.action != AccountAction.Resend && !AdminValidation.validReason(dialog.reason)) {
            _detail.value = before.copy(dialog = dialog.copy(error = "Introduce un motivo de 1 a 500 caracteres, sin caracteres de control."))
            return
        }
        val request = ActionRequest(id, dialog.action, dialog.reason.trim())
        val key = actionKeys.getOrPut(request, UUID::randomUUID)
        _detail.value = before.copy(submitting = true, dialog = dialog.copy(error = null))
        actionJob = viewModelScope.launch {
            try {
                val receipt = when (request.action) {
                    AccountAction.Resend -> resend(session, id, key)
                    AccountAction.Deactivate -> deactivate(session, id, request.reason, key)
                    AccountAction.Reactivate -> reactivate(session, id, request.reason, key)
                }
                actionKeys.remove(request)
                refreshAccounts(session)
                if (_detail.value.id == id) loadDetail(session, id, receipt.messageFor(request.action))
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (error.definitive()) actionKeys.remove(request)
                if (_detail.value.id == id) {
                    if (error is AdminFailure && error.error in setOf(AdminError.Missing, AdminError.Conflict))
                        loadDetail(session, id, adminMessage(error))
                    else _detail.value = before.copy(dialog = dialog.copy(error = adminMessage(error)))
                }
            }
        }
    }

    private fun refreshAccounts(session: AdminSession) {
        loadSummary(session)
        loadUsers(session)
    }
}

internal fun AccountStatus.actions(): List<AccountAction> = when (this) {
    AccountStatus.ACTIVE -> listOf(AccountAction.Deactivate)
    AccountStatus.PENDING_ACTIVATION -> listOf(AccountAction.Resend, AccountAction.Deactivate)
    AccountStatus.INACTIVE -> listOf(AccountAction.Reactivate)
}

internal fun MailStatus?.label(): String = when (this) {
    MailStatus.PENDING -> "Envío pendiente."
    MailStatus.ACCEPTED -> "Envío aceptado por el proveedor. La entrega no está confirmada."
    MailStatus.FAILED -> "No se pudo enviar el correo. Puedes reenviarlo desde el detalle."
    MailStatus.UNKNOWN -> "No se conoce el resultado del envío. Revísalo antes de reenviar."
    null -> "Sin intento registrado."
}

private fun AccountReceipt.messageFor(action: AccountAction): String = when (action) {
    AccountAction.Resend -> mail.label()
    AccountAction.Deactivate -> "Cuenta desactivada. Su historial se conserva."
    AccountAction.Reactivate -> if (status == AccountStatus.ACTIVE) "Cuenta reactivada."
        else "Cuenta pendiente de activación. Puedes reenviar el enlace desde el detalle."
}

private fun Exception.definitive(): Boolean = this is AdminFailure ||
    this is AuthFailure && reason in setOf(AuthError.Validation, AuthError.EmailConflict, AuthError.CapacityReached, AuthError.Forbidden)

internal fun adminMessage(error: Exception): String = when (error) {
    is AdminFailure -> when (error.error) {
        AdminError.Missing -> "Este usuario ya no está disponible."
        AdminError.Conflict -> "El estado de la cuenta cambió. Revisa el detalle."
        AdminError.IdempotencyConflict -> "Esta solicitud ya se usó con otros datos. Revisa la cuenta antes de volver a intentarlo."
        AdminError.RateLimited -> error.retryAfter?.let { "Espera $it segundos antes de reenviar." }
            ?: "Demasiados intentos. Espera antes de volver a intentarlo."
    }
    is AuthFailure -> when (error.reason) {
        AuthError.EmailConflict -> "Ya existe una cuenta con ese correo electrónico."
        AuthError.CapacityReached -> "Ya no hay cupo para este rol."
        AuthError.Expired, AuthError.InvalidCredentials -> "Tu sesión ha expirado."
        AuthError.Forbidden -> "Tu sesión no tiene permiso para esta operación."
        AuthError.Validation -> "Revisa los datos de la solicitud."
        AuthError.Offline -> "No hay conexión con FitTrack. Vuelve a intentarlo."
        AuthError.Timeout -> "El servidor tardó demasiado. Puedes volver a intentar la misma solicitud."
        else -> "No se pudo completar la operación. Vuelve a intentarlo."
    }
    else -> "No se pudo completar la operación. Vuelve a intentarlo."
}
