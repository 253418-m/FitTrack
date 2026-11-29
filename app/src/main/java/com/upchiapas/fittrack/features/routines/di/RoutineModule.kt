package com.upchiapas.fittrack.features.routines.di
import com.upchiapas.fittrack.features.routines.domain.*
import com.upchiapas.fittrack.features.routines.data.*
import dagger.*
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import retrofit2.Retrofit
import kotlinx.serialization.json.Json
@Module @InstallIn(SingletonComponent::class) object RoutineModule {
 @Provides @Singleton fun api(r:Retrofit):RoutineApi=r.create(RoutineApi::class.java)
 @Provides @Singleton fun repository(a:RoutineApi,j:Json):RoutineRepository=RoutineRepositoryImpl(a,j)
 @Provides fun list(r:RoutineRepository)=GetRoutines(r)
 @Provides fun get(r:RoutineRepository)=GetRoutine(r)
 @Provides fun create(r:RoutineRepository)=CreateRoutine(r)
 @Provides fun update(r:RoutineRepository)=UpdateRoutine(r)
 @Provides fun delete(r:RoutineRepository)=DeleteRoutine(r)
 @Provides fun complete(r:RoutineRepository)=CompleteRoutine(r)
}
