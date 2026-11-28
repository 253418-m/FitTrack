package com.upchiapas.fittrack.features.coaching.domain

import java.time.Instant

data class PublicMember(val id: String, val name: String, val username: String)
enum class RequestStatus { PENDING, ACCEPTED, REJECTED, CANCELLED }
enum class RelationshipEndReason { PARTICIPANT, ACCOUNT_DEACTIVATED }
data class CoachingRequest(val id: String, val athlete: PublicMember, val trainer: PublicMember, val status: RequestStatus, val createdAt: Instant, val resolvedAt: Instant?)
data class CoachingRelationship(val id: String, val athlete: PublicMember, val trainer: PublicMember, val startedAt: Instant, val endedAt: Instant?, val endedBy: String?, val endReason: RelationshipEndReason?)
class CoachingFailure(val code: String) : Exception(code)
interface CoachingRepository {
    suspend fun trainers(query: String? = null): List<PublicMember>
    suspend fun trainer(id: String): PublicMember
    suspend fun request(trainerId: String): CoachingRequest
    suspend fun sent(): List<CoachingRequest>
    suspend fun received(): List<CoachingRequest>
    suspend fun accept(id: String): CoachingRequest
    suspend fun reject(id: String): CoachingRequest
    suspend fun cancel(id: String): CoachingRequest
    suspend fun current(): CoachingRelationship?
    suspend fun athletes(): List<CoachingRelationship>
    suspend fun athlete(id: String): CoachingRelationship
    suspend fun end(relationshipId: String): CoachingRelationship
}
class GetAthletes(private val repository: CoachingRepository) { suspend operator fun invoke() = repository.athletes() }
class GetRequests(private val repository: CoachingRepository) { suspend operator fun invoke() = repository.received() }
class GetAthlete(private val repository: CoachingRepository) { suspend operator fun invoke(id: String) = repository.athlete(id) }
class ResolveRequest(private val repository: CoachingRepository) { suspend operator fun invoke(id: String, accept: Boolean) = if (accept) repository.accept(id) else repository.reject(id) }
class EndRelationship(private val repository: CoachingRepository) { suspend operator fun invoke(id: String) = repository.end(id) }

class GetTrainers(private val r: CoachingRepository) { suspend operator fun invoke(query: String? = null) = r.trainers(query) }
class GetTrainer(private val r: CoachingRepository) { suspend operator fun invoke(id: String) = r.trainer(id) }
class SendRequest(private val r: CoachingRepository) { suspend operator fun invoke(id: String) = r.request(id) }
class GetSentRequests(private val r: CoachingRepository) { suspend operator fun invoke() = r.sent() }
class CancelRequest(private val r: CoachingRepository) { suspend operator fun invoke(id: String) = r.cancel(id) }
class GetCurrentCoaching(private val r: CoachingRepository) { suspend operator fun invoke() = r.current() }
