package com.upchiapas.fittrack.features.habits.di
import com.upchiapas.fittrack.features.habits.domain.*
import com.upchiapas.fittrack.features.habits.data.*
import com.upchiapas.fittrack.features.haptics.domain.ConfirmHaptic
import dagger.*
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import retrofit2.Retrofit
import kotlinx.serialization.json.Json
@Module @InstallIn(SingletonComponent::class) object HabitModule {
 @Provides @Singleton fun api(r:Retrofit):HabitApi=r.create(HabitApi::class.java)
 @Provides fun habitClock():java.time.Clock=java.time.Clock.systemUTC()
 @Provides @Singleton fun coordinator()=HabitMutationCoordinator()
 @Provides fun review(c:HabitMutationCoordinator)=ReviewHabitMutation(c)
 @Provides @Singleton fun repository(a:HabitApi,j:Json,c:HabitMutationCoordinator,s:com.upchiapas.fittrack.core.network.SessionSnapshot,h:ConfirmHaptic,offline:com.upchiapas.fittrack.core.database.OfflineWrites):HabitRepository=HabitRepositoryImpl(a,j,c,s,h,offline=offline)
 @Provides fun offlineEdits(implementation:RoomHabitEdits):OfflineHabitEdits=implementation
 @Provides fun daily(r:HabitRepository)=GetHabitDay(r)
 @Provides fun summary(r:HabitRepository)=GetHabitSummary(r)
 @Provides fun save(r:HabitRepository)=SaveHabits(r)
 @Provides fun reset(r:HabitRepository)=ResetHabits(r)
 @Provides fun steps(r:HabitRepository)=SyncHabitSteps(r)
}
