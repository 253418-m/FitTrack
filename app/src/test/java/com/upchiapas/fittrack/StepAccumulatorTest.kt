package com.upchiapas.fittrack

import com.upchiapas.fittrack.features.steps.domain.*
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class StepAccumulatorTest {
    private val today = LocalDate.of(2026, 11, 29)
    private fun counter(total: Int = 0) = StepAccumulator().apply {
        bind(StepScope("synthetic-athlete", today, 0), total)
        start()
    }

    @Test fun firstReadingOnlyEstablishesReference() {
        val c = counter()
        assertEquals(0, c.accept(StepReading(10000, 1)))
        assertEquals(15, c.accept(StepReading(10015, 2)))
    }

    @Test fun stoppedIntervalsAreExcluded() {
        val c = counter()
        c.accept(StepReading(100, 1))
        c.accept(StepReading(110, 2))
        c.stop()
        c.accept(StepReading(200, 3))
        c.start()
        assertEquals(10, c.accept(StepReading(300, 4)))
        assertEquals(12, c.accept(StepReading(302, 5)))
    }

    @Test fun invalidAndOutOfOrderEventsCannotChangeReference() {
        val c = counter()
        c.accept(StepReading(100, 10))
        c.accept(StepReading(-1, 11))
        c.accept(StepReading(900, 9))
        c.accept(StepReading(900, 10))
        assertEquals(1, c.accept(StepReading(101, 12)))
    }

    @Test fun counterResetEstablishesNewBaseWithoutLosingObservedSteps() {
        val c = counter()
        c.accept(StepReading(100, 1))
        c.accept(StepReading(110, 2))
        assertEquals(10, c.accept(StepReading(1, 3)))
        assertEquals(12, c.accept(StepReading(3, 4)))
    }

    @Test fun dateAccountAndResetGenerationInvalidateActiveReference() {
        val c = counter()
        c.accept(StepReading(100, 1))
        c.bind(StepScope("synthetic-athlete", today.plusDays(1), 0))
        assertFalse(c.active)
        assertEquals(0, c.observed)
        c.start()
        c.accept(StepReading(1000, 2))
        c.bind(StepScope("synthetic-athlete", today.plusDays(1), 1))
        assertFalse(c.active)
        assertEquals(0, c.observed)
        c.bind(StepScope("synthetic-other", today.plusDays(1), 1))
        assertEquals("synthetic-other", c.scope?.accountId)
        c.clear()
        assertNull(c.scope)
    }

    @Test fun observedThresholdDoesNotInventServerConfirmation() {
        val c = counter(7999)
        c.accept(StepReading(100, 1))
        assertEquals(8000, c.accept(StepReading(101, 2)))
        // Accumulator only exposes observations; HabitDay remains server-owned.
        c.stop()
        assertEquals(8000, c.observed)
    }

    @Test fun repeatedStartDoesNotDropCurrentIntervalAndTotalCannotOverflow() {
        val c = counter(Int.MAX_VALUE - 1)
        c.accept(StepReading(10, 1))
        c.start()
        assertEquals(Int.MAX_VALUE, c.accept(StepReading(12, 2)))
    }
}
