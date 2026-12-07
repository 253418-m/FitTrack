package com.upchiapas.fittrack.core.database

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.upchiapas.fittrack.core.network.SessionSnapshot
import com.upchiapas.fittrack.features.auth.domain.AuthError
import com.upchiapas.fittrack.features.auth.domain.Role
import com.upchiapas.fittrack.features.auth.domain.SessionRepository
import com.upchiapas.fittrack.features.auth.domain.SessionState
import com.upchiapas.fittrack.features.habits.data.RoomHabitEdits
import com.upchiapas.fittrack.features.routines.data.RoomExerciseEdits
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException

@EntryPoint
@InstallIn(SingletonComponent::class)
interface OfflineSyncEntryPoint {
    fun sessions(): SessionRepository
    fun snapshot(): SessionSnapshot
    fun journal(): OfflineWrites
    fun habitEdits(): RoomHabitEdits
    fun exerciseEdits(): RoomExerciseEdits
}

class OfflineSyncWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val deps = EntryPointAccessors.fromApplication(applicationContext, OfflineSyncEntryPoint::class.java)
        val owner = inputData.getString("owner") ?: return Result.failure()
        val sessions = deps.sessions()
        val before = sessions.state.value
        if (before == SessionState.Restoring || before is SessionState.Recovery &&
            before.error in setOf(AuthError.Offline, AuthError.Timeout, AuthError.Unavailable)) {
            sessions.restore()
        }
        val state = sessions.state.value
        if (state == SessionState.Restoring || state is SessionState.Recovery &&
            state.error in setOf(AuthError.Offline, AuthError.Timeout, AuthError.Unavailable)) return Result.retry()
        if (state !is SessionState.Authenticated || state.user.role != Role.ATHLETE || state.user.id != owner)
            return Result.success()
        val lease = deps.snapshot().current ?: return Result.success()
        if (lease.ownerId != owner || lease.generation != state.generation ||
            lease.expiresAt <= System.currentTimeMillis() || !deps.journal().matches(lease, inputData.getString("lease")))
            return Result.success()
        return try {
            val habits = deps.habitEdits().flush(lease)
            val routines = deps.exerciseEdits().flush(lease)
            if (habits && routines) Result.success() else Result.retry()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            Result.retry()
        }
    }
}
