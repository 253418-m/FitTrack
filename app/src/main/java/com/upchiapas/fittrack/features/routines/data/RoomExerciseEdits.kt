package com.upchiapas.fittrack.features.routines.data

import com.upchiapas.fittrack.core.database.OfflineWrites
import com.upchiapas.fittrack.core.network.AuthorizedSession
import com.upchiapas.fittrack.core.network.TokenSnapshot
import com.upchiapas.fittrack.features.haptics.domain.ConfirmHaptic
import com.upchiapas.fittrack.features.routines.data.local.RoutineLocalDataSource
import com.upchiapas.fittrack.features.routines.domain.*
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import retrofit2.HttpException

@Serializable
internal data class QueuedExercise(val routineId: String, val exerciseId: String, val date: String,
    val relationshipId: String, val structure: List<String>) {
    fun matches(routine: Routine, owner: String): Boolean =
        routine.id == routineId && routine.athlete.id == owner && routine.relationshipId == relationshipId &&
            routine.scheduledDate.toString() == date && structure == routine.syncStructure() &&
            routine.exercises.any { it.id == exerciseId }
}

internal fun Routine.syncStructure(): List<String> =
    listOf(name, muscleGroup, level, durationMinutes.toString(), trainer.id) +
        exercises.sortedBy { it.position }.flatMap {
            listOf(it.id, it.name, it.sets.toString(), it.repetitions.toString(), it.position.toString())
        }

@Singleton
class RoomExerciseEdits @Inject constructor(
    private val store: OfflineWrites, private val cache: RoutineLocalDataSource,
    private val routines: AthleteRoutineStore, private val api: RoutineApi,
    private val updates: RoutineAssignments, private val confirm: ConfirmHaptic, private val json: Json
) : OfflineExerciseEdits {
    private val kind = "exercise-write"
    private fun today() = LocalDate.now(ZoneId.of("America/Merida")).toString()

    override fun observe(owner: String) = store.observe(store.active(owner), kind).map { rows ->
        rows.map { row ->
            val pending = json.decodeFromString<QueuedExercise>(row.payload)
            PendingExercise(pending.routineId, pending.exerciseId, row.error)
        }
    }

    override suspend fun enqueue(owner: String, routine: Routine, exerciseId: String) {
        val lease = store.active(owner)
        val pending = QueuedExercise(routine.id, exerciseId, routine.scheduledDate.toString(),
            routine.relationshipId, routine.syncStructure())
        val snapshot = cache.read(owner, lease.generation) ?: throw RoutineFailure("ROUTINE_NOT_FOUND")
        val saved = snapshot.second.firstOrNull { it.id == routine.id }
        require(saved != null && snapshot.first.relationshipId == pending.relationshipId &&
            pending.matches(saved, owner) && pending.date == today() && saved.status == RoutineStatus.PENDING &&
            saved.cancelledAt == null && saved.exercises.any { it.id == exerciseId && it.completedAt == null })
        store.edit(lease, kind, "${pending.date}/${routine.id}/$exerciseId") { previous ->
            previous?.let { it.payload to it.error } ?: (json.encodeToString(pending) to null)
        }
        store.schedule(lease)
    }

    override suspend fun dismissFailures(owner: String) {
        val lease = store.active(owner)
        for (row in store.rows(lease, kind).filter { it.error != null }) {
            store.edit(lease, kind, row.key) { latest ->
                latest?.takeUnless { it == row }?.let { it.payload to it.error }
            }
        }
    }

    suspend fun flush(lease: TokenSnapshot): Boolean {
        val owner = requireNotNull(lease.ownerId)
        for (row in store.rows(lease, kind).filter { it.error == null }) {
            val pending = json.decodeFromString<QueuedExercise>(row.payload)
            var error: String? = null
            var completedNow = false
            if (pending.date != today()) error = "Terminó el día de una rutina antes de sincronizarla."
            else try {
                val before = api.get(pending.routineId).domain()
                store.check(lease)
                if (!pending.matches(before, owner) || before.cancelledAt != null)
                    error = "Cambió una rutina guardada. Revisa sus ejercicios antes de confirmar."
                else {
                    val receipt = if (before.exercises.any { it.id == pending.exerciseId && it.completedAt != null })
                        before
                    else {
                        if (before.status != RoutineStatus.PENDING) throw RoutineFailure("ROUTINE_NOT_COMPLETABLE")
                        val response = api.completeExercise(pending.routineId, pending.exerciseId, AuthorizedSession(lease))
                        if (!response.isSuccessful) throw HttpException(response)
                        val result = requireNotNull(response.body()).domain()
                        store.check(lease)
                        require(pending.matches(result, owner) &&
                            result.exercises.any { it.id == pending.exerciseId && it.completedAt != null })
                        completedNow = result.status == RoutineStatus.COMPLETED && result.completedAt != null &&
                            response.headers().values("X-Routine-Completion-Created").singleOrNull() == "true"
                        result
                    }
                    routines.confirmed(owner, receipt)
                }
            } catch (failure: HttpException) {
                if (failure.code() == 408 || failure.code() == 429 || failure.code() >= 500) return false
                error = "No se pudo sincronizar un ejercicio. La rutina cambió o ya no está disponible."
                store.check(lease)
                if (failure.code() in setOf(403, 404)) cache.remove(owner, pending.routineId)
            } catch (_: IOException) {
                return false
            } catch (_: RoutineFailure) {
                error = "La rutina ya no admite confirmaciones."
            } catch (_: IllegalArgumentException) {
                error = "El estado de la rutina cambió o la confirmación no pudo verificarse."
            }
            store.edit(lease, kind, row.key) { error?.let { row.payload to it } }
            if (completedNow && error == null) {
                store.check(lease)
                confirm(owner)
            }
            updates.notify(owner, lease.generation)
        }
        return true
    }
}
