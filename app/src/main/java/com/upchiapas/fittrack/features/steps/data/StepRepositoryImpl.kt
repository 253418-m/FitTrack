package com.upchiapas.fittrack.features.steps.data

import com.upchiapas.fittrack.features.haptics.domain.ConfirmHaptic
import com.upchiapas.fittrack.features.haptics.domain.crossedDailyGoal
import com.upchiapas.fittrack.features.steps.domain.*
import com.upchiapas.fittrack.features.habits.domain.*
import com.upchiapas.fittrack.features.auth.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId

class StepRepositoryImpl(
    private val sensor: StepSensor, private val persistence: StepPersistence,
    private val getSummary: GetHabitSummary, private val getDay: GetHabitDay,
    private val send: SyncHabitSteps, private val writes: HabitMutationCoordinator,
    observe: ObserveSession, foreground: StepForeground,
    connectivity: com.upchiapas.fittrack.features.routines.domain.RoutineConnectivity,
    private val scope: CoroutineScope, private val clock: Clock = Clock.systemUTC(),
    private val tracking: AutomaticStepTracking? = null,
    private val confirmHaptic: ConfirmHaptic? = null
) : StepRepository {
    private val mutable = MutableStateFlow(StepState())
    override val state = mutable.asStateFlow()
    private val mutex = Mutex()
    private val counter = StepAccumulator()
    private var account: SessionState.Authenticated? = null
    private var epoch = 0L
    private var sensorJob: Job? = null
    private var expiryJob: Job? = null
    private var uncertain = false
    private var needsReview = false
    private var writeKey: HabitMutationKey? = null
    private var reviewKey: HabitMutationKey? = null
    private var ioJob: Job? = null
    private var dateJob: Job? = null
    private var wakeJob: Job? = null
    private fun mayTrack() = tracking?.let { it.running.value && state.value.automatic } ?: state.value.foreground

    init {
        scope.launch { observe().collect { session ->
            val next = (session as? SessionState.Authenticated)?.takeIf {
                it.user.role == Role.ATHLETE && it.expiresAt > clock.millis()
            }
            if (next != account) {
                val previous = account
                epoch++
                if (previous != null) tracking?.stop()
                account = next
                sensorJob?.cancel(); ioJob?.cancel(); expiryJob?.cancel(); dateJob?.cancel()
                counter.clear()
                mutable.value = StepState(foreground = mutable.value.foreground, available = sensor.available(), permitted = sensor.permitted(),
                    automatic = next?.let { tracking?.enabled(it.user.id) } == true)
                mutex.withLock {
                    val remembered = session as? SessionState.Remembered
                    if (previous != null && remembered?.account?.accountId != previous.user.id) {
                        withContext(NonCancellable) { persistence.clear() }
                    }
                    uncertain = false; needsReview = false; writeKey = null; reviewKey = null
                }
                if (next != null) {
                    val ticket = epoch
                    expiryJob = scope.launch {
                        delay((next.expiresAt - clock.millis()).coerceAtLeast(0))
                        if (ticket == epoch) {
                            epoch++; account = null; halt(); tracking?.stop(); ioJob?.cancel()
                            counter.clear(); mutable.value = StepState(foreground = mutable.value.foreground)
                            mutex.withLock { withContext(NonCancellable) { persistence.clear() } }
                        }
                    }
                    refresh()
                    resumeTracking()
                    if (tracking != null && state.value.pending > 0) synchronize()
                }
            }
        } }
        scope.launch { foreground.foreground.collect { visible ->
            mutable.update { it.copy(foreground = visible, available = sensor.available(), permitted = sensor.permitted()) }
            if (!sensor.permitted() || (!visible && tracking == null)) {
                stop(sync = false)
                tracking?.stop()
            } else if (visible && account != null) {
                refresh()
                resumeTracking()
            }
        } }
        tracking?.let { control ->
            scope.launch { control.running.collectLatest { running ->
                if (!running) {
                    halt()
                    return@collectLatest
                }
                start()
                var nextSync = clock.millis() + 30_000L
                var interval = 30_000L
                while (valid(epoch) && state.value.automatic && sensor.permitted() && sensor.available()) {
                    delay(5_000L)
                    if (!valid(epoch) || !sensor.permitted() || !sensor.available()) break
                    if (!state.value.active && ioJob?.isActive != true) start()
                    if (clock.millis() >= nextSync) {
                        if (state.value.active && state.value.pending > 0 && !uncertain && !needsReview) synchronize()
                        interval = if (state.value.phase == StepPhase.Error) (interval * 2).coerceAtMost(120_000L) else 30_000L
                        nextSync = clock.millis() + interval
                    }
                }
                halt()
                mutable.update { it.copy(permitted = sensor.permitted(), available = sensor.available()) }
                control.stop()
            } }
        }
        scope.launch {
            var previous: Boolean? = null
            connectivity.available.collect { connected ->
                mutable.update { it.copy(connected = connected) }
                if (previous == false && connected && account != null) {
                    if (needsReview || uncertain) reconcile() else {
                        refresh()
                        if (state.value.pending > 0) synchronize()
                    }
                    resumeTracking()
                }
                previous = connected
            }
        }
        scope.launch { writes.changes.collect { notice ->
            if (notice != null && notice.owner == account?.user?.id) {
                val key = state.value.scope
                if (notice.reset || (key != null && notice.date == key.date && notice.generation != key.resetGeneration)) {
                    sensorJob?.cancel(); ioJob?.cancel(); counter.stop()
                    mutex.withLock {
                        if (notice.owner == account?.user?.id) {
                            counter.clear(); persistence.clear()
                            uncertain = false; needsReview = false; writeKey = null; reviewKey = null
                            mutable.update { it.copy(scope = null, observed = 0, confirmed = 0,
                                active = false, summary = null, summaryFresh = false, lastSyncMillis = null) }
                        }
                    }
                }
            }
        } }
    }

    private fun resumeTracking() {
        val control = tracking ?: return
        if (!state.value.automatic || !valid(epoch) || !sensor.permitted() || !sensor.available()) return
        if (control.running.value) {
            if (!state.value.active && wakeJob?.isActive != true) {
                wakeJob = scope.launch { start() }
            }
        } else if (state.value.foreground) {
            try {
                control.start()
            } catch (_: IllegalStateException) {
                mutable.update { it.copy(phase = StepPhase.Error, error = "Vuelve a abrir FitTrack para iniciar el seguimiento.") }
            } catch (_: SecurityException) {
                mutable.update { it.copy(phase = StepPhase.Error, error = "Revisa el permiso de actividad física.") }
            }
        }
    }

    override suspend fun setAutomatic(enabled: Boolean) {
        val control = tracking
        if (control == null) {
            if (enabled) start() else stop()
            return
        }
        val owner = account?.user?.id ?: return
        if (!valid(epoch)) return
        control.setEnabled(owner, enabled)
        mutable.update { it.copy(automatic = enabled) }
        if (enabled) resumeTracking() else {
            halt()
            control.stop()
            if (state.value.pending > 0) synchronize()
        }
    }

    private fun valid(ticket: Long) = ticket == epoch && account?.let {
        it.expiresAt > clock.millis() && it.user.role == Role.ATHLETE
    } == true
    private fun civilToday() = LocalDate.now(clock.withZone(ZoneId.of("America/Merida")))
    private fun halt() { sensorJob?.cancel(); sensorJob = null; counter.stop(); mutable.update { it.copy(active = false) } }
    private suspend fun persist(): Boolean {
        if (!valid(epoch)) return false
        return try {
            state.value.scope?.let { persistence.write(StoredSteps(it, counter.observed, uncertain || needsReview)) }
            true
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) {
            halt()
            mutable.update { it.copy(phase = StepPhase.Error, summaryFresh = false,
                error = "No se pudo conservar el seguimiento local. Reintenta antes de iniciar.") }
            false
        }
    }
    private fun denied(error: Exception) = (error as? HabitFailure)?.code in
        setOf("UNAUTHENTICATED", "FORBIDDEN", "MEMBERSHIP_REQUIRED")
    private suspend fun removePrivate() {
        halt(); tracking?.stop(); counter.clear(); persistence.clear()
        uncertain = false; needsReview = false; writeKey = null; reviewKey = null
        mutable.value = StepState(foreground = state.value.foreground,
            error = "Acceso no disponible. Revalida tu sesión.", phase = StepPhase.Error)
    }
    private suspend fun discardOldDay() {
        val old=state.value.scope
        val receipt=writeKey ?: writes.pending.value?.takeIf {
            it.owner==account?.user?.id && it.action=="steps" && it.date==old?.date
        }
        // Keep the previous observation on disk until the next date is authorized.
        counter.clear()
        writeKey=receipt; reviewKey=null
        uncertain=false; needsReview=receipt!=null && writes.pending.value==receipt
        mutable.update { it.copy(scope=null,observed=0,confirmed=0,active=false,summary=null,
            summaryFresh=false,reviewReady=false,phase=if(needsReview)StepPhase.NeedsReview else StepPhase.Idle) }
    }
    private suspend fun apply(summary: HabitSummary, ticket: Long, fresh: Boolean = true) {
        currentCoroutineContext().ensureActive()
        if (!valid(ticket)) return
        val day = summary.today
        require(day.date == summary.businessDate && summary.timeZone == "America/Merida")
        require(day.date == civilToday()) { "The step summary must belong to the current gym date" }
        val key = StepScope(account!!.user.id, day.date, day.resetGeneration)
        val changed = counter.scope != key
        if (changed) {
            halt()
            val restored = persistence.read(key)
            currentCoroutineContext().ensureActive()
            if (!valid(ticket)) return
            counter.clear()
            counter.bind(key, restored?.observed ?: 0)
            uncertain = restored?.uncertain == true
            needsReview = uncertain || (writeKey != null && writes.pending.value == writeKey)
        }
        val confirmed = if (changed) day.steps else maxOf(state.value.confirmed, day.steps)
        counter.reconcileConfirmed(confirmed)
        mutable.update { it.copy(scope = key, observed = counter.observed, confirmed = confirmed,
            summary = summary, summaryFresh = fresh, connected = if (fresh) true else state.value.connected, available = sensor.available(), permitted = sensor.permitted(),
            lastSyncMillis = if (changed) null else it.lastSyncMillis,
            active = counter.active, reviewReady = false, phase = if (needsReview || uncertain) StepPhase.NeedsReview
                else if (counter.active) StepPhase.Tracking else StepPhase.Idle, error = null) }
        persist()
        dateJob?.cancel()
        val nextMidnight = day.date.plusDays(1).atStartOfDay(ZoneId.of("America/Merida")).toInstant().toEpochMilli()
        dateJob = if (nextMidnight > clock.millis()) scope.launch {
            delay(nextMidnight - clock.millis())
            if (valid(ticket)) {
                halt(); ioJob?.cancel()
                mutex.withLock {
                    if (valid(ticket)) {
                        discardOldDay()
                    }
                }
                refresh()
                resumeTracking()
            }
        } else null
    }

    override suspend fun refresh() {
        if (account != null && !valid(epoch)) {
            epoch++; account = null; ioJob?.cancel(); expiryJob?.cancel(); dateJob?.cancel()
            mutex.withLock { removePrivate() }
            tracking?.stop()
            return
        }
        if (!sensor.permitted()) halt()
        if (account == null || ioJob?.isActive == true) return
        val ticket = epoch
        ioJob = scope.launch {
            run operation@{
                try {
                    mutable.update { it.copy(phase = StepPhase.Loading) }
                    val summary = getSummary()
                    currentCoroutineContext().ensureActive()
                    apply(summary, ticket)
                } catch (e: CancellationException) { throw e }
                catch (e: Exception) { if (valid(ticket)) {
                    if (denied(e)) removePrivate() else {
                        val cached = getSummary.cached()?.takeIf { it.businessDate == civilToday() }
                        if (e.isTemporaryHabitReadFailure() && state.value.scope == null && cached != null) {
                            apply(cached, ticket, fresh = false)
                        }
                        mutable.update {
                            it.copy(phase = if (it.active) StepPhase.Tracking else StepPhase.Error,
                                error = "No se pudo consultar pasos.", summaryFresh = false)
                        }
                    }
                } }
            }
        }
        ioJob?.join()
    }

    override suspend fun start() {
        if (state.value.active || !mayTrack() || !valid(epoch)) return
        if (tracking == null || state.value.scope == null) refresh()
        mutex.withLock {
            if (!valid(epoch) || state.value.active || !mayTrack()) return
            if (!sensor.available() || !sensor.permitted()) {
                mutable.update { it.copy(available = sensor.available(), permitted = sensor.permitted(),
                    error = if (!sensor.available()) "Sensor no disponible." else "Permiso de actividad requerido.") }
                return
            }
            val key = state.value.scope ?: return
            if (key.date != civilToday() || (tracking == null && (!state.value.summaryFresh || needsReview || uncertain))) return
            counter.start()
            val ticket = epoch
            mutable.update { it.copy(active = true, phase = StepPhase.Tracking, error = null) }
            sensorJob = scope.launch {
                try {
                    sensor.readings().collect { reading ->
                        var reached = false
                        mutex.withLock {
                            if (!valid(ticket)) { halt(); scope.launch { refresh() }; return@withLock }
                            if (!mayTrack() || !sensor.permitted() || civilToday() != key.date) {
                                halt()
                                if (civilToday() != key.date) {
                                    discardOldDay()
                                    scope.launch { refresh(); resumeTracking() }
                                }
                                mutable.update { it.copy(permitted = sensor.permitted(), summaryFresh = false) }
                                return@withLock
                            }
                            val before = counter.observed
                            counter.accept(reading)
                            if (counter.observed != before) {
                                mutable.update { it.copy(observed = counter.observed) }
                                persist()
                            }
                            reached = before < 8000 && counter.observed >= 8000
                        }
                        if (reached && state.value.connected) scope.launch { synchronize() }
                    }
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { mutex.withLock {
                    if (valid(ticket)) {
                        halt()
                        mutable.update { it.copy(phase = StepPhase.Error, permitted = sensor.permitted(),
                            error = "Seguimiento detenido. Revisa sensor y permiso.") }
                    }
                } }
            }
        }
    }

    override suspend fun stop(sync: Boolean) {
        val wasActive = state.value.active
        halt()
        mutex.withLock { if (account != null && state.value.scope != null) persist() }
        if (sync && wasActive) synchronize()
    }

    override suspend fun reconcile() {
        if (tracking == null) halt()
        if (account == null || ioJob?.isActive == true) return
        val ticket = epoch
        ioJob = scope.launch {
            run operation@{
                try {
                    val key = state.value.scope
                    val capturedReview = writeKey
                    val affectedDate = capturedReview?.takeIf{it.owner==account?.user?.id}?.date ?: key?.date
                    if (affectedDate != null) getDay(affectedDate)
                    val summary = getSummary()
                    currentCoroutineContext().ensureActive()
                    if (!valid(ticket)) return@operation
                    val old = key
                    apply(summary, ticket)
                    reviewKey = capturedReview
                    if ((old != null && old == state.value.scope) || capturedReview != null) {
                        uncertain = false; needsReview = true
                        mutable.update { it.copy(phase = StepPhase.NeedsReview, reviewReady = true,
                            error = "No pudimos confirmar qué originó el cambio. Revisa el estado antes de volver a intentarlo.") }
                        persist()
                    }
                } catch (e: CancellationException) { throw e }
                catch (e: Exception) { if (valid(ticket)) {
                    if (denied(e)) removePrivate() else mutable.update {
                        it.copy(phase = StepPhase.NeedsReview, summaryFresh = false,
                            error = "No se pudo comprobar. El envío sigue bloqueado.")
                    }
                } }
            }
        }
        ioJob?.join()
    }

    override suspend fun synchronize(explicitRetry: Boolean) {
        if (account == null || ioJob?.isActive == true) return
        if (tracking != null && !explicitRetry && state.value.pending == 0) return
        if ((uncertain || needsReview) && !explicitRetry) return
        if (explicitRetry && (uncertain || !state.value.summaryFresh)) { reconcile(); return }
        val ticket = epoch
        ioJob = scope.launch {
            run operation@{
                var dispatched = false
                try {
                    val summary = getSummary()
                    currentCoroutineContext().ensureActive()
                    if (!valid(ticket)) return@operation
                    val previousKey = state.value.scope
                    apply(summary, ticket)
                    if (previousKey != state.value.scope || summary.businessDate != civilToday()) return@operation
                    if (explicitRetry && (needsReview || reviewKey != null)) {
                        if (!writes.reviewed(reviewKey)) {
                            mutable.update { it.copy(phase = StepPhase.NeedsReview, error = "Hay otra operación pendiente de comprobar y revisar.") }
                            return@operation
                        }
                        needsReview = false; uncertain = false; writeKey = null; reviewKey = null
                        mutable.update { it.copy(phase = if(it.active)StepPhase.Tracking else StepPhase.Idle, reviewReady = false, error = null) }
                        persist()
                    }
                    if (needsReview || uncertain || state.value.pending == 0) return@operation
                    val total = counter.observed
                    // Persist the dispatch boundary before E34, also protecting process restart.
                    uncertain = true
                    if (!persist()) return@operation
                    currentCoroutineContext().ensureActive()
                    if (!valid(ticket) || previousKey != state.value.scope || previousKey?.date != civilToday()) return@operation
                    mutable.update { it.copy(phase = StepPhase.Sending) }
                    dispatched = true
                    val previouslyConfirmed = state.value.confirmed
                    val result = send(summary.today, total)
                    currentCoroutineContext().ensureActive()
                    if (!valid(ticket)) return@operation
                    require(result.date == summary.businessDate && result.resetGeneration == summary.today.resetGeneration &&
                        result.exists && (summary.today.id == null || result.id == summary.today.id) &&
                        result.steps >= total && result.draft == summary.today.draft)
                    uncertain = false; needsReview = false; writeKey = null; reviewKey = null
                    counter.reconcileConfirmed(result.steps)
                    mutable.update { it.copy(observed = counter.observed, confirmed = maxOf(it.confirmed, result.steps),
                        phase = StepPhase.Confirmed,
                        summaryFresh = false, lastSyncMillis = clock.millis(), error = null) }
                    persist()
                    val stepsReached = previouslyConfirmed < 8000 && result.steps >= 8000 &&
                        (result.revision ?: 0) > (summary.today.revision ?: 0)
                    val dailyGoalReached = result.crossedDailyGoal(summary.today)
                    if (previousKey == state.value.scope &&
                        previousKey.date == civilToday() && valid(ticket)) {
                        if (dailyGoalReached) confirmHaptic?.dailyGoal(previousKey.accountId, result, stepsReached) {
                            val latest = writes.changes.value
                            previousKey == state.value.scope && valid(ticket) &&
                                !(latest?.owner == previousKey.accountId && latest.date == previousKey.date &&
                                    latest.generation > result.resetGeneration)
                        }
                        else if (stepsReached) confirmHaptic?.invoke(previousKey.accountId)
                    }
                    // The confirmed E34 result survives a failed summary reload.
                    try {
                        val reloaded = getSummary()
                        currentCoroutineContext().ensureActive()
                        apply(reloaded, ticket)
                    } catch (e: CancellationException) { throw e }
                    catch (_: Exception) { if (valid(ticket)) mutable.update {
                        it.copy(phase = StepPhase.Confirmed, summaryFresh = false,
                            error = "Pasos guardados. No pudimos actualizar tu progreso.")
                    } }
                } catch (e: CancellationException) { throw e }
                catch (e: Exception) {
                    if (valid(ticket)) {
                        if (denied(e)) { removePrivate(); return@operation }
                        if (tracking == null) halt()
                        val failure = e as? HabitFailure
                        if(failure?.operation!=null)writeKey=failure.operation
                        else if(failure?.code!="RECONCILIATION_REQUIRED")writeKey=null
                        reviewKey = null
                        needsReview = dispatched || failure?.code in setOf("VERSION_CONFLICT", "RECONCILIATION_REQUIRED")
                        if (!needsReview) uncertain = false
                        mutable.update { it.copy(phase = if (needsReview) StepPhase.NeedsReview else StepPhase.Error, reviewReady = false,
                            error = if (needsReview) "Revisa el estado antes de volver a intentarlo." else "No pudimos guardar tus pasos. Inténtalo de nuevo.") }
                        persist()
                    }
                }
            }
        }
        ioJob?.join()
    }
}
