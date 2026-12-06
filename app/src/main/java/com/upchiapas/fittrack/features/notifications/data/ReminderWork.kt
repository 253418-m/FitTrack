package com.upchiapas.fittrack.features.notifications.data

import android.content.Context
import androidx.work.*
import com.upchiapas.fittrack.core.network.SessionSnapshot
import com.upchiapas.fittrack.core.network.TokenSnapshot
import com.upchiapas.fittrack.features.auth.domain.Role
import com.upchiapas.fittrack.features.auth.domain.SessionRepository
import com.upchiapas.fittrack.features.auth.domain.SessionState
import com.upchiapas.fittrack.features.habits.domain.HabitRepository
import com.upchiapas.fittrack.features.notifications.domain.Notice
import com.upchiapas.fittrack.features.notifications.domain.nextReminder
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException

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
        if (preserveExisting && prefs.getLong("expires:$owner", 0) == active.expiresAt &&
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
                .putLong("expires:$owner", active.expiresAt).commit()) return
        val work = OneTimeWorkRequestBuilder<DailyReminderWorker>()
            .setInitialDelay(Duration.between(now, due).toMillis(), TimeUnit.MILLISECONDS)
            .setBackoffCriteria(BackoffPolicy.LINEAR, 15, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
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
    fun publishIfCurrent(active: TokenSnapshot, owner: String, version: Long, publish: () -> Unit) {
        if (valid(owner, version) && snapshot.current == active) publish()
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
}

class DailyReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val deps = EntryPointAccessors.fromApplication(applicationContext, ReminderEntryPoint::class.java)
        val owner = inputData.getString("owner") ?: return Result.success()
        val version = inputData.getLong("version", -1)
        val work = deps.reminders()
        if (!work.valid(owner, version)) return Result.success()
        // A process without a validated session must not use cached identity or remembered biometrics.
        if (deps.sessions().state.value == SessionState.Restoring) {
            kotlinx.coroutines.withTimeoutOrNull(15_000) { deps.sessions().restore() }
        }
        val active = deps.snapshot().current ?: return if (runAttemptCount < 2) Result.retry() else Result.success()
        val state = deps.sessions().state.value as? SessionState.Authenticated ?: return Result.success()
        if (active.ownerId != owner || active.expiresAt != inputData.getLong("sessionExpires", -1) ||
            state.user.role != Role.ATHLETE || state.generation != active.generation) return Result.success()
        val zone = ZoneId.of("America/Merida")
        val now = Instant.now()
        val due = Instant.ofEpochMilli(inputData.getLong("due", 0))
        val day = due.atZone(zone).toLocalDate()
        if (now >= due && now.atZone(zone).toLocalDate() == day && now < due.plus(Duration.ofHours(3)) &&
            now.toEpochMilli() < active.expiresAt && deps.publisher().allowed(NoticePublisher.REMINDERS)) {
            val progress = try { deps.habits().daily(day) } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (runAttemptCount < 2 && work.valid(owner, version) && deps.snapshot().current == active) return Result.retry()
                null
            }
            val checkedAt = Instant.now()
            if (progress?.date == day && !progress.goalReached && checkedAt.atZone(zone).toLocalDate() == day &&
                checkedAt < due.plus(Duration.ofHours(3))) {
                work.publishIfCurrent(active, owner, version) {
                    deps.publisher().show(active, Notice.DAILY_HABITS_REMINDER, "daily:$day")
                }
            }
        }
        work.advance(active, owner, version)
        return Result.success()
    }
}
