package com.upchiapas.fittrack

import com.upchiapas.fittrack.core.network.AuthInterceptor
import com.upchiapas.fittrack.core.network.SessionSnapshot
import com.upchiapas.fittrack.core.network.TokenSnapshot
import com.upchiapas.fittrack.features.auth.domain.*
import com.upchiapas.fittrack.features.contact.data.*
import com.upchiapas.fittrack.features.contact.domain.*
import com.upchiapas.fittrack.features.contact.presentation.ContactViewModel
import kotlinx.coroutines.*
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.*
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.*
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

@OptIn(ExperimentalCoroutinesApi::class)
class ContactTest {
    @Test fun characterLimitsAndNulls() {
        assertTrue(ContactDraft("  " + "é".repeat(120), "🏋".repeat(2000)).valid())
        assertFalse(ContactDraft("a".repeat(121), "b").valid())
        assertFalse(ContactDraft("a", "🏋".repeat(2001)).valid())
        assertFalse(ContactDraft("a", "\u0085\n ").valid())
        assertFalse(ContactDraft("a", "\u0000b").valid())
        assertEquals("línea\nsección", ContactDraft("a", " línea\nsección ").normalized().message)
    }

    @Test fun validatedReceiptRateLimitAndOneShotHandling() = runBlocking {
        MockWebServer().use { server ->
            val origin = server.url("/")
            val snapshot = SessionSnapshot().apply { current = TokenSnapshot("test-only", Long.MAX_VALUE, 1, "owner") }
            val retrofit = Retrofit.Builder().baseUrl(origin)
                .client(OkHttpClient.Builder().retryOnConnectionFailure(false).addInterceptor(AuthInterceptor(origin, snapshot)).build())
                .addConverterFactory(Json.asConverterFactory("application/json".toMediaType())).build()
            val useCase = SendContactMessageUseCase(ContactRepositoryImpl(ContactRemoteDataSource(retrofit.create(ContactApi::class.java), Json), snapshot))
            val draft = ContactDraft(" asunto ", " mensaje ")
            val session = ContactSession("owner", 1)
            server.enqueue(MockResponse().setResponseCode(201)
                .setBody("""{"id":"00000000-0000-4000-8000-000000000001","created_at":"2026-12-01T00:00:00Z"}"""))
            assertEquals(ContactResult.Received, useCase(draft, session))
            val request = server.takeRequest()
            assertEquals("POST", request.method)
            assertEquals("/api/v1/contact", request.path)
            assertEquals("""{"subject":"asunto","message":"mensaje"}""", request.body.readUtf8())
            assertEquals("Bearer test-only", request.getHeader("Authorization"))
            server.enqueue(MockResponse().setResponseCode(429).setHeader("Retry-After", "42"))
            assertEquals(ContactResult.Limited(42), useCase(draft, session))
            server.enqueue(MockResponse().setResponseCode(503).setHeader("Retry-After", "0"))
            server.enqueue(MockResponse().setResponseCode(201).setBody("{}"))
            assertEquals(ContactResult.Unavailable, useCase(draft, session))
            assertEquals(3, server.requestCount)
            assertEquals(ContactResult.Uncertain, useCase(draft, session))
            snapshot.current = null
            assertEquals(ContactResult.Expired, useCase(draft, session))
            assertEquals(4, server.requestCount)
        }
    }

    @Test fun draftSurvivesUncertaintyButNotSessionChangeAndClickDoesNotDuplicate() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val user = User("owner", "Name", "fixture", "qa@example.com", Role.TRAINER)
            val repo = object : SessionRepository {
                override val state = MutableStateFlow<SessionState>(SessionState.Authenticated(user, Long.MAX_VALUE, 1))
                override suspend fun restore() = Unit
                override suspend fun logout() { state.value = SessionState.SignedOut() }
            }
            val gate = CompletableDeferred<ContactResult>()
            var calls = 0
            val vm = ContactViewModel(ObserveSession(repo), SendContactMessageUseCase(object : ContactRepository {
                override suspend fun send(draft: ContactDraft, session: ContactSession): ContactResult {
                    calls++
                    return gate.await()
                }
            }))
            val draft = ContactDraft("Consulta", "Mensaje")
            vm.edit(draft)
            vm.submit()
            vm.submit()
            runCurrent()
            assertEquals(1, calls)
            gate.complete(ContactResult.Uncertain)
            runCurrent()
            assertEquals(draft, vm.state.value.draft)
            vm.submit()
            runCurrent()
            assertEquals(1, calls)
            repo.state.value = SessionState.Authenticated(user.copy(id = "other"), Long.MAX_VALUE, 2)
            runCurrent()
            assertEquals(ContactDraft(), vm.state.value.draft)
            vm.viewModelScope.cancel()
        } finally {
            Dispatchers.resetMain()
        }
    }
}
