package com.upchiapas.fittrack.features.notifications.data

import android.content.Context
import com.google.firebase.messaging.FirebaseMessaging
import com.upchiapas.fittrack.core.network.AuthorizedSession
import com.upchiapas.fittrack.core.network.SessionSnapshot
import com.upchiapas.fittrack.core.network.TokenSnapshot
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Tag

@Serializable
internal data class DeviceBody(val fcm_token: String, val platform: String)
@Serializable
internal data class Receipt(val installation_id: String)

internal interface DeviceApi {
    @PUT("api/v1/devices/{id}")
    suspend fun register(@Path("id") id: String, @Body body: DeviceBody, @Tag session: AuthorizedSession): Response<Receipt>
    @DELETE("api/v1/devices/{id}")
    suspend fun unlink(@Path("id") id: String, @Tag session: AuthorizedSession): Response<Unit>
}

@Singleton
class DeviceRegistration @Inject constructor(
    @ApplicationContext context: Context, retrofit: Retrofit, private val session: SessionSnapshot
) {
    private val api = retrofit.create(DeviceApi::class.java)
    private val prefs = context.getSharedPreferences("push_installation", Context.MODE_PRIVATE)
    private val installation by lazy {
        prefs.getString("id", null) ?: UUID.randomUUID().toString().also {
            check(prefs.edit().putString("id", it).commit())
        }
    }
    private val mutex = Mutex()
    @Volatile private var closing: TokenSnapshot? = null
    private var confirmed: Pair<TokenSnapshot, String>? = null

    suspend fun sync(active: TokenSnapshot, supplied: String? = null): Boolean {
        if (session.current != active || closing == active) return false
        val token = supplied ?: withTimeoutOrNull(8_000) { fetchToken() } ?: return false
        return mutex.withLock {
            if (session.current != active || closing == active) return@withLock false
            if (confirmed == (active to token)) return@withLock true
            val reply = withTimeoutOrNull(8_000) { api.register(installation, DeviceBody(token, "ANDROID"), AuthorizedSession(active)) }
            (reply?.code() == 200 && reply.body()?.installation_id == installation && session.current == active)
                .also { if (it) confirmed = active to token }
        }
    }

    suspend fun unlink(active: TokenSnapshot) {
        closing = active
        withTimeoutOrNull(3_000) {
            mutex.withLock {
                confirmed = null
                if (session.current == active) api.unlink(installation, AuthorizedSession(active))
            }
        }
    }

    private suspend fun fetchToken(): String? {
        val task = FirebaseMessaging.getInstance().token
        while (!task.isComplete) delay(100)
        return if (task.isSuccessful) task.result else null
    }
}
