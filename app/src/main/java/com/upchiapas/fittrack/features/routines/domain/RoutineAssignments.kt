package com.upchiapas.fittrack.features.routines.domain

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RoutineAssignments @Inject constructor() {
    data class Signal(val owner: String, val generation: Long)

    private val updates = MutableSharedFlow<Signal>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val received = updates.asSharedFlow()

    fun notify(owner: String, generation: Long) {
        updates.tryEmit(Signal(owner, generation))
    }
}
