package com.upchiapas.fittrack.features.admin.di

import com.upchiapas.fittrack.features.admin.data.remote.AdminApi
import com.upchiapas.fittrack.features.admin.data.repository.AdminRepositoryImpl
import com.upchiapas.fittrack.features.admin.domain.AdminRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import retrofit2.Retrofit

@Module
@InstallIn(SingletonComponent::class)
abstract class AdminModule {
    @Binds abstract fun repository(impl: AdminRepositoryImpl): AdminRepository

    companion object {
        @Provides fun api(retrofit: Retrofit): AdminApi = retrofit.create(AdminApi::class.java)
    }
}
