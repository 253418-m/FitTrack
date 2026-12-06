package com.upchiapas.fittrack

import com.upchiapas.fittrack.core.network.*
import com.upchiapas.fittrack.features.admin.data.remote.AdminApi
import com.upchiapas.fittrack.features.admin.data.repository.AdminRepositoryImpl
import com.upchiapas.fittrack.features.admin.domain.*
import com.upchiapas.fittrack.features.auth.domain.*
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.RecordedRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.*
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

class AdminNetworkTest {
    @Test fun summaryAndListPreserveServerCapacityAndFilters() = runTest {
        MockWebServer().use { server ->
            val fixture = fixture(server)
            server.enqueue(jsonResponse("""
                {"registered_athletes":3,"registered_trainers":1,"active":2,"pending_activation":1,"inactive":1,
                 "capacity_by_role":{
                   "ATHLETE":{"limit":3,"occupied":2,"legacy_reserved":1,"operational_available":0,"target_available":1},
                   "TRAINER":{"limit":10,"occupied":1,"legacy_reserved":0,"operational_available":9,"target_available":9}},
                 "recent_users":[]}
            """.trimIndent()))
            val result = fixture.repo.summary(session)
            assertEquals(Capacity(3, 2, 1, 0, 1), result.capacity[SportRole.ATHLETE])
            assertEquals(Capacity(10, 1, 0, 9, 9), result.capacity[SportRole.TRAINER])
            assertEquals("Bearer fake-admin", server.takeRequest().getHeader("Authorization"))

            server.enqueue(jsonResponse("""{"items":[],"total":23}"""))
            val filter = UserFilter("Ana López", SportRole.TRAINER, AccountStatus.INACTIVE)
            assertEquals(23, fixture.repo.users(session, filter, 20).total)
            val url = requireNotNull(server.takeRequest().requestUrl)
            assertEquals("/api/v1/admin/users", url.encodedPath)
            assertEquals("Ana López", url.queryParameter("query"))
            assertEquals("TRAINER", url.queryParameter("role"))
            assertEquals("INACTIVE", url.queryParameter("status"))
            assertEquals("20", url.queryParameter("offset"))
        }
    }

    @Test fun registrationReceiptKeepsUnknownMailAndUsesPinnedIdempotencyKey() = runTest {
        MockWebServer().use { server ->
            val fixture = fixture(server)
            val id = UUID.randomUUID()
            val key = UUID.randomUUID()
            server.enqueue(jsonResponse("""
                {"user_id":"$id","folio":"CON-2","account_status":"PENDING_ACTIVATION","email_attempt":{"status":"UNKNOWN"}}
            """.trimIndent()).setResponseCode(201))
            val result = fixture.repo.register(session, Registration("Ana", "ana@example.com", SportRole.TRAINER), key)
            assertEquals(AccountReceipt(id, "CON-2", AccountStatus.PENDING_ACTIVATION, MailStatus.UNKNOWN), result)
            val call = server.takeRequest()
            assertEquals("/api/v1/admin/users", call.path)
            assertEquals(key.toString(), call.getHeader("Idempotency-Key"))
            assertEquals("""{"name":"Ana","email":"ana@example.com","role":"TRAINER"}""", call.body.readUtf8())
        }
    }

    @Test fun forbiddenDoesNotInvalidateButUnauthorizedInvalidatesOriginalGeneration() = runTest {
        MockWebServer().use { server ->
            val fixture = fixture(server)
            var expired: Long? = null
            fixture.snapshot.unauthorized = { expired = it }
            server.enqueue(jsonResponse("""{"error":{"code":"FORBIDDEN"}}""").setResponseCode(403))
            assertEquals(AuthError.Forbidden, (runCatching { fixture.repo.summary(session) }.exceptionOrNull() as AuthFailure).reason)
            assertNull(expired)
            server.enqueue(jsonResponse("""{"error":{"code":"EXPIRED"}}""").setResponseCode(401))
            assertEquals(AuthError.Expired, (runCatching { fixture.repo.summary(session) }.exceptionOrNull() as AuthFailure).reason)
            assertEquals(session.generation, expired)
            fixture.snapshot.current = TokenSnapshot("other", Long.MAX_VALUE, 5, "other")
            assertEquals(AuthError.Expired, (runCatching { fixture.repo.summary(session) }.exceptionOrNull() as AuthFailure).reason)
            assertEquals(2, server.requestCount)
        }
    }

    @Test fun responseFromChangedSessionIsDiscarded() = runTest {
        MockWebServer().use { server ->
            val fixture = fixture(server)
            val started = CountDownLatch(1)
            val finish = CountDownLatch(1)
            server.dispatcher = object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    started.countDown()
                    check(finish.await(5, TimeUnit.SECONDS))
                    return jsonResponse("""{"items":[],"total":0}""")
                }
            }
            val response = async(Dispatchers.IO) {
                runCatching { fixture.repo.users(session, UserFilter(), 0) }
            }
            try {
                assertTrue(withContext(Dispatchers.IO) { started.await(5, TimeUnit.SECONDS) })
                fixture.snapshot.current = TokenSnapshot("other", Long.MAX_VALUE, 5, "other")
            } finally {
                finish.countDown()
            }
            assertTrue(response.await().exceptionOrNull() is CancellationException)
            assertEquals("Bearer fake-admin", server.takeRequest(5, TimeUnit.SECONDS)?.getHeader("Authorization"))
        }
    }

    @Test fun domainDistinguishesEmailAndCapacityConflicts() = runTest {
        MockWebServer().use { server ->
            val fixture = fixture(server)
            for ((code, expected) in mapOf("EMAIL_CONFLICT" to AuthError.EmailConflict,
                "GYM_CAPACITY_REACHED" to AuthError.CapacityReached)) {
                server.enqueue(jsonResponse("""{"error":{"code":"$code"}}""").setResponseCode(409))
                val error = runCatching {
                    fixture.repo.register(session, Registration("Ana", "ana@example.com", SportRole.ATHLETE), UUID.randomUUID())
                }.exceptionOrNull() as AuthFailure
                assertEquals(expected, error.reason)
            }
        }
    }

    private data class Fixture(val repo: AdminRepositoryImpl, val snapshot: SessionSnapshot)

    private fun fixture(server: MockWebServer): Fixture {
        val snapshot = SessionSnapshot().apply {
            current = TokenSnapshot("fake-admin", Long.MAX_VALUE, session.generation, session.ownerId)
        }
        val json = Json { ignoreUnknownKeys = true }
        val sessions = object : SessionRepository {
            override val state = MutableStateFlow<SessionState>(SessionState.Authenticated(
                User(session.ownerId, "Admin", "admin", "admin@example.com", Role.ADMIN),
                Long.MAX_VALUE, session.generation
            ))
            override suspend fun restore() = Unit
            override suspend fun logout() = Unit
        }
        val client = OkHttpClient.Builder().addInterceptor(AuthInterceptor(server.url("/"), snapshot)).build()
        val api = Retrofit.Builder().baseUrl(server.url("/")).client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType())).build().create(AdminApi::class.java)
        return Fixture(AdminRepositoryImpl(api, json, snapshot, sessions), snapshot)
    }

    private fun jsonResponse(body: String) = MockResponse().setHeader("Content-Type", "application/json").setBody(body)

    companion object {
        private val session = AdminSession("synthetic-owner", 4)
    }
}
