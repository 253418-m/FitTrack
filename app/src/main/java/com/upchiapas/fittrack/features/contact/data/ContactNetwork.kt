package com.upchiapas.fittrack.features.contact.data

import com.upchiapas.fittrack.core.network.AuthorizedSession
import com.upchiapas.fittrack.core.network.SessionSnapshot
import com.upchiapas.fittrack.features.contact.domain.*
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody
import okio.BufferedSink
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.http.Tag
import java.io.IOException
import java.net.ConnectException
import java.net.UnknownHostException
import java.time.OffsetDateTime
import java.util.UUID
import javax.inject.Inject

@Serializable
internal data class ContactRequest(val subject: String, val message: String)

@Serializable
internal data class ReceiptDto(val id: String, val created_at: String) {
    fun valid(): Boolean = runCatching {
        UUID.fromString(id).toString().equals(id, ignoreCase = true) &&
            OffsetDateTime.parse(created_at).offset.totalSeconds == 0
    }.getOrDefault(false)
}

internal interface ContactApi {
    @POST("api/v1/contact")
    suspend fun send(@Body body: RequestBody, @Tag session: AuthorizedSession): Response<ReceiptDto>
}

internal class ContactRemoteDataSource @Inject constructor(private val api: ContactApi, private val json: Json) {
    suspend fun send(draft: ContactDraft, session: AuthorizedSession): Response<ReceiptDto> {
        val bytes = json.encodeToString(ContactRequest(draft.subject, draft.message)).encodeToByteArray()
        // Also prevents OkHttp follow-up replays (e.g. a 503 with Retry-After: 0).
        val body = object : RequestBody() {
            override fun isOneShot() = true
            override fun contentType() = "application/json; charset=utf-8".toMediaType()
            override fun contentLength() = bytes.size.toLong()
            override fun writeTo(sink: BufferedSink) { sink.write(bytes) }
        }
        return api.send(body, session)
    }
}

internal class ContactRepositoryImpl @Inject constructor(
    private val remote: ContactRemoteDataSource,
    private val snapshot: SessionSnapshot
) : ContactRepository {
    override suspend fun send(draft: ContactDraft, session: ContactSession): ContactResult {
        val current = snapshot.current ?: return ContactResult.Expired
        if (current.ownerId != session.ownerId || current.generation != session.generation) return ContactResult.Expired
        return try {
            val response = remote.send(draft, AuthorizedSession(current))
            val retryAfter = response.headers()["Retry-After"]?.toLongOrNull()?.coerceIn(0L, Long.MAX_VALUE / 1000)
            response.errorBody()?.close()
            when (response.code()) {
                201 -> if (response.body()?.valid() == true) ContactResult.Received else ContactResult.Uncertain
                401 -> ContactResult.Expired
                403 -> ContactResult.Forbidden
                422 -> ContactResult.Invalid
                429 -> ContactResult.Limited(retryAfter ?: 60)
                500, 503 -> ContactResult.Unavailable
                else -> ContactResult.Uncertain
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: UnknownHostException) {
            ContactResult.Offline
        } catch (_: ConnectException) {
            ContactResult.Offline
        } catch (_: IOException) {
            ContactResult.Uncertain
        } catch (_: SerializationException) {
            ContactResult.Uncertain
        }
    }
}
