package com.upchiapas.fittrack.features.notifications.data

import android.content.Context
import android.content.BroadcastReceiver
import android.content.Intent
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import dagger.hilt.android.EntryPointAccessors
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.upchiapas.fittrack.core.network.*
import com.upchiapas.fittrack.features.auth.domain.*
import com.upchiapas.fittrack.features.notifications.domain.Notice
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

@Singleton
class PushRuntime @Inject constructor(
    @ApplicationContext private val context: Context,
    private val sessions: SessionRepository,
    private val snapshot: SessionSnapshot,
    private val registration: DeviceRegistration,
    private val publisher: NoticePublisher,
    private val reminders: ReminderWork,
    private val routineAssignments: com.upchiapas.fittrack.features.routines.domain.RoutineAssignments,
    private val offline: com.upchiapas.fittrack.core.database.OfflineWrites
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val tokens = MutableStateFlow<String?>(null)

    fun start() {
        publisher.channels()
        scope.launch {
            var previous: TokenSnapshot? = null
            sessions.state.collect { state ->
                val next = (state as? SessionState.Authenticated)?.takeIf { it.user.role != Role.ADMIN }?.let { snapshot.current }
                if (previous != next) {
                    previous?.let {
                        publisher.close(it)
                        it.ownerId?.let { owner ->
                            reminders.cancel(owner)
                            WorkManager.getInstance(context).cancelAllWorkByTag("remote:$owner")
                        }
                    }
                    if (state is SessionState.Authenticated && state.user.role == Role.ATHLETE && next != null) {
                        reminders.schedule(next, preserveExisting = true)
                        try {
                            if (offline.rows(next, "habit-write").any { it.error == null } ||
                                offline.rows(next, "exercise-write").any { it.error == null }) offline.schedule(next)
                        } catch (cancelled: CancellationException) {
                            if (!currentCoroutineContext().isActive) throw cancelled
                        } catch (_: Exception) {
                            // The journal remains available for a later attempt.
                        }
                    }
                }
                previous = next
            }
        }
        scope.launch {
            combine(sessions.state, ConnectivityMonitor(context).available, tokens) { state, online, token ->
                Triple(state, online, token)
            }.collectLatest { (state, online, token) ->
                if (state !is SessionState.Authenticated || state.user.role == Role.ADMIN || !online) return@collectLatest
                val active = snapshot.current?.takeIf { it.ownerId == state.user.id && it.generation == state.generation }
                    ?: return@collectLatest
                repeat(3) { attempt ->
                    val ok = try { registration.sync(active, token) } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) { false }
                    if (ok || snapshot.current != active) return@collectLatest
                    if (attempt < 2) delay(5_000L * (attempt + 1))
                }
            }
        }
    }

    fun tokenChanged(token: String) { tokens.value = token }

    fun incoming(data: Map<String, String>, sentAt: Long) {
        val received = System.currentTimeMillis()
        if (sentAt > 0 && received - sentAt > NOTICE_LIFETIME) return
        if (sessions.state.value != SessionState.Restoring) {
            receive(data)
            return
        }
        val owner = data["recipient_id"] ?: return
        val event = Notice.entries.firstOrNull { it.name == data["event_type"] } ?: return
        if (Notice.remote(data, owner, event.role) == null) return
        val accepted = NOTICE_FIELDS.map { it to data.getValue(it) }.toTypedArray()
        val work = OneTimeWorkRequestBuilder<RemoteNoticeWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setInputData(workDataOf(*accepted, "received" to received))
            .addTag("remote:$owner")
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            "push:$owner:${data.getValue("event_id")}", ExistingWorkPolicy.KEEP, work
        )
    }

    fun receive(data: Map<String, String>) {
        val active = snapshot.current ?: return
        val state = sessions.state.value as? SessionState.Authenticated ?: return
        if (state.generation != active.generation || state.user.id != active.ownerId) return
        val notice = Notice.remote(data, state.user.id, state.user.role) ?: return
        if (notice == Notice.ROUTINE_ASSIGNED) routineAssignments.notify(state.user.id, state.generation)
        publisher.show(active, notice, data.getValue("event_id"))
    }

    fun timeChanged() {
        scope.launch {
            val state = sessions.state.value as? SessionState.Authenticated ?: return@launch
            val active = snapshot.current ?: return@launch
            if (active.ownerId == state.user.id && active.generation == state.generation && state.user.role == Role.ATHLETE)
                reminders.schedule(active)
        }
    }
}

@AndroidEntryPoint
class FitTrackMessagingService : FirebaseMessagingService() {
    @Inject lateinit var push: PushRuntime
    override fun onNewToken(token: String) = push.tokenChanged(token)
    override fun onMessageReceived(message: RemoteMessage) = push.incoming(message.data, message.sentTime)
}

private const val NOTICE_LIFETIME = 60 * 60 * 1000L
private val NOTICE_FIELDS = listOf("event_type", "event_id", "destination", "recipient_id", "resource_id")

class RemoteNoticeWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        if (System.currentTimeMillis() - inputData.getLong("received", 0) !in 0..NOTICE_LIFETIME)
            return Result.success()
        val data = NOTICE_FIELDS.associateWith { inputData.getString(it) ?: return Result.success() }
        val deps = EntryPointAccessors.fromApplication(applicationContext, ReminderEntryPoint::class.java)
        if (deps.sessions().state.value == SessionState.Restoring) {
            withTimeoutOrNull(15_000) { deps.sessions().restore() }
        }
        if (deps.sessions().state.value == SessionState.Restoring && runAttemptCount < 2)
            return Result.retry()
        deps.runtime().receive(data)
        return Result.success()
    }
}

@AndroidEntryPoint
class ReminderTimeReceiver : BroadcastReceiver() {
    @Inject lateinit var runtime: PushRuntime
    override fun onReceive(context: Context, intent: Intent) = runtime.timeChanged()
}
