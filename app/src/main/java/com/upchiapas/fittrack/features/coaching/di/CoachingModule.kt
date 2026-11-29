package com.upchiapas.fittrack.features.coaching.di
import com.upchiapas.fittrack.features.coaching.data.*
import com.upchiapas.fittrack.features.coaching.domain.*
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import retrofit2.Retrofit
import kotlinx.serialization.json.Json
import javax.inject.Singleton
@Module @InstallIn(SingletonComponent::class)
object CoachingModule {
    @Provides @Singleton fun api(retrofit: Retrofit): CoachingApi = retrofit.create(CoachingApi::class.java)
    @Provides @Singleton fun repository(api: CoachingApi, json: Json): CoachingRepository = CoachingRepositoryImpl(api,json)
    @Provides fun athletes(r: CoachingRepository) = GetAthletes(r)
    @Provides fun athlete(r: CoachingRepository) = GetAthlete(r)
    @Provides fun end(r: CoachingRepository) = EndRelationship(r)
    @Provides fun current(r: CoachingRepository) = GetCurrentCoaching(r)
    @Provides fun searchTrainers(r: CoachingRepository) = SearchTrainers(r)
    @Provides fun trainerProfile(r: CoachingRepository) = GetTrainerProfile(r)
    @Provides fun selectTrainer(r: CoachingRepository) = SelectTrainer(r)
    @Provides fun changeTrainer(r: CoachingRepository) = ChangeTrainer(r)
    @Provides fun capacity(r: CoachingRepository) = GetTrainerCapacity(r)
    @Provides fun reviews(r: CoachingRepository) = GetTrainerReviews(r)
    @Provides fun myReview(r: CoachingRepository) = GetMyReview(r)
    @Provides fun putReview(r: CoachingRepository) = PutReview(r)
    @Provides fun receivedReviews(r: CoachingRepository) = GetReceivedReviews(r)
}
