package com.upchiapas.fittrack.features.auth.di

import android.content.Context
import com.upchiapas.fittrack.BuildConfig
import com.upchiapas.fittrack.core.network.*
import com.upchiapas.fittrack.core.session.*
import com.upchiapas.fittrack.features.auth.data.*
import com.upchiapas.fittrack.features.auth.domain.*
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import kotlinx.coroutines.*
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

@Module @InstallIn(SingletonComponent::class)
object AuthModule {
    @Provides @Singleton fun json() = Json { ignoreUnknownKeys = true }
    @Provides @Singleton fun snapshot() = SessionSnapshot()
    @Provides @Singleton fun retrofit(json: Json, snapshot: SessionSnapshot): Retrofit {
        val configured = BuildConfig.API_BASE_URL
        val enabled = configured.isNotBlank() && (BuildConfig.DEBUG || configured.startsWith("https://"))
        val origin = (if (enabled) configured else "https://localhost/").toHttpUrl()
        val client = OkHttpClient.Builder()
            .followRedirects(false).followSslRedirects(false).retryOnConnectionFailure(false)
            // Local Uvicorn closes idle sockets after 5s; retire emulator sockets first, without replaying requests.
            .apply { if(BuildConfig.DEBUG && origin.host in setOf("10.0.2.2", "127.0.0.1")) connectionPool(okhttp3.ConnectionPool(5, 3, TimeUnit.SECONDS)) }
            .connectTimeout(15, TimeUnit.SECONDS).readTimeout(20, TimeUnit.SECONDS).callTimeout(30, TimeUnit.SECONDS)
            .addInterceptor(AuthInterceptor(origin, snapshot, enabled))

            .build()
        return Retrofit.Builder().baseUrl(origin).client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType())).build()
    }
    @Provides @Singleton fun api(retrofit: Retrofit): AuthApi = retrofit.create(AuthApi::class.java)
    @Provides @Singleton fun store(@ApplicationContext context: Context): SessionStore = ProtectedSessionStore(context, SessionCipher())
    @Provides @Singleton fun repository(api: AuthApi, store: SessionStore, snapshot: SessionSnapshot, json: Json,
        local: com.upchiapas.fittrack.features.routines.data.local.RoutineLocalDataSource,
        steps: com.upchiapas.fittrack.features.steps.domain.StepPersistence,
        writes: com.upchiapas.fittrack.features.habits.domain.HabitMutationCoordinator,
        biometrics: com.upchiapas.fittrack.features.biometrics.domain.BiometricRepository,
        offline: com.upchiapas.fittrack.core.database.OfflineWrites,
        devices: com.upchiapas.fittrack.features.notifications.data.DeviceRegistration,
        notices: com.upchiapas.fittrack.features.notifications.data.NoticePublisher,
        reminder: com.upchiapas.fittrack.features.notifications.data.ReminderWork) =
        AuthRepositoryImpl(api, store, snapshot, json, CoroutineScope(SupervisorJob() + Dispatchers.IO),
            clearPrivateCache = { local.clearAll(); offline.clear(); steps.clear(); writes.sessionChanged() },
            clearRememberedCache = { local.clearAll(); writes.sessionChanged() }, biometrics = biometrics,
            beforeExplicitExit = { active ->
                notices.close(active)
                active.ownerId?.let(reminder::cancel)
                devices.unlink(active)
            })
    @Provides fun auth(repository: AuthRepositoryImpl): AuthRepository = repository
    @Provides fun session(repository: AuthRepositoryImpl): SessionRepository = repository
    @Provides fun login(repository: AuthRepository) = LoginUseCase(repository)
    @Provides fun observe(repository: SessionRepository) = ObserveSession(repository)
    @Provides fun restore(repository: SessionRepository) = RestoreSession(repository)
    @Provides fun closeAccess(repository: SessionRepository) = CloseAccess(repository)
    @Provides fun logout(repository: SessionRepository) = Logout(repository)
}
