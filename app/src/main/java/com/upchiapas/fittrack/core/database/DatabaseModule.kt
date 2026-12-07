package com.upchiapas.fittrack.core.database
import android.content.Context
import androidx.room.Room
import com.upchiapas.fittrack.core.network.SessionSnapshot
import com.upchiapas.fittrack.features.routines.data.local.RoutineLocalDataSource
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import kotlinx.serialization.json.Json

@Module @InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides @Singleton fun database(@ApplicationContext context: Context): RoutineDatabase =
        Room.databaseBuilder(context, RoutineDatabase::class.java, "private_routines.db")
            .addMigrations(OFFLINE_MIGRATION).build()
    @Provides @Singleton fun local(db: RoutineDatabase, session: SessionSnapshot, json: Json) =
        RoutineLocalDataSource(db, session, json)
}
