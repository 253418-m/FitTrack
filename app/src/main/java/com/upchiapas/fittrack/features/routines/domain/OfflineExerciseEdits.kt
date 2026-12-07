package com.upchiapas.fittrack.features.routines.domain

import kotlinx.coroutines.flow.Flow

data class PendingExercise(val routineId: String, val exerciseId: String, val error: String?)
interface OfflineExerciseEdits {
    fun observe(owner: String): Flow<List<PendingExercise>>
    suspend fun enqueue(owner: String, routine: Routine, exerciseId: String)
    suspend fun dismissFailures(owner: String)
}
