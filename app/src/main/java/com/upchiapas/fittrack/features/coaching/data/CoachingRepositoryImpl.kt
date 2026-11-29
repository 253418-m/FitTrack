package com.upchiapas.fittrack.features.coaching.data

import com.upchiapas.fittrack.features.coaching.domain.*
import com.upchiapas.fittrack.features.auth.data.ErrorBody
import kotlinx.serialization.json.Json
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.currentCoroutineContext
import retrofit2.HttpException
import java.net.SocketTimeoutException
import java.io.IOException

class CoachingRepositoryImpl(private val api: CoachingApi, private val json: Json) : CoachingRepository {
    private suspend fun <T> call(write: Boolean = false, block: suspend () -> T): T = try { block() }
    catch(e: CancellationException) { throw e }
    catch(e: HttpException) {
        currentCoroutineContext().ensureActive()
        val code = try { json.decodeFromString<ErrorBody>(e.response()?.errorBody()?.string().orEmpty()).error.code } catch(_: Exception) { "" }
        throw CoachingFailure(code.ifBlank { when(e.code()) { 401 -> "UNAUTHENTICATED"; 403 -> "FORBIDDEN"; 404 -> "NOT_FOUND"; 409 -> "CONFLICT"; 410 -> "FEATURE_RETIRED"; 422 -> "VALIDATION_ERROR"; in 500..599 -> "SERVICE_UNAVAILABLE"; else -> "UNEXPECTED" } }, write && e.code()>=500)
    } catch(_: SocketTimeoutException) { currentCoroutineContext().ensureActive(); throw CoachingFailure("TIMEOUT",write) }
    catch(_: IOException) { currentCoroutineContext().ensureActive(); throw CoachingFailure("OFFLINE",write) }
    catch(_: Exception) { currentCoroutineContext().ensureActive(); throw CoachingFailure("INVALID_RESPONSE",write) }

    override suspend fun searchTrainers(query: String?, availableOnly: Boolean, sort: TrainerSort) = call { api.trainers(query,availableOnly,sort.wire).map { it.domain() } }
    override suspend fun trainerProfile(id: String) = call { api.trainer(id).domain() }
    override suspend fun selectTrainer(id: String) = call(true) { api.select(RequestBody(id)).domain() }
    override suspend fun changeTrainer(id: String, expectedRelationshipId: String) = call(true) { api.change(ChangeBody(id,expectedRelationshipId)).domain() }
    override suspend fun capacity() = call { api.capacity().domain() }
    override suspend fun reviews(id: String, limit: Int, offset: Int) = call { api.reviews(id,limit,offset).domain() }
    override suspend fun myReview(id: String) = call { api.myReview(id).domain() }
    override suspend fun putReview(id: String, input: ReviewInput): TrainerReview {
        val normalized=input.normalized()
        return call(true) { api.putReview(id,ReviewBody(normalized.rating,normalized.comment)).domain() }
    }
    override suspend fun receivedReviews(limit: Int, offset: Int) = call { api.receivedReviews(limit,offset).domain() }
    override suspend fun current() = call { api.current().relationship?.domain() }
    override suspend fun athletes() = call { api.athletes().map { it.domain() } }
    override suspend fun athlete(id: String) = call { api.athlete(id).domain() }
    override suspend fun end(relationshipId: String) = call(true) { api.end(relationshipId).domain() }
}
