package com.upchiapas.fittrack

import com.upchiapas.fittrack.core.network.*
import com.upchiapas.fittrack.features.habits.data.*
import com.upchiapas.fittrack.features.habits.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import kotlinx.serialization.json.Json
import okhttp3.*
import okhttp3.mockwebserver.*
import org.junit.Assert.*
import org.junit.Test
import java.lang.reflect.Proxy
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class HabitMutationSecurityTest {
    private val date = LocalDate.of(2026,11,29)
    private fun key(owner:String="a", day:LocalDate=date) = HabitMutationKey(owner,day,"manual")

    @Test fun queuedMutationCannotRunAsAnotherAccountOrReplacementSession() = runTest {
        for(next in listOf(TokenSnapshot("synthetic-b",500,2,"b"),TokenSnapshot("synthetic-refresh",500,2,"a"))) {
            val coordinator=HabitMutationCoordinator()
            val session=SessionSnapshot().apply{current=TokenSnapshot("synthetic-a",500,1,"a")}
            val gate=CompletableDeferred<Unit>()
            val holder=launch{coordinator.write(key()){gate.await()}}
            runCurrent()
            var calls=0
            val api=Proxy.newProxyInstance(HabitApi::class.java.classLoader,arrayOf(HabitApi::class.java)) { _,_,_->
                calls++; error("Obsolete request must never reach Retrofit")
            } as HabitApi
            val repo=HabitRepositoryImpl(api,Json,coordinator,session){100}
            val queued=async{repo.save(habitDay(),HabitDraft(true))}
            runCurrent()
            session.current=next
            gate.complete(Unit);holder.join()
            assertTrue(runCatching{queued.await()}.exceptionOrNull() is CancellationException)
            assertEquals(0,calls)
            assertNull(coordinator.pending.value)
        }
    }
    @Test fun queuedMutationChecksExpiryInsideMutex() = runTest {
        val coordinator=HabitMutationCoordinator()
        val session=SessionSnapshot().apply{current=TokenSnapshot("synthetic-a",500,1,"a")}
        val gate=CompletableDeferred<Unit>()
        val holder=launch{coordinator.write(key()){gate.await()}}
        runCurrent()
        var now=100L;var calls=0
        val api=Proxy.newProxyInstance(HabitApi::class.java.classLoader,arrayOf(HabitApi::class.java)) { _,_,_->
            calls++;error("Expired queued request")
        } as HabitApi
        val repo=HabitRepositoryImpl(api,Json,coordinator,session){now}
        val queued=async{repo.steps(habitDay(),10)};runCurrent()
        now=501
        gate.complete(Unit);holder.join()
        assertTrue(runCatching{queued.await()}.exceptionOrNull() is CancellationException)
        assertEquals(0,calls);assertNull(coordinator.pending.value)
    }
    @Test fun lateReviewCannotReleaseAnotherUncertainOperation() = runTest {
        val coordinator=HabitMutationCoordinator()
        val first=key()
        val error=runCatching{coordinator.write(first){throw HabitFailure("TIMEOUT",true)}}.exceptionOrNull() as HabitFailure
        assertEquals(first,error.operation)
        val reviewedAfterReading=error.operation
        assertTrue(coordinator.reviewed(reviewedAfterReading))
        val second=key()
        runCatching{coordinator.write(second){throw HabitFailure("OFFLINE",true)}}
        assertFalse(coordinator.reviewed(reviewedAfterReading))
        assertEquals(second,coordinator.pending.value)
        assertEquals("RECONCILIATION_REQUIRED",
            (runCatching{coordinator.write(key()){Unit}}.exceptionOrNull() as HabitFailure).code)
    }
    @Test fun reviewMustMatchOperationOwnerAndDate() = runTest {
        val coordinator=HabitMutationCoordinator();val pending=key()
        runCatching{coordinator.write(pending){throw HabitFailure("VERSION_CONFLICT")}}
        assertFalse(coordinator.reviewed(null))
        assertFalse(coordinator.reviewed(pending.copy(owner="b")))
        assertFalse(coordinator.reviewed(pending.copy(date=date.plusDays(1))))
        assertFalse(coordinator.reviewed(key()))
        assertEquals(pending,coordinator.pending.value)
        assertTrue(coordinator.reviewed(pending))
    }
    @Test fun oldSessionReviewCannotReleaseNewSessionOperation() = runTest {
        val coordinator=HabitMutationCoordinator();val old=key()
        runCatching{coordinator.write(old){throw HabitFailure("TIMEOUT",true)}}
        coordinator.sessionChanged()
        val next=key("b")
        runCatching{coordinator.write(next){throw HabitFailure("TIMEOUT",true)}}
        assertFalse(coordinator.reviewed(old));assertEquals(next,coordinator.pending.value)
    }
    @Test fun interceptorRejectsSessionChangeAfterRepositoryPrecheck() {
        MockWebServer().use { server ->
            val original=TokenSnapshot("synthetic-a",Long.MAX_VALUE,1,"a")
            val session=SessionSnapshot().apply{current=TokenSnapshot("synthetic-b",Long.MAX_VALUE,2,"b")}
            val client=OkHttpClient.Builder().retryOnConnectionFailure(false)
                .addInterceptor(AuthInterceptor(server.url("/"),session)).build()
            val request=Request.Builder().url(server.url("/api/v1/habits/daily/2026-11-29/steps"))
                .tag(AuthorizedSession::class.java,AuthorizedSession(original)).build()
            assertTrue(runCatching{client.newCall(request).execute().close()}.exceptionOrNull() is java.io.IOException)
            assertEquals(0,server.requestCount)
        }
    }
    @Test fun authorizedRequestUsesPinnedSessionAndNeverAnotherToken() {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setBody("{}"))
            val original=TokenSnapshot("synthetic-a",Long.MAX_VALUE,1,"a")
            val session=SessionSnapshot().apply{current=original}
            val client=OkHttpClient.Builder().addInterceptor(AuthInterceptor(server.url("/"),session)).build()
            client.newCall(Request.Builder().url(server.url("/api/v1/habits/history"))
                .tag(AuthorizedSession::class.java,AuthorizedSession(original)).build()).execute().close()
            assertEquals("Bearer synthetic-a",server.takeRequest().getHeader("Authorization"))
        }
    }
}
