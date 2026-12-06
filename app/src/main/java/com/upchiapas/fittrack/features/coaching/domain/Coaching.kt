package com.upchiapas.fittrack.features.coaching.domain

import java.time.Instant

data class PublicMember(val id: String, val name: String, val username: String)
enum class RelationshipEndReason { PARTICIPANT, ACCOUNT_DEACTIVATED, TRAINER_CHANGED, ADMINISTRATIVE }
data class CoachingRelationship(val id: String, val athlete: PublicMember, val trainer: PublicMember, val startedAt: Instant, val endedAt: Instant?, val endedBy: String?, val endReason: RelationshipEndReason?)
data class TrainerCapacity(val total: Int, val occupied: Int, val available: Int)
data class TrainerProfile(val id: String, val name: String, val username: String, val capacity: TrainerCapacity, val ratingAverage: Double?, val reviewCount: Int)
data class TrainerReview(val id: String, val author: PublicMember, val trainerId: String, val rating: Int, val comment: String?, val createdAt: Instant, val updatedAt: Instant)
data class ReviewPage(val items: List<TrainerReview>, val total: Int, val limit: Int, val offset: Int)
data class MyReview(val review: TrainerReview?, val eligible: Boolean)
enum class TrainerSort(val wire: String) { NAME("name"), RATING("rating") }
fun reviewCharacterCount(value: String): Int = value.codePointCount(0,value.length)

data class ReviewInput(val rating: Int, val comment: String? = null) {
    fun normalized(): ReviewInput {
        val trimmed = comment?.trim()?.takeIf { it.isNotEmpty() }
        if(rating !in 1..5 || (trimmed?.let(::reviewCharacterCount) ?: 0)>500) throw CoachingFailure("VALIDATION_ERROR")
        return copy(comment=trimmed)
    }
}
class CoachingFailure(val code: String, val potentiallyAmbiguous: Boolean = false) : Exception(code)
interface CoachingRepository {
    suspend fun searchTrainers(query: String? = null, availableOnly: Boolean = false, sort: TrainerSort = TrainerSort.NAME): List<TrainerProfile>
    suspend fun trainerProfile(id: String): TrainerProfile
    suspend fun selectTrainer(id: String): CoachingRelationship
    suspend fun changeTrainer(id: String, expectedRelationshipId: String): CoachingRelationship
    suspend fun capacity(): TrainerCapacity
    suspend fun reviews(id: String, limit: Int = 20, offset: Int = 0): ReviewPage
    suspend fun myReview(id: String): MyReview
    suspend fun putReview(id: String, input: ReviewInput): TrainerReview
    suspend fun receivedReviews(limit: Int = 20, offset: Int = 0): ReviewPage
    suspend fun current(): CoachingRelationship?
    suspend fun athletes(): List<CoachingRelationship>
    suspend fun athlete(id: String): CoachingRelationship
    suspend fun end(relationshipId: String): CoachingRelationship
}
class GetAthletes(private val repository: CoachingRepository) { suspend operator fun invoke() = repository.athletes() }
class GetAthlete(private val repository: CoachingRepository) { suspend operator fun invoke(id: String) = repository.athlete(id) }
class EndRelationship(private val repository: CoachingRepository) { suspend operator fun invoke(id: String) = repository.end(id) }

class GetCurrentCoaching(private val r: CoachingRepository) { suspend operator fun invoke() = r.current() }
class SearchTrainers(private val r: CoachingRepository) {
    suspend operator fun invoke(query: String? = null, availableOnly: Boolean = false, sort: TrainerSort = TrainerSort.NAME): List<TrainerProfile> {
        if((query?.length ?: 0)>100) throw CoachingFailure("VALIDATION_ERROR")
        return r.searchTrainers(query?.trim()?.takeIf { it.isNotEmpty() }, availableOnly, sort)
    }
}
class GetTrainerProfile(private val r: CoachingRepository) { suspend operator fun invoke(id: String) = r.trainerProfile(id) }
class SelectTrainer(private val r: CoachingRepository) { suspend operator fun invoke(id: String) = r.selectTrainer(id) }
class ChangeTrainer(private val r: CoachingRepository) { suspend operator fun invoke(id: String, expectedRelationshipId: String) = r.changeTrainer(id, expectedRelationshipId) }
class GetTrainerCapacity(private val r: CoachingRepository) { suspend operator fun invoke() = r.capacity() }
private fun validatePage(limit: Int, offset: Int) { if(limit !in 1..50 || offset<0) throw CoachingFailure("VALIDATION_ERROR") }
class GetTrainerReviews(private val r: CoachingRepository) { suspend operator fun invoke(id: String, limit: Int = 20, offset: Int = 0): ReviewPage { validatePage(limit,offset); return r.reviews(id,limit,offset) } }
class GetMyReview(private val r: CoachingRepository) { suspend operator fun invoke(id: String) = r.myReview(id) }
class PutReview(private val r: CoachingRepository) { suspend operator fun invoke(id: String, input: ReviewInput) = r.putReview(id,input.normalized()) }
class GetReceivedReviews(private val r: CoachingRepository) { suspend operator fun invoke(limit: Int = 20, offset: Int = 0): ReviewPage { validatePage(limit,offset); return r.receivedReviews(limit,offset) } }
