package com.upchiapas.fittrack
import com.upchiapas.fittrack.features.auth.di.AuthModule
import com.upchiapas.fittrack.core.network.SessionSnapshot
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Test
import org.junit.Assert.*
class LocalConnectionPoolTest {
    @Test fun debugPoolRetiresIdleConnectionBeforeLocalServerTimeoutWithoutRetry() {
        val server=MockWebServer()
        server.start()
        val client=AuthModule.retrofit(Json,SessionSnapshot()).callFactory() as OkHttpClient
        try {
            assertFalse(client.retryOnConnectionFailure)
            repeat(2) { server.enqueue(MockResponse().setBody("{}")) }
            val request=Request.Builder().url(server.url("/health")).build()
            client.newCall(request).execute().use { assertEquals(200,it.code);it.body!!.string() }
            assertEquals(0,server.takeRequest().sequenceNumber)
            Thread.sleep(3500)
            client.newCall(request).execute().use { assertEquals(200,it.code);it.body!!.string() }
            assertEquals(0,server.takeRequest().sequenceNumber)
            assertEquals(2,server.requestCount)
        } finally { client.connectionPool.evictAll();client.dispatcher.executorService.shutdown();server.shutdown() }
    }
}
