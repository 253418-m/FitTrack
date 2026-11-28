package com.upchiapas.fittrack.features.coaching.data

import com.upchiapas.fittrack.features.coaching.domain.*
import com.upchiapas.fittrack.features.auth.data.ErrorBody
import kotlinx.serialization.json.Json
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import retrofit2.HttpException
import java.net.SocketTimeoutException
import java.io.IOException

class CoachingRepositoryImpl(private val api: CoachingApi, private val json: Json) : CoachingRepository {
    private suspend fun <T> call(block: suspend () -> T): T = try { block() }
    catch(e: CancellationException) { throw e }
    catch(e: HttpException) {
        val code = try { json.decodeFromString<ErrorBody>(e.response()?.errorBody()?.string().orEmpty()).error.code } catch(_: Exception) { "" }
        throw CoachingFailure(code.ifBlank { when(e.code()) { 401 -> "UNAUTHENTICATED"; 403 -> "FORBIDDEN"; 404 -> "NOT_FOUND"; 409 -> "CONFLICT"; 422 -> "VALIDATION_ERROR"; 503 -> "SERVICE_UNAVAILABLE"; else -> "UNEXPECTED" } })
    } catch(_: SocketTimeoutException) { throw CoachingFailure("TIMEOUT") }
    catch(_: IOException) { kotlinx.coroutines.currentCoroutineContext().ensureActive(); throw CoachingFailure("OFFLINE") }
    catch(_: Exception) { throw CoachingFailure("INVALID_RESPONSE") }
    override suspend fun trainers(query: String?) = call { api.trainers(query).map { it.domain() } }
    override suspend fun trainer(id: String) = call { api.trainer(id).domain() }
    override suspend fun request(trainerId: String) = call { api.request(RequestBody(trainerId)).domain() }
    override suspend fun sent() = call { api.sent().map { it.domain() } }
    override suspend fun received() = call { api.received().map { it.domain() } }
    override suspend fun accept(id: String) = call { api.accept(id).domain() }
    override suspend fun reject(id: String) = call { api.reject(id).domain() }
    override suspend fun cancel(id: String) = call { api.cancel(id).domain() }
    override suspend fun current() = call { api.current().relationship?.domain() }
    override suspend fun athletes() = call { api.athletes().map { it.domain() } }
    override suspend fun athlete(id: String) = call { api.athlete(id).domain() }
    override suspend fun end(relationshipId: String) = call { api.end(relationshipId).domain() }
}
