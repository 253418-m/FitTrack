package com.upchiapas.fittrack.features.routines.domain

import com.upchiapas.fittrack.features.coaching.domain.CoachingRelationship
import java.time.Instant

interface RoutineConnectivity { val available: kotlinx.coroutines.flow.Flow<Boolean> }

enum class RoutineAccess { Online, OfflineCached, OfflineCachedEmpty, OfflineNoCache, Revoked }
data class AthleteSnapshot(
    val access: RoutineAccess, val relationship: CoachingRelationship?,
    val routines: List<Routine>, val syncedAt: Instant?, val error: String? = null,
    val noActiveRelationship: Boolean = false
)
interface AthleteRoutineStore {
    suspend fun refresh(owner: String): AthleteSnapshot
    suspend fun detail(owner: String, id: String, offline: Boolean): Routine?
    suspend fun invalidate(owner: String)
    suspend fun confirmed(owner: String, routine: Routine) { invalidate(owner) }
}
class SyncAthleteRoutines(private val repository: AthleteRoutineStore) {
    suspend operator fun invoke(owner: String) = repository.refresh(owner)
    suspend fun detail(owner: String, id: String, offline: Boolean) = repository.detail(owner, id, offline)
    suspend fun invalidate(owner: String) = repository.invalidate(owner)
    suspend fun confirmed(owner: String, routine: Routine) = repository.confirmed(owner, routine)
}
