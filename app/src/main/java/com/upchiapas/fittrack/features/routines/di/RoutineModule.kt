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
 @Provides @Singleton fun offline(a:RoutineApi, c:com.upchiapas.fittrack.features.coaching.data.CoachingApi,
  auth:com.upchiapas.fittrack.features.auth.data.AuthApi,
  local:com.upchiapas.fittrack.features.routines.data.local.RoutineLocalDataSource,
  snapshot:com.upchiapas.fittrack.core.network.SessionSnapshot, json:Json):AthleteRoutineStore =
  OfflineRoutineRepository(a,c,auth,local,snapshot,json)
 @Provides fun exerciseEdits(implementation:RoomExerciseEdits):OfflineExerciseEdits=implementation
 @Provides fun sync(r:AthleteRoutineStore)=SyncAthleteRoutines(r)
 @Provides @Singleton fun connectivity(@dagger.hilt.android.qualifiers.ApplicationContext context:android.content.Context):RoutineConnectivity =
  com.upchiapas.fittrack.core.network.ConnectivityMonitor(context)
 @Provides fun list(r:RoutineRepository)=GetRoutines(r)
 @Provides fun get(r:RoutineRepository)=GetRoutine(r)
 @Provides fun create(r:RoutineRepository)=CreateRoutine(r)
 @Provides fun update(r:RoutineRepository)=UpdateRoutine(r)
 @Provides fun delete(r:RoutineRepository)=DeleteRoutine(r)
 @Provides fun complete(r:RoutineRepository)=CompleteRoutine(r)
 @Provides fun completeExercise(r:RoutineRepository)=CompleteRoutineExercise(r)
}
