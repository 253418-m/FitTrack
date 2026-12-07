package com.upchiapas.fittrack.features.notifications.domain

import com.upchiapas.fittrack.features.auth.domain.Role
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.UUID

enum class Notice(val role: Role, val destination: String, val title: String, val body: String) {
    ROUTINE_ASSIGNED(Role.ATHLETE, "ROUTINES", "¡Tienes una nueva rutina!",
        "Tu entrenador te ha asignado una nueva rutina. Consulta los detalles."),
    COACHING_ASSIGNED(Role.TRAINER, "ATHLETES", "¡Tienes un nuevo atleta!",
        "Un atleta te ha seleccionado como su entrenador."),
    COACHING_CHANGED(Role.TRAINER, "ATHLETES", "¡Nuevo atleta en tu equipo!",
        "Un atleta ha cambiado de entrenador y ahora forma parte de tu equipo."),
    DAILY_HABITS_REMINDER(Role.ATHLETE, "TODAY", "¡Mantén tu racha diaria!",
        "Tu meta de hábitos sigue pendiente. Completa tus hábitos de hoy y continúa con tu racha.");

    companion object {
        fun remote(data: Map<String, String>, owner: String, role: Role): Notice? {
            val type = entries.firstOrNull { it.name == data["event_type"] } ?: return null
            val resource = data["resource_id"] ?: return null
            if (runCatching { UUID.fromString(resource).toString() }.getOrNull() != resource) return null
            if (runCatching { UUID.fromString(owner).toString() }.getOrNull() != owner) return null
            return type.takeIf { it != DAILY_HABITS_REMINDER && it.role == role &&
                data["recipient_id"] == owner && data["destination"] == it.destination &&
                data["event_id"] == "${it.name}:$resource" }
        }
    }
}

fun nextReminder(now: ZonedDateTime, time: LocalTime): ZonedDateTime {
    val today = now.toLocalDate().atTime(time).atZone(now.zone)
    return if (today.isAfter(now)) today else now.toLocalDate().plusDays(1).atTime(time).atZone(now.zone)
}

private val businessZone = ZoneId.of("America/Merida")
private val reminderWindow = Duration.ofHours(3)

internal fun reminderInWindow(now: Instant, due: Instant, expiresAt: Long): Boolean =
    now >= due && now < due.plus(reminderWindow) && now.toEpochMilli() < expiresAt &&
        now.atZone(businessZone).toLocalDate() == due.atZone(businessZone).toLocalDate()
