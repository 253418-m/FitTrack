package com.upchiapas.fittrack.features.routines.data

import com.upchiapas.fittrack.core.database.RoutineSyncEntity
import com.upchiapas.fittrack.core.network.SessionSnapshot
import com.upchiapas.fittrack.features.auth.data.AuthApi
import com.upchiapas.fittrack.features.coaching.data.*
import com.upchiapas.fittrack.features.routines.data.local.RoutineLocalDataSource
import com.upchiapas.fittrack.features.routines.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import retrofit2.HttpException
import java.io.IOException
import java.time.Instant

class OfflineRoutineRepository(
    private val api: RoutineApi, private val coaching: CoachingApi,
    private val auth: AuthApi, private val local: RoutineLocalDataSource,
    private val session: SessionSnapshot, private val json: Json
) : AthleteRoutineStore {
    private val gate = Mutex()
    private var generation = 0L
    private fun lease(owner: String) = session.current?.takeIf { it.ownerId == owner && it.expiresAt > System.currentTimeMillis() }?.generation
        ?: throw RoutineFailure("UNAUTHENTICATED")
    private fun requireLease(owner: String, value: Long) { if (lease(owner) != value) throw CancellationException("Session changed") }
    override suspend fun invalidate(owner: String) = gate.withLock {
        generation++
        local.invalidate(owner)
    }
    override suspend fun refresh(owner: String): AthleteSnapshot = gate.withLock {
        val lease = lease(owner)
        val version = ++generation
        try {
            val me = auth.me()
            require(me.id == owner && me.role == "ATHLETE")
            requireLease(owner, lease)
            val link = coaching.current().relationship
            requireLease(owner, lease)
            if (link == null || link.ended_at != null) {
                val hadSnapshot = local.read(owner, lease) != null
                local.invalidate(owner)
                return@withLock AthleteSnapshot(if(hadSnapshot || link != null)RoutineAccess.Revoked else RoutineAccess.Online,
                    null, emptyList(), null, noActiveRelationship = true)
            }
            require(link.athlete.id == owner)
            val old = local.read(owner, lease)
            if (old != null && old.first.relationshipId != link.id) local.invalidate(owner)
            val rows = api.list(null, null)
            requireLease(owner, lease)
            require(version == generation)
            require(rows.map { it.id }.distinct().size == rows.size)
            require(rows.all { it.athlete.id == owner && it.relationshipId == link.id && it.trainer.id == link.trainer.id })
            val domain = rows.map { it.domain() }
            // Revalidate the link after download, before committing a complete snapshot.
            val finalLink = coaching.current().relationship
            requireLease(owner, lease)
            if (finalLink?.id != link.id || finalLink.ended_at != null) {
                local.invalidate(owner)
                return@withLock AthleteSnapshot(RoutineAccess.Revoked, null, emptyList(), null)
            }
            val now = System.currentTimeMillis()
            local.replace(owner, lease, RoutineSyncEntity(owner, link.id, link.trainer.id, now,
                json.encodeToString(link)), rows)
            AthleteSnapshot(RoutineAccess.Online, link.domain(), domain, Instant.ofEpochMilli(now))
        } catch (e: CancellationException) { throw e
        } catch (e: HttpException) {
            requireLease(owner, lease)
            if (e.code() in setOf(401, 403, 404)) local.invalidate(owner)
            if (e.code() in 500..599) return@withLock cached(owner, lease, "SERVICE_UNAVAILABLE")
            throw RoutineFailure(when(e.code()) { 401 -> "UNAUTHENTICATED"; 403 -> "FORBIDDEN"; 404 -> "ROUTINE_NOT_FOUND"; else -> "SERVICE_UNAVAILABLE" })
        } catch (e: IOException) {
            requireLease(owner, lease)
            cached(owner, lease, if(e is java.net.SocketTimeoutException) "TIMEOUT" else "OFFLINE")
        }
    }

    private suspend fun cached(owner: String, lease: Long, reason: String): AthleteSnapshot {
        val cached = local.read(owner, lease)
        requireLease(owner, lease)
        if (cached == null) return AthleteSnapshot(RoutineAccess.OfflineNoCache, null, emptyList(), null)
        return AthleteSnapshot(
            if (cached.second.isEmpty()) RoutineAccess.OfflineCachedEmpty else RoutineAccess.OfflineCached,
            json.decodeFromString<RelationshipDto>(cached.first.relationshipPayload).domain(),
            cached.second, Instant.ofEpochMilli(cached.first.syncedAt), reason
        )
    }
    private fun Routine.dto() = RoutineDto(id,relationshipId,MemberDto(athlete.id,athlete.name,athlete.username),
        MemberDto(trainer.id,trainer.name,trainer.username),scheduledDate.toString(),name,muscleGroup,level,
        durationMinutes,status.name,completedAt?.toString(),createdAt.toString(),updatedAt.toString(),revision,
        exercises.map{ExerciseDto(it.id,it.name,it.sets,it.repetitions,it.position,it.completedAt?.toString())},cancelledAt?.toString(),cancellationReason)
    override suspend fun confirmed(owner: String, routine: Routine) = gate.withLock {
        val lease=lease(owner)
        val cached=local.read(owner,lease) ?: return@withLock
        require(routine.athlete.id==owner && routine.relationshipId==cached.first.relationshipId)
        val rows=cached.second.map{if(it.id==routine.id && it.revision<=routine.revision)routine else it}
        local.replace(owner,lease,cached.first,rows.map{it.dto()})
    }
    override suspend fun detail(owner: String, id: String, offline: Boolean): Routine? = gate.withLock {
        val lease = lease(owner)
        val cached = local.read(owner, lease) ?: return@withLock null
        if (offline) return@withLock cached.second.firstOrNull { it.id == id }
        try {
            val row = api.get(id).domain()
            requireLease(owner, lease)
            require(row.id == id && row.athlete.id == owner && row.relationshipId == cached.first.relationshipId)
            row
        } catch(e: IOException) {
            requireLease(owner, lease)
            cached.second.firstOrNull { it.id == id }
        } catch(e: HttpException) {
            requireLease(owner, lease)
            if (e.code() in 500..599) return@withLock cached.second.firstOrNull { it.id == id }
            if(e.code() in setOf(401,403,404)) {
                local.remove(owner, id)
                if(e.code()!=401) {
                    try {
                        val link = coaching.current().relationship
                        if(link?.id != cached.first.relationshipId) local.invalidate(owner)
                    } catch(e:CancellationException){throw e} catch(_:Exception){local.invalidate(owner)}
                }
            }
            throw RoutineFailure(when(e.code()){401->"UNAUTHENTICATED";403->"FORBIDDEN";404->"ROUTINE_NOT_FOUND";else->"SERVICE_UNAVAILABLE"})
        }
    }
}
