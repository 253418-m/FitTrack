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
    @Provides fun requests(r: CoachingRepository) = GetRequests(r)
    @Provides fun athlete(r: CoachingRepository) = GetAthlete(r)
    @Provides fun resolve(r: CoachingRepository) = ResolveRequest(r)
    @Provides fun end(r: CoachingRepository) = EndRelationship(r)
}
