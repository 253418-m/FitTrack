package com.upchiapas.fittrack

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.WorkManager
import com.upchiapas.fittrack.core.network.SessionSnapshot
import com.upchiapas.fittrack.core.network.TokenSnapshot
import com.upchiapas.fittrack.features.notifications.data.ReminderPreference
import com.upchiapas.fittrack.features.notifications.data.ReminderWork
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID
import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Test

class ReminderSchedulingTest {
    @Test fun changingHourReplacesTheWorkAndDisablingCancelsIt() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val owner = "qa-" + UUID.randomUUID()
        val lease = TokenSnapshot("synthetic", System.currentTimeMillis() + TimeUnit.DAYS.toMillis(1), 1, owner)
        val snapshot = SessionSnapshot().apply { current = lease }
        val work = ReminderWork(context, snapshot)
        val manager = WorkManager.getInstance(context)
        val name = "daily_habits:$owner"
        val preferences = context.getSharedPreferences("habit_reminders", Context.MODE_PRIVATE)
        fun activeIds() = manager.getWorkInfosForUniqueWork(name).get(10, TimeUnit.SECONDS)
            .filterNot { it.state.isFinished }.map { it.id }.toSet()
        try {
            val first = LocalTime.now().plusHours(2)
            assertTrue(work.change(lease, ReminderPreference(true, first)))
            val initial = activeIds().single()
            assertTrue(work.change(lease, ReminderPreference(true, first.plusHours(1))))
            assertNotEquals(initial, activeIds().single())
            val version = preferences.getLong("version:$owner", -1)
            var notices = 0
            val today = LocalDate.now()
            repeat(2) { work.publishIfCurrent(lease, owner, version, today) { notices++ } }
            assertEquals(1, notices)
            assertTrue(work.change(lease, ReminderPreference(false, first)))
            assertTrue(activeIds().isEmpty())
            work.publishIfCurrent(lease, owner, version, today.plusDays(1)) { notices++ }
            assertEquals(1, notices)
            snapshot.current = null
            assertFalse(work.change(lease, ReminderPreference(true, first)))
        } finally {
            manager.cancelUniqueWork(name).result.get(10, TimeUnit.SECONDS)
            val clear = preferences.edit()
            preferences.all.keys.filter { it.endsWith(":$owner") }.forEach { clear.remove(it) }
            clear.commit()
        }
    }
}
