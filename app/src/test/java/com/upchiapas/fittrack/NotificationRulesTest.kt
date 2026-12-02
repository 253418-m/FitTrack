package com.upchiapas.fittrack

import com.upchiapas.fittrack.features.auth.domain.Role
import com.upchiapas.fittrack.features.notifications.domain.Notice
import com.upchiapas.fittrack.features.notifications.domain.nextReminder
import java.time.LocalTime
import java.time.ZonedDateTime
import java.util.UUID
import org.junit.Assert.*
import org.junit.Test

class NotificationRulesTest {
    @Test fun remoteEventsRequireMatchingAccountRoleAndRoute() {
        val owner = UUID.randomUUID().toString()
        val resource = UUID.randomUUID().toString()
        Notice.entries.filter { it != Notice.DAILY_HABITS_REMINDER }.forEach { event ->
            val message = mapOf("event_type" to event.name, "event_id" to "${event.name}:$resource",
                "destination" to event.destination, "recipient_id" to owner, "resource_id" to resource)
            assertEquals(event, Notice.remote(message, owner, event.role))
            assertNull(Notice.remote(message, UUID.randomUUID().toString(), event.role))
            assertNull(Notice.remote(message, owner, Role.entries.first { it != event.role }))
            assertNull(Notice.remote(message + ("destination" to "TODAY"), owner, event.role))
            assertNull(Notice.remote(message + ("event_id" to ""), owner, event.role))
        }
    }

    @Test fun nextOccurrenceUsesCivilTimeAcrossDst() {
        val now = ZonedDateTime.parse("2026-03-07T20:30:00-05:00[America/New_York]")
        val next = nextReminder(now, LocalTime.of(20, 0))
        assertEquals(ZonedDateTime.parse("2026-03-08T20:00:00-04:00[America/New_York]"), next)
        assertEquals(now.toLocalDate(), nextReminder(now, LocalTime.of(21, 0)).toLocalDate())
    }
}
