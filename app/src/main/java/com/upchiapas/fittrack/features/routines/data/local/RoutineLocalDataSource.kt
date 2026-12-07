package com.upchiapas.fittrack.features.routines.data.local

import androidx.room.withTransaction
import com.upchiapas.fittrack.core.database.*
import com.upchiapas.fittrack.core.network.SessionSnapshot
import com.upchiapas.fittrack.features.routines.data.*
import com.upchiapas.fittrack.features.routines.domain.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json

/** Serialized against logout; a captured lease never authorizes another session. */
class RoutineLocalDataSource(
    private val db: RoutineDatabase, private val session: SessionSnapshot, private val json: Json
) {
    private val gate = Mutex()
    private fun valid(owner: String, lease: Long) = session.current?.let {
        it.ownerId == owner && it.generation == lease && it.expiresAt > System.currentTimeMillis()
    } == true
    suspend fun clearAll() = gate.withLock { db.routines().clearAll() }
    suspend fun invalidate(owner: String) = gate.withLock { db.routines().clear(owner) }
    suspend fun remove(owner: String, id: String) = gate.withLock { db.routines().deleteRoutine(owner, id) }
    suspend fun read(owner: String, lease: Long): Pair<RoutineSyncEntity, List<Routine>>? = gate.withLock {
        if (!valid(owner, lease)) return@withLock null
        db.withTransaction {
            val dao = db.routines()
            val meta = dao.metadata(owner) ?: return@withTransaction null
            val rows = dao.routines(owner).map { row ->
                val dto = json.decodeFromString<RoutineDto>(row.publicPayload)
                dto.copy(exercises = dao.exercises(owner, row.id).map {
                    ExerciseDto(it.id, it.name, it.sets, it.repetitions, it.position, it.completedAt)
                }).domain()
            }
            if (!valid(owner, lease)) null else meta to rows
        }
    }
    suspend fun replace(owner: String, lease: Long, metadata: RoutineSyncEntity, rows: List<RoutineDto>) = gate.withLock {
        if (!valid(owner, lease)) throw CancellationException("Session changed")
        db.withTransaction {
            val routines = rows.map { r ->
                CachedRoutineEntity(owner, r.id, r.relationshipId, r.trainer.id, r.scheduledDate,
                    r.revision, r.status, metadata.syncedAt, json.encodeToString(r.copy(exercises = emptyList())))
            }
            val exercises = rows.flatMap { r -> r.exercises.map {
                CachedExerciseEntity(owner, r.id, it.id, it.name, it.sets, it.repetitions, it.position, it.completedAt)
            } }
            db.routines().replace(metadata, routines, exercises)
            if (!valid(owner, lease)) throw CancellationException("Session changed")
        }
    }
}
