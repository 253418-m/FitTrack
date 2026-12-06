package com.upchiapas.fittrack

import com.upchiapas.fittrack.features.auth.domain.*
import com.upchiapas.fittrack.features.habits.domain.*
import com.upchiapas.fittrack.features.routines.domain.RoutineConnectivity
import com.upchiapas.fittrack.features.steps.data.StepRepositoryImpl
import com.upchiapas.fittrack.features.steps.domain.*
import kotlinx.coroutines.*
import com.upchiapas.fittrack.features.haptics.domain.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test
import java.time.*

@OptIn(ExperimentalCoroutinesApi::class)
class StepRepositoryTest {
    private class MutableClock(var instant: Instant = Instant.parse("2026-11-29T18:00:00Z")) : Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId): Clock = Clock.fixed(instant, zone)
        override fun instant(): Instant = instant
    }
    private class Session(private val clock: Clock) : SessionRepository {
        override val state = MutableStateFlow<SessionState>(authenticated("a"))
        fun authenticated(id: String) = SessionState.Authenticated(
            User(id, "QA", "qa", "qa@example.com", Role.ATHLETE), clock.millis() + 3600000)
        override suspend fun restore() = Unit
        override suspend fun logout() { state.value = SessionState.SignedOut() }
    }
    private class Sensor : StepSensor {
        var granted = true; var exists = true; var collectors = 0
        val events = MutableSharedFlow<StepReading>(extraBufferCapacity = 20)
        override fun available() = exists
        override fun permitted() = granted
        override fun readings() = flow {
            collectors++
            try { emitAll(events) } finally { collectors-- }
        }
    }
    private class Persistence : StepPersistence {
        var record: StoredSteps? = null
        var clears = 0
        override suspend fun read(scope: StepScope) = record?.takeIf { it.scope == scope }
        override suspend fun write(record: StoredSteps) { this.record = record }
        override suspend fun clear() { record = null; clears++ }
    }
    private class Habits(private val coordinator: HabitMutationCoordinator) : HabitRepository {
        var row = habitDay()
        var writes = 0
        var failReads = false
        var afterWriteReadFailure = false
        var failWrite: HabitFailure? = null
        var commitBeforeFailure = false
        var writeGate: CompletableDeferred<Unit>? = null
        var readGate: CompletableDeferred<Unit>? = null
        val readDates=mutableListOf<LocalDate>()
        override suspend fun daily(date: LocalDate): HabitDay {
            readDates+=date
            if (failReads) throw HabitFailure("OFFLINE")
            return if (row.date == date) row else habitDay(date)
        }
        override suspend fun summary(): HabitSummary {
            if (failReads) throw HabitFailure("OFFLINE")
            val captured = row
            readGate?.let { withContext(NonCancellable) { it.await() } }
            return habitSummary(captured)
        }
        override suspend fun steps(day: HabitDay, total: Int): HabitDay = coordinator.write(HabitMutationKey("a",day.date,"steps")) {
            writes++
            val result = habitDay(day.date, true, day.draft, maxOf(day.steps, total),
                day.resetGeneration, (day.revision ?: 0) + 1)
            writeGate?.let { withContext(NonCancellable) { it.await() } }
            if (commitBeforeFailure || failWrite == null) row = result
            failWrite?.let { throw it }
            if (afterWriteReadFailure) failReads = true
            result
        }
        override suspend fun save(day: HabitDay, draft: HabitDraft): HabitDay = coordinator.write(HabitMutationKey("a",day.date,"manual")) {
            row = habitDay(day.date, true, draft, day.steps, day.resetGeneration, (day.revision ?: 0) + 1)
            row
        }
        override suspend fun reset(day: HabitDay) = coordinator.write(HabitMutationKey("a",day.date,"reset")) {
            row = habitDay(day.date, generation = day.resetGeneration + 1)
            coordinator.confirmed("a", day, true)
        }
    }
    private class Fixture(test: TestScope, automatic: Boolean = false) {
        val clock = MutableClock()
        val session = Session(clock)
        val sensor = Sensor()
        val persistence = Persistence()
        val coordinator = HabitMutationCoordinator()
        val habits = Habits(coordinator)
        val foreground = MutableStateFlow(true)
        val connected = MutableStateFlow(true)
        val tracking = object : AutomaticStepTracking {
            override val running = MutableStateFlow(false)
            private val preferences = mutableMapOf<String, Boolean>()
            override fun enabled(owner: String) = preferences[owner] == true
            override fun setEnabled(owner: String, enabled: Boolean) { preferences[owner] = enabled }
            override fun start() { running.value = true }
            override fun stop() { running.value = false }
        }
        val vibrations = mutableListOf<String>()
        val haptics = ConfirmHaptic(object : Haptics {
            override val preference = MutableStateFlow(VibrationPreference())
            override suspend fun setEnabled(owner: String, enabled: Boolean) = Unit
            override fun confirm(owner: String) { vibrations.add(owner) }
        })
        val repo = StepRepositoryImpl(sensor, persistence, GetHabitSummary(habits), GetHabitDay(habits),
            SyncHabitSteps(habits), coordinator, ObserveSession(session),
            object : StepForeground { override val foreground = this@Fixture.foreground },
            object : RoutineConnectivity { override val available = connected },
            test.backgroundScope, clock, if (automatic) tracking else null, haptics)
        suspend fun sample(total: Long, time: Long) { sensor.events.emit(StepReading(total, time)) }
    }
    private fun test(block: suspend TestScope.(Fixture) -> Unit) = runTest {
        val fixture = Fixture(this)
        runCurrent()
        block(fixture)
    }

    @Test fun visibleTrackingEmitsDuringSummaryAndE34WithoutOverwritingObservations() = runTest {
        val f = Fixture(this, automatic = true)
        runCurrent()
        f.repo.setAutomatic(true)
        runCurrent()
        f.sample(100, 1)
        runCurrent()
        f.sample(110, 2)
        runCurrent()
        assertEquals(10, f.repo.state.value.observed)
        assertEquals(0, f.habits.writes)

        val readGate = CompletableDeferred<Unit>()
        val writeGate = CompletableDeferred<Unit>()
        f.habits.readGate = readGate
        f.habits.writeGate = writeGate
        backgroundScope.launch { f.repo.synchronize() }
        runCurrent()
        f.sample(120, 3)
        runCurrent()
        assertEquals(20, f.repo.state.value.observed)
        assertEquals(0, f.habits.writes)

        readGate.complete(Unit)
        runCurrent()
        assertEquals(1, f.habits.writes)
        f.sample(130, 4)
        runCurrent()
        assertEquals(30, f.repo.state.value.observed)
        assertEquals(0, f.repo.state.value.confirmed)

        writeGate.complete(Unit)
        runCurrent()
        assertEquals(30, f.repo.state.value.observed)
        assertEquals(20, f.repo.state.value.confirmed)
        assertEquals(10, f.repo.state.value.pending)
        assertEquals(1, f.sensor.collectors)
        assertTrue(f.repo.state.value.foreground)
    }

    @Test fun automaticTracksInBackgroundAndKeepsSamplesDuringNetworkWrite() = runTest {
        val f = Fixture(this, automatic = true)
        runCurrent()
        assertFalse(f.repo.state.value.automatic)
        f.repo.setAutomatic(true)
        runCurrent()
        f.foreground.value = false
        runCurrent()
        assertEquals(1, f.sensor.collectors)
        f.sample(100, 1)
        runCurrent()
        f.sample(110, 2)
        runCurrent()
        val gate = CompletableDeferred<Unit>()
        f.habits.writeGate = gate
        f.clock.instant = f.clock.instant.plusSeconds(30)
        advanceTimeBy(30_001)
        assertEquals(1, f.habits.writes)
        f.sample(120, 3)
        runCurrent()
        assertEquals(20, f.repo.state.value.observed)
        gate.complete(Unit)
        runCurrent()
        assertEquals(10, f.repo.state.value.confirmed)
        assertEquals(10, f.repo.state.value.pending)
        f.session.logout()
        runCurrent()
        assertEquals(0, f.sensor.collectors)
        assertFalse(f.tracking.running.value)
        assertTrue(f.tracking.enabled("a"))
        assertFalse(f.tracking.enabled("b"))
    }

    @Test fun automaticMidnightKeepsUncertainReceiptAndReconcilesOriginalDate() = test { f ->
        f.clock.instant=Instant.parse("2026-11-30T05:59:50Z")
        f.session.state.value=f.session.authenticated("a").copy(expiresAt=f.clock.millis()+172800000)
        runCurrent()
        val original=f.habits.row.date
        f.repo.start();runCurrent();f.sample(1,1);runCurrent();f.sample(11,2);runCurrent()
        f.habits.failWrite=HabitFailure("TIMEOUT",true)
        f.repo.stop();runCurrent()
        val receipt=f.coordinator.pending.value
        assertNotNull(receipt)
        f.clock.instant=Instant.parse("2026-11-30T06:00:00Z")
        f.habits.row=habitDay(date=original.plusDays(1))
        advanceTimeBy(10001);runCurrent()
        assertEquals(0,f.repo.state.value.observed)
        assertEquals(receipt,f.coordinator.pending.value)
        f.repo.reconcile();runCurrent()
        assertEquals(original,f.habits.readDates.last())
        f.repo.synchronize(true);runCurrent()
        assertNull(f.coordinator.pending.value)
        assertEquals(1,f.habits.writes)
    }
    @Test fun unavailableAndDeniedSensorCannotStart() = test { f ->
        f.sensor.exists = false; f.repo.start(); runCurrent()
        assertFalse(f.repo.state.value.active); assertFalse(f.repo.state.value.available)
        f.sensor.exists = true; f.sensor.granted = false; f.repo.start(); runCurrent()
        assertFalse(f.repo.state.value.permitted); assertEquals(0, f.sensor.collectors)
    }
    @Test fun activeTrackingIsUniqueAndStopBatchesOnlyObservedDifference() = test { f ->
        f.repo.start(); f.repo.start(); runCurrent()
        assertEquals(1, f.sensor.collectors)
        f.sample(10000, 1); runCurrent()
        f.sample(10012, 2); runCurrent()
        assertEquals(12, f.repo.state.value.observed)
        assertEquals(0, f.habits.writes)
        f.repo.stop(); runCurrent()
        assertEquals(1, f.habits.writes); assertEquals(12, f.repo.state.value.confirmed)
        assertEquals(0, f.sensor.collectors)
        f.repo.stop(); assertEquals(1, f.habits.writes)
    }
    @Test fun foregroundLossStopsAndDoesNotCountInactiveInterval() = test { f ->
        f.repo.start(); runCurrent(); f.sample(10, 1); runCurrent(); f.sample(15, 2); runCurrent()
        f.foreground.value = false; runCurrent()
        assertFalse(f.repo.state.value.active); assertEquals(0, f.sensor.collectors)
        f.sample(1000, 3); runCurrent()
        f.foreground.value = true; runCurrent(); f.repo.start(); runCurrent()
        f.sample(5000, 4); runCurrent()
        assertEquals(5, f.repo.state.value.observed)
        f.sample(5002, 5); runCurrent(); assertEquals(7, f.repo.state.value.observed)
    }
    @Test fun permissionRevocationStopsOnRevalidation() = test { f ->
        f.repo.start(); runCurrent()
        f.sensor.granted = false; f.repo.refresh(); runCurrent()
        assertFalse(f.repo.state.value.active); assertFalse(f.repo.state.value.permitted)
        assertEquals(0, f.sensor.collectors)
    }
    @Test fun restoredTotalsAreScopedByAccountDateAndGeneration() = test { f ->
        val key = StepScope("a", f.habits.row.date, 0)
        f.persistence.record = StoredSteps(key, 99)
        // Invalidate the empty initial instance and restore from persisted state.
        f.habits.row = f.habits.row.copy(resetGeneration = 1)
        f.repo.refresh()
        assertEquals(0, f.repo.state.value.observed)
        assertEquals(1, f.persistence.record!!.scope.resetGeneration)
        f.session.state.value = f.session.authenticated("b"); runCurrent()
        assertEquals("b", f.repo.state.value.scope!!.accountId)
        assertEquals(0, f.repo.state.value.observed)
    }
    @Test fun persistenceSurvivesRepositoryRecreationWithoutSensorReference() = runTest {
        val f = Fixture(this); runCurrent()
        f.repo.start(); runCurrent(); f.sample(100, 1); runCurrent(); f.sample(120, 2); runCurrent()
        f.repo.stop(false)
        val repo = StepRepositoryImpl(f.sensor, f.persistence, GetHabitSummary(f.habits), GetHabitDay(f.habits),
            SyncHabitSteps(f.habits), f.coordinator, ObserveSession(f.session),
            object : StepForeground { override val foreground = f.foreground },
            object : RoutineConnectivity { override val available = f.connected },
            backgroundScope, f.clock)
        runCurrent()
        assertEquals(20, repo.state.value.observed); assertFalse(repo.state.value.active)
        repo.start(); runCurrent(); f.sample(10000, 3); runCurrent()
        assertEquals(20, repo.state.value.observed)
    }
    @Test fun dailyTotalStartsAtConfirmedAndSendsOnlyTheNewAccumulatedTotal() = test { f ->
        f.habits.row = habitDay(exists = true, steps = 90)
        f.repo.start(); runCurrent()
        assertEquals(90, f.repo.state.value.observed)
        f.sample(12000, 1); runCurrent()
        assertEquals(90, f.repo.state.value.observed)
        f.sample(12010, 2); runCurrent()
        assertEquals(100, f.repo.state.value.observed)
        f.repo.stop(); runCurrent()
        assertEquals(100, f.habits.row.steps)
        assertEquals(1, f.habits.writes)
        f.session.logout(); runCurrent()
        assertNull(f.persistence.record)
        f.session.state.value = f.session.authenticated("a"); runCurrent()
        assertEquals(100, f.repo.state.value.observed)
    }

    @Test fun restoresHigherLocalTotalAndReconcilesRemoteIncreasesWithoutRecounting() = runTest {
        val f = Fixture(this)
        f.habits.row = habitDay(exists = true, steps = 90)
        f.persistence.record = StoredSteps(StepScope("a", f.habits.row.date, 0), 120)
        runCurrent()
        assertEquals(120, f.repo.state.value.observed)
        assertEquals(30, f.repo.state.value.pending)
        f.repo.start(); runCurrent()
        f.sample(12000, 1); runCurrent()
        f.habits.row = f.habits.row.copy(steps = 150)
        f.repo.refresh()
        f.sample(12010, 2); runCurrent()
        f.habits.row = f.habits.row.copy(steps = 90)
        f.repo.refresh()
        assertEquals(160, f.repo.state.value.observed)
        assertEquals(150, f.repo.state.value.confirmed)
        assertEquals(10, f.repo.state.value.pending)
        f.repo.stop(false)
        f.repo.start(); runCurrent()
        f.sample(12100, 3); runCurrent()
        f.sample(12105, 4); runCurrent()
        assertEquals(165, f.repo.state.value.observed)
        assertEquals(1, f.sensor.collectors)
    }
    @Test fun threshold7999IsNotConfirmedUntilE34Returns8000() = test { f ->
        // E34 also takes this day from two habits to three.
        f.habits.row = habitDay(exists = true, draft = HabitDraft(true, true, false))
        f.repo.start(); runCurrent(); f.sample(100, 1); runCurrent(); f.sample(8099, 2); runCurrent()
        assertEquals(7999, f.repo.state.value.observed); assertFalse(f.repo.state.value.goalConfirmed)
        val gate = CompletableDeferred<Unit>(); f.habits.writeGate = gate
        f.sample(8100, 3); runCurrent()
        assertEquals(8000, f.repo.state.value.observed); assertFalse(f.repo.state.value.goalConfirmed)
        assertEquals(1, f.habits.writes)
        assertTrue(f.vibrations.isEmpty())
        gate.complete(Unit); runCurrent()
        assertTrue(f.repo.state.value.goalConfirmed); assertEquals(8000, f.repo.state.value.confirmed)
        assertEquals(1, f.vibrations.size)
        f.sample(8220, 4); runCurrent()
        f.repo.synchronize(); runCurrent()
        assertEquals(8120, f.repo.state.value.confirmed)
        f.repo.refresh(); runCurrent()
        assertEquals(1, f.vibrations.size)
    }
    @Test fun confirmedWriteSurvivesSummaryFailure() = test { f ->
        f.repo.start(); runCurrent(); f.sample(1, 1); runCurrent(); f.sample(11, 2); runCurrent()
        f.habits.afterWriteReadFailure = true
        f.repo.stop(); runCurrent()
        assertEquals(10, f.repo.state.value.confirmed)
        assertEquals(StepPhase.Confirmed, f.repo.state.value.phase)
        assertFalse(f.repo.state.value.summaryFresh)
    }
    @Test fun uncertainWriteDoesNotReplayUntilReadAndExplicitRetry() = test { f ->
        f.repo.start(); runCurrent(); f.sample(1, 1); runCurrent(); f.sample(11, 2); runCurrent()
        f.habits.failWrite = HabitFailure("TIMEOUT", true)
        f.repo.stop(); runCurrent()
        assertEquals(StepPhase.NeedsReview, f.repo.state.value.phase)
        f.habits.failWrite = null
        f.repo.synchronize(); assertEquals(1, f.habits.writes)
        f.repo.synchronize(true); runCurrent() // first action only reconciles
        assertEquals(1, f.habits.writes)
        f.repo.synchronize(true); runCurrent()
        assertEquals(2, f.habits.writes); assertEquals(10, f.repo.state.value.confirmed)
    }
    @Test fun observedCommittedTimeoutDoesNotDuplicateWrite() = test { f ->
        f.repo.start(); runCurrent(); f.sample(1, 1); runCurrent(); f.sample(11, 2); runCurrent()
        f.habits.failWrite = HabitFailure("OFFLINE", true); f.habits.commitBeforeFailure = true
        f.repo.stop(); f.habits.failWrite = null
        f.repo.reconcile(); f.repo.synchronize(true); runCurrent()
        assertEquals(1, f.habits.writes); assertEquals(10, f.repo.state.value.confirmed)
    }
    @Test fun conflictRequiresReviewAndDoesNotOverwriteManualHabits() = test { f ->
        f.habits.row = habitDay(exists = true, draft = HabitDraft(true, true, false))
        f.repo.start(); runCurrent(); f.sample(1, 1); runCurrent(); f.sample(11, 2); runCurrent()
        f.habits.failWrite = HabitFailure("VERSION_CONFLICT")
        f.repo.stop(); runCurrent()
        f.habits.failWrite = null
        f.repo.reconcile(); f.repo.synchronize(true); runCurrent()
        assertEquals(HabitDraft(true, true, false), f.habits.row.draft)
        assertEquals(10, f.habits.row.steps)
    }
    @Test fun resetNoticeClearsActiveReferenceAndPendingObservations() = test { f ->
        f.repo.start(); runCurrent(); f.sample(1, 1); runCurrent(); f.sample(11, 2); runCurrent()
        f.habits.reset(f.habits.row); runCurrent()
        assertFalse(f.repo.state.value.active); assertEquals(0, f.repo.state.value.observed)
        assertNull(f.persistence.record)
        f.repo.refresh(); runCurrent()
        assertEquals(1, f.repo.state.value.scope!!.resetGeneration)
        assertEquals(0, f.repo.state.value.confirmed)
    }
    @Test fun reviewAfterDateChangeReadsOriginalOperationDate() = test { f ->
        f.session.state.value=f.session.authenticated("a").copy(expiresAt=f.clock.millis()+172800000)
        runCurrent()
        val originalDate=f.habits.row.date
        f.repo.start();runCurrent();f.sample(1,1);runCurrent();f.sample(11,2);runCurrent()
        f.habits.failWrite=HabitFailure("TIMEOUT",true)
        f.repo.stop();runCurrent()
        val receipt=f.coordinator.pending.value
        assertNotNull(receipt)
        f.clock.instant=f.clock.instant.plusSeconds(86400)
        f.habits.row=habitDay(date=originalDate.plusDays(1))
        f.repo.refresh();runCurrent()
        assertEquals(StepPhase.NeedsReview,f.repo.state.value.phase)
        f.repo.reconcile();runCurrent()
        assertEquals(originalDate,f.habits.readDates.last())
        assertTrue(f.repo.state.value.reviewReady)
        f.repo.synchronize(true);runCurrent()
        assertNull(f.coordinator.pending.value)
        assertEquals(1,f.habits.writes)
    }
    @Test fun remoteResetDiscardsOldPendingBeforeAnotherWrite() = test { f ->
        f.repo.start(); runCurrent(); f.sample(1, 1); runCurrent(); f.sample(11, 2); runCurrent()
        f.habits.row = habitDay(generation = 1)
        f.repo.stop(); runCurrent()
        assertEquals(0, f.repo.state.value.observed); assertEquals(0, f.habits.writes)
    }
    @Test fun lateResponseAfterLogoutCannotRestorePrivateState() = test { f ->
        f.repo.start(); runCurrent(); f.sample(1, 1); runCurrent(); f.sample(11, 2); runCurrent()
        val gate = CompletableDeferred<Unit>(); f.habits.writeGate = gate
        val request = backgroundScope.launch { f.repo.stop() }; runCurrent()
        f.session.logout(); runCurrent()
        assertNull(f.repo.state.value.scope)
        gate.complete(Unit); runCurrent()
        assertNull(f.repo.state.value.scope); assertNull(f.persistence.record); assertEquals(0, f.sensor.collectors)
        request.cancel()
    }
    @Test fun lateResponseAfterAccountSwitchCannotLeakToNewAccount() = test { f ->
        f.repo.start(); runCurrent(); f.sample(1, 1); runCurrent(); f.sample(11, 2); runCurrent()
        val gate = CompletableDeferred<Unit>(); f.habits.writeGate = gate
        backgroundScope.launch { f.repo.stop() }; runCurrent()
        f.session.state.value = f.session.authenticated("b"); runCurrent()
        assertEquals("b", f.repo.state.value.scope?.accountId)
        gate.complete(Unit); runCurrent()
        assertEquals("b", f.repo.state.value.scope!!.accountId)
        assertEquals(0, f.repo.state.value.observed)
    }
    @Test fun changeOfCivilDateDiscardsOldDayAndStopsSensor() = test { f ->
        f.session.state.value = f.session.authenticated("a").copy(expiresAt = f.clock.millis() + 172800000)
        runCurrent()
        f.repo.start(); runCurrent(); f.sample(1, 1); runCurrent(); f.sample(11, 2); runCurrent()
        f.clock.instant = f.clock.instant.plusSeconds(86400)
        f.habits.row = habitDay(date = f.habits.row.date.plusDays(1))
        f.repo.refresh(); runCurrent()
        assertFalse(f.repo.state.value.active); assertEquals(0, f.repo.state.value.observed)
        assertEquals(f.habits.row.date, f.repo.state.value.scope!!.date)
    }
    @Test fun lateReadCannotRestoreSnapshotAfterKnownReset() = test { f ->
        f.repo.start(); runCurrent(); f.sample(1, 1); runCurrent(); f.sample(11, 2); runCurrent()
        val gate = CompletableDeferred<Unit>(); f.habits.readGate = gate
        backgroundScope.launch { f.repo.refresh() }; runCurrent()
        f.habits.reset(f.habits.row); runCurrent()
        gate.complete(Unit); runCurrent()
        assertEquals(0, f.repo.state.value.observed)
        assertNull(f.repo.state.value.scope); assertNull(f.persistence.record)
        f.habits.readGate = null
        f.repo.refresh(); runCurrent()
        assertEquals(1, f.repo.state.value.scope!!.resetGeneration)
    }
    @Test fun uncertainDispatchIsPersistedAndNotReplayedOnReconnection() = test { f ->
        f.repo.start(); runCurrent(); f.sample(1, 1); runCurrent(); f.sample(11, 2); runCurrent()
        f.habits.failWrite = HabitFailure("TIMEOUT", true)
        f.repo.stop(); runCurrent()
        assertTrue(f.persistence.record!!.uncertain)
        f.habits.failReads = true
        f.connected.value = false; runCurrent(); f.connected.value = true; runCurrent()
        assertEquals(1, f.habits.writes)
        assertEquals(StepPhase.NeedsReview, f.repo.state.value.phase)
    }
    @Test fun resetDuringInitialReadCannotRestoreOldGeneration() = runTest {
        val f = Fixture(this)
        val gate = CompletableDeferred<Unit>(); f.habits.readGate = gate
        runCurrent()
        f.habits.reset(f.habits.row); runCurrent()
        gate.complete(Unit); runCurrent()
        assertNull(f.repo.state.value.scope); assertNull(f.persistence.record)
        f.habits.readGate = null
        f.repo.refresh(); runCurrent()
        assertEquals(1, f.repo.state.value.scope!!.resetGeneration)
    }
    @Test fun confirmedStepsNoticeRefreshesHabitsWithoutDiscardingManualDraft() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val f = Fixture(this); runCurrent()
            val vm = com.upchiapas.fittrack.features.habits.presentation.HabitViewModel(
                GetHabitSummary(f.habits), GetHabitDay(f.habits), SaveHabits(f.habits),
                ResetHabits(f.habits), ObserveSession(f.session), ReviewHabitMutation(f.coordinator),
                f.coordinator)
            runCurrent(); vm.edit(0, true)
            f.habits.steps(f.habits.row, 8000)
            f.coordinator.confirmed("a", f.habits.row)
            runCurrent()
            assertEquals(8000, vm.state.value.confirmed!!.steps)
            assertTrue(vm.state.value.draft!!.water)
            assertTrue(vm.state.value.dirty)
            assertEquals(25, vm.state.value.confirmed!!.progressPercent)
            f.session.logout(); runCurrent()
        } finally { Dispatchers.resetMain() }
    }
    @Test fun expiryRemovesPrivateStateAndListener() = test { f ->
        f.repo.start(); runCurrent()
        f.clock.instant = f.clock.instant.plusSeconds(3600)
        advanceTimeBy(3600000); runCurrent()
        assertNull(f.repo.state.value.scope); assertNull(f.persistence.record); assertEquals(0, f.sensor.collectors)
    }
    @Test fun reconnectionSynchronizesOnlySafePendingTotal() = test { f ->
        f.repo.start(); runCurrent(); f.sample(1, 1); runCurrent(); f.sample(11, 2); runCurrent()
        f.repo.stop(false)
        f.connected.value = false; runCurrent(); f.connected.value = true; runCurrent()
        assertEquals(1, f.habits.writes); assertEquals(10, f.repo.state.value.confirmed)
    }
}
