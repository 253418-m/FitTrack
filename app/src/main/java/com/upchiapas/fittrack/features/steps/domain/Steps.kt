package com.upchiapas.fittrack.features.steps.domain

import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

data class StepReading(val cumulative: Long, val elapsedNanos: Long)
data class StepScope(val accountId: String, val date: LocalDate, val resetGeneration: Int)

interface StepSensor {
    fun available(): Boolean
    fun permitted(): Boolean
    fun readings(): Flow<StepReading>
}

/** Counts only differences between valid readings within one explicitly active interval. */
class StepAccumulator {
    var scope: StepScope? = null
        private set
    var observed: Int = 0
        private set
    var active: Boolean = false
        private set
    private var reference: StepReading? = null

    fun bind(next: StepScope, persistedTotal: Int = 0) {
        require(persistedTotal >= 0)
        if (scope != next) {
            stop()
            scope = next
            observed = persistedTotal
        }
    }

    /** A server total is a floor for this day, not another batch of sensor steps. */
    fun reconcileConfirmed(total: Int) {
        check(scope != null)
        require(total >= 0)
        observed = maxOf(observed, total)
    }

    fun start() {
        check(scope != null)
        if (!active) {
            reference = null
            active = true
        }
    }

    fun stop() {
        active = false
        reference = null
    }

    fun clear() {
        stop()
        scope = null
        observed = 0
    }

    fun accept(reading: StepReading): Int {
        if (!active || reading.cumulative < 0 || reading.elapsedNanos < 0) return observed
        val previous = reference
        if (previous != null && reading.elapsedNanos <= previous.elapsedNanos) return observed
        reference = reading
        if (previous != null && reading.cumulative >= previous.cumulative) {
            val difference = reading.cumulative - previous.cumulative
            observed = observed + difference.coerceAtMost((Int.MAX_VALUE - observed).toLong()).toInt()
        }
        return observed
    }
}
