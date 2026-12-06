package com.upchiapas.fittrack.features.biometrics.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.upchiapas.fittrack.features.auth.domain.ObserveSession
import com.upchiapas.fittrack.features.auth.domain.Role
import com.upchiapas.fittrack.features.auth.domain.SessionState
import com.upchiapas.fittrack.features.biometrics.domain.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.security.InvalidKeyException
import javax.inject.Inject

internal class BiometricRequest(
    val session: SessionState,
    val purpose: BiometricPurpose,
    val operation: BiometricOperation
)

internal data class BiometricUiState(
    val session: SessionState? = null,
    val enabled: Boolean = false,
    val availability: BiometricAvailability = BiometricAvailability.Unknown,
    val request: BiometricRequest? = null,
    val working: Boolean = false,
    val failure: BiometricFailure? = null
) {
    val busy get() = request != null || working
}

@HiltViewModel
internal class BiometricViewModel @Inject constructor(
    observeSession: ObserveSession,
    private val manageSession: ManageBiometricSession,
    private val access: BiometricAccess
) : ViewModel() {
    private val sessions = observeSession()
    private val mutable = MutableStateFlow(BiometricUiState())
    val state = mutable.asStateFlow()

    init {
        viewModelScope.launch {
            sessions.collect { session ->
                val active = session as? SessionState.Authenticated
                val enabled = active?.takeIf { it.user.role != Role.ADMIN }?.let {
                    runCatching { access.enabled(it.user.id, it.expiresAt) }.getOrDefault(false)
                } ?: false
                val previous = mutable.value
                mutable.value = BiometricUiState(session, enabled, availability(),
                    failure = previous.failure.takeIf { previous.session === session })
            }
        }
    }

    private fun availability() = runCatching { access.availability() }.getOrDefault(BiometricAvailability.Unknown)

    fun refreshAvailability() {
        mutable.value = mutable.value.copy(availability = availability())
    }

    fun request(purpose: BiometricPurpose) {
        val ui = mutable.value
        val session = sessions.value
        if (ui.session !== session || ui.busy) return
        val now = System.currentTimeMillis()
        val account = when (purpose) {
            BiometricPurpose.Enable -> (session as? SessionState.Authenticated)
                ?.takeIf { it.user.role != Role.ADMIN && !ui.enabled && it.expiresAt > now }?.user?.id
            BiometricPurpose.Unlock -> (session as? SessionState.Remembered)
                ?.takeIf { it.account.expiresAt > now }?.account?.accountId
        } ?: return
        val available = availability()
        mutable.value = ui.copy(availability = available, failure = null)
        if (available != BiometricAvailability.Ready) return
        try {
            val operation = access.prepare(account, purpose)
            mutable.value = mutable.value.copy(request = BiometricRequest(session, purpose, operation))
        } catch (e: Exception) {
            mutable.value = mutable.value.copy(failure = failure(e))
        }
    }

    fun complete(request: BiometricRequest) {
        val ui = mutable.value
        if (ui.request !== request || sessions.value !== request.session) return
        mutable.value = ui.copy(request = null, working = true)
        viewModelScope.launch {
            try {
                when (request.purpose) {
                    BiometricPurpose.Enable -> {
                        manageSession.enable(request.session as SessionState.Authenticated, request.operation)
                        if (sessions.value === request.session) mutable.value = mutable.value.copy(enabled = true)
                    }
                    BiometricPurpose.Unlock -> manageSession.unlock(request.session as SessionState.Remembered, request.operation)
                }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                if (sessions.value === request.session) mutable.value = mutable.value.copy(failure = failure(e))
            } finally {
                if (sessions.value === request.session) mutable.value = mutable.value.copy(working = false)
            }
        }
    }

    private fun failure(e: Exception) =
        if (e is InvalidKeyException) BiometricFailure.InvalidKey else BiometricFailure.Failed

    fun fail(request: BiometricRequest, failure: BiometricFailure) {
        val ui = mutable.value
        if (ui.request === request) mutable.value = ui.copy(request = null, failure = failure)
    }

    fun cancelPrompt() {
        mutable.value.request?.let { fail(it, BiometricFailure.Cancelled) }
    }

    fun disable() {
        val ui = mutable.value
        val session = sessions.value as? SessionState.Authenticated ?: return
        if (ui.session !== session || !ui.enabled || ui.busy) return
        mutable.value = ui.copy(working = true, failure = null)
        viewModelScope.launch {
            try {
                manageSession.disable(session)
                if (sessions.value === session) mutable.value = mutable.value.copy(enabled = false)
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                if (sessions.value === session) mutable.value = mutable.value.copy(failure = failure(e))
            } finally {
                if (sessions.value === session) mutable.value = mutable.value.copy(working = false)
            }
        }
    }
}
