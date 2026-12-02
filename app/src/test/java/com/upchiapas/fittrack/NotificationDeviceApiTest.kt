package com.upchiapas.fittrack

import com.upchiapas.fittrack.core.network.AuthInterceptor
import com.upchiapas.fittrack.core.network.AuthorizedSession
import com.upchiapas.fittrack.core.network.SessionSnapshot
import com.upchiapas.fittrack.core.network.TokenSnapshot
import com.upchiapas.fittrack.features.notifications.data.DeviceApi
import com.upchiapas.fittrack.features.notifications.data.DeviceBody
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.*
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

class NotificationDeviceApiTest {
    @Test fun deviceContractUsesOnlyTaggedSession() = runBlocking {
        MockWebServer().use { server ->
            val installation = UUID.randomUUID().toString()
            val active = TokenSnapshot("fake-jwt", Long.MAX_VALUE, 1, UUID.randomUUID().toString())
            val snapshot = SessionSnapshot().apply { current = active }
            val origin = server.url("/")
            val api = Retrofit.Builder().baseUrl(origin)
                .client(OkHttpClient.Builder().addInterceptor(AuthInterceptor(origin, snapshot)).build())
                .addConverterFactory(Json.asConverterFactory("application/json".toMediaType())).build()
                .create(DeviceApi::class.java)

            server.enqueue(MockResponse().setResponseCode(200)
                .setBody("""{"installation_id":"$installation"}"""))
            val response = api.register(installation, DeviceBody("fake-fcm", "ANDROID"), AuthorizedSession(active))
            assertEquals(installation, response.body()?.installation_id)
            val put = server.takeRequest()
            assertEquals("PUT", put.method)
            assertEquals("/api/v1/devices/$installation", put.path)
            assertEquals("Bearer fake-jwt", put.getHeader("Authorization"))
            assertEquals(setOf("platform", "fcm_token"), Json.parseToJsonElement(put.body.readUtf8()).jsonObject.keys)

            server.enqueue(MockResponse().setResponseCode(204))
            assertEquals(204, api.unlink(installation, AuthorizedSession(active)).code())
            assertEquals("DELETE", server.takeRequest().method)

            snapshot.current = active.copy(generation = 2)
            try {
                api.register(installation, DeviceBody("fake-fcm", "ANDROID"), AuthorizedSession(active))
                fail("A queued request from a previous session must be rejected")
            } catch (_: IOException) {
                assertEquals(2, server.requestCount)
            }
        }
    }
}
