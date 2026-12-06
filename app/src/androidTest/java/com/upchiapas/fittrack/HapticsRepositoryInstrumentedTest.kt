package com.upchiapas.fittrack

import androidx.test.platform.app.InstrumentationRegistry
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import java.io.IOException
import com.upchiapas.fittrack.features.auth.domain.*
import com.upchiapas.fittrack.features.haptics.data.*
import com.upchiapas.fittrack.features.steps.domain.StepForeground
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.junit.Assert.*
import org.junit.Test
import java.util.UUID

class HapticsRepositoryInstrumentedTest {
    private class Motor : VibrationDataSource {
        var present = true
        var fail = false
        var plays = 0
        var cancels = 0
        override fun available() = present
        override fun play() {
            if (fail) error("Fake motor failure")
            plays++
        }
        override fun cancel() { cancels++ }
    }

    @Test fun datastoreFailureDoesNotEnableVibrationAndCanBeRetried() = runBlocking<Unit> {
        withContext(Dispatchers.Main) {
            var failRead = true
            val store = object : DataStore<Preferences> {
                override val data: Flow<Preferences> = flow {
                    if (failRead) throw IOException("Test read failure")
                    emit(emptyPreferences())
                }
                override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences =
                    throw IOException("Test write failure")
            }
            val session = object : SessionRepository {
                override val state = MutableStateFlow<SessionState>(SessionState.Authenticated(
                    User("qa", "Test", "test", "test@example.invalid", Role.ATHLETE),
                    System.currentTimeMillis() + 60_000))
                override suspend fun restore() = Unit
                override suspend fun logout() { state.value = SessionState.SignedOut() }
            }
            val motor = Motor()
            val repo = HapticsRepository(store, ObserveSession(session),
                object : StepForeground { override val foreground = MutableStateFlow(true) }, motor)
            val failed = withTimeout(5000) { repo.preference.first { it.readFailed } }
            assertNull(failed.enabled)
            repo.confirm("qa")
            assertEquals(0, motor.plays)
            failRead = false
            repo.retryPreference("qa")
            withTimeout(5000) { repo.preference.first { it.enabled == true } }
            repo.setEnabled("qa", false)
            assertTrue(repo.preference.value.saveFailed)
            assertEquals(true, repo.preference.value.enabled)
            session.logout()
        }
    }

    @Test fun failedGoalReceiptDoesNotPlay() = runBlocking<Unit> {
        withContext(Dispatchers.Main) {
            val attempted = CompletableDeferred<Unit>()
            val store = object : DataStore<Preferences> {
                override val data = flowOf(emptyPreferences())
                override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences {
                    transform(emptyPreferences())
                    attempted.complete(Unit)
                    throw IOException("Test failure after preparing the receipt")
                }
            }
            val session = object : SessionRepository {
                override val state = MutableStateFlow<SessionState>(SessionState.Authenticated(
                    User("qa", "Test", "test", "test@example.invalid", Role.ATHLETE),
                    System.currentTimeMillis() + 60_000))
                override suspend fun restore() = Unit
                override suspend fun logout() { state.value = SessionState.SignedOut() }
            }
            val motor = Motor()
            val repo = HapticsRepository(store, ObserveSession(session),
                object : StepForeground { override val foreground = MutableStateFlow(true) }, motor)
            withTimeout(5000) { repo.preference.first { it.enabled == true } }
            repo.confirmDailyGoal("qa", java.time.LocalDate.now(java.time.ZoneId.of("America/Merida")), 0, false) { true }
            withTimeout(5000) { attempted.await() }
            assertEquals(0, motor.plays)
            session.logout()
        }
    }

    @Test fun preferencePersistsAcrossSessionsAndGatesHardware() = runBlocking<Unit> {
        withContext(Dispatchers.Main) {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val a = UUID.randomUUID().toString()
            val b = UUID.randomUUID().toString()
            val session = object : SessionRepository {
                override val state = MutableStateFlow<SessionState>(SessionState.Restoring)
                override suspend fun restore() = Unit
                override suspend fun logout() { state.value = SessionState.SignedOut() }
            }
            val screen = object : StepForeground { override val foreground = MutableStateFlow(true) }
            val motor = Motor()
            val repo = HapticsRepository(context, ObserveSession(session), screen, motor)
            fun signIn(id: String) {
                session.state.value = SessionState.Authenticated(
                    User(id, "Test", "test", "test@example.invalid", Role.ATHLETE),
                    System.currentTimeMillis() + 60_000
                )
            }
            suspend fun expect(id: String, enabled: Boolean) {
                withTimeout(5000) { repo.preference.first { it.owner == id && it.enabled == enabled } }
            }

            repo.confirm(a)
            assertEquals(0, motor.plays)
            signIn(a)
            expect(a, true)
            repo.confirm(a)
            assertEquals(1, motor.plays)
            val cancels = motor.cancels
            repo.setEnabled(a, false)
            expect(a, false)
            assertTrue(motor.cancels > cancels)
            repo.confirm(a)
            assertEquals(1, motor.plays)
            val beforeLogout = motor.cancels
            session.logout()
            withTimeout(5000) { repo.preference.first { it.owner == null } }
            assertTrue(motor.cancels > beforeLogout)
            signIn(b)
            expect(b, true)
            repo.confirm(a)
            assertEquals(1, motor.plays)
            motor.fail = true
            repo.confirm(b)
            motor.fail = false
            val absent = Motor().apply { present = false }
            val withoutMotor = HapticsRepository(context, ObserveSession(session), screen, absent)
            withTimeout(5000) { withoutMotor.preference.first { it.owner == b && it.enabled == true } }
            withoutMotor.confirm(b)
            assertEquals(0, absent.plays)
            signIn(a)
            expect(a, false)
            session.logout()
        }
    }
}
