package com.upchiapas.fittrack.features.haptics.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import com.upchiapas.fittrack.features.auth.domain.ObserveSession
import com.upchiapas.fittrack.features.auth.domain.SessionState
import com.upchiapas.fittrack.features.haptics.domain.Haptics
import com.upchiapas.fittrack.features.haptics.domain.VibrationPreference
import com.upchiapas.fittrack.features.steps.domain.StepForeground
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

private val Context.vibrationStore by preferencesDataStore("vibration_preferences")

@Singleton
class HapticsRepository internal constructor(
    private val store: DataStore<Preferences>,
    observe: ObserveSession,
    foreground: StepForeground,
    private val hardware: VibrationDataSource
) : Haptics {
    @Inject constructor(
        @ApplicationContext context: Context,
        observe: ObserveSession,
        foreground: StepForeground,
        hardware: VibrationDataSource
    ) : this(context.vibrationStore, observe, foreground, hardware)
    private val sessions = observe()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val available = runCatching { hardware.available() }.getOrDefault(false)
    private val mutable = MutableStateFlow(VibrationPreference(available = available))
    override val preference = mutable.asStateFlow()
    private val edits = Mutex()
    private var visible = false
    private var visibilityVersion = 0L
    private var disablingOwner: String? = null
    private val readAttempt = MutableStateFlow(0)

    init {
        scope.launch {
            combine(sessions, readAttempt) { session, _ -> session }.collectLatest { session ->
                runCatching { hardware.cancel() }
                val owner = (session as? SessionState.Authenticated)?.user?.id
                mutable.value = VibrationPreference(owner, available = available)
                if (owner != null) store.data.catch {
                    if (it !is java.io.IOException) throw it
                    mutable.value = VibrationPreference(owner, available = available, readFailed = true)
                }.collect { saved ->
                    mutable.update { it.copy(enabled = saved[key(owner)] ?: true, readFailed = false) }
                }
            }
        }
        scope.launch {
            foreground.foreground.collect {
                visible = it
                visibilityVersion++
                if (!it) runCatching { hardware.cancel() }
            }
        }
    }

    private fun key(owner: String) = booleanPreferencesKey("enabled_$owner")
    private fun authorized(owner: String) = (sessions.value as? SessionState.Authenticated)?.let {
        it.user.id == owner && it.expiresAt > System.currentTimeMillis()
    } == true

    override suspend fun setEnabled(owner: String, enabled: Boolean) = withContext(Dispatchers.Main.immediate) {
        val session = sessions.value
        edits.withLock {
            if (sessions.value !== session || !authorized(owner) ||
                mutable.value.owner != owner || mutable.value.enabled == null) return@withLock
            fun currentSession() = sessions.value === session && authorized(owner)
            mutable.update { it.copy(saving = true, saveFailed = false) }
            if (!enabled) {
                disablingOwner = owner
                runCatching { hardware.cancel() }
            }
            try {
                store.edit { if (currentSession()) it[key(owner)] = enabled }
                if (currentSession()) mutable.update { it.copy(enabled = enabled) }
            } catch (_: java.io.IOException) {
                if (currentSession()) mutable.update { it.copy(saveFailed = true) }
            } finally {
                disablingOwner = null
                if (currentSession()) mutable.update { it.copy(saving = false) }
            }
        }
    }

    override fun retryPreference(owner: String) {
        if (authorized(owner) && mutable.value.owner == owner && mutable.value.readFailed) {
            readAttempt.update { it + 1 }
        }
    }

    private fun canPlay(owner: String) =
        visible && available && disablingOwner != owner && authorized(owner) &&
            preference.value.owner == owner && preference.value.enabled == true

    override fun confirm(owner: String) {
        if (canPlay(owner)) runCatching { hardware.play() }
    }

    override fun confirmDailyGoal(owner: String, date: LocalDate, generation: Int, stepsReached: Boolean, isCurrent: () -> Boolean) {
        val session = sessions.value
        val visibility = visibilityVersion
        val eligible = canPlay(owner)
        scope.launch {
            fun currentDay() = sessions.value === session && authorized(owner) && isCurrent() &&
                date == LocalDate.now(ZoneId.of("America/Merida"))
            if (!currentDay()) return@launch
            val receipt = stringPreferencesKey("daily_goal_$owner")
            val event = "$date/$generation"
            var first = false
            try {
                store.edit {
                    val recordedGeneration = it[receipt]?.takeIf { value -> value.startsWith("$date/") }
                        ?.substringAfter('/')?.toIntOrNull() ?: -1
                    if (currentDay() && generation > recordedGeneration) {
                        it[receipt] = event
                        first = true
                    }
                }
            } catch (_: java.io.IOException) {
                // Without a durable receipt, only the independently confirmed steps event can play.
                first = false
            }
            if ((first || stepsReached) && eligible && visibility == visibilityVersion && currentDay()) confirm(owner)
        }
    }
}
