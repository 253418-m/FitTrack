package com.upchiapas.fittrack.features.steps.di

import com.upchiapas.fittrack.features.haptics.domain.ConfirmHaptic
import android.app.Application
import android.content.Context
import com.upchiapas.fittrack.core.network.SessionSnapshot
import com.upchiapas.fittrack.features.auth.domain.ObserveSession
import com.upchiapas.fittrack.features.habits.domain.*
import com.upchiapas.fittrack.features.routines.domain.RoutineConnectivity
import com.upchiapas.fittrack.features.steps.data.*
import com.upchiapas.fittrack.features.steps.domain.*
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import kotlinx.coroutines.*

@Module @InstallIn(SingletonComponent::class)
object StepModule {
    @Provides @Singleton fun sensor(@ApplicationContext context: Context): StepSensor = AndroidStepSensor(context)
    @Provides @Singleton fun persistence(@ApplicationContext context: Context, session: SessionSnapshot): StepPersistence =
        StepPreferences(context, session)
    @Provides @Singleton fun foreground(application: Application) = AndroidStepForeground(application)
    @Provides fun foregroundContract(source: AndroidStepForeground): StepForeground = source
    @Provides @Singleton fun tracking(@ApplicationContext context: Context) = StepTrackingControl(context)
    @Provides @Singleton fun repository(sensor: StepSensor, persistence: StepPersistence,
        summary: GetHabitSummary, day: GetHabitDay, send: SyncHabitSteps,
        writes: HabitMutationCoordinator, observe: ObserveSession, foreground: StepForeground,
        connectivity: RoutineConnectivity, tracking: StepTrackingControl, confirmHaptic: ConfirmHaptic): StepRepository = StepRepositoryImpl(sensor, persistence,
            summary, day, send, writes, observe, foreground, connectivity,
            CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate), tracking = tracking, confirmHaptic = confirmHaptic)
    @Provides fun observe(repository: StepRepository) = ObserveSteps(repository)
    @Provides fun refresh(repository: StepRepository) = RefreshSteps(repository)
    @Provides fun automatic(repository: StepRepository) = SetAutomaticSteps(repository)
    @Provides fun start(repository: StepRepository) = StartSteps(repository)
    @Provides fun stop(repository: StepRepository) = StopSteps(repository)
    @Provides fun sync(repository: StepRepository) = SynchronizeSteps(repository)
    @Provides fun reconcile(repository: StepRepository) = ReconcileSteps(repository)
}
