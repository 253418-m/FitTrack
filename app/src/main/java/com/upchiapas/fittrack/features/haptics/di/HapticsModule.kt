package com.upchiapas.fittrack.features.haptics.di

import com.upchiapas.fittrack.features.haptics.data.HapticsRepository
import com.upchiapas.fittrack.features.haptics.domain.Haptics
import com.upchiapas.fittrack.features.haptics.data.AndroidVibration
import com.upchiapas.fittrack.features.haptics.data.VibrationDataSource
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class HapticsModule {
    @Binds abstract fun hardware(implementation: AndroidVibration): VibrationDataSource
    @Binds abstract fun repository(implementation: HapticsRepository): Haptics
}
