package com.upchiapas.fittrack.features.notifications.data

import android.content.Context
import androidx.work.*
import com.upchiapas.fittrack.core.network.SessionSnapshot
import com.upchiapas.fittrack.core.network.TokenSnapshot
import com.upchiapas.fittrack.features.auth.domain.AuthError
import com.upchiapas.fittrack.features.auth.domain.Role
import com.upchiapas.fittrack.features.auth.domain.SessionRepository
import com.upchiapas.fittrack.features.auth.domain.SessionState
import com.upchiapas.fittrack.features.habits.domain.HabitRepository
import com.upchiapas.fittrack.features.habits.domain.OfflineHabitEdits
import com.upchiapas.fittrack.features.habits.domain.isTemporaryHabitReadFailure
import com.upchiapas.fittrack.features.notifications.domain.Notice
import com.upchiapas.fittrack.features.notifications.domain.nextReminder
import com.upchiapas.fittrack.features.notifications.domain.reminderInWindow
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull

data class ReminderPreference(val enabled: Boolean = false, val time: LocalTime = LocalTime.of(20, 0))

@Singleton
class ReminderWork @Inject constructor(@ApplicationContext private val context: Context, private val snapshot: SessionSnapshot) {
    private val prefs = context.getSharedPreferences("habit_reminders", Context.MODE_PRIVATE)
    private val manager get() = WorkManager.getInstance(context)
    private val clock get() = Clock.systemDefaultZone()

    fun read(owner: String) = ReminderPreference(prefs.getBoolean("enabled:$owner", false),
        LocalTime.ofSecondOfDay(prefs.getLong("time:$owner", 20 * 3600L)))

    @Synchronized
    fun change(active: TokenSnapshot, choice: ReminderPreference): Boolean {
        val owner = active.ownerId ?: return false
        if (snapshot.current != active) return false
        if (!prefs.edit().putBoolean("enabled:$owner", choice.enabled)
                .putLong("time:$owner", choice.time.toSecondOfDay().toLong()).commit()) return false
        schedule(active)
        return true
    }

    @Synchronized
    fun schedule(active: TokenSnapshot, preserveExisting: Boolean = false) {
        val owner = active.ownerId ?: return
        if (snapshot.current != active || active.expiresAt <= clock.millis()) return
        if (preserveExisting && prefs.getInt("policy:$owner", 0) == 2 &&
            prefs.getLong("expires:$owner", 0) == active.expiresAt &&
            prefs.getLong("due:$owner", 0) > clock.millis() - Duration.ofHours(3).toMillis()) return
        val version = prefs.getLong("version:$owner", 0) + 1
        val preference = read(owner)
        if (!preference.enabled) {
            cancel(owner)
            return
        }
        val now = ZonedDateTime.now(clock)
        val due = nextReminder(now, preference.time)
        if (!prefs.edit().putLong("version:$owner", version).putLong("due:$owner", due.toInstant().toEpochMilli())
                .putLong("expires:$owner", active.expiresAt).putInt("policy:$owner", 2).commit()) return
        val work = OneTimeWorkRequestBuilder<DailyReminderWorker>()
            .setInitialDelay(Duration.between(now, due).toMillis(), TimeUnit.MILLISECONDS)
            .setBackoffCriteria(BackoffPolicy.LINEAR, 15, TimeUnit.MINUTES)
            .setInputData(workDataOf("owner" to owner, "version" to version, "due" to due.toInstant().toEpochMilli(), "sessionExpires" to active.expiresAt))
            .build()
        manager.enqueueUniqueWork(name(owner), ExistingWorkPolicy.REPLACE, work)
    }

    @Synchronized
    fun cancel(owner: String) {
        prefs.edit().putLong("version:$owner", prefs.getLong("version:$owner", 0) + 1).remove("due:$owner").commit()
        manager.cancelUniqueWork(name(owner))
    }

    @Synchronized
    fun advance(active: TokenSnapshot, owner: String, version: Long) {
        if (valid(owner, version) && snapshot.current == active) schedule(active)
    }

    @Synchronized
    fun publishIfCurrent(active: TokenSnapshot, owner: String, version: Long, day: LocalDate, publish: () -> Unit) {
        if (!valid(owner, version) || snapshot.current != active || active.expiresAt <= clock.millis() ||
            prefs.getString("notified:$owner", null) == day.toString()) return
        if (prefs.edit().putString("notified:$owner", day.toString()).commit()) publish()
    }

    @Synchronized
    fun clearDue(owner: String, version: Long) {
        if (valid(owner, version)) prefs.edit().remove("due:$owner").commit()
    }

    fun valid(owner: String, version: Long) = read(owner).enabled && prefs.getLong("version:$owner", 0) == version
    private fun name(owner: String) = "daily_habits:$owner"
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface ReminderEntryPoint {
    fun sessions(): SessionRepository
    fun snapshot(): SessionSnapshot
    fun reminders(): ReminderWork
    fun publisher(): NoticePublisher
    fun runtime(): PushRuntime
    fun habits(): HabitRepository
    fun offlineHabits(): OfflineHabitEdits
}

class DailyReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val deps = EntryPointAccessors.fromApplication(applicationContext, ReminderEntryPoint::class.java)
        val owner = inputData.getString("owner") ?: return Result.success()
        val version = inputData.getLong("version", -1)
        val work = deps.reminders()
        if (!work.valid(owner, version)) return Result.success()
        // A process without a validated session must not use cached identity or remembered biometrics.
        val before = deps.sessions().state.value
        if (before == SessionState.Restoring || before is SessionState.Recovery &&
            before.error in setOf(AuthError.Offline, AuthError.Timeout, AuthError.Unavailable)) {
            withTimeoutOrNull(15_000) { deps.sessions().restore() }
        }
        val active = deps.snapshot().current ?: run {
            val due = Instant.ofEpochMilli(inputData.getLong("due", 0))
            if (runAttemptCount < 2 && Instant.now() < due.plus(Duration.ofHours(3)) &&
                System.currentTimeMillis() < inputData.getLong("sessionExpires", -1) &&
                deps.sessions().state.value !is SessionState.SignedOut) return Result.retry()
            work.clearDue(owner, version)
            return Result.success()
        }
        val state = deps.sessions().state.value as? SessionState.Authenticated ?: return Result.success()
        if (active.ownerId != owner || active.expiresAt != inputData.getLong("sessionExpires", -1) ||
            state.user.role != Role.ATHLETE || state.generation != active.generation) return Result.success()
        val zone = ZoneId.of("America/Merida")
        val now = Instant.now()
        val due = Instant.ofEpochMilli(inputData.getLong("due", 0))
        val day = due.atZone(zone).toLocalDate()
        if (reminderInWindow(now, due, active.expiresAt) && deps.publisher().allowed(NoticePublisher.REMINDERS)) {
            var temporary = true
            val progress = try {
                withTimeoutOrNull(12_000) { deps.habits().daily(day) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                temporary = error.isTemporaryHabitReadFailure()
                null
            }
            if (progress?.date != day && temporary && runAttemptCount < 2 &&
                work.valid(owner, version) && deps.snapshot().current == active) {
                val cached = deps.offlineHabits().cached(owner)?.today
                if (cached?.date != day || !cached.goalReached) return Result.retry()
            }
            if (progress?.date == day && !progress.goalReached &&
                reminderInWindow(Instant.now(), due, active.expiresAt)) {
                work.publishIfCurrent(active, owner, version, day) {
                    deps.publisher().show(active, Notice.DAILY_HABITS_REMINDER, "daily:$day")
                }
            }
        }
        work.advance(active, owner, version)
        return Result.success()
    }
}
