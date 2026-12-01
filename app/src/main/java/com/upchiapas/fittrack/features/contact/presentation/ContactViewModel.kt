package com.upchiapas.fittrack.features.contact.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.upchiapas.fittrack.features.auth.domain.ObserveSession
import com.upchiapas.fittrack.features.auth.domain.SessionState
import com.upchiapas.fittrack.features.contact.domain.*
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal data class ContactUiState(
    val draft: ContactDraft = ContactDraft(),
    val busy: Boolean = false,
    val showValidation: Boolean = false,
    val result: ContactResult? = null,
    val rateLimited: Boolean = false
)

@HiltViewModel
internal class ContactViewModel @Inject constructor(
    observe: ObserveSession,
    private val sendMessage: SendContactMessageUseCase
) : ViewModel() {
    private val sessions = observe()
    private val mutable = MutableStateFlow(ContactUiState())
    val state = mutable.asStateFlow()
    private var session = currentSession()
    private var operation: Job? = null

    init {
        viewModelScope.launch { sessions.collect { syncSession() } }
    }

    private fun currentSession(): ContactSession? =
        (sessions.value as? SessionState.Authenticated)?.let { ContactSession(it.user.id, it.generation) }

    private fun syncSession() {
        val current = currentSession()
        if (current == session) return
        operation?.cancel()
        session = current
        mutable.value = ContactUiState()
    }

    fun edit(draft: ContactDraft) {
        syncSession()
        val state = mutable.value
        if (session != null && !state.busy && state.result != ContactResult.Received) {
            mutable.value = state.copy(draft = draft, result = state.result.takeIf {
                it is ContactResult.Uncertain || state.rateLimited
            })
        }
    }

    fun dismissReceipt() {
        if (mutable.value.result == ContactResult.Received) mutable.value = mutable.value.copy(result = null)
    }

    fun allowResend() {
        syncSession()
        if (mutable.value.result == ContactResult.Uncertain) mutable.value = mutable.value.copy(result = null)
    }

    fun submit() {
        syncSession()
        val owner = session ?: return
        val state = mutable.value
        if (state.busy || state.rateLimited || state.result == ContactResult.Uncertain) return
        if (!state.draft.valid()) {
            mutable.value = state.copy(showValidation = true, result = ContactResult.Invalid)
            return
        }
        mutable.value = state.copy(busy = true, result = null)
        operation = viewModelScope.launch {
            val result = sendMessage(state.draft, owner)
            if (currentSession() != owner) return@launch
            if (result == ContactResult.Received) {
                mutable.value = ContactUiState(result = result)
            } else {
                val wait = (result as? ContactResult.Limited)?.waitSeconds ?: 0L
                mutable.value = state.copy(result = result, rateLimited = wait > 0L)
                if (wait > 0L) {
                    delay(wait * 1000)
                    if (currentSession() == owner) mutable.value = mutable.value.copy(rateLimited = false)
                }
            }
        }
    }
}
