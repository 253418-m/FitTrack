package com.upchiapas.fittrack

import com.upchiapas.fittrack.features.auth.domain.*
import com.upchiapas.fittrack.features.habits.domain.*
import com.upchiapas.fittrack.features.habits.presentation.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HabitStepConfirmationTest {
    private class Session:SessionRepository {
        override val state=MutableStateFlow<SessionState>(SessionState.Authenticated(
            User("a","QA","qa","qa@example.com",Role.ATHLETE),Long.MAX_VALUE))
        override suspend fun restore()=Unit
        override suspend fun logout(){state.value=SessionState.SignedOut()}
    }
    private class Repository:HabitRepository {
        var day=habitDay(exists=true,draft=HabitDraft(true,true,true))
        var fail=false;var reads=0
        override suspend fun summary():HabitSummary {
            reads++
            if(fail)throw HabitFailure("OFFLINE")
            return habitSummary(day)
        }
        override suspend fun daily(date:java.time.LocalDate)=day
        override suspend fun save(day:HabitDay,draft:HabitDraft):HabitDay=error("No write expected")
        override suspend fun reset(day:HabitDay):Unit=error("No write expected")
        override suspend fun steps(day:HabitDay,total:Int):HabitDay=error("No write expected")
    }
    private fun test(block:suspend TestScope.(Repository,HabitMutationCoordinator,HabitViewModel)->Unit)=runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val session=Session()
        try {
            val r=Repository();val changes=HabitMutationCoordinator()
            val vm=HabitViewModel(GetHabitSummary(r),GetHabitDay(r),SaveHabits(r),ResetHabits(r),
                ObserveSession(session),ReviewHabitMutation(changes),changes)
            runCurrent();block(r,changes,vm)
        } finally {session.logout();runCurrent();Dispatchers.resetMain()}
    }
    @Test fun failedSummaryReloadRetainsConfirmedE34AndManualDraft()=test{r,c,vm->
        vm.edit(0,false);r.fail=true
        val remote=habitDay(exists=true,draft=r.day.draft,steps=8000,revision=2)
        c.confirmed("a",remote,action="steps");runCurrent()
        assertEquals(8000,vm.state.value.confirmed!!.steps)
        assertEquals(100,vm.state.value.confirmed!!.progressPercent)
        assertFalse(vm.state.value.draft!!.water)
        assertTrue(vm.state.value.dirty)
        assertFalse(vm.state.value.summaryFresh)
        assertNotNull(vm.state.value.readError)
    }
    @Test fun unrelatedAccountDateAndResetGenerationCannotUpdateToday()=test{r,c,vm->
        r.fail=true
        val initial=vm.state.value.confirmed
        val remote=habitDay(exists=true,steps=8000,revision=2)
        val reads=r.reads
        c.confirmed("b",remote,action="steps");runCurrent()
        assertEquals(reads,r.reads);assertEquals(initial,vm.state.value.confirmed)
        c.confirmed("a",remote.copy(date=remote.date.plusDays(1)),action="steps");runCurrent()
        assertEquals(initial,vm.state.value.confirmed)
        c.confirmed("a",remote.copy(resetGeneration=1),action="steps");runCurrent()
        assertEquals(initial,vm.state.value.confirmed)
    }
    @Test fun knownResetDoesNotKeepDeletedConfirmedDayWhenReadFails()=test{r,c,vm->
        r.fail=true
        c.confirmed("a",r.day,reset=true,action="reset");runCurrent()
        assertNull(vm.state.value.confirmed);assertNull(vm.state.value.draft);assertNull(vm.state.value.summary)
        assertFalse(vm.state.value.summaryFresh)
    }
}
