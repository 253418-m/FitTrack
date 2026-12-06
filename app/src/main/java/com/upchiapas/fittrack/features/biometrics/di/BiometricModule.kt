package com.upchiapas.fittrack.features.biometrics.di

import com.upchiapas.fittrack.features.biometrics.data.KeystoreBiometricRepository
import com.upchiapas.fittrack.features.biometrics.domain.BiometricRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal abstract class BiometricModule {
    @Binds @Singleton
    abstract fun bindBiometricRepository(impl: KeystoreBiometricRepository): BiometricRepository
}
