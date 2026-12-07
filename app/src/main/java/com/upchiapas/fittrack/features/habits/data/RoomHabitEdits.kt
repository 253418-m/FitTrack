package com.upchiapas.fittrack.features.habits.data

import com.upchiapas.fittrack.core.database.OfflineWrites
import com.upchiapas.fittrack.core.network.TokenSnapshot
import com.upchiapas.fittrack.features.habits.domain.*
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
internal data class HabitPatch(val record: String?, val reset: Int, val water: Boolean? = null,
    val sleep: Boolean? = null, val stretch: Boolean? = null, val version: String = "") {
    fun apply(base: HabitDraft) = HabitDraft(water ?: base.water, sleep ?: base.sleep, stretch ?: base.stretching)
    fun edit(from: HabitDraft, to: HabitDraft) = copy(
        water = if (from.water != to.water) to.water else water,
        sleep = if (from.sleep != to.sleep) to.sleep else sleep,
        stretch = if (from.stretching != to.stretching) to.stretching else stretch,
        version = UUID.randomUUID().toString()
    )
    fun matches(day: HabitDay) = reset == day.resetGeneration && (record == null || record == day.id)
}

@Singleton
class RoomHabitEdits @Inject constructor(
    private val store: OfflineWrites, private val habits: HabitRepository,
    private val coordinator: HabitMutationCoordinator, private val json: Json
) : OfflineHabitEdits {
    private val kind = "habit-write"
    private fun today() = LocalDate.now(ZoneId.of("America/Merida"))
    override suspend fun cached(owner: String): HabitSummary? =
        store.rows(store.active(owner), "habit-summary").firstOrNull()?.let {
            json.decodeFromString<HabitSummaryDto>(it.payload).domain()
        }

    override fun edits(owner: String, day: HabitDay) = store.observe(store.active(owner), kind).map { rows ->
        (rows.firstOrNull { it.key == day.date.toString() } ?: rows.lastOrNull { it.error != null })?.let {
            PendingHabits(LocalDate.parse(it.key), json.decodeFromString<HabitPatch>(it.payload).apply(day.draft), it.error)
        }
    }

    override suspend fun enqueue(owner: String, day: HabitDay, from: HabitDraft, to: HabitDraft) {
        require(day.date == today())
        val lease = store.active(owner)
        store.edit(lease, kind, day.date.toString()) { previous ->
            val base = previous?.takeIf { it.error == null }?.let { json.decodeFromString<HabitPatch>(it.payload) }
                ?: HabitPatch(day.id, day.resetGeneration)
            require(base.matches(day))
            json.encodeToString(base.edit(from, to)) to null
        }
        store.schedule(lease)
    }

    override suspend fun discard(owner: String, day: LocalDate) {
        store.edit(store.active(owner), kind, day.toString()) { null }
    }

    suspend fun flush(lease: TokenSnapshot): Boolean {
        for (row in store.rows(lease, kind).filter { it.error == null }) {
            val date = LocalDate.parse(row.key)
            val patch = json.decodeFromString<HabitPatch>(row.payload)
            var conflict: String? = null
            if (date != today()) conflict = "El día terminó antes de sincronizar tus hábitos."
            else try {
                val remote = habits.daily(date)
                store.check(lease)
                // Observe the remote state before releasing an uncertain write from this queue.
                val blocked = coordinator.pending.value
                if (blocked != null && blocked.owner == lease.ownerId && blocked.date == date &&
                    blocked.action == "offline-manual") coordinator.reviewed(blocked)
                if (!patch.matches(remote)) conflict = "Los hábitos se restablecieron. Revisa el estado actualizado."
                else {
                    val desired = patch.apply(remote.draft)
                    if (desired != remote.draft) habits.saveQueued(remote, desired, requireNotNull(lease.ownerId), lease.generation)
                    else coordinator.confirmed(requireNotNull(lease.ownerId), remote, action = "offline-manual")
                }
            } catch (failure: HabitFailure) {
                when (failure.code) {
                    "UNAUTHENTICATED", "FORBIDDEN" -> conflict = "Sin permiso para sincronizar los hábitos."
                    "VALIDATION_ERROR" -> conflict = "El servidor rechazó los cambios de hábitos."
                    else -> return false
                }
            }
            store.edit(lease, kind, row.key) { latest ->
                if (latest != row) latest?.let { it.payload to it.error }
                else conflict?.let { row.payload to it }
            }
        }
        return true
    }
}
